package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.AcousticMode
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time 44.1kHz PCM Modal Lithophone & Singing-Stone Friction Synthesizer
 * with double-tap resonance detonation, live waveform/RMS telemetry, and WAV recording.
 */
class LithophoneAudioEngine {

    private companion object {
        const val SAMPLE_RATE = 44100
        const val BUFFER_FRAMES = 512
        const val MAX_VOICES = 32
        const val TWO_PI = (2.0 * PI)
        const val WAVEFORM_SIZE = 64
    }

    private class ResonantVoice {
        var active = false
        var modeIndex = 0
        var delaySamples = 0
        var freqHz = 440.0
        var freqEndHz = 440.0
        var freqGlide = 0.0
        var phase = 0.0
        var phaseInc = 0.0
        var amplitude = 0.0
        var targetAmplitude = 0.0
        var attackRemaining = 0
        var decayMultiplier = 0.9998
        var transientNoise = 0.0
        var transientDecay = 0.96
    }

    private val voices = Array(MAX_VOICES) { ResonantVoice() }
    private val voiceLock = Any()

    // Continuous Bow / Singing-Stone Friction state
    @Volatile private var bowTargetGain = 0.0
    @Volatile private var bowCurrentGain = 0.0
    @Volatile private var bowPitchMultiplier = 1.0
    @Volatile private var bowBrightness = 0.5
    @Volatile private var bowModes: List<AcousticMode> = emptyList()
    private val bowPhases = DoubleArray(6)
    private var vibratoPhase = 0.0

    // Geothermal Forge / Anneal harmonic swell
    @Volatile private var forgeDroneLevel = 0.0
    @Volatile private var forgeDroneFreq = 95.0
    private var forgePhaseA = 0.0
    private var forgePhaseB = 0.0

    @Volatile private var muted = false
    @Volatile private var recording = false
    private val wavBuffer = WavExporter.SampleBuffer()

    private val running = AtomicBoolean(false)
    private var renderThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    // Live per-mode energy levels [0..1] + RMS + 64-pt waveform snapshot
    private val modeEnergies = FloatArray(8)
    private val waveform = FloatArray(WAVEFORM_SIZE)
    @Volatile private var currentRms = 0f
    private var noiseState = 2463534242L

    fun start() {
        if (!running.compareAndSet(false, true)) return

        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }

        audioTrack = track
        try {
            track.play()
        } catch (_: Throwable) {
            running.set(false)
            track.release()
            audioTrack = null
            return
        }

        val thread = Thread({ renderLoop(track) }, "PhonolithDSP").apply {
            priority = Thread.MAX_PRIORITY
            isDaemon = true
        }
        renderThread = thread
        thread.start()
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) {
            bowTargetGain = 0.0
            forgeDroneLevel = 0.0
        }
    }

    fun startRecording() {
        wavBuffer.reset()
        recording = true
    }

    fun stopRecording(): ShortArray {
        recording = false
        return wavBuffer.toShortArray()
    }

    fun strikeCrystal(
        modes: List<AcousticMode>,
        pitchMultiplier: Float,
        hardnessMohs: Float,
        strikeOffsetFromCenter: Float,
        velocity: Float = 0.85f
    ) {
        if (muted || modes.isEmpty()) return
        val clampedVel = velocity.coerceIn(0.2f, 1.0f)
        val brightnessBoost = (0.65f + strikeOffsetFromCenter.coerceIn(0f, 1f) * 0.75f)
        val clickFactor = ((hardnessMohs - 3.5f) / 6.5f).coerceIn(0.15f, 1.0f)

        synchronized(voiceLock) {
            val count = min(modes.size, 6)
            for (i in 0 until count) {
                val mode = modes[i]
                val voice = allocateVoice()
                val freq = (mode.frequencyHz * pitchMultiplier).toDouble().coerceIn(85.0, 6200.0)
                val modalWeight = if (i == 0) 1.0 else (mode.amplitude.toDouble() * brightnessBoost)
                voice.active = true
                voice.modeIndex = i
                voice.delaySamples = 0
                voice.freqHz = freq
                voice.freqEndHz = freq
                voice.freqGlide = 0.0
                voice.phase = 0.0
                voice.phaseInc = TWO_PI * freq / SAMPLE_RATE
                voice.amplitude = (0.34 * clampedVel * modalWeight).coerceAtMost(0.45)
                voice.targetAmplitude = voice.amplitude
                voice.attackRemaining = 0
                voice.decayMultiplier = exp(-mode.decayRate.toDouble() / SAMPLE_RATE)
                voice.transientNoise = if (i < 2) 0.24 * clampedVel * clickFactor else 0.0
                voice.transientDecay = 0.945 - clickFactor * 0.03
            }
        }
    }

    /** Gentle crystalline water-drop plink synced to the stone's harmonic scale. */
    fun triggerCleanDrop(modes: List<AcousticMode>, pitchHint: Float) {
        if (muted || modes.isEmpty()) return
        val ratios = floatArrayOf(1.0f, 1.125f, 1.25f, 1.5f, 1.667f, 2.0f)
        val idx = (pitchHint.coerceIn(0f, 0.999f) * ratios.size).toInt()
        val root = (modes.first().frequencyHz * ratios[idx] * 2.0f).toDouble().coerceIn(320.0, 2200.0)
        synchronized(voiceLock) {
            val drop = allocateVoice()
            drop.active = true
            drop.modeIndex = 2
            drop.delaySamples = 0
            drop.freqHz = root * 0.72
            drop.freqEndHz = root * 1.44
            drop.freqGlide = 0.0022
            drop.phase = 0.0
            drop.phaseInc = TWO_PI * drop.freqHz / SAMPLE_RATE
            drop.amplitude = 0.005
            drop.targetAmplitude = 0.22
            drop.attackRemaining = 260
            drop.decayMultiplier = exp(-6.8 / SAMPLE_RATE)
            drop.transientNoise = 0.025
            drop.transientDecay = 0.92

            val ripple = allocateVoice()
            ripple.active = true
            ripple.modeIndex = 4
            ripple.delaySamples = 2100
            ripple.freqHz = (root * 1.5).coerceAtMost(3600.0)
            ripple.freqEndHz = ripple.freqHz
            ripple.freqGlide = 0.0
            ripple.phase = 0.0
            ripple.phaseInc = TWO_PI * ripple.freqHz / SAMPLE_RATE
            ripple.amplitude = 0.004
            ripple.targetAmplitude = 0.11
            ripple.attackRemaining = 200
            ripple.decayMultiplier = exp(-3.4 / SAMPLE_RATE)
            ripple.transientNoise = 0.0
        }
    }

    /** Delicate 2-note woodland birdsong chirp that stays soft and peaceful. */
    fun triggerBirdTrill(baseHint: Float) {
        if (muted) return
        val base = 1850.0 + baseHint.coerceIn(0f, 1f) * 1450.0
        synchronized(voiceLock) {
            val noteA = allocateVoice()
            noteA.active = true
            noteA.modeIndex = 5
            noteA.delaySamples = 0
            noteA.freqHz = base * 0.88
            noteA.freqEndHz = (base * 1.32).coerceAtMost(4800.0)
            noteA.freqGlide = 0.0014
            noteA.phase = 0.0
            noteA.phaseInc = TWO_PI * noteA.freqHz / SAMPLE_RATE
            noteA.amplitude = 0.002
            noteA.targetAmplitude = 0.095
            noteA.attackRemaining = 420
            noteA.decayMultiplier = exp(-9.5 / SAMPLE_RATE)
            noteA.transientNoise = 0.008
            noteA.transientDecay = 0.94

            val noteB = allocateVoice()
            noteB.active = true
            noteB.modeIndex = 6
            noteB.delaySamples = 4900
            noteB.freqHz = (base * 1.36).coerceAtMost(4900.0)
            noteB.freqEndHz = (base * 1.04).coerceAtLeast(1500.0)
            noteB.freqGlide = 0.0018
            noteB.phase = 0.0
            noteB.phaseInc = TWO_PI * noteB.freqHz / SAMPLE_RATE
            noteB.amplitude = 0.002
            noteB.targetAmplitude = 0.082
            noteB.attackRemaining = 360
            noteB.decayMultiplier = exp(-7.2 / SAMPLE_RATE)
            noteB.transientNoise = 0.006
            noteB.transientDecay = 0.94
        }
    }

    /** Airy wind-chime arpeggio used when transforming or ascending a crystal. */
    fun triggerTransformChime(modes: List<AcousticMode>) {
        if (muted || modes.isEmpty()) return
        val ratios = doubleArrayOf(1.0, 1.25, 1.5, 1.667, 2.0)
        val root = modes.first().frequencyHz.toDouble().coerceIn(220.0, 620.0)
        synchronized(voiceLock) {
            ratios.forEachIndexed { idx, r ->
                val v = allocateVoice()
                val f = (root * r).coerceIn(220.0, 4200.0)
                v.active = true
                v.modeIndex = idx.coerceAtMost(7)
                v.delaySamples = idx * 3200
                v.freqHz = f
                v.freqEndHz = f
                v.freqGlide = 0.0
                v.phase = 0.0
                v.phaseInc = TWO_PI * f / SAMPLE_RATE
                v.amplitude = 0.002
                v.targetAmplitude = 0.14 - idx * 0.015
                v.attackRemaining = 240
                v.decayMultiplier = exp(-(1.2 + idx * 0.25) / SAMPLE_RATE)
                v.transientNoise = 0.0
            }
        }
    }

    /**
     * Full harmonic resonance detonation triggered on double-tap.
     */
    fun triggerResonanceDetonation(modes: List<AcousticMode>) {
        if (muted || modes.isEmpty()) return
        synchronized(voiceLock) {
            // Sub-bass shockwave boom
            val sub = allocateVoice()
            sub.active = true
            sub.modeIndex = 0
            sub.delaySamples = 0
            sub.freqHz = ((modes.first().frequencyHz * 0.5f).coerceIn(58f, 120f)).toDouble()
            sub.freqEndHz = sub.freqHz
            sub.freqGlide = 0.0
            sub.phase = 0.0
            sub.phaseInc = TWO_PI * sub.freqHz / SAMPLE_RATE
            sub.amplitude = 0.42
            sub.attackRemaining = 0
            sub.decayMultiplier = exp(-1.2 / SAMPLE_RATE)
            sub.transientNoise = 0.35
            sub.transientDecay = 0.97

            // Full celestial chord cascade across all 8 eigenmodes
            for (i in modes.indices) {
                val mode = modes[i]
                val v = allocateVoice()
                v.active = true
                v.modeIndex = i.coerceAtMost(7)
                v.delaySamples = 0
                v.freqHz = mode.frequencyHz.toDouble().coerceIn(130.0, 5600.0)
                v.freqEndHz = v.freqHz
                v.freqGlide = 0.0
                v.phase = i * 0.55
                v.phaseInc = TWO_PI * v.freqHz / SAMPLE_RATE
                v.amplitude = (0.28 / (1.0 + i * 0.28)).coerceAtMost(0.32)
                v.attackRemaining = 0
                v.decayMultiplier = exp(-(0.55 + i * 0.22) / SAMPLE_RATE)
                v.transientNoise = if (i < 3) 0.14 else 0.0
                v.transientDecay = 0.95
            }
        }
    }

    fun updateBow(
        modes: List<AcousticMode>,
        pitchMultiplier: Float,
        speedNormalized: Float,
        positionBrightness: Float
    ) {
        if (muted || modes.isEmpty()) {
            bowTargetGain = 0.0
            return
        }
        bowModes = modes
        bowPitchMultiplier = pitchMultiplier.toDouble().coerceIn(0.6, 3.0)
        bowBrightness = positionBrightness.toDouble().coerceIn(0.15, 1.0)
        bowTargetGain = (0.08 + speedNormalized.coerceIn(0f, 1f) * 0.34).coerceAtMost(0.42)
    }

    fun stopBow() {
        bowTargetGain = 0.0
    }

    fun triggerCleavageCrack(modes: List<AcousticMode>, pitchA: Float, pitchB: Float) {
        if (muted) return
        synchronized(voiceLock) {
            val crack = allocateVoice()
            crack.active = true
            crack.modeIndex = 6
            crack.delaySamples = 0
            crack.freqHz = 2480.0
            crack.freqEndHz = 2480.0
            crack.freqGlide = 0.0
            crack.phase = 0.0
            crack.phaseInc = TWO_PI * crack.freqHz / SAMPLE_RATE
            crack.amplitude = 0.26
            crack.attackRemaining = 0
            crack.decayMultiplier = exp(-18.0 / SAMPLE_RATE)
            crack.transientNoise = 0.52
            crack.transientDecay = 0.968

            val baseA = (modes.firstOrNull()?.frequencyHz ?: 260f) * pitchA
            val baseB = (modes.getOrNull(1)?.frequencyHz ?: 390f) * pitchB
            listOf(baseA, baseB, baseA * 2.01f, baseB * 1.498f).forEachIndexed { idx, freq ->
                val v = allocateVoice()
                v.active = true
                v.modeIndex = (idx + 1).coerceAtMost(7)
                v.delaySamples = 0
                v.freqHz = freq.toDouble().coerceIn(140.0, 5200.0)
                v.freqEndHz = v.freqHz
                v.freqGlide = 0.0
                v.phase = 0.0
                v.phaseInc = TWO_PI * v.freqHz / SAMPLE_RATE
                v.amplitude = 0.20 / (1.0 + idx * 0.25)
                v.attackRemaining = 0
                v.decayMultiplier = exp(-(1.4 + idx * 0.45) / SAMPLE_RATE)
                v.transientNoise = 0.08
                v.transientDecay = 0.93
            }
        }
    }

    fun setForgeDrone(level: Float, progress: Float) {
        if (muted) {
            forgeDroneLevel = 0.0
            return
        }
        forgeDroneLevel = level.coerceIn(0f, 1f).toDouble() * 0.28
        forgeDroneFreq = 78.0 + progress.coerceIn(0f, 1f) * 145.0
    }

    fun triggerCrystallizeChime(modes: List<AcousticMode>) {
        if (muted || modes.isEmpty()) return
        synchronized(voiceLock) {
            for (i in 0 until min(5, modes.size)) {
                val mode = modes[i]
                val v = allocateVoice()
                v.active = true
                v.modeIndex = i
                v.delaySamples = 0
                v.freqHz = (mode.frequencyHz * (1.0 + i * 0.004)).coerceIn(130.0, 4800.0)
                v.freqEndHz = v.freqHz
                v.freqGlide = 0.0
                v.phase = i * 0.7
                v.phaseInc = TWO_PI * v.freqHz / SAMPLE_RATE
                v.amplitude = 0.22 / (1.0 + i * 0.35)
                v.attackRemaining = 0
                v.decayMultiplier = exp(-(0.85 + i * 0.32) / SAMPLE_RATE)
                v.transientNoise = 0.0
            }
        }
    }

    fun readModeEnergies(): FloatArray = modeEnergies.copyOf()

    fun readWaveform(): FloatArray = waveform.copyOf()

    fun readRms(): Float = currentRms

    fun release() {
        running.set(false)
        recording = false
        bowTargetGain = 0.0
        forgeDroneLevel = 0.0
        try {
            renderThread?.join(250)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        renderThread = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {
            // Ignore cleanup errors
        }
        audioTrack = null
    }

    private fun allocateVoice(): ResonantVoice {
        for (v in voices) {
            if (!v.active) return v
        }
        var quietest = voices[0]
        for (i in 1 until voices.size) {
            if (voices[i].amplitude < quietest.amplitude) {
                quietest = voices[i]
            }
        }
        return quietest
    }

    private fun nextNoiseSample(): Double {
        var x = noiseState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        noiseState = x
        return ((x and 0xFFFFL).toDouble() / 32768.0) - 1.0
    }

    private fun renderLoop(track: AudioTrack) {
        val pcmBuffer = ShortArray(BUFFER_FRAMES)
        val blockEnergy = FloatArray(8)
        val waveStep = BUFFER_FRAMES / WAVEFORM_SIZE

        while (running.get()) {
            blockEnergy.fill(0f)
            var sumSq = 0.0

            for (s in 0 until BUFFER_FRAMES) {
                var sample = 0.0

                synchronized(voiceLock) {
                    for (v in voices) {
                        if (!v.active) continue
                        if (v.delaySamples > 0) {
                            v.delaySamples--
                            continue
                        }
                        if (v.freqGlide > 0.0) {
                            v.freqHz += (v.freqEndHz - v.freqHz) * v.freqGlide
                            v.phaseInc = TWO_PI * v.freqHz / SAMPLE_RATE
                        }
                        val osc = sin(v.phase)
                        v.phase += v.phaseInc
                        if (v.phase > TWO_PI) v.phase -= TWO_PI

                        var out = osc * v.amplitude
                        if (v.transientNoise > 0.0005) {
                            out += nextNoiseSample() * v.transientNoise
                            v.transientNoise *= v.transientDecay
                        }
                        if (v.attackRemaining > 0) {
                            v.amplitude += (v.targetAmplitude - v.amplitude) / v.attackRemaining.toDouble()
                            v.attackRemaining--
                        } else {
                            v.amplitude *= v.decayMultiplier
                        }
                        if (v.attackRemaining == 0 && v.amplitude < 0.00025 && v.transientNoise < 0.0005) {
                            v.active = false
                        } else {
                            val e = v.amplitude.toFloat() * 2.8f
                            if (e > blockEnergy[v.modeIndex]) {
                                blockEnergy[v.modeIndex] = e
                            }
                        }
                        sample += out
                    }
                }

                bowCurrentGain += (bowTargetGain - bowCurrentGain) * 0.0018
                if (bowCurrentGain > 0.0004) {
                    val modes = bowModes
                    if (modes.isNotEmpty()) {
                        vibratoPhase += TWO_PI * 5.2 / SAMPLE_RATE
                        if (vibratoPhase > TWO_PI) vibratoPhase -= TWO_PI
                        val vib = 1.0 + sin(vibratoPhase) * 0.0045
                        val harmonicCount = min(4, modes.size)
                        for (h in 0 until harmonicCount) {
                            val freq = (modes[h].frequencyHz * bowPitchMultiplier * vib).coerceIn(110.0, 4800.0)
                            bowPhases[h] += TWO_PI * freq / SAMPLE_RATE
                            if (bowPhases[h] > TWO_PI) bowPhases[h] -= TWO_PI
                            val weight = if (h == 0) 0.58 else (0.35 * bowBrightness / h)
                            val contribution = sin(bowPhases[h]) * bowCurrentGain * weight
                            sample += contribution
                            val e = (bowCurrentGain * weight * 3.4).toFloat()
                            if (e > blockEnergy[h]) blockEnergy[h] = e
                        }
                        sample += nextNoiseSample() * bowCurrentGain * 0.045 * bowBrightness
                    }
                }

                if (forgeDroneLevel > 0.0005) {
                    forgePhaseA += TWO_PI * forgeDroneFreq / SAMPLE_RATE
                    forgePhaseB += TWO_PI * (forgeDroneFreq * 1.498) / SAMPLE_RATE
                    if (forgePhaseA > TWO_PI) forgePhaseA -= TWO_PI
                    if (forgePhaseB > TWO_PI) forgePhaseB -= TWO_PI
                    sample += (sin(forgePhaseA) * 0.65 + sin(forgePhaseB) * 0.35) * forgeDroneLevel
                }

                val limited = if (muted) 0.0 else tanh(sample * 1.15)
                sumSq += limited * limited
                if (s % waveStep == 0) {
                    val idx = s / waveStep
                    if (idx < WAVEFORM_SIZE) {
                        waveform[idx] = waveform[idx] * 0.45f + limited.toFloat() * 0.55f
                    }
                }
                pcmBuffer[s] = (limited * 30500.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }

            if (recording) {
                wavBuffer.append(pcmBuffer)
            }

            val rms = sqrt(sumSq / BUFFER_FRAMES).toFloat().coerceIn(0f, 1f)
            currentRms = currentRms * 0.65f + rms * 0.35f

            for (i in 0 until 8) {
                val target = blockEnergy[i].coerceIn(0f, 1f)
                modeEnergies[i] = modeEnergies[i] * 0.72f + target * 0.28f
            }

            try {
                val written = track.write(pcmBuffer, 0, BUFFER_FRAMES, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
            } catch (_: Throwable) {
                break
            }
        }
    }
}

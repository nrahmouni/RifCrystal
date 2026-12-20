package com.example.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

enum class Space(val title: String, val orbit: Float, val echo: Float) {
    ORBIT("Órbita 8D", 0.48f, 0.28f),
    GEM("Interior", 0.22f, 0.43f),
    TEMPLE("Templo", 0.13f, 0.62f),
    WOODS("Bosque", 0.19f, 0.24f),
    OCEAN("Océano", 0.09f, 0.38f),
    SLEEP("Sueño", 0.038f, 0.28f),
    STEREO("Estéreo", 0f, 0.2f)
}

/**
 * Per-stone musical & binaural fingerprint passed to the generative audio engine.
 * Keeps every crystal's healing soundtrack distinct, private, and tied to its geometry and emotional state.
 */
data class StoneDna(
    val systemOrdinal: Int = 0,
    val mohs: Float = 7f,
    val genes: List<Int> = emptyList(),
    val kintsugi: Float = 0f,
    val emotionOrdinal: Int = -1,
    val binauralStartHz: Float = 8f,
    val binauralTargetHz: Float = 8f,
    val sessionMinutes: Int = 0
)

data class Mix(
    val live: Boolean = true,
    val space: Space = Space.ORBIT,
    val tuning: Int = 440,
    val tone: Int = 0,
    val beat: Int = 0,
    val volume: Float = 0.68f,
    val motion: Float = 0.65f,
    val weather: Int = -1,
    val hour: Int = 12,
    val world: Int = 0,
    val pieces: List<Float> = emptyList(),
    val muted: Set<Int> = emptySet(),
    val minutes: Int = 0,
    // Personalized binaural & sanctuary mix extensions (defaults preserve backward compatibility)
    val headphonesConnected: Boolean = true,
    val musicLevel: Float = 0.85f,
    val binauralLevel: Float = 0.45f,
    val natureLevel: Float = 0.35f,
    val justIntonation: Boolean = false,
    val breathPhase: Float = 0f,
    val fadeOutSeconds: Int = 30,
    // 1,000-set configurator & live crystal interaction synchronization
    val presetId: Int = 0, // 0 = auto from StoneDna, 1..1000 = SoundPresets
    val interactionEnergy: Float = 0f, // 0..1 smooth tempo/timbre bloom from touching the stone
    val interactionAccent: Float = 0f, // 0..1 triggers quantized chime/arpeggio voice
    val interactionPitchHint: Float = 0.5f, // 0..1 selects melodic degree inside active scale
    val warmth: Float = 0.68f
)

const val RATE = 44100

/** Compact KEMAR HRIRs (Gardner & Martin, MIT, 1994). Two elevations, 5° spacing. */
class Ears(bytes: ByteArray) {
    private val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().run {
        FloatArray(remaining()) { get() / 32768f }
    }

    fun impulse(angle: Double, height: Float, target: FloatArray) {
        val wrapped = atan2(sin(angle), cos(angle))
        val step = (abs(wrapped) * 36 / PI).coerceIn(0.0, 36.0)
        val index = min(35, step.toInt())
        val alpha = (step - index).toFloat()
        for (i in 0..255) {
            val j = index * 256 + (if (wrapped < 0) i xor 1 else i)
            val h = j + 37 * 256
            val v = data[j] + (data[j + 256] - data[j]) * alpha
            target[i] = v + (data[h] + (data[h + 256] - data[h]) * alpha - v) * height
        }
    }
}

private class Source {
    private val response = FloatArray(256)
    private val line = FloatArray(256)
    private var cursor = 0
    var l = 0f
    var r = 0f
    var pan = 0f

    fun aim(ears: Ears, direction: Double, up: Float) {
        ears.impulse(direction, up.coerceIn(0f, 1f), response)
        pan = sin(direction).toFloat()
    }

    fun feed(x: Float, stereo: Boolean) {
        if (stereo) {
            l = x * (0.72f - 0.34f * pan)
            r = x * (0.72f + 0.34f * pan)
            return
        }
        cursor = (cursor - 1) and 127
        line[cursor] = x
        line[cursor + 128] = x
        var left = 0f
        var right = 0f
        for (k in 0..127) {
            val sample = line[cursor + k]
            left += sample * response[2 * k]
            right += sample * response[2 * k + 1]
        }
        l = left
        r = right
    }
}

/**
 * Infinite deterministic personalized score.
 * Uses 7 modal scales (with optional Just Intonation), stone-tuned progressive binaural ΔHz
 * entrainment (auto-switching to gentle isochronic pulse on speakers), warm evolving pad,
 * organic pink/brown atmospheric noise, and a 4-delay damped FDN chamber reverb.
 */
class Score(
    private val seed: Int,
    private val root: Float,
    private val ears: Ears,
    private val dna: StoneDna? = null
) {
    private val rng = kotlin.random.Random(seed)
    private val tau = PI * 2.0

    // Seven curated modal scales aligned with EmotionalState.scaleModeIndex & crystal system
    private val modesSemitones = arrayOf(
        intArrayOf(0, 2, 4, 6, 7, 9, 11, 12, 14), // 0: Lydian calm
        intArrayOf(0, 2, 4, 7, 9, 12, 14, 16, 19), // 1: Major pentatonic bright
        intArrayOf(0, 2, 4, 5, 7, 9, 10, 12, 14), // 2: Mixolydian warm
        intArrayOf(0, 2, 5, 7, 9, 12, 14, 17, 19), // 3: Luminous suspended
        intArrayOf(0, 2, 3, 5, 7, 9, 10, 12, 14), // 4: Dorian gentle
        intArrayOf(0, 2, 3, 7, 8, 12, 14, 15, 19), // 5: Hirajoshi rest
        intArrayOf(0, 3, 5, 7, 10, 12, 15, 17, 19) // 6: Minor pentatonic grounding
    )

    // Just Intonation ratio lookup mapped to chromatic semitones 0..11
    private val justRatios = doubleArrayOf(
        1.0,        // 0
        16.0 / 15.0,// 1
        9.0 / 8.0,  // 2
        6.0 / 5.0,  // 3
        5.0 / 4.0,  // 4
        4.0 / 3.0,  // 5
        45.0 / 32.0,// 6
        3.0 / 2.0,  // 7
        8.0 / 5.0,  // 8
        5.0 / 3.0,  // 9
        9.0 / 5.0,  // 10
        15.0 / 8.0  // 11
    )

    private val scale: IntArray
        get() = modesSemitones[activeModeIndex]
    private val baseModeIndex = when {
        dna != null && dna.emotionOrdinal in 0..6 -> dna.emotionOrdinal
        dna != null && dna.emotionOrdinal == 7 -> 4 // Tormenta -> stabilizing Dorian
        dna != null -> dna.systemOrdinal.coerceIn(0, 6)
        else -> 1 // Default major pentatonic matches legacy Score
    }
    private var activeModeIndex = baseModeIndex
    private val motif = IntArray(16) {
        if (it == 0 || it == 15) 0 else modesSemitones[baseModeIndex][rng.nextInt(7)]
    }

    // Brightness derived gently from mineral hardness & kintsugi patina
    private val hardnessFactor = ((dna?.mohs ?: 7f) - 2f).coerceIn(0f, 8f) / 8f
    private val kintsugiShimmer = (dna?.kintsugi ?: 0f).coerceIn(0f, 1f)

    private val buses = Array(3) { Source() }
    private val notes = DoubleArray(8)
    private val level = FloatArray(8)
    private val phase = DoubleArray(8)
    private val assign = IntArray(8)

    // 4-delay damped FDN reverb (prime lengths for dense non-metallic tail)
    private val fdnLengths = intArrayOf(4673, 6211, 7937, 9419)
    private val fdnBufs = Array(4) { FloatArray(fdnLengths[it]) }
    private val fdnIdx = IntArray(4)
    private val fdnLp = FloatArray(4)

    // Pink / Brown noise filter state (smooth organic air/rain/ocean)
    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var b3 = 0f
    private var b4 = 0f
    private var b5 = 0f
    private var b6 = 0f
    private var brown = 0f

    // Warm harmonic pad oscillators (root, fifth, soft ninth)
    private var padPhase1 = 0.0
    private var padPhase2 = 0.0
    private var padPhase3 = 0.0

    // Binaural & isochronic entrainment state
    private var binPhaseL = 0.0
    private var binPhaseR = 0.0
    private var isoPhase = 0.0
    private var currentBeatHz = dna?.binauralStartHz ?: 8f
    private var currentMusicLevel = 0.85f
    private var currentBinauralLevel = 0.45f
    private var currentNatureLevel = 0.35f
    private var smoothInteraction = 0f
    private var lastAccentTrigger = 0f
    private var accentCooldown = 0

    private var counter = 0L
    private var until = 0
    private var step = 0
    private var light = 0.48
    private var weatherLevel = 0f
    private var volume = 0f
    private var beatPhase = 0.0
    private var tonePhase = 0.0

    private fun semitoneRatio(semi: Int, just: Boolean): Double {
        if (!just) return 2.0.pow(semi / 12.0)
        val octaves = kotlin.math.floor(semi / 12.0)
        val deg = ((semi % 12) + 12) % 12
        return justRatios[deg] * 2.0.pow(octaves)
    }

    private fun play(slot: Int, semi: Int, gain: Float, part: Int, m: Mix) {
        assign[slot] = part
        notes[slot] = tau / RATE * root * (m.tuning / 440.0) * semitoneRatio(semi, m.justIntonation)
        phase[slot] = 0.0
        level[slot] = gain
    }

    private fun next(m: Mix) {
        val preset = if (m.presetId in 1..SoundPresets.TOTAL_COUNT) SoundPresets.get(m.presetId) else null
        if (preset != null) activeModeIndex = preset.scoreScaleMode
        val n = step % 16
        val count = m.pieces.size.coerceAtLeast(1)
        val deg = ((motif[n] % 12) + 12) % 12
        val activeNote = if (preset != null) scale[deg % 7] else motif[n]
        play(step % 4, activeNote, 0.18f + smoothInteraction * 0.05f, step % count, m)
        if (n % 4 == 0) play(4, -12 + intArrayOf(0, 5, 7, 0)[n / 4], 0.15f, 1 % count, m)
        if (n % 2 == 1) play(5, activeNote + 7, 0.072f + kintsugiShimmer * 0.018f + smoothInteraction * 0.025f, 2 % count, m)
        if (n % 4 == 2 || light > 0.67 || smoothInteraction > 0.25f) {
            play(6, activeNote + 12, 0.075f + hardnessFactor * 0.018f + smoothInteraction * 0.03f, 3 % count, m)
        }
        if (m.live && m.weather in 51..99) play(7, 12 + motif[15 - n], 0.05f, step % count, m)
        step++
        val baseBpm = preset?.bpmFloor ?: if (dna != null && dna.binauralTargetHz < 4f) 38f else 48f
        val bpmSpan = preset?.bpmSpan ?: 38f
        // Touching the stone gently lifts the rhythmic flow (max +12 BPM) and settles back smoothly
        val interactionLift = smoothInteraction * 12f
        val effectiveBpm = (baseBpm + light.toFloat() * bpmSpan + interactionLift).coerceIn(30f, 76f)
        until = (RATE * 60.0 / effectiveBpm).toInt()
    }

    /** Returns the instantaneous ΔHz binaural beat frequency for UI telemetry. */
    fun activeBeatHz(): Float = currentBeatHz

    /** Write signed 16-bit interleaved stereo directly into Media3's WAV input or offline export. */
    fun render(out: ByteArray, offset: Int, frames: Int, m: Mix, remaining: Long = Long.MAX_VALUE) {
        val bright = if (m.live) (0.5 - 0.48 * cos(m.hour * PI / 12)).coerceIn(0.05, 0.95) else 0.48
        val air = if (!m.live) 0f else when (m.weather) {
            in 95..99 -> 0.18f
            in 71..79 -> 0.03f
            in 51..94 -> 0.12f
            in 45..48 -> 0.055f
            else -> if (m.space == Space.OCEAN || m.space == Space.WOODS) 0.07f else 0.012f
        }
        val sessionTotalFrames = when {
            (dna?.sessionMinutes ?: 0) > 0 -> (dna!!.sessionMinutes.toLong() * 60L * RATE.toLong())
            m.minutes > 0 -> (m.minutes.toLong() * 60L * RATE.toLong())
            else -> (15L * 60L * RATE.toLong())
        }
        val preset = if (m.presetId in 1..SoundPresets.TOTAL_COUNT) SoundPresets.get(m.presetId) else null
        if (preset != null) activeModeIndex = preset.scoreScaleMode
        val targetStart = preset?.binauralStartHz ?: dna?.binauralStartHz ?: 8.5f
        val targetEnd = preset?.binauralTargetHz ?: dna?.binauralTargetHz ?: targetStart
        val warmth = (preset?.warmth ?: m.warmth).coerceIn(0.15f, 0.96f)
        val carrierHz = (root * (m.tuning / 440.0)).coerceIn(85.0, 220.0)
        val fadeFrames = (m.fadeOutSeconds.coerceIn(4, 90) * RATE).toFloat()
        val fdnGain = (0.34f + m.space.echo * 0.46f).coerceIn(0.28f, 0.72f)
        val dampAlpha = (0.14f + (1f - warmth) * 0.18f).coerceIn(0.10f, 0.35f)

        var pos = offset
        repeat(frames) { frame ->
            val t = counter.toDouble() / RATE
            val progress = (counter.toFloat() / sessionTotalFrames.toFloat()).coerceIn(0f, 1f)
            // Progressive entrainment glide from starting ΔHz to target ΔHz
            val desiredBeat = targetStart + (targetEnd - targetStart) * progress
            currentBeatHz += (desiredBeat - currentBeatHz) * 0.0001f

            // Gentle crystal-interaction energy envelope (never abrupt)
            smoothInteraction += (m.interactionEnergy.coerceIn(0f, 1f) - smoothInteraction) * 0.00045f
            if (accentCooldown > 0) accentCooldown--
            if (m.interactionAccent > 0.35f && lastAccentTrigger <= 0.35f && accentCooldown == 0) {
                val deg = (m.interactionPitchHint.coerceIn(0f, 0.99f) * 7f).toInt()
                play(7, scale[deg] + 12, (0.06f + 0.07f * m.interactionAccent).coerceAtMost(0.13f), step % m.pieces.size.coerceAtLeast(1), m)
                accentCooldown = RATE / 6
            }
            lastAccentTrigger = m.interactionAccent

            if (counter == 0L) {
                currentMusicLevel = m.musicLevel.coerceIn(0f, 1f)
                currentBinauralLevel = m.binauralLevel.coerceIn(0f, 1f)
                currentNatureLevel = m.natureLevel.coerceIn(0f, 1f)
                smoothInteraction = m.interactionEnergy.coerceIn(0f, 1f)
            } else {
                currentMusicLevel += (m.musicLevel.coerceIn(0f, 1f) - currentMusicLevel) * 0.0003f
                currentBinauralLevel += (m.binauralLevel.coerceIn(0f, 1f) - currentBinauralLevel) * 0.0003f
                currentNatureLevel += (m.natureLevel.coerceIn(0f, 1f) - currentNatureLevel) * 0.0003f
            }

            if (counter % 512L == 0L) {
                for (b in buses.indices) {
                    val direction = if (m.pieces.isEmpty()) {
                        b * 2.094 + t * m.space.orbit * m.motion + (if (m.live) m.world * 0.44 else 0.0)
                    } else {
                        m.pieces[b % m.pieces.size] * 1.65 + b * 0.24
                    }
                    val elevation = (0.45f + 0.36f * sin(t * 0.4 + b).toFloat() + m.breathPhase * 0.19f)
                        .coerceIn(0f, 1f)
                    buses[b].aim(ears, direction, elevation)
                }
            }

            light += (bright - light) * 0.000012
            weatherLevel += (air - weatherLevel) * 0.00001f
            if (until-- <= 0) next(m)

            var one = 0f
            var two = 0f
            var three = 0f
            for (i in 0..7) {
                if (level[i] < 0.00005f) continue
                phase[i] += notes[i]
                val p = phase[i]
                val overtone2 = (0.08 + light * 0.16 + hardnessFactor * 0.05 + smoothInteraction * 0.12) * (1.25 - warmth * 0.65)
                val overtone3 = (0.04 + kintsugiShimmer * 0.05 + smoothInteraction * 0.06) * (1.2 - warmth * 0.6)
                val wave = sin(p) + overtone2 * sin(p * 2.002) + overtone3 * sin(p * 3.012)
                val x = (wave * level[i] * min(1.0, p * 0.045)).toFloat() * currentMusicLevel
                level[i] *= when (i) {
                    4 -> 0.999987f
                    7 -> 0.99981f
                    else -> 0.999959f
                }
                if (m.muted.contains(assign[i])) continue
                when (if (m.pieces.isEmpty()) i % 3 else assign[i] % 3) {
                    0 -> one += x
                    1 -> two += x
                    else -> three += x
                }
            }

            // Warm evolving harmonic pad (root + fifth + gentle ninth) for sanctuary depth
            val padBase = tau * (root * 0.5) * (m.tuning / 440.0) / RATE
            padPhase1 += padBase
            padPhase2 += padBase * if (m.justIntonation) 1.5 else 2.0.pow(7.0 / 12.0)
            padPhase3 += padBase * if (m.justIntonation) 2.25 else 2.0.pow(14.0 / 12.0)
            val lfo = 0.65f + 0.35f * sin(t * 0.11 + m.breathPhase * PI).toFloat()
            val pad = (
                sin(padPhase1) * 0.042 +
                    sin(padPhase2) * 0.024 * (0.7 + 0.3 * sin(t * 0.07)) +
                    sin(padPhase3) * 0.012 * (0.5 + 0.5 * kintsugiShimmer)
                ).toFloat() * lfo * currentMusicLevel
            one += pad * 0.55f
            two += pad * 0.45f

            // Cascaded pink & brown atmospheric noise (organic rain/forest/ocean)
            val white = rng.nextFloat() * 2f - 1f
            b0 = 0.99886f * b0 + white * 0.0555179f
            b1 = 0.99332f * b1 + white * 0.0750759f
            b2 = 0.96900f * b2 + white * 0.1538520f
            b3 = 0.86650f * b3 + white * 0.3104856f
            b4 = 0.55000f * b4 + white * 0.5329522f
            b5 = -0.7616f * b5 - white * 0.0168980f
            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362f) * 0.08f
            b6 = white * 0.115926f
            brown = (brown + white * 0.018f) * 0.996f
            val natureWave = if (m.weather >= 95 || m.space == Space.OCEAN) {
                brown * 1.45f * (0.58f + 0.42f * sin(t * 0.24).toFloat())
            } else {
                pink * (0.68f + 0.32f * sin(t * 0.42).toFloat())
            }
            three += natureWave * weatherLevel * currentNatureLevel * 1.25f

            val stereo = m.space == Space.STEREO
            buses[0].feed(one, stereo)
            buses[1].feed(two, stereo)
            buses[2].feed(three, stereo)

            val dryL = buses[0].l + buses[1].l + buses[2].l
            val dryR = buses[0].r + buses[1].r + buses[2].r

            // 4-delay damped Hadamard FDN chamber reverb
            val d0 = fdnBufs[0][fdnIdx[0]]
            val d1 = fdnBufs[1][fdnIdx[1]]
            val d2 = fdnBufs[2][fdnIdx[2]]
            val d3 = fdnBufs[3][fdnIdx[3]]

            fdnLp[0] += dampAlpha * (d0 - fdnLp[0])
            fdnLp[1] += dampAlpha * (d1 - fdnLp[1])
            fdnLp[2] += dampAlpha * (d2 - fdnLp[2])
            fdnLp[3] += dampAlpha * (d3 - fdnLp[3])

            val sum = 0.5f * (fdnLp[0] + fdnLp[1] + fdnLp[2] + fdnLp[3])
            fdnBufs[0][fdnIdx[0]] = dryL + (fdnLp[0] - sum) * fdnGain
            fdnBufs[1][fdnIdx[1]] = dryR + (fdnLp[1] - sum) * fdnGain
            fdnBufs[2][fdnIdx[2]] = (dryL - dryR) * 0.7f + (fdnLp[2] - sum) * fdnGain
            fdnBufs[3][fdnIdx[3]] = (dryL + dryR) * 0.5f + (fdnLp[3] - sum) * fdnGain

            for (i in 0..3) {
                fdnIdx[i]++
                if (fdnIdx[i] >= fdnLengths[i]) fdnIdx[i] = 0
            }

            var l = dryL + (d0 + d2) * m.space.echo * 0.55f
            var r = dryR + (d1 + d3) * m.space.echo * 0.55f

            // Stone-personalized binaural entrainment (auto-switches to gentle isochronic on speakers)
            if (currentBinauralLevel > 0.01f && dna != null) {
                val baseCarrier = carrierHz
                val delta = if (m.beat > 0 && m.tone > 0) m.beat.toDouble() else currentBeatHz.toDouble()
                if (m.headphonesConnected) {
                    binPhaseL += tau * (baseCarrier - delta * 0.5) / RATE
                    binPhaseR += tau * (baseCarrier + delta * 0.5) / RATE
                    val env = 0.048f * currentBinauralLevel
                    l += env * (sin(binPhaseL) + 0.14 * sin(binPhaseL * 2.0)).toFloat()
                    r += env * (sin(binPhaseR) + 0.14 * sin(binPhaseR * 2.0)).toFloat()
                } else {
                    // Honest speaker fallback: gentle smooth isochronic amplitude pulse
                    binPhaseL += tau * baseCarrier / RATE
                    isoPhase += tau * delta / RATE
                    val pulse = (0.55 + 0.45 * sin(isoPhase)).pow(1.4).toFloat()
                    val iso = 0.042f * currentBinauralLevel * pulse * sin(binPhaseL).toFloat()
                    l += iso
                    r += iso
                }
            }

            // Optional pure solfeggio drone when explicitly selected
            if (m.tone != 0) {
                tonePhase += tau * m.tone / RATE
                beatPhase += tau * (m.tone + m.beat) / RATE
                val toneGain = 0.026f * currentBinauralLevel.coerceAtLeast(0.25f)
                if (m.headphonesConnected) {
                    l += toneGain * sin(tonePhase).toFloat()
                    r += toneGain * sin(beatPhase).toFloat()
                } else {
                    val mono = toneGain * 0.5f * (sin(tonePhase).toFloat() + sin(beatPhase).toFloat())
                    l += mono
                    r += mono
                }
            }

            volume += (m.volume - volume) * 0.0004f
            // Exponential smooth fade-out tail (default 30s) at end of timed sessions
            val tailRatio = ((remaining - frame).coerceAtLeast(0L) / fadeFrames).coerceIn(0f, 1f)
            val tailGain = if (tailRatio < 1f) (1f - exp(-3.2f * tailRatio)) / (1f - exp(-3.2f)) else 1f
            val gain = volume * tailGain

            val left = (tanh(l * gain * 1.55f) * 30700f).toInt()
            val right = (tanh(r * gain * 1.55f) * 30700f).toInt()
            out[pos++] = left.toByte()
            out[pos++] = (left shr 8).toByte()
            out[pos++] = right.toByte()
            out[pos++] = (right shr 8).toByte()
            counter++
        }
    }
}

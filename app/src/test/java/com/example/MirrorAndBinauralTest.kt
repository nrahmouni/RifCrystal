package com.example

import androidx.compose.ui.geometry.Offset
import com.example.audio.Ears
import com.example.audio.Mix
import com.example.audio.RATE
import com.example.audio.Score
import com.example.audio.SoundPresets
import com.example.audio.StoneDna
import com.example.domain.Breath
import com.example.domain.CuratedLines
import com.example.domain.EmotionalState
import com.example.domain.MirrorEntry
import com.example.domain.MirrorEvolution
import com.example.domain.Rite
import com.example.genesis.Palm
import com.example.genesis.PalmAccumulator
import com.example.genesis.computeAffinity
import com.example.genesis.computePalmReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MirrorAndBinauralTest {

    private fun loadEars(): Ears {
        val asset = File("src/main/assets/ears.pcm")
        val resolved = if (asset.exists()) asset else File("app/src/main/assets/ears.pcm")
        return Ears(resolved.readBytes())
    }

    @Test
    fun mirrorEvolutionRewardsRecoveryWithoutPunishingMissedDays() {
        val baseDay = 20000L
        val entries = listOf(
            MirrorEntry(baseDay, 1000L, EmotionalState.PESO, 0.8f),
            MirrorEntry(baseDay + 1, 2000L, EmotionalState.CALMA, 0.7f, lightNote = "Aire quieto"),
            MirrorEntry(baseDay + 20, 3000L, EmotionalState.TORMENTA, 0.9f),
            MirrorEntry(baseDay + 21, 4000L, EmotionalState.ALEGRIA, 0.85f)
        )
        val profile = MirrorEvolution.compute(entries, todayEpochDay = baseDay + 21)
        assertEquals(4, profile.totalDays)
        assertEquals(2, profile.heavyToCalmTransitions)
        assertEquals(1, profile.capsuleCount)
        assertTrue(profile.kintsugiLevel in 0.25f..1.0f)
        assertTrue(profile.clarityLevel in 0.32f..1.0f)

        // Skipping 150 days later MUST NOT reduce accumulated Kintsugi or clarity
        val muchLater = MirrorEvolution.compute(entries, todayEpochDay = baseDay + 170)
        assertEquals(profile.kintsugiLevel, muchLater.kintsugiLevel, 0.0001f)
        assertEquals(profile.clarityLevel, muchLater.clarityLevel, 0.0001f)
        assertEquals(7, muchLater.lastSevenColors.size)
    }

    @Test
    fun curatedLinesAvoidImmediateRepetitionAndStayPoetic() {
        val recent = mutableListOf<String>()
        val pickedIds = mutableSetOf<String>()
        repeat(4) {
            val line = CuratedLines.pick(EmotionalState.CALMA, hour = 8, month = 4, recentIds = recent)
            assertTrue(line.text.isNotBlank())
            assertFalse("Repeated line too soon: ${line.id}", line.id in recent)
            recent.add(line.id)
            pickedIds.add(line.id)
        }
        assertTrue(pickedIds.size >= 3)
    }

    @Test
    fun newSanctuaryRitesExistAndBreathStaysValid() {
        assertTrue(Rite.ANCHOR in Rite.entries)
        assertTrue(Rite.LANTERN in Rite.entries)
        val b = Breath(elapsedMs = 4500L, duration = 60000L)
        assertTrue(b.amplitude in 0f..1f)
        assertFalse(b.inhale)
    }

    @Test
    fun scoreSupportsModalDnaDeterminismAndBinauralProgression() {
        val ears = loadEars()
        val dnaCalm = StoneDna(
            systemOrdinal = 0,
            mohs = 7f,
            kintsugi = 0.6f,
            emotionOrdinal = EmotionalState.CALMA.scaleModeIndex,
            binauralStartHz = 10f,
            binauralTargetHz = 4f,
            sessionMinutes = 1
        )
        val dnaStorm = dnaCalm.copy(
            emotionOrdinal = EmotionalState.TORMENTA.scaleModeIndex,
            binauralStartHz = 12f,
            binauralTargetHz = 5f
        )

        // Determinism in Original (live = false) mode regardless of hour
        val a = ByteArray(4096)
        val b = ByteArray(4096)
        Score(42, 146f, ears, dnaCalm).render(a, 0, 1024, Mix(live = false, hour = 2))
        Score(42, 146f, ears, dnaCalm).render(b, 0, 1024, Mix(live = false, hour = 14))
        assertTrue(a.contentEquals(b))

        // Different stone emotional DNA yields distinct audio
        val c = ByteArray(4096)
        Score(42, 146f, ears, dnaStorm).render(c, 0, 1024, Mix(live = false, hour = 14))
        assertFalse(a.contentEquals(c))

        // Binaural ΔHz glides downward over time toward binauralTargetHz
        val glide = Score(42, 146f, ears, dnaCalm)
        val startBeat = glide.activeBeatHz()
        val buf = ByteArray(1024 * 4)
        repeat(60) {
            glide.render(buf, 0, 1024, Mix(live = true, headphonesConnected = true))
        }
        assertTrue("Expected ΔHz to decrease from $startBeat, got ${glide.activeBeatHz()}", glide.activeBeatHz() < startBeat)

        // Speaker fallback (headphonesConnected = false) produces non-silent stereo equal-power isochronic output
        val spk = ByteArray(4096)
        Score(99, 174f, ears, dnaCalm).render(
            spk,
            0,
            1024,
            Mix(live = false, space = com.example.audio.Space.STEREO, headphonesConnected = false, musicLevel = 0f, natureLevel = 0f, binauralLevel = 1f)
        )
        val shorts = ByteBuffer.wrap(spk).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        var energy = 0L
        var maxDiffLR = 0
        for (i in 0 until 1024) {
            val l = shorts.get(i * 2).toInt()
            val r = shorts.get(i * 2 + 1).toInt()
            energy += kotlin.math.abs(l) + kotlin.math.abs(r)
            maxDiffLR = maxOf(maxDiffLR, kotlin.math.abs(l - r))
        }
        assertTrue("Isochronic pulse should be audible", energy > 1000L)
        assertEquals("Pure isochronic channel should be balanced mono", 0, maxDiffLR)
        assertTrue(RATE == 44100)
    }

    @Test
    fun palmAccumulatorTrimsOutliersAndComputesHonestAffinity() {
        val acc = PalmAccumulator(targetFrames = 7)
        val basePoints = List(21) { Offset(it * 0.02f, it * 0.01f) }
        val cleanGenes = listOf(120, 140, 150, 142, 118, 160, 80, 95, 110, 88, 130)
        // Insert 5 clean frames + 2 slight outliers (trimmed median must ignore outliers)
        acc.add(Palm(basePoints, List(11) { 10 }))
        repeat(5) { acc.add(Palm(basePoints, cleanGenes)) }
        acc.add(Palm(basePoints, List(11) { 250 }))

        assertTrue(acc.isReady())
        val fused = acc.fuse()
        assertNotNull(fused)
        assertEquals(cleanGenes, fused!!.genes)
        assertNotNull(fused.reading)

        val reading = computePalmReading(cleanGenes, confidence = 91)
        assertTrue(reading.openness in 0..100)
        assertTrue(reading.symmetry in 0..100)
        assertTrue(reading.summary.isNotBlank())

        assertEquals(100, computeAffinity(cleanGenes, cleanGenes))
        val different = List(11) { if (it < 6) 240 else 10 }
        val low = computeAffinity(cleanGenes, different)
        assertTrue("Different palm should score noticeably lower, got $low", low < 60)
        assertNotEquals(100, low)
    }

    @Test
    fun soundPresetsExposeThousandUniqueCalmConfigurations() {
        val ids = mutableSetOf<Int>()
        val names = mutableSetOf<String>()
        for (id in 1..SoundPresets.TOTAL_COUNT) {
            val p = SoundPresets.get(id)
            assertEquals(id, p.id)
            assertEquals(id, SoundPresets.idFrom(p.atmosphereIdx, p.scaleIdx, p.cadenceIdx))
            assertTrue("BPM floor out of calm range for preset $id", p.bpmFloor in 30f..74f)
            assertTrue("BPM max out of calm range for preset $id", (p.bpmFloor + p.bpmSpan) in 32f..76f)
            assertTrue("Warmth out of range", p.warmth in 0.4f..1.0f)
            assertTrue("Scale mode invalid", p.scoreScaleMode in 0..6)
            ids.add(p.id)
            names.add(p.name)
        }
        assertEquals(1000, ids.size)
        assertEquals(1000, names.size)

        val s1 = SoundPresets.forStone("quartz-amethyst-01", systemOrdinal = 2, emotionOrdinal = 0)
        val s2 = SoundPresets.forStone("quartz-amethyst-01", systemOrdinal = 2, emotionOrdinal = 0)
        assertEquals(s1.id, s2.id)
        val random = SoundPresets.randomPeaceful(12345)
        assertTrue(random.id in 1..1000)
    }

    @Test
    fun scoreReactsSmoothlyToPresetsAndStoneInteractionsWithoutClipping() {
        val ears = loadEars()
        val dna = StoneDna(
            systemOrdinal = 0,
            mohs = 7f,
            kintsugi = 0.5f,
            emotionOrdinal = EmotionalState.CALMA.scaleModeIndex,
            binauralStartHz = 9f,
            binauralTargetHz = 5f,
            sessionMinutes = 2
        )

        val idle = ByteArray(1024 * 4)
        val active = ByteArray(1024 * 4)
        val presetA = SoundPresets.idFrom(atmosphereIdx = 0, scaleIdx = 1, cadenceIdx = 0)
        val presetB = SoundPresets.idFrom(atmosphereIdx = 5, scaleIdx = 9, cadenceIdx = 8)

        Score(77, 174f, ears, dna).render(
            idle, 0, 1024,
            Mix(live = false, presetId = presetA, interactionEnergy = 0f, interactionAccent = 0f)
        )
        Score(77, 174f, ears, dna).render(
            active, 0, 1024,
            Mix(live = false, presetId = presetA, interactionEnergy = 0.9f, interactionAccent = 1.0f, interactionPitchHint = 0.7f)
        )
        assertFalse("Stone interaction should modulate audio output", idle.contentEquals(active))

        val altPreset = ByteArray(1024 * 4)
        Score(77, 174f, ears, dna).render(
            altPreset, 0, 1024,
            Mix(live = false, presetId = presetB, interactionEnergy = 0f, interactionAccent = 0f)
        )
        assertFalse("Different presets should produce distinct audio", idle.contentEquals(altPreset))

        // Verify no clipping and non-silence in active render
        val shorts = ByteBuffer.wrap(active).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        var energy = 0L
        var maxAbs = 0
        for (i in 0 until shorts.remaining()) {
            val v = kotlin.math.abs(shorts.get(i).toInt())
            energy += v
            if (v > maxAbs) maxAbs = v
        }
        assertTrue("Active render should be audible", energy > 1000L)
        assertTrue("Active render must stay within 16-bit PCM bounds", maxAbs <= 32767)
    }
}

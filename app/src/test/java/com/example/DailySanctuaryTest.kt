package com.example

import androidx.compose.ui.geometry.Offset
import com.example.audio.LoopQuantizer
import com.example.domain.Breath
import com.example.domain.CircadianMoment
import com.example.domain.EvolutionEngine
import com.example.domain.GardenLayout
import com.example.domain.LoopLayer
import com.example.domain.NatureSoundMode
import com.example.domain.NobleSpecies
import com.example.domain.StoneCareState
import com.example.domain.StoneStage
import com.example.genesis.Palm
import com.example.genesis.PalmAccumulator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DailySanctuaryTest {

    @Test
    fun circadianMomentCoversAll24Hours() {
        for (hour in 0..23) {
            val moment = CircadianMoment.forHour(hour)
            assertNotNull(moment)
        }
        assertEquals(CircadianMoment.ALBA, CircadianMoment.forHour(7))
        assertEquals(CircadianMoment.FOCO, CircadianMoment.forHour(11))
        assertEquals(CircadianMoment.CALMA, CircadianMoment.forHour(17))
        assertEquals(CircadianMoment.NOCHE, CircadianMoment.forHour(22))
    }

    @Test
    fun evolutionUnlocksStagesAndRespectsUnlockedSelectionOnly() {
        val seed = EvolutionEngine.compute(
            calmMinutes = 0,
            journalGems = 0,
            savedLoops = 0,
            distinctDays = 0,
            heavyToCalmTransitions = 0,
            selectedStageOrdinal = StoneStage.RELIQUARY.ordinal,
            selectedSpeciesOrdinal = NobleSpecies.ALEXANDRITE.ordinal
        )
        assertEquals(StoneStage.SEED, seed.displayStage)
        assertEquals(0, seed.essence)

        val progressed = EvolutionEngine.compute(
            calmMinutes = 1200,
            journalGems = 30,
            savedLoops = 15,
            distinctDays = 20,
            heavyToCalmTransitions = 5,
            selectedStageOrdinal = StoneStage.LOTUS.ordinal,
            selectedSpeciesOrdinal = null
        )
        assertEquals(StoneStage.RELIQUARY, progressed.unlockedStage)
        assertEquals(StoneStage.LOTUS, progressed.displayStage)
        assertTrue(progressed.essence >= StoneStage.RELIQUARY.requiredEssence)
        assertEquals(NobleSpecies.entries.size, NobleSpecies.entries.count { progressed.essence >= it.requiredEssence })
    }

    @Test
    fun breathTwoStageInhaleTriggersSecondSipAndSmoothExhale() {
        val first = Breath(elapsedMs = 1200L, duration = 60_000L, rise = 4000, fall = 6000, twoStageInhale = true)
        assertTrue(first.inhale)
        assertFalse(first.secondSip)

        val second = Breath(elapsedMs = 3200L, duration = 60_000L, rise = 4000, fall = 6000, twoStageInhale = true)
        assertTrue(second.inhale)
        assertTrue(second.secondSip)
        assertTrue(second.amplitude >= first.amplitude)

        val exhaleMid = Breath(elapsedMs = 7000L, duration = 60_000L, rise = 4000, fall = 6000, twoStageInhale = true)
        assertFalse(exhaleMid.inhale)
        assertFalse(exhaleMid.secondSip)
        assertTrue(exhaleMid.amplitude in 0f..1f)
    }

    @Test
    fun loopQuantizerSnapsAndManagesLayers() {
        val interval = LoopQuantizer.stepIntervalMs(1)
        assertTrue(interval in 320L..950L)

        val added = LoopQuantizer.addOrReplace(emptyList(), step = 4, layer = LoopLayer.STRIKE, pitchMult = 1.48f, velocity = 0.8f)
        assertEquals(1, added.size)

        val replaced = LoopQuantizer.addOrReplace(added, step = 4, layer = LoopLayer.STRIKE, pitchMult = 1.48f, velocity = 0.5f)
        assertEquals(1, replaced.size)
        assertEquals(0.5f, replaced.first().velocity, 0.001f)

        val active = LoopQuantizer.eventsAtStep(replaced, emptySet(), step = 4)
        assertEquals(1, active.size)
        val muted = LoopQuantizer.eventsAtStep(replaced, setOf(LoopLayer.STRIKE), step = 4)
        assertTrue(muted.isEmpty())

        val seeded = LoopQuantizer.seedGentleLoop(1)
        assertTrue(seeded.events.isNotEmpty())
    }

    @Test
    fun gardenLayoutAndClockFormattingAreBounded() {
        val seen = mutableListOf<Pair<Float, Float>>()
        for (i in 0 until 20) {
            val offset = GardenLayout.slotOffset(i, 20)
            assertTrue(abs(offset.x) <= 1f)
            assertTrue(abs(offset.y) <= 1f)
            seen.forEach { (px, py) ->
                val dist = kotlin.math.hypot(offset.x - px, offset.y - py)
                assertTrue(dist > 0.02f)
            }
            seen.add(offset.x to offset.y)
        }
        assertEquals("00:00", GardenLayout.formatClock(0))
        assertEquals("03:05", GardenLayout.formatClock(185))
        assertEquals("60:00", GardenLayout.formatClock(3600))
    }

    @Test
    fun palmAccumulatorFusesTwoFramesQuickly() {
        val acc = PalmAccumulator(targetFrames = 2)
        val pts = List(21) { Offset(it * 0.02f, it * 0.01f) }
        val p1 = Palm(pts, List(11) { 120 + it })
        val p2 = Palm(pts, List(11) { 124 + it })
        assertTrue(acc.add(p1))
        assertFalse(acc.isReady())
        assertTrue(acc.add(p2))
        assertTrue(acc.isReady())
        val fused = acc.fuse()
        assertNotNull(fused)
        assertEquals(11, fused!!.genes.size)
    }

    @Test
    fun stoneCareCompletesAndBlossomsCleanly() {
        val initial = StoneCareState(natureMode = NatureSoundMode.BIRDS)
        assertFalse(initial.isComplete)
        val progressed = initial.withClean(100).withPolish(100).withTransform(100)
        assertTrue(progressed.isComplete)
        assertEquals(1f, progressed.totalProgress, 0.001f)

        val blossomed = progressed.blossomNext()
        assertEquals(0, blossomed.cleanPct)
        assertEquals(0, blossomed.polishPct)
        assertEquals(0, blossomed.transformPct)
        assertEquals(1, blossomed.blossomCount)
        assertEquals(NatureSoundMode.BIRDS, blossomed.natureMode)
    }
}

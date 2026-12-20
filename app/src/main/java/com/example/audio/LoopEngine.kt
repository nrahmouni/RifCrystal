package com.example.audio

import com.example.domain.CrystalLoop
import com.example.domain.LoopEvent
import com.example.domain.LoopLayer

/**
 * Pure 16-step quantized crystal loop helper.
 * Snaps user gestures (strike, bow, cleave shard, water drop) onto a serene
 * harmonic scale so every recorded loop always sounds musical and peaceful.
 */
object LoopQuantizer {
    const val STEP_COUNT = 16

    /** Peaceful just-intonation intervals relative to the stone's fundamental. */
    private val scaleRatios = floatArrayOf(1.0f, 1.125f, 1.25f, 1.5f, 1.667f, 2.0f)

    fun quantizePitch(rawRatio: Float): Float {
        var best = scaleRatios[0]
        var bestDist = kotlin.math.abs(rawRatio - best)
        for (i in 1 until scaleRatios.size) {
            val d = kotlin.math.abs(rawRatio - scaleRatios[i])
            if (d < bestDist) {
                bestDist = d
                best = scaleRatios[i]
            }
        }
        return best
    }

    /** Computes step duration in ms from the active sound preset's calm BPM. */
    fun stepIntervalMs(presetId: Int): Long {
        val preset = SoundPresets.get(presetId)
        val bpm = (preset.bpmFloor + preset.bpmSpan * 0.45f).coerceIn(34f, 72f)
        // Quarter-note beat subdivided in half (eighth notes) for graceful motion.
        return (60_000f / bpm / 2f).toLong().coerceIn(320L, 950L)
    }

    fun addOrReplace(
        events: List<LoopEvent>,
        step: Int,
        layer: LoopLayer,
        pitchMult: Float,
        velocity: Float = 0.65f
    ): List<LoopEvent> {
        val safeStep = step.coerceIn(0, STEP_COUNT - 1)
        val snapped = LoopEvent(
            step = safeStep,
            layer = layer,
            pitchMult = quantizePitch(pitchMult),
            velocity = velocity.coerceIn(0.2f, 0.9f)
        )
        return (events.filterNot { it.step == safeStep && it.layer == layer } + snapped)
            .sortedWith(compareBy<LoopEvent> { it.step }.thenBy { it.layer.ordinal })
            .take(64)
    }

    fun eventsAtStep(
        events: List<LoopEvent>,
        mutedLayers: Set<LoopLayer>,
        step: Int
    ): List<LoopEvent> {
        val safeStep = step.coerceIn(0, STEP_COUNT - 1)
        return events.filter { it.step == safeStep && it.layer !in mutedLayers }
    }

    fun clearLayer(events: List<LoopEvent>, layer: LoopLayer): List<LoopEvent> =
        events.filterNot { it.layer == layer }

    /** Creates a gentle ambient crystal-drop pattern so users can start listening in one tap. */
    fun seedGentleLoop(presetId: Int): CrystalLoop = CrystalLoop(
        id = "loop_seed_${System.currentTimeMillis()}",
        name = "Brisa de inicio",
        presetId = presetId,
        events = listOf(
            LoopEvent(0, LoopLayer.STRIKE, 1.0f, 0.56f),
            LoopEvent(4, LoopLayer.DROP, 1.5f, 0.42f),
            LoopEvent(8, LoopLayer.BOW, 1.25f, 0.48f),
            LoopEvent(12, LoopLayer.SHARD, 2.0f, 0.36f)
        )
    )
}

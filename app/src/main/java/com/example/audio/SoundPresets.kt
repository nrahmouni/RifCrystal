package com.example.audio

import kotlin.math.abs

/**
 * Combinatorial library of 1,000 unique, peaceful sound sanctuary configurations
 * (10 atmospheres × 10 modal scales/tunings × 10 rhythmic cadences = 1,000 presets).
 * Every preset stays gentle, harmonic, and non-aggressive.
 */
data class SoundPreset(
    val id: Int, // 1..1000
    val name: String,
    val atmosphereIdx: Int, // 0..9
    val scaleIdx: Int,      // 0..9
    val cadenceIdx: Int,    // 0..9
    val space: Space,
    val tuning: Int,
    val justIntonation: Boolean,
    val bpmFloor: Float,
    val bpmSpan: Float,
    val musicLevel: Float,
    val binauralLevel: Float,
    val natureLevel: Float,
    val binauralStartHz: Float,
    val binauralTargetHz: Float,
    val motion: Float,
    val warmth: Float, // 0..1 controls low-pass gentleness & overtone softness
    val scoreScaleMode: Int // maps into Score.modesSemitones (0..6)
)

object SoundPresets {
    const val TOTAL_COUNT = 1000

    data class AtmosphereDef(
        val label: String,
        val space: Space,
        val music: Float,
        val binaural: Float,
        val nature: Float,
        val motion: Float,
        val warmth: Float
    )

    data class ScaleDef(
        val label: String,
        val scoreMode: Int,
        val tuning: Int,
        val just: Boolean,
        val startHz: Float,
        val targetHz: Float
    )

    data class CadenceDef(
        val label: String,
        val bpmFloor: Float,
        val bpmSpan: Float
    )

    val atmospheres = listOf(
        AtmosphereDef("Niebla de jade", Space.WOODS, 0.82f, 0.42f, 0.48f, 0.45f, 0.72f),
        AtmosphereDef("Templo nocturno", Space.TEMPLE, 0.88f, 0.48f, 0.22f, 0.36f, 0.68f),
        AtmosphereDef("Marea tibia", Space.OCEAN, 0.78f, 0.44f, 0.62f, 0.30f, 0.82f),
        AtmosphereDef("Órbita de cuarzo", Space.ORBIT, 0.85f, 0.50f, 0.28f, 0.65f, 0.58f),
        AtmosphereDef("Cámara interior", Space.GEM, 0.90f, 0.46f, 0.16f, 0.52f, 0.64f),
        AtmosphereDef("Santuario del sueño", Space.SLEEP, 0.72f, 0.52f, 0.34f, 0.18f, 0.90f),
        AtmosphereDef("Lluvia de ámbar", Space.WOODS, 0.80f, 0.38f, 0.58f, 0.40f, 0.76f),
        AtmosphereDef("Velo lunar", Space.ORBIT, 0.84f, 0.45f, 0.30f, 0.42f, 0.74f),
        AtmosphereDef("Brisa dorada", Space.STEREO, 0.86f, 0.40f, 0.32f, 0.25f, 0.66f),
        AtmosphereDef("Jardín silencioso", Space.TEMPLE, 0.76f, 0.42f, 0.46f, 0.28f, 0.80f)
    )

    val scales = listOf(
        ScaleDef("Lidia serena 432", 0, 432, false, 9.0f, 7.5f),
        ScaleDef("Pentatónica pura", 1, 440, false, 10.0f, 8.5f),
        ScaleDef("Mixolidia cálida", 2, 432, true, 8.5f, 9.2f),
        ScaleDef("Suspendida justa", 3, 432, true, 9.5f, 8.0f),
        ScaleDef("Dórica profunda", 4, 432, false, 8.2f, 6.0f),
        ScaleDef("Hirajoshi quieto", 5, 432, true, 6.5f, 3.0f),
        ScaleDef("Raíz menor 432", 6, 432, false, 8.0f, 6.5f),
        ScaleDef("Lidia cristalina", 0, 440, true, 10.5f, 8.0f),
        ScaleDef("Aurora mayor", 1, 432, true, 10.0f, 11.0f),
        ScaleDef("Descanso delta", 5, 432, false, 5.5f, 2.2f)
    )

    val cadences = listOf(
        CadenceDef("Susurro lento", 32f, 12f),
        CadenceDef("Respiración honda", 36f, 14f),
        CadenceDef("Marea suave", 40f, 16f),
        CadenceDef("Paso sereno", 44f, 18f),
        CadenceDef("Flujo medio", 48f, 20f),
        CadenceDef("Pulso de alba", 52f, 18f),
        CadenceDef("Gota tranquila", 38f, 22f),
        CadenceDef("Cuna astral", 34f, 10f),
        CadenceDef("Brisa ágil", 56f, 16f),
        CadenceDef("Velo continuo", 42f, 12f)
    )

    fun idFrom(atmosphereIdx: Int, scaleIdx: Int, cadenceIdx: Int): Int {
        val a = atmosphereIdx.coerceIn(0, 9)
        val s = scaleIdx.coerceIn(0, 9)
        val c = cadenceIdx.coerceIn(0, 9)
        return a * 100 + s * 10 + c + 1
    }

    fun get(id: Int): SoundPreset {
        val safeId = id.coerceIn(1, TOTAL_COUNT)
        val zero = safeId - 1
        val aIdx = (zero / 100) % 10
        val sIdx = (zero / 10) % 10
        val cIdx = zero % 10
        val atm = atmospheres[aIdx]
        val sc = scales[sIdx]
        val cad = cadences[cIdx]
        return SoundPreset(
            id = safeId,
            name = "${atm.label} · ${sc.label} · ${cad.label}",
            atmosphereIdx = aIdx,
            scaleIdx = sIdx,
            cadenceIdx = cIdx,
            space = atm.space,
            tuning = sc.tuning,
            justIntonation = sc.just,
            bpmFloor = cad.bpmFloor,
            bpmSpan = cad.bpmSpan,
            musicLevel = atm.music,
            binauralLevel = atm.binaural,
            natureLevel = atm.nature,
            binauralStartHz = sc.startHz,
            binauralTargetHz = sc.targetHz,
            motion = atm.motion,
            warmth = atm.warmth,
            scoreScaleMode = sc.scoreMode
        )
    }

    /** Picks a deterministic, harmonious preset tailored to a specific stone's identity. */
    fun forStone(specimenId: String, systemOrdinal: Int, emotionOrdinal: Int = -1): SoundPreset {
        val h = abs(specimenId.hashCode())
        val aIdx = (h + systemOrdinal * 3) % 10
        val sIdx = if (emotionOrdinal in 0..7) {
            emotionOrdinal % 10
        } else {
            (systemOrdinal * 2 + (h / 7)) % 10
        }
        val cIdx = ((h / 17) + systemOrdinal) % 10
        return get(idFrom(aIdx, sIdx, cIdx))
    }

    fun randomPeaceful(seed: Int): SoundPreset =
        get((abs(seed * 7919 + 104729) % TOTAL_COUNT) + 1)
}

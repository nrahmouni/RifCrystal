package com.example.domain

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import kotlin.math.abs

/**
 * Eight single-word emotional states powering Phonolith's silent Mirror.
 * Every parameter modulates light, motion, breathing cadence, and binaural music
 * without clinical labels or numeric mood scores.
 */
enum class EmotionalState(
    val label: String,
    val poeticTag: String,
    val tintArgb: Long,
    val suggestedWorld: ChamberBackdrop,
    val suggestedRite: Rite,
    val orbitSpeedMultiplier: Float,
    val elevationOffset: Float,
    val dispersionFactor: Float,
    val breathRiseSec: Int,
    val breathFallSec: Int,
    val binauralStartHz: Float,
    val binauralTargetHz: Float,
    val scaleModeIndex: Int,
    val isHeavy: Boolean
) {
    CALMA(
        label = "Calma",
        poeticTag = "Aire quieto · luz serena",
        tintArgb = 0xFF8ABFA8,
        suggestedWorld = ChamberBackdrop.EDEN,
        suggestedRite = Rite.BREATH,
        orbitSpeedMultiplier = 0.58f,
        elevationOffset = 0.03f,
        dispersionFactor = 0.85f,
        breathRiseSec = 4,
        breathFallSec = 6,
        binauralStartHz = 9.0f,
        binauralTargetHz = 8.0f,
        scaleModeIndex = 0, // Lydian calm
        isHeavy = false
    ),
    ALEGRIA(
        label = "Alegría",
        poeticTag = "Claridad alta · prisma vivo",
        tintArgb = 0xFFE8BF7A,
        suggestedWorld = ChamberBackdrop.AUREA,
        suggestedRite = Rite.BLOOM,
        orbitSpeedMultiplier = 1.05f,
        elevationOffset = 0.08f,
        dispersionFactor = 1.38f,
        breathRiseSec = 4,
        breathFallSec = 4,
        binauralStartHz = 10.5f,
        binauralTargetHz = 12.0f,
        scaleModeIndex = 1, // Bright major pentatonic
        isHeavy = false
    ),
    GRATITUD(
        label = "Gratitud",
        poeticTag = "Calidez dorada · raíz clara",
        tintArgb = 0xFFC99B72,
        suggestedWorld = ChamberBackdrop.SOLAR_CORONA,
        suggestedRite = Rite.GARDEN,
        orbitSpeedMultiplier = 0.72f,
        elevationOffset = 0.05f,
        dispersionFactor = 1.15f,
        breathRiseSec = 4,
        breathFallSec = 5,
        binauralStartHz = 8.5f,
        binauralTargetHz = 9.5f,
        scaleModeIndex = 2, // Warm mixolydian
        isHeavy = false
    ),
    CHISPA(
        label = "Chispa",
        poeticTag = "Destello ágil · horizonte abierto",
        tintArgb = 0xFFC99BF9,
        suggestedWorld = ChamberBackdrop.DEEP_NEBULA,
        suggestedRite = Rite.STARS,
        orbitSpeedMultiplier = 1.18f,
        elevationOffset = 0.09f,
        dispersionFactor = 1.48f,
        breathRiseSec = 3,
        breathFallSec = 4,
        binauralStartHz = 11.5f,
        binauralTargetHz = 13.0f,
        scaleModeIndex = 3, // Luminous suspended
        isHeavy = false
    ),
    BRUMA(
        label = "Bruma",
        poeticTag = "Luz velada · paso suave",
        tintArgb = 0xFF8C9BB8,
        suggestedWorld = ChamberBackdrop.LUNAR_BASALT,
        suggestedRite = Rite.ORBIT,
        orbitSpeedMultiplier = 0.42f,
        elevationOffset = -0.02f,
        dispersionFactor = 0.62f,
        breathRiseSec = 4,
        breathFallSec = 6,
        binauralStartHz = 9.0f,
        binauralTargetHz = 6.5f,
        scaleModeIndex = 4, // Gentle dorian
        isHeavy = true
    ),
    CANSANCIO(
        label = "Cansancio",
        poeticTag = "Penumbra tibia · reposo hondo",
        tintArgb = 0xFF9C7B63,
        suggestedWorld = ChamberBackdrop.LUNAR_BASALT,
        suggestedRite = Rite.NIGHT,
        orbitSpeedMultiplier = 0.28f,
        elevationOffset = -0.06f,
        dispersionFactor = 0.45f,
        breathRiseSec = 4,
        breathFallSec = 7,
        binauralStartHz = 6.0f,
        binauralTargetHz = 2.4f,
        scaleModeIndex = 5, // Soft hirajoshi rest
        isHeavy = true
    ),
    PESO(
        label = "Peso",
        poeticTag = "Roca serena · abrigo grave",
        tintArgb = 0xFF7B7396,
        suggestedWorld = ChamberBackdrop.AQUALIS,
        suggestedRite = Rite.RIVER,
        orbitSpeedMultiplier = 0.34f,
        elevationOffset = -0.08f,
        dispersionFactor = 0.55f,
        breathRiseSec = 4,
        breathFallSec = 6,
        binauralStartHz = 8.5f,
        binauralTargetHz = 6.8f,
        scaleModeIndex = 6, // Grounding minor pentatonic
        isHeavy = true
    ),
    TORMENTA(
        label = "Tormenta",
        poeticTag = "Bajar el pulso · anclar la luz",
        tintArgb = 0xFF6B84B0,
        suggestedWorld = ChamberBackdrop.ABYSSAL_VOID,
        suggestedRite = Rite.ANCHOR,
        orbitSpeedMultiplier = 0.48f,
        elevationOffset = -0.04f,
        dispersionFactor = 0.70f,
        breathRiseSec = 4,
        breathFallSec = 7,
        binauralStartHz = 12.0f,
        binauralTargetHz = 5.2f,
        scaleModeIndex = 4, // Stabilizing dorian
        isHeavy = true
    );

    val isLuminous: Boolean get() = !isHeavy

    companion object {
        fun defaultForHour(hour: Int): EmotionalState = when (hour) {
            in 5..9 -> CALMA
            in 10..16 -> GRATITUD
            in 17..20 -> CALMA
            else -> CANSANCIO
        }

        fun fromNameOrNull(name: String?): EmotionalState? =
            entries.firstOrNull { it.name == name }
    }
}

@Immutable
data class MirrorEntry(
    val epochDay: Long,
    val epochMs: Long,
    val state: EmotionalState,
    val intensity: Float = 0.65f,
    val customWord: String = "",
    val lightNote: String = "",
    val completedRite: String = ""
)

@Immutable
data class MirrorProfile(
    val totalDays: Int = 0,
    val totalVisits: Int = 0,
    val kintsugiLevel: Float = 0f,
    val clarityLevel: Float = 0.35f,
    val druzyGrowth: Float = 0f,
    val heavyToCalmTransitions: Int = 0,
    val capsuleCount: Int = 0,
    val lastSevenLights: List<Float> = List(7) { 0.18f },
    val lastSevenColors: List<Long> = List(7) { 0xFF3E3552 }
)

/**
 * Pure evolutionary mirror math.
 * Missed days NEVER reduce light or erase patina. Moving from heavy moments into
 * calm or gratitude deposits golden Kintsugi veins that remain as quiet strength.
 */
object MirrorEvolution {
    fun compute(
        entries: List<MirrorEntry>,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): MirrorProfile {
        if (entries.isEmpty()) return MirrorProfile()
        val ordered = entries.sortedBy { it.epochMs }
        val distinctDays = ordered.map { it.epochDay }.distinct().size
        var transitions = 0
        for (i in 1 until ordered.size) {
            if (ordered[i - 1].state.isHeavy && ordered[i].state.isLuminous) {
                transitions++
            }
        }
        val luminousRatio = ordered.takeLast(21).count { it.state.isLuminous }.toFloat() /
            ordered.takeLast(21).size.coerceAtLeast(1)
        val capsules = ordered.count { it.lightNote.isNotBlank() }

        // Kintsugi grows steadily when heaviness is met with return & calm
        val kintsugi = ((transitions * 0.16f) + (capsules * 0.05f) + (distinctDays * 0.015f))
            .coerceIn(0f, 1f)
        // Clarity reflects accumulated balance without ever turning dark/punitive
        val clarity = (0.38f + luminousRatio * 0.42f + (distinctDays.coerceAtMost(30) / 30f) * 0.20f)
            .coerceIn(0.32f, 1f)
        // Small druzy growth markers mature gently with days spent
        val druzy = (distinctDays / 21f).coerceIn(0f, 1f)

        val lights = MutableList(7) { 0.16f }
        val colors = MutableList(7) { 0xFF3A314C }
        for (offset in 0..6) {
            val day = todayEpochDay - (6 - offset)
            val dayEntries = ordered.filter { it.epochDay == day }
            if (dayEntries.isNotEmpty()) {
                val latest = dayEntries.last()
                lights[offset] = if (latest.state.isLuminous) {
                    (0.68f + latest.intensity * 0.30f).coerceIn(0.6f, 1f)
                } else {
                    (0.34f + latest.intensity * 0.24f).coerceIn(0.3f, 0.65f)
                }
                colors[offset] = latest.state.tintArgb
            }
        }

        return MirrorProfile(
            totalDays = distinctDays,
            totalVisits = ordered.size,
            kintsugiLevel = kintsugi,
            clarityLevel = clarity,
            druzyGrowth = druzy,
            heavyToCalmTransitions = transitions,
            capsuleCount = capsules,
            lastSevenLights = lights,
            lastSevenColors = colors
        )
    }

    fun greeting(lastVisitDay: Long?, todayEpochDay: Long, hour: Int): String = when {
        lastVisitDay == null -> "Una luz nueva"
        lastVisitDay == todayEpochDay -> when (hour) {
            in 5..11 -> "Vuelve la mañana"
            in 12..19 -> "Aquí sigues"
            else -> "Silencio cercano"
        }
        todayEpochDay - lastVisitDay == 1L -> "Otro día, tu luz"
        else -> "Tu piedra esperó"
    }
}

@Immutable
data class CuratedLine(
    val id: String,
    val text: String,
    val states: Set<EmotionalState>,
    val timeBand: String = "any", // any, dawn, day, night
    val season: String = "any"    // any, winter, spring, summer, autumn
)

/**
 * Curated literary Spanish micro-lines — zero clinical terms, zero harsh imperatives.
 * Anti-repetition keeps lines fresh across weeks.
 */
object CuratedLines {
    private val catalog = listOf(
        CuratedLine("c01", "No hay prisa en el cristal.", setOf(EmotionalState.CALMA, EmotionalState.PESO, EmotionalState.TORMENTA)),
        CuratedLine("c02", "Lo que pesa hoy también encuentra reposo.", setOf(EmotionalState.PESO, EmotionalState.CANSANCIO)),
        CuratedLine("c03", "Incluso la piedra recuerda la forma del agua.", setOf(EmotionalState.PESO, EmotionalState.BRUMA)),
        CuratedLine("c04", "Este aire quieto también te pertenece.", setOf(EmotionalState.CALMA, EmotionalState.GRATITUD)),
        CuratedLine("c05", "Guarda un instante de esta claridad.", setOf(EmotionalState.ALEGRIA, EmotionalState.GRATITUD, EmotionalState.CHISPA)),
        CuratedLine("c06", "La grieta por donde entra el oro permanece.", setOf(EmotionalState.PESO, EmotionalState.GRATITUD)),
        CuratedLine("c07", "La luz no empuja; simplemente se queda.", setOf(EmotionalState.TORMENTA, EmotionalState.BRUMA, EmotionalState.CANSANCIO)),
        CuratedLine("c08", "Una sola respiración cambia la temperatura del cuarto.", setOf(EmotionalState.TORMENTA, EmotionalState.CALMA)),
        CuratedLine("c09", "Hoy basta con estar aquí.", setOf(EmotionalState.CANSANCIO, EmotionalState.PESO), "night"),
        CuratedLine("c10", "El cielo oscuro hace visible cada destello.", setOf(EmotionalState.BRUMA, EmotionalState.CANSANCIO, EmotionalState.TORMENTA), "night"),
        CuratedLine("c11", "Que esta alegría tenga sitio donde reposar.", setOf(EmotionalState.ALEGRIA, EmotionalState.GRATITUD)),
        CuratedLine("c12", "Algo pequeño brilló hoy y merece quedarse.", setOf(EmotionalState.GRATITUD, EmotionalState.ALEGRIA)),
        CuratedLine("c13", "Toda tormenta cede al compás lento.", setOf(EmotionalState.TORMENTA)),
        CuratedLine("c14", "Deja caer los hombros como cae la nieve.", setOf(EmotionalState.TORMENTA, EmotionalState.CANSANCIO), "any", "winter"),
        CuratedLine("c15", "La bruma también dibuja paisajes serenos.", setOf(EmotionalState.BRUMA)),
        CuratedLine("c16", "Tu claridad de hoy sirve de faro para otro día.", setOf(EmotionalState.ALEGRIA, EmotionalState.CHISPA)),
        CuratedLine("c17", "Primera luz sobre la mesa vacía.", setOf(EmotionalState.CALMA, EmotionalState.CHISPA), "dawn"),
        CuratedLine("c18", "Descansar no detiene el crecimiento; lo prepara.", setOf(EmotionalState.CANSANCIO, EmotionalState.PESO)),
        CuratedLine("c19", "El color que eliges ahora te abriga.", setOf(EmotionalState.GRATITUD, EmotionalState.CALMA)),
        CuratedLine("c20", "Una chispa basta para abrir la mañana.", setOf(EmotionalState.CHISPA, EmotionalState.ALEGRIA), "dawn"),
        CuratedLine("c21", "Lo sereno dura más de lo que parece.", setOf(EmotionalState.CALMA, EmotionalState.GRATITUD)),
        CuratedLine("c22", "Hay días de raíz honda y días de rama abierta.", setOf(EmotionalState.PESO, EmotionalState.BRUMA, EmotionalState.ALEGRIA)),
        CuratedLine("c23", "El oro quieto nace de volver despacio.", setOf(EmotionalState.GRATITUD, EmotionalState.PESO)),
        CuratedLine("c24", "Deja que el sonido haga el trabajo difícil.", setOf(EmotionalState.TORMENTA, EmotionalState.CANSANCIO)),
        CuratedLine("c25", "Esta luz de tarde no pide nada.", setOf(EmotionalState.CALMA, EmotionalState.CANSANCIO), "day"),
        CuratedLine("c26", "Celebrar lo simple también es cuidarse.", setOf(EmotionalState.ALEGRIA, EmotionalState.GRATITUD)),
        CuratedLine("c27", "Como una hoja nueva, sin ruido.", setOf(EmotionalState.CALMA, EmotionalState.CHISPA), "any", "spring"),
        CuratedLine("c28", "Calor quieto, sombra fresca, horizonte largo.", setOf(EmotionalState.CALMA, EmotionalState.ALEGRIA), "any", "summer"),
        CuratedLine("c29", "Soltar es tan natural como el otoño.", setOf(EmotionalState.PESO, EmotionalState.BRUMA), "any", "autumn"),
        CuratedLine("c30", "La paz de esta hora cabe en la palma.", setOf(EmotionalState.CALMA, EmotionalState.GRATITUD)),
        CuratedLine("c31", "No hace falta resolver la noche entera; solo este aliento.", setOf(EmotionalState.TORMENTA, EmotionalState.CANSANCIO), "night"),
        CuratedLine("c32", "La música guarda lo que las palabras dejan fuera.", setOf(EmotionalState.BRUMA, EmotionalState.PESO, EmotionalState.CALMA))
    )

    fun pick(
        state: EmotionalState,
        hour: Int,
        month: Int,
        recentIds: List<String>
    ): CuratedLine {
        val band = when (hour) {
            in 5..10 -> "dawn"
            in 11..19 -> "day"
            else -> "night"
        }
        val season = when (month) {
            12, 1, 2 -> "winter"
            3, 4, 5 -> "spring"
            6, 7, 8 -> "summer"
            else -> "autumn"
        }
        val matchingState = catalog.filter { state in it.states }
        val fresh = matchingState.filter { it.id !in recentIds }.ifEmpty { matchingState }
        val seasonal = fresh.filter {
            (it.timeBand == "any" || it.timeBand == band) &&
                (it.season == "any" || it.season == season)
        }
        val pool = seasonal.ifEmpty { fresh }.ifEmpty { catalog }
        val idx = abs((state.ordinal * 7 + hour * 3 + month + recentIds.size * 5)) % pool.size
        return pool[idx]
    }
}

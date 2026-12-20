package com.example.domain

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The four circadian chapters that give Phonolith a meaningful daily arc
 * from morning calm through deep focus, creative play, and restful night.
 */
enum class CircadianMoment(
    val label: String,
    val title: String,
    val subtitle: String,
    val ctaLabel: String,
    val suggestedWorld: ChamberBackdrop,
    val defaultMinutes: Int,
    val warmUpSeconds: Int,
    val binauralStartHz: Float,
    val binauralTargetHz: Float,
    val tintArgb: Long
) {
    ALBA(
        label = "Alba",
        title = "Abre la mañana despacio",
        subtitle = "Suspiro cíclico de 5 minutos y una intención clara para hoy.",
        ctaLabel = "Suspiro del alba · 5 min",
        suggestedWorld = ChamberBackdrop.DAWN_OBSERVATORY,
        defaultMinutes = 5,
        warmUpSeconds = 0,
        binauralStartHz = 7.5f,
        binauralTargetHz = 10.5f,
        tintArgb = 0xFFE8BA72
    ),
    FOCO(
        label = "Foco",
        title = "Presencia honda sin ruido",
        subtitle = "Antesala sonora de 3 minutos antes del bloque para entrar en calma.",
        ctaLabel = "Iniciar bloque de foco",
        suggestedWorld = ChamberBackdrop.SELENITE_GREENHOUSE,
        defaultMinutes = 25,
        warmUpSeconds = 180,
        binauralStartHz = 10.0f,
        binauralTargetHz = 12.5f,
        tintArgb = 0xFF8CCFB8
    ),
    CALMA(
        label = "Calma",
        title = "Crea, toca y suelta el día",
        subtitle = "Teje un bucle cristalino de 4 capas o cristaliza una reflexión en tu jardín.",
        ctaLabel = "Abrir estudio creativo",
        suggestedWorld = ChamberBackdrop.OPAL_GROTTO,
        defaultMinutes = 15,
        warmUpSeconds = 0,
        binauralStartHz = 10.5f,
        binauralTargetHz = 7.8f,
        tintArgb = 0xFFC59BF5
    ),
    NOCHE(
        label = "Noche",
        title = "Luz baja y reposo lento",
        subtitle = "Farol cálido que se apaga contigo y sonido delta con fundido de 30 s.",
        ctaLabel = "Farol de sueño · 30 min",
        suggestedWorld = ChamberBackdrop.BASALT_WATER,
        defaultMinutes = 30,
        warmUpSeconds = 0,
        binauralStartHz = 6.2f,
        binauralTargetHz = 2.2f,
        tintArgb = 0xFFC48B5C
    );

    companion object {
        fun forHour(hour: Int): CircadianMoment = when (hour) {
            in 5..10 -> ALBA
            in 11..16 -> FOCO
            in 17..20 -> CALMA
            else -> NOCHE
        }
    }
}

/**
 * Seven cumulative 3D sculptural morphologies for the user's base hand stone.
 * Missed days NEVER regress or lock previously revealed forms.
 */
enum class StoneStage(
    val ordinalNumber: Int,
    val label: String,
    val description: String,
    val requiredEssence: Int
) {
    SEED(1, "Semilla en bruto", "Tu prisma basal tal como nació de tu mano.", 0),
    DRUSY(2, "Drusa naciente", "Puntas satélite que brotan alrededor de tu huella.", 15),
    CATHEDRAL(3, "Catedral biterminada", "Agujas dobles elevadas con simetría serena.", 45),
    GEODE(4, "Corazón geoda", "Cavidad mineral abierta con núcleo luminoso.", 95),
    JEWEL(5, "Talla alta joyería", "Octágono facetado con corona escalonada y fuego óptico.", 170),
    LOTUS(6, "Loto de selenita", "Corona radial fractal diseñada para descanso visual.", 275),
    RELIQUARY(7, "Relicario celestial", "Prisma flotante rodeado de anillos de oro y Kintsugi.", 420);

    companion object {
        fun fromOrdinalSafe(ordinal: Int): StoneStage =
            entries.getOrElse(ordinal.coerceIn(0, entries.lastIndex)) { SEED }
    }
}

/**
 * Nine noble mineral palettes/materials revealed as the base stone matures.
 * Alexandrite subtly shifts hue between day and night hours.
 */
enum class NobleSpecies(
    val label: String,
    val poeticNote: String,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val nightPrimaryArgb: Long,
    val nightSecondaryArgb: Long,
    val mohsOverride: Float,
    val requiredEssence: Int
) {
    NATURAL("Huella nativa", "El color original nacido de tu piedra base.", 0xFFC59BF5, 0xFFE8BA72, 0xFFC59BF5, 0xFFE8BA72, 7.0f, 0),
    SMOKY_OBSIDIAN("Obsidiana ahumada", "Refugio volcánico de calma profunda.", 0xFF6B657E, 0xFFC8A17A, 0xFF565169, 0xFFA88464, 6.2f, 10),
    ROYAL_AMETHYST("Amatista real", "Violeta translúcido de luz interior.", 0xFF9F6CE8, 0xFFE6C5F8, 0xFF834DC9, 0xFFCBA6EE, 7.0f, 35),
    POLAR_AQUAMARINE("Aguamarina polar", "Claridad de hielo y aire limpio.", 0xFF5AC2D6, 0xFFB8F0F8, 0xFF429EB8, 0xFF8AD8E8, 7.8f, 75),
    MOSS_EMERALD("Esmeralda de musgo", "Verde quieto de invernadero húmedo.", 0xFF3E9C77, 0xFFA8E2B4, 0xFF2D7A5B, 0xFF86C499, 7.8f, 125),
    WATERMELON_TOURMALINE("Turmalina sandía", "Corazón rosado abrazado por borde verde.", 0xFFE07EA2, 0xFF6BC29B, 0xFFC06186, 0xFF4F9D7A, 7.4f, 185),
    FIRE_OPAL("Ópalo de fuego", "Destello ámbar con iridiscencia viva.", 0xFFE88642, 0xFFFFD87D, 0xFFC96832, 0xFFE6AE5A, 6.5f, 250),
    ALEXANDRITE("Alejandrita cambiante", "Esmeralda bajo el día, amatista rubí de noche.", 0xFF3DA68F, 0xFF91D9C2, 0xFFA44B8A, 0xFFE089B4, 8.5f, 330),
    RUTILATED_GOLD("Cuarzo rutilado", "Transparencia pura tejida con hebras de oro.", 0xFFE8D8BE, 0xFFE5B34E, 0xFFCBB696, 0xFFD19A3A, 7.5f, 420);

    fun primaryForHour(hour: Int): Long = if (hour in 6..19) primaryArgb else nightPrimaryArgb
    fun secondaryForHour(hour: Int): Long = if (hour in 6..19) secondaryArgb else nightSecondaryArgb

    companion object {
        fun fromOrdinalSafe(ordinal: Int): NobleSpecies =
            entries.getOrElse(ordinal.coerceIn(0, entries.lastIndex)) { NATURAL }
    }
}

@Immutable
data class EvolutionState(
    val essence: Int = 0,
    val unlockedStage: StoneStage = StoneStage.SEED,
    val displayStage: StoneStage = StoneStage.SEED,
    val unlockedSpecies: NobleSpecies = NobleSpecies.NATURAL,
    val displaySpecies: NobleSpecies = NobleSpecies.NATURAL,
    val nextStage: StoneStage? = StoneStage.DRUSY,
    val progressToNextStage: Float = 0f,
    val calmMinutesTotal: Int = 0,
    val journalCount: Int = 0,
    val loopCount: Int = 0
)

/**
 * Pure cumulative evolution calculator.
 * Essence rewards calm presence, writing reflections, composing loops, and heavy-to-calm
 * transitions — NEVER streak length or daily punishment.
 */
object EvolutionEngine {
    fun compute(
        calmMinutes: Int,
        journalGems: Int,
        savedLoops: Int,
        distinctDays: Int,
        heavyToCalmTransitions: Int,
        selectedStageOrdinal: Int?,
        selectedSpeciesOrdinal: Int?
    ): EvolutionState {
        val essence = (
            calmMinutes.coerceAtLeast(0) * 1 +
                journalGems.coerceAtLeast(0) * 14 +
                savedLoops.coerceAtLeast(0) * 12 +
                distinctDays.coerceAtLeast(0) * 8 +
                heavyToCalmTransitions.coerceAtLeast(0) * 18
            ).coerceAtLeast(0)

        val unlockedStage = StoneStage.entries.lastOrNull { essence >= it.requiredEssence } ?: StoneStage.SEED
        val unlockedSpecies = NobleSpecies.entries.lastOrNull { essence >= it.requiredEssence } ?: NobleSpecies.NATURAL

        val displayStage = if (selectedStageOrdinal != null) {
            val picked = StoneStage.fromOrdinalSafe(selectedStageOrdinal)
            if (picked.requiredEssence <= essence) picked else unlockedStage
        } else unlockedStage

        val displaySpecies = if (selectedSpeciesOrdinal != null) {
            val picked = NobleSpecies.fromOrdinalSafe(selectedSpeciesOrdinal)
            if (picked.requiredEssence <= essence) picked else unlockedSpecies
        } else unlockedSpecies

        val nextIdx = unlockedStage.ordinal + 1
        val nextStage = StoneStage.entries.getOrNull(nextIdx)
        val progress = if (nextStage == null) {
            1f
        } else {
            val span = (nextStage.requiredEssence - unlockedStage.requiredEssence).coerceAtLeast(1)
            ((essence - unlockedStage.requiredEssence).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

        return EvolutionState(
            essence = essence,
            unlockedStage = unlockedStage,
            displayStage = displayStage,
            unlockedSpecies = unlockedSpecies,
            displaySpecies = displaySpecies,
            nextStage = nextStage,
            progressToNextStage = progress,
            calmMinutesTotal = calmMinutes.coerceAtLeast(0),
            journalCount = journalGems.coerceAtLeast(0),
            loopCount = savedLoops.coerceAtLeast(0)
        )
    }
}

@Immutable
data class FocusSessionState(
    val moment: CircadianMoment,
    val totalMinutes: Int,
    val warmUpSeconds: Int,
    val elapsedSeconds: Int = 0,
    val isPaused: Boolean = false
) {
    val totalSeconds: Int get() = (warmUpSeconds + totalMinutes * 60).coerceAtLeast(1)
    val inWarmUp: Boolean get() = elapsedSeconds < warmUpSeconds
    val progress: Float get() = (elapsedSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val remainingSeconds: Int get() = (totalSeconds - elapsedSeconds).coerceAtLeast(0)
}

enum class LoopLayer(val label: String, val pitchBase: Float, val tintArgb: Long) {
    STRIKE("Golpe", 1.0f, 0xFFE8BA72),
    BOW("Arco", 1.25f, 0xFFC59BF5),
    SHARD("Esquirla", 1.5f, 0xFF8CCFB8),
    DROP("Gota", 2.0f, 0xFF7CB8E8)
}

@Immutable
data class LoopEvent(
    val step: Int,          // 0..15 quantized step
    val layer: LoopLayer,
    val pitchMult: Float,
    val velocity: Float = 0.65f
)

@Immutable
data class CrystalLoop(
    val id: String,
    val name: String,
    val presetId: Int,
    val events: List<LoopEvent>,
    val mutedLayers: Set<LoopLayer> = emptySet(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class JournalGem(
    val id: String,
    val epochDay: Long,
    val createdAtMs: Long,
    val emotion: EmotionalState,
    val text: String,
    val specimenId: String = "",
    val isRelease: Boolean = false
)

@Immutable
data class SanctuarySchedule(
    val dawnEnabled: Boolean = false,
    val dawnHour: Int = 8,
    val dawnMinute: Int = 0,
    val nightEnabled: Boolean = false,
    val nightHour: Int = 22,
    val nightMinute: Int = 0
)

/**
 * Pure golden-angle phyllotaxis placement helper for the living mineral garden island.
 * Returns normalized (x, y) coordinates within [-1, 1] spiraling gracefully around (0, 0).
 */
object GardenLayout {
    private const val GOLDEN_ANGLE = 2.399963229728653

    fun slotOffset(index: Int, total: Int): Vec2 {
        val count = total.coerceAtLeast(1)
        val r = 0.24f + 0.64f * sqrt(((index + 0.65f) / (count + 0.65f)).coerceIn(0f, 1f))
        val angle = index * GOLDEN_ANGLE
        return Vec2(
            x = (cos(angle) * r).toFloat(),
            y = (sin(angle) * r * 0.68f).toFloat()
        )
    }

    /** Formats seconds as gentle mm:ss without visual jitter. */
    fun formatClock(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }
}

/** Gentle nature sound layers woven into crystal interactions in tune with the music. */
enum class NatureSoundMode(val label: String) {
    ALL("Todo vivo"),
    BIRDS("Aves"),
    DROPS("Gotas"),
    BREEZE("Brisa")
}

/**
 * Tracks relaxing care rituals on the active stone:
 * Limpiar (clean), Pulir (polish), and Transformar (transform).
 * Reaching 100 on all three awards a calm harmony blossom (+15 essence) and resets gracefully.
 */
@Immutable
data class StoneCareState(
    val cleanPct: Int = 0,
    val polishPct: Int = 0,
    val transformPct: Int = 0,
    val blossomCount: Int = 0,
    val natureMode: NatureSoundMode = NatureSoundMode.ALL
) {
    val totalProgress: Float
        get() = ((cleanPct + polishPct + transformPct) / 300f).coerceIn(0f, 1f)

    val isComplete: Boolean
        get() = cleanPct >= 100 && polishPct >= 100 && transformPct >= 100

    fun withClean(delta: Int = 10): StoneCareState =
        copy(cleanPct = (cleanPct + delta).coerceIn(0, 100))

    fun withPolish(delta: Int = 4): StoneCareState =
        copy(polishPct = (polishPct + delta).coerceIn(0, 100))

    fun withTransform(delta: Int = 25): StoneCareState =
        copy(transformPct = (transformPct + delta).coerceIn(0, 100))

    fun blossomNext(): StoneCareState =
        copy(
            cleanPct = 0,
            polishPct = 0,
            transformPct = 0,
            blossomCount = blossomCount + 1
        )
}

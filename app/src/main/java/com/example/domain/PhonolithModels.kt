package com.example.domain

import androidx.compose.runtime.Immutable

enum class CrystalSystem(
    val displayName: String,
    val vertexCount: Int,
    val symmetryCode: String,
    val baseInharmonicity: Float
) {
    HEXAGONAL("Hexagonal", 6, "6/mmm", 0.018f),
    TRIGONAL("Trigonal", 6, "3̄m", 0.025f),
    ORTHORHOMBIC("Ortorrómbico", 8, "mmm", 0.032f),
    CUBIC("Cúbico", 8, "m3̄m", 0.012f),
    MONOCLINIC("Monoclínico", 7, "2/m", 0.044f),
    TRICLINIC("Triclínico", 9, "1̄", 0.056f)
}

enum class ChamberBackdrop(
    val label: String,
    val shaderIndex: Int
) {
    DEEP_NEBULA("Astralis", 0),
    SOLAR_CORONA("Ignis", 1),
    LUNAR_BASALT("Lunaria", 2),
    ABYSSAL_VOID("Borealis", 3),
    EDEN("Eden", 4), AQUALIS("Aqualis", 5), AUREA("Aurea", 6), NATIVUS("Nativus", 7)
}

@Immutable
data class Vec2(
    val x: Float,
    val y: Float
)

@Immutable
data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float
)

@Immutable
data class MineralVein(
    val textFragment: String,
    val hueDegrees: Float,
    val saturation: Float,
    val lightness: Float,
    val argbColor: Long,
    val baseFrequencyHz: Float,
    val inclusionDensity: Float,
    val bandStart: Float,
    val bandEnd: Float
)

@Immutable
data class CleavagePlane(
    val angleRad: Float,
    val offsetFromCenter: Float,
    val millerIndex: String,
    val strength: Float
)

@Immutable
data class AcousticMode(
    val frequencyHz: Float,
    val amplitude: Float,
    val decayRate: Float,
    val chladniM: Int,
    val chladniN: Int
)

@Immutable
data class CrystalShard(
    val id: String,
    val polygon: List<Vec2>,
    val centroid: Vec2,
    val offsetX: Float,
    val offsetY: Float,
    val rotationRad: Float,
    val areaFraction: Float,
    val pitchMultiplier: Float,
    val solid: com.example.gl.CrystalMeshData? = null,
    val fragmentLabel: String,
    val veinIndex: Int,
    val energy: Float = 0f
)

@Immutable
data class PhonolithSpecimen(
    val id: String,
    val sourceText: String,
    val mineralName: String,
    val formula: String,
    val crystalSystem: CrystalSystem,
    val mohsHardness: Float,
    val fundamentalHz: Float,
    val consonanceScore: Float,
    val refractiveIndex: Float,
    val veins: List<MineralVein>,
    val outerPolygon: List<Vec2>,
    val cleavagePlanes: List<CleavagePlane>,
    val acousticModes: List<AcousticMode>,
    val primaryAccentArgb: Long,
    val secondaryAccentArgb: Long,
    val genes: List<Int> = emptyList(),
    val isHybrid: Boolean = false,
    val parentTexts: List<String> = emptyList(),
    val parentIds: List<String> = emptyList(),
    val forgePressureGpa: Float? = null,
    val forgeTempCelsius: Int? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class StudioTool {
    STRIKE,
    BOW,
    CLEAVE,
    ORBIT
}

@Immutable
data class ShockwaveEvent(
    val id: Long,
    val normalizedX: Float,
    val normalizedY: Float,
    val colorArgb: Long,
    val createdAtMs: Long,
    val intensity: Float
)

@Immutable
data class TiltVector(
    val x: Float = 0.25f,
    val y: Float = -0.35f,
    val z: Float = 0.85f,
    val shakeMagnitude: Float = 0f
)

enum class VaultViewMode {
    LIST,
    CONSTELLATION
}

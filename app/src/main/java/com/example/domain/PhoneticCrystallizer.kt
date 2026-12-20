package com.example.domain

import java.text.Normalizer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic phonetic-to-mineralogy & acoustic physics engine.
 * Maps linguistic phonology (vowel formants, plosives, fricatives, nasals, entropy, cadence)
 * into faceted crystalline geometry, cleavage planes, and lithophonic modal eigenfrequencies.
 */
object PhoneticCrystallizer {

    private val plosives = setOf('p', 't', 'k', 'b', 'd', 'g', 'c', 'q')
    private val fricatives = setOf('s', 'z', 'f', 'j', 'x', 'v', 'h', 'w')
    private val nasals = setOf('m', 'n')
    private val liquids = setOf('l', 'r', 'y')
    private val vowels = setOf('a', 'e', 'i', 'o', 'u')

    // Lithophonic bar & crystal plate modal ratios (non-harmonic singing stone timbre)
    private val lithophoneModeRatios = floatArrayOf(
        1.000f,
        1.498f, // Perfect fifth overtone
        2.008f, // Slightly stretched octave
        2.756f, // Transverse stone-bar second mode
        3.142f, // Crystalline ring partial
        4.185f, // High glass-obsidian mode
        5.404f, // Third lithophone bar eigenmode
        6.890f  // Shimmering upper crystal overtone
    )

    private val mineralPrefixes = listOf(
        "Ceno", "Obsi", "Fono", "Lito", "Crio", "Piro",
        "Auro", "Bismo", "Selen", "Vitro", "Tecto", "Nefro"
    )

    private val mineralSuffixes = listOf(
        "lita", "cuarzo", "berilo", "silita", "clasa", "stenia",
        "drusa", "firo", "gema", "esquisto", "prasma", "corindón"
    )

    fun starterSpecimens(): List<PhonolithSpecimen> = listOf(
        crystallize("Obsidiana violeta", fixedId = "starter_obsidiana").let { base -> base.copy(
            acousticModes = base.acousticModes.map { mode ->
                mode.copy(frequencyHz = mode.frequencyHz * 146f / base.acousticModes.first().frequencyHz)
            },
            mineralName = "Obsidiana violeta",
            crystalSystem = CrystalSystem.TRIGONAL,
            mohsHardness = 7.0f,
            fundamentalHz = 146f,
            primaryAccentArgb = 0xFFB784F5,
            secondaryAccentArgb = 0xFFC99B72
        ) },
        crystallize("Relámpago de cuarzo", fixedId = "starter_relampago"),
        crystallize("Bruma volcánica", fixedId = "starter_bruma"),
        crystallize("Eco del abismo", fixedId = "starter_abismo")
    )

    fun crystallize(
        rawText: String,
        fixedId: String? = null
    ): PhonolithSpecimen {
        val cleaned = rawText.trim().ifBlank { "Silencio" }
        val normalized = stripAccents(cleaned.lowercase())
        val letters = normalized.filter { it.isLetter() }.ifEmpty { "a" }

        val seed = fnv1aHash(normalized)
        val rng = DeterministicRng(seed)

        // Phonetic composition ratios
        var plosiveCount = 0
        var fricativeCount = 0
        var nasalCount = 0
        var liquidCount = 0
        var vowelCount = 0
        var frontVowelScore = 0f // i, e -> brighter, cooler hue
        var backVowelScore = 0f  // o, u -> deeper, amethyst/jade hue
        var openVowelScore = 0f  // a -> warm amber/cinnabar hue

        for (ch in letters) {
            when (ch) {
                in plosives -> plosiveCount++
                in fricatives -> fricativeCount++
                in nasals -> nasalCount++
                in liquids -> liquidCount++
                in vowels -> {
                    vowelCount++
                    when (ch) {
                        'i' -> frontVowelScore += 1.4f
                        'e' -> frontVowelScore += 1.0f
                        'a' -> openVowelScore += 1.2f
                        'o' -> backVowelScore += 1.0f
                        'u' -> backVowelScore += 1.3f
                    }
                }
            }
        }

        val total = max(1, letters.length).toFloat()
        val plosiveRatio = plosiveCount / total
        val fricativeRatio = fricativeCount / total
        val nasalRatio = nasalCount / total
        val liquidRatio = liquidCount / total
        val vowelRatio = vowelCount / total
        val entropy = computeShannonEntropy(letters)

        // Determine Crystal System from phonological structure
        val crystalSystem = when {
            plosiveRatio > 0.28f && entropy < 3.1f -> CrystalSystem.CUBIC
            vowelRatio > 0.48f && liquidRatio > 0.14f -> CrystalSystem.HEXAGONAL
            fricativeRatio > 0.20f -> CrystalSystem.TRIGONAL
            entropy > 3.55f -> CrystalSystem.TRICLINIC
            nasalRatio > 0.16f -> CrystalSystem.MONOCLINIC
            else -> CrystalSystem.ORTHORHOMBIC
        }

        // Mohs hardness (3.8 to 9.8): plosives & dense entropy increase hardness
        val mohs = (4.2f + plosiveRatio * 8.5f + entropy * 0.72f - nasalRatio * 2.2f)
            .coerceIn(3.8f, 9.8f)

        // Fundamental pitch (155 Hz to 390 Hz) mapped to musical pentatonic/modal continuum
        val pitchFactor = (frontVowelScore * 1.15f + openVowelScore * 0.6f - backVowelScore * 0.55f) /
            max(1f, vowelCount.toFloat())
        val baseMidi = (54f + pitchFactor * 9f + (seed % 9).toFloat() * 0.65f - (letters.length.coerceAtMost(32) * 0.15f))
            .coerceIn(48f, 67f)
        val fundamentalHz = 440f * 2f.pow((baseMidi - 69f) / 12f)

        // Mineral palette hues derived from vowel formants
        val dominantHue = when {
            frontVowelScore >= openVowelScore && frontVowelScore >= backVowelScore -> {
                // Bismuth Teal to Lapis Cobalt (168° .. 218°)
                168f + (rng.nextFloat() * 48f)
            }
            openVowelScore >= backVowelScore -> {
                // Amber Quartz to Cinnabar (24° .. 48° or 350° .. 14°)
                if (fricativeRatio > 0.16f) 354f else 28f + rng.nextFloat() * 18f
            }
            else -> {
                // Jade Tourmaline to Amethyst (142° .. 168° or 255° .. 285°)
                if (nasalRatio > 0.12f) 262f + rng.nextFloat() * 24f else 148f + rng.nextFloat() * 22f
            }
        }
        val secondaryHue = (dominantHue + 135f + rng.nextFloat() * 45f) % 360f

        val primaryAccentArgb = when {
            "esmeralda" in normalized -> 0xFF39E3AA
            "zafiro" in normalized -> 0xFF548FFF
            "rubi" in normalized -> 0xFFFF416E
            "diamante" in normalized -> 0xFFA8DEFF
            "oro" in normalized.split(" ") -> 0xFFFFC864
            else -> hslToArgb(dominantHue, 0.82f, 0.58f)
        }
        val secondaryAccentArgb = hslToArgb(secondaryHue, 0.78f, 0.60f)

        // Split into 2..5 linguistic strata (mineral veins)
        val rawTokens = splitIntoStrata(cleaned)
        val veins = rawTokens.mapIndexed { index, token ->
            val bandStart = index.toFloat() / rawTokens.size.toFloat()
            val bandEnd = (index + 1).toFloat() / rawTokens.size.toFloat()
            val tokenSeed = fnv1aHash(stripAccents(token.lowercase()))
            val hueShift = ((tokenSeed % 70) - 35).toFloat()
            val veinHue = (if (index % 2 == 0) dominantHue else secondaryHue) + hueShift
            val wrappedHue = ((veinHue % 360f) + 360f) % 360f
            val sat = (0.64f + (token.length % 4) * 0.06f).coerceIn(0.55f, 0.90f)
            val light = (0.46f + (index % 3) * 0.07f).coerceIn(0.42f, 0.68f)
            val veinFreq = fundamentalHz * lithophoneModeRatios[index % 4]
            MineralVein(
                textFragment = token,
                hueDegrees = wrappedHue,
                saturation = sat,
                lightness = light,
                argbColor = hslToArgb(wrappedHue, sat, light),
                baseFrequencyHz = veinFreq,
                inclusionDensity = (0.2f + fricativeRatio * 1.8f + (tokenSeed % 10) * 0.04f).coerceIn(0.15f, 0.95f),
                bandStart = bandStart,
                bandEnd = bandEnd
            )
        }

        // Build convex outer crystal polygon in normalized [-1, 1] coordinates
        val outerPolygon = generateCrystalPolygon(
            system = crystalSystem,
            mohs = mohs,
            entropy = entropy,
            rng = rng
        )

        // Generate 2..3 geological cleavage planes
        val cleavagePlanes = generateCleavagePlanes(
            system = crystalSystem,
            count = if (mohs > 7.5f) 3 else 2,
            rng = rng
        )

        // Generate 8 physical acoustic eigenmodes
        val acousticModes = buildAcousticModes(
            fundamentalHz = fundamentalHz,
            mohs = mohs,
            inharmonicity = crystalSystem.baseInharmonicity,
            fricativeRatio = fricativeRatio,
            rng = rng
        )

        val consonance = (0.94f - crystalSystem.baseInharmonicity * 5.2f - fricativeRatio * 0.25f)
            .coerceIn(0.42f, 0.98f)
        val refractiveIndex = (1.46f + (mohs / 10f) * 0.96f).coerceIn(1.45f, 2.45f)

        val prefix = mineralPrefixes[abs((seed % mineralPrefixes.size).toInt())]
        val suffix = mineralSuffixes[abs(((seed / 17) % mineralSuffixes.size).toInt())]
        val mineralName = "$prefix$suffix"
        val formula = buildPhoneticFormula(letters, mohs, crystalSystem)

        return PhonolithSpecimen(
            id = fixedId ?: "phono_${seed.toString(16)}",
            sourceText = cleaned,
            mineralName = mineralName,
            formula = formula,
            crystalSystem = crystalSystem,
            mohsHardness = (mohs * 10f).roundToInt() / 10f,
            fundamentalHz = fundamentalHz,
            consonanceScore = consonance,
            refractiveIndex = (refractiveIndex * 100f).roundToInt() / 100f,
            veins = veins,
            outerPolygon = outerPolygon,
            cleavagePlanes = cleavagePlanes,
            acousticModes = acousticModes,
            primaryAccentArgb = primaryAccentArgb,
            secondaryAccentArgb = secondaryAccentArgb,
            isHybrid = false
        )
    }

    /**
     * Metamorphic Forge: subjects two Phonolith specimens to tectonic pressure (GPa)
     * and geothermal heat (°C) to recrystallize a hybrid specimen with blended veins and harmonic chord modes.
     */
    fun alloySpecimens(
        alpha: PhonolithSpecimen,
        beta: PhonolithSpecimen,
        pressureGpa: Float,
        tempCelsius: Int
    ): PhonolithSpecimen {
        val combinedText = "${alpha.sourceText} × ${beta.sourceText}"
        val seed = fnv1aHash("${alpha.id}_${beta.id}_${pressureGpa.roundToInt()}_$tempCelsius")
        val rng = DeterministicRng(seed)

        val pressureFactor = ((pressureGpa - 0.5f) / 11.5f).coerceIn(0f, 1f)
        val heatFactor = ((tempCelsius - 200f) / 1200f).coerceIn(0f, 1f)

        // High pressure promotes higher-symmetry crystal lattices
        val hybridSystem = when {
            pressureFactor > 0.75f -> CrystalSystem.CUBIC
            pressureFactor > 0.52f -> CrystalSystem.HEXAGONAL
            heatFactor > 0.72f -> CrystalSystem.TRIGONAL
            heatFactor < 0.30f -> CrystalSystem.TRICLINIC
            else -> CrystalSystem.ORTHORHOMBIC
        }

        val hybridMohs = ((alpha.mohsHardness + beta.mohsHardness) * 0.5f + pressureFactor * 1.45f - heatFactor * 0.35f)
            .coerceIn(4.5f, 9.9f)

        // Blend fundamental with pressure compression shift
        val hybridFundamental = sqrt(alpha.fundamentalHz * beta.fundamentalHz) *
            (0.94f + pressureFactor * 0.14f)

        // Interleave mineral veins from both parents
        val interleaved = mutableListOf<MineralVein>()
        val maxVeins = min(6, alpha.veins.size + beta.veins.size)
        for (i in 0 until maxVeins) {
            val sourceVein = if (i % 2 == 0) {
                alpha.veins[(i / 2) % alpha.veins.size]
            } else {
                beta.veins[(i / 2) % beta.veins.size]
            }
            val thermalHueShift = (heatFactor - 0.5f) * 32f
            val newHue = ((sourceVein.hueDegrees + thermalHueShift) % 360f + 360f) % 360f
            val newSat = (sourceVein.saturation + 0.08f).coerceAtMost(0.94f)
            val newLight = (sourceVein.lightness + heatFactor * 0.06f).coerceIn(0.45f, 0.70f)
            interleaved.add(
                sourceVein.copy(
                    hueDegrees = newHue,
                    saturation = newSat,
                    lightness = newLight,
                    argbColor = hslToArgb(newHue, newSat, newLight),
                    bandStart = i.toFloat() / maxVeins.toFloat(),
                    bandEnd = (i + 1).toFloat() / maxVeins.toFloat()
                )
            )
        }

        // Blend acoustic eigenmodes from both parents into a rich bi-mineral harmonic chord
        val hybridModes = List(8) { idx ->
            val modeA = alpha.acousticModes[idx]
            val modeB = beta.acousticModes[idx]
            val freq = if (idx % 2 == 0) {
                modeA.frequencyHz * (0.96f + pressureFactor * 0.08f)
            } else {
                modeB.frequencyHz * (0.98f + heatFactor * 0.06f)
            }
            AcousticMode(
                frequencyHz = freq.coerceIn(130f, 3400f),
                amplitude = ((modeA.amplitude + modeB.amplitude) * 0.52f).coerceAtMost(1f),
                decayRate = ((modeA.decayRate + modeB.decayRate) * 0.5f * (1.12f - pressureFactor * 0.28f))
                    .coerceIn(0.45f, 3.2f),
                chladniM = (modeA.chladniM + idx) % 5 + 1,
                chladniN = (modeB.chladniN + idx) % 6 + 1
            )
        }

        val consonance = computeHarmonicConsonance(alpha, beta, pressureGpa, tempCelsius)
        val outerPolygon = generateCrystalPolygon(
            system = hybridSystem,
            mohs = hybridMohs,
            entropy = 2.6f + heatFactor * 1.4f,
            rng = rng
        )
        val cleavagePlanes = generateCleavagePlanes(hybridSystem, count = 3, rng = rng)

        val alphaRoot = alpha.mineralName.take(4)
        val betaTail = beta.mineralName.takeLast(min(5, beta.mineralName.length)).lowercase()
        val hybridName = "$alphaRoot$betaTail"
        val hybridFormula = "[(${alpha.formula.take(6)})·(${beta.formula.take(6)})]@%.1fGPa".format(pressureGpa)

        return PhonolithSpecimen(
            id = "alloy_${seed.toString(16)}",
            sourceText = combinedText,
            mineralName = hybridName,
            formula = hybridFormula,
            crystalSystem = hybridSystem,
            mohsHardness = (hybridMohs * 10f).roundToInt() / 10f,
            fundamentalHz = hybridFundamental,
            consonanceScore = consonance,
            refractiveIndex = ((alpha.refractiveIndex + beta.refractiveIndex) * 0.5f + pressureFactor * 0.18f)
                .coerceIn(1.50f, 2.55f),
            veins = interleaved,
            outerPolygon = outerPolygon,
            cleavagePlanes = cleavagePlanes,
            acousticModes = hybridModes,
            primaryAccentArgb = alpha.primaryAccentArgb,
            secondaryAccentArgb = beta.primaryAccentArgb,
            isHybrid = true,
            parentTexts = listOf(alpha.sourceText, beta.sourceText),
            parentIds = listOf(alpha.id, beta.id),
            forgePressureGpa = pressureGpa,
            forgeTempCelsius = tempCelsius
        )
    }

    fun computeHarmonicConsonance(
        alpha: PhonolithSpecimen,
        beta: PhonolithSpecimen,
        pressureGpa: Float,
        tempCelsius: Int
    ): Float {
        val ratio = max(alpha.fundamentalHz, beta.fundamentalHz) /
            max(1f, min(alpha.fundamentalHz, beta.fundamentalHz))
        // Normalize ratio into one octave [1.0, 2.0]
        var octaveRatio = ratio
        while (octaveRatio >= 2f) octaveRatio /= 2f
        val pureIntervals = floatArrayOf(1.0f, 1.2f, 1.25f, 1.333f, 1.5f, 1.6f, 1.667f, 2.0f)
        val minDist = pureIntervals.minOf { abs(octaveRatio - it) }
        val baseConsonance = (1f - minDist * 3.8f).coerceIn(0.35f, 0.96f)
        val thermalBonus = (1f - abs((tempCelsius - 780f) / 700f)) * 0.08f
        val pressureBonus = (pressureGpa / 12f) * 0.06f
        return (baseConsonance + thermalBonus + pressureBonus).coerceIn(0.38f, 0.99f)
    }

    fun createWholeShard(specimen: PhonolithSpecimen): CrystalShard {
        val centroid = computeCentroid(specimen.outerPolygon)
        return CrystalShard(
            id = "${specimen.id}_whole",
            polygon = specimen.outerPolygon,
            centroid = centroid,
            offsetX = 0f,
            offsetY = 0f,
            rotationRad = 0f,
            areaFraction = 1f,
            pitchMultiplier = 1f,
            fragmentLabel = specimen.sourceText.take(18),
            veinIndex = 0,
            energy = 0f
        )
    }

    /**
     * Physically cleaves a crystal shard along a user-drawn line segment in crystal normalized space
     * using exact Sutherland-Hodgman half-plane polygon clipping.
     * Returns a pair of new daughter shards if the cut cleanly divides the polygon, or null otherwise.
     */
    fun cleaveShard(
        shard: CrystalShard,
        cutStartWorld: Vec2,
        cutEndWorld: Vec2,
        specimen: PhonolithSpecimen,
        nextGeneration: Int
    ): Pair<CrystalShard, CrystalShard>? {
        val dx = cutEndWorld.x - cutStartWorld.x
        val dy = cutEndWorld.y - cutStartWorld.y
        val len = sqrt(dx * dx + dy * dy)
        if (len < 0.12f) return null

        // Transform cut line into shard local polygon space
        val localStart = worldToShardLocal(cutStartWorld, shard)
        val localEnd = worldToShardLocal(cutEndWorld, shard)
        val ldx = localEnd.x - localStart.x
        val ldy = localEnd.y - localStart.y
        val lLen = sqrt(ldx * ldx + ldy * ldy)
        if (lLen < 0.08f) return null

        // Line normal pointing to "positive" half-plane
        val nx = -ldy / lLen
        val ny = ldx / lLen

        val posPoly = clipPolygonByHalfPlane(shard.polygon, localStart, nx, ny, keepPositive = true)
        val negPoly = clipPolygonByHalfPlane(shard.polygon, localStart, nx, ny, keepPositive = false)

        if (posPoly.size < 3 || negPoly.size < 3) return null

        val parentArea = max(0.001f, computePolygonArea(shard.polygon))
        val posArea = computePolygonArea(posPoly)
        val negArea = computePolygonArea(negPoly)

        // Reject tiny sliver cuts (< 14% of parent area)
        if (posArea / parentArea < 0.14f || negArea / parentArea < 0.14f) return null

        val posCentroid = computeCentroid(posPoly)
        val negCentroid = computeCentroid(negPoly)

        // World normal for realistic recoil separation along the cleavage fault
        val cosR = cos(shard.rotationRad)
        val sinR = sin(shard.rotationRad)
        val worldNx = nx * cosR - ny * sinR
        val worldNy = nx * sinR + ny * cosR
        val separation = 0.095f

        // Split fragment label cleanly into two linguistic halves
        val (labelA, labelB) = splitFragmentText(shard.fragmentLabel)

        val posAreaFraction = (shard.areaFraction * (posArea / parentArea)).coerceIn(0.12f, 0.92f)
        val negAreaFraction = (shard.areaFraction * (negArea / parentArea)).coerceIn(0.12f, 0.92f)

        // Acoustic physics: smaller stone shards resonate at higher eigenfrequencies (f ~ 1 / sqrt(A))
        val posPitch = (1f / sqrt(posAreaFraction)).coerceIn(1.05f, 2.65f)
        val negPitch = (1f / sqrt(negAreaFraction)).coerceIn(1.05f, 2.65f)

        val shardA = CrystalShard(
            id = "${shard.id}_a$nextGeneration",
            polygon = posPoly,
            centroid = posCentroid,
            offsetX = (shard.offsetX + worldNx * separation).coerceIn(-0.42f, 0.42f),
            offsetY = (shard.offsetY + worldNy * separation).coerceIn(-0.42f, 0.42f),
            rotationRad = shard.rotationRad + 0.055f,
            areaFraction = posAreaFraction,
            pitchMultiplier = posPitch,
            fragmentLabel = labelA,
            veinIndex = shard.veinIndex % specimen.veins.size,
            energy = 1f
        )

        val shardB = CrystalShard(
            id = "${shard.id}_b$nextGeneration",
            polygon = negPoly,
            centroid = negCentroid,
            offsetX = (shard.offsetX - worldNx * separation).coerceIn(-0.42f, 0.42f),
            offsetY = (shard.offsetY - worldNy * separation).coerceIn(-0.42f, 0.42f),
            rotationRad = shard.rotationRad - 0.055f,
            areaFraction = negAreaFraction,
            pitchMultiplier = negPitch,
            fragmentLabel = labelB,
            veinIndex = (shard.veinIndex + 1) % specimen.veins.size,
            energy = 1f
        )

        return shardA to shardB
    }

    fun isPointInsideShard(worldPoint: Vec2, shard: CrystalShard): Boolean {
        val local = worldToShardLocal(worldPoint, shard)
        val poly = shard.polygon
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersects = ((yi > local.y) != (yj > local.y)) &&
                (local.x < (xj - xi) * (local.y - yi) / ((yj - yi).takeIf { abs(it) > 1e-6f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun shardLocalToWorld(local: Vec2, shard: CrystalShard): Vec2 {
        val cosR = cos(shard.rotationRad)
        val sinR = sin(shard.rotationRad)
        val rx = local.x - shard.centroid.x
        val ry = local.y - shard.centroid.y
        return Vec2(
            x = shard.centroid.x + rx * cosR - ry * sinR + shard.offsetX,
            y = shard.centroid.y + rx * sinR + ry * cosR + shard.offsetY
        )
    }

    private fun worldToShardLocal(world: Vec2, shard: CrystalShard): Vec2 {
        val dx = world.x - shard.offsetX - shard.centroid.x
        val dy = world.y - shard.offsetY - shard.centroid.y
        val cosR = cos(-shard.rotationRad)
        val sinR = sin(-shard.rotationRad)
        return Vec2(
            x = shard.centroid.x + dx * cosR - dy * sinR,
            y = shard.centroid.y + dx * sinR + dy * cosR
        )
    }

    private fun clipPolygonByHalfPlane(
        polygon: List<Vec2>,
        linePoint: Vec2,
        nx: Float,
        ny: Float,
        keepPositive: Boolean
    ): List<Vec2> {
        if (polygon.isEmpty()) return emptyList()
        val sign = if (keepPositive) 1f else -1f
        val output = mutableListOf<Vec2>()

        fun signedDist(p: Vec2): Float = ((p.x - linePoint.x) * nx + (p.y - linePoint.y) * ny) * sign

        var prev = polygon.last()
        var prevDist = signedDist(prev)
        for (curr in polygon) {
            val currDist = signedDist(curr)
            val prevInside = prevDist >= 0f
            val currInside = currDist >= 0f

            if (currInside) {
                if (!prevInside) {
                    val t = prevDist / (prevDist - currDist)
                    output.add(Vec2(prev.x + t * (curr.x - prev.x), prev.y + t * (curr.y - prev.y)))
                }
                output.add(curr)
            } else if (prevInside) {
                val t = prevDist / (prevDist - currDist)
                output.add(Vec2(prev.x + t * (curr.x - prev.x), prev.y + t * (curr.y - prev.y)))
            }
            prev = curr
            prevDist = currDist
        }
        return output
    }

    private fun generateCrystalPolygon(
        system: CrystalSystem,
        mohs: Float,
        entropy: Float,
        rng: DeterministicRng
    ): List<Vec2> {
        val n = system.vertexCount
        val elongation = when (system) {
            CrystalSystem.HEXAGONAL -> 1.24f
            CrystalSystem.TRIGONAL -> 1.18f
            CrystalSystem.CUBIC -> 1.02f
            CrystalSystem.ORTHORHOMBIC -> 1.28f
            CrystalSystem.MONOCLINIC -> 1.22f
            CrystalSystem.TRICLINIC -> 1.16f
        }
        val sharpness = (0.06f + (mohs - 3.8f) * 0.025f).coerceIn(0.06f, 0.22f)
        val skew = if (system == CrystalSystem.MONOCLINIC || system == CrystalSystem.TRICLINIC) {
            (rng.nextFloat() - 0.5f) * 0.22f
        } else 0f

        val startAngle = -PI.toFloat() / 2f
        val rawPoints = List(n) { i ->
            val baseAngle = startAngle + (2f * PI.toFloat() * i / n)
            val jitterAngle = (rng.nextFloat() - 0.5f) * (0.14f + entropy * 0.02f) *
                if (system == CrystalSystem.CUBIC || system == CrystalSystem.HEXAGONAL) 0.35f else 1f
            val angle = baseAngle + jitterAngle
            val isApex = (i == 0 || i == n / 2)
            val radius = (if (isApex) 0.86f + sharpness * 0.45f else 0.72f + rng.nextFloat() * 0.16f)
                .coerceIn(0.62f, 0.94f)
            val x = cos(angle) * radius * (1f / sqrt(elongation)) + sin(angle) * skew
            val y = sin(angle) * radius * sqrt(elongation)
            Vec2(x.coerceIn(-0.88f, 0.88f), y.coerceIn(-0.92f, 0.92f))
        }

        // Ensure strict counter-clockwise convex ordering by polar angle around centroid
        val c = computeCentroid(rawPoints)
        return rawPoints.sortedBy { atan2(it.y - c.y, it.x - c.x) }
    }

    private fun generateCleavagePlanes(
        system: CrystalSystem,
        count: Int,
        rng: DeterministicRng
    ): List<CleavagePlane> {
        val millerPool = listOf("{101̄1}", "{011̄0}", "{111}", "{001}", "{110}", "{211̄0}")
        val baseStep = PI.toFloat() / count
        return List(count) { i ->
            val angle = (i * baseStep + (rng.nextFloat() - 0.5f) * 0.45f)
            val offset = (rng.nextFloat() - 0.5f) * 0.28f
            CleavagePlane(
                angleRad = angle,
                offsetFromCenter = offset,
                millerIndex = millerPool[(i + system.ordinal) % millerPool.size],
                strength = (0.55f + rng.nextFloat() * 0.42f)
            )
        }
    }

    private fun buildAcousticModes(
        fundamentalHz: Float,
        mohs: Float,
        inharmonicity: Float,
        fricativeRatio: Float,
        rng: DeterministicRng
    ): List<AcousticMode> {
        val hardnessSustain = (1.65f - (mohs - 3.8f) * 0.12f).coerceIn(0.55f, 1.75f)
        return lithophoneModeRatios.mapIndexed { idx, ratio ->
            val stretch = 1f + inharmonicity * idx * idx * 0.14f
            val freq = (fundamentalHz * ratio * stretch).coerceIn(120f, 3800f)
            val amp = (1f / (1f + idx * 0.58f)) * (if (idx >= 3) 0.78f + fricativeRatio * 0.8f else 1f)
            val decay = hardnessSustain * (1f + idx * 0.42f)
            AcousticMode(
                frequencyHz = freq,
                amplitude = amp.coerceIn(0.08f, 1f),
                decayRate = decay.coerceIn(0.5f, 5.2f),
                chladniM = (idx % 4) + 1,
                chladniN = ((idx + 2 + rng.nextInt(3)) % 5) + 1
            )
        }
    }

    private fun buildPhoneticFormula(
        letters: String,
        mohs: Float,
        system: CrystalSystem
    ): String {
        val uniqueVowels = letters.filter { it in vowels }.toSet().sorted().joinToString("").uppercase()
            .ifEmpty { "A" }
        val siliconRatio = (mohs * 0.35f).roundToInt().coerceIn(1, 4)
        val oxygenRatio = (letters.length % 5) + 2
        return "Si${toSubscript(siliconRatio)}O${toSubscript(oxygenRatio)}·[$uniqueVowels]${toSubscript(system.vertexCount)}"
    }

    private fun toSubscript(n: Int): String {
        val map = mapOf('0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄', '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉')
        return n.toString().map { map[it] ?: it }.joinToString("")
    }

    private fun splitIntoStrata(text: String): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size in 2..5) return words
        if (words.size > 5) return words.take(5)
        val single = words.firstOrNull() ?: "Eco"
        if (single.length <= 3) return listOf(single, single.reversed())
        val chunks = mutableListOf<String>()
        val targetParts = if (single.length >= 8) 3 else 2
        val partLen = max(2, single.length / targetParts)
        var start = 0
        while (start < single.length && chunks.size < targetParts) {
            val end = if (chunks.size == targetParts - 1) single.length else min(single.length, start + partLen)
            chunks.add(single.substring(start, end))
            start = end
        }
        return chunks
    }

    private fun splitFragmentText(label: String): Pair<String, String> {
        val trimmed = label.trim()
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size >= 2) {
            val mid = words.size / 2
            return words.take(mid).joinToString(" ") to words.drop(mid).joinToString(" ")
        }
        if (trimmed.length >= 2) {
            val mid = trimmed.length / 2
            return trimmed.substring(0, mid) to trimmed.substring(mid)
        }
        return "${trimmed}·α" to "${trimmed}·β"
    }

    fun computeCentroid(polygon: List<Vec2>): Vec2 {
        if (polygon.isEmpty()) return Vec2(0f, 0f)
        var sx = 0f
        var sy = 0f
        for (p in polygon) {
            sx += p.x
            sy += p.y
        }
        return Vec2(sx / polygon.size, sy / polygon.size)
    }

    fun computePolygonArea(polygon: List<Vec2>): Float {
        if (polygon.size < 3) return 0f
        var sum = 0f
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            sum += a.x * b.y - b.x * a.y
        }
        return abs(sum) * 0.5f
    }

    private fun computeShannonEntropy(text: String): Float {
        if (text.isEmpty()) return 1f
        val counts = mutableMapOf<Char, Int>()
        for (ch in text) counts[ch] = (counts[ch] ?: 0) + 1
        var h = 0.0
        val total = text.length.toDouble()
        for (count in counts.values) {
            val p = count / total
            h -= p * (ln(p) / ln(2.0))
        }
        return h.toFloat()
    }

    private fun stripAccents(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun fnv1aHash(input: String): Long {
        var hash = -3750763034362895579L
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L
        }
        return hash
    }

    fun hslToArgb(hueDeg: Float, saturation: Float, lightness: Float): Long {
        val h = ((hueDeg % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    private class DeterministicRng(private var state: Long) {
        fun nextInt(bound: Int): Int {
            state = state * 6364136223846793005L + 1442695040888963407L
            val positive = (state ushr 17)
            return (positive % bound.toLong()).toInt()
        }

        fun nextFloat(): Float {
            state = state * 6364136223846793005L + 1442695040888963407L
            return ((state ushr 40) and 0xFFFFFFL).toFloat() / 0x1000000L.toFloat()
        }
    }
}

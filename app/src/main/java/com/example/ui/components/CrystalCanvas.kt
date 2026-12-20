package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.lerp
import com.example.gl.CrystalMeshBuilder
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.domain.CrystalShard
import com.example.domain.PhoneticCrystallizer
import com.example.domain.PhonolithSpecimen
import com.example.domain.ShockwaveEvent
import com.example.domain.StudioTool
import com.example.domain.TiltVector
import com.example.domain.Vec2
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Interactive Acoustic Petrology Canvas rendering real-time faceted Phonolith shards,
 * directional accelerometer specular highlights, stratified mineral veins, Chladni standing-wave
 * acoustic tomography, seismic shockwaves, and direct Strike/Bow/Cleave touch gestures.
 */
@Composable
fun CrystalCanvas(
    specimen: PhonolithSpecimen,
    shards: List<CrystalShard>,
    activeTool: StudioTool,
    tomographyEnabled: Boolean,
    modeEnergies: List<Float>,
    shockwaves: List<ShockwaveEvent>,
    tilt: TiltVector,
    bowPoint: Vec2?,
    cleaveStart: Vec2?,
    cleaveEnd: Vec2?,
    annealFlash: Float,
    onStrike: (Vec2) -> Unit,
    onBowMove: (Vec2, Float) -> Unit,
    onBowEnd: () -> Unit,
    onCleaveStart: (Vec2) -> Unit,
    onCleaveMove: (Vec2) -> Unit,
    onCleaveEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "crystal_ambient")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )

    val textMeasurer = rememberTextMeasurer()
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.background
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = Color(specimen.primaryAccentArgb)
    val secondaryColor = Color(specimen.secondaryAccentArgb)

    val totalEnergy = modeEnergies.sum().coerceIn(0f, 4f) / 4f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("crystal_interactive_canvas")
            .pointerInput(activeTool, specimen.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val radius = min(size.width, size.height) * 0.42f
                    if (radius <= 1f) return@awaitEachGesture

                    fun toNorm(pos: Offset): Vec2 = Vec2(
                        x = ((pos.x - cx) / radius).coerceIn(-1.4f, 1.4f),
                        y = ((pos.y - cy) / radius).coerceIn(-1.4f, 1.4f)
                    )

                    val startNorm = toNorm(down.position)
                    when (activeTool) {
                        StudioTool.STRIKE -> {
                            onStrike(startNorm)
                            var prevPos = down.position
                            var accumulatedDist = 0f
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val step = hypot(
                                    change.position.x - prevPos.x,
                                    change.position.y - prevPos.y
                                )
                                accumulatedDist += step
                                // Dragging across shards in strike mode plays glissando strikes!
                                if (accumulatedDist > radius * 0.28f) {
                                    accumulatedDist = 0f
                                    onStrike(toNorm(change.position))
                                }
                                prevPos = change.position
                            }
                        }

                        StudioTool.BOW -> {
                            onBowMove(startNorm, 0.35f)
                            var prevPos = down.position
                            var prevTime = down.uptimeMillis
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val dt = (change.uptimeMillis - prevTime).coerceAtLeast(8L)
                                val dist = hypot(
                                    change.position.x - prevPos.x,
                                    change.position.y - prevPos.y
                                )
                                val speed = ((dist / dt) * 0.85f).coerceIn(0.18f, 1f)
                                onBowMove(toNorm(change.position), speed)
                                prevPos = change.position
                                prevTime = change.uptimeMillis
                            }
                            onBowEnd()
                        }

                        StudioTool.CLEAVE -> {
                            onCleaveStart(startNorm)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                onCleaveMove(toNorm(change.position))
                                if (!change.pressed) break
                            }
                            onCleaveEnd()
                        }

                        StudioTool.ORBIT -> Unit
                    }
                }
            }
    ) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val radius = min(size.width, size.height) * 0.42f

        // 1. Acoustic chamber radial bioluminescence + azimuth grid
        drawChamberBackdrop(
            center = center,
            radius = radius,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            outlineColor = outlineColor,
            resonanceEnergy = totalEnergy,
            annealFlash = annealFlash,
            ambientPhase = ambientPhase
        )

        // Combined directional light vector (accelerometer tilt + subtle organic orbital shimmer)
        val lightX = (tilt.x + cos(ambientPhase) * 0.28f).coerceIn(-1f, 1f)
        val lightY = (tilt.y + sin(ambientPhase) * 0.22f).coerceIn(-1f, 1f)

        // 2. Render each live CrystalShard
        shards.forEach { shard ->
            drawCrystalShard(
                specimen = specimen,
                shard = shard,
                center = center,
                radius = radius,
                lightX = lightX,
                lightY = lightY,
                surfaceColor = surfaceColor,
                onSurfaceColor = onSurfaceColor,
                tomographyEnabled = tomographyEnabled,
                modeEnergies = modeEnergies,
                ambientPhase = ambientPhase,
                highlightCleavage = activeTool == StudioTool.CLEAVE,
                showFragmentLabel = shards.size > 1,
                textMeasurer = textMeasurer
            )
        }

        // 3. Expanding seismic shockwave rings
        val now = System.currentTimeMillis()
        shockwaves.forEach { wave ->
            val age = ((now - wave.createdAtMs) / 1150f).coerceIn(0f, 1f)
            if (age < 1f) {
                val waveCenter = Offset(
                    center.x + wave.normalizedX * radius,
                    center.y + wave.normalizedY * radius
                )
                val alpha = (1f - age) * (1f - age) * 0.72f
                val waveRadius = radius * (0.08f + age * 1.15f)
                val waveColor = Color(wave.colorArgb)
                drawCircle(
                    color = waveColor.copy(alpha = alpha),
                    radius = waveRadius,
                    center = waveCenter,
                    style = Stroke(width = (3.4f - age * 2.4f).coerceAtLeast(0.8f))
                )
                if (age < 0.65f) {
                    drawCircle(
                        color = Color.White.copy(alpha = (0.65f - age) * 0.55f),
                        radius = waveRadius * 0.55f,
                        center = waveCenter,
                        style = Stroke(width = 1.2f)
                    )
                }
            }
        }

        // 4. Singing-stone bow friction halo
        if (bowPoint != null) {
            val pos = Offset(center.x + bowPoint.x * radius, center.y + bowPoint.y * radius)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.85f),
                        primaryColor.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = pos,
                    radius = radius * 0.24f
                ),
                radius = radius * 0.24f,
                center = pos
            )
        }

        // 5. Cleavage fracture preview laser
        if (cleaveStart != null && cleaveEnd != null) {
            val p1 = Offset(center.x + cleaveStart.x * radius, center.y + cleaveStart.y * radius)
            val p2 = Offset(center.x + cleaveEnd.x * radius, center.y + cleaveEnd.y * radius)
            drawLine(
                color = secondaryColor.copy(alpha = 0.35f),
                start = p1,
                end = p2,
                strokeWidth = 10f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.95f),
                start = p1,
                end = p2,
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
            )
        }
    }
}

private fun DrawScope.drawChamberBackdrop(
    center: Offset,
    radius: Float,
    primaryColor: Color,
    secondaryColor: Color,
    outlineColor: Color,
    resonanceEnergy: Float,
    annealFlash: Float,
    ambientPhase: Float
) {
    // Dynamic resonant ambient halo
    val glowRadius = radius * (1.28f + resonanceEnergy * 0.32f + annealFlash * 0.35f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primaryColor.copy(alpha = (0.17f + resonanceEnergy * 0.22f + annealFlash * 0.28f).coerceAtMost(0.65f)),
                secondaryColor.copy(alpha = (0.06f + resonanceEnergy * 0.08f).coerceAtMost(0.28f)),
                Color.Transparent
            ),
            center = center,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = center
    )

    // Subtle acoustic goniometer measurement rings
    val ringScales = floatArrayOf(0.55f, 0.92f, 1.18f)
    ringScales.forEachIndexed { idx, scale ->
        drawCircle(
            color = outlineColor.copy(alpha = if (idx == 1) 0.42f else 0.24f),
            radius = radius * scale,
            center = center,
            style = Stroke(
                width = 1f,
                pathEffect = if (idx == 2) PathEffect.dashPathEffect(floatArrayOf(6f, 10f), ambientPhase * 8f) else null
            )
        )
    }

    // Fine compass crosshairs (crystallographic axes a, b, c)
    for (i in 0 until 6) {
        val angle = (i * PI / 3.0).toFloat()
        val inner = radius * 0.96f
        val outer = radius * 1.16f
        drawLine(
            color = outlineColor.copy(alpha = 0.35f),
            start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
            end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
            strokeWidth = 1.2f
        )
    }
}

private fun DrawScope.drawCrystalShard(
    specimen: PhonolithSpecimen,
    shard: CrystalShard,
    center: Offset,
    radius: Float,
    lightX: Float,
    lightY: Float,
    surfaceColor: Color,
    onSurfaceColor: Color,
    tomographyEnabled: Boolean,
    modeEnergies: List<Float>,
    ambientPhase: Float,
    highlightCleavage: Boolean,
    showFragmentLabel: Boolean,
    textMeasurer: TextMeasurer
) {
    if (shard.polygon.size < 3) return

    // Micro-vibration displacement proportional to active shard acoustic energy
    val vibAmp = shard.energy * 3.8f
    val vibX = sin(ambientPhase * 28f + shard.veinIndex) * vibAmp
    val vibY = cos(ambientPhase * 34f + shard.veinIndex) * vibAmp

    val worldVertices = shard.polygon.map { v ->
        val w = PhoneticCrystallizer.shardLocalToWorld(v, shard)
        Offset(center.x + w.x * radius + vibX, center.y + w.y * radius + vibY)
    }
    val worldCentroid = PhoneticCrystallizer.shardLocalToWorld(shard.centroid, shard).let { w ->
        Offset(center.x + w.x * radius + vibX, center.y + w.y * radius + vibY)
    }
    // Crown apex shifted slightly by tilt light for authentic 2.5D crystal depth
    val crownApex = Offset(
        worldCentroid.x - lightX * radius * 0.14f,
        worldCentroid.y - lightY * radius * 0.14f
    )

    val outerPath = Path().apply {
        moveTo(worldVertices.first().x, worldVertices.first().y)
        for (i in 1 until worldVertices.size) {
            lineTo(worldVertices[i].x, worldVertices[i].y)
        }
        close()
    }

    val primaryColor = Color(specimen.primaryAccentArgb)
    val secondaryColor = Color(specimen.secondaryAccentArgb)

    // Drop aura shadow beneath shard
    drawPath(
        path = outerPath,
        color = primaryColor.copy(alpha = (0.14f + shard.energy * 0.30f).coerceAtMost(0.55f)),
        style = Stroke(width = 9f + shard.energy * 10f)
    )

    // Clip all internal veins, facets, cleavage planes, and Chladni waves strictly inside the crystal
    clipPath(outerPath) {
        // Obsidian base body
        drawPath(
            path = outerPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.28f + shard.energy * 0.24f),
                    surfaceColor.copy(alpha = 0.94f)
                ),
                center = crownApex,
                radius = radius * 1.15f
            )
        )

        // Stratified mineral veins (one band per phonetic syllable/token)
        val minY = worldVertices.minOf { it.y }
        val maxY = worldVertices.maxOf { it.y }
        val spanY = (maxY - minY).coerceAtLeast(1f)
        specimen.veins.forEachIndexed { idx, vein ->
            val yTop = minY + vein.bandStart * spanY
            val yBot = minY + vein.bandEnd * spanY
            val veinColor = Color(vein.argbColor)
            val modeBoost = modeEnergies.getOrElse(idx % modeEnergies.size) { 0f }
            val bandPath = Path().apply {
                val skew = (idx % 2 * 2 - 1) * radius * 0.08f
                moveTo(center.x - radius * 1.2f, yTop - skew)
                lineTo(center.x + radius * 1.2f, yTop + skew)
                lineTo(center.x + radius * 1.2f, yBot + skew)
                lineTo(center.x - radius * 1.2f, yBot - skew)
                close()
            }
            drawPath(
                path = bandPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        veinColor.copy(alpha = 0.14f + modeBoost * 0.25f),
                        veinColor.copy(alpha = 0.34f + modeBoost * 0.34f + shard.energy * 0.14f),
                        veinColor.copy(alpha = 0.10f + modeBoost * 0.18f)
                    )
                )
            )
            // Luminous hairline vein seam
            drawLine(
                color = veinColor.copy(alpha = 0.45f + modeBoost * 0.45f),
                start = Offset(center.x - radius * 1.1f, yTop - skewOffset(idx, radius)),
                end = Offset(center.x + radius * 1.1f, yTop + skewOffset(idx, radius)),
                strokeWidth = 1.4f + modeBoost * 2.2f
            )
        }

        // Faceted crystalline crown triangles with directional specular lighting
        for (i in worldVertices.indices) {
            val v1 = worldVertices[i]
            val v2 = worldVertices[(i + 1) % worldVertices.size]
            val midX = (v1.x + v2.x) * 0.5f - crownApex.x
            val midY = (v1.y + v2.y) * 0.5f - crownApex.y
            val normLen = hypot(midX, midY).coerceAtLeast(1f)
            val dot = ((midX / normLen) * lightX + (midY / normLen) * lightY)
            val facetAlpha = ((dot + 1f) * 0.5f) * 0.26f + shard.energy * 0.12f

            val facetPath = Path().apply {
                moveTo(crownApex.x, crownApex.y)
                lineTo(v1.x, v1.y)
                lineTo(v2.x, v2.y)
                close()
            }
            val facetTint = if (dot > 0.15f) Color.White else Color.Black
            val appliedAlpha = if (dot > 0.15f) facetAlpha else (0.30f - facetAlpha * 0.4f).coerceIn(0.05f, 0.32f)
            drawPath(path = facetPath, color = facetTint.copy(alpha = appliedAlpha))

            // Internal ridge line connecting apex to vertex
            drawLine(
                color = Color.White.copy(alpha = 0.16f + shard.energy * 0.28f),
                start = crownApex,
                end = v1,
                strokeWidth = 1.1f
            )
        }

        // Acoustic Tomography: live Chladni standing-wave nodal interference overlay
        if (tomographyEnabled) {
            drawChladniTomography(
                specimen = specimen,
                center = worldCentroid,
                radius = radius * sqrtApprox(shard.areaFraction),
                modeEnergies = modeEnergies,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                ambientPhase = ambientPhase,
                shardEnergy = shard.energy
            )
        }

        // Geological cleavage fault lines
        specimen.cleavagePlanes.forEach { plane ->
            val cosA = cos(plane.angleRad + shard.rotationRad)
            val sinA = sin(plane.angleRad + shard.rotationRad)
            val px = worldCentroid.x - sinA * plane.offsetFromCenter * radius * 0.7f
            val py = worldCentroid.y + cosA * plane.offsetFromCenter * radius * 0.7f
            val len = radius * 1.25f
            val faultAlpha = if (highlightCleavage) {
                0.55f + 0.30f * sin(ambientPhase * 4f)
            } else {
                0.18f + shard.energy * 0.22f
            }
            drawLine(
                color = if (highlightCleavage) secondaryColor.copy(alpha = faultAlpha) else Color.White.copy(alpha = faultAlpha),
                start = Offset(px - cosA * len, py - sinA * len),
                end = Offset(px + cosA * len, py + sinA * len),
                strokeWidth = if (highlightCleavage) 2.2f else 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
            )
        }
    }

    // Crisp outer specular mineral edge
    drawPath(
        path = outerPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f + shard.energy * 0.28f),
                primaryColor.copy(alpha = 0.90f),
                secondaryColor.copy(alpha = 0.85f)
            ),
            start = Offset(worldCentroid.x - radius * 0.7f, worldCentroid.y - radius * 0.7f),
            end = Offset(worldCentroid.x + radius * 0.7f, worldCentroid.y + radius * 0.7f)
        ),
        style = Stroke(width = 2.4f + shard.energy * 1.8f)
    )

    // Crown apex glinting star
    drawCircle(
        color = Color.White.copy(alpha = 0.55f + shard.energy * 0.4f),
        radius = 3.2f + shard.energy * 2.5f,
        center = crownApex
    )

    // When cleaved into multiple shards, label each floating shard with its phonetic fragment & Hz
    if (showFragmentLabel) {
        val shardHz = (specimen.fundamentalHz * shard.pitchMultiplier).toInt()
        val label = "${shard.fragmentLabel.take(10)} · ${shardHz}Hz"
        val style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = onSurfaceColor.copy(alpha = 0.92f)
        )
        val measured = textMeasurer.measure(label, style)
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                worldCentroid.x - measured.size.width * 0.5f,
                worldCentroid.y - measured.size.height * 0.5f
            )
        )
    }
}

private fun DrawScope.drawChladniTomography(
    specimen: PhonolithSpecimen,
    center: Offset,
    radius: Float,
    modeEnergies: List<Float>,
    primaryColor: Color,
    secondaryColor: Color,
    ambientPhase: Float,
    shardEnergy: Float
) {
    val dominantModeIdx = modeEnergies.indices.maxByOrNull { modeEnergies[it] } ?: 0
    val dominantMode = specimen.acousticModes.getOrElse(dominantModeIdx) { specimen.acousticModes.first() }
    val m = dominantMode.chladniM.toFloat()
    val n = dominantMode.chladniN.toFloat()
    val energy = (modeEnergies.getOrElse(dominantModeIdx) { 0f } + shardEnergy * 0.5f).coerceIn(0.08f, 1.2f)

    // Draw 3 layered harmonic Chladni nodal contour loops inside the crystal
    for (ring in 1..3) {
        val path = Path()
        val steps = 64
        val baseR = radius * (0.22f * ring)
        for (s in 0..steps) {
            val theta = (s.toFloat() / steps) * (2f * PI.toFloat())
            val wave = cos(m * theta + ambientPhase * 2f) * sin(n * theta - ambientPhase * 1.5f)
            val modR = baseR * (1f + wave * (0.14f + energy * 0.16f))
            val x = center.x + cos(theta) * modR
            val y = center.y + sin(theta) * modR
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val ringColor = if (ring % 2 == 0) secondaryColor else primaryColor
        drawPath(
            path = path,
            color = ringColor.copy(alpha = (0.18f + energy * 0.36f).coerceAtMost(0.75f)),
            style = Stroke(width = 1.2f + energy * 1.1f)
        )
    }
}

private fun skewOffset(idx: Int, radius: Float): Float = (idx % 2 * 2 - 1) * radius * 0.08f

private fun sqrtApprox(value: Float): Float = kotlin.math.sqrt(value.coerceAtLeast(0.1f))

/** Low-detail projection of the chamber mesh for lists and the forge. */
@Composable
fun MiniCrystalCanvas(
    specimen: PhonolithSpecimen,
    modifier: Modifier = Modifier,
    yaw: Float = 0f
) {
    val miniature = remember(specimen) { Miniature(specimen) }
    Canvas(modifier = modifier) {
        with(miniature) { render(yaw) }
    }
}

private class Miniature(specimen: PhonolithSpecimen) {
    private val mesh = CrystalMeshBuilder.buildSpecimenMesh(specimen, miniature = true)
    private val data = mesh.vertexBuffer
    private val stride = CrystalMeshBuilder.FLOATS_PER_VERTEX
    private val path = Path()
    private val order = LongArray(mesh.vertexCount / 3)
    private val primary = Color(specimen.primaryAccentArgb)
    private val secondary = Color(specimen.secondaryAccentArgb)
    private val outline = Stroke(0.75f)

    fun DrawScope.render(yaw: Float) {
        val c = cos(yaw)
        val s = sin(yaw)
        val radius = size.minDimension * 0.34f
        val origin = center
        drawCircle(Brush.radialGradient(listOf(primary.copy(alpha = 0.26f), Color.Transparent)),
            size.minDimension * 0.5f)
        // Pack quantized depth and face index into one sortable key, without per-face objects.
        var count = 0
        for (face in order.indices) {
            val i = face * 3 * stride
            val nz = c * data[i + 5] - s * data[i + 3]
            if (nz < 0f) continue
            var depth = 0f
            for (j in 0..2) {
                val k = i + j * stride
                depth += c * data[k + 2] - s * data[k]
            }
            order[count++] = ((depth * 10000).toLong() shl 32) or i.toLong()
        }
        java.util.Arrays.sort(order, 0, count)
        for (index in 0 until count) {
            val i = order[index].toInt()
            path.rewind()
            for (j in 0..2) {
                val k = i + j * stride
                val x = origin.x + radius * (c * data[k] + s * data[k + 2])
                val y = origin.y - radius * (data[k + 1] - 0.1f)
                if (j == 0) path.moveTo(x,y) else path.lineTo(x,y)
            }
            path.close()
            val nx = c * data[i + 3] + s * data[i + 5]
            val key = (0.44f - nx * 0.4f + data[i + 4] * 0.53f).coerceIn(0f,1f)
            val film = data[i + 9] < -3.5f
            val basalt = !film && data[i + 9] < 0f
            val tint = if (film) Color.hsv((720f + nx * 162f + data[i+1] * 135f) % 360f, .62f, 1f)
                else if (basalt) Color(0xFF504C5A) else lerp(primary, secondary, 0.26f * key)
            val body = lerp(Color(0xFF17111F), tint, key)
            drawPath(path, if (!basalt && key > 0.82f) lerp(body, Color.White, (key-0.82f)*4f) else body)
            if (!basalt) drawPath(path, Color.White.copy(alpha = key * 0.5f), style = outline)
        }
    }
}

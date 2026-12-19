package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.domain.PhonolithSpecimen
import com.example.domain.ShockwaveEvent
import com.example.domain.StudioTool
import com.example.domain.TiltVector
import com.example.domain.Vec2
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class SparkParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    val color: Color,
    val radius: Float
)

private data class FractureFissure(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float
)

/**
 * Interactive photorealistic museum crystal stage blending the real macro amethyst cluster
 * photograph seamlessly into velvet obsidian #070609, with live sensor parallax, dynamic
 * specimen tint harmony, rocket plasma sparks, bow ribbon, cleavage fissures, and Chladni tomography.
 */
@Composable
fun PhotorealCrystalStage(
    specimen: PhonolithSpecimen,
    shardCount: Int,
    activeTool: StudioTool,
    tomographyEnabled: Boolean,
    rmsEnergy: Float,
    modeEnergies: List<Float>,
    shockwaves: List<ShockwaveEvent>,
    tilt: TiltVector,
    annealFlash: Float,
    onStrike: (Vec2) -> Unit,
    onDoubleTapDetonate: () -> Unit,
    onBowMove: (Vec2, Float) -> Unit,
    onBowEnd: () -> Unit,
    onCleaveStart: (Vec2) -> Unit,
    onCleaveMove: (Vec2) -> Unit,
    onCleaveEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(specimen.primaryAccentArgb)
    val secondary = Color(specimen.secondaryAccentArgb)
    val isDefaultViolet = specimen.id == "starter_obsidiana"

    val infiniteTransition = rememberInfiniteTransition(label = "crystal_stage_ambient")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart),
        label = "ambient_phase"
    )

    val sparks = remember { mutableStateListOf<SparkParticle>() }
    val fissures = remember(specimen.id, shardCount) {
        if (shardCount <= 1) emptyList() else List(shardCount - 1) { idx ->
            val a = (idx * 0.92f + 0.3f)
            FractureFissure(
                x1 = 0.5f - cos(a) * 0.36f,
                y1 = 0.45f - sin(a) * 0.32f,
                x2 = 0.5f + cos(a) * 0.36f,
                y2 = 0.45f + sin(a) * 0.32f
            )
        }
    }

    var bowTrail by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var cleaveLine by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }
    var lastTapUpTime by remember { mutableLongStateOf(0L) }
    var recoil by remember { mutableStateOf(0f) }

    // Advance spark physics & recoil at ~60fps only when active
    LaunchedEffect(Unit) {
        while (true) {
            if (sparks.isNotEmpty()) {
                val dt = 0.018f
                val iter = sparks.listIterator()
                while (iter.hasNext()) {
                    val p = iter.next()
                    p.life -= dt
                    if (p.life <= 0f) {
                        iter.remove()
                    } else {
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                        p.vx *= 0.96f
                        p.vy = p.vy * 0.96f + 260f * dt
                    }
                }
            }
            if (recoil > 0.004f) {
                recoil *= 0.85f
            } else {
                recoil = 0f
            }
            delay(16L)
        }
    }

    fun spawnSparks(px: Float, py: Float, count: Int, speed: Float, tint: Color) {
        for (i in 0 until count) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val spd = speed * (0.35f + Random.nextFloat() * 0.9f)
            val life = 0.45f + Random.nextFloat() * 0.55f
            sparks.add(
                SparkParticle(
                    x = px,
                    y = py,
                    vx = cos(angle) * spd,
                    vy = sin(angle) * spd - 65f,
                    life = life,
                    maxLife = life,
                    color = if (i % 3 == 0) Color.White else tint,
                    radius = 2.2f + Random.nextFloat() * 4.2f
                )
            )
        }
        if (sparks.size > 160) {
            sparks.removeRange(0, sparks.size - 160)
        }
    }

    val vibrationX = sin(ambientPhase * 32f) * (rmsEnergy * 4f + recoil * 5f)
    val vibrationY = cos(ambientPhase * 28f) * (rmsEnergy * 3f + recoil * 4f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("photoreal_crystal_stage")
            .pointerInput(activeTool, specimen.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.48f
                    val radius = min(size.width, size.height) * 0.44f
                    if (radius <= 1f) return@awaitEachGesture

                    fun toNorm(pos: Offset): Vec2 = Vec2(
                        x = ((pos.x - cx) / radius).coerceIn(-1.4f, 1.4f),
                        y = ((pos.y - cy) / radius).coerceIn(-1.4f, 1.4f)
                    )

                    val startNorm = toNorm(down.position)
                    when (activeTool) {
                        StudioTool.STRIKE, StudioTool.ORBIT -> {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastTapUpTime < 280L) {
                                onDoubleTapDetonate()
                                spawnSparks(cx, cy, 52, 540f, accent)
                                spawnSparks(cx, cy, 24, 420f, secondary)
                                recoil = 1.0f
                                lastTapUpTime = 0L
                            } else {
                                onStrike(startNorm)
                                spawnSparks(down.position.x, down.position.y, 24, 340f, accent)
                                recoil = 0.65f
                            }
                            var prev = down.position
                            var distAcc = 0f
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    if (ch.uptimeMillis - down.uptimeMillis < 220L) {
                                        lastTapUpTime = SystemClock.uptimeMillis()
                                    }
                                    break
                                }
                                distAcc += hypot(ch.position.x - prev.x, ch.position.y - prev.y)
                                if (distAcc > radius * 0.30f) {
                                    distAcc = 0f
                                    onStrike(toNorm(ch.position))
                                    spawnSparks(ch.position.x, ch.position.y, 12, 260f, accent)
                                }
                                prev = ch.position
                            }
                        }

                        StudioTool.BOW -> {
                            onBowMove(startNorm, 0.4f)
                            bowTrail = listOf(down.position)
                            spawnSparks(down.position.x, down.position.y, 6, 150f, accent)
                            var prev = down.position
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                val spd = (hypot(ch.position.x - prev.x, ch.position.y - prev.y) / 26f).coerceIn(0.2f, 1f)
                                onBowMove(toNorm(ch.position), spd)
                                bowTrail = (bowTrail + ch.position).takeLast(18)
                                spawnSparks(ch.position.x, ch.position.y, 3, 180f, secondary)
                                prev = ch.position
                            }
                            bowTrail = emptyList()
                            onBowEnd()
                        }

                        StudioTool.CLEAVE -> {
                            onCleaveStart(startNorm)
                            cleaveLine = down.position to down.position
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                onCleaveMove(toNorm(ch.position))
                                cleaveLine = down.position to ch.position
                                spawnSparks(ch.position.x, ch.position.y, 3, 220f, Color(0xFFFFCF80))
                                if (!ch.pressed) break
                            }
                            val finalMid = cleaveLine?.let { (a, b) -> Offset((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f) }
                            cleaveLine = null
                            onCleaveEnd()
                            if (finalMid != null) {
                                spawnSparks(finalMid.x, finalMid.y, 44, 480f, accent)
                                recoil = 0.9f
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Subtle breathing ambient aura behind the real crystal cluster
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.48f)
            val glowR = size.minDimension * (0.52f + rmsEnergy * 0.16f + annealFlash * 0.22f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = (0.18f + rmsEnergy * 0.28f + annealFlash * 0.32f).coerceAtMost(0.65f)),
                        secondary.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = c,
                    radius = glowR
                ),
                radius = glowR,
                center = c
            )
        }

        // 2. Real museum-grade photorealistic amethyst crystal cluster photograph
        Image(
            painter = painterResource(id = R.drawable.img_crystal_obsidian_violet),
            contentDescription = specimen.mineralName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scaleBoost = 1.0f + rmsEnergy * 0.032f + recoil * 0.025f + annealFlash * 0.05f
                    scaleX = scaleBoost
                    scaleY = scaleBoost
                    translationX = tilt.x * 14f + vibrationX
                    translationY = -tilt.y * 10f + vibrationY
                    rotationZ = tilt.x * 1.4f
                }
        )

        // 3. Seamless velvet obsidian top & bottom vignette + dynamic color harmony for non-violet specimens
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0xFF070609),
                        0.12f to Color.Transparent,
                        0.84f to Color.Transparent,
                        1.00f to Color(0xFF070609)
                    )
                )
        )

        // 4. Interactive Optics, Chladni Tomography, Cleavage Fissures, Shockwaves, Rocket Sparks
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.48f)
            val baseR = min(size.width, size.height) * 0.42f
            val now = System.currentTimeMillis()

            // For non-default words/alloys, weave a subtle mineral light wash over the crystal
            if (!isDefaultViolet) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                        center = c,
                        radius = baseR * 1.05f
                    ),
                    radius = baseR * 1.05f,
                    center = c,
                    blendMode = BlendMode.Color
                )
            }

            // Moving tilt-driven museum specular light glint across facets
            val glintX = c.x + (tilt.x * 0.8f + cos(ambientPhase) * 0.35f) * baseR * 0.7f
            val glintY = c.y + (-tilt.y * 0.8f + sin(ambientPhase * 1.2f) * 0.28f) * baseR * 0.7f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f + rmsEnergy * 0.18f), Color.Transparent),
                    center = Offset(glintX, glintY),
                    radius = baseR * 0.45f
                ),
                radius = baseR * 0.45f,
                center = Offset(glintX, glintY),
                blendMode = BlendMode.Plus
            )

            // Tomografía: delicate Chladni harmonic interference contours inside the specimen
            if (tomographyEnabled) {
                val domIdx = modeEnergies.indices.maxByOrNull { modeEnergies[it] } ?: 0
                val domMode = specimen.acousticModes.getOrElse(domIdx) { specimen.acousticModes.first() }
                val m = domMode.chladniM.toFloat()
                val n = domMode.chladniN.toFloat()
                val energy = (modeEnergies.getOrElse(domIdx) { 0f } + rmsEnergy * 0.8f).coerceIn(0.06f, 1.0f)

                for (ring in 1..3) {
                    val path = Path()
                    val steps = 64
                    val r0 = baseR * (0.24f * ring)
                    for (s in 0..steps) {
                        val theta = (s.toFloat() / steps) * (2f * PI.toFloat())
                        val wave = cos(m * theta + ambientPhase * 2f) * sin(n * theta - ambientPhase)
                        val r = r0 * (1f + wave * (0.08f + energy * 0.14f))
                        val x = c.x + cos(theta) * r
                        val y = c.y + sin(theta) * r
                        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(
                        path = path,
                        color = (if (ring % 2 == 0) secondary else accent).copy(alpha = 0.10f + energy * 0.34f),
                        style = Stroke(width = 1.2f + energy * 1.4f),
                        blendMode = BlendMode.Plus
                    )
                }
            }

            // Active geological cleavage fissure lines when specimen has been fractured
            fissures.forEach { f ->
                val p1 = Offset(size.width * f.x1, size.height * f.y1)
                val p2 = Offset(size.width * f.x2, size.height * f.y2)
                drawLine(
                    color = accent.copy(alpha = 0.55f + rmsEnergy * 0.4f),
                    start = p1,
                    end = p2,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round,
                    blendMode = BlendMode.Plus
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.90f),
                    start = p1,
                    end = p2,
                    strokeWidth = 2f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                )
            }

            // Expanding Mach shockwave rings & anamorphic lens flare on strike
            shockwaves.forEach { wave ->
                val age = ((now - wave.createdAtMs) / 980f).coerceIn(0f, 1f)
                if (age < 1f) {
                    val pos = Offset(c.x + wave.normalizedX * baseR, c.y + wave.normalizedY * baseR)
                    val col = Color(wave.colorArgb)
                    val alpha = (1f - age) * (1f - age) * 0.78f
                    drawCircle(
                        color = col.copy(alpha = alpha),
                        radius = baseR * (0.06f + age * 1.15f),
                        center = pos,
                        style = Stroke(width = (3.4f - age * 2.4f).coerceAtLeast(0.8f)),
                        blendMode = BlendMode.Plus
                    )
                    if (age < 0.30f) {
                        val flareA = ((0.30f - age) / 0.30f) * 0.65f
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, col.copy(alpha = flareA), Color.White.copy(alpha = flareA), col.copy(alpha = flareA), Color.Transparent),
                                startX = pos.x - size.width * 0.45f,
                                endX = pos.x + size.width * 0.45f
                            ),
                            start = Offset(pos.x - size.width * 0.45f, pos.y),
                            end = Offset(pos.x + size.width * 0.45f, pos.y),
                            strokeWidth = 6f * flareA + 1.5f,
                            blendMode = BlendMode.Plus
                        )
                    }
                }
            }

            // Bow plasma ribbon
            if (bowTrail.size >= 2) {
                val p = Path().apply {
                    moveTo(bowTrail.first().x, bowTrail.first().y)
                    for (i in 1 until bowTrail.size) lineTo(bowTrail[i].x, bowTrail[i].y)
                }
                drawPath(p, color = accent.copy(alpha = 0.5f), style = Stroke(12f, cap = StrokeCap.Round), blendMode = BlendMode.Plus)
                drawPath(p, color = Color.White.copy(alpha = 0.9f), style = Stroke(3f, cap = StrokeCap.Round), blendMode = BlendMode.Plus)
            }

            // Molten cleavage laser preview
            cleaveLine?.let { (start, end) ->
                drawLine(secondary.copy(alpha = 0.55f), start, end, strokeWidth = 10f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                drawLine(Color.White.copy(alpha = 0.95f), start, end, strokeWidth = 2.6f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f))
            }

            // Rocket-style glowing plasma sparks
            sparks.forEach { sp ->
                val t = (sp.life / sp.maxLife).coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = t), sp.color.copy(alpha = t * 0.7f), Color.Transparent),
                        center = Offset(sp.x, sp.y),
                        radius = sp.radius * (1.8f + t)
                    ),
                    radius = sp.radius * (1.8f + t),
                    center = Offset(sp.x, sp.y),
                    blendMode = BlendMode.Plus
                )
            }
        }
    }
}

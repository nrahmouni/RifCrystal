package com.example.genesis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.Breath
import com.example.domain.Rite
import com.example.ui.theme.AmethystSoft
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.JadeTourmaline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun Ritual(b: Breath, rite: Rite, thought: String, note: (Int) -> Unit) {
    val t = b.elapsedMs / 1000f
    var path by remember { mutableStateOf(listOf<Offset>()) }
    var gap by remember { mutableFloatStateOf(1f) }
    if (rite == Rite.RAIN) {
        LaunchedEffect(Unit) {
            var i = 0
            while (true) {
                delay(970)
                note((i++ * 5) % 6)
            }
        }
    }
    if (rite == Rite.ANCHOR) {
        LaunchedEffect(b.cycle) {
            note(b.cycle % 5)
        }
    }
    if (rite == Rite.RIVER && t < 12f && thought.isNotBlank()) {
        val fade = (1f - t / 12f).coerceIn(0f, 1f)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = thought,
                fontFamily = CormorantFontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 22.sp,
                color = QuartzIvory.copy(alpha = fade),
                modifier = Modifier
                    .offset(y = (t * 14f).dp)
                    .background(ObsidianVoid.copy(alpha = 0.42f * fade), RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
    }
    val gestures = when (rite) {
        Rite.STARS -> Modifier.pointerInput(Unit) {
            detectTapGestures {
                path = (path + it).takeLast(10)
                note(path.size)
            }
        }
        Rite.GOLD -> Modifier.pointerInput(Unit) {
            detectDragGestures { change, _ ->
                val last = gap
                gap = ((change.position - Offset(size.width / 2f, size.height / 2f)).getDistance() / size.width * 3f)
                    .coerceIn(0f, 1f)
                if (last > 0.14f && gap <= 0.14f) note(4)
            }
        }
        else -> Modifier
    }
    Canvas(Modifier.fillMaxSize().then(gestures)) {
        val r = size.minDimension * 0.42f
        fun pos(a: Float, dist: Float) = center + Offset(cos(a), sin(a)) * dist
        when (rite) {
            Rite.GARDEN, Rite.BLOOM -> repeat(16) { i ->
                val angle = i * 22.5f + t * 2f
                val growth = if (rite == Rite.GARDEN) min(1f, (b.cycle + 1) / 6f) else b.amplitude
                rotate(angle) {
                    val end = center - Offset(0f, r * (0.56f + 0.5f * growth))
                    val petal = Path().apply {
                        moveTo(center.x, center.y)
                        quadraticTo(center.x - r * 0.3f, end.y + r * 0.2f, end.x, end.y)
                        quadraticTo(center.x + r * 0.3f, end.y + r * 0.2f, center.x, center.y)
                    }
                    drawPath(
                        petal,
                        if (rite == Rite.GARDEN) JadeTourmaline else AmethystSoft,
                        alpha = 0.55f,
                        style = Stroke(2f)
                    )
                    drawCircle(CopperGold, 3f, end)
                }
            }
            Rite.ORBIT, Rite.BREATH -> {
                val radius = r * (0.69f + b.amplitude * 0.32f)
                drawCircle(CopperGold.copy(alpha = 0.55f), radius, style = Stroke(2f))
                drawCircle(CopperGold, 9.dp.toPx(), pos(t * 0.56f, radius))
            }
            Rite.STARS -> {
                path.zipWithNext().forEach { drawLine(CopperGold, it.first, it.second, 3f) }
                path.forEach { drawCircle(QuartzIvory, 9f, it) }
            }
            Rite.GOLD -> for (sign in listOf(-1, 1)) {
                val p = Path()
                for (i in 0..16) {
                    val x = center.x + sign * r * gap * 0.62f + sin(i * 4f) * r * 0.05f
                    val y = center.y - r + i * r / 8f
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                drawPath(p, CopperGold, style = Stroke(if (gap < 0.15f) 9f else 3f, cap = StrokeCap.Round))
            }
            Rite.NIGHT -> drawRect(Color.Black.copy(alpha = min(0.95f, t / 50f)))
            Rite.RIVER, Rite.RAIN -> repeat(52) { i ->
                val p = Offset(size.width * ((i * 0.618f) % 1f), size.height * ((t * 0.43f + i * 0.197f) % 1f))
                drawLine(AmethystSoft.copy(alpha = 0.6f), p, p + Offset(2f, 19f), 2f)
            }
            Rite.ANCHOR -> {
                // Five serene points around the crystal pulsing in sequence with breath cycles (5-4-3-2-1 grounding)
                val litIndex = b.cycle % 5
                val ringRadius = r * (0.78f + b.amplitude * 0.16f)
                drawCircle(
                    color = CopperGold.copy(alpha = 0.18f),
                    radius = ringRadius,
                    style = Stroke(1.5f)
                )
                repeat(5) { idx ->
                    val angle = (-PI / 2.0 + idx * (2.0 * PI / 5.0)).toFloat()
                    val pt = pos(angle, ringRadius)
                    val isActive = idx == litIndex
                    val isPast = idx < litIndex
                    val haloRadius = if (isActive) (18.dp.toPx() + b.amplitude * 16.dp.toPx()) else 10.dp.toPx()
                    val alpha = when {
                        isActive -> 0.55f + b.amplitude * 0.40f
                        isPast -> 0.42f
                        else -> 0.18f
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(CopperGold.copy(alpha = alpha), Color.Transparent),
                            center = pt,
                            radius = haloRadius
                        ),
                        radius = haloRadius,
                        center = pt
                    )
                    drawCircle(
                        color = if (isActive) QuartzIvory else CopperGold.copy(alpha = alpha + 0.18f),
                        radius = if (isActive) 6.5.dp.toPx() else 4.dp.toPx(),
                        center = pt
                    )
                }
            }
            Rite.LANTERN -> {
                // Deep dimming leaving one single warm amber/copper breathing lantern glow at center
                val dimAlpha = min(0.84f, 0.45f + t / 18f)
                drawRect(ObsidianVoid.copy(alpha = dimAlpha))
                val coreRadius = r * (0.58f + b.amplitude * 0.46f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFD89B).copy(alpha = 0.38f + b.amplitude * 0.24f),
                                CopperGold.copy(alpha = 0.22f + b.amplitude * 0.14f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = coreRadius
                        ),
                        radius = coreRadius,
                        center = center
                    )
                }
            Rite.SIGH -> {
                val outerR = r * (0.64f + b.amplitude * 0.38f)
                val innerR = r * (0.42f + b.amplitude * 0.22f)
                val accentColor = if (b.secondSip) QuartzIvory else CopperGold
                drawCircle(
                    color = accentColor.copy(alpha = if (b.inhale) 0.72f else 0.38f),
                    radius = outerR,
                    style = Stroke(if (b.secondSip) 4.dp.toPx() else 2.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.28f + b.amplitude * 0.22f), Color.Transparent),
                        center = center,
                        radius = innerR
                    ),
                    radius = innerR,
                    center = center
                )
                if (b.secondSip) {
                    drawCircle(QuartzIvory.copy(alpha = 0.85f), outerR * 1.07f, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }
}

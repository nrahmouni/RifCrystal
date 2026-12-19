package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.domain.PhonolithSpecimen
import com.example.domain.ShockwaveEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Hardware-accelerated translucent VFX layer rendered directly above the 3D OpenGL crystal:
 * - Anamorphic horizontal lens flares on strike/detonation
 * - Mach-diamond concentric sonic shockwave rings
 * - Live FFT/Waveform aurora filament wrapping around the crystal
 * - First-launch crystallization starburst intro
 */
@Composable
fun CelestialEffectsOverlay(
    specimen: PhonolithSpecimen,
    waveform: List<Float>,
    rmsEnergy: Float,
    shockwaves: List<ShockwaveEvent>,
    annealFlash: Float,
    introProgress: Float,
    modifier: Modifier = Modifier
) {
    val primary = Color(specimen.primaryAccentArgb)
    val secondary = Color(specimen.secondaryAccentArgb)

    Canvas(modifier = modifier.fillMaxSize()) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val baseR = min(size.width, size.height) * 0.40f
        val now = System.currentTimeMillis()

        // 1. Live Audio-Reactive Aurora Waveform Filament Ring
        if (waveform.size >= 16) {
            val auroraPath = Path()
            val count = waveform.size
            for (i in 0..count) {
                val sample = waveform[i % count]
                val theta = (i.toFloat() / count) * (2f * PI.toFloat()) - PI.toFloat() / 2f
                val r = baseR * (0.94f + rmsEnergy * 0.08f) + sample * (baseR * 0.28f)
                val x = center.x + cos(theta) * r
                val y = center.y + sin(theta) * r
                if (i == 0) auroraPath.moveTo(x, y) else auroraPath.lineTo(x, y)
            }
            auroraPath.close()

            drawPath(
                path = auroraPath,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        primary.copy(alpha = (0.16f + rmsEnergy * 0.55f).coerceAtMost(0.85f)),
                        secondary.copy(alpha = (0.12f + rmsEnergy * 0.50f).coerceAtMost(0.80f)),
                        primary.copy(alpha = (0.16f + rmsEnergy * 0.55f).coerceAtMost(0.85f))
                    ),
                    center = center
                ),
                style = Stroke(width = 1.6f + rmsEnergy * 4.2f, cap = StrokeCap.Round),
                blendMode = BlendMode.Plus
            )
        }

        // 2. Mach-Diamond Concentric Sonic Shockwaves + Anamorphic Lens Flare Streaks
        shockwaves.forEach { wave ->
            val age = ((now - wave.createdAtMs) / 1050f).coerceIn(0f, 1f)
            if (age < 1f) {
                val pos = Offset(center.x + wave.normalizedX * baseR, center.y + wave.normalizedY * baseR)
                val waveCol = Color(wave.colorArgb)
                val alpha = (1f - age) * (1f - age) * 0.85f
                val radius = baseR * (0.06f + age * 1.25f * wave.intensity.coerceAtMost(1.5f))

                // Outer supersonic boom ring
                drawCircle(
                    color = waveCol.copy(alpha = alpha),
                    radius = radius,
                    center = pos,
                    style = Stroke(width = (3.8f - age * 2.8f).coerceAtLeast(0.8f)),
                    blendMode = BlendMode.Plus
                )
                // Inner Mach-diamond harmonic echo
                if (age < 0.7f) {
                    drawCircle(
                        color = Color.White.copy(alpha = (0.7f - age) * 0.65f),
                        radius = radius * 0.58f,
                        center = pos,
                        style = Stroke(width = 1.6f),
                        blendMode = BlendMode.Plus
                    )
                }
                // Anamorphic horizontal rocket glare flare on early impact frames
                if (age < 0.35f) {
                    val flareAlpha = ((0.35f - age) / 0.35f) * 0.75f * wave.intensity.coerceAtMost(1.4f)
                    val flareHalfW = size.width * (0.35f + age * 0.65f)
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, waveCol.copy(alpha = flareAlpha), Color.White.copy(alpha = flareAlpha), waveCol.copy(alpha = flareAlpha), Color.Transparent),
                            startX = pos.x - flareHalfW,
                            endX = pos.x + flareHalfW
                        ),
                        start = Offset(pos.x - flareHalfW, pos.y),
                        end = Offset(pos.x + flareHalfW, pos.y),
                        strokeWidth = (10f * flareAlpha).coerceAtLeast(2f),
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Plus
                    )
                }
            }
        }

        // 3. Supernova Detonation / Anneal / Intro Starburst Glare
        val introFlare = (1f - introProgress).coerceIn(0f, 1f)
        val combinedFlash = maxOf(annealFlash, introFlare * 0.85f)
        if (combinedFlash > 0.03f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (combinedFlash * 0.45f).coerceAtMost(0.6f)),
                        primary.copy(alpha = (combinedFlash * 0.30f).coerceAtMost(0.45f)),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseR * (1.2f + combinedFlash * 0.8f)
                ),
                radius = baseR * (1.2f + combinedFlash * 0.8f),
                center = center,
                blendMode = BlendMode.Plus
            )
        }
    }
}

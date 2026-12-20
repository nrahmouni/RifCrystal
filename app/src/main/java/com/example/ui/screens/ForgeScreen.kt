package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.PhoneticCrystallizer
import com.example.domain.PhonolithSpecimen
import com.example.domain.TiltVector
import com.example.ui.PhonolithUiState
import com.example.ui.components.MiniCrystalCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ForgeScreen(
    state: PhonolithUiState,
    tilt: TiltVector,
    onSelectAlpha: (String) -> Unit,
    onSelectBeta: (String) -> Unit,
    onPressureChange: (Float) -> Unit,
    onTemperatureChange: (Int) -> Unit,
    onStartForge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alpha = state.specimens.firstOrNull { it.id == state.forgeAlphaId } ?: state.specimens.firstOrNull()
    val beta = state.specimens.firstOrNull { it.id == state.forgeBetaId } ?: state.specimens.lastOrNull()
    val canForge = alpha != null && beta != null && alpha.id != beta.id && !state.isForging

    val consonance = if (alpha != null && beta != null) {
        PhoneticCrystallizer.computeHarmonicConsonance(
            alpha = alpha,
            beta = beta,
            pressureGpa = state.forgePressureGpa,
            tempCelsius = state.forgeTempCelsius
        )
    } else 0f

    val previewAlloy = remember(alpha?.id, beta?.id, state.forgePressureGpa, state.forgeTempCelsius) {
        if (alpha != null && beta != null && alpha.id != beta.id) {
            PhoneticCrystallizer.alloySpecimens(alpha, beta, state.forgePressureGpa, state.forgeTempCelsius)
        } else null
    }

    val isSuperheated = tilt.shakeMagnitude > 0.35f

    Box(modifier = modifier.fillMaxSize()) {
        // Full Solar Corona cosmic forge backdrop
        Image(
            painter = painterResource(id = R.drawable.img_solar_corona_1797721219155),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.24f + if (state.isForging) state.forgeProgress * 0.28f else 0f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.68f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ForgeChamberHero(
                    alpha = alpha,
                    beta = beta,
                    pressureGpa = state.forgePressureGpa,
                    tempCelsius = state.forgeTempCelsius,
                    consonance = consonance,
                    isForging = state.isForging,
                    forgeProgress = state.forgeProgress,
                    isSuperheated = isSuperheated
                )

                SpecimenSlotPicker(
                    label = stringResource(R.string.forge_slot_a),
                    specimens = state.specimens,
                    selectedId = alpha?.id.orEmpty(),
                    accentColor = MaterialTheme.colorScheme.primary,
                    onSelect = onSelectAlpha,
                    testTagPrefix = "forge_alpha"
                )

                SpecimenSlotPicker(
                    label = stringResource(R.string.forge_slot_b),
                    specimens = state.specimens,
                    selectedId = beta?.id.orEmpty(),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onSelect = onSelectBeta,
                    testTagPrefix = "forge_beta"
                )

                // Tectonic Pressure & Blackbody Geothermal Controls
                val blackbodyColor = blackbodyTempColor(state.forgeTempCelsius)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, blackbodyColor.copy(alpha = 0.40f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.forge_pressure), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "%.1f GPa".format(state.forgePressureGpa),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = state.forgePressureGpa,
                                onValueChange = onPressureChange,
                                valueRange = 0.5f..12.0f,
                                enabled = !state.isForging,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("forge_pressure_slider")
                            )
                        }

                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.forge_temperature), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${state.forgeTempCelsius} °C",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = blackbodyColor
                                )
                            }
                            Slider(
                                value = state.forgeTempCelsius.toFloat(),
                                onValueChange = { onTemperatureChange(it.roundToInt()) },
                                valueRange = 200f..1400f,
                                enabled = !state.isForging,
                                colors = SliderDefaults.colors(
                                    thumbColor = blackbodyColor,
                                    activeTrackColor = blackbodyColor
                                ),
                                modifier = Modifier.testTag("forge_temp_slider")
                            )
                        }
                    }
                }

                if (previewAlloy != null) {
                    val alloyAccent = Color(previewAlloy.primaryAccentArgb)
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, alloyAccent.copy(alpha = 0.50f)),
                        modifier = Modifier.fillMaxWidth().testTag("forge_preview_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MiniCrystalCanvas(
                                specimen = previewAlloy,
                                modifier = Modifier.size(64.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "ALEACIÓN RESULTANTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = alloyAccent
                                )
                                Text(
                                    text = previewAlloy.mineralName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${previewAlloy.crystalSystem.displayName} · ${previewAlloy.mohsHardness} Mohs · ${previewAlloy.fundamentalHz.roundToInt()} Hz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = previewAlloy.formula,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (alpha != null && beta != null && alpha.id == beta.id) {
                    Text(
                        text = stringResource(R.string.forge_select_two),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Button(
                    onClick = onStartForge,
                    enabled = canForge,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = blackbodyColor,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("forge_alloy_button")
                ) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(if (state.isForging) R.string.forge_forging else R.string.forge_action),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ForgeChamberHero(
    alpha: PhonolithSpecimen?,
    beta: PhonolithSpecimen?,
    pressureGpa: Float,
    tempCelsius: Int,
    consonance: Float,
    isForging: Boolean,
    forgeProgress: Float,
    isSuperheated: Boolean
) {
    val transition = rememberInfiniteTransition(label = "forge_crucible")
    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = if (isForging) 1200 else 6500, easing = LinearEasing), RepeatMode.Restart),
        label = "forge_orbit"
    )

    val heatColor = blackbodyTempColor(tempCelsius)
    val alphaColor = alpha?.let { Color(it.primaryAccentArgb) } ?: MaterialTheme.colorScheme.primary
    val betaColor = beta?.let { Color(it.primaryAccentArgb) } ?: MaterialTheme.colorScheme.secondary
    val pressureFactor = ((pressureGpa - 0.5f) / 11.5f).coerceIn(0f, 1f)

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, heatColor.copy(alpha = if (isForging) 0.85f else 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.forge_title), modifier = Modifier.weight(1f),
                        fontFamily = com.example.ui.theme.CormorantFontFamily,
                        style = MaterialTheme.typography.headlineMedium)
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = if (isSuperheated) heatColor.copy(alpha = 0.30f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (isSuperheated) heatColor else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = heatColor, modifier = Modifier.size(14.dp))
                            Text(
                                text = stringResource(if (isSuperheated) R.string.forge_superheated else R.string.forge_shake_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSuperheated) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.forge_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Twin orbiting crystals + roaring plasma crucible + slag embers
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(194.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        val maxR = size.minDimension * 0.48f * (1f - pressureFactor * 0.22f)

                        // Blackbody plasma vortex core
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.35f + forgeProgress * 0.5f),
                                    heatColor.copy(alpha = 0.45f + forgeProgress * 0.4f),
                                    alphaColor.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = c,
                                radius = maxR * 1.45f
                            ),
                            radius = maxR * 1.45f,
                            center = c,
                            blendMode = BlendMode.Plus
                        )
                        // Hydraulic tectonic compression ring
                        drawCircle(
                            color = heatColor.copy(alpha = 0.85f),
                            radius = maxR,
                            center = c,
                            style = Stroke(width = 2.5f + pressureFactor * 4.5f)
                        )
                        // Rising incandescent slag sparks
                        for (i in 0 until 18) {
                            val phase = orbitAngle * 2f + i * 0.55f
                            val sparkR = maxR * (0.35f + ((i * 19 % 10) * 0.09f)) * (1f - forgeProgress * 0.35f)
                            val sx = c.x + cos(phase) * sparkR
                            val sy = c.y + sin(phase * 1.3f) * sparkR * 0.65f
                            drawCircle(
                                color = if (i % 2 == 0) heatColor else Color.White,
                                radius = 2.2f + (if (isForging) 2.5f else 0f),
                                center = Offset(sx, sy),
                                blendMode = BlendMode.Plus
                            )
                        }
                    }

                    // Orbiting Alpha & Beta Crystals spiraling inward
                    val spiral = 1f - forgeProgress
                    val orbit = if (isForging) forgeProgress * forgeProgress * 12.57f else 0f
                    val orbitDist = 82f * spiral * (1f - pressureFactor * 0.22f)
                    if (alpha != null) {
                        MiniCrystalCanvas(
                            specimen = alpha,
                            yaw = orbitAngle,
                            modifier = Modifier
                                .size(114.dp)
                                .graphicsLayer {
                                    translationX = cos(orbit) * orbitDist * density
                                    translationY = sin(orbit) * 32f * spiral * density
                                    scaleX = 1f - forgeProgress * 0.65f
                                    scaleY = scaleX
                                    rotationZ = -8f
                                }
                        )
                    }
                    if (beta != null) {
                        MiniCrystalCanvas(
                            specimen = beta,
                            yaw = -orbitAngle,
                            modifier = Modifier
                                .size(114.dp)
                                .graphicsLayer {
                                    translationX = cos(orbit + PI.toFloat()) * orbitDist * density
                                    translationY = sin(orbit + PI.toFloat()) * 32f * spiral * density
                                    scaleX = 1f - forgeProgress * 0.65f
                                    scaleY = scaleX
                                    rotationZ = 8f
                                }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val harmonicLabel = when {
                        consonance >= 0.88f -> "Resonancia sublime"
                        consonance >= 0.72f -> "Acorde estable"
                        consonance >= 0.56f -> "Tensión mineral"
                        else -> "Disonancia volcánica"
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${stringResource(R.string.forge_consonance)} · $harmonicLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(consonance * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            color = heatColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { consonance.coerceIn(0f, 1f) },
                        color = heatColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(MaterialTheme.shapes.small)
                    )
                }

                if (isForging) {
                    LinearProgressIndicator(
                        progress = { forgeProgress },
                        color = heatColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Physical blackbody radiation color approximation:
 * 200°C (deep cinnabar) -> 700°C (molten amber) -> 1050°C (solar gold) -> 1400°C (incandescent white-blue).
 */
private fun blackbodyTempColor(celsius: Int): Color {
    val t = ((celsius - 200f) / 1200f).coerceIn(0f, 1f)
    return when {
        t < 0.35f -> lerpColor(Color(0xFFC83E3B), Color(0xFFF57C28), t / 0.35f)
        t < 0.72f -> lerpColor(Color(0xFFF57C28), Color(0xFFFFCF5C), (t - 0.35f) / 0.37f)
        else -> lerpColor(Color(0xFFFFCF5C), Color(0xFF9EE7FF), (t - 0.72f) / 0.28f)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f
)

@Composable
private fun SpecimenSlotPicker(
    label: String,
    specimens: List<PhonolithSpecimen>,
    selectedId: String,
    accentColor: Color,
    onSelect: (String) -> Unit,
    testTagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = accentColor)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
            items(specimens, key = { "${testTagPrefix}_${it.id}" }) { specimen ->
                val selected = specimen.id == selectedId
                val itemAccent = Color(specimen.primaryAccentArgb)
                Surface(
                    onClick = { onSelect(specimen.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) itemAccent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) itemAccent else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.width(156.dp).testTag("${testTagPrefix}_${specimen.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniCrystalCanvas(specimen = specimen, modifier = Modifier.size(40.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(specimen.mineralName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${specimen.fundamentalHz.roundToInt()} Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

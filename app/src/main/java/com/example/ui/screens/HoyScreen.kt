package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CircadianMoment
import com.example.domain.GardenLayout
import com.example.domain.TiltVector
import com.example.domain.Vec2
import com.example.gl.CelestialCrystalViewport
import com.example.ui.AppDestination
import com.example.ui.PhonolithUiState
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory

@Composable
fun HoyScreen(
    state: PhonolithUiState,
    tilt: TiltVector,
    onSelectMoment: (CircadianMoment) -> Unit,
    onStartFocus: (CircadianMoment, Int) -> Unit,
    onTogglePauseFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onStartSigh: (Int) -> Unit,
    onSaveIntention: (String) -> Unit,
    onOpenDestination: (AppDestination) -> Unit,
    onStrike: (Vec2) -> Unit,
    onOpenArrival: () -> Unit,
    modifier: Modifier = Modifier
) {
    val specimen = state.displaySpecimen ?: return
    val moment = state.activeMoment
    val momentColor = Color(moment.tintArgb)
    val session = state.focusSession
    var showIntentionDialog by remember { mutableStateOf(false) }
    var selectedFocusMins by remember(moment) { mutableIntStateOf(moment.defaultMinutes) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top circadian header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenArrival)
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                        .testTag("hoy_mood_trigger")
                ) {
                    Icon(
                        imageVector = when (moment) {
                            CircadianMoment.ALBA -> Icons.Outlined.WbTwilight
                            CircadianMoment.NOCHE -> Icons.Outlined.NightsStay
                            else -> Icons.Outlined.AutoAwesome
                        },
                        contentDescription = null,
                        tint = momentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = state.activeEmotion?.label ?: moment.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = QuartzIvory
                    )
                }

                Text(
                    text = "ETAPA ${state.evolution.displayStage.ordinalNumber}/7",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    color = CopperGold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenDestination(AppDestination.GARDEN) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            // Editorial greeting
            Text(
                text = if (session != null) {
                    if (session.inWarmUp) "Antesala serena" else session.moment.label
                } else {
                    moment.title
                },
                fontFamily = CormorantFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 34.sp,
                lineHeight = 38.sp,
                color = QuartzIvory,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (session != null) {
                    if (session.inWarmUp) {
                        "Preparando el oído antes del bloque (${GardenLayout.formatClock(session.warmUpSeconds - session.elapsedSeconds)})"
                    } else {
                        "Restan ${GardenLayout.formatClock(session.remainingSeconds)} · respira al compás de la luz"
                    }
                } else {
                    "${state.evolution.displayStage.label} · ${state.evolution.displaySpecies.label}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = QuartzIvory.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )

            // Living 3D evolved base stone with peripheral focus halo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (session != null) 380.dp else 300.dp),
                contentAlignment = Alignment.Center
            ) {
                CelestialCrystalViewport(
                    scene = state.scene,
                    specimen = specimen,
                    shards = state.shards,
                    activeTool = com.example.domain.StudioTool.STRIKE,
                    backdrop = state.backdrop,
                    tomographyEnabled = session == null && state.tomographyEnabled,
                    modeEnergies = state.modeEnergies,
                    tilt = tilt,
                    annealFlash = state.annealFlash,
                    breath = state.breath?.amplitude ?: 0f,
                    keepAwake = session != null,
                    snapshotRequestId = 0L,
                    onSnapshotCaptured = {},
                    onStrike = onStrike,
                    onDoubleTapDetonate = {},
                    onBowMove = { _, _ -> },
                    onBowEnd = {},
                    onCleaveStart = {},
                    onCleaveMove = {},
                    onCleaveEnd = {},
                    kintsugiLevel = state.mirrorProfile.kintsugiLevel,
                    clarityLevel = state.mirrorProfile.clarityLevel,
                    dispersionFactor = state.activeEmotion?.dispersionFactor ?: 1f,
                    elevationOffset = state.activeEmotion?.elevationOffset ?: 0f,
                    orbitSpeedMultiplier = if (session != null) 0.35f else (state.activeEmotion?.orbitSpeedMultiplier ?: 0.8f),
                    sevenDayColors = if (state.mirrorProfile.totalDays > 0) state.mirrorProfile.lastSevenColors else emptyList(),
                    evolutionStage = state.evolution.displayStage.ordinal,
                    modifier = Modifier.fillMaxSize()
                )

                // Peripheral halo arc for Focus / Sleep sessions (zero stressful flashing timers)
                if (session != null) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                        val dia = size.minDimension
                        val topLeft = Offset((size.width - dia) / 2f, (size.height - dia) / 2f)
                        drawArc(
                            color = HairlineOutline.copy(alpha = 0.45f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(dia, dia),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = momentColor,
                            startAngle = -90f,
                            sweepAngle = 360f * session.progress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(dia, dia),
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // Daily intention line floating below the stone
            if (session == null) {
                Surface(
                    onClick = { showIntentionDialog = true },
                    shape = RoundedCornerShape(24.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("daily_intention_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Edit, null, tint = CopperGold, modifier = Modifier.size(16.dp))
                        Text(
                            text = state.dailyIntention.ifBlank { "Escribe una sola intención para hoy…" },
                            fontFamily = CormorantFontFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = 17.sp,
                            color = if (state.dailyIntention.isBlank()) QuartzIvory.copy(alpha = 0.62f) else QuartzIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Active Focus / Sleep controls
            AnimatedVisibility(visible = session != null, enter = fadeIn(), exit = fadeOut()) {
                session?.let { s ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                    ) {
                        Button(
                            onClick = onTogglePauseFocus,
                            colors = ButtonDefaults.buttonColors(containerColor = momentColor, contentColor = ObsidianVoid),
                            modifier = Modifier.heightIn(min = 50.dp).weight(1f)
                        ) {
                            Icon(if (s.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (s.isPaused) "Seguir" else "Pausar")
                        }
                        OutlinedButton(
                            onClick = onStopFocus,
                            modifier = Modifier.heightIn(min = 50.dp).weight(1f)
                        ) {
                            Icon(Icons.Outlined.Stop, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Cerrar")
                        }
                    }
                }
            }

            if (session == null) {
                // 4 Circadian moment pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircadianMoment.entries.forEach { m ->
                        FilterChip(
                            selected = m == moment,
                            onClick = { onSelectMoment(m) },
                            label = { Text(m.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Primary Moment Action Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF14111C),
                    border = BorderStroke(1.dp, momentColor.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = moment.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = QuartzIvory.copy(alpha = 0.84f)
                        )

                        if (moment == CircadianMoment.FOCO || moment == CircadianMoment.NOCHE) {
                            val options = if (moment == CircadianMoment.FOCO) listOf(25, 45, 60) else listOf(15, 30, 60)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                options.forEach { mins ->
                                    FilterChip(
                                        selected = selectedFocusMins == mins,
                                        onClick = { selectedFocusMins = mins },
                                        label = { Text("$mins min") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                when (moment) {
                                    CircadianMoment.ALBA -> onStartSigh(5)
                                    CircadianMoment.FOCO -> onStartFocus(moment, selectedFocusMins)
                                    CircadianMoment.CALMA -> onOpenDestination(AppDestination.STUDIO)
                                    CircadianMoment.NOCHE -> onStartFocus(moment, selectedFocusMins)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = momentColor, contentColor = ObsidianVoid),
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("hoy_primary_cta")
                        ) {
                            Icon(Icons.Outlined.Spa, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (moment) {
                                    CircadianMoment.FOCO -> "Foco · $selectedFocusMins min (+3 min antesala)"
                                    CircadianMoment.NOCHE -> "Farol de sueño · $selectedFocusMins min"
                                    else -> moment.ctaLabel
                                },
                                fontFamily = CormorantFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp
                            )
                        }

                        if (moment == CircadianMoment.CALMA) {
                            OutlinedButton(
                                onClick = { onOpenDestination(AppDestination.GARDEN) },
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Escribir reflexión y plantar gema")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Subtle, guilt-free base stone evolution whisper bar
                Surface(
                    onClick = { onOpenDestination(AppDestination.GARDEN) },
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF100E16),
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Evolución de tu piedra",
                                style = MaterialTheme.typography.labelMedium,
                                color = CopperGold
                            )
                            Text(
                                text = state.evolution.nextStage?.let { "Próxima: ${it.label}" } ?: "Plenitud alcanzada",
                                style = MaterialTheme.typography.labelSmall,
                                color = QuartzIvory.copy(alpha = 0.65f)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { state.evolution.progressToNextStage },
                            color = momentColor,
                            trackColor = HairlineOutline,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                        )
                        Text(
                            text = "${state.evolution.calmMinutesTotal} min en calma · ${state.evolution.journalCount} gemas · ${state.evolution.loopCount} bucles · nunca retrocede",
                            style = MaterialTheme.typography.labelSmall,
                            color = QuartzIvory.copy(alpha = 0.56f)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    if (showIntentionDialog) {
        var draft by remember { mutableStateOf(state.dailyIntention) }
        AlertDialog(
            onDismissRequest = { showIntentionDialog = false },
            containerColor = Color(0xFF16131E),
            title = { Text("Intención de hoy", fontFamily = CormorantFontFamily, color = QuartzIvory) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(80) },
                    label = { Text("Una frase corta para habitar hoy") },
                    singleLine = false,
                    maxLines = 3
                )
            },
            confirmButton = {
                TextButton(onClick = { onSaveIntention(draft); showIntentionDialog = false }) {
                    Text("Guardar", color = CopperGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showIntentionDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Hardware
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.Music
import com.example.domain.Rite
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.Tune
import com.example.domain.PhonolithSpecimen
import com.example.domain.StudioTool
import com.example.domain.TiltVector
import com.example.domain.Vec2
import com.example.ui.PhonolithUiState
import com.example.ui.components.CrystalEmblemIcon
import com.example.ui.components.DiamondOutlineIcon
import com.example.ui.components.FractureBranchIcon
import com.example.gl.CelestialCrystalViewport
import com.example.domain.ChamberBackdrop
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.ui.components.TetrahedronOutlineIcon
import com.example.ui.components.WaveformBarsIcon
import com.example.ui.theme.AmethystDeep
import com.example.ui.theme.AmethystGlow
import com.example.ui.theme.AmethystSoft
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun StudioScreen(
    onPanel:(Int)->Unit,
    onRitualNote:(Int)->Unit,
    state: PhonolithUiState,
    tilt: TiltVector,
    onToggleBreathing: () -> Unit,
    onBackdrop: (ChamberBackdrop) -> Unit,
    onCapture: () -> Unit,
    onCaptured: (android.graphics.Bitmap?) -> Unit,
    onSelectTool: (StudioTool) -> Unit,
    onToggleTomography: () -> Unit,
    onToggleMute: () -> Unit,
    onStrike: (Vec2) -> Unit,
    onDoubleTapDetonate: () -> Unit,
    onBowMove: (Vec2, Float) -> Unit,
    onBowEnd: () -> Unit,
    onCleaveStart: (Vec2) -> Unit,
    onCleaveMove: (Vec2) -> Unit,
    onCleaveEnd: () -> Unit,
    onAnneal: () -> Unit,
    onUndo: () -> Unit,
    onToggleFps: () -> Unit,
    onFpsUpdate: (Int) -> Unit,
    onOpenCrystallize: () -> Unit,
    onOpenArrival: () -> Unit = {},
    onOpenMirror: () -> Unit = {},
    onOpenLightCapsule: () -> Unit = {},
    onToggleFavoriteLine: (String) -> Unit = {},
    onToggleLoopPlay: () -> Unit = {},
    onToggleLoopRecord: () -> Unit = {},
    onToggleLoopLayerMute: (com.example.domain.LoopLayer) -> Unit = {},
    onAddDropToLoop: () -> Unit = {},
    onSaveLoop: (String) -> Unit = {},
    onClearLoop: () -> Unit = {},
    onSelectNatureMode: (com.example.domain.NatureSoundMode) -> Unit = {},
    onOpenWorlds: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val specimen = state.displaySpecimen ?: state.activeSpecimen ?: return
    val ctx=LocalContext.current
    val playing by Music.playing.collectAsState()
    val accent = Color(specimen.primaryAccentArgb)
    val breath = state.breath
    val subtitleType = if (specimen.isHybrid) "Aleación metamórfica" else "Cristal acústico · ${if (specimen.id == "starter_obsidiana") "Cuarzo" else specimen.crystalSystem.displayName}"

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentAlignment = Alignment.TopCenter
    ) {
        val scroll = rememberScrollState()
        val height = maxHeight.coerceAtLeast(if (breath == null) 582.dp else 440.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .height(height)
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // 1. Minimalist Luxury Wordmark Header + Mute Button
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, CopperGold.copy(alpha = 0.55f))
                                )
                            )
                    )
                    CrystalEmblemIcon(
                        color = CopperGold,
                        strokeWidthPx = 2.4f,
                        modifier = Modifier.size(width = 20.dp, height = 28.dp)
                    )
                    Text(
                        text = "PHONOLITH",
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        letterSpacing = 3.2.sp,
                        color = QuartzIvory
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(CopperGold.copy(alpha = 0.55f), Color.Transparent)
                                )
                            )
                    )
                }

                var expanded by remember { mutableStateOf(false) }
                Box(Modifier.align(Alignment.CenterStart)) {
                    IconButton(onClick = { expanded = true }, modifier = Modifier.testTag("choose_sky")) {
                        Icon(Icons.Outlined.AutoAwesome, "Opciones del cristal", tint = CopperGold,
                            modifier = Modifier.size(21.dp))
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Fondos y ajustes", color = CopperGold) },
                            onClick = { expanded = false; onOpenWorlds() }
                        )
                        DropdownMenuItem(
                            text = { Text("Mi cristal · Cámara / QR") },
                            onClick = { expanded = false; onPanel(1) }
                        )
                        DropdownMenuItem(
                            text = { Text("Espejo vivo") },
                            onClick = { expanded = false; onOpenMirror() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_snapshot)) },
                            onClick = { expanded = false; onCapture() }
                        )
                    }
                }

                // Circular outlined audio button on top right
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleMute)
                        .testTag("toggle_mute_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.dp, QuartzIvory.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = stringResource(R.string.action_mute_toggle),
                            tint = if (state.muted) MaterialTheme.colorScheme.error else QuartzIvory.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 2. Centered Editorial Serif Title & Italic Subtitle
            Text(
                text = if(breath!=null && state.rite!=Rite.BREATH) state.rite.label else when (breath?.inhale) {
                    true -> "Inspira"
                    false -> "Espira"
                    null -> specimen.mineralName
                },
                fontFamily = CormorantFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                color = QuartzIvory,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (breath == null) subtitleType else specimen.mineralName,
                fontFamily = CormorantFontFamily,
                fontWeight = FontWeight.Normal,
                fontStyle = FontStyle.Italic,
                fontSize = 18.sp,
                color = QuartzIvory.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenArrival)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("studio_mood_pill")
            ) {
                val emo = state.activeEmotion
                Box(
                    modifier = Modifier
                        .width(if (emo != null) 8.dp else 34.dp)
                        .height(if (emo != null) 8.dp else 2.dp)
                        .background(if (emo != null) Color(emo.tintArgb) else accent.copy(alpha = 0.9f), CircleShape)
                )
                if (emo != null) {
                    Text(
                        text = emo.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = QuartzIvory.copy(alpha = 0.78f),
                        letterSpacing = 1.2.sp
                    )
                }
            }
            val verse = state.activeLine
            if (!state.onlyLightMode && verse != null && breath == null) {
                val saved = verse.text in state.favoriteLines
                Text(
                    text = verse.text,
                    fontFamily = CormorantFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp,
                    color = if (saved) CopperGold else QuartzIvory.copy(alpha = 0.68f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .clickable { onToggleFavoriteLine(verse.text) }
                )
            }

            // 3. Unobstructed Photorealistic Crystal Cluster Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CelestialCrystalViewport(
                    scene = state.scene,
                    modifier = Modifier.fillMaxSize(),
                    backdrop = if(breath!=null) state.rite.world else state.backdrop,
                    snapshotRequestId = state.snapshotRequestId,
                    onSnapshotCaptured = onCaptured,
                    keepAwake = breath != null,
                    breath = breath?.amplitude ?: 0f,
                    specimen = specimen,
                    shards = state.shards,
                    activeTool = if (breath == null) state.activeTool else StudioTool.ORBIT,
                    tomographyEnabled = state.tomographyEnabled && breath == null,
                    modeEnergies = state.modeEnergies,
                    tilt = tilt,
                    annealFlash = state.annealFlash,
                    heatGlow = (state.rmsEnergy * 0.65f + state.annealFlash * 0.55f).coerceIn(0f, 1.2f),
                    kintsugiLevel = state.mirrorProfile.kintsugiLevel,
                    clarityLevel = state.mirrorProfile.clarityLevel,
                    dispersionFactor = state.activeEmotion?.dispersionFactor ?: 1f,
                    elevationOffset = state.activeEmotion?.elevationOffset ?: 0f,
                    orbitSpeedMultiplier = state.activeEmotion?.orbitSpeedMultiplier ?: 1f,
                    sevenDayColors = if (state.mirrorProfile.totalDays > 0) state.mirrorProfile.lastSevenColors else emptyList(),
                    evolutionStage = state.evolution.displayStage.ordinal,
                    onFpsUpdate = onFpsUpdate,
                    onStrike = onStrike,
                    onDoubleTapDetonate = onDoubleTapDetonate,
                    onBowMove = onBowMove,
                    onBowEnd = onBowEnd,
                    onCleaveStart = onCleaveStart,
                    onCleaveMove = onCleaveMove,
                    onCleaveEnd = onCleaveEnd
                )

                if (state.showFps && breath == null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianVoid.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, HairlineOutline),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 4.dp)
                            .testTag("fps_badge")
                    ) {
                        Text(
                            text = "${state.currentFps} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.copy(alpha = 0.9f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if(breath!=null) com.example.genesis.Ritual(breath,state.rite,state.thought,onRitualNote)
                if (breath == null && !state.isCleaved) {
                    Surface(
                        onClick = onToggleBreathing,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 6.dp)
                            .testTag("breathe"),
                        color = ObsidianVoid.copy(alpha = 0.76f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.35f))
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Spa, null, tint = CopperGold, modifier = Modifier.size(16.dp))
                            Text("Respirar · 1 min", color = QuartzIvory, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if(state.isCleaved) androidx.compose.material3.TextButton(onClick=onUndo,modifier=Modifier.align(Alignment.TopStart)) {
                    Text("Deshacer",color=QuartzIvory)
                }
                // Anneal floating chip appears only when cleaved into shards
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.isCleaved && breath == null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                ) {
                    Surface(
                        onClick = onAnneal,
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF1A1424).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
                        modifier = Modifier.testTag("anneal_shards_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Healing, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${stringResource(R.string.action_anneal)} (${state.shards.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = QuartzIvory
                            )
                        }
                    }
                }
            }

            if (breath != null) {
                Text(
                    text = if(breath.duration==Long.MAX_VALUE) "∞" else "${breath.remaining} s",
                    color = CopperGold,
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(12.dp))
                Canvas(Modifier.fillMaxWidth(0.55f).height(8.dp)) {
                    val half = size.width * 0.5f
                    val span = half * breath.amplitude
                    drawLine(HairlineOutline, Offset(0f,center.y), Offset(size.width,center.y), 2.dp.toPx())
                    drawLine(accent, Offset(half-span,center.y), Offset(half+span,center.y), 2.dp.toPx())
                    drawCircle(QuartzIvory, 3.dp.toPx(), Offset(half-span,center.y))
                    drawCircle(QuartzIvory, 3.dp.toPx(), Offset(half+span,center.y))
                }
                Spacer(Modifier.height(16.dp))
                Surface(
                    onClick = onToggleBreathing,
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Text("Terminar sesión", color = QuartzIvory,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp))
                }
                Spacer(Modifier.height(24.dp))
            } else {
                // Contextual subtle gesture hint
                val hintRes = when {
                    state.isCleaved -> R.string.hint_cleaved_ready
                    state.activeTool == StudioTool.BOW -> R.string.hint_bow
                    state.activeTool == StudioTool.CLEAVE -> R.string.hint_cleave
                    state.activeTool == StudioTool.ORBIT -> R.string.hint_orbit
                    else -> R.string.hint_strike
                }
                Text(
                    text = stringResource(hintRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = QuartzIvory.copy(alpha = 0.56f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )

                // 4. Calm Stone Care Progress Card (Limpiar / Pulir / Transformar + Nature Voice)
                CareRitualCard(
                    care = state.stoneCare,
                    accent = accent,
                    onCycleNatureMode = {
                        val all = com.example.domain.NatureSoundMode.entries
                        val next = all[(state.stoneCare.natureMode.ordinal + 1) % all.size]
                        onSelectNatureMode(next)
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                var showLooper by remember { mutableStateOf(state.loopPlaying || state.loopRecording) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (state.muted) onToggleMute(); Music.toggle(ctx, specimen) }) {
                        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Reproducir o pausar", tint = accent)
                    }
                    AcousticSpectrumRibbon(
                        state.modeEnergies, state.waveform, state.rmsEnergy, accent,
                        Modifier.weight(1f).height(32.dp).clickable { onPanel(2) }
                    )
                    Surface(
                        onClick = { showLooper = !showLooper },
                        shape = CircleShape,
                        color = if (showLooper || state.loopPlaying || state.loopRecording) accent.copy(alpha = 0.22f) else Color.Transparent,
                        border = BorderStroke(1.dp, if (showLooper) accent.copy(alpha = 0.65f) else HairlineOutline)
                    ) {
                        Text(
                            text = if (state.loopRecording) "● Bucle" else "Bucle",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showLooper || state.loopPlaying) accent else QuartzIvory.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    IconButton(onClick = { onPanel(2) }) { Icon(Icons.Outlined.Tune, "Sonido y temporizador", tint = CopperGold) }
                }
                AnimatedVisibility(visible = showLooper) {
                    CrystalLoopStrip(
                        playing = state.loopPlaying,
                        recording = state.loopRecording,
                        currentStep = state.loopStep,
                        eventsCount = state.loopEvents.size,
                        mutedLayers = state.loopMutedLayers,
                        accent = accent,
                        onTogglePlay = onToggleLoopPlay,
                        onToggleRecord = onToggleLoopRecord,
                        onToggleMute = onToggleLoopLayerMute,
                        onAddDrop = onAddDropToLoop,
                        onSave = { onSaveLoop("Pieza #${state.savedLoops.size + 1}") },
                        onClear = onClearLoop
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                // 6. Three-Segment Mode Switcher (Golpear | Frotar | Fracturar)
                ModeCapsuleSelector(
                    activeTool = state.activeTool,
                    accentColor = accent,
                    onSelectTool = onSelectTool
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 7. Primary Lavender CTA ("Cristalizar frase") + Outlined "Tomografía" Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenCrystallize,
                        shape = RoundedCornerShape(30.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1.45f)
                            .height(54.dp)
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(AmethystSoft, AmethystGlow, AmethystDeep)
                                ),
                                shape = RoundedCornerShape(30.dp)
                            )
                            .testTag("crystallize_fab")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CrystalEmblemIcon(
                                color = ObsidianVoid,
                                strokeWidthPx = 2.8f,
                                modifier = Modifier.size(width = 16.dp, height = 22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.action_crystallize),
                                fontFamily = CormorantFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 19.sp,
                                maxLines = 1,
                                color = ObsidianVoid
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleTomography,
                        shape = RoundedCornerShape(30.dp),
                        color = if (state.tomographyEnabled) Color(0xFF1A1424) else ObsidianVoid,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (state.tomographyEnabled) accent.copy(alpha = 0.72f) else QuartzIvory.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("toggle_tomography_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = null,
                                tint = if (state.tomographyEnabled) accent else QuartzIvory.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_tomography),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (state.tomographyEnabled) QuartzIvory else QuartzIvory.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun TelemetryPillCard(
    specimen: PhonolithSpecimen,
    liveHz: Float
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF121016).copy(alpha = 0.90f),
        border = BorderStroke(1.dp, HairlineOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Fundamental
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                WaveformBarsIcon(color = CopperGold, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = stringResource(R.string.label_fundamental),
                        style = MaterialTheme.typography.labelSmall,
                        color = QuartzIvory.copy(alpha = 0.65f)
                    )
                    AnimatedContent(
                        targetState = liveHz.roundToInt(),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "hz_val"
                    ) { hz ->
                        Text(
                            text = "$hz Hz",
                            style = MaterialTheme.typography.labelLarge,
                            color = QuartzIvory
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(QuartzIvory.copy(alpha = 0.16f))
            )

            // Dureza
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                DiamondOutlineIcon(color = CopperGold, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = stringResource(R.string.label_mohs),
                        style = MaterialTheme.typography.labelSmall,
                        color = QuartzIvory.copy(alpha = 0.65f)
                    )
                    val mohsLabel = if (specimen.mohsHardness % 1f == 0f) {
                        "${specimen.mohsHardness.roundToInt()} Mohs"
                    } else {
                        "${specimen.mohsHardness} Mohs"
                    }
                    Text(
                        text = mohsLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = QuartzIvory
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(QuartzIvory.copy(alpha = 0.16f))
            )

            // Sistema
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                TetrahedronOutlineIcon(color = CopperGold, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = stringResource(R.string.label_system),
                        style = MaterialTheme.typography.labelSmall,
                        color = QuartzIvory.copy(alpha = 0.65f)
                    )
                    Text(
                        text = specimen.crystalSystem.displayName.lowercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = QuartzIvory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AcousticSpectrumRibbon(
    modeEnergies: List<Float>,
    waveform: List<Float>,
    rmsEnergy: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val baseY = h * 0.88f
        val samples = 110
        val linePath = Path()
        val fillPath = Path()

        fillPath.moveTo(0f, baseY)
        for (i in 0..samples) {
            val u = i.toFloat() / samples
            val x = u * w
            val waveVal = waveform.getOrElse((u * (waveform.size - 1)).roundToInt()) { 0f }

            // Signature mineral peak profile matching the resonant spectral line
            val peakMain = exp(-((u - 0.30f) / 0.015f) * ((u - 0.30f) / 0.015f)) * (0.72f + rmsEnergy * 0.28f)
            val peakLeft = exp(-((u - 0.12f) / 0.022f) * ((u - 0.12f) / 0.022f)) * (0.28f + modeEnergies.getOrElse(1) { 0f } * 0.45f)
            val peakMid = exp(-((u - 0.52f) / 0.016f) * ((u - 0.52f) / 0.016f)) * (0.34f + modeEnergies.getOrElse(2) { 0f } * 0.50f)
            val peakRight = exp(-((u - 0.68f) / 0.024f) * ((u - 0.68f) / 0.024f)) * (0.18f + modeEnergies.getOrElse(3) { 0f } * 0.38f)
            val peakFar = exp(-((u - 0.84f) / 0.018f) * ((u - 0.84f) / 0.018f)) * (0.14f + modeEnergies.getOrElse(4) { 0f } * 0.34f)
            val microRipple = (sin(u * 95f) * 0.022f + waveVal * 0.20f) * (0.35f + rmsEnergy * 1.1f)

            val amp = (peakMain + peakLeft + peakMid + peakRight + peakFar + microRipple).coerceIn(0f, 1.0f)
            val y = baseY - amp * (h * 0.78f)
            if (i == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
        fillPath.lineTo(w, baseY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.02f)),
                startY = 0f,
                endY = baseY
            )
        )
        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.15f),
                    accentColor.copy(alpha = 0.92f),
                    Color.White.copy(alpha = 0.72f),
                    accentColor.copy(alpha = 0.85f),
                    accentColor.copy(alpha = 0.15f)
                )
            ),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun ModeCapsuleSelector(
    activeTool: StudioTool,
    accentColor: Color,
    onSelectTool: (StudioTool) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Color(0xFF121016),
        border = BorderStroke(1.dp, QuartzIvory.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeSegment(
                label = stringResource(R.string.mode_strike),
                selected = activeTool == StudioTool.STRIKE || activeTool == StudioTool.ORBIT,
                accentColor = accentColor,
                onClick = { onSelectTool(StudioTool.STRIKE) },
                icon = { tint ->
                    Icon(Icons.Outlined.WaterDrop, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tool_strike_button")
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(QuartzIvory.copy(alpha = 0.16f))
            )

            ModeSegment(
                label = stringResource(R.string.mode_bow),
                selected = activeTool == StudioTool.BOW,
                accentColor = accentColor,
                onClick = { onSelectTool(StudioTool.BOW) },
                icon = { tint ->
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tool_bow_button")
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(QuartzIvory.copy(alpha = 0.16f))
            )

            ModeSegment(
                label = stringResource(R.string.mode_cleave),
                selected = activeTool == StudioTool.CLEAVE,
                accentColor = accentColor,
                onClick = { onSelectTool(StudioTool.CLEAVE) },
                icon = { tint ->
                    FractureBranchIcon(color = tint, modifier = Modifier.size(17.dp))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tool_cleave_button")
            )
        }
    }
}

@Composable
private fun ModeSegment(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) QuartzIvory else QuartzIvory.copy(alpha = 0.72f)
    val iconColor = if (selected) QuartzIvory else CopperGold.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(30.dp))
            .background(if (selected) Color(0xFF2B203A) else Color.Transparent)
            .border(
                width = if (selected) 1.2.dp else 0.dp,
                color = if (selected) accentColor.copy(alpha = 0.85f) else Color.Transparent,
                shape = RoundedCornerShape(30.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            icon(iconColor)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CrystalLoopStrip(
    playing: Boolean,
    recording: Boolean,
    currentStep: Int,
    eventsCount: Int,
    mutedLayers: Set<com.example.domain.LoopLayer>,
    accent: Color,
    onTogglePlay: () -> Unit,
    onToggleRecord: () -> Unit,
    onToggleMute: (com.example.domain.LoopLayer) -> Unit,
    onAddDrop: () -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF121018).copy(alpha = 0.92f),
        border = BorderStroke(1.dp, if (recording) Color(0xFFE88672) else HairlineOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = if (playing) accent.copy(alpha = 0.25f) else Color.Transparent,
                    border = BorderStroke(1.dp, if (playing) accent else HairlineOutline)
                ) {
                    Text(
                        text = if (playing) "❚❚" else "▶",
                        color = if (playing) accent else QuartzIvory,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onToggleRecord,
                    shape = CircleShape,
                    color = if (recording) Color(0xFF5A2020) else Color.Transparent,
                    border = BorderStroke(1.dp, if (recording) Color(0xFFE88672) else HairlineOutline)
                ) {
                    Text(
                        text = if (recording) "● Graba" else "○ Grabar",
                        color = if (recording) Color(0xFFFFB2A2) else QuartzIvory.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onAddDrop,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, HairlineOutline)
                ) {
                    Text(
                        text = "💧 Gota",
                        color = QuartzIvory.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (eventsCount > 0) {
                    Text(
                        text = "Guardar",
                        color = CopperGold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onSave)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                    Text(
                        text = "×",
                        color = QuartzIvory.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onClear)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
            }
            // Subtle 16-step pulse indicator + layer mute dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(16) { step ->
                    val active = playing && step == currentStep
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (active) 4.dp else 2.dp)
                            .background(
                                if (active) CopperGold else if (step % 4 == 0) accent.copy(alpha = 0.45f) else HairlineOutline,
                                CircleShape
                            )
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                com.example.domain.LoopLayer.entries.forEach { layer ->
                    val muted = layer in mutedLayers
                    Text(
                        text = layer.label,
                        fontSize = 10.sp,
                        color = if (muted) QuartzIvory.copy(alpha = 0.30f) else Color(layer.tintArgb),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onToggleMute(layer) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CareRitualCard(
    care: com.example.domain.StoneCareState,
    accent: Color,
    onCycleNatureMode: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF121016).copy(alpha = 0.90f),
        border = BorderStroke(1.dp, HairlineOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CareBarItem("Limpiar", care.cleanPct, Color(0xFF7CB8E8), Modifier.weight(1f))
            CareBarItem("Pulir", care.polishPct, accent, Modifier.weight(1f))
            CareBarItem("Transformar", care.transformPct, CopperGold, Modifier.weight(1f))
            Surface(
                onClick = onCycleNatureMode,
                shape = CircleShape,
                color = CopperGold.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.35f))
            ) {
                Text(
                    text = care.natureMode.label,
                    fontSize = 10.sp,
                    color = CopperGold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun CareBarItem(
    label: String,
    pct: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 9.sp, color = QuartzIvory.copy(alpha = 0.72f), maxLines = 1)
            Text("$pct%", fontSize = 9.sp, color = color, maxLines = 1)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(HairlineOutline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

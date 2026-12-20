package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.EmotionalState
import com.example.domain.MirrorEntry
import com.example.domain.MirrorEvolution
import com.example.domain.MirrorProfile
import com.example.ui.theme.AmethystGlow
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.FeldsparSilver
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory
import com.example.ui.theme.SlateElevated
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Single-word emotional threshold over the live 3D crystal when opening Phonolith.
 * Zero clinical text, zero streaks, zero pressure — just light, calm, and optional word choice.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MirrorArrivalOverlay(
    lastVisitEpochDay: Long?,
    activeEmotion: EmotionalState?,
    onSelectEmotion: (EmotionalState, Float, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onDismiss() }
    val greeting = remember(lastVisitEpochDay) {
        MirrorEvolution.greeting(lastVisitEpochDay, LocalDate.now().toEpochDay(), LocalTime.now().hour)
    }
    var customWord by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(activeEmotion) }
    var intensity by remember { mutableFloatStateOf(0.68f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianVoid.copy(alpha = 0.88f),
                        ObsidianVoid.copy(alpha = 0.56f),
                        ObsidianVoid.copy(alpha = 0.94f)
                    )
                )
            )
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "✧   E S P E J O   V I V O   ✧",
                color = CopperGold.copy(alpha = 0.88f),
                fontSize = 11.sp,
                letterSpacing = 2.8.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = greeting,
                fontFamily = CormorantFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                color = QuartzIvory,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "¿Cómo suena hoy tu luz?",
                fontFamily = CormorantFontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 19.sp,
                color = FeldsparSilver.copy(alpha = 0.90f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(26.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                EmotionalState.entries.forEach { emo ->
                    val tint = Color(emo.tintArgb)
                    val isSelected = selected == emo
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (isSelected) tint.copy(alpha = 0.24f) else SlateElevated.copy(alpha = 0.84f),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) tint else tint.copy(alpha = 0.34f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .combinedClickable(
                                onClick = {
                                    selected = emo
                                    onSelectEmotion(emo, intensity, customWord.trim())
                                },
                                onLongClick = {
                                    // Long-press softly modulates intensity halo before entering
                                    selected = emo
                                    intensity = if (intensity >= 0.88f) 0.45f else (intensity + 0.22f).coerceAtMost(0.98f)
                                }
                            )
                            .testTag("arrival_${emo.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 10.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(tint)
                            )
                            Text(
                                text = emo.label,
                                fontFamily = CormorantFontFamily,
                                fontSize = 19.sp,
                                color = QuartzIvory
                            )
                        }
                    }
                }
            }

            if (selected != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Intensidad de luz: ${(intensity * 100).roundToInt()}% · mantén pulsado para modular",
                    style = MaterialTheme.typography.labelSmall,
                    color = CopperGold.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
            OutlinedTextField(
                value = customWord,
                onValueChange = { customWord = it.take(20) },
                singleLine = true,
                label = { Text("Una palabra propia (opcional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("arrival_custom_word")
            )
            if (customWord.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSelectEmotion(selected ?: EmotionalState.CALMA, intensity, customWord.trim())
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CopperGold, contentColor = ObsidianVoid),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Entrar con «${customWord.trim()}»")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("arrival_skip")
            ) {
                Text(
                    text = "Entrar sin elegir",
                    color = FeldsparSilver.copy(alpha = 0.85f),
                    fontSize = 14.sp
                )
            }
        }
    }
}

/**
 * Quiet one-line capsule dialog allowing the user to preserve a luminous moment privately on-device.
 */
@Composable
fun LightCapsuleDialog(
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = BasaltSurface,
            border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = CopperGold, modifier = Modifier.size(26.dp))
                Text(
                    text = "Conservar luz",
                    fontFamily = CormorantFontFamily,
                    fontSize = 28.sp,
                    color = QuartzIvory
                )
                Text(
                    text = "Guarda una línea breve cifrada en tu dispositivo para los días nublados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FeldsparSilver,
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(96) },
                    label = { Text("Qué quieres recordar hoy") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capsule_note_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancelar", color = FeldsparSilver)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { if (note.isNotBlank()) onSave(note.trim()) },
                        enabled = note.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = CopperGold, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("capsule_save_button")
                    ) {
                        Text("Sellar")
                    }
                }
            }
        }
    }
}

/**
 * Private portrait of the user's evolving Mirror ("Antes y Hoy", 7-day aura dots, Kintsugi patina,
 * saved light capsules, favorite curated lines, "Solo luz" toggle, and calm reset).
 */
@Composable
fun MirrorPortraitDialog(
    profile: MirrorProfile,
    entries: List<MirrorEntry>,
    favoriteLines: List<String>,
    onlyLightMode: Boolean,
    showLightEcho: Boolean,
    onToggleOnlyLight: () -> Unit,
    onToggleLightEcho: () -> Unit,
    onOpenLightCapsule: () -> Unit,
    onClearMirror: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val capsules = remember(entries) {
        entries.filter { it.lightNote.isNotBlank() }.takeLast(12).reversed()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = BasaltSurface,
            border = BorderStroke(1.dp, HairlineOutline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 32.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Espejo vivo",
                            fontFamily = CormorantFontFamily,
                            fontSize = 32.sp,
                            color = QuartzIvory
                        )
                        Text(
                            text = "100% cifrado en este dispositivo",
                            style = MaterialTheme.typography.labelSmall,
                            color = CopperGold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar espejo", tint = FeldsparSilver)
                    }
                }

                // 7-day aura dots (gentle light rhythm without missing-day penalties)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Últimos 7 días", style = MaterialTheme.typography.labelSmall, color = FeldsparSilver)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            profile.lastSevenColors.forEachIndexed { idx, argb ->
                                val glow = profile.lastSevenLights.getOrElse(idx) { 0.18f }
                                val col = Color(argb)
                                Box(
                                    modifier = Modifier
                                        .size((14 + glow * 16).dp)
                                        .clip(CircleShape)
                                        .background(col.copy(alpha = 0.28f + glow * 0.65f))
                                        .border(1.dp, col.copy(alpha = 0.85f), CircleShape)
                                )
                            }
                        }
                    }
                }

                // Poetic summary stats ("Antes y Hoy")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PortraitStat("Días", profile.totalDays.toString(), Modifier.weight(1f))
                    PortraitStat("Vetas de oro", profile.heavyToCalmTransitions.toString(), Modifier.weight(1f))
                    PortraitStat("Cápsulas", profile.capsuleCount.toString(), Modifier.weight(1f))
                }

                Text(
                    text = if (profile.totalDays <= 1) {
                        "Tu espejo acaba de despertar. Cada regreso deposita serenidad, sin prisa ni recuentos de fallos."
                    } else {
                        "Kintsugi acumulado ${(profile.kintsugiLevel * 100).roundToInt()}% · Claridad ${(profile.clarityLevel * 100).roundToInt()}%. Ningún día ausente borra la luz ganada."
                    },
                    fontFamily = CormorantFontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 18.sp,
                    color = QuartzIvory.copy(alpha = 0.90f)
                )

                // Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Solo luz", style = MaterialTheme.typography.titleSmall, color = QuartzIvory)
                        Text("Oculta las frases curadas", style = MaterialTheme.typography.bodySmall, color = FeldsparSilver)
                    }
                    Switch(checked = onlyLightMode, onCheckedChange = { onToggleOnlyLight() })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Eco de luz", style = MaterialTheme.typography.titleSmall, color = QuartzIvory)
                        Text("Recuerda tus cápsulas en días quietos", style = MaterialTheme.typography.bodySmall, color = FeldsparSilver)
                    }
                    Switch(checked = showLightEcho, onCheckedChange = { onToggleLightEcho() })
                }

                Button(
                    onClick = { onDismiss(); onOpenLightCapsule() },
                    colors = ButtonDefaults.buttonColors(containerColor = CopperGold, contentColor = ObsidianVoid),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Conservar una luz ahora")
                }

                if (capsules.isNotEmpty()) {
                    Text("Cápsulas guardadas", style = MaterialTheme.typography.labelLarge, color = CopperGold)
                    capsules.forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, Color(entry.state.tintArgb).copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "«${entry.lightNote}»",
                                fontFamily = CormorantFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 17.sp,
                                color = QuartzIvory,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (favoriteLines.isNotEmpty()) {
                    Text("Versos guardados", style = MaterialTheme.typography.labelLarge, color = AmethystGlow)
                    favoriteLines.takeLast(6).reversed().forEach { line ->
                        Text(
                            text = "· $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = FeldsparSilver
                        )
                    }
                }

                if (!confirmClear) {
                    TextButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = FeldsparSilver, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reiniciar espejo", color = FeldsparSilver)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { confirmClear = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Conservar", color = FeldsparSilver)
                        }
                        TextButton(
                            onClick = {
                                confirmClear = false
                                onClearMirror()
                                onDismiss()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Borrar memoria local", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortraitStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, HairlineOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontFamily = CormorantFontFamily, fontSize = 26.sp, color = CopperGold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = FeldsparSilver)
        }
    }
}

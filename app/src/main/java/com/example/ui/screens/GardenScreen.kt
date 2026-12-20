package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CrystalLoop
import com.example.domain.EmotionalState
import com.example.domain.GardenLayout
import com.example.domain.JournalGem
import com.example.domain.NobleSpecies
import com.example.domain.StoneStage
import com.example.ui.PhonolithUiState
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory
import java.time.LocalDate
import kotlin.math.hypot

@Composable
fun GardenScreen(
    state: PhonolithUiState,
    onSelectStage: (StoneStage) -> Unit,
    onSelectSpecies: (NobleSpecies) -> Unit,
    onCrystallizeJournal: (String, EmotionalState, Boolean) -> Unit,
    onPlayLoop: (CrystalLoop) -> Unit,
    onDeleteLoop: (String) -> Unit,
    onSelectSpecimen: (String) -> Unit,
    onDeleteSpecimen: (String) -> Unit,
    onSetVaultViewMode: (com.example.domain.VaultViewMode) -> Unit,
    onOpenCrystallize: () -> Unit,
    modifier: Modifier = Modifier
) {
    var section by remember { mutableIntStateOf(0) } // 0=Isla, 1=Evolución, 2=Diario
    var selectedGem by remember { mutableStateOf<JournalGem?>(null) }
    var reflectionDraft by remember { mutableStateOf("") }
    var pickedEmotion by remember { mutableStateOf(state.activeEmotion ?: EmotionalState.CALMA) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Jardín",
            fontFamily = CormorantFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 32.sp,
            color = QuartzIvory
        )
        Text(
            text = "Tu refugio privado · cifrado en el dispositivo",
            style = MaterialTheme.typography.labelSmall,
            color = QuartzIvory.copy(alpha = 0.62f)
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            listOf("Isla", "Evolución", "Diario").forEachIndexed { i, title ->
                FilterChip(
                    selected = section == i,
                    onClick = { section = i },
                    label = { Text(title) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (section) {
            0 -> {
                val activeGems = remember(state.journalGems) { state.journalGems.filter { !it.isRelease } }
                val totalNodes = activeGems.size + state.savedLoops.size
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Golden-angle phyllotaxis living mineral island
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(state.evolution.displaySpecies.primaryArgb).copy(alpha = 0.22f),
                                        Color(0xFF12101A),
                                        ObsidianVoid
                                    )
                                )
                            )
                            .pointerInput(activeGems) {
                                detectTapGestures { tap ->
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    val cx = w / 2f
                                    val cy = h / 2f
                                    val rx = w * 0.42f
                                    val ry = h * 0.42f
                                    val hit = activeGems.indices.minByOrNull { idx ->
                                        val off = GardenLayout.slotOffset(idx, totalNodes)
                                        hypot(tap.x - (cx + off.x * rx), tap.y - (cy + off.y * ry))
                                    }
                                    if (hit != null) {
                                        selectedGem = activeGems[hit]
                                    }
                                }
                            }
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val rx = size.width * 0.42f
                            val ry = size.height * 0.42f
                            // Basalt concentric rings of the island
                            listOf(0.32f, 0.58f, 0.86f).forEach { r ->
                                drawOval(
                                    color = HairlineOutline.copy(alpha = 0.45f),
                                    topLeft = Offset(center.x - rx * r, center.y - ry * r * 0.68f),
                                    size = androidx.compose.ui.geometry.Size(rx * 2 * r, ry * 2 * r * 0.68f),
                                    style = Stroke(1.dp.toPx())
                                )
                            }
                            // Center base stone beacon
                            val baseColor = Color(state.evolution.displaySpecies.primaryArgb)
                            drawCircle(
                                brush = Brush.radialGradient(listOf(baseColor, Color.Transparent), center, 44.dp.toPx()),
                                radius = 44.dp.toPx(),
                                center = center
                            )
                            drawCircle(QuartzIvory, 10.dp.toPx(), center)
                            // Crystallized journal gems arranged with golden angle
                            activeGems.forEachIndexed { idx, gem ->
                                val off = GardenLayout.slotOffset(idx, totalNodes)
                                val pos = Offset(center.x + off.x * rx, center.y + off.y * ry)
                                val c = Color(gem.emotion.tintArgb)
                                drawLine(c.copy(alpha = 0.22f), center, pos, 1.dp.toPx())
                                drawCircle(
                                    brush = Brush.radialGradient(listOf(c.copy(alpha = 0.72f), Color.Transparent), pos, 18.dp.toPx()),
                                    radius = 18.dp.toPx(),
                                    center = pos
                                )
                                drawCircle(c, 6.dp.toPx(), pos)
                            }
                            // Saved crystal loops orbiting as warm copper lanterns
                            state.savedLoops.forEachIndexed { idx, _ ->
                                val off = GardenLayout.slotOffset(activeGems.size + idx, totalNodes)
                                val pos = Offset(center.x + off.x * rx, center.y + off.y * ry)
                                drawCircle(CopperGold.copy(alpha = 0.45f), 13.dp.toPx(), pos)
                                drawCircle(QuartzIvory, 3.5.dp.toPx(), pos)
                            }
                        }
                        if (activeGems.isEmpty() && state.savedLoops.isEmpty()) {
                            Text(
                                text = "Tu isla ya guarda tu piedra base.\nEscribe una reflexión o guarda un bucle para verla florecer.",
                                fontFamily = CormorantFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 17.sp,
                                color = QuartzIvory.copy(alpha = 0.68f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(18.dp)
                            )
                        }
                    }

                    selectedGem?.let { gem ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF16131E),
                            border = BorderStroke(1.dp, Color(gem.emotion.tintArgb).copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(gem.emotion.label, color = Color(gem.emotion.tintArgb), style = MaterialTheme.typography.labelLarge)
                                    Text(LocalDate.ofEpochDay(gem.epochDay).toString(), color = QuartzIvory.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(gem.text, fontFamily = CormorantFontFamily, fontSize = 19.sp, color = QuartzIvory)
                                if (gem.specimenId.isNotBlank()) {
                                    TextButton(onClick = { onSelectSpecimen(gem.specimenId) }) {
                                        Text("Abrir esta gema en el estudio", color = CopperGold)
                                    }
                                }
                            }
                        }
                    }

                    if (state.savedLoops.isNotEmpty()) {
                        Text("Bucles guardados (${state.savedLoops.size})", style = MaterialTheme.typography.labelLarge, color = CopperGold, modifier = Modifier.align(Alignment.Start))
                        state.savedLoops.reversed().forEach { loop ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF13111A),
                                border = BorderStroke(1.dp, HairlineOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.MusicNote, null, tint = CopperGold, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(loop.name, color = QuartzIvory, style = MaterialTheme.typography.bodyMedium)
                                        Text("${loop.events.size} notas · Set #${loop.presetId}", color = QuartzIvory.copy(alpha = 0.56f), style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { onPlayLoop(loop) }) {
                                        Icon(Icons.Outlined.PlayArrow, "Reproducir bucle", tint = CopperGold)
                                    }
                                    IconButton(onClick = { onDeleteLoop(loop.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, "Eliminar bucle", tint = QuartzIvory.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tus cristales (${state.specimens.size})", style = MaterialTheme.typography.labelLarge, color = CopperGold)
                        OutlinedButton(onClick = onOpenCrystallize, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Crear mundo")
                        }
                    }
                    state.specimens.forEach { spec ->
                        val active = spec.id == state.activeSpecimenId
                        Surface(
                            onClick = { onSelectSpecimen(spec.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) Color(0xFF21192E) else Color(0xFF13111A),
                            border = BorderStroke(1.dp, if (active) Color(spec.primaryAccentArgb) else HairlineOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(spec.primaryAccentArgb))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(spec.mineralName, color = QuartzIvory, style = MaterialTheme.typography.bodyMedium)
                                    Text("${spec.fundamentalHz.toInt()} Hz · ${spec.crystalSystem.displayName}", color = QuartzIvory.copy(alpha = 0.56f), style = MaterialTheme.typography.labelSmall)
                                }
                                if (state.specimens.size > 1 && spec.id != "starter_obsidiana") {
                                    IconButton(onClick = { onDeleteSpecimen(spec.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, "Eliminar cristal", tint = QuartzIvory.copy(alpha = 0.55f))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            1 -> {
                // Evolution gallery: 7 3D morphologies + 9 noble species
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Esencia serena acumulada: ${state.evolution.essence} · nunca se pierde",
                        style = MaterialTheme.typography.labelLarge,
                        color = CopperGold
                    )
                    Text("7 Formas 3D de tu piedra base", fontFamily = CormorantFontFamily, fontSize = 23.sp, color = QuartzIvory)
                    StoneStage.entries.forEach { stage ->
                        val unlocked = state.evolution.essence >= stage.requiredEssence
                        val active = state.evolution.displayStage == stage
                        Surface(
                            onClick = { onSelectStage(stage) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (active) Color(0xFF231B32) else Color(0xFF121018),
                            border = BorderStroke(1.dp, if (active) CopperGold else HairlineOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (unlocked) Icons.Outlined.AutoAwesome else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (active) CopperGold else QuartzIvory.copy(alpha = 0.45f)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("${stage.ordinalNumber}. ${stage.label}", color = QuartzIvory, style = MaterialTheme.typography.titleSmall)
                                    Text(stage.description, color = QuartzIvory.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = if (unlocked) (if (active) "Activa" else "Usar") else "${stage.requiredEssence}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) CopperGold else QuartzIvory.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("9 Especies preciosas", fontFamily = CormorantFontFamily, fontSize = 23.sp, color = QuartzIvory)
                    NobleSpecies.entries.forEach { sp ->
                        val unlocked = state.evolution.essence >= sp.requiredEssence
                        val active = state.evolution.displaySpecies == sp
                        Surface(
                            onClick = { onSelectSpecies(sp) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (active) Color(0xFF221A2E) else Color(0xFF121018),
                            border = BorderStroke(1.dp, if (active) Color(sp.primaryArgb) else HairlineOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(Color(sp.primaryArgb), Color(sp.secondaryArgb))))
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(sp.label, color = QuartzIvory, style = MaterialTheme.typography.titleSmall)
                                    Text(sp.poeticNote, color = QuartzIvory.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = if (unlocked) (if (active) "Activa" else "Usar") else "${sp.requiredEssence}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) Color(sp.primaryArgb) else QuartzIvory.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            else -> {
                // Encrypted Reflection Journal that crystallizes new gems into the garden
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Escribe y transforma", fontFamily = CormorantFontFamily, fontSize = 24.sp, color = QuartzIvory)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EmotionalState.entries.forEach { emo ->
                            FilterChip(
                                selected = pickedEmotion == emo,
                                onClick = { pickedEmotion = emo },
                                label = { Text(emo.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reflectionDraft,
                        onValueChange = { reflectionDraft = it.take(180) },
                        label = { Text("Reflexión, gratitud o algo que desees soltar") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (reflectionDraft.isNotBlank()) {
                                    onCrystallizeJournal(reflectionDraft, pickedEmotion, false)
                                    reflectionDraft = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CopperGold, contentColor = ObsidianVoid),
                            modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cristalizar")
                        }
                        OutlinedButton(
                            onClick = {
                                if (reflectionDraft.isNotBlank()) {
                                    onCrystallizeJournal(reflectionDraft, pickedEmotion, true)
                                    reflectionDraft = ""
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                        ) {
                            Icon(Icons.Outlined.WaterDrop, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Soltar al río")
                        }
                    }
                    state.journalGems.reversed().forEach { gem ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF13111A),
                            border = BorderStroke(1.dp, Color(gem.emotion.tintArgb).copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = if (gem.isRelease) "${gem.emotion.label} · Soltado" else "${gem.emotion.label} · Gema",
                                        color = Color(gem.emotion.tintArgb),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(LocalDate.ofEpochDay(gem.epochDay).toString(), color = QuartzIvory.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = gem.text,
                                    fontFamily = CormorantFontFamily,
                                    fontStyle = if (gem.isRelease) FontStyle.Italic else FontStyle.Normal,
                                    fontSize = 18.sp,
                                    color = QuartzIvory.copy(alpha = if (gem.isRelease) 0.72f else 0.96f),
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

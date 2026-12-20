package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.ChamberBackdrop
import com.example.domain.NatureSoundMode
import com.example.domain.NobleSpecies
import com.example.domain.PhoneticCrystallizer
import com.example.domain.StoneStage
import com.example.domain.StudioTool
import com.example.domain.TiltVector
import com.example.gl.CelestialCrystalViewport
import com.example.gl.CutScene
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory
import java.time.LocalTime

/**
 * Tactile, low-menu interactive creator where the user crafts their own living stone
 * together with its 3D world, mineral palette, sculptural form, and nature sound voice.
 */
@Composable
fun WorldCreatorDialog(
    initialBackdrop: ChamberBackdrop,
    initialStage: StoneStage,
    initialSpecies: NobleSpecies,
    initialNatureMode: NatureSoundMode,
    tilt: TiltVector,
    onCreate: (name: String, stage: StoneStage, species: NobleSpecies, backdrop: ChamberBackdrop, natureMode: NatureSoundMode) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(initialStage) }
    var species by remember { mutableStateOf(initialSpecies) }
    var backdrop by remember { mutableStateOf(initialBackdrop) }
    var natureMode by remember { mutableStateOf(initialNatureMode) }

    val hour = remember { LocalTime.now().hour }
    val previewSpecimen = remember(name, species, hour) {
        val seed = PhoneticCrystallizer.crystallize(name.trim().ifBlank { "Mi mundo de luz" })
        seed.copy(
            mineralName = name.trim().ifBlank { "Tu piedra" },
            primaryAccentArgb = species.primaryForHour(hour),
            secondaryAccentArgb = species.secondaryForHour(hour),
            mohsHardness = species.mohsOverride
        )
    }
    val previewShards = remember(previewSpecimen.id) {
        listOf(PhoneticCrystallizer.createWholeShard(previewSpecimen))
    }
    val previewScene = remember { CutScene() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianVoid,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crea tu piedra y mundo",
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 28.sp,
                        color = QuartzIvory
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, "Cerrar", tint = QuartzIvory.copy(alpha = 0.8f))
                    }
                }

                // Live 3D world + crystal stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, HairlineOutline, RoundedCornerShape(22.dp))
                ) {
                    CelestialCrystalViewport(
                        scene = previewScene,
                        specimen = previewSpecimen,
                        shards = previewShards,
                        activeTool = StudioTool.ORBIT,
                        backdrop = backdrop,
                        tomographyEnabled = false,
                        modeEnergies = List(8) { 0.15f },
                        tilt = tilt,
                        annealFlash = 0.18f,
                        breath = 0.1f,
                        keepAwake = false,
                        snapshotRequestId = 0L,
                        onSnapshotCaptured = {},
                        onStrike = {},
                        onDoubleTapDetonate = {},
                        onBowMove = { _, _ -> },
                        onBowEnd = {},
                        onCleaveStart = {},
                        onCleaveMove = {},
                        onCleaveEnd = {},
                        evolutionStage = stage.ordinal,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(36) },
                    label = { Text("Nombre de tu piedra (ej. Aurora Serena)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Forma 3D", style = MaterialTheme.typography.labelLarge, color = CopperGold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StoneStage.entries.forEach { st ->
                        FilterChip(
                            selected = st == stage,
                            onClick = { stage = st },
                            label = { Text(st.label.substringBefore(" ")) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Mineral (${species.label})", style = MaterialTheme.typography.labelLarge, color = CopperGold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NobleSpecies.entries.forEach { sp ->
                        val active = sp == species
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) QuartzIvory else HairlineOutline,
                                    shape = CircleShape
                                )
                                .clickable { species = sp }
                                .padding(5.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(sp.primaryArgb), Color(sp.secondaryArgb))
                                    )
                                )
                        )
                    }
                }

                Text("Tu mundo 3D", style = MaterialTheme.typography.labelLarge, color = CopperGold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChamberBackdrop.entries.sortedByDescending { it.shaderIndex >= 8 }.forEach { sky ->
                        FilterChip(
                            selected = sky == backdrop,
                            onClick = { backdrop = sky },
                            label = { Text(sky.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Sonido natural al tocar", style = MaterialTheme.typography.labelLarge, color = CopperGold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NatureSoundMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == natureMode,
                            onClick = { natureMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        onCreate(name.trim().ifBlank { "Mi piedra viva" }, stage, species, backdrop, natureMode)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CopperGold, contentColor = ObsidianVoid),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text(
                        text = "Dar vida a mi mundo",
                        fontFamily = CormorantFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp
                    )
                }
            }
        }
    }
}

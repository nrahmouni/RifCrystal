package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ChamberBackdrop
import com.example.domain.SanctuarySchedule
import com.example.domain.TiltVector
import com.example.genesis.Controls
import com.example.notify.SanctuaryReminders
import com.example.ui.AppDestination
import com.example.ui.PhonolithUiState
import com.example.ui.PhonolithViewModel
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory
import kotlin.math.roundToInt

@Composable
fun WorldsHubScreen(
    state: PhonolithUiState,
    tilt: TiltVector,
    viewModel: PhonolithViewModel,
    onOpenGenesis: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var tab by remember { mutableIntStateOf(0) } // 0=Fondos, 1=Sonido, 2=Ajustes

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(10.dp))
        Text("Mundos", fontFamily = CormorantFontFamily, fontSize = 32.sp, color = QuartzIvory)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            listOf("Fondos", "Sonido", "Ajustes").forEachIndexed { idx, label ->
                FilterChip(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when (tab) {
            0 -> {
                val ordered = remember {
                    ChamberBackdrop.entries.sortedByDescending { it.shaderIndex >= 8 }
                }
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "6 nuevos escenarios cinematográficos y 8 universos clásicos",
                        style = MaterialTheme.typography.labelSmall,
                        color = CopperGold
                    )
                    ordered.forEach { sky ->
                        val active = state.backdrop == sky
                        val tint = worldTint(sky)
                        Surface(
                            onClick = {
                                viewModel.selectBackdrop(sky)
                                viewModel.selectDestination(AppDestination.STUDIO)
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, if (active) CopperGold else HairlineOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.horizontalGradient(listOf(tint, Color(0xFF14111C))))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(sky.label, fontFamily = CormorantFontFamily, fontSize = 24.sp, color = QuartzIvory)
                                    if (sky.poeticMood.isNotBlank()) {
                                        Text(sky.poeticMood, style = MaterialTheme.typography.labelSmall, color = QuartzIvory.copy(alpha = 0.72f))
                                    }
                                }
                                Text(
                                    text = if (active) "✦" else if (sky.shaderIndex >= 8) "Nuevo" else "→",
                                    color = if (active || sky.shaderIndex >= 8) CopperGold else QuartzIvory.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            1 -> {
                Box(Modifier.fillMaxSize()) {
                    Controls(state, viewModel)
                }
            }

            else -> {
                ScheduleSettingsPanel(
                    schedule = state.schedule,
                    onUpdate = viewModel::updateSchedule,
                    onOpenGenesis = onOpenGenesis,
                    onOpenForge = { viewModel.selectDestination(AppDestination.FORGE) }
                )
            }
        }
    }
}

@Composable
private fun ScheduleSettingsPanel(
    schedule: SanctuarySchedule,
    onUpdate: (SanctuarySchedule) -> Unit,
    onOpenGenesis: () -> Unit,
    onOpenForge: () -> Unit
) {
    val ctx = LocalContext.current
    var pendingUpdate by remember { mutableStateOf<SanctuarySchedule?>(null) }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val next = pendingUpdate
        pendingUpdate = null
        if (next != null) {
            onUpdate(if (granted) next else next.copy(dawnEnabled = false, nightEnabled = false))
        }
    }

    fun applySchedule(next: SanctuarySchedule) {
        val needsPerm = (next.dawnEnabled || next.nightEnabled) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !SanctuaryReminders.hasPermission(ctx)
        if (needsPerm) {
            pendingUpdate = next
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onUpdate(next)
        }
    }

    Column(
        modifier = Modifier
            .widthIn(max = 620.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Invitaciones suaves", fontFamily = CormorantFontFamily, fontSize = 26.sp, color = QuartzIvory)
        Text(
            text = "Sin rachas ni culpa. Como máximo dos avisos silenciosos al día para abrir o cerrar con calma.",
            style = MaterialTheme.typography.bodySmall,
            color = QuartzIvory.copy(alpha = 0.72f)
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF14111C),
            border = BorderStroke(1.dp, HairlineOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.WbTwilight, null, tint = CopperGold)
                        Column {
                            Text("Alba", color = QuartzIvory, style = MaterialTheme.typography.titleSmall)
                            Text("Primera luz en tu santuario · ${schedule.dawnHour.toString().padStart(2, '0')}:00", color = QuartzIvory.copy(alpha = 0.62f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Switch(
                        checked = schedule.dawnEnabled,
                        onCheckedChange = { applySchedule(schedule.copy(dawnEnabled = it)) }
                    )
                }
                if (schedule.dawnEnabled) {
                    Slider(
                        value = schedule.dawnHour.toFloat(),
                        onValueChange = { applySchedule(schedule.copy(dawnHour = it.roundToInt())) },
                        valueRange = 5f..11f,
                        steps = 5
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF14111C),
            border = BorderStroke(1.dp, HairlineOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.NightsStay, null, tint = Color(0xFFC59BF5))
                        Column {
                            Text("Noche", color = QuartzIvory, style = MaterialTheme.typography.titleSmall)
                            Text("El farol ya respira · ${schedule.nightHour.toString().padStart(2, '0')}:00", color = QuartzIvory.copy(alpha = 0.62f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Switch(
                        checked = schedule.nightEnabled,
                        onCheckedChange = { applySchedule(schedule.copy(nightEnabled = it)) }
                    )
                }
                if (schedule.nightEnabled) {
                    Slider(
                        value = schedule.nightHour.toFloat(),
                        onValueChange = { applySchedule(schedule.copy(nightHour = it.roundToInt())) },
                        valueRange = 19f..23f,
                        steps = 3
                    )
                }
            }
        }

        Surface(
            onClick = onOpenGenesis,
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF14111C),
            border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mi cristal · Cámara y QR", color = QuartzIvory, style = MaterialTheme.typography.titleSmall)
                Text("→", color = CopperGold)
            }
        }

        Surface(
            onClick = onOpenForge,
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF14111C),
            border = BorderStroke(1.dp, HairlineOutline),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Forja · Fundir dos cristales", color = QuartzIvory, style = MaterialTheme.typography.titleSmall)
                Text("→", color = CopperGold)
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF100E16),
            border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Privacidad local: todo se cifra en tu dispositivo con Android Keystore, sin cuentas ni nube.",
                style = MaterialTheme.typography.bodySmall,
                color = QuartzIvory.copy(alpha = 0.72f),
                modifier = Modifier.padding(16.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun worldTint(sky: ChamberBackdrop): Color = when (sky) {
    ChamberBackdrop.BASALT_WATER -> Color(0xFF1D2838)
    ChamberBackdrop.SELENITE_GREENHOUSE -> Color(0xFF1D3A30)
    ChamberBackdrop.DAWN_OBSERVATORY -> Color(0xFF4A2E22)
    ChamberBackdrop.OPAL_GROTTO -> Color(0xFF282046)
    ChamberBackdrop.CRYSTAL_RAIN -> Color(0xFF1F3044)
    ChamberBackdrop.SILENT_NEBULA -> Color(0xFF1B1620)
    ChamberBackdrop.DEEP_NEBULA -> Color(0xFF3E2662)
    ChamberBackdrop.SOLAR_CORONA -> Color(0xFF6B2D16)
    ChamberBackdrop.LUNAR_BASALT -> Color(0xFF2F365E)
    ChamberBackdrop.ABYSSAL_VOID -> Color(0xFF154E52)
    ChamberBackdrop.EDEN -> Color(0xFF1C4A37)
    ChamberBackdrop.AQUALIS -> Color(0xFF154264)
    ChamberBackdrop.AUREA -> Color(0xFF644A1F)
    ChamberBackdrop.NATIVUS -> Color(0xFF562A4A)
}

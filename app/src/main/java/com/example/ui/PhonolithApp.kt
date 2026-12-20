package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import com.example.genesis.*
import com.example.audio.Music
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.AnvilNavIcon
import com.example.ui.components.CrystallizeSheet
import com.example.ui.components.VaultBoxNavIcon
import com.example.ui.screens.ForgeScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AmethystGlow
import com.example.ui.theme.CopperGold
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory

@Composable
fun PhonolithApp(
    viewModel: PhonolithViewModel
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tilt by viewModel.tiltState.collectAsStateWithLifecycle()

    var panel by remember { mutableIntStateOf(0) }
    if(!uiState.ready) return
    if(uiState.intro || panel==1) {
        Genesis(viewModel,uiState){ panel=0;viewModel.guest() }
        return
    }
    if(panel==2) {
        BackHandler { panel=0 }
        Column(Modifier.fillMaxSize().background(ObsidianVoid).padding(top=28.dp)) {
            androidx.compose.material3.TextButton({panel=0}) {Text("←  Santuario")}
            Controls(uiState,viewModel)
        }
        return
    }
    LaunchedEffect(uiState.shards.map{it.offsetX}) {
        val pieces=if(uiState.isCleaved) uiState.shards.map{it.offsetX} else emptyList()
        val previous=Music.mix.value
        Music.mix.value=previous.copy(pieces=pieces,muted=if(previous.pieces.size==pieces.size) previous.muted else emptySet())
    }

    BackHandler(enabled = uiState.destination != AppDestination.STUDIO) {
        viewModel.selectDestination(AppDestination.STUDIO)
    }

    BackHandler(enabled = uiState.breath != null) { viewModel.toggleBreathing() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && uiState.breath == null) {
                    EditorialBottomBar(
                        current = uiState.destination,
                        onSelect = viewModel::selectDestination
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && uiState.breath == null) {
                    NavigationRail(containerColor = ObsidianVoid) {
                        listOf(
                            AppDestination.STUDIO to R.string.nav_studio,
                            AppDestination.WORLDS to R.string.nav_worlds,
                            AppDestination.RITUALS to R.string.nav_rituals,
                            AppDestination.FORGE to R.string.nav_forge,
                            AppDestination.VAULT to R.string.nav_vault
                        ).forEach { (dest, labelRes) ->
                            val selected = uiState.destination == dest
                            val tint = if (selected) AmethystGlow else QuartzIvory.copy(alpha = 0.72f)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(dest) },
                                icon = { NavTabIcon(dest, tint) },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                when (uiState.destination) {
                    AppDestination.WORLDS -> Worlds(uiState,viewModel)
                    AppDestination.RITUALS -> Rituals(viewModel)
                    AppDestination.STUDIO -> StudioScreen(
                        onPanel={panel=it},
                        onRitualNote=viewModel::ritualNote,
                        state = uiState,
                        tilt = tilt,
                        onToggleBreathing = viewModel::toggleBreathing,
                        onBackdrop = viewModel::selectBackdrop,
                        onCapture = viewModel::requestSnapshotCapture,
                        onCaptured = { viewModel.handleCapturedSnapshot(context, it) },
                        onSelectTool = viewModel::selectTool,
                        onToggleTomography = viewModel::toggleTomography,
                        onToggleMute = viewModel::toggleMute,
                        onStrike = viewModel::onCrystalStrike,
                        onDoubleTapDetonate = viewModel::onDoubleTapDetonate,
                        onBowMove = viewModel::onBowMove,
                        onBowEnd = viewModel::onBowEnd,
                        onCleaveStart = viewModel::onCleaveDragStart,
                        onCleaveMove = viewModel::onCleaveDragMove,
                        onCleaveEnd = viewModel::onCleaveDragEnd,
                        onAnneal = viewModel::annealShards,
                        onUndo = viewModel::undo,
                        onOpenCrystallize = viewModel::openCrystallizeSheet,
                        modifier = Modifier.weight(1f)
                    )

                    AppDestination.FORGE -> ForgeScreen(
                        state = uiState,
                        tilt = tilt,
                        onSelectAlpha = viewModel::selectForgeAlpha,
                        onSelectBeta = viewModel::selectForgeBeta,
                        onPressureChange = viewModel::updateForgePressure,
                        onTemperatureChange = viewModel::updateForgeTemperature,
                        onStartForge = viewModel::startMetamorphicForge,
                        modifier = Modifier.weight(1f)
                    )

                    AppDestination.VAULT -> VaultScreen(
                        state = uiState,
                        onSelectSpecimen = { id -> viewModel.selectSpecimen(id, navigateToStudio = true) },
                        onDeleteSpecimen = viewModel::deleteSpecimen,
                        onSetViewMode = viewModel::setVaultViewMode,
                        onOpenCrystallize = viewModel::openCrystallizeSheet,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        uiState.statusBanner?.let { message ->
            Text(message, color = QuartzIvory, modifier = Modifier.align(Alignment.Center)
                .background(ObsidianVoid).padding(14.dp))
        }

        if (uiState.showCrystallizeSheet) {
            CrystallizeSheet(
                draftText = uiState.crystallizeDraft,
                previewSpecimen = uiState.draftPreviewSpecimen,
                onDraftChange = viewModel::updateCrystallizeDraft,
                onConfirm = viewModel::confirmCrystallize,
                onDismiss = viewModel::closeCrystallizeSheet
            )
        }
    }
}

@Composable
private fun EditorialBottomBar(
    current: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianVoid)
            .navigationBarsPadding()
    ) {
        // Subtle hairline divider across top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(HairlineOutline)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorialNavItem(
                destination = AppDestination.STUDIO,
                label = stringResource(R.string.nav_studio),
                selected = current == AppDestination.STUDIO,
                onClick = { onSelect(AppDestination.STUDIO) },
                modifier = Modifier.weight(1f)
            )
            EditorialNavItem(AppDestination.WORLDS,"Mundos",current==AppDestination.WORLDS,{onSelect(AppDestination.WORLDS)},Modifier.weight(1f))
            EditorialNavItem(AppDestination.RITUALS,"Rituales",current==AppDestination.RITUALS,{onSelect(AppDestination.RITUALS)},Modifier.weight(1f))
            EditorialNavItem(
                destination = AppDestination.FORGE,
                label = stringResource(R.string.nav_forge),
                selected = current == AppDestination.FORGE,
                onClick = { onSelect(AppDestination.FORGE) },
                modifier = Modifier.weight(1f)
            )
            EditorialNavItem(
                destination = AppDestination.VAULT,
                label = stringResource(R.string.nav_vault),
                selected = current == AppDestination.VAULT,
                onClick = { onSelect(AppDestination.VAULT) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EditorialNavItem(
    destination: AppDestination,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) AmethystGlow else QuartzIvory.copy(alpha = 0.72f)
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("nav_${destination.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        NavTabIcon(destination = destination, tint = tint)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) AmethystGlow else QuartzIvory.copy(alpha = 0.80f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(2.dp)
                .background(if (selected) AmethystGlow else Color.Transparent)
        )
    }
}

@Composable
private fun NavTabIcon(destination: AppDestination, tint: Color) {
    when (destination) {
        AppDestination.WORLDS -> Icon(Icons.Outlined.Public,null,tint=tint)
        AppDestination.RITUALS -> Icon(Icons.Outlined.Spa,null,tint=tint)
        AppDestination.STUDIO -> Icon(
            imageVector = Icons.Outlined.CameraAlt,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        AppDestination.FORGE -> AnvilNavIcon(
            color = if (tint == AmethystGlow) AmethystGlow else CopperGold.copy(alpha = 0.82f),
            modifier = Modifier.size(24.dp)
        )
        AppDestination.VAULT -> VaultBoxNavIcon(
            color = if (tint == AmethystGlow) AmethystGlow else CopperGold.copy(alpha = 0.82f),
            modifier = Modifier.size(24.dp)
        )
    }
}

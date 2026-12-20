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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.PhonolithSpecimen
import com.example.domain.VaultViewMode
import com.example.ui.PhonolithUiState
import com.example.ui.components.MiniCrystalCanvas
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun VaultScreen(
    state: PhonolithUiState,
    onSelectSpecimen: (String) -> Unit,
    onDeleteSpecimen: (String) -> Unit,
    onSetViewMode: (VaultViewMode) -> Unit,
    onOpenCrystallize: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableIntStateOf(0) } // 0=Todos, 1=Puros, 2=Aleaciones
    val pureCount = remember(state.specimens) { state.specimens.count { !it.isHybrid } }
    val hybridCount = remember(state.specimens) { state.specimens.count { it.isHybrid } }
    val visibleSpecimens = remember(state.specimens, filter) {
        when (filter) {
            1 -> state.specimens.filter { !it.isHybrid }
            2 -> state.specimens.filter { it.isHybrid }
            else -> state.specimens
        }
    }

    val infiniteSpin = rememberInfiniteTransition(label = "vault_spin")
    val spinDeg by infiniteSpin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "mini_crystal_spin"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // JWST Nebula background
        Image(
            painter = painterResource(id = R.drawable.img_celestial_nebula_1797721217941),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.25f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.vault_title),
                        fontFamily = com.example.ui.theme.CormorantFontFamily,
                        style = MaterialTheme.typography.headlineLarge)
                    // Toggle Lista vs Constelación estelar
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            VaultModePill(
                                label = stringResource(R.string.vault_view_list),
                                icon = Icons.AutoMirrored.Filled.ViewList,
                                selected = state.vaultViewMode == VaultViewMode.LIST,
                                onClick = { onSetViewMode(VaultViewMode.LIST) },
                                tag = "vault_mode_list"
                            )
                            VaultModePill(
                                label = stringResource(R.string.vault_view_constellation),
                                icon = Icons.Filled.AutoAwesome,
                                selected = state.vaultViewMode == VaultViewMode.CONSTELLATION,
                                onClick = { onSetViewMode(VaultViewMode.CONSTELLATION) },
                                tag = "vault_mode_constellation"
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))

                if (state.vaultViewMode == VaultViewMode.LIST && state.specimens.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        listOf(
                            0 to "Todos (${state.specimens.size})",
                            1 to "Puros ($pureCount)",
                            2 to "Aleaciones ($hybridCount)"
                        ).forEach { (idx, label) ->
                            val selected = filter == idx
                            Surface(
                                onClick = { filter = idx },
                                shape = MaterialTheme.shapes.extraLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("vault_filter_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.specimens.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.vault_empty_tip), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (state.vaultViewMode == VaultViewMode.CONSTELLATION) {
                    ConstellationLineageMap(
                        specimens = state.specimens,
                        activeId = state.activeSpecimenId,
                        phaseDeg = spinDeg,
                        onSelectSpecimen = onSelectSpecimen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else if (visibleSpecimens.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (filter == 2) "Funde dos minerales en la Forja para crear aleaciones." else "No hay cristales en esta categoría.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(visibleSpecimens, key = { it.id }) { specimen ->
                            VaultSpecimenCard(
                                specimen = specimen,
                                isActive = specimen.id == state.activeSpecimenId,
                                canDelete = state.specimens.size > 1 && !specimen.id.startsWith("natal_") && !specimen.id.startsWith("museum_"),
                                spinDeg = spinDeg,
                                onSelect = { onSelectSpecimen(specimen.id) },
                                onDelete = { onDeleteSpecimen(specimen.id) }
                            )
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = onOpenCrystallize,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("vault_crystallize_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_crystallize))
            }
        }
    }
}

@Composable
private fun VaultModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else Color.Transparent,
        modifier = Modifier.heightIn(min = 48.dp).testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ConstellationLineageMap(
    specimens: List<PhonolithSpecimen>,
    activeId: String,
    phaseDeg: Float,
    onSelectSpecimen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Box(modifier = modifier.testTag("vault_constellation_map")) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(specimens) {
                    detectTapGestures { tap ->
                        val c = Offset(size.width * 0.5f, size.height * 0.48f)
                        val maxR = min(size.width, size.height) * 0.36f
                        val positions = computeStarPositions(specimens, c, maxR)
                        val hit = positions.entries.minByOrNull { (_, p) -> hypot(tap.x - p.x, tap.y - p.y) }
                        if (hit != null && hypot(tap.x - hit.value.x, tap.y - hit.value.y) < 90f) {
                            onSelectSpecimen(hit.key)
                        }
                    }
                }
        ) {
            val c = Offset(size.width * 0.5f, size.height * 0.48f)
            val maxR = min(size.width, size.height) * 0.36f
            val positions = computeStarPositions(specimens, c, maxR)

            // Celestial guide rings
            for (ring in 1..2) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.09f),
                    radius = maxR * ring * 0.55f,
                    center = c,
                    style = Stroke(1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 12f), phaseDeg * 0.5f))
                )
            }

            // Constellation lineage edges linking hybrid alloys to their parents
            specimens.forEach { sp ->
                val childPos = positions[sp.id] ?: return@forEach
                val childCol = Color(sp.primaryAccentArgb)
                sp.parentIds.forEach { pid ->
                    val parentPos = positions[pid] ?: return@forEach
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(childCol.copy(alpha = 0.85f), Color.White.copy(alpha = 0.65f)),
                            start = childPos,
                            end = parentPos
                        ),
                        start = childPos,
                        end = parentPos,
                        strokeWidth = 2.6f,
                        blendMode = BlendMode.Plus
                    )
                }
            }

            // Draw each specimen as a luminous star node
            specimens.forEach { sp ->
                val pos = positions[sp.id] ?: return@forEach
                val col = Color(sp.primaryAccentArgb)
                val isActive = sp.id == activeId
                val glowR = if (isActive) 48f else 32f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.9f), col.copy(alpha = 0.55f), Color.Transparent),
                        center = pos,
                        radius = glowR
                    ),
                    radius = glowR,
                    center = pos,
                    blendMode = BlendMode.Plus
                )
                drawCircle(color = if (isActive) Color.White else col, radius = if (sp.isHybrid) 11f else 8f, center = pos)

                val style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f)
                )
                val measured = textMeasurer.measure(sp.mineralName, style)
                val maxLabelX = (size.width - measured.size.width - 8f).coerceAtLeast(8f)
                val labelX = (pos.x - measured.size.width * 0.5f).coerceIn(8f, maxLabelX)
                val labelY = (pos.y + 18f).coerceIn(8f, (size.height - measured.size.height - 8f).coerceAtLeast(8f))
                drawText(
                    measured,
                    topLeft = Offset(labelX, labelY)
                )
            }
        }
    }
}

private fun computeStarPositions(
    specimens: List<PhonolithSpecimen>,
    center: Offset,
    maxR: Float
): Map<String, Offset> {
    val map = mutableMapOf<String, Offset>()
    val pure = specimens.filter { !it.isHybrid }
    val hybrids = specimens.filter { it.isHybrid }

    pure.forEachIndexed { i, sp ->
        val angle = (i.toFloat() / maxOf(1, pure.size)) * (2f * PI.toFloat()) - PI.toFloat() / 2f
        val r = maxR * 0.92f
        map[sp.id] = Offset(center.x + cos(angle) * r, center.y + sin(angle) * r)
    }
    hybrids.forEachIndexed { i, sp ->
        val angle = (i.toFloat() / maxOf(1, hybrids.size)) * (2f * PI.toFloat()) + 0.3f
        val r = maxR * 0.42f
        map[sp.id] = Offset(center.x + cos(angle) * r, center.y + sin(angle) * r)
    }
    return map
}

@Composable
private fun VaultSpecimenCard(
    specimen: PhonolithSpecimen,
    isActive: Boolean,
    canDelete: Boolean,
    spinDeg: Float,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = Color(specimen.primaryAccentArgb)
    Surface(
        onClick = onSelect,
        shape = MaterialTheme.shapes.large,
        color = if (isActive) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.70f),
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) accent.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("vault_specimen_${specimen.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniCrystalCanvas(
                specimen = specimen,
                yaw = spinDeg * (PI.toFloat() / 180f),
                modifier = Modifier.size(78.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(specimen.mineralName, modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = if (specimen.isHybrid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = stringResource(if (specimen.isHybrid) R.string.vault_badge_hybrid else R.string.vault_badge_natural),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (specimen.isHybrid) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text("«${specimen.sourceText}»", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${specimen.crystalSystem.displayName} · ${specimen.mohsHardness} Mohs · ${specimen.fundamentalHz.roundToInt()} Hz", style = MaterialTheme.typography.labelSmall, color = accent)
            }
            if (canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_specimen_${specimen.id}")) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_specimen), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

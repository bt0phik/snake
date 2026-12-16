package com.example.ui.survival

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BiomeType
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalRenderState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveMapOverlay(
    state: SurvivalRenderState,
    onRefreshMap: () -> Unit,
    onAddMapPin: (Int, Int, String) -> Unit = { _, _, _ -> },
    onRemoveMapPin: (String) -> Unit = {},
    onTeleportToPlayer: (String) -> Unit = {},
    onClose: () -> Unit
) {
    LaunchedEffect(Unit) {
        onRefreshMap()
    }

    val head = state.snakePoints.firstOrNull()
    val playerX = head?.x ?: 0f
    val playerY = head?.y ?: 0f
    val latestPlayerX by rememberUpdatedState(playerX)
    val latestPlayerY by rememberUpdatedState(playerY)
    val latestBounds by rememberUpdatedState(state.mapExploredBounds)
    val latestRemotePlayers by rememberUpdatedState(state.remotePlayers)
    var zoom by remember { mutableFloatStateOf(1.1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var pinMode by remember { mutableStateOf(false) }
    var selectedPlayerId by remember { mutableStateOf<String?>(null) }
    val selectedPlayer = remember(state.remotePlayers, selectedPlayerId) {
        state.remotePlayers.firstOrNull { it.playerId == selectedPlayerId }
    }
    val teleportPotionCount = remember(state.inventory) {
        SurvivalInventoryHelper.countItem(state.inventory, SurvivalItemType.PLAYER_TELEPORT_POTION)
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isUnderground) {
                                "Карта: ${state.currentDungeonType?.titleRu ?: "Подземелье"}"
                            } else {
                                "Интерактивная карта • ${state.currentBiome.titleRu}"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Координаты: (${playerX.toInt()}, ${playerY.toInt()}) • Биомы: ${state.unlockedBiomes.size}/${BiomeType.entries.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = pinMode,
                            onClick = { pinMode = !pinMode },
                            leadingIcon = { Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (pinMode) "Нажмите на карту" else "Метка") },
                            modifier = Modifier.testTag("map_pin_mode_chip")
                        )
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(48.dp).testTag("interactive_map_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть карту")
                        }
                    }
                }

                // Zoomable / Pannable Map Viewport (Fog of War preserved + tap to place/remove Pin)
                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 160.dp, max = 360.dp)
                ) {
                    val mapHeight = minOf(maxHeight, 330.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(mapHeight)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0E141D))
                        .border(
                            width = if (pinMode) 2.dp else 1.dp,
                            color = if (pinMode) Color(0xFFFFD54F) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .pointerInput(pinMode, playerX, playerY, zoom, panX, panY, state.isUnderground) {
                            detectTapGestures { tapOffset ->
                                val basePx = (minOf(size.width, size.height).toFloat() / 74f) * zoom
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                val centerWorldX = playerX + panX
                                val centerWorldY = playerY + panY
                                if (pinMode) {
                                    val tapGx = (centerWorldX + (tapOffset.x - cx) / basePx).roundToInt()
                                    val tapGy = (centerWorldY + (tapOffset.y - cy) / basePx).roundToInt()
                                    val nearPin = state.mapPins.firstOrNull {
                                        it.isUnderground == state.isUnderground &&
                                            hypot((it.gx - tapGx).toFloat(), (it.gy - tapGy).toFloat()) <= 3f
                                    }
                                    if (nearPin != null) {
                                        onRemoveMapPin(nearPin.id)
                                    } else {
                                        onAddMapPin(tapGx, tapGy, "Метка ($tapGx, $tapGy)")
                                    }
                                    pinMode = false
                                } else {
                                    val hitRadiusPx = 28.dp.toPx()
                                    var tappedPlayerId: String? = null
                                    var bestDist = hitRadiusPx
                                    for (rp in latestRemotePlayers) {
                                        if (rp.isUnderground != state.isUnderground) continue
                                        val rHead = rp.snakePoints.firstOrNull() ?: continue
                                        val sx = cx + (rHead.x - centerWorldX) * basePx
                                        val sy = cy + (rHead.y - centerWorldY) * basePx
                                        val d = hypot(tapOffset.x - sx, tapOffset.y - sy)
                                        if (d <= bestDist) {
                                            bestDist = d
                                            tappedPlayerId = rp.playerId
                                        }
                                    }
                                    selectedPlayerId = if (tappedPlayerId != null) {
                                        if (selectedPlayerId == tappedPlayerId) null else tappedPlayerId
                                    } else {
                                        null
                                    }
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                zoom = (zoom * gestureZoom).coerceIn(0.10f, 5.0f)
                                val scalePx = (minOf(size.width, size.height).toFloat() / 74f) * zoom
                                if (scalePx > 0.20f) {
                                    panX -= pan.x / scalePx
                                    panY -= pan.y / scalePx
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val basePx = (size.minDimension / 74f) * zoom
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val centerWorldX = playerX + panX
                        val centerWorldY = playerY + panY
                        val stride = state.mapTileStride.coerceAtLeast(1)
                        val tileSpan = if (state.isUnderground) {
                            basePx + 1.2f
                        } else {
                            basePx * 2f * stride + 1.2f
                        }
                        val bucketOffset = if (state.isUnderground) 0f else stride.toFloat() - 0.5f

                        // Draw terrain explored tiles first (aligned to bucket center, zero gaps)
                        for (t in state.mapSnapshotTiles) {
                            if (t.kind != 0) continue
                            val sx = cx + (t.gx + bucketOffset - centerWorldX) * basePx
                            val sy = cy + (t.gy + bucketOffset - centerWorldY) * basePx
                            if (sx < -tileSpan || sx > size.width + tileSpan || sy < -tileSpan || sy > size.height + tileSpan) continue
                            drawRect(
                                color = Color(t.colorArgb),
                                topLeft = Offset(sx - tileSpan * 0.5f, sy - tileSpan * 0.5f),
                                size = Size(tileSpan, tileSpan)
                            )
                        }

                        // Draw structures, dungeons, chests, NPCs, shrines, pins on top
                        for (t in state.mapSnapshotTiles) {
                            if (t.kind == 0 || t.kind == 6) continue
                            val sx = cx + (t.gx - centerWorldX) * basePx
                            val sy = cy + (t.gy - centerWorldY) * basePx
                            when (t.kind) {
                                1 -> {
                                    val s = maxOf(4f, basePx * 1.15f)
                                    drawRect(Color(t.colorArgb), Offset(sx - s * 0.5f, sy - s * 0.5f), Size(s, s))
                                }
                                2 -> {
                                    val r = maxOf(5.5f, basePx * 1.1f)
                                    drawCircle(Color.Black.copy(alpha = 0.65f), r + 2f, Offset(sx, sy))
                                    drawCircle(Color(t.colorArgb), r, Offset(sx, sy))
                                }
                                3 -> {
                                    val s = maxOf(5f, basePx * 1.0f)
                                    drawRect(Color(0xFFFFD54F), Offset(sx - s * 0.5f, sy - s * 0.5f), Size(s, s))
                                }
                                4 -> {
                                    val r = maxOf(5.5f, basePx * 1.0f)
                                    drawCircle(Color(0xFF66D98A), r, Offset(sx, sy))
                                }
                                5 -> {
                                    val r = maxOf(6f, basePx * 1.15f)
                                    drawCircle(Color.Black.copy(alpha = 0.7f), r + 2.5f, Offset(sx, sy))
                                    drawCircle(Color(t.colorArgb), r, Offset(sx, sy))
                                    drawCircle(Color.White.copy(alpha = 0.8f), r * 0.45f, Offset(sx, sy))
                                }
                            }
                        }

                        // User map pins
                        state.mapPins.filter { it.isUnderground == state.isUnderground }.forEach { pin ->
                            val sx = cx + (pin.gx - centerWorldX) * basePx
                            val sy = cy + (pin.gy - centerWorldY) * basePx
                            val r = 6.5.dp.toPx()
                            drawCircle(Color(0xFF141820), r + 2f, Offset(sx, sy))
                            drawCircle(Color(pin.colorArgb), r, Offset(sx, sy))
                            drawCircle(Color.White, r + 1f, Offset(sx, sy), style = Stroke(width = 1.5.dp.toPx()))
                        }

                        // Remote multiplayer teammates
                        for (rp in state.remotePlayers) {
                            if (rp.isUnderground != state.isUnderground) continue
                            val rHead = rp.snakePoints.firstOrNull() ?: continue
                            val sx = cx + (rHead.x - centerWorldX) * basePx
                            val sy = cy + (rHead.y - centerWorldY) * basePx
                            if (rp.playerId == selectedPlayerId) {
                                drawCircle(
                                    color = Color(0xFF39E6DC).copy(alpha = 0.85f),
                                    radius = 10.5.dp.toPx(),
                                    center = Offset(sx, sy),
                                    style = Stroke(width = 2.2.dp.toPx())
                                )
                            }
                            drawCircle(Color.White, 6.5.dp.toPx(), Offset(sx, sy))
                            drawCircle(Color(rp.colorArgb), 4.5.dp.toPx(), Offset(sx, sy))
                        }

                        // Player marker
                        val px = cx + (playerX - centerWorldX) * basePx
                        val py = cy + (playerY - centerWorldY) * basePx
                        drawCircle(Color(0xFF141820), 7.dp.toPx(), Offset(px, py))
                        drawCircle(Color.White, 5.dp.toPx(), Offset(px, py))

                        // Magic compass bearing indicator
                        state.compassBearing?.let { (bx, by) ->
                            val ang = atan2(by, bx)
                            val dist = size.minDimension * 0.42f
                            drawCircle(Color(0xFFFFD54F), 5.5.dp.toPx(), Offset(cx + cos(ang) * dist, cy + sin(ang) * dist))
                        }
                    }

                    // Zoom & Re-Center Controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { zoom = (zoom * 1.35f).coerceAtMost(5.0f) },
                            modifier = Modifier.size(48.dp).testTag("map_zoom_in")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Приблизить")
                        }
                        FilledTonalIconButton(
                            onClick = { zoom = (zoom / 1.35f).coerceAtLeast(0.12f) },
                            modifier = Modifier.size(48.dp).testTag("map_zoom_out")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Отдалить")
                        }
                        FilledTonalIconButton(
                            onClick = { panX = 0f; panY = 0f; zoom = 1.15f },
                            modifier = Modifier.size(48.dp).testTag("map_center_player")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = "К змейке")
                        }
                    }
                }
                }

                // Multiplayer Teammate Selector Chips
                if (state.remotePlayers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.remotePlayers.forEach { rp ->
                            val isSelected = rp.playerId == selectedPlayerId
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        selectedPlayerId = null
                                    } else {
                                        selectedPlayerId = rp.playerId
                                        if (rp.isUnderground == state.isUnderground) {
                                            rp.snakePoints.firstOrNull()?.let { rh ->
                                                panX = rh.x - playerX
                                                panY = rh.y - playerY
                                            }
                                        }
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(rp.colorArgb))
                                    )
                                },
                                label = {
                                    val layerNote = if (rp.isUnderground) " (Подз.)" else ""
                                    Text("${rp.name}$layerNote", maxLines = 1)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("map_player_chip_${rp.playerId}")
                            )
                        }
                    }
                }

                // Selected Player Info & Potion Teleport Card
                if (selectedPlayer != null) {
                    val rp = selectedPlayer
                    val rHead = rp.snakePoints.firstOrNull()
                    val locationSummary = when {
                        rp.isUnderground != state.isUnderground -> if (rp.isUnderground) "В подземелье" else "На поверхности"
                        rHead != null -> "Рядом • ~${hypot(rHead.x - playerX, rHead.y - playerY).roundToInt()} кл."
                        else -> "На карте"
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        tonalElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_player_info_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(rp.colorArgb))
                                        .border(1.5.dp, Color.White, CircleShape)
                                )
                                Column {
                                    Text(
                                        text = "${rp.name} • Ур. ${rp.level}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "$locationSummary • HP ${rp.hp.toInt()}/${rp.maxHp.toInt()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = if (teleportPotionCount > 0) {
                                            "Зелья телепортации: $teleportPotionCount"
                                        } else {
                                            "Нужно Зелье телепортации (верстак / торговец)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (teleportPotionCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onTeleportToPlayer(rp.playerId)
                                    selectedPlayerId = null
                                    onClose()
                                },
                                enabled = teleportPotionCount > 0,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("map_teleport_player_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Телепортироваться", maxLines = 1)
                            }
                        }
                    }
                }

                // Active Pins List (tap to jump or remove)
                val visiblePins = state.mapPins.filter { it.isUnderground == state.isUnderground }
                if (visiblePins.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        visiblePins.forEach { pin ->
                            Surface(
                                onClick = {
                                    panX = pin.gx - playerX
                                    panY = pin.gy - playerY
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(pin.colorArgb))
                                    )
                                    Text(pin.titleRu, style = MaterialTheme.typography.labelSmall)
                                    IconButton(
                                        onClick = { onRemoveMapPin(pin.id) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Удалить метку", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Unified Map Legend matching minimap
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MapLegendDot(Color.White, "Вы")
                    MapLegendDot(Color(0xFFB37FFF), "Подземелье")
                    MapLegendDot(Color(0xFFA66BFF), "Место силы")
                    MapLegendDot(Color(0xFFFFD54F), "Сундук")
                    MapLegendDot(Color(0xFFE6A24C), "База")
                    MapLegendDot(Color(0xFF66D98A), "Торговец")
                    MapLegendDot(Color(0xFFFFD54F), "Метка")
                }
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


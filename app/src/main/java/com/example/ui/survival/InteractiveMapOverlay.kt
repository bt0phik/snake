package com.example.ui.survival

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BiomeType
import com.example.survival.model.SurvivalRenderState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InteractiveMapOverlay(
    state: SurvivalRenderState,
    onRefreshMap: () -> Unit,
    onClose: () -> Unit
) {
    LaunchedEffect(Unit) {
        onRefreshMap()
    }

    val head = state.snakePoints.firstOrNull()
    val playerX = head?.x ?: 0f
    val playerY = head?.y ?: 0f
    var zoom by remember { mutableFloatStateOf(1.1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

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
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(48.dp).testTag("interactive_map_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть карту")
                    }
                }

                // Zoomable / Pannable Map Viewport (Fog of War preserved)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .size(width = 500.dp, height = 340.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0E141D))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                zoom = (zoom * gestureZoom).coerceIn(0.45f, 4.5f)
                                val scalePx = (minOf(size.width, size.height).toFloat() / 74f) * zoom
                                if (scalePx > 0.5f) {
                                    panX = (panX - pan.x / scalePx).coerceIn(-110f, 110f)
                                    panY = (panY - pan.y / scalePx).coerceIn(-110f, 110f)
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
                        val tileSpan = if (state.isUnderground) basePx * 1.15f else basePx * 2.15f

                        // Draw terrain explored tiles first
                        for (t in state.mapSnapshotTiles) {
                            if (t.kind != 0) continue
                            val sx = cx + (t.gx - centerWorldX) * basePx
                            val sy = cy + (t.gy - centerWorldY) * basePx
                            if (sx < -tileSpan || sx > size.width + tileSpan || sy < -tileSpan || sy > size.height + tileSpan) continue
                            drawRect(
                                color = Color(t.colorArgb),
                                topLeft = Offset(sx - tileSpan * 0.5f, sy - tileSpan * 0.5f),
                                size = Size(tileSpan + 0.5f, tileSpan + 0.5f)
                            )
                        }

                        // Draw structures, dungeons, chests, NPCs on top
                        for (t in state.mapSnapshotTiles) {
                            if (t.kind == 0) continue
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
                            }
                        }

                        // Remote multiplayer teammates
                        for (rp in state.remotePlayers) {
                            if (rp.isUnderground != state.isUnderground) continue
                            val rHead = rp.snakePoints.firstOrNull() ?: continue
                            val sx = cx + (rHead.x - centerWorldX) * basePx
                            val sy = cy + (rHead.y - centerWorldY) * basePx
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
                            onClick = { zoom = (zoom * 1.35f).coerceAtMost(4.5f) },
                            modifier = Modifier.size(44.dp).testTag("map_zoom_in")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Приблизить")
                        }
                        FilledTonalIconButton(
                            onClick = { zoom = (zoom / 1.35f).coerceAtLeast(0.45f) },
                            modifier = Modifier.size(44.dp).testTag("map_zoom_out")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Отдалить")
                        }
                        FilledTonalIconButton(
                            onClick = { panX = 0f; panY = 0f; zoom = 1.15f },
                            modifier = Modifier.size(44.dp).testTag("map_center_player")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = "К змейке")
                        }
                    }
                }

                // Clear Map Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MapLegendDot(Color.White, "Вы")
                    MapLegendDot(Color(0xFFB37FFF), "Подземелье")
                    MapLegendDot(Color(0xFFFFD54F), "Сундук")
                    MapLegendDot(Color(0xFFE6A24C), "База")
                    MapLegendDot(Color(0xFF66D98A), "Торговец")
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

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.example.game.MinimapSnapshot

@Composable
fun Minimap(
    snapshot: MinimapSnapshot,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val snakeColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .size(116.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(surfaceColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val span = snapshot.radius * 2 + 1
            val cellPx = size.width / span.toFloat()
            val centerPx = size.width * 0.5f

            // Fog-of-war backdrop (unexplored areas stay hidden)
            drawRect(
                color = Color(0x240F171A),
                topLeft = Offset.Zero,
                size = size
            )

            // Explored terrain colored by biome, brighter along directly visited trail, crisp highlights on biome borders
            val blockSize = cellPx * 2f + 0.6f
            for (cell in snapshot.exploredCells) {
                val x = centerPx + (cell.dx - 1) * cellPx
                val y = centerPx + (cell.dy - 1) * cellPx
                val baseColor = Color(cell.colorArgb)
                drawRect(
                    color = baseColor.copy(alpha = if (cell.visited) 0.86f else 0.54f),
                    topLeft = Offset(x, y),
                    size = Size(blockSize, blockSize)
                )
                if (cell.isBorder) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.34f),
                        topLeft = Offset(x, y),
                        size = Size(blockSize, blockSize)
                    )
                }
            }

            // Discovered/nearby secret beacons
            for ((offset, discovered) in snapshot.secretOffsets) {
                val x = centerPx + offset.x * cellPx
                val y = centerPx + offset.y * cellPx
                drawCircle(
                    color = if (discovered) Color(0x88FFFFFF) else Color(0xFFFFD54F),
                    radius = cellPx * 1.1f,
                    center = Offset(x, y)
                )
            }

            // Visible apples
            for ((offset, type) in snapshot.appleOffsets) {
                val x = centerPx + offset.x * cellPx
                val y = centerPx + offset.y * cellPx
                drawCircle(
                    color = type.primaryColor,
                    radius = cellPx * 0.72f,
                    center = Offset(x, y)
                )
            }

            // Directional snake head marker in center
            val headR = cellPx * 1.55f
            val dir = snapshot.direction
            val perpX = -dir.dy.toFloat()
            val perpY = dir.dx.toFloat()

            val outerArrow = Path().apply {
                moveTo(centerPx + dir.dx * headR * 1.35f, centerPx + dir.dy * headR * 1.35f)
                lineTo(
                    centerPx - dir.dx * headR * 0.85f + perpX * headR * 0.95f,
                    centerPx - dir.dy * headR * 0.85f + perpY * headR * 0.95f
                )
                lineTo(
                    centerPx - dir.dx * headR * 0.85f - perpX * headR * 0.95f,
                    centerPx - dir.dy * headR * 0.85f - perpY * headR * 0.95f
                )
                close()
            }
            drawPath(outerArrow, color = Color.White)

            val innerR = headR * 0.72f
            val innerArrow = Path().apply {
                moveTo(centerPx + dir.dx * innerR * 1.35f, centerPx + dir.dy * innerR * 1.35f)
                lineTo(
                    centerPx - dir.dx * innerR * 0.85f + perpX * innerR * 0.95f,
                    centerPx - dir.dy * innerR * 0.85f + perpY * innerR * 0.95f
                )
                lineTo(
                    centerPx - dir.dx * innerR * 0.85f - perpX * innerR * 0.95f,
                    centerPx - dir.dy * innerR * 0.85f - perpY * innerR * 0.95f
                )
                close()
            }
            drawPath(innerArrow, color = snakeColor)
        }
    }
}

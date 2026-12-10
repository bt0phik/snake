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
import androidx.compose.ui.unit.dp
import com.example.game.MinimapSnapshot

@Composable
fun Minimap(
    snapshot: MinimapSnapshot,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val snakeColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .size(106.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(surfaceColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val span = snapshot.radius * 2 + 1
            val cellPx = size.width / span.toFloat()
            val centerPx = size.width * 0.5f

            // Fog-of-war subtle base
            drawRect(
                color = Color(0x18000000),
                topLeft = Offset.Zero,
                size = size
            )

            // Explored terrain colored by biome
            for (cell in snapshot.exploredCells) {
                val x = centerPx + (cell.dx - 1) * cellPx
                val y = centerPx + (cell.dy - 1) * cellPx
                drawRect(
                    color = Color(cell.colorArgb).copy(alpha = 0.42f),
                    topLeft = Offset(x, y),
                    size = Size(cellPx * 2f + 0.5f, cellPx * 2f + 0.5f)
                )
            }

            // Secrets beacons
            for ((offset, discovered) in snapshot.secretOffsets) {
                val x = centerPx + offset.x * cellPx
                val y = centerPx + offset.y * cellPx
                drawCircle(
                    color = if (discovered) Color(0x66FFFFFF) else Color(0xFFFFD54F),
                    radius = cellPx * 0.9f,
                    center = Offset(x, y)
                )
            }

            // Apples
            for ((offset, type) in snapshot.appleOffsets) {
                val x = centerPx + offset.x * cellPx
                val y = centerPx + offset.y * cellPx
                drawCircle(
                    color = type.primaryColor,
                    radius = cellPx * 0.65f,
                    center = Offset(x, y)
                )
            }

            // Snake head marker in center
            drawCircle(
                color = Color.White,
                radius = cellPx * 1.15f,
                center = Offset(centerPx, centerPx)
            )
            drawCircle(
                color = snakeColor,
                radius = cellPx * 0.85f,
                center = Offset(centerPx, centerPx)
            )
        }
    }
}

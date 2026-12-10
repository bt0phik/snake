package com.example.ui.survival

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.model.Direction
import com.example.model.FloatingParticle
import com.example.model.SnakeSkin
import com.example.survival.model.CreatureKind
import com.example.survival.model.DayPhase
import com.example.survival.model.MerchantNpc
import com.example.survival.model.PlacedStructure
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalRenderState
import com.example.survival.model.WeatherType
import com.example.survival.model.WorldCreature
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

@Composable
fun SurvivalCanvas(
    renderState: SurvivalRenderState,
    particles: List<FloatingParticle>,
    skin: SnakeSkin,
    getTileArgb: (Int, Int) -> Int,
    onDirectionSwipe: (Direction) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val initialDeadzonePx = 26.dp.toPx()
                val turnStepPx = 28.dp.toPx()
                val reverseStepPx = 36.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pointerId = down.id
                    var anchorPos = down.position
                    var lastEmittedDir: Direction? = null
                    var lastTurnTimeMs = 0L

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed || change.isConsumed) break

                        val dx = change.position.x - anchorPos.x
                        val dy = change.position.y - anchorPos.y
                        val absX = abs(dx)
                        val absY = abs(dy)
                        val minReq = if (lastEmittedDir == null) initialDeadzonePx else turnStepPx

                        if (absX >= minReq || absY >= minReq) {
                            val candidateDir = when {
                                absX > absY * 1.25f -> if (dx > 0f) Direction.RIGHT else Direction.LEFT
                                absY > absX * 1.25f -> if (dy > 0f) Direction.DOWN else Direction.UP
                                else -> null
                            }
                            if (candidateDir != null) {
                                val now = change.uptimeMillis
                                if (candidateDir == lastEmittedDir) {
                                    anchorPos = change.position
                                } else {
                                    val isReverse = lastEmittedDir?.isOpposite(candidateDir) == true
                                    val requiredAxisDist = if (isReverse) reverseStepPx else minReq
                                    val minDelayMs = if (isReverse) 120L else 70L
                                    val axisDelta = if (candidateDir.dx != 0) absX else absY
                                    if (axisDelta >= requiredAxisDist && (lastTurnTimeMs == 0L || now - lastTurnTimeMs >= minDelayMs)) {
                                        onDirectionSwipe(candidateDir)
                                        lastEmittedDir = candidateDir
                                        lastTurnTimeMs = now
                                        anchorPos = change.position
                                    }
                                }
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        val cellSize = min(size.width, size.height) / 13.0f
        val halfW = size.width * 0.5f
        val halfH = size.height * 0.5f
        val camX = renderState.cameraX
        val camY = renderState.cameraY

        val minGx = floor(camX - halfW / cellSize).toInt() - 1
        val maxGx = ceil(camX + halfW / cellSize).toInt() + 1
        val minGy = floor(camY - halfH / cellSize).toInt() - 1
        val maxGy = ceil(camY + halfH / cellSize).toInt() + 1

        // 1. Crisp checkerboard ground tiles
        for (gy in minGy..maxGy) {
            val screenY = halfH + (gy - camY) * cellSize - cellSize * 0.5f
            for (gx in minGx..maxGx) {
                val screenX = halfW + (gx - camX) * cellSize - cellSize * 0.5f
                drawRect(
                    color = Color(getTileArgb(gx, gy)),
                    topLeft = Offset(screenX, screenY),
                    size = Size(cellSize + 0.8f, cellSize + 0.8f)
                )
            }
        }

        // 2. Floor / Bridge / Flat structures under entities
        for (struct in renderState.structures) {
            if (!struct.type.blocksMovement &&
                (struct.type == SurvivalItemType.WOOD_FLOOR || struct.type == SurvivalItemType.WOOD_BRIDGE)
            ) {
                val sx = halfW + (struct.gx - camX) * cellSize
                val sy = halfH + (struct.gy - camY) * cellSize
                drawStructure(struct, sx, sy, cellSize, renderState.elapsedTime)
            }
        }

        // 3. Resource Nodes & Animated Harvest Progress Rings
        for (node in renderState.visibleNodes) {
            if (node.looted && node.type != ResourceNodeType.STUMP) continue
            val nx = halfW + (node.gx - camX) * cellSize
            val ny = halfH + (node.gy - camY) * cellSize
            drawResourceNode(node, nx, ny, cellSize, renderState.elapsedTime, renderState.dayPhase)
        }

        // 4. Placed Base Structures (walls, chests, campfires, workbenches, beds, torches...)
        for (struct in renderState.structures) {
            if (struct.type != SurvivalItemType.WOOD_FLOOR && struct.type != SurvivalItemType.WOOD_BRIDGE) {
                val sx = halfW + (struct.gx - camX) * cellSize
                val sy = halfH + (struct.gy - camY) * cellSize
                drawStructure(struct, sx, sy, cellSize, renderState.elapsedTime)
            }
        }

        // 5. Building Ghost Preview
        renderState.buildModeItem?.let { item ->
            val px = halfW + (renderState.buildPreviewPos.x - camX) * cellSize
            val py = halfH + (renderState.buildPreviewPos.y - camY) * cellSize
            val tint = if (renderState.buildPreviewValid) Color(0xFF56E39F) else Color(0xFFFF5E6C)
            drawCircle(
                color = tint.copy(alpha = 0.28f),
                radius = cellSize * 0.56f,
                center = Offset(px, py)
            )
            rotate(degrees = renderState.buildRotation * 90f, pivot = Offset(px, py)) {
                drawRoundRect(
                    color = item.primaryColor.copy(alpha = 0.58f),
                    topLeft = Offset(px - cellSize * 0.38f, py - cellSize * 0.38f),
                    size = Size(cellSize * 0.76f, cellSize * 0.76f),
                    cornerRadius = CornerRadius(cellSize * 0.14f)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(px - cellSize * 0.40f, py - cellSize * 0.40f),
                    size = Size(cellSize * 0.80f, cellSize * 0.80f),
                    cornerRadius = CornerRadius(cellSize * 0.14f),
                    style = Stroke(width = cellSize * 0.06f)
                )
            }
        }

        // 6. Merchants
        for (npc in renderState.merchants) {
            val mx = halfW + (npc.gx - camX) * cellSize
            val my = halfH + (npc.gy - camY) * cellSize
            drawMerchant(npc, mx, my, cellSize, renderState.elapsedTime)
        }

        // 7. Autonomous Biome Creatures
        for (creature in renderState.creatures) {
            val cx = halfW + (creature.x - camX) * cellSize
            val cy = halfH + (creature.y - camY) * cellSize
            drawCreature(creature, cx, cy, cellSize, renderState.elapsedTime)
        }

        // 8. Survival Snake
        drawSurvivalSnake(renderState, skin, halfW, halfH, cellSize)

        // 9. Particles
        for (p in particles) {
            val px = halfW + (p.worldX - camX) * cellSize
            val py = halfH + (p.worldY - camY) * cellSize
            val progress = (p.life / p.maxLife).coerceIn(0f, 1f)
            val fade = if (progress < 0.2f) progress / 0.2f else 1f - ((progress - 0.2f) / 0.8f)
            drawCircle(
                color = p.color.copy(alpha = (p.alpha * fade).coerceIn(0f, 1f)),
                radius = p.radius * cellSize,
                center = Offset(px, py)
            )
        }

        // 10. Day/Night Lighting, Underground Darkness Mask & Torch Light Pools
        drawLightingAndWeatherOverlay(renderState, halfW, halfH, cellSize)
    }
}

private fun DrawScope.drawResourceNode(
    node: ResourceNode,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    dayPhase: DayPhase
) {
    val nightGlowBoost = if (dayPhase == DayPhase.NIGHT) 1.35f else 1f
    if (node.type.blocksMovement) {
        drawCircle(
            color = Color.Black.copy(alpha = 0.16f),
            radius = cell * 0.38f,
            center = Offset(cx + cell * 0.04f, cy + cell * 0.09f)
        )
    }

    when (node.type) {
        ResourceNodeType.TREE, ResourceNodeType.MAGIC_TREE -> {
            val isMagic = node.type == ResourceNodeType.MAGIC_TREE
            if (isMagic) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFC38CFF).copy(alpha = 0.34f * nightGlowBoost), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = cell * 0.7f
                    ),
                    radius = cell * 0.7f,
                    center = Offset(cx, cy)
                )
            }
            drawRoundRect(
                color = node.type.accentColor,
                topLeft = Offset(cx - cell * 0.09f, cy + cell * 0.05f),
                size = Size(cell * 0.18f, cell * 0.28f),
                cornerRadius = CornerRadius(cell * 0.05f)
            )
            drawRoundRect(
                color = node.type.primaryColor,
                topLeft = Offset(cx - cell * 0.35f, cy - cell * 0.38f),
                size = Size(cell * 0.70f, cell * 0.58f),
                cornerRadius = CornerRadius(cell * 0.25f)
            )
            drawCircle(
                color = if (isMagic) Color(0xFFEBD4FF) else Color(0xFF7BC48E),
                radius = cell * 0.14f,
                center = Offset(cx - cell * 0.10f, cy - cell * 0.16f)
            )
        }

        ResourceNodeType.CACTUS_TREE -> {
            val g = node.type.primaryColor
            drawRoundRect(g, Offset(cx - cell * 0.13f, cy - cell * 0.36f), Size(cell * 0.26f, cell * 0.68f), CornerRadius(cell * 0.12f))
            drawRoundRect(g, Offset(cx - cell * 0.30f, cy - cell * 0.18f), Size(cell * 0.18f, cell * 0.12f), CornerRadius(cell * 0.06f))
            drawRoundRect(g, Offset(cx + cell * 0.12f, cy - cell * 0.06f), Size(cell * 0.18f, cell * 0.12f), CornerRadius(cell * 0.06f))
        }

        ResourceNodeType.MUSHROOM_TREE -> {
            drawRoundRect(Color(0xFFFCEEF6), Offset(cx - cell * 0.11f, cy - cell * 0.02f), Size(cell * 0.22f, cell * 0.34f), CornerRadius(cell * 0.08f))
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.38f, cy - cell * 0.36f), Size(cell * 0.76f, cell * 0.40f), CornerRadius(cell * 0.22f))
            drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.06f, Offset(cx - cell * 0.15f, cy - cell * 0.18f))
            drawCircle(Color.White.copy(alpha = 0.80f), cell * 0.05f, Offset(cx + cell * 0.14f, cy - cell * 0.14f))
        }

        ResourceNodeType.STUMP -> {
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.20f, cy - cell * 0.12f), Size(cell * 0.40f, cell * 0.28f), CornerRadius(cell * 0.10f))
            drawCircle(node.type.accentColor, cell * 0.14f, Offset(cx, cy - cell * 0.06f))
        }

        ResourceNodeType.ROCK, ResourceNodeType.IRON_VEIN, ResourceNodeType.COAL_VEIN, ResourceNodeType.OBSIDIAN_NODE -> {
            drawRoundRect(
                color = node.type.primaryColor,
                topLeft = Offset(cx - cell * 0.33f, cy - cell * 0.26f),
                size = Size(cell * 0.66f, cell * 0.54f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            drawCircle(node.type.accentColor, cell * 0.11f, Offset(cx - cell * 0.12f, cy - cell * 0.08f))
            drawCircle(node.type.accentColor, cell * 0.08f, Offset(cx + cell * 0.14f, cy + cell * 0.07f))
        }

        ResourceNodeType.CRYSTAL_CLUSTER, ResourceNodeType.ICE_SHARD -> {
            val pulse = 0.72f + 0.28f * sin(time * 2.6f + node.gx)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(node.type.primaryColor.copy(alpha = 0.42f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.60f
                ),
                radius = cell * 0.60f,
                center = Offset(cx, cy)
            )
            val diamond = Path().apply {
                moveTo(cx, cy - cell * 0.36f)
                lineTo(cx + cell * 0.26f, cy)
                lineTo(cx, cy + cell * 0.32f)
                lineTo(cx - cell * 0.26f, cy)
                close()
            }
            drawPath(diamond, node.type.primaryColor)
            drawCircle(node.type.accentColor.copy(alpha = 0.85f), cell * 0.07f, Offset(cx - cell * 0.05f, cy - cell * 0.12f))
        }

        ResourceNodeType.MUSHROOM_PICK, ResourceNodeType.GLOW_MUSHROOM_PICK -> {
            val glow = node.type == ResourceNodeType.GLOW_MUSHROOM_PICK
            if (glow) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(node.type.primaryColor.copy(alpha = 0.45f * nightGlowBoost), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = cell * 0.50f
                    ),
                    radius = cell * 0.50f,
                    center = Offset(cx, cy)
                )
            }
            drawRoundRect(Color(0xFFF6E7D7), Offset(cx - cell * 0.05f, cy), Size(cell * 0.10f, cell * 0.18f), CornerRadius(cell * 0.04f))
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.18f, cy - cell * 0.14f), Size(cell * 0.36f, cell * 0.18f), CornerRadius(cell * 0.10f))
        }

        ResourceNodeType.BERRY_BUSH -> {
            drawCircle(node.type.primaryColor, cell * 0.26f, Offset(cx, cy))
            drawCircle(node.type.accentColor, cell * 0.06f, Offset(cx - cell * 0.10f, cy - cell * 0.06f))
            drawCircle(node.type.accentColor, cell * 0.06f, Offset(cx + cell * 0.09f, cy + cell * 0.04f))
            drawCircle(node.type.accentColor, cell * 0.05f, Offset(cx + cell * 0.02f, cy - cell * 0.11f))
        }

        ResourceNodeType.FLOWER_PATCH -> {
            val r = cell * 0.085f
            drawCircle(node.type.primaryColor, r, Offset(cx - r, cy))
            drawCircle(node.type.primaryColor, r, Offset(cx + r, cy))
            drawCircle(node.type.primaryColor, r, Offset(cx, cy - r))
            drawCircle(node.type.primaryColor, r, Offset(cx, cy + r))
            drawCircle(node.type.accentColor, r * 0.7f, Offset(cx, cy))
        }

        ResourceNodeType.CARROT_PATCH -> {
            drawRoundRect(node.type.accentColor, Offset(cx - cell * 0.08f, cy - cell * 0.22f), Size(cell * 0.16f, cell * 0.14f), CornerRadius(cell * 0.06f))
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.11f, cy - cell * 0.10f), Size(cell * 0.22f, cell * 0.28f), CornerRadius(cell * 0.10f))
        }

        ResourceNodeType.SAND_MOUND -> {
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.28f, cy - cell * 0.08f), Size(cell * 0.56f, cell * 0.24f), CornerRadius(cell * 0.14f))
            drawCircle(node.type.accentColor, cell * 0.10f, Offset(cx - cell * 0.06f, cy - cell * 0.02f))
        }

        ResourceNodeType.RARE_HERB -> {
            val pulse = 0.65f + 0.35f * sin(time * 3f + node.gy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(node.type.primaryColor.copy(alpha = 0.45f * pulse * nightGlowBoost), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.55f
                ),
                radius = cell * 0.55f,
                center = Offset(cx, cy)
            )
            drawCircle(node.type.primaryColor, cell * 0.15f, Offset(cx, cy))
            drawCircle(node.type.accentColor, cell * 0.07f, Offset(cx, cy - cell * 0.04f))
        }

        ResourceNodeType.APPLE_DROP -> {
            val bob = sin(time * 3.2f + node.gx) * cell * 0.05f
            drawCircle(node.subtypeItem?.primaryColor ?: node.type.primaryColor, cell * 0.22f, Offset(cx, cy + bob))
            drawRoundRect(Color(0xFF66BA7E), Offset(cx + cell * 0.02f, cy - cell * 0.26f + bob), Size(cell * 0.14f, cell * 0.08f), CornerRadius(cell * 0.04f))
        }

        ResourceNodeType.UNDERGROUND_ENTRANCE -> {
            val pulse = 0.7f + 0.3f * sin(time * 2.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF45E0D5).copy(alpha = 0.48f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.72f
                ),
                radius = cell * 0.72f,
                center = Offset(cx, cy)
            )
            drawCircle(Color(0xFF1A1E29), cell * 0.36f, Offset(cx, cy))
            drawCircle(Color(0xFF45E0D5), cell * 0.36f, Offset(cx, cy), style = Stroke(width = cell * 0.06f))
        }

        ResourceNodeType.UNDERGROUND_EXIT -> {
            drawRoundRect(Color(0xFFB38252), Offset(cx - cell * 0.22f, cy - cell * 0.32f), Size(cell * 0.08f, cell * 0.64f), CornerRadius(cell * 0.03f))
            drawRoundRect(Color(0xFFB38252), Offset(cx + cell * 0.14f, cy - cell * 0.32f), Size(cell * 0.08f, cell * 0.64f), CornerRadius(cell * 0.03f))
            for (r in -1..1) {
                drawRoundRect(Color(0xFFFFE58F), Offset(cx - cell * 0.18f, cy + r * cell * 0.18f), Size(cell * 0.36f, cell * 0.07f), CornerRadius(cell * 0.03f))
            }
        }

        ResourceNodeType.CHEST_LOOT -> {
            drawRoundRect(Color(0xFF9C6938), Offset(cx - cell * 0.28f, cy - cell * 0.20f), Size(cell * 0.56f, cell * 0.42f), CornerRadius(cell * 0.10f))
            drawRoundRect(Color(0xFFFFD54F), Offset(cx - cell * 0.28f, cy - cell * 0.04f), Size(cell * 0.56f, cell * 0.09f), CornerRadius(cell * 0.02f))
            drawCircle(Color(0xFFFFF5B5), cell * 0.06f, Offset(cx, cy + cell * 0.01f))
        }

        ResourceNodeType.METEORITE -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF8C42).copy(alpha = 0.50f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.72f
                ),
                radius = cell * 0.72f,
                center = Offset(cx, cy)
            )
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.32f, cy - cell * 0.28f), Size(cell * 0.64f, cell * 0.58f), CornerRadius(cell * 0.20f))
            drawCircle(node.type.accentColor, cell * 0.12f, Offset(cx - cell * 0.08f, cy - cell * 0.05f))
        }

        ResourceNodeType.PLANTED_CROP -> {
            val ready = node.regrowthRemainingSec <= 0f
            val r = if (ready) cell * 0.22f else cell * 0.12f
            drawCircle(if (ready) Color(0xFF4B995E) else Color(0xFF8BE08B), r, Offset(cx, cy))
            if (ready) {
                drawCircle(Color(0xFFE84F74), cell * 0.07f, Offset(cx - cell * 0.07f, cy))
                drawCircle(Color(0xFFE84F74), cell * 0.07f, Offset(cx + cell * 0.07f, cy - cell * 0.04f))
            }
        }
    }

    // Animated Loop-Enclosure Harvest Progress Arc
    if (node.harvestProgress > 0.01f) {
        val radius = cell * 0.52f
        drawCircle(
            color = Color.White.copy(alpha = 0.28f),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.09f)
        )
        drawArc(
            color = Color(0xFF56F29A),
            startAngle = -90f,
            sweepAngle = 360f * node.harvestProgress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = cell * 0.10f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawStructure(
    struct: PlacedStructure,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float
) {
    rotate(degrees = struct.rotation * 90f, pivot = Offset(cx, cy)) {
        when (struct.type) {
            SurvivalItemType.WOOD_FLOOR, SurvivalItemType.WOOD_BRIDGE -> {
                drawRoundRect(
                    color = struct.type.primaryColor,
                    topLeft = Offset(cx - cell * 0.46f, cy - cell * 0.46f),
                    size = Size(cell * 0.92f, cell * 0.92f),
                    cornerRadius = CornerRadius(cell * 0.08f)
                )
                drawLine(struct.type.accentColor, Offset(cx - cell * 0.40f, cy - cell * 0.15f), Offset(cx + cell * 0.40f, cy - cell * 0.15f), cell * 0.04f)
                drawLine(struct.type.accentColor, Offset(cx - cell * 0.40f, cy + cell * 0.15f), Offset(cx + cell * 0.40f, cy + cell * 0.15f), cell * 0.04f)
            }

            SurvivalItemType.WOOD_WALL, SurvivalItemType.STONE_WALL -> {
                drawRoundRect(
                    color = struct.type.primaryColor,
                    topLeft = Offset(cx - cell * 0.42f, cy - cell * 0.42f),
                    size = Size(cell * 0.84f, cell * 0.84f),
                    cornerRadius = CornerRadius(cell * 0.14f)
                )
                drawRoundRect(
                    color = struct.type.accentColor.copy(alpha = 0.65f),
                    topLeft = Offset(cx - cell * 0.28f, cy - cell * 0.28f),
                    size = Size(cell * 0.56f, cell * 0.24f),
                    cornerRadius = CornerRadius(cell * 0.08f)
                )
            }

            SurvivalItemType.FENCE -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.36f, cy - cell * 0.10f), Size(cell * 0.72f, cell * 0.20f), CornerRadius(cell * 0.06f))
                drawCircle(struct.type.accentColor, cell * 0.14f, Offset(cx - cell * 0.24f, cy))
                drawCircle(struct.type.accentColor, cell * 0.14f, Offset(cx + cell * 0.24f, cy))
            }

            SurvivalItemType.GATE -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.38f, cy - cell * 0.34f), Size(cell * 0.18f, cell * 0.68f), CornerRadius(cell * 0.06f))
                drawRoundRect(struct.type.primaryColor, Offset(cx + cell * 0.20f, cy - cell * 0.34f), Size(cell * 0.18f, cell * 0.68f), CornerRadius(cell * 0.06f))
                drawRoundRect(struct.type.accentColor.copy(alpha = 0.6f), Offset(cx - cell * 0.20f, cy - cell * 0.05f), Size(cell * 0.40f, cell * 0.10f), CornerRadius(cell * 0.04f))
            }

            SurvivalItemType.CHEST, SurvivalItemType.IMPROVED_CHEST -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.26f), Size(cell * 0.68f, cell * 0.52f), CornerRadius(cell * 0.12f))
                drawRoundRect(struct.type.accentColor, Offset(cx - cell * 0.34f, cy - cell * 0.04f), Size(cell * 0.68f, cell * 0.10f), CornerRadius(cell * 0.03f))
                drawCircle(Color.White, cell * 0.06f, Offset(cx, cy + cell * 0.02f))
            }

            SurvivalItemType.CAMPFIRE -> {
                val flicker = 0.85f + 0.15f * sin(time * 9f + struct.gx)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFA83B).copy(alpha = 0.42f * flicker), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = cell * 0.95f
                    ),
                    radius = cell * 0.95f,
                    center = Offset(cx, cy)
                )
                drawRoundRect(Color(0xFF7D5333), Offset(cx - cell * 0.26f, cy - cell * 0.06f), Size(cell * 0.52f, cell * 0.14f), CornerRadius(cell * 0.05f))
                drawCircle(Color(0xFFFF682B), cell * 0.20f * flicker, Offset(cx, cy - cell * 0.04f))
                drawCircle(Color(0xFFFFE57F), cell * 0.11f * flicker, Offset(cx, cy - cell * 0.06f))
            }

            SurvivalItemType.WORKBENCH -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.36f, cy - cell * 0.28f), Size(cell * 0.72f, cell * 0.56f), CornerRadius(cell * 0.12f))
                drawRoundRect(struct.type.accentColor, Offset(cx - cell * 0.26f, cy - cell * 0.18f), Size(cell * 0.32f, cell * 0.16f), CornerRadius(cell * 0.05f))
                drawCircle(Color(0xFFD6E2ED), cell * 0.08f, Offset(cx + cell * 0.16f, cy + cell * 0.08f))
            }

            SurvivalItemType.TORCH, SurvivalItemType.LANTERN -> {
                val flicker = 0.88f + 0.12f * sin(time * 7f + struct.gy)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFEE88).copy(alpha = 0.45f * flicker), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = cell * 1.1f
                    ),
                    radius = cell * 1.1f,
                    center = Offset(cx, cy)
                )
                drawCircle(struct.type.primaryColor, cell * 0.16f, Offset(cx, cy))
                drawCircle(Color(0xFFFFF8B8), cell * 0.10f * flicker, Offset(cx, cy))
            }

            SurvivalItemType.BED -> {
                drawRoundRect(Color(0xFF8F5F38), Offset(cx - cell * 0.34f, cy - cell * 0.40f), Size(cell * 0.68f, cell * 0.80f), CornerRadius(cell * 0.12f))
                drawRoundRect(Color(0xFFFFF5EB), Offset(cx - cell * 0.24f, cy - cell * 0.32f), Size(cell * 0.48f, cell * 0.20f), CornerRadius(cell * 0.08f))
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.26f, cy - cell * 0.08f), Size(cell * 0.52f, cell * 0.40f), CornerRadius(cell * 0.08f))
            }

            SurvivalItemType.RESOURCE_TRAP -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.30f, cy - cell * 0.30f), Size(cell * 0.60f, cell * 0.60f), CornerRadius(cell * 0.14f), style = Stroke(width = cell * 0.08f))
                drawCircle(struct.type.accentColor, cell * 0.14f, Offset(cx, cy))
            }

            SurvivalItemType.DECOR_PLANT -> {
                drawCircle(struct.type.primaryColor, cell * 0.28f, Offset(cx, cy))
                drawCircle(struct.type.accentColor, cell * 0.08f, Offset(cx - cell * 0.09f, cy - cell * 0.06f))
                drawCircle(struct.type.accentColor, cell * 0.08f, Offset(cx + cell * 0.08f, cy + cell * 0.05f))
            }

            SurvivalItemType.FURNITURE_TABLE -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.26f), Size(cell * 0.68f, cell * 0.52f), CornerRadius(cell * 0.12f))
                drawCircle(struct.type.accentColor, cell * 0.12f, Offset(cx, cy))
            }

            SurvivalItemType.ANIMAL_PEN -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.38f, cy - cell * 0.38f), Size(cell * 0.76f, cell * 0.76f), CornerRadius(cell * 0.16f), style = Stroke(width = cell * 0.07f))
                drawCircle(struct.type.accentColor.copy(alpha = 0.7f), cell * 0.18f, Offset(cx, cy))
            }

            else -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.32f, cy - cell * 0.32f), Size(cell * 0.64f, cell * 0.64f), CornerRadius(cell * 0.12f))
            }
        }
    }
}

private fun DrawScope.drawCreature(
    creature: WorldCreature,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float
) {
    val hop = if (creature.restTimer <= 0f) abs(sin(time * 5.2f + creature.x)) * cell * 0.07f else 0f
    val y = cy - hop
    drawCircle(Color.Black.copy(alpha = 0.14f), cell * 0.18f, Offset(cx, cy + cell * 0.14f))

    when (creature.kind) {
        CreatureKind.RABBIT -> {
            drawRoundRect(creature.kind.bodyColor, Offset(cx - cell * 0.12f, y - cell * 0.28f), Size(cell * 0.08f, cell * 0.18f), CornerRadius(cell * 0.04f))
            drawRoundRect(creature.kind.bodyColor, Offset(cx + cell * 0.04f, y - cell * 0.28f), Size(cell * 0.08f, cell * 0.18f), CornerRadius(cell * 0.04f))
            drawCircle(creature.kind.bodyColor, cell * 0.18f, Offset(cx, y))
            drawCircle(creature.kind.accentColor, cell * 0.06f, Offset(cx + cell * 0.06f, y))
        }
        CreatureKind.BUTTERFLY -> {
            val flap = 0.65f + 0.35f * sin(time * 12f + creature.y)
            drawCircle(creature.kind.bodyColor, cell * 0.13f * flap, Offset(cx - cell * 0.11f, y))
            drawCircle(creature.kind.accentColor, cell * 0.13f * flap, Offset(cx + cell * 0.11f, y))
            drawCircle(Color(0xFF332938), cell * 0.05f, Offset(cx, y))
        }
        CreatureKind.FIREFLY, CreatureKind.CRYSTAL_CRITTER -> {
            val pulse = 0.72f + 0.28f * sin(time * 4f + creature.x)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(creature.kind.accentColor.copy(alpha = 0.55f * pulse), Color.Transparent),
                    center = Offset(cx, y),
                    radius = cell * 0.42f
                ),
                radius = cell * 0.42f,
                center = Offset(cx, y)
            )
            drawCircle(creature.kind.bodyColor, cell * 0.14f, Offset(cx, y))
            drawCircle(creature.kind.accentColor, cell * 0.07f, Offset(cx, y))
        }
        else -> {
            drawCircle(creature.kind.bodyColor, cell * 0.18f, Offset(cx, y))
            drawCircle(creature.kind.accentColor, cell * 0.09f, Offset(cx + cell * 0.06f, y - cell * 0.04f))
            drawCircle(Color(0xFF1F242D), cell * 0.03f, Offset(cx + cell * 0.08f, y - cell * 0.06f))
        }
    }

    if (creature.tamed) {
        drawCircle(Color(0xFFFF6B9D), cell * 0.08f, Offset(cx, y - cell * 0.28f))
    }
    if (creature.hasProduce) {
        drawCircle(Color(0xFFFFE066), cell * 0.07f, Offset(cx + cell * 0.18f, y - cell * 0.22f))
    }
}

private fun DrawScope.drawMerchant(
    npc: MerchantNpc,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float
) {
    val bob = sin(time * 2.5f) * cell * 0.04f
    drawCircle(Color.Black.copy(alpha = 0.18f), cell * 0.30f, Offset(cx, cy + cell * 0.22f))
    drawRoundRect(Color(0xFF2B6E57), Offset(cx - cell * 0.26f, cy - cell * 0.22f + bob), Size(cell * 0.52f, cell * 0.52f), CornerRadius(cell * 0.20f))
    drawCircle(Color(0xFFFFD8A8), cell * 0.18f, Offset(cx, cy - cell * 0.18f + bob))
    drawCircle(Color(0xFF3A2942), cell * 0.21f, Offset(cx, cy - cell * 0.24f + bob))
    // Golden Coin Halo Overhead
    drawCircle(Color(0xFFFFD54F), cell * 0.11f, Offset(cx, cy - cell * 0.54f + bob))
    drawCircle(Color(0xFFFFF7C2), cell * 0.05f, Offset(cx - cell * 0.02f, cy - cell * 0.56f + bob))
}

private fun DrawScope.drawSurvivalSnake(
    state: SurvivalRenderState,
    skin: SnakeSkin,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    val segments = state.snakeSegments
    val prev = state.prevSnakeSegments
    if (segments.isEmpty()) return

    val t = state.moveProgress.coerceIn(0f, 1f)
    val camX = state.cameraX
    val camY = state.cameraY
    val n = segments.size

    for (i in n - 1 downTo 0) {
        val cur = segments[i]
        val prv = prev.getOrElse(i) { cur }
        val wx = prv.x + (cur.x - prv.x) * t
        val wy = prv.y + (cur.y - prv.y) * t
        val sx = halfW + (wx - camX) * cell
        val sy = halfH + (wy - camY) * cell

        val ratio = if (n <= 1) 0f else i.toFloat() / (n - 1).toFloat()
        val wave = sin(state.elapsedTime * 4.5f - i * 0.6f) * 0.02f
        val sizeScale = if (i == 0) 0.94f else (0.84f - ratio * 0.22f + wave).coerceIn(0.58f, 0.88f)
        val segPx = cell * sizeScale
        val corner = segPx * if (i == 0) 0.34f else 0.28f

        val segColor = if (i == 0) skin.headColor else lerpColor(skin.bodyStartColor, skin.bodyEndColor, ratio)

        drawRoundRect(
            color = Color.Black.copy(alpha = 0.14f),
            topLeft = Offset(sx - segPx * 0.5f + cell * 0.04f, sy - segPx * 0.5f + cell * 0.07f),
            size = Size(segPx, segPx),
            cornerRadius = CornerRadius(corner)
        )

        if (i == 0) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(skin.glowColor, Color.Transparent),
                    center = Offset(sx, sy),
                    radius = cell * 0.95f
                ),
                radius = cell * 0.95f,
                center = Offset(sx, sy)
            )
        }

        drawRoundRect(
            color = segColor,
            topLeft = Offset(sx - segPx * 0.5f, sy - segPx * 0.5f),
            size = Size(segPx, segPx),
            cornerRadius = CornerRadius(corner)
        )

        // Reverse indicator ring on tail segment
        if (i == n - 1 && state.isReversing) {
            drawCircle(
                color = Color(0xFFFFD54F),
                radius = segPx * 0.32f,
                center = Offset(sx, sy),
                style = Stroke(width = cell * 0.06f)
            )
        }

        if (i == 0) {
            drawHeadEyes(sx, sy, segPx, state.direction, skin.eyeColor)
        }
    }
}

private fun DrawScope.drawHeadEyes(
    cx: Float,
    cy: Float,
    headSize: Float,
    dir: Direction,
    eyeColor: Color
) {
    val forward = headSize * 0.17f
    val spread = headSize * 0.22f
    val eyeR = headSize * 0.115f
    val pupilR = eyeR * 0.42f

    val (e1, e2) = when (dir) {
        Direction.RIGHT -> Offset(cx + forward, cy - spread) to Offset(cx + forward, cy + spread)
        Direction.LEFT -> Offset(cx - forward, cy - spread) to Offset(cx - forward, cy + spread)
        Direction.UP -> Offset(cx - spread, cy - forward) to Offset(cx + spread, cy - forward)
        Direction.DOWN -> Offset(cx - spread, cy + forward) to Offset(cx + spread, cy + forward)
    }

    val lookOffset = Offset(dir.dx * eyeR * 0.25f, dir.dy * eyeR * 0.25f)
    drawCircle(Color.White.copy(alpha = 0.95f), eyeR * 1.25f, e1)
    drawCircle(Color.White.copy(alpha = 0.95f), eyeR * 1.25f, e2)
    drawCircle(eyeColor, eyeR * 0.82f, e1 + lookOffset)
    drawCircle(eyeColor, eyeR * 0.82f, e2 + lookOffset)
    drawCircle(Color.White, pupilR, e1 + lookOffset - Offset(pupilR * 0.4f, pupilR * 0.4f))
    drawCircle(Color.White, pupilR, e2 + lookOffset - Offset(pupilR * 0.4f, pupilR * 0.4f))
}

private fun DrawScope.drawLightingAndWeatherOverlay(
    state: SurvivalRenderState,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    // Weather atmosphere mist / storm tint
    when (state.weather) {
        WeatherType.FOG -> drawRect(Color(0xFFD6E2EA).copy(alpha = 0.18f))
        WeatherType.SANDSTORM -> drawRect(Color(0xFFE5B45C).copy(alpha = 0.20f))
        WeatherType.STORM -> drawRect(Color(0xFF1F2B3E).copy(alpha = 0.18f))
        else -> Unit
    }

    val darknessAlpha = when {
        state.isUnderground -> 0.72f
        else -> state.dayPhase.darknessAlpha
    }
    val overlayColor = if (state.isUnderground) Color(0xFF0A0D16) else state.dayPhase.tintColor

    if (darknessAlpha > 0.01f) {
        drawIntoCanvas { canvas ->
            val bounds = androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)
            canvas.saveLayer(bounds, Paint())
            drawRect(color = overlayColor.copy(alpha = darknessAlpha))

            // Light pool around player head
            val head = state.snakeSegments.firstOrNull()
            if (head != null) {
                val t = state.moveProgress.coerceIn(0f, 1f)
                val prv = state.prevSnakeSegments.firstOrNull() ?: head
                val hx = halfW + ((prv.x + (head.x - prv.x) * t) - state.cameraX) * cell
                val hy = halfH + ((prv.y + (head.y - prv.y) * t) - state.cameraY) * cell
                val playerRadius = cell * (if (state.isUnderground) 5.2f else 5.8f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        center = Offset(hx, hy),
                        radius = playerRadius
                    ),
                    radius = playerRadius,
                    center = Offset(hx, hy),
                    blendMode = BlendMode.DstOut
                )
            }

            // Light pools around placed Torches, Lanterns, Campfires & glowing crystals underground
            for (struct in state.structures) {
                if (struct.type == SurvivalItemType.TORCH ||
                    struct.type == SurvivalItemType.LANTERN ||
                    struct.type == SurvivalItemType.CAMPFIRE
                ) {
                    val lx = halfW + (struct.gx - state.cameraX) * cell
                    val ly = halfH + (struct.gy - state.cameraY) * cell
                    val lightRadius = cell * 5.6f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            center = Offset(lx, ly),
                            radius = lightRadius
                        ),
                        radius = lightRadius,
                        center = Offset(lx, ly),
                        blendMode = BlendMode.DstOut
                    )
                }
            }

            if (state.isUnderground) {
                for (node in state.visibleNodes) {
                    if (node.type == ResourceNodeType.CRYSTAL_CLUSTER ||
                        node.type == ResourceNodeType.GLOW_MUSHROOM_PICK ||
                        node.type == ResourceNodeType.UNDERGROUND_EXIT
                    ) {
                        val lx = halfW + (node.gx - state.cameraX) * cell
                        val ly = halfH + (node.gy - state.cameraY) * cell
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent),
                                center = Offset(lx, ly),
                                radius = cell * 2.8f
                            ),
                            radius = cell * 2.8f,
                            center = Offset(lx, ly),
                            blendMode = BlendMode.DstOut
                        )
                    }
                }
            }

            canvas.restore()
        }
    }

    // Gentle stars in upper night sky margin
    if (!state.isUnderground && state.dayPhase == DayPhase.NIGHT) {
        for (i in 0 until 14) {
            val sx = ((i * 97 + 41) % 100) / 100f * size.width
            val sy = ((i * 53 + 17) % 24) / 100f * size.height
            val twinkle = 0.35f + 0.5f * abs(sin(state.elapsedTime * 1.8f + i))
            drawCircle(Color.White.copy(alpha = twinkle), 2.5f, Offset(sx, sy))
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val clamped = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * clamped,
        green = a.green + (b.green - a.green) * clamped,
        blue = a.blue + (b.blue - a.blue) * clamped,
        alpha = a.alpha + (b.alpha - a.alpha) * clamped
    )
}

package com.example.ui.survival

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.example.model.FloatingParticle
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.ui.components.drawSegmentedCrashShockwave
import com.example.ui.components.drawSmoothSurvivalSnake
import com.example.survival.engine.SurfaceStructureInfo
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.model.ArmorMaterialTier
import com.example.survival.model.CreatureKind
import com.example.survival.model.DayPhase
import com.example.survival.model.DungeonEnemy
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EnemyKind
import com.example.survival.model.MerchantNpc
import com.example.survival.model.PlacedStructure
import com.example.survival.model.RemotePlayerState
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SnakePoint
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalRenderState
import com.example.survival.model.WeatherType
import com.example.survival.model.WorldCreature
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

@Composable
fun SurvivalCanvas(
    renderState: SurvivalRenderState,
    particles: List<FloatingParticle>,
    skin: SnakeSkin,
    getSurfaceTileArgb: (Int, Int) -> Int,
    onTouchMoveInput: (dirX: Float, dirY: Float, allowReverse: Boolean, isTouching: Boolean, touchWorldX: Float?, touchWorldY: Float?) -> Unit,
    modifier: Modifier = Modifier,
    skinStyle: SnakeRenderStyle = SnakeRenderStyle.SEGMENTED,
    getSurfaceStructureInfoAt: (Int, Int) -> SurfaceStructureInfo? = { _, _ -> null },
    controlMode: String = "swipe"
) {
    val latestState by rememberUpdatedState(renderState)
    val latestOnTouch by rememberUpdatedState(onTouchMoveInput)
    val latestControlMode by rememberUpdatedState(controlMode)

    val labelPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            textAlign = AndroidPaint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val labelBgPaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(175, 16, 22, 30)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragOrigin = down.position
                    var lastScreenPos = down.position
                    var lastAngle: Float? = null
                    var lastDirVec: Offset? = null
                    val minSwipePx = 12f
                    val reanchorMaxPx = 105f

                    fun dispatchSwipe(pos: Offset, isInitial: Boolean) {
                        val st = latestState
                        val cell = min(size.width.toFloat(), size.height.toFloat()) / 13.0f
                        if (cell <= 1f) return
                        val head = st.snakePoints.firstOrNull() ?: SnakePoint(0f, 0f)

                        if (latestControlMode == "dpad") {
                            // Tap/drag relative to screen center in dpad mode as backup
                            val wx = st.cameraX + (pos.x - size.width * 0.5f) / cell
                            val wy = st.cameraY + (pos.y - size.height * 0.5f) / cell
                            val dx = wx - head.x
                            val dy = wy - head.y
                            val dist = hypot(dx, dy)
                            if (dist > 0.35f) {
                                latestOnTouch(dx / dist, dy / dist, true, true, wx, wy)
                            }
                            return
                        }

                        // True swipe-anywhere virtual thumbstick anchored at finger down:
                        val sdx = pos.x - dragOrigin.x
                        val sdy = pos.y - dragOrigin.y
                        val sDist = hypot(sdx, sdy)

                        if (sDist < minSwipePx) {
                            // On initial single tap away from head, steer toward tapped world direction once
                            if (isInitial) {
                                val wx = st.cameraX + (pos.x - size.width * 0.5f) / cell
                                val wy = st.cameraY + (pos.y - size.height * 0.5f) / cell
                                val hdx = wx - head.x
                                val hdy = wy - head.y
                                val hDist = hypot(hdx, hdy)
                                if (hDist > 0.85f) {
                                    val ux = hdx / hDist
                                    val uy = hdy / hDist
                                    lastDirVec = Offset(ux, uy)
                                    lastAngle = atan2(uy, ux)
                                    latestOnTouch(ux, uy, false, true, wx, wy)
                                }
                            }
                            return
                        }

                        val ux = sdx / sDist
                        val uy = sdy / sDist
                        val angle = atan2(uy, ux)

                        // Sharp reversal / continuous turn: pull dragOrigin behind finger so instant U-turns never lag
                        val moveX = pos.x - lastScreenPos.x
                        val moveY = pos.y - lastScreenPos.y
                        val moveLen = hypot(moveX, moveY)
                        if (moveLen > 8f && lastDirVec != null) {
                            val dot = (moveX / moveLen) * lastDirVec!!.x + (moveY / moveLen) * lastDirVec!!.y
                            if (dot < -0.45f) {
                                // Finger sharply reversed direction -> re-anchor immediately near finger!
                                dragOrigin = Offset(pos.x - moveX * 0.85f, pos.y - moveY * 0.85f)
                            }
                        }
                        if (sDist > reanchorMaxPx) {
                            dragOrigin = Offset(pos.x - ux * reanchorMaxPx, pos.y - uy * reanchorMaxPx)
                        }

                        val movedPx = hypot(pos.x - lastScreenPos.x, pos.y - lastScreenPos.y)
                        val prevA = lastAngle
                        if (!isInitial && prevA != null && movedPx < 4f) {
                            var diff = abs(angle - prevA)
                            if (diff > PI.toFloat()) diff = (2f * PI.toFloat()) - diff
                            if (diff < 0.04f) return
                        }

                        lastAngle = angle
                        lastDirVec = Offset(ux, uy)
                        lastScreenPos = pos
                        val wx = head.x + ux * 3.2f
                        val wy = head.y + uy * 3.2f
                        latestOnTouch(ux, uy, true, true, wx, wy)
                    }

                    dispatchSwipe(down.position, isInitial = true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.id == down.id }
                        if (active == null || !active.pressed) {
                            break
                        }
                        active.consume()
                        dispatchSwipe(active.position, isInitial = false)
                    }
                    latestOnTouch(0f, 0f, false, false, null, null)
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

        // 1. Ground Tiles
        val dungeonType = renderState.currentDungeonType
        if (renderState.isUnderground && dungeonType != null && renderState.dungeonWidth > 0) {
            drawRect(color = dungeonType.wallColor)
            val dW = renderState.dungeonWidth
            val dH = renderState.dungeonHeight
            val tiles = renderState.dungeonTiles
            for (gy in maxOf(0, minGy)..minOf(dH - 1, maxGy)) {
                val screenY = halfH + (gy - camY) * cellSize - cellSize * 0.5f
                for (gx in maxOf(0, minGx)..minOf(dW - 1, maxGx)) {
                    val screenX = halfW + (gx - camX) * cellSize - cellSize * 0.5f
                    val kind = tiles[gy * dW + gx]
                    drawDungeonTile(kind, dungeonType, gx, gy, screenX, screenY, cellSize, renderState.elapsedTime)
                }
            }
        } else {
            for (gy in minGy..maxGy) {
                val screenY = halfH + (gy - camY) * cellSize - cellSize * 0.5f
                for (gx in minGx..maxGx) {
                    val screenX = halfW + (gx - camX) * cellSize - cellSize * 0.5f
                    drawRect(
                        color = Color(getSurfaceTileArgb(gx, gy)),
                        topLeft = Offset(screenX, screenY),
                        size = Size(cellSize + 0.8f, cellSize + 0.8f)
                    )
                }
            }
        }

        // 1.5. 5x5 Surface Landmarks around special chests/structures
        if (!renderState.isUnderground) {
            val drawnAnchors = HashSet<String>(8)
            for (gy in minGy..maxGy step 2) {
                for (gx in minGx..maxGx step 2) {
                    val info = getSurfaceStructureInfoAt(gx, gy) ?: continue
                    val key = "${info.anchorGx}_${info.anchorGy}"
                    if (drawnAnchors.add(key)) {
                        val ax = halfW + (info.anchorGx - camX) * cellSize
                        val ay = halfH + (info.anchorGy - camY) * cellSize
                        drawSurfaceStructureLandmark(info, ax, ay, cellSize)
                    }
                }
            }
        }

        // 2. Floor / Bridge Structures strictly under entities and furniture
        val structGridMap = HashMap<Long, PlacedStructure>(renderState.structures.size * 2)
        for (struct in renderState.structures) {
            if (!struct.type.isFloorTile) {
                val packed = (struct.gx.toLong() shl 32) or (struct.gy.toLong() and 0xFFFFFFFFL)
                structGridMap[packed] = struct
            } else {
                val sx = halfW + (struct.gx - camX) * cellSize
                val sy = halfH + (struct.gy - camY) * cellSize
                drawFullFloorStructure(struct, sx, sy, cellSize)
            }
        }

        // 2.5 Dungeon Puzzle Layer, Beams & Clues
        if (renderState.isUnderground && dungeonType != null) {
            drawDungeonPuzzleLayer(
                dungeonType = dungeonType,
                width = renderState.dungeonWidth,
                height = renderState.dungeonHeight,
                tiles = renderState.dungeonTiles,
                puzzleElements = renderState.puzzleElements,
                clueNotes = renderState.dungeonClues,
                camX = camX,
                camY = camY,
                halfW = halfW,
                halfH = halfH,
                cell = cellSize,
                time = renderState.elapsedTime
            )
        }

        // 3. Resource Nodes, Architectural Entrances, Chests & Harvest Rings
        val oreRadarActive = renderState.equipmentBonuses.hasOreRadar
        for (node in renderState.visibleNodes) {
            if (node.looted && node.type != ResourceNodeType.STUMP) continue
            val nx = halfW + (node.gx - camX) * cellSize
            val ny = halfH + (node.gy - camY) * cellSize
            if (node.type == ResourceNodeType.UNDERGROUND_ENTRANCE) {
                drawArchitecturalDungeonEntrance(node, nx, ny, cellSize, renderState.elapsedTime)
            } else {
                drawResourceNode(node, nx, ny, cellSize, renderState.elapsedTime, renderState.dayPhase)
            }
            if (oreRadarActive && (node.type == ResourceNodeType.IRON_VEIN || node.type == ResourceNodeType.CRYSTAL_CLUSTER || node.type == ResourceNodeType.OBSIDIAN_NODE || node.type.chestTier != null)) {
                val radarPulse = 0.55f + 0.45f * sin(renderState.elapsedTime * 5f + node.gx)
                drawCircle(
                    color = Color(0xFF4BE6DC).copy(alpha = 0.72f * radarPulse),
                    radius = cellSize * 0.48f,
                    center = Offset(nx, ny),
                    style = Stroke(width = cellSize * 0.06f)
                )
            }
        }

        // 4. Placed Base Structures (Auto-tiling Walls, Swinging Doors, Furniture)
        fun hasWallAt(wx: Int, wy: Int): Boolean {
            val s = structGridMap[(wx.toLong() shl 32) or (wy.toLong() and 0xFFFFFFFFL)] ?: return false
            return s.type.isWallTile || s.type.isDoorTile
        }
        for (struct in renderState.structures) {
            if (struct.type.isFloorTile) continue
            val sx = halfW + (struct.gx - camX) * cellSize
            val sy = halfH + (struct.gy - camY) * cellSize
            when {
                struct.type.isDoorTile -> {
                    val openRatio = renderState.doorOpenStates[struct.id] ?: 0f
                    drawAnimatedDoor(struct, openRatio, sx, sy, cellSize)
                }
                struct.type.isWallTile -> {
                    var mask = 0
                    if (hasWallAt(struct.gx, struct.gy - 1)) mask = mask or 1
                    if (hasWallAt(struct.gx + 1, struct.gy)) mask = mask or 2
                    if (hasWallAt(struct.gx, struct.gy + 1)) mask = mask or 4
                    if (hasWallAt(struct.gx - 1, struct.gy)) mask = mask or 8
                    drawAutoTiledWall(struct, mask, sx, sy, cellSize)
                }
                else -> drawStructure(struct, sx, sy, cellSize, renderState.elapsedTime)
            }
        }

        // 4.5 Loop Harvest Pulse Polygons, Ground Drop Pickups & Boss AoE Telegraphs
        for (loopEff in renderState.loopEffects) {
            drawLoopHarvestEffect(loopEff, halfW, halfH, camX, camY, cellSize)
        }
        for (drop in renderState.worldDrops) {
            if (drop.isUnderground == renderState.isUnderground) {
                drawWorldDropItem(drop, halfW, halfH, camX, camY, cellSize, renderState.elapsedTime)
            }
        }
        for (tele in renderState.bossTelegraphs) {
            drawBossAttackTelegraph(tele, halfW, halfH, camX, camY, cellSize)
        }

        // 5. Building Ghost Preview
        renderState.buildModeItem?.let { item ->
            val px = halfW + (renderState.buildPreviewPos.x - camX) * cellSize
            val py = halfH + (renderState.buildPreviewPos.y - camY) * cellSize
            val tint = if (renderState.buildPreviewValid) Color(0xFF56E39F) else Color(0xFFFF5E6C)
            drawCircle(tint.copy(alpha = 0.28f), cellSize * 0.56f, Offset(px, py))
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

        // 6. Merchants & Surface Creatures
        for (npc in renderState.merchants) {
            val mx = halfW + (npc.gx - camX) * cellSize
            val my = halfH + (npc.gy - camY) * cellSize
            drawMerchant(npc, mx, my, cellSize, renderState.elapsedTime)
        }
        for (creature in renderState.creatures) {
            val cx = halfW + (creature.x - camX) * cellSize
            val cy = halfH + (creature.y - camY) * cellSize
            drawCreature(creature, cx, cy, cellSize, renderState.elapsedTime)
        }

        // 7. Dungeon Enemies, Mini-Bosses & Bosses
        for (enemy in renderState.enemies) {
            val ex = halfW + (enemy.x - camX) * cellSize
            val ey = halfH + (enemy.y - camY) * cellSize
            drawDetailedDungeonEnemy(enemy, ex, ey, cellSize, renderState.elapsedTime, labelPaint)
        }

        // 7.5 Remote LAN Multiplayer Teammates on same layer
        for (rp in renderState.remotePlayers) {
            if (rp.isUnderground != renderState.isUnderground || rp.snakePoints.isEmpty()) continue
            drawRemotePlayerSnake(rp, camX, camY, halfW, halfH, cellSize, labelPaint, labelBgPaint)
        }

        // 8. Local Player Smooth Continuous Survival Snake (with equipped armor trim)
        if (skinStyle == SnakeRenderStyle.SMOOTH_GOOGLE) {
            drawSmoothSurvivalSnake(renderState, skin, halfW, halfH, cellSize)
        } else {
            drawContinuousSnake(renderState, skin, halfW, halfH, cellSize)
        }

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

        // 10. Day/Night, Underground Lighting & Damage Vignette
        drawLightingAndWeatherOverlay(renderState, halfW, halfH, cellSize)
        if (renderState.hurtFlashAlpha > 0.01f) {
            drawRect(Color(0xFFFF384C).copy(alpha = renderState.hurtFlashAlpha * 0.35f))
        }
    }
}

private fun DrawScope.drawDungeonTile(
    kind: DungeonTileKind,
    type: DungeonType,
    gx: Int,
    gy: Int,
    left: Float,
    top: Float,
    cell: Float,
    time: Float
) {
    val checker = ((gx + gy) and 1) == 0
    when (kind) {
        DungeonTileKind.WALL -> {
            drawRect(type.wallColor, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
            drawRoundRect(
                color = type.floorDark.copy(alpha = 0.45f),
                topLeft = Offset(left + cell * 0.08f, top + cell * 0.08f),
                size = Size(cell * 0.84f, cell * 0.42f),
                cornerRadius = CornerRadius(cell * 0.08f)
            )
            if (type == DungeonType.CRYSTAL_LABYRINTH && ((gx * 7 + gy * 13) % 9 == 0)) {
                drawCircle(type.accentColor.copy(alpha = 0.35f), cell * 0.14f, Offset(left + cell * 0.5f, top + cell * 0.35f))
            }
        }
        DungeonTileKind.SECRET_WALL -> {
            drawRect(type.wallColor, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
            drawLine(
                color = type.accentColor.copy(alpha = 0.32f),
                start = Offset(left + cell * 0.2f, top + cell * 0.2f),
                end = Offset(left + cell * 0.8f, top + cell * 0.8f),
                strokeWidth = cell * 0.05f
            )
        }
        DungeonTileKind.HEATED_FLOOR,
        DungeonTileKind.RAIL_FLOOR,
        DungeonTileKind.PUZZLE_GATE,
        DungeonTileKind.TEMP_BRIDGE -> {
            drawExtraDungeonTile(kind, type, gx, gy, left, top, cell, time)
        }
        DungeonTileKind.RUNE_FLOOR -> {
            val base = if (checker) type.floorLight else type.floorDark
            drawRect(base, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
            drawCircle(
                color = type.accentColor.copy(alpha = 0.45f),
                radius = cell * 0.24f,
                center = Offset(left + cell * 0.5f, top + cell * 0.5f),
                style = Stroke(width = cell * 0.05f)
            )
        }
        DungeonTileKind.FLOOR -> {
            val base = if (checker) type.floorLight else type.floorDark
            drawRect(base, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
        }
        DungeonTileKind.VOID -> Unit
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
            radius = cell * (if (node.type == ResourceNodeType.LARGE_TREE) 0.48f else 0.33f),
            center = Offset(cx + cell * 0.04f, cy + cell * 0.08f)
        )
    }

    when (node.type) {
        ResourceNodeType.YOUNG_TREE -> {
            drawRoundRect(node.type.accentColor, Offset(cx - cell * 0.06f, cy + cell * 0.02f), Size(cell * 0.12f, cell * 0.22f), CornerRadius(cell * 0.04f))
            drawCircle(node.type.primaryColor, cell * 0.24f, Offset(cx, cy - cell * 0.12f))
            drawCircle(Color(0xFF9BF0A8), cell * 0.09f, Offset(cx - cell * 0.06f, cy - cell * 0.18f))
        }

        ResourceNodeType.TREE, ResourceNodeType.MAGIC_TREE -> {
            val isMagic = node.type == ResourceNodeType.MAGIC_TREE
            if (isMagic) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFC38CFF).copy(alpha = 0.34f * nightGlowBoost), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = cell * 0.62f
                    ),
                    radius = cell * 0.62f,
                    center = Offset(cx, cy)
                )
            }
            drawRoundRect(node.type.accentColor, Offset(cx - cell * 0.07f, cy + cell * 0.04f), Size(cell * 0.14f, cell * 0.24f), CornerRadius(cell * 0.04f))
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.28f, cy - cell * 0.30f), Size(cell * 0.56f, cell * 0.48f), CornerRadius(cell * 0.22f))
            drawCircle(if (isMagic) Color(0xFFEBD4FF) else Color(0xFF7BC48E), cell * 0.12f, Offset(cx - cell * 0.08f, cy - cell * 0.14f))
        }

        ResourceNodeType.LARGE_TREE -> {
            drawRoundRect(node.type.accentColor, Offset(cx - cell * 0.11f, cy + cell * 0.04f), Size(cell * 0.22f, cell * 0.32f), CornerRadius(cell * 0.06f))
            drawCircle(node.type.primaryColor, cell * 0.42f, Offset(cx, cy - cell * 0.14f))
            drawCircle(Color(0xFF56B373), cell * 0.22f, Offset(cx - cell * 0.12f, cy - cell * 0.22f))
            drawCircle(Color(0xFF439E62), cell * 0.18f, Offset(cx + cell * 0.14f, cy - cell * 0.10f))
        }

        ResourceNodeType.CACTUS_TREE -> {
            val g = node.type.primaryColor
            drawRoundRect(g, Offset(cx - cell * 0.12f, cy - cell * 0.32f), Size(cell * 0.24f, cell * 0.60f), CornerRadius(cell * 0.11f))
            drawRoundRect(g, Offset(cx - cell * 0.26f, cy - cell * 0.15f), Size(cell * 0.16f, cell * 0.10f), CornerRadius(cell * 0.05f))
            drawRoundRect(g, Offset(cx + cell * 0.10f, cy - cell * 0.05f), Size(cell * 0.16f, cell * 0.10f), CornerRadius(cell * 0.05f))
        }

        ResourceNodeType.MUSHROOM_TREE -> {
            drawRoundRect(Color(0xFFFCEEF6), Offset(cx - cell * 0.10f, cy - cell * 0.02f), Size(cell * 0.20f, cell * 0.30f), CornerRadius(cell * 0.07f))
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.32f), Size(cell * 0.68f, cell * 0.36f), CornerRadius(cell * 0.20f))
            drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.05f, Offset(cx - cell * 0.14f, cy - cell * 0.16f))
            drawCircle(Color.White.copy(alpha = 0.80f), cell * 0.045f, Offset(cx + cell * 0.12f, cy - cell * 0.12f))
        }

        ResourceNodeType.STUMP -> {
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.18f, cy - cell * 0.10f), Size(cell * 0.36f, cell * 0.24f), CornerRadius(cell * 0.09f))
            drawCircle(node.type.accentColor, cell * 0.12f, Offset(cx, cy - cell * 0.05f))
        }

        ResourceNodeType.ROCK, ResourceNodeType.IRON_VEIN, ResourceNodeType.COAL_VEIN, ResourceNodeType.OBSIDIAN_NODE -> {
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.30f, cy - cell * 0.24f), Size(cell * 0.60f, cell * 0.50f), CornerRadius(cell * 0.16f))
            drawCircle(node.type.accentColor, cell * 0.10f, Offset(cx - cell * 0.10f, cy - cell * 0.07f))
            drawCircle(node.type.accentColor, cell * 0.07f, Offset(cx + cell * 0.12f, cy + cell * 0.06f))
        }

        ResourceNodeType.MINECART_PROP -> {
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.22f), Size(cell * 0.68f, cell * 0.44f), CornerRadius(cell * 0.10f))
            drawCircle(node.type.accentColor, cell * 0.09f, Offset(cx - cell * 0.12f, cy))
            drawCircle(node.type.accentColor, cell * 0.09f, Offset(cx + cell * 0.12f, cy))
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
            if (node.type == ResourceNodeType.GLOW_MUSHROOM_PICK) {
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
            val appleColor = if (node.subtypeItem == SurvivalItemType.RAINBOW_APPLE) {
                Color.hsv((time * 130f + node.gx * 25f) % 360f, 0.78f, 0.98f)
            } else {
                node.subtypeItem?.primaryColor ?: node.type.primaryColor
            }
            drawCircle(appleColor.copy(alpha = 0.32f), cell * 0.34f, Offset(cx, cy + bob))
            drawCircle(appleColor, cell * 0.22f, Offset(cx, cy + bob))
            drawRoundRect(Color(0xFF66BA7E), Offset(cx + cell * 0.02f, cy - cell * 0.26f + bob), Size(cell * 0.14f, cell * 0.08f), CornerRadius(cell * 0.04f))
        }

        ResourceNodeType.UNDERGROUND_ENTRANCE -> {
            val style = node.entranceStyle
            val primary = style?.primaryColor ?: Color(0xFF262A36)
            val accent = style?.accentColor ?: Color(0xFF45E0D5)
            val pulse = 0.72f + 0.28f * sin(time * 2.5f + node.gx)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.50f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.76f
                ),
                radius = cell * 0.76f,
                center = Offset(cx, cy)
            )
            drawRoundRect(primary, Offset(cx - cell * 0.38f, cy - cell * 0.38f), Size(cell * 0.76f, cell * 0.76f), CornerRadius(cell * 0.22f))
            drawCircle(Color(0xFF141720), cell * 0.24f, Offset(cx, cy))
            drawRoundRect(accent, Offset(cx - cell * 0.40f, cy - cell * 0.40f), Size(cell * 0.80f, cell * 0.80f), CornerRadius(cell * 0.22f), style = Stroke(width = cell * 0.06f))
        }

        ResourceNodeType.UNDERGROUND_EXIT -> {
            drawRoundRect(Color(0xFFB38252), Offset(cx - cell * 0.22f, cy - cell * 0.32f), Size(cell * 0.08f, cell * 0.64f), CornerRadius(cell * 0.03f))
            drawRoundRect(Color(0xFFB38252), Offset(cx + cell * 0.14f, cy - cell * 0.32f), Size(cell * 0.08f, cell * 0.64f), CornerRadius(cell * 0.03f))
            for (r in -1..1) {
                drawRoundRect(Color(0xFFFFE58F), Offset(cx - cell * 0.18f, cy + r * cell * 0.18f), Size(cell * 0.36f, cell * 0.07f), CornerRadius(cell * 0.03f))
            }
        }

        ResourceNodeType.CHEST_LOOT,
        ResourceNodeType.CHEST_WOODEN,
        ResourceNodeType.CHEST_IRON,
        ResourceNodeType.CHEST_GOLDEN,
        ResourceNodeType.CHEST_MAGIC,
        ResourceNodeType.CHEST_ANCIENT -> {
            val tier = node.type.chestTier
            val pColor = tier?.primaryColor ?: node.type.primaryColor
            val aColor = tier?.accentColor ?: node.type.accentColor
            drawCircle(aColor.copy(alpha = 0.28f), cell * 0.44f, Offset(cx, cy))
            drawRoundRect(pColor, Offset(cx - cell * 0.28f, cy - cell * 0.20f), Size(cell * 0.56f, cell * 0.42f), CornerRadius(cell * 0.10f))
            drawRoundRect(aColor, Offset(cx - cell * 0.28f, cy - cell * 0.04f), Size(cell * 0.56f, cell * 0.09f), CornerRadius(cell * 0.02f))
            drawCircle(Color.White, cell * 0.06f, Offset(cx, cy + cell * 0.01f))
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

    // Visual Wrap Preview Ring (amber) as snake coils around a tree/rock
    val radius = cell * 0.54f
    if (node.wrapPreviewRatio >= 0.45f && node.harvestProgress <= 0.01f && node.type.requiresLoop) {
        drawArc(
            color = Color(0xFFFFD54F).copy(alpha = 0.72f),
            startAngle = -90f,
            sweepAngle = 360f * node.wrapPreviewRatio.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = cell * 0.08f, cap = StrokeCap.Round)
        )
    }

    // Active Harvest Completion Ring (green)
    if (node.harvestProgress > 0.01f) {
        drawCircle(Color(0xFF56F29A).copy(alpha = 0.20f), radius, Offset(cx, cy))
        drawCircle(Color.White.copy(alpha = 0.28f), radius, Offset(cx, cy), style = Stroke(width = cell * 0.09f))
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

private fun DrawScope.drawDungeonEnemy(
    enemy: DungeonEnemy,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    labelPaint: AndroidPaint
) {
    val isBoss = enemy.kind.isBoss
    val r = cell * (if (isBoss) 0.52f else 0.30f)
    val bob = sin(time * 4.5f + enemy.x) * cell * 0.04f
    val hurtTint = enemy.hurtFlashSec > 0.02f

    if (enemy.pulseAlpha > 0.02f) {
        drawCircle(
            color = enemy.kind.accentColor.copy(alpha = enemy.pulseAlpha * 0.45f),
            radius = r * (2.1f - enemy.pulseAlpha * 0.4f),
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.08f)
        )
    }

    drawCircle(Color.Black.copy(alpha = 0.24f), r * 0.9f, Offset(cx, cy + r * 0.35f))

    when (enemy.kind) {
        EnemyKind.UNDERGROUND_SLIME -> {
            drawRoundRect(
                if (hurtTint) Color(0xFFFF8F9B) else enemy.kind.primaryColor,
                Offset(cx - r, cy - r * 0.7f + bob),
                Size(r * 2f, r * 1.45f),
                CornerRadius(r * 0.8f)
            )
            drawCircle(enemy.kind.accentColor, r * 0.35f, Offset(cx - r * 0.25f, cy - r * 0.2f + bob))
        }
        EnemyKind.CRYSTAL_GUARD, EnemyKind.BOSS_CRYSTAL_DRAGON -> {
            drawCircle(enemy.kind.accentColor.copy(alpha = 0.28f), r * 1.35f, Offset(cx, cy + bob))
            val diamond = Path().apply {
                moveTo(cx, cy - r * 1.15f + bob)
                lineTo(cx + r, cy + bob)
                lineTo(cx, cy + r * 1.05f + bob)
                lineTo(cx - r, cy + bob)
                close()
            }
            drawPath(diamond, if (hurtTint) Color(0xFFFFD6DF) else enemy.kind.primaryColor)
            drawCircle(Color.White, r * 0.22f, Offset(cx, cy - r * 0.2f + bob))
        }
        else -> {
            drawCircle(if (hurtTint) Color(0xFFFF8FA3) else enemy.kind.primaryColor, r, Offset(cx, cy + bob))
            drawCircle(enemy.kind.accentColor, r * 0.48f, Offset(cx, cy - r * 0.1f + bob))
            drawCircle(Color(0xFFFF4D6D), r * 0.16f, Offset(cx - r * 0.30f, cy - r * 0.15f + bob))
            drawCircle(Color(0xFFFF4D6D), r * 0.16f, Offset(cx + r * 0.30f, cy - r * 0.15f + bob))
        }
    }

    if (hurtTint) {
        drawCircle(Color.White.copy(alpha = (enemy.hurtFlashSec * 2.2f).coerceIn(0f, 0.75f)), r * 1.15f, Offset(cx, cy + bob), style = Stroke(width = cell * 0.08f))
    }

    // Overhead HP Bar
    if (enemy.hp < enemy.maxHp || isBoss) {
        val barW = cell * (if (isBoss) 1.25f else 0.78f)
        val barH = cell * 0.11f
        val barTop = cy - r - cell * 0.22f
        drawRoundRect(Color(0xFF141820).copy(alpha = 0.85f), Offset(cx - barW * 0.5f, barTop), Size(barW, barH), CornerRadius(barH * 0.5f))
        val ratio = (enemy.hp / enemy.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawRoundRect(Color(0xFFFF5E6C), Offset(cx - barW * 0.5f, barTop), Size(barW * ratio, barH), CornerRadius(barH * 0.5f))
    }

    // Floating Damage / Crit text
    val dmgTxt = enemy.lastDamageText
    if (dmgTxt != null && enemy.hurtFlashSec > 0.01f) {
        drawIntoCanvas { canvas ->
            labelPaint.textSize = cell * 0.26f
            labelPaint.color = if (dmgTxt.startsWith("КРИТ")) android.graphics.Color.rgb(255, 224, 92) else android.graphics.Color.WHITE
            canvas.nativeCanvas.drawText(dmgTxt, cx, cy - r - cell * 0.34f, labelPaint)
        }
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
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.46f, cy - cell * 0.46f), Size(cell * 0.92f, cell * 0.92f), CornerRadius(cell * 0.08f))
                drawLine(struct.type.accentColor, Offset(cx - cell * 0.40f, cy - cell * 0.15f), Offset(cx + cell * 0.40f, cy - cell * 0.15f), cell * 0.04f)
                drawLine(struct.type.accentColor, Offset(cx - cell * 0.40f, cy + cell * 0.15f), Offset(cx + cell * 0.40f, cy + cell * 0.15f), cell * 0.04f)
            }
            SurvivalItemType.WOOD_WALL, SurvivalItemType.STONE_WALL -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.42f, cy - cell * 0.42f), Size(cell * 0.84f, cell * 0.84f), CornerRadius(cell * 0.14f))
                drawRoundRect(struct.type.accentColor.copy(alpha = 0.65f), Offset(cx - cell * 0.28f, cy - cell * 0.28f), Size(cell * 0.56f, cell * 0.24f), CornerRadius(cell * 0.08f))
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
                drawCircle(Color.White, cell * 0.06f, Offset(cx, cy + cell * 0.01f))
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
            else -> drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.32f, cy - cell * 0.32f), Size(cell * 0.64f, cell * 0.64f), CornerRadius(cell * 0.12f))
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

    if (creature.tamed) drawCircle(Color(0xFFFF6B9D), cell * 0.08f, Offset(cx, y - cell * 0.28f))
    if (creature.hasProduce) drawCircle(Color(0xFFFFE066), cell * 0.07f, Offset(cx + cell * 0.18f, y - cell * 0.22f))
}

private fun DrawScope.drawMerchant(npc: MerchantNpc, cx: Float, cy: Float, cell: Float, time: Float) {
    val bob = sin(time * 2.5f) * cell * 0.04f
    drawCircle(Color.Black.copy(alpha = 0.18f), cell * 0.30f, Offset(cx, cy + cell * 0.22f))
    drawRoundRect(Color(0xFF2B6E57), Offset(cx - cell * 0.26f, cy - cell * 0.22f + bob), Size(cell * 0.52f, cell * 0.52f), CornerRadius(cell * 0.20f))
    drawCircle(Color(0xFFFFD8A8), cell * 0.18f, Offset(cx, cy - cell * 0.18f + bob))
    drawCircle(Color(0xFF3A2942), cell * 0.21f, Offset(cx, cy - cell * 0.24f + bob))
    drawCircle(Color(0xFFFFD54F), cell * 0.11f, Offset(cx, cy - cell * 0.54f + bob))
    drawCircle(Color(0xFFFFF7C2), cell * 0.05f, Offset(cx - cell * 0.02f, cy - cell * 0.56f + bob))
}

private fun DrawScope.drawRemotePlayerSnake(
    rp: RemotePlayerState,
    camX: Float,
    camY: Float,
    halfW: Float,
    halfH: Float,
    cell: Float,
    labelPaint: AndroidPaint,
    labelBgPaint: AndroidPaint
) {
    val pts = rp.snakePoints
    val baseColor = Color(rp.colorArgb)
    val tailColor = lerpColor(baseColor, Color.Black, 0.28f)
    val n = pts.size
    for (i in n - 1 downTo 0) {
        val p = pts[i]
        val sx = halfW + (p.x - camX) * cell
        val sy = halfH + (p.y - camY) * cell
        val ratio = if (n <= 1) 0f else i.toFloat() / (n - 1).toFloat()
        val sizeScale = if (i == 0) 0.88f else (0.74f - ratio * 0.22f)
        val radius = cell * sizeScale * 0.5f

        drawCircle(lerpColor(baseColor, tailColor, ratio), radius, Offset(sx, sy))
        rp.armorTier?.let { tier ->
            drawCircle(tier.trimColor.copy(alpha = 0.85f), radius, Offset(sx, sy), style = Stroke(width = cell * 0.055f))
        }
        if (i == 0) {
            val deg = (rp.headAngleRad * 180f / PI.toFloat())
            rotate(degrees = deg, pivot = Offset(sx, sy)) {
                val headPx = radius * 2f
                val forward = headPx * 0.18f
                val spread = headPx * 0.22f
                val eyeR = headPx * 0.12f
                drawCircle(Color.White, eyeR * 1.15f, Offset(sx + forward, sy - spread))
                drawCircle(Color.White, eyeR * 1.15f, Offset(sx + forward, sy + spread))
                drawCircle(Color(0xFF141820), eyeR * 0.65f, Offset(sx + forward + eyeR * 0.2f, sy - spread))
                drawCircle(Color(0xFF141820), eyeR * 0.65f, Offset(sx + forward + eyeR * 0.2f, sy + spread))
            }

            // Overhead Player Name Pill
            drawIntoCanvas { canvas ->
                labelPaint.textSize = cell * 0.24f
                labelPaint.color = android.graphics.Color.WHITE
                val textW = labelPaint.measureText(rp.name)
                val padX = cell * 0.16f
                val pillTop = sy - radius - cell * 0.44f
                val pillBot = sy - radius - cell * 0.10f
                canvas.nativeCanvas.drawRoundRect(
                    sx - textW * 0.5f - padX,
                    pillTop,
                    sx + textW * 0.5f + padX,
                    pillBot,
                    cell * 0.14f,
                    cell * 0.14f,
                    labelBgPaint
                )
                canvas.nativeCanvas.drawText(rp.name, sx, pillBot - cell * 0.09f, labelPaint)
            }
        }
    }
}

private fun DrawScope.drawContinuousSnake(
    state: SurvivalRenderState,
    skin: SnakeSkin,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    val pts = state.snakePoints
    if (pts.isEmpty()) return
    val n = pts.size
    val camX = state.cameraX
    val camY = state.cameraY
    val growthActive = state.growthAnimTimer > 0f
    val armorTier: ArmorMaterialTier? = state.equipmentBonuses.dominantArmorTier
    val isHurt = state.hurtFlashAlpha > 0.10f
    var headScreenPos = Offset.Zero

    for (i in n - 1 downTo 0) {
        val p = pts[i]
        val sx = halfW + (p.x - camX) * cell
        val sy = halfH + (p.y - camY) * cell
        if (i == 0) headScreenPos = Offset(sx, sy)

        val ratio = if (n <= 1) 0f else i.toFloat() / (n - 1).toFloat()
        val growthWave = if (growthActive) {
            0.10f * abs(sin(state.growthAnimTimer * 10f - i * 0.5f))
        } else 0f

        var bulgeBoost = 0f
        for (pulse in state.swallowedPulses) {
            val rawT = (state.elapsedTime - pulse.eatenAtTime) / pulse.durationSec
            if (rawT in 0f..1f) {
                val pulseIndex = rawT * (n - 1).coerceAtLeast(1)
                val dist = abs(i - pulseIndex)
                if (dist < 1.6f) {
                    val f = 1f - (dist / 1.6f)
                    bulgeBoost = maxOf(bulgeBoost, 0.24f * f * f)
                }
            }
        }

        val taper = if (i > n - 4 && n > 6) {
            val tailIdx = (n - 1 - i).coerceAtLeast(0)
            0.42f + tailIdx * 0.14f
        } else 1f
        val sizeScale = ((if (i == 0) 0.90f else (0.76f - ratio * 0.18f)) * taper) + growthWave + bulgeBoost
        val radius = cell * sizeScale * 0.5f

        val segColor = when {
            skin.isRainbow -> Color.hsv(((state.elapsedTime * 150f + i * 18f) % 360f), 0.70f, 0.96f)
            i == 0 -> skin.headColor
            skin.bandColors.isNotEmpty() -> skin.bandColors[i % skin.bandColors.size]
            else -> lerpColor(skin.bodyStartColor, skin.bodyEndColor, ratio)
        }

        drawCircle(
            color = Color.Black.copy(alpha = 0.14f),
            radius = radius,
            center = Offset(sx + cell * 0.03f, sy + cell * 0.06f)
        )

        if (i == 0) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(if (growthActive) Color(0xFF70F5A0).copy(alpha = 0.55f) else skin.glowColor, Color.Transparent),
                    center = Offset(sx, sy),
                    radius = cell * 0.92f
                ),
                radius = cell * 0.92f,
                center = Offset(sx, sy)
            )
        }

        drawCircle(
            color = segColor,
            radius = radius,
            center = Offset(sx, sy)
        )

        // Subtle armor outline ring on equipped snake!
        if (armorTier != null) {
            drawCircle(
                color = armorTier.trimColor.copy(alpha = 0.85f),
                radius = radius,
                center = Offset(sx, sy),
                style = Stroke(width = cell * 0.055f)
            )
        }

        if (i == 0) {
            val deg = (state.headAngleRad * 180f / PI.toFloat())
            rotate(degrees = deg, pivot = Offset(sx, sy)) {
                val headPx = radius * 2f
                val forward = headPx * 0.18f
                val spread = headPx * 0.22f
                val eyeR = headPx * 0.12f
                val pupilR = eyeR * 0.45f
                val e1 = Offset(sx + forward, sy - spread)
                val e2 = Offset(sx + forward, sy + spread)
                drawCircle(Color.White, eyeR * 1.2f, e1)
                drawCircle(Color.White, eyeR * 1.2f, e2)
                if (isHurt) {
                    val xr = eyeR * 0.65f
                    val sw = eyeR * 0.34f
                    drawLine(skin.eyeColor, Offset(e1.x - xr, e1.y - xr), Offset(e1.x + xr, e1.y + xr), sw, StrokeCap.Round)
                    drawLine(skin.eyeColor, Offset(e1.x - xr, e1.y + xr), Offset(e1.x + xr, e1.y - xr), sw, StrokeCap.Round)
                    drawLine(skin.eyeColor, Offset(e2.x - xr, e2.y - xr), Offset(e2.x + xr, e2.y + xr), sw, StrokeCap.Round)
                    drawLine(skin.eyeColor, Offset(e2.x - xr, e2.y + xr), Offset(e2.x + xr, e2.y - xr), sw, StrokeCap.Round)
                } else {
                    drawCircle(skin.eyeColor, eyeR * 0.8f, e1 + Offset(eyeR * 0.2f, 0f))
                    drawCircle(skin.eyeColor, eyeR * 0.8f, e2 + Offset(eyeR * 0.2f, 0f))
                    drawCircle(Color.White, pupilR, e1 + Offset(eyeR * 0.35f, -pupilR * 0.3f))
                    drawCircle(Color.White, pupilR, e2 + Offset(eyeR * 0.35f, -pupilR * 0.3f))
                }
            }
        }
    }

    if (isHurt) {
        val impactProgress = (1f - (state.hurtFlashAlpha / 0.65f)).coerceIn(0f, 1f)
        drawSegmentedCrashShockwave(
            center = headScreenPos,
            cell = cell,
            primaryColor = skin.headColor,
            accentColor = skin.bodyEndColor,
            progress = impactProgress
        )
    }
}

private fun DrawScope.drawLightingAndWeatherOverlay(
    state: SurvivalRenderState,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    when (state.weather) {
        WeatherType.FOG -> drawRect(Color(0xFFD6E2EA).copy(alpha = 0.18f))
        WeatherType.SANDSTORM -> drawRect(Color(0xFFE5B45C).copy(alpha = 0.20f))
        WeatherType.STORM -> drawRect(Color(0xFF1F2B3E).copy(alpha = 0.18f))
        else -> Unit
    }

    val darknessAlpha = if (state.isUnderground) 0.68f else state.dayPhase.darknessAlpha
    val overlayColor = if (state.isUnderground) Color(0xFF0A0D16) else state.dayPhase.tintColor

    if (darknessAlpha > 0.01f) {
        val playerLightMult = if (state.equipmentBonuses.hasLightSource) 7.4f else 5.4f

        drawIntoCanvas { canvas ->
            val bounds = androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)
            canvas.saveLayer(bounds, Paint())
            drawRect(color = overlayColor.copy(alpha = darknessAlpha))

            val head = state.snakePoints.firstOrNull()
            if (head != null) {
                val hx = halfW + (head.x - state.cameraX) * cell
                val hy = halfH + (head.y - state.cameraY) * cell
                val playerRadius = cell * playerLightMult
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

            for (struct in state.structures) {
                if (struct.type == SurvivalItemType.TORCH ||
                    struct.type == SurvivalItemType.LANTERN ||
                    struct.type == SurvivalItemType.CAMPFIRE
                ) {
                    val lx = halfW + (struct.gx - state.cameraX) * cell
                    val ly = halfH + (struct.gy - state.cameraY) * cell
                    val r = cell * (if (struct.type == SurvivalItemType.LANTERN) 6.4f else 5.4f)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.Black, Color.Transparent), Offset(lx, ly), r),
                        radius = r,
                        center = Offset(lx, ly),
                        blendMode = BlendMode.DstOut
                    )
                }
            }

            if (state.isUnderground) {
                for (node in state.visibleNodes) {
                    if (node.type == ResourceNodeType.CRYSTAL_CLUSTER ||
                        node.type == ResourceNodeType.GLOW_MUSHROOM_PICK ||
                        node.type == ResourceNodeType.UNDERGROUND_EXIT ||
                        node.type.chestTier != null
                    ) {
                        val lx = halfW + (node.gx - state.cameraX) * cell
                        val ly = halfH + (node.gy - state.cameraY) * cell
                        drawCircle(
                            brush = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent), Offset(lx, ly), cell * 2.9f),
                            radius = cell * 2.9f,
                            center = Offset(lx, ly),
                            blendMode = BlendMode.DstOut
                        )
                    }
                }
            }

            canvas.restore()
        }
    }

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

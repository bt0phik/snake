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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.model.BiomeType
import com.example.model.FloatingParticle
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.ui.components.drawPrismRainbowApple
import com.example.ui.components.drawRoyalGoldenApple
import com.example.ui.components.drawSegmentedCrashShockwave
import com.example.ui.components.drawSmoothSurvivalSnake
import com.example.survival.engine.SurfaceStructureInfo
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.model.ArmorMaterialTier
import com.example.survival.model.CabinFurnitureKind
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
    getSurfaceBiomeAt: (Int, Int) -> BiomeType = { _, _ -> BiomeType.GREEN_PLAINS },
    controlMode: String = "swipe",
    onWorldTap: (Float, Float) -> Unit = { _, _ -> }
) {
    val latestState by rememberUpdatedState(renderState)
    val latestOnTouch by rememberUpdatedState(onTouchMoveInput)
    val latestOnWorldTap by rememberUpdatedState(onWorldTap)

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
                val tapSlopPx = 14.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTimeMs = down.uptimeMillis
                    var maxTravelPx = 0f
                    var lastTimeMs = downTimeMs
                    var lastPos = downPos

                    fun steerTowardScreenPos(pos: Offset) {
                        val st = latestState
                        val cell = min(size.width.toFloat(), size.height.toFloat()) / 13.0f
                        if (cell <= 1f) return
                        val head = st.snakePoints.firstOrNull() ?: SnakePoint(0f, 0f)
                        val wx = st.cameraX + (pos.x - size.width * 0.5f) / cell
                        val wy = st.cameraY + (pos.y - size.height * 0.5f) / cell
                        val dx = wx - head.x
                        val dy = wy - head.y
                        val dist = hypot(dx, dy)
                        if (dist > 0.22f) {
                            latestOnTouch(dx / dist, dy / dist, true, true, wx, wy)
                        }
                    }

                    steerTowardScreenPos(downPos)
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.id == down.id }
                        if (active == null) break
                        lastPos = active.position
                        lastTimeMs = active.uptimeMillis
                        val travel = hypot(lastPos.x - downPos.x, lastPos.y - downPos.y)
                        if (travel > maxTravelPx) maxTravelPx = travel
                        if (!active.pressed) {
                            break
                        }
                        active.consume()
                        steerTowardScreenPos(active.position)
                    }
                    latestOnTouch(0f, 0f, false, false, null, null)

                    if (maxTravelPx <= tapSlopPx && (lastTimeMs - downTimeMs) <= 260L) {
                        val st = latestState
                        val cell = min(size.width.toFloat(), size.height.toFloat()) / 13.0f
                        if (cell > 1f) {
                            val tapWx = st.cameraX + (lastPos.x - size.width * 0.5f) / cell
                            val tapWy = st.cameraY + (lastPos.y - size.height * 0.5f) / cell
                            latestOnWorldTap(tapWx, tapWy)
                        }
                    }
                }
            }
    ) {
        val cellSize = min(size.width, size.height) / 13.0f
        val halfW = size.width * 0.5f
        val halfH = size.height * 0.5f
        val shakeAmp = renderState.screenShakeMagnitude.coerceIn(0f, 0.7f)
        val shakeX = if (shakeAmp > 0.005f) sin(renderState.elapsedTime * 61f) * shakeAmp else 0f
        val shakeY = if (shakeAmp > 0.005f) cos(renderState.elapsedTime * 79f) * shakeAmp else 0f
        val camX = renderState.cameraX + shakeX
        val camY = renderState.cameraY + shakeY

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
                    val tileBiome = getSurfaceBiomeAt(gx, gy)
                    drawRect(
                        color = Color(getSurfaceTileArgb(gx, gy)),
                        topLeft = Offset(screenX, screenY),
                        size = Size(cellSize + 0.8f, cellSize + 0.8f)
                    )
                    when (tileBiome) {
                        BiomeType.TOXIC_SWAMPS -> drawSwampWaterAndFlora(gx, gy, screenX, screenY, cellSize, renderState.elapsedTime)
                        BiomeType.BAMBOO_GROVE -> drawBambooGroundFlora(gx, gy, screenX, screenY, cellSize, renderState.elapsedTime)
                        BiomeType.SULFUR_SPRINGS -> drawSulfurGroundPools(gx, gy, screenX, screenY, cellSize, renderState.elapsedTime)
                        else -> Unit
                    }
                }
            }
        }

        // 1.5. Enclosed Surface Cabins & Walk-In Dungeons (Floors, Furniture, Solid Walls, Threshold)
        if (!renderState.isUnderground) {
            for (cabin in renderState.visibleCabins) {
                drawEnclosedCabinInterior(cabin, halfW, halfH, camX, camY, cellSize, renderState.elapsedTime)
            }
            for (dun in renderState.visibleDungeons) {
                val doorOpen = renderState.dungeonDoorOpenStates[dun.id] ?: 0f
                drawWalkInDungeonInterior(
                    dungeon = dun,
                    doorOpenRatio = doorOpen,
                    halfW = halfW,
                    halfH = halfH,
                    camX = camX,
                    camY = camY,
                    cell = cellSize,
                    time = renderState.elapsedTime,
                    fountainUsed = dun.id in renderState.usedWalkInFountainIds,
                    bossDefeated = dun.id in renderState.defeatedWalkInBossIds,
                    activatedMechanismIds = renderState.activatedWalkInMechanismIds,
                    gateOpen = dun.id in renderState.openedWalkInGateDungeonIds,
                    quenched = dun.id in renderState.quenchedWalkInDungeonIds,
                    labelPaint = labelPaint
                )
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

        // 2.2 Glowing Meteorite Impact Craters & Ground Shadows
        if (!renderState.isUnderground) {
            for (impact in renderState.meteorImpacts) {
                val t = (1f - (impact.remainingSec / impact.maxSec.coerceAtLeast(0.01f))).coerceIn(0f, 1f)
                val fade = (impact.remainingSec / impact.maxSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val ix = halfW + (impact.cx - camX) * cellSize
                val iy = halfH + (impact.cy - camY) * cellSize
                val craterR = cellSize * (impact.sizeTiles * 0.65f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF7A26).copy(alpha = 0.55f * fade),
                            Color(0xFF3A1A10).copy(alpha = 0.42f * fade),
                            Color.Transparent
                        ),
                        center = Offset(ix, iy),
                        radius = craterR * 1.4f
                    ),
                    radius = craterR * 1.4f,
                    center = Offset(ix, iy)
                )
                if (t < 0.7f) {
                    val waveT = (t / 0.7f).coerceIn(0f, 1f)
                    val waveR = cellSize * (impact.sizeTiles * 0.45f + waveT * (2.6f + impact.sizeTiles * 0.85f))
                    drawCircle(
                        color = Color(0xFFFFA53B).copy(alpha = 0.85f * (1f - waveT)),
                        radius = waveR,
                        center = Offset(ix, iy),
                        style = Stroke(width = cellSize * (0.18f * (1f - waveT) + 0.04f))
                    )
                }
            }
            for (meteor in renderState.fallingMeteorites) {
                val p = (meteor.elapsedSec / meteor.durationSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val tx = halfW + (meteor.targetGx + (meteor.sizeTiles - 1) * 0.5f - camX) * cellSize
                val ty = halfH + (meteor.targetGy + (meteor.sizeTiles - 1) * 0.5f - camY) * cellSize
                val targetR = cellSize * (meteor.sizeTiles * 0.55f)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.18f + 0.35f * p),
                    radius = targetR * (0.4f + 0.6f * p),
                    center = Offset(tx, ty)
                )
                drawCircle(
                    color = Color(0xFFFF722E).copy(alpha = 0.35f + 0.55f * p),
                    radius = targetR * (1.25f - 0.35f * p),
                    center = Offset(tx, ty),
                    style = Stroke(width = cellSize * 0.08f)
                )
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

        // 2.6 Persistent Meteorite Craters drawn underneath furniture, drops, items, and entities
        if (!renderState.isUnderground) {
            for (node in renderState.visibleNodes) {
                if (node.type != ResourceNodeType.METEOR_CRATER || node.looted) continue
                val nx = halfW + (node.centerX() - camX) * cellSize
                val ny = halfH + (node.centerY() - camY) * cellSize
                val biome = getSurfaceBiomeAt(node.gx, node.gy)
                drawResourceNode(node, biome, nx, ny, cellSize, renderState.elapsedTime, renderState.dayPhase)
            }
        }

        // 3. Resource Nodes, Architectural Entrances, Evolution Shrines, Chests & Harvest Rings
        val oreRadarActive = renderState.equipmentBonuses.hasOreRadar
        for (node in renderState.visibleNodes) {
            if (node.type == ResourceNodeType.METEOR_CRATER) continue
            if (node.looted && node.type != ResourceNodeType.STUMP) continue
            val nx = halfW + (node.centerX() - camX) * cellSize
            val ny = halfH + (node.centerY() - camY) * cellSize
            when (node.type) {
                ResourceNodeType.UNDERGROUND_ENTRANCE -> Unit
                ResourceNodeType.EVOLUTION_SHRINE -> {
                    drawEvolutionShrineNode(
                        node = node,
                        cx = nx,
                        cy = ny,
                        cell = cellSize,
                        time = renderState.elapsedTime,
                        isCompleted = node.id in renderState.completedTrialShrineIds
                    )
                }
                else -> {
                    val biome = if (renderState.isUnderground) BiomeType.DARK_WASTES else getSurfaceBiomeAt(node.gx, node.gy)
                    drawResourceNode(node, biome, nx, ny, cellSize, renderState.elapsedTime, renderState.dayPhase)
                }
            }
            if (oreRadarActive && (node.type == ResourceNodeType.IRON_VEIN || node.type == ResourceNodeType.CRYSTAL_CLUSTER || node.type == ResourceNodeType.OBSIDIAN_NODE || node.type == ResourceNodeType.BASALT_VEIN || node.type == ResourceNodeType.METEORITE || node.type.chestTier != null || node.type == ResourceNodeType.EVOLUTION_SHRINE)) {
                val radarPulse = 0.55f + 0.45f * sin(renderState.elapsedTime * 5f + node.gx)
                val maxDim = maxOf(node.effectiveW, node.effectiveH)
                val radarRadius = cellSize * (0.48f + (maxDim - 1) * 0.42f)
                drawCircle(
                    color = (if (node.type == ResourceNodeType.EVOLUTION_SHRINE) Color(0xFFD5A6FF) else Color(0xFF4BE6DC)).copy(alpha = 0.72f * radarPulse),
                    radius = radarRadius,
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
                else -> drawStructure(
                    struct = struct,
                    cx = sx,
                    cy = sy,
                    cell = cellSize,
                    time = renderState.elapsedTime,
                    isBurning = struct.id in renderState.burningFurnaceIds
                )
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
        for (beam in renderState.activeBossBeams) {
            if (beam.points.size < 2) continue
            val fade = (beam.remainingSec / beam.maxSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            val beamColor = Color(beam.colorArgb)
            val beamPath = Path().apply {
                for (pi in beam.points.indices) {
                    val sx = halfW + (beam.points[pi].first - camX) * cellSize
                    val sy = halfH + (beam.points[pi].second - camY) * cellSize
                    if (pi == 0) {
                        moveTo(sx, sy)
                    } else if (beam.isBolt) {
                        val prevX = halfW + (beam.points[pi - 1].first - camX) * cellSize
                        val prevY = halfH + (beam.points[pi - 1].second - camY) * cellSize
                        val mx = (prevX + sx) * 0.5f
                        val my = (prevY + sy) * 0.5f
                        val jitter = cellSize * 0.42f * (if ((pi and 1) == 0) 1f else -1f)
                        lineTo(mx + jitter * 0.6f, my - jitter * 0.3f)
                        lineTo(sx, sy)
                    } else {
                        lineTo(sx, sy)
                    }
                }
            }
            drawPath(
                path = beamPath,
                color = beamColor.copy(alpha = 0.45f * fade),
                style = Stroke(width = cellSize * (if (beam.isBolt) 0.52f else 0.38f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = beamPath,
                color = beamColor.copy(alpha = 0.92f * fade),
                style = Stroke(width = cellSize * (if (beam.isBolt) 0.24f else 0.18f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = beamPath,
                color = Color.White.copy(alpha = 0.95f * fade),
                style = Stroke(width = cellSize * (if (beam.isBolt) 0.09f else 0.07f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val endPt = beam.points.last()
            val ex = halfW + (endPt.first - camX) * cellSize
            val ey = halfH + (endPt.second - camY) * cellSize
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.92f * fade), beamColor.copy(alpha = 0.50f * fade), Color.Transparent),
                    center = Offset(ex, ey),
                    radius = cellSize * 1.45f
                ),
                radius = cellSize * 1.45f,
                center = Offset(ex, ey)
            )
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

        // 9.1 Teleport Portals & Falling Meteorite Trails
        for (tp in renderState.teleportEffects) {
            val fade = (tp.remainingSec / tp.maxSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            val progress = 1f - fade
            val tpx = halfW + (tp.x - camX) * cellSize
            val tpy = halfH + (tp.y - camY) * cellSize
            val ringR = if (tp.isArrival) cellSize * (1.35f * (1f - progress * 0.65f)) else cellSize * (0.45f + progress * 1.15f)
            val baseCol = Color(tp.colorArgb)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF9DF8FF).copy(alpha = 0.52f * fade), baseCol.copy(alpha = 0.28f * fade), Color.Transparent),
                    center = Offset(tpx, tpy),
                    radius = ringR * 1.45f
                ),
                radius = ringR * 1.45f,
                center = Offset(tpx, tpy)
            )
            drawCircle(
                color = Color(0xFF8EF4FF).copy(alpha = 0.90f * fade),
                radius = ringR,
                center = Offset(tpx, tpy),
                style = Stroke(width = cellSize * 0.10f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f * fade),
                radius = ringR * 0.58f,
                center = Offset(tpx, tpy),
                style = Stroke(width = cellSize * 0.06f)
            )
        }
        if (!renderState.isUnderground) {
            for (meteor in renderState.fallingMeteorites) {
                val p = (meteor.elapsedSec / meteor.durationSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val easeP = p * p
                val endX = meteor.targetGx + (meteor.sizeTiles - 1) * 0.5f
                val endY = meteor.targetGy + (meteor.sizeTiles - 1) * 0.5f
                val curWx = meteor.startX + (endX - meteor.startX) * easeP
                val curWy = meteor.startY + (endY - meteor.startY) * easeP
                val mx = halfW + (curWx - camX) * cellSize
                val my = halfH + (curWy - camY) * cellSize
                val tailDx = (meteor.startX - endX) * cellSize * 0.16f
                val tailDy = (meteor.startY - endY) * cellSize * 0.16f
                val r = cellSize * (0.34f + meteor.sizeTiles * 0.14f)
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFFB74D).copy(alpha = 0.92f), Color(0xFFFF5722).copy(alpha = 0.45f), Color.Transparent),
                        start = Offset(mx, my),
                        end = Offset(mx + tailDx, my + tailDy)
                    ),
                    start = Offset(mx, my),
                    end = Offset(mx + tailDx, my + tailDy),
                    strokeWidth = r * 1.35f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF2B2), Color(0xFFFF7A26), Color.Transparent),
                        center = Offset(mx, my),
                        radius = r * 1.9f
                    ),
                    radius = r * 1.9f,
                    center = Offset(mx, my)
                )
                drawCircle(Color(0xFF5A3E36), r * 0.85f, Offset(mx, my))
                drawCircle(Color(0xFFFFB74D), r * 0.45f, Offset(mx + r * 0.15f, my + r * 0.15f))
            }
        }

        // 9.5 Cutaway Roofs for Surface Cabins & Monumental Biome Dungeons (solid outside, fades upon entry)
        if (!renderState.isUnderground) {
            val headPt = renderState.snakePoints.firstOrNull()
            for (cabin in renderState.visibleCabins) {
                drawEnclosedCabinRoof(cabin, headPt, halfW, halfH, camX, camY, cellSize, renderState.elapsedTime)
            }
            for (dun in renderState.visibleDungeons) {
                drawWalkInDungeonRoof(dun, headPt, halfW, halfH, camX, camY, cellSize, renderState.elapsedTime)
            }
        }

        // 10. Day/Night, Underground Lighting, Weather Effects, World Lightning & Damage Vignette
        drawLightingAndWeatherOverlay(renderState, camX, camY, halfW, halfH, cellSize)
        if (!renderState.isUnderground) {
            for (bolt in renderState.lightningBolts) {
                val fade = (bolt.remainingSec / bolt.maxSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val bx = halfW + (bolt.gx - camX) * cellSize
                val by = halfH + (bolt.gy - camY) * cellSize
                val topY = by - cellSize * 12f
                val s = bolt.seed and 0x7FFFFFFF
                val zig1X = bx + ((s % 5) - 2) * cellSize * 0.48f
                val zig2X = bx + (((s / 7) % 5) - 2) * cellSize * 0.44f
                val zig3X = bx + (((s / 13) % 5) - 2) * cellSize * 0.32f
                val boltPath = Path().apply {
                    moveTo(bx + ((s % 3) - 1) * cellSize * 0.5f, topY)
                    lineTo(zig1X, by - cellSize * 8.1f)
                    lineTo(zig2X, by - cellSize * 4.7f)
                    lineTo(zig3X, by - cellSize * 1.9f)
                    lineTo(bx, by)
                }
                // World-anchored atmospheric illumination & strike scorch ring (does not stick to screen)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFDFF7FF).copy(alpha = 0.62f * fade),
                            Color(0xFF66D1FF).copy(alpha = 0.24f * fade),
                            Color.Transparent
                        ),
                        center = Offset(bx, by),
                        radius = cellSize * 6.5f
                    ),
                    radius = cellSize * 6.5f,
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = Color(0xFFB3F0FF).copy(alpha = 0.70f * fade),
                    radius = cellSize * (0.45f + (1f - fade) * 1.45f),
                    center = Offset(bx, by),
                    style = Stroke(width = cellSize * 0.08f)
                )
                drawPath(
                    boltPath,
                    Color(0xFF7BE2FF).copy(alpha = 0.58f * fade),
                    style = Stroke(width = cellSize * 0.24f, cap = StrokeCap.Round)
                )
                drawPath(
                    boltPath,
                    Color.White.copy(alpha = 0.96f * fade),
                    style = Stroke(width = cellSize * 0.10f, cap = StrokeCap.Round)
                )
                // Secondary world-anchored fork branches
                drawLine(
                    color = Color(0xFFCCFAFF).copy(alpha = 0.8f * fade),
                    start = Offset(zig2X, by - cellSize * 4.7f),
                    end = Offset(zig2X + (if ((s and 1) == 0) 1 else -1) * cellSize * 1.25f, by - cellSize * 2.6f),
                    strokeWidth = cellSize * 0.07f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFB2F0FF).copy(alpha = 0.65f * fade),
                    start = Offset(zig1X, by - cellSize * 8.1f),
                    end = Offset(zig1X + (if ((s and 2) == 0) -1 else 1) * cellSize * 1.05f, by - cellSize * 6.2f),
                    strokeWidth = cellSize * 0.055f,
                    cap = StrokeCap.Round
                )
            }
        }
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
    biome: BiomeType,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    dayPhase: DayPhase
) {
    val effW = node.effectiveW.toFloat()
    val effH = node.effectiveH.toFloat()
    val sizeMul = maxOf(effW, effH)
    val avgMul = (effW + effH) * 0.5f
    val nightGlowBoost = if (dayPhase == DayPhase.NIGHT || dayPhase == DayPhase.EVENING) 1.35f else 1f
    if (node.type.blocksMovement) {
        drawOval(
            color = Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(cx - cell * 0.36f * effW + cell * 0.04f, cy - cell * 0.32f * effH + cell * 0.08f),
            size = Size(cell * 0.72f * effW, cell * 0.64f * effH)
        )
    }

    val h = abs(node.gx * 73856093 xor node.gy * 19349663)
    val rotDeg = ((h % 9) - 4) * 9f
    val scaleVar = 0.88f + (h % 29) * 0.008f
    val flipX = if ((h and 1) == 0) 1f else -1f

    when (node.type) {
        ResourceNodeType.YOUNG_TREE,
        ResourceNodeType.TREE,
        ResourceNodeType.LARGE_TREE,
        ResourceNodeType.MAGIC_TREE,
        ResourceNodeType.HONEY_TREE,
        ResourceNodeType.SAKURA_TREE,
        ResourceNodeType.AUTUMN_TREE,
        ResourceNodeType.FROST_PINE,
        ResourceNodeType.DARK_TREE -> {
            drawBiomeStylizedTree(node, biome, cx, cy, cell, time, nightGlowBoost)
        }

        ResourceNodeType.CACTUS_TREE -> {
            val g = node.type.primaryColor
            val gDark = lerpColor(g, Color.Black, 0.22f)
            val gHi = lerpColor(g, Color.White, 0.20f)
            val s = (0.92f + (h % 5) * 0.04f) * (1f + (avgMul - 1f) * 0.48f)
            if (effW >= 1.8f || effH >= 1.8f) {
                // Multi-saguaro desert cactus grove spanning the full footprint
                val offsets = listOf(
                    Triple(-0.24f * effW, 0.08f * effH, 0.72f),
                    Triple(0.24f * effW, 0.04f * effH, 0.78f)
                )
                for ((ox, oy, ls) in offsets) {
                    val sx = cx + cell * ox
                    val sy = cy + cell * oy
                    val w = cell * 0.20f * s * ls
                    val ch = cell * 0.54f * s * ls
                    drawRoundRect(gDark, Offset(sx - w * 0.5f, sy - ch * 0.62f), Size(w, ch), CornerRadius(w * 0.48f))
                    drawRoundRect(g, Offset(sx - w * 0.40f, sy - ch * 0.58f), Size(w * 0.72f, ch * 0.90f), CornerRadius(w * 0.4f))
                    drawRoundRect(g, Offset(sx - w * 1.15f, sy - ch * 0.26f), Size(w * 0.85f, w * 0.52f), CornerRadius(w * 0.24f))
                }
            }
            val trunkW = cell * 0.26f * s
            val trunkH = cell * 0.64f * s
            drawRoundRect(gDark, Offset(cx - trunkW * 0.5f, cy - trunkH * 0.56f), Size(trunkW, trunkH), CornerRadius(trunkW * 0.48f))
            drawRoundRect(g, Offset(cx - trunkW * 0.40f, cy - trunkH * 0.52f), Size(trunkW * 0.75f, trunkH * 0.90f), CornerRadius(trunkW * 0.4f))
            drawRoundRect(gHi.copy(alpha = 0.45f), Offset(cx - trunkW * 0.22f, cy - trunkH * 0.45f), Size(trunkW * 0.22f, trunkH * 0.74f), CornerRadius(trunkW * 0.12f))
            if (flipX > 0f) {
                drawRoundRect(g, Offset(cx - trunkW * 1.25f, cy - trunkH * 0.24f), Size(trunkW * 0.82f, trunkW * 0.46f), CornerRadius(trunkW * 0.22f))
                drawRoundRect(g, Offset(cx - trunkW * 1.25f, cy - trunkH * 0.52f), Size(trunkW * 0.46f, trunkH * 0.34f), CornerRadius(trunkW * 0.22f))
                drawRoundRect(g, Offset(cx + trunkW * 0.42f, cy - trunkH * 0.08f), Size(trunkW * 0.76f, trunkW * 0.46f), CornerRadius(trunkW * 0.22f))
                drawRoundRect(g, Offset(cx + trunkW * 0.72f, cy - trunkH * 0.38f), Size(trunkW * 0.46f, trunkH * 0.36f), CornerRadius(trunkW * 0.22f))
            } else {
                drawRoundRect(g, Offset(cx + trunkW * 0.42f, cy - trunkH * 0.26f), Size(trunkW * 0.82f, trunkW * 0.46f), CornerRadius(trunkW * 0.22f))
                drawRoundRect(g, Offset(cx + trunkW * 0.78f, cy - trunkH * 0.54f), Size(trunkW * 0.46f, trunkH * 0.34f), CornerRadius(trunkW * 0.22f))
                drawRoundRect(g, Offset(cx - trunkW * 1.18f, cy - trunkH * 0.06f), Size(trunkW * 0.76f, trunkW * 0.46f), CornerRadius(trunkW * 0.22f))
                drawRoundRect(g, Offset(cx - trunkW * 1.18f, cy - trunkH * 0.36f), Size(trunkW * 0.46f, trunkH * 0.36f), CornerRadius(trunkW * 0.22f))
            }
            if (h % 3 == 0 || effW >= 2f) {
                drawCircle(Color(0xFFFF7AA8), cell * 0.065f * avgMul.coerceAtMost(1.6f), Offset(cx, cy - trunkH * 0.58f))
            }
        }

        ResourceNodeType.MUSHROOM_TREE -> {
            val ms = scaleVar * (1f + (avgMul - 1f) * 0.56f)
            val capCol = node.type.primaryColor
            val capShade = lerpColor(capCol, Color.Black, 0.20f)
            val capHi = lerpColor(capCol, Color.White, 0.22f)
            if (effW >= 1.8f || effH >= 1.8f) {
                // Cluster of satellite toadstools around the giant central mushroom
                val sats = listOf(
                    Triple(-0.26f * effW, 0.14f * effH, 0.56f),
                    Triple(0.27f * effW, 0.12f * effH, 0.62f)
                )
                for ((ox, oy, ss) in sats) {
                    val mx = cx + cell * ox
                    val my = cy + cell * oy
                    drawRoundRect(Color(0xFFF6E4F0), Offset(mx - cell * 0.07f * ms * ss, my - cell * 0.02f), Size(cell * 0.14f * ms * ss, cell * 0.24f * ms * ss), CornerRadius(cell * 0.06f))
                    drawOval(capShade, Offset(mx - cell * 0.28f * ms * ss, my - cell * 0.26f * ms * ss), Size(cell * 0.56f * ms * ss, cell * 0.30f * ms * ss))
                    drawCircle(Color.White.copy(alpha = 0.80f), cell * 0.04f * ms * ss, Offset(mx - cell * 0.10f * ms * ss, my - cell * 0.14f * ms * ss))
                }
            }
            val stemW = cell * 0.22f * ms
            val stemH = cell * 0.34f * ms
            drawRoundRect(Color(0xFFFCEEF6), Offset(cx - stemW * 0.5f, cy - cell * 0.04f * ms), Size(stemW, stemH), CornerRadius(stemW * 0.35f))
            val capW = cell * 0.72f * ms
            val capH = cell * 0.40f * ms
            drawOval(capShade, Offset(cx - capW * 0.5f, cy - capH * 0.78f), Size(capW, capH))
            drawOval(capCol, Offset(cx - capW * 0.48f, cy - capH * 0.82f), Size(capW * 0.96f, capH * 0.90f))
            drawOval(capHi.copy(alpha = 0.45f), Offset(cx - capW * 0.34f, cy - capH * 0.74f), Size(capW * 0.52f, capH * 0.38f))
            drawCircle(Color.White.copy(alpha = 0.88f), cell * 0.058f * ms, Offset(cx - capW * 0.22f * flipX, cy - capH * 0.40f))
            drawCircle(Color.White.copy(alpha = 0.82f), cell * 0.048f * ms, Offset(cx + capW * 0.18f * flipX, cy - capH * 0.30f))
            drawCircle(Color.White.copy(alpha = 0.78f), cell * 0.040f * ms, Offset(cx + capW * 0.04f, cy - capH * 0.58f))
        }

        ResourceNodeType.CORAL_CLUSTER -> {
            val reefPalette = listOf(Color(0xFFFF6D8A), Color(0xFF42D9C8), Color(0xFFFFA55C), Color(0xFFFF7AA8))
            val branchCount = if (effW >= 2f || effH >= 2f) 5 else 3
            val spanX = cell * 0.36f * effW
            val spanY = cell * 0.32f * effH
            drawOval(Color(0xFF285C6E).copy(alpha = 0.36f), Offset(cx - spanX * 1.15f, cy - spanY * 0.45f), Size(spanX * 2.3f, spanY * 1.3f))
            for (k in 0 until branchCount) {
                val frac = if (branchCount == 1) 0f else (k.toFloat() / (branchCount - 1) - 0.5f)
                val bx = cx + frac * spanX * 1.35f
                val by = cy + (((h + k * 7) % 5) - 2) * cell * 0.06f
                val col = reefPalette[(h + k) % reefPalette.size]
                val bh = cell * (0.38f + avgMul * 0.14f) * scaleVar
                val bw = cell * (0.14f + avgMul * 0.03f)
                drawRoundRect(col, Offset(bx - bw * 0.5f, by - bh * 0.65f), Size(bw, bh), CornerRadius(bw * 0.5f))
                drawCircle(lerpColor(col, Color.White, 0.35f), bw * 0.55f, Offset(bx, by - bh * 0.65f))
                if (k % 2 == 0) {
                    drawRoundRect(col, Offset(bx + bw * 0.25f, by - bh * 0.38f), Size(bw * 1.25f, bw * 0.72f), CornerRadius(bw * 0.35f))
                }
            }
        }

        ResourceNodeType.STUMP -> {
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.18f, cy - cell * 0.10f), Size(cell * 0.36f, cell * 0.24f), CornerRadius(cell * 0.09f))
            drawCircle(node.type.accentColor, cell * 0.12f, Offset(cx, cy - cell * 0.05f))
        }

        ResourceNodeType.IRON_VEIN -> {
            // Distinct dark beveled metallic slate outcrop with bright warm copper-rust ore veins
            val rw = cell * (0.64f * effW)
            val rh = cell * (0.54f * effH)
            rotate(degrees = rotDeg * 0.4f, pivot = Offset(cx, cy)) {
                drawRoundRect(Color(0xFF2D343F), Offset(cx - rw * 0.50f, cy - rh * 0.50f), Size(rw, rh), CornerRadius(cell * 0.18f))
                drawRoundRect(Color(0xFF465161), Offset(cx - rw * 0.42f, cy - rh * 0.42f), Size(rw * 0.78f, rh * 0.58f), CornerRadius(cell * 0.14f))
                // Metallic copper/rust ore bands & crystalline nuggets (clearly distinct from plain ROCK)
                val veinCol = Color(0xFFD98752)
                val glintCol = Color(0xFFFFC58F)
                drawLine(veinCol, Offset(cx - rw * 0.32f, cy - rh * 0.16f), Offset(cx + rw * 0.26f, cy + rh * 0.18f), cell * 0.09f * avgMul.coerceAtMost(1.8f), StrokeCap.Round)
                drawLine(veinCol, Offset(cx - rw * 0.08f, cy + rh * 0.26f), Offset(cx + rw * 0.30f, cy - rh * 0.20f), cell * 0.075f * avgMul.coerceAtMost(1.8f), StrokeCap.Round)
                drawRoundRect(glintCol, Offset(cx - rw * 0.22f, cy - rh * 0.12f), Size(rw * 0.20f, rh * 0.18f), CornerRadius(cell * 0.05f))
                drawRoundRect(glintCol, Offset(cx + rw * 0.08f, cy + rh * 0.04f), Size(rw * 0.18f, rh * 0.16f), CornerRadius(cell * 0.05f))
                if (biome == BiomeType.DARK_WASTES) {
                    drawRoundRect(
                        Color(0xB89AA6B8),
                        Offset(cx - rw * 0.50f, cy - rh * 0.50f),
                        Size(rw, rh),
                        CornerRadius(cell * 0.18f),
                        style = Stroke(width = (cell * 0.048f).coerceAtLeast(1.3f))
                    )
                }
            }
        }

        ResourceNodeType.ROCK, ResourceNodeType.ASH_ROCK, ResourceNodeType.COAL_VEIN, ResourceNodeType.OBSIDIAN_NODE, ResourceNodeType.BASALT_VEIN -> {
            val rockPrimary = if (node.type == ResourceNodeType.ROCK && biome == BiomeType.DARK_WASTES) {
                Color(0xFF333742)
            } else node.type.primaryColor
            val rockAccent = if (node.type == ResourceNodeType.ROCK && biome == BiomeType.DARK_WASTES) {
                Color(0xFF565D6E)
            } else node.type.accentColor
            rotate(degrees = rotDeg * 0.45f, pivot = Offset(cx, cy)) {
                val rw = cell * (0.58f + (h % 4) * 0.03f) * effW
                val rh = cell * (0.48f + ((h / 4) % 3) * 0.03f) * effH
                drawRoundRect(rockPrimary, Offset(cx - rw * 0.5f, cy - rh * 0.5f), Size(rw, rh), CornerRadius(cell * 0.18f * avgMul.coerceAtMost(1.8f)))
                drawRoundRect(rockAccent.copy(alpha = 0.45f), Offset(cx - rw * 0.36f, cy - rh * 0.36f), Size(rw * 0.52f, rh * 0.42f), CornerRadius(cell * 0.12f))
                drawCircle(rockAccent, cell * 0.09f * avgMul, Offset(cx - rw * 0.18f * flipX, cy - rh * 0.12f))
                drawCircle(rockAccent, cell * 0.065f * avgMul, Offset(cx + rw * 0.20f * flipX, cy + rh * 0.12f))
                if (biome == BiomeType.DARK_WASTES) {
                    drawRoundRect(
                        Color(0xB89AA6B8),
                        Offset(cx - rw * 0.5f, cy - rh * 0.5f),
                        Size(rw, rh),
                        CornerRadius(cell * 0.18f * avgMul.coerceAtMost(1.8f)),
                        style = Stroke(width = (cell * 0.048f).coerceAtLeast(1.3f))
                    )
                }
                if (node.type == ResourceNodeType.ASH_ROCK || node.type == ResourceNodeType.BASALT_VEIN || node.type == ResourceNodeType.OBSIDIAN_NODE) {
                    val glow = 0.72f + 0.28f * sin(time * 3.5f + node.gx)
                    drawLine(
                        Color(0xFFFF7A3B).copy(alpha = glow),
                        Offset(cx - rw * 0.28f, cy + rh * 0.12f),
                        Offset(cx + rw * 0.22f, cy - rh * 0.18f),
                        cell * 0.055f * avgMul.coerceAtMost(1.8f),
                        StrokeCap.Round
                    )
                    if (node.type == ResourceNodeType.BASALT_VEIN) {
                        drawLine(
                            Color(0xFFFFB74D).copy(alpha = glow),
                            Offset(cx - rw * 0.12f, cy - rh * 0.24f),
                            Offset(cx + rw * 0.18f, cy + rh * 0.20f),
                            cell * 0.045f * avgMul.coerceAtMost(1.8f),
                            StrokeCap.Round
                        )
                    }
                }
            }
        }

        ResourceNodeType.ICE_SPIRE -> {
            val wSpan = cell * 0.40f * effW
            val hScale = scaleVar * (0.95f + (h % 3) * 0.16f) * avgMul
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFA0EBFF).copy(alpha = 0.38f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.68f * sizeMul
                ),
                radius = cell * 0.68f * sizeMul,
                center = Offset(cx, cy)
            )
            val spireCount = if (effW >= 2f || effH >= 2f) 3 else 2
            for (k in 0 until spireCount) {
                val frac = if (spireCount == 1) 0f else (k.toFloat() / (spireCount - 1) - 0.5f)
                val sx = cx + frac * wSpan * 0.9f
                val sy = cy + abs(frac) * cell * 0.16f * effH
                val localH = cell * (0.44f - abs(frac) * 0.16f) * hScale
                val localW = cell * (0.24f + avgMul * 0.06f)
                val spire = Path().apply {
                    moveTo(sx + flipX * cell * 0.04f, sy - localH)
                    lineTo(sx + localW, sy + cell * 0.10f * effH)
                    lineTo(sx + localW * 0.55f, sy + cell * 0.32f * effH)
                    lineTo(sx - localW * 0.70f, sy + cell * 0.32f * effH)
                    lineTo(sx - localW, sy + cell * 0.06f * effH)
                    close()
                }
                drawPath(spire, if (k % 2 == 0) Color(0xFF7BE0FF) else Color(0xFF4BAAD9))
                drawCircle(Color.White.copy(alpha = 0.80f), cell * 0.065f * avgMul.coerceAtMost(1.5f), Offset(sx - flipX * localW * 0.25f, sy - localH * 0.42f))
            }
        }

        ResourceNodeType.FROZEN_POND -> {
            // Varied multi-tile frozen pond (never 1x1) with snowy rim & ice sheen
            val pw = cell * (0.90f * effW)
            val ph = cell * (0.84f * effH)
            drawOval(
                Color(0xFFDFF4FF).copy(alpha = 0.68f),
                Offset(cx - pw * 0.52f, cy - ph * 0.52f),
                Size(pw * 1.04f, ph * 1.04f)
            )
            drawRoundRect(
                Color(0xFF5FB4DC).copy(alpha = 0.88f),
                Offset(cx - pw * 0.47f, cy - ph * 0.45f),
                Size(pw * 0.94f, ph * 0.90f),
                CornerRadius(minOf(pw, ph) * 0.42f)
            )
            drawRoundRect(
                Color(0xFF9DE6FF).copy(alpha = 0.76f),
                Offset(cx - pw * 0.35f, cy - ph * 0.33f),
                Size(pw * 0.64f, ph * 0.56f),
                CornerRadius(minOf(pw, ph) * 0.34f)
            )
            drawLine(Color.White.copy(alpha = 0.82f), Offset(cx - pw * 0.22f, cy - ph * 0.12f), Offset(cx + pw * 0.10f, cy + ph * 0.16f), cell * 0.045f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.72f), Offset(cx + pw * 0.04f, cy - ph * 0.20f), Offset(cx + pw * 0.26f, cy - ph * 0.02f), cell * 0.038f, StrokeCap.Round)
        }

        ResourceNodeType.BLEAK_SHRUB -> {
            val bushCol = Color(0xFF3A3F4B)
            val twigCol = Color(0xFF5E6575)
            val mutedOutline = Color(0xB39AA6B8)
            val outlineW = (cell * 0.042f).coerceAtLeast(1.2f)
            drawCircle(bushCol, cell * 0.22f * scaleVar, Offset(cx, cy + cell * 0.02f))
            drawCircle(mutedOutline, cell * 0.22f * scaleVar, Offset(cx, cy + cell * 0.02f), style = Stroke(width = outlineW))
            drawCircle(twigCol, cell * 0.14f * scaleVar, Offset(cx - cell * 0.14f * flipX, cy - cell * 0.08f))
            drawCircle(mutedOutline, cell * 0.14f * scaleVar, Offset(cx - cell * 0.14f * flipX, cy - cell * 0.08f), style = Stroke(width = outlineW))
            drawLine(mutedOutline, Offset(cx, cy + cell * 0.10f), Offset(cx - cell * 0.24f * flipX, cy - cell * 0.22f), cell * 0.05f + outlineW * 1.4f, StrokeCap.Round)
            drawLine(mutedOutline, Offset(cx, cy + cell * 0.06f), Offset(cx + cell * 0.22f * flipX, cy - cell * 0.20f), cell * 0.045f + outlineW * 1.4f, StrokeCap.Round)
            drawLine(twigCol, Offset(cx, cy + cell * 0.10f), Offset(cx - cell * 0.24f * flipX, cy - cell * 0.22f), cell * 0.05f, StrokeCap.Round)
            drawLine(twigCol, Offset(cx, cy + cell * 0.06f), Offset(cx + cell * 0.22f * flipX, cy - cell * 0.20f), cell * 0.045f, StrokeCap.Round)
        }

        ResourceNodeType.DEAD_BRANCH -> {
            rotate(degrees = rotDeg * 1.4f, pivot = Offset(cx, cy)) {
                val boneCol = Color(0xFF98A0AD)
                val darkBark = Color(0xFF474C57)
                drawLine(darkBark, Offset(cx - cell * 0.28f, cy + cell * 0.12f), Offset(cx + cell * 0.26f, cy - cell * 0.10f), cell * 0.09f, StrokeCap.Round)
                drawLine(boneCol, Offset(cx - cell * 0.24f, cy + cell * 0.10f), Offset(cx + cell * 0.24f, cy - cell * 0.10f), cell * 0.055f, StrokeCap.Round)
                drawLine(boneCol, Offset(cx, cy), Offset(cx + cell * 0.08f, cy + cell * 0.20f), cell * 0.045f, StrokeCap.Round)
            }
        }

        ResourceNodeType.SKY_BOULDER -> {
            val bob = sin(time * 2.1f + node.gx) * cell * 0.05f
            val bw = cell * (0.64f * effW)
            val bh = cell * (0.50f * effH)
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(cx - bw * 0.44f, cy + bh * 0.48f), Size(bw * 0.88f, bh * 0.28f))
            // Underside jagged floating rock mass
            drawRoundRect(Color(0xFF4F5E70), Offset(cx - bw * 0.44f, cy - bh * 0.14f + bob), Size(bw * 0.88f, bh * 0.64f), CornerRadius(cell * 0.20f * avgMul.coerceAtMost(1.8f)))
            drawRoundRect(Color(0xFF6B7B8C), Offset(cx - bw * 0.50f, cy - bh * 0.48f + bob), Size(bw, bh * 0.82f), CornerRadius(cell * 0.22f * avgMul.coerceAtMost(1.8f)))
            // Lush sky-turf top cap
            drawRoundRect(Color(0xFF6EC9B8), Offset(cx - bw * 0.46f, cy - bh * 0.54f + bob), Size(bw * 0.92f, bh * 0.36f), CornerRadius(cell * 0.16f * avgMul.coerceAtMost(1.8f)))
            drawRoundRect(Color(0xFF9DF0DF).copy(alpha = 0.65f), Offset(cx - bw * 0.34f, cy - bh * 0.48f + bob), Size(bw * 0.56f, bh * 0.18f), CornerRadius(cell * 0.12f))
            if (effW >= 1.8f || effH >= 1.8f) {
                drawCircle(Color(0xFFBFFDF6), cell * 0.09f * avgMul.coerceAtMost(1.6f), Offset(cx - bw * 0.20f, cy + bh * 0.06f + bob))
                drawCircle(Color(0xFF9DF0DF), cell * 0.07f * avgMul.coerceAtMost(1.6f), Offset(cx + bw * 0.22f, cy + bh * 0.14f + bob))
                drawRoundRect(Color(0xFF4F5E70), Offset(cx - bw * 0.18f, cy + bh * 0.38f + bob), Size(bw * 0.36f, bh * 0.22f), CornerRadius(cell * 0.10f))
            } else {
                drawCircle(Color(0xFFBFFDF6), cell * 0.065f, Offset(cx - bw * 0.14f, cy + bh * 0.06f + bob))
            }
        }

        ResourceNodeType.SKY_CLOUD_NODE -> {
            val bob = sin(time * 1.8f + node.gy) * cell * 0.05f
            val cw = effW
            val ch = effH
            val glowR = cell * 0.60f * sizeMul
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE8FAFF).copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(cx, cy + bob),
                    radius = glowR
                ),
                radius = glowR,
                center = Offset(cx, cy + bob)
            )
            val puffBase = cell * (0.24f * scaleVar * (1f + (avgMul - 1f) * 0.45f))
            drawCircle(Color(0xFFCDE9F5), puffBase * 0.92f, Offset(cx - cell * 0.22f * cw, cy + cell * 0.05f * ch + bob))
            drawCircle(Color(0xFFCDE9F5), puffBase * 0.88f, Offset(cx + cell * 0.22f * cw, cy + cell * 0.05f * ch + bob))
            if (effW >= 1.8f || effH >= 1.8f) {
                drawCircle(Color(0xFFD9F1FC), puffBase * 0.82f, Offset(cx - cell * 0.12f * cw, cy - cell * 0.14f * ch + bob))
                drawCircle(Color(0xFFD9F1FC), puffBase * 0.78f, Offset(cx + cell * 0.14f * cw, cy - cell * 0.12f * ch + bob))
            }
            drawCircle(Color.White.copy(alpha = 0.95f), puffBase * 1.08f, Offset(cx, cy - cell * 0.04f * ch + bob))
        }

        ResourceNodeType.CELESTIAL_FLOWER -> {
            val pulse = 0.72f + 0.28f * sin(time * 2.8f + node.gy)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF6CF2F7).copy(alpha = 0.45f * pulse), Color.Transparent),
                    Offset(cx, cy),
                    cell * 0.52f
                ),
                radius = cell * 0.52f,
                center = Offset(cx, cy)
            )
            rotate(degrees = rotDeg * 2f + time * 10f, pivot = Offset(cx, cy)) {
                val r = cell * 0.10f * scaleVar
                for (k in 0 until 6) {
                    val a = k * (2f * PI.toFloat() / 6f)
                    drawCircle(Color(0xFF7AF2F5), r, Offset(cx + cos(a) * r * 1.25f, cy + sin(a) * r * 1.25f))
                }
                drawCircle(Color(0xFFFFF49E), r * 0.85f, Offset(cx, cy))
            }
        }

        ResourceNodeType.MINECART_PROP -> {
            drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.22f), Size(cell * 0.68f, cell * 0.44f), CornerRadius(cell * 0.10f))
            drawCircle(node.type.accentColor, cell * 0.09f, Offset(cx - cell * 0.12f, cy))
            drawCircle(node.type.accentColor, cell * 0.09f, Offset(cx + cell * 0.12f, cy))
        }

        ResourceNodeType.CRYSTAL_CLUSTER -> {
            val pulse = 0.72f + 0.28f * sin(time * 2.6f + node.gx)
            val clusterStyle = abs(node.variant) % 3
            val baseCol = when (clusterStyle) {
                1 -> Color(0xFF42A8F5)
                2 -> Color(0xFF6B6BFF)
                else -> node.type.primaryColor
            }
            val hiCol = when (clusterStyle) {
                1 -> Color(0xFFD6F4FF)
                2 -> Color(0xFFE3C8FF)
                else -> node.type.accentColor
            }
            val glowR = cell * (0.68f * sizeMul)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(baseCol.copy(alpha = 0.48f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = glowR
                ),
                radius = glowR,
                center = Offset(cx, cy)
            )
            // Mineral rock bed filling full multi-tile footprint
            drawOval(
                Color(0xFF233240).copy(alpha = 0.80f),
                Offset(cx - cell * 0.44f * effW, cy - cell * 0.08f * effH),
                Size(cell * 0.88f * effW, cell * 0.44f * effH)
            )
            val baseSpan = cell * (0.42f * effW)
            val spireCount = when {
                effW >= 3f || effH >= 3f -> 6
                effW >= 2f || effH >= 2f -> 4
                else -> 3
            }
            val enchantedCrystalOutline = if (biome == BiomeType.ENCHANTED_FOREST) Color(0xCCE2D1FF) else null
            val crystalOutlineStroke = Stroke(width = (cell * 0.036f).coerceAtLeast(1.1f), join = StrokeJoin.Round)
            when (clusterStyle) {
                1 -> {
                    // Style 1: Tall twin cathedral obelisks + low flanking shards
                    for (k in 0 until spireCount) {
                        val frac = if (spireCount == 1) 0f else (k.toFloat() / (spireCount - 1) - 0.5f)
                        val ox = cx + frac * baseSpan * 0.94f
                        val oy = cy + cell * 0.14f * effH
                        val centerFactor = if (abs(frac) < 0.24f) 1.18f else 0.72f
                        val sh = cell * (0.48f * avgMul) * centerFactor
                        val sw = cell * (0.16f * effW.coerceAtMost(2.5f))
                        val tip = Offset(ox + frac * cell * 0.08f, oy - sh)
                        val facetL = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(ox, oy + cell * 0.16f * effH)
                            lineTo(ox - sw, oy + cell * 0.06f * effH)
                            close()
                        }
                        val facetR = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(ox + sw, oy + cell * 0.06f * effH)
                            lineTo(ox, oy + cell * 0.16f * effH)
                            close()
                        }
                        drawPath(facetL, lerpColor(baseCol, hiCol, 0.44f))
                        drawPath(facetR, baseCol)
                        if (enchantedCrystalOutline != null) {
                            val outer = Path().apply {
                                moveTo(tip.x, tip.y)
                                lineTo(ox + sw, oy + cell * 0.06f * effH)
                                lineTo(ox, oy + cell * 0.16f * effH)
                                lineTo(ox - sw, oy + cell * 0.06f * effH)
                                close()
                            }
                            drawPath(outer, enchantedCrystalOutline, style = crystalOutlineStroke)
                        }
                        drawLine(Color.White.copy(alpha = 0.78f), tip, Offset(ox, oy), cell * 0.035f * avgMul.coerceAtMost(2f), StrokeCap.Round)
                    }
                }
                2 -> {
                    // Style 2: Crown geode cluster radiating from a central heart spire
                    val outerN = spireCount + 1
                    for (k in 0 until outerN) {
                        val frac = (k.toFloat() / (outerN - 1) - 0.5f)
                        val ox = cx + frac * baseSpan * 0.96f
                        val oy = cy + (0.18f - abs(frac) * 0.10f) * cell * effH
                        val sh = cell * (0.44f * avgMul) * (1.05f - abs(frac) * 0.45f)
                        val sw = cell * (0.17f * avgMul.coerceAtMost(2.2f))
                        val tipX = ox + frac * cell * 0.34f * effW
                        val poly = Path().apply {
                            moveTo(tipX, oy - sh)
                            lineTo(ox + sw, oy + sh * 0.18f)
                            lineTo(ox, oy + sh * 0.36f)
                            lineTo(ox - sw, oy + sh * 0.18f)
                            close()
                        }
                        drawPath(poly, if (k % 2 == 0) baseCol else lerpColor(baseCol, hiCol, 0.35f))
                        if (enchantedCrystalOutline != null) {
                            drawPath(poly, enchantedCrystalOutline, style = crystalOutlineStroke)
                        }
                        drawCircle(hiCol.copy(alpha = 0.85f), cell * 0.06f * avgMul.coerceAtMost(1.8f), Offset(tipX * 0.45f + ox * 0.55f, oy - sh * 0.45f))
                    }
                }
                else -> {
                    // Style 0: Classic fan of multi-faceted aquamarine spires scaled to full footprint
                    for (k in 0 until spireCount) {
                        val frac = if (spireCount == 1) 0f else (k.toFloat() / (spireCount - 1) - 0.5f)
                        val ox = cx + frac * baseSpan * 0.96f
                        val oy = cy + abs(frac) * cell * 0.18f * effH
                        val sh = cell * (0.46f * avgMul) * (1.02f - abs(frac) * 0.38f)
                        val sw = cell * (0.19f * avgMul.coerceAtMost(2.4f))
                        val leftFacet = Path().apply {
                            moveTo(ox + frac * cell * 0.18f * effW, oy - sh)
                            lineTo(ox, oy + sh * 0.50f)
                            lineTo(ox - sw, oy + sh * 0.14f)
                            close()
                        }
                        val rightFacet = Path().apply {
                            moveTo(ox + frac * cell * 0.18f * effW, oy - sh)
                            lineTo(ox + sw, oy + sh * 0.14f)
                            lineTo(ox, oy + sh * 0.50f)
                            close()
                        }
                        drawPath(leftFacet, lerpColor(baseCol, hiCol, 0.40f))
                        drawPath(rightFacet, baseCol)
                        if (enchantedCrystalOutline != null) {
                            val outer = Path().apply {
                                moveTo(ox + frac * cell * 0.18f * effW, oy - sh)
                                lineTo(ox + sw, oy + sh * 0.14f)
                                lineTo(ox, oy + sh * 0.50f)
                                lineTo(ox - sw, oy + sh * 0.14f)
                                close()
                            }
                            drawPath(outer, enchantedCrystalOutline, style = crystalOutlineStroke)
                        }
                        drawLine(Color.White.copy(alpha = 0.75f), Offset(ox + frac * cell * 0.18f * effW, oy - sh), Offset(ox, oy + sh * 0.25f), cell * 0.035f * avgMul.coerceAtMost(2f), StrokeCap.Round)
                    }
                }
            }
        }

        ResourceNodeType.ICE_SHARD -> {
            val pulse = 0.74f + 0.26f * sin(time * 2.4f + node.gx)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(node.type.primaryColor.copy(alpha = 0.32f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.46f
                ),
                radius = cell * 0.46f,
                center = Offset(cx, cy)
            )
            rotate(degrees = rotDeg * 1.3f, pivot = Offset(cx, cy)) {
                val diamond = Path().apply {
                    moveTo(cx, cy - cell * 0.30f * scaleVar)
                    lineTo(cx + cell * 0.18f * scaleVar, cy)
                    lineTo(cx, cy + cell * 0.24f * scaleVar)
                    lineTo(cx - cell * 0.18f * scaleVar, cy)
                    close()
                }
                drawPath(diamond, node.type.primaryColor)
                drawCircle(node.type.accentColor.copy(alpha = 0.90f), cell * 0.055f, Offset(cx - cell * 0.04f * flipX, cy - cell * 0.10f))
            }
        }

        ResourceNodeType.HONEY_HIVE_NODE -> {
            val pulse = 0.78f + 0.22f * sin(time * 3f + node.gx)
            val hs = (1f + (avgMul - 1f) * 0.55f)
            val glowR = cell * 0.58f * sizeMul
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFD54F).copy(alpha = 0.38f * pulse), Color.Transparent),
                    Offset(cx, cy),
                    glowR
                ),
                radius = glowR,
                center = Offset(cx, cy)
            )
            val hw = cell * 0.54f * hs
            val hh = cell * 0.48f * hs
            // Multi-tiered golden beehive comb scaled to footprint
            drawRoundRect(Color(0xFFC97E12), Offset(cx - hw * 0.52f, cy - hh * 0.46f), Size(hw * 1.04f, hh * 0.98f), CornerRadius(hw * 0.34f))
            drawRoundRect(Color(0xFFE0961E), Offset(cx - hw * 0.48f, cy - hh * 0.50f), Size(hw * 0.96f, hh * 0.90f), CornerRadius(hw * 0.32f))
            drawRoundRect(Color(0xFFFFD54F), Offset(cx - hw * 0.38f, cy - hh * 0.28f), Size(hw * 0.76f, hh * 0.22f), CornerRadius(hh * 0.10f))
            drawRoundRect(Color(0xFFFFE57F), Offset(cx - hw * 0.28f, cy + hh * 0.04f), Size(hw * 0.56f, hh * 0.20f), CornerRadius(hh * 0.10f))
            if (effW >= 1.8f || effH >= 1.8f) {
                drawCircle(Color(0xFF4F2F0A), hw * 0.14f, Offset(cx, cy + hh * 0.18f))
                drawCircle(Color(0xFFFFC107), cell * 0.075f * hs, Offset(cx - hw * 0.24f, cy + hh * 0.48f))
                drawCircle(Color(0xFFFFC107), cell * 0.065f * hs, Offset(cx + hw * 0.24f, cy + hh * 0.44f))
            } else {
                drawCircle(Color(0xFFFFC107), cell * 0.06f, Offset(cx + cell * 0.06f, cy + cell * 0.24f))
            }
            val beeCount = if (effW >= 1.8f || effH >= 1.8f) 2 else 1
            for (bi in 0 until beeCount) {
                val ph = bi * 3.1f
                val bx = cx + cos(time * 4.5f + node.gy + ph) * (hw * 0.62f)
                val by = cy - hh * 0.42f + sin(time * 6f + node.gx + ph) * (hh * 0.24f)
                drawCircle(Color(0xFF2B2112), cell * 0.048f * hs.coerceAtMost(1.35f), Offset(bx, by))
                drawCircle(Color(0xFFFFE066), cell * 0.032f * hs.coerceAtMost(1.35f), Offset(bx - cell * 0.02f, by))
            }
        }

        ResourceNodeType.NECTAR_FLOWER -> {
            val glow = 0.70f + 0.30f * sin(time * 2.8f + node.gy)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFC845).copy(alpha = 0.42f * glow), Color.Transparent),
                    Offset(cx, cy),
                    cell * 0.50f
                ),
                radius = cell * 0.50f,
                center = Offset(cx, cy)
            )
            rotate(degrees = rotDeg * 2f, pivot = Offset(cx, cy)) {
                val r = cell * 0.10f * scaleVar
                for (k in 0 until 5) {
                    val a = k * (2f * PI.toFloat() / 5f)
                    drawCircle(Color(0xFFFFA83B), r, Offset(cx + cos(a) * r * 1.15f, cy + sin(a) * r * 1.15f))
                }
                drawCircle(Color(0xFFFFF59D), r * 0.85f, Offset(cx, cy))
            }
        }

        ResourceNodeType.SWAMP_REED -> {
            val sway = sin(time * 2.2f + node.gx) * cell * 0.04f
            drawLine(Color(0xFF567D38), Offset(cx - cell * 0.10f, cy + cell * 0.24f), Offset(cx - cell * 0.12f + sway, cy - cell * 0.24f), cell * 0.05f, StrokeCap.Round)
            drawRoundRect(Color(0xFF633E24), Offset(cx - cell * 0.17f + sway, cy - cell * 0.26f), Size(cell * 0.10f, cell * 0.20f), CornerRadius(cell * 0.05f))
            drawLine(Color(0xFF6B9944), Offset(cx + cell * 0.09f, cy + cell * 0.26f), Offset(cx + cell * 0.12f + sway, cy - cell * 0.14f), cell * 0.05f, StrokeCap.Round)
            drawRoundRect(Color(0xFF633E24), Offset(cx + cell * 0.07f + sway, cy - cell * 0.18f), Size(cell * 0.09f, cell * 0.17f), CornerRadius(cell * 0.04f))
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
            rotate(degrees = rotDeg * 0.6f, pivot = Offset(cx, cy)) {
                drawRoundRect(Color(0xFFF6E7D7), Offset(cx - cell * 0.05f, cy), Size(cell * 0.10f, cell * 0.18f * scaleVar), CornerRadius(cell * 0.04f))
                drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.18f * scaleVar, cy - cell * 0.14f), Size(cell * 0.36f * scaleVar, cell * 0.18f), CornerRadius(cell * 0.10f))
                if (h % 3 == 0) {
                    drawRoundRect(Color(0xFFF6E7D7), Offset(cx + cell * 0.12f * flipX, cy + cell * 0.04f), Size(cell * 0.07f, cell * 0.12f), CornerRadius(cell * 0.03f))
                    drawRoundRect(node.type.primaryColor, Offset(cx + cell * 0.05f * flipX, cy - cell * 0.04f), Size(cell * 0.20f, cell * 0.11f), CornerRadius(cell * 0.06f))
                }
            }
        }

        ResourceNodeType.BERRY_BUSH -> {
            val (foliageCol, berryCol) = when (biome) {
                BiomeType.ENCHANTED_FOREST -> Color(0xFF455794) to Color(0xFF9E7BFF)
                BiomeType.LAVENDER_FIELDS -> Color(0xFF5D6D8E) to Color(0xFFB388FF)
                BiomeType.AUTUMN_FOREST -> Color(0xFFA85732) to Color(0xFFF5A623)
                BiomeType.CHERRY_BLOSSOM -> Color(0xFF9C5979) to Color(0xFFFF85B3)
                BiomeType.ICE_LANDS -> Color(0xFF4F8291) to Color(0xFF8BE2FF)
                BiomeType.TOXIC_SWAMPS -> Color(0xFF4A6E38) to Color(0xFFA8F04D)
                BiomeType.HONEY_HIVE -> Color(0xFF9C842C) to Color(0xFFFFD54F)
                BiomeType.CORAL_REEF -> Color(0xFF28827D) to Color(0xFFFF7A9A)
                BiomeType.BAMBOO_GROVE -> Color(0xFF2E7D4E) to Color(0xFFB5FAD0)
                BiomeType.SULFUR_SPRINGS -> Color(0xFF9C8430) to Color(0xFF39E6DC)
                else -> node.type.primaryColor to node.type.accentColor
            }
            val br = cell * 0.25f * scaleVar
            drawCircle(foliageCol, br, Offset(cx, cy))
            drawCircle(foliageCol.copy(alpha = 0.90f), br * 0.68f, Offset(cx + br * 0.38f * flipX, cy - br * 0.18f))
            drawCircle(berryCol, cell * 0.055f, Offset(cx - cell * 0.10f * flipX, cy - cell * 0.06f))
            drawCircle(berryCol, cell * 0.055f, Offset(cx + cell * 0.09f * flipX, cy + cell * 0.04f))
            drawCircle(berryCol, cell * 0.045f, Offset(cx + cell * 0.02f, cy - cell * 0.11f))
        }

        ResourceNodeType.FLOWER_PATCH -> {
            val petalColor = when (biome) {
                BiomeType.LAVENDER_FIELDS -> Color(0xFFB388FF)
                BiomeType.HONEY_HIVE -> Color(0xFFFFD147)
                BiomeType.CHERRY_BLOSSOM -> Color(0xFFFF9EC7)
                BiomeType.SKY_ISLANDS -> Color(0xFF70F5FF)
                BiomeType.BAMBOO_GROVE -> Color(0xFFE0FFF0)
                BiomeType.SULFUR_SPRINGS -> Color(0xFFFFE57F)
                else -> node.type.primaryColor
            }
            val centerCol = if (biome == BiomeType.LAVENDER_FIELDS) Color(0xFFF3E8FF) else node.type.accentColor
            val petals = if (h % 2 == 0) 5 else 4
            rotate(degrees = rotDeg * 2.5f, pivot = Offset(cx, cy)) {
                val r = cell * 0.082f * scaleVar
                for (k in 0 until petals) {
                    val a = k * (2f * PI.toFloat() / petals)
                    drawCircle(petalColor, r, Offset(cx + cos(a) * r, cy + sin(a) * r))
                }
                drawCircle(centerCol, r * 0.72f, Offset(cx, cy))
            }
        }

        ResourceNodeType.CARROT_PATCH -> {
            rotate(degrees = rotDeg * 0.7f, pivot = Offset(cx, cy)) {
                drawRoundRect(node.type.accentColor, Offset(cx - cell * 0.08f, cy - cell * 0.22f), Size(cell * 0.16f, cell * 0.14f), CornerRadius(cell * 0.06f))
                drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.11f, cy - cell * 0.10f), Size(cell * 0.22f, cell * 0.28f), CornerRadius(cell * 0.10f))
            }
        }

        ResourceNodeType.SAND_MOUND -> {
            rotate(degrees = rotDeg * 0.5f, pivot = Offset(cx, cy)) {
                drawRoundRect(node.type.primaryColor, Offset(cx - cell * 0.28f * scaleVar, cy - cell * 0.08f), Size(cell * 0.56f * scaleVar, cell * 0.24f), CornerRadius(cell * 0.14f))
                drawCircle(node.type.accentColor, cell * 0.10f, Offset(cx - cell * 0.06f * flipX, cy - cell * 0.02f))
            }
        }

        ResourceNodeType.RARE_HERB -> {
            val pulse = 0.68f + 0.32f * sin(time * 3f + node.gy)
            val glowCol = when (biome) {
                BiomeType.MUSHROOM_WASTES -> Color(0xFFE076C5)
                BiomeType.LAVENDER_FIELDS -> Color(0xFFB388FF)
                BiomeType.FIRE_LANDS -> Color(0xFFFF7A3B)
                BiomeType.DARK_WASTES -> Color(0xFF9EB3C8)
                BiomeType.TOXIC_SWAMPS -> Color(0xFF7BE85D)
                BiomeType.DESERT -> Color(0xFFFFB74D)
                BiomeType.CORAL_REEF -> Color(0xFF4BE6DC)
                BiomeType.BAMBOO_GROVE -> Color(0xFF73F5AA)
                BiomeType.SULFUR_SPRINGS -> Color(0xFF42F5EB)
                else -> Color(0xFF9D6BFF)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowCol.copy(alpha = 0.38f * pulse * nightGlowBoost), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.48f
                ),
                radius = cell * 0.48f,
                center = Offset(cx, cy)
            )
            when (biome) {
                BiomeType.MUSHROOM_WASTES -> {
                    // Glowing mycelium tendril cluster matching purple/pink mushroom wastes
                    drawLine(Color(0xFFC45C9B), Offset(cx - cell * 0.14f, cy + cell * 0.18f), Offset(cx - cell * 0.10f, cy - cell * 0.16f), cell * 0.048f, StrokeCap.Round)
                    drawLine(Color(0xFFE88CD0), Offset(cx + cell * 0.12f, cy + cell * 0.16f), Offset(cx + cell * 0.10f, cy - cell * 0.18f), cell * 0.045f, StrokeCap.Round)
                    drawCircle(Color(0xFFFFD6F4), cell * 0.075f, Offset(cx - cell * 0.10f, cy - cell * 0.17f))
                    drawCircle(Color(0xFFFFA8E2), cell * 0.070f, Offset(cx + cell * 0.10f, cy - cell * 0.19f))
                    drawCircle(Color(0xFF66D9B2), cell * 0.055f, Offset(cx, cy + cell * 0.06f))
                }
                BiomeType.LAVENDER_FIELDS -> {
                    drawCircle(Color(0xFF9E6CEB), cell * 0.085f, Offset(cx - cell * 0.08f, cy - cell * 0.04f))
                    drawCircle(Color(0xFFC29CFF), cell * 0.075f, Offset(cx + cell * 0.09f, cy - cell * 0.06f))
                    drawCircle(Color(0xFFF3E8FF), cell * 0.055f, Offset(cx, cy + cell * 0.07f))
                }
                BiomeType.FIRE_LANDS -> {
                    // Cinder ember-blossom
                    for (k in -1..1) {
                        drawLine(Color(0xFF5E2B22), Offset(cx, cy + cell * 0.20f), Offset(cx + k * cell * 0.14f, cy - cell * 0.12f), cell * 0.045f, StrokeCap.Round)
                    }
                    drawCircle(Color(0xFFFF6D3B), cell * 0.09f, Offset(cx, cy - cell * 0.12f))
                    drawCircle(Color(0xFFFFD15C), cell * 0.05f, Offset(cx, cy - cell * 0.12f))
                }
                BiomeType.DARK_WASTES -> {
                    // Pale silver briar sprig
                    drawLine(Color(0xFF7B8FA8), Offset(cx - cell * 0.16f, cy + cell * 0.16f), Offset(cx + cell * 0.12f, cy - cell * 0.18f), cell * 0.05f, StrokeCap.Round)
                    drawLine(Color(0xFFA0AEC0), Offset(cx + cell * 0.14f, cy + cell * 0.14f), Offset(cx - cell * 0.12f, cy - cell * 0.12f), cell * 0.045f, StrokeCap.Round)
                    drawCircle(Color(0xFFE2E8F0), cell * 0.06f, Offset(cx + cell * 0.12f, cy - cell * 0.18f))
                }
                else -> {
                    // Frond rosette with biome flower buds
                    val stemCol = if (biome == BiomeType.CORAL_REEF) Color(0xFF28B8A8) else Color(0xFF4CA86B)
                    val budCol = if (biome == BiomeType.DESERT) Color(0xFFFFB74D) else Color(0xFFE8D16B)
                    for (ang in listOf(-32f, 0f, 32f)) {
                        rotate(ang, Offset(cx, cy + cell * 0.12f)) {
                            drawRoundRect(
                                stemCol,
                                Offset(cx - cell * 0.045f, cy - cell * 0.18f * scaleVar),
                                Size(cell * 0.09f, cell * 0.30f * scaleVar),
                                CornerRadius(cell * 0.045f)
                            )
                        }
                    }
                    drawCircle(budCol, cell * 0.065f, Offset(cx, cy - cell * 0.16f * scaleVar))
                }
            }
        }

        ResourceNodeType.APPLE_DROP -> {
            val age = time - node.spawnTimeSec
            val popScale = when {
                node.spawnTimeSec < 0f || age > 0.36f -> 1f
                age <= 0f -> 0.05f
                else -> {
                    val p = (age / 0.36f).coerceIn(0f, 1f)
                    sin(p * PI.toFloat() * 0.65f) * 1.15f + (1f - sin(p * PI.toFloat() * 0.65f)) * p
                }
            }.coerceIn(0.05f, 1.18f)
            val bob = sin(time * 3.2f + node.gx) * cell * 0.05f
            val appleColor = if (node.subtypeItem == SurvivalItemType.RAINBOW_APPLE) {
                Color.hsv((time * 130f + node.gx * 25f) % 360f, 0.78f, 0.98f)
            } else {
                node.subtypeItem?.primaryColor ?: node.type.primaryColor
            }
            if (age in 0f..0.42f) {
                val ringT = (age / 0.42f).coerceIn(0f, 1f)
                drawCircle(
                    color = appleColor.copy(alpha = (1f - ringT) * 0.55f),
                    radius = cell * (0.20f + ringT * 0.34f),
                    center = Offset(cx, cy + bob),
                    style = Stroke(width = cell * 0.05f * (1f - ringT * 0.6f))
                )
            }
            if (node.subtypeItem == SurvivalItemType.GOLDEN_APPLE || node.subtypeItem == SurvivalItemType.RAINBOW_APPLE) {
                drawOval(
                    color = Color.Black.copy(alpha = 0.15f),
                    topLeft = Offset(cx - cell * 0.22f * popScale, cy + cell * 0.20f),
                    size = Size(cell * 0.44f * popScale, cell * 0.14f * popScale)
                )
                val r = cell * 0.27f * popScale
                if (node.subtypeItem == SurvivalItemType.GOLDEN_APPLE) {
                    drawRoyalGoldenApple(
                        cx = cx,
                        cy = cy + bob,
                        radius = r,
                        time = time,
                        phaseOffset = (node.gx * 0.7f + node.gy * 0.4f)
                    )
                } else {
                    drawPrismRainbowApple(
                        cx = cx,
                        cy = cy + bob,
                        radius = r,
                        time = time,
                        phaseOffset = (node.gx * 0.7f + node.gy * 0.4f)
                    )
                }
            } else {
                drawCircle(appleColor.copy(alpha = 0.32f), cell * 0.34f * popScale, Offset(cx, cy + bob))
                drawCircle(appleColor, cell * 0.22f * popScale, Offset(cx, cy + bob))
                drawRoundRect(
                    color = node.subtypeItem?.accentColor ?: Color(0xFF66BA7E),
                    topLeft = Offset(cx + cell * 0.02f * popScale, cy - cell * 0.26f * popScale + bob),
                    size = Size(cell * 0.14f * popScale, cell * 0.08f * popScale),
                    cornerRadius = CornerRadius(cell * 0.04f * popScale)
                )
            }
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
            val pulse = 0.78f + 0.22f * sin(time * 2.6f)
            // Inviting sunlit walk-out doorway back to the surface
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE9A6).copy(alpha = 0.55f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 1.15f
                ),
                radius = cell * 1.15f,
                center = Offset(cx, cy)
            )
            drawRoundRect(Color(0xFF4A3D31), Offset(cx - cell * 0.58f, cy - cell * 0.56f), Size(cell * 1.16f, cell * 1.06f), CornerRadius(cell * 0.22f))
            drawRoundRect(Color(0xFFFFF3C4).copy(alpha = 0.88f * pulse), Offset(cx - cell * 0.42f, cy - cell * 0.40f), Size(cell * 0.84f, cell * 0.78f), CornerRadius(cell * 0.16f))
            for (step in 0..2) {
                val sw = cell * (0.64f - step * 0.10f)
                drawRoundRect(Color(0xFFB38252).copy(alpha = 0.78f), Offset(cx - sw * 0.5f, cy - cell * 0.24f + step * cell * 0.20f), Size(sw, cell * 0.10f), CornerRadius(cell * 0.04f))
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
            val mRadius = cell * (0.46f * sizeMul)
            val heatPulse = 0.72f + 0.28f * sin(time * 3.1f + node.gx)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF7D33).copy(alpha = 0.42f * heatPulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = mRadius * 1.45f
                ),
                radius = mRadius * 1.45f,
                center = Offset(cx, cy)
            )
            // Monolithic jagged boulder spanning full sizeTiles footprint
            val boulderPath = Path().apply {
                val verts = 9
                for (v in 0 until verts) {
                    val ang = v * (2f * PI.toFloat() / verts) + (h % 5) * 0.12f
                    val rad = mRadius * (0.86f + (((h + v * 37) % 19) / 100f))
                    val px = cx + cos(ang) * rad
                    val py = cy + sin(ang) * rad * 0.92f
                    if (v == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(boulderPath, Color(0xFF332724))
            drawPath(boulderPath, Color(0xFF4F3B36), style = Stroke(width = cell * 0.06f))
            // Glowing orange magma cracks across the rock surface (ZERO purple)
            drawLine(
                Color(0xFFFF6E2E).copy(alpha = 0.92f * heatPulse),
                Offset(cx - mRadius * 0.52f, cy - mRadius * 0.14f),
                Offset(cx + mRadius * 0.40f, cy + mRadius * 0.22f),
                cell * 0.07f * (0.7f + sizeMul * 0.18f),
                StrokeCap.Round
            )
            drawLine(
                Color(0xFFFFB74D).copy(alpha = 0.90f * heatPulse),
                Offset(cx + mRadius * 0.10f, cy - mRadius * 0.50f),
                Offset(cx - mRadius * 0.24f, cy + mRadius * 0.42f),
                cell * 0.055f * (0.7f + sizeMul * 0.16f),
                StrokeCap.Round
            )
            drawCircle(Color(0xFFFFA94D).copy(alpha = 0.78f * heatPulse), cell * 0.09f * sizeMul, Offset(cx - mRadius * 0.16f, cy - mRadius * 0.12f))
        }

        ResourceNodeType.METEOR_CRATER -> {
            // Persistent impact crater proportional to effectiveW x effectiveH, drawn beneath entities/drops
            val rx = cell * (0.48f * effW)
            val ry = cell * (0.44f * effH)
            drawOval(
                Color(0xFF423632).copy(alpha = 0.82f),
                Offset(cx - rx * 1.05f, cy - ry * 1.05f),
                Size(rx * 2.10f, ry * 2.10f)
            )
            drawOval(
                Color(0xFF241D1B).copy(alpha = 0.92f),
                Offset(cx - rx * 0.82f, cy - ry * 0.82f),
                Size(rx * 1.64f, ry * 1.64f)
            )
            drawOval(
                Color(0xFF15100E).copy(alpha = 0.85f),
                Offset(cx - rx * 0.48f, cy - ry * 0.48f),
                Size(rx * 0.96f, ry * 0.96f)
            )
            // Rim rock fragments & faint warm ember cracks
            drawLine(Color(0xFF6B534B), Offset(cx - rx * 0.65f, cy - ry * 0.20f), Offset(cx - rx * 0.95f, cy - ry * 0.40f), cell * 0.06f, StrokeCap.Round)
            drawLine(Color(0xFF6B534B), Offset(cx + rx * 0.55f, cy + ry * 0.30f), Offset(cx + rx * 0.90f, cy + ry * 0.50f), cell * 0.06f, StrokeCap.Round)
            drawCircle(Color(0xFFFF7A3B).copy(alpha = 0.34f), cell * 0.12f * avgMul, Offset(cx, cy))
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
        ResourceNodeType.EVOLUTION_SHRINE -> Unit
    }

    // Visual Wrap Preview Ring (amber) as snake coils around a tree/rock/meteorite/cluster
    val radius = cell * (0.54f + (sizeMul - 1f) * 0.45f)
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
    time: Float,
    isBurning: Boolean = false
) {
    rotate(degrees = struct.rotation * 90f, pivot = Offset(cx, cy)) {
        when {
            struct.type.isFloorTile -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.46f, cy - cell * 0.46f), Size(cell * 0.92f, cell * 0.92f), CornerRadius(cell * 0.08f))
                drawLine(struct.type.accentColor, Offset(cx - cell * 0.40f, cy - cell * 0.15f), Offset(cx + cell * 0.40f, cy - cell * 0.15f), cell * 0.04f)
                drawLine(struct.type.accentColor, Offset(cx - cell * 0.40f, cy + cell * 0.15f), Offset(cx + cell * 0.40f, cy + cell * 0.15f), cell * 0.04f)
            }
            struct.type == SurvivalItemType.FENCE -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.36f, cy - cell * 0.10f), Size(cell * 0.72f, cell * 0.20f), CornerRadius(cell * 0.06f))
                drawCircle(struct.type.accentColor, cell * 0.14f, Offset(cx - cell * 0.24f, cy))
                drawCircle(struct.type.accentColor, cell * 0.14f, Offset(cx + cell * 0.24f, cy))
            }
            struct.type.isWallTile -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.42f, cy - cell * 0.42f), Size(cell * 0.84f, cell * 0.84f), CornerRadius(cell * 0.14f))
                drawRoundRect(struct.type.accentColor.copy(alpha = 0.65f), Offset(cx - cell * 0.28f, cy - cell * 0.28f), Size(cell * 0.56f, cell * 0.24f), CornerRadius(cell * 0.08f))
            }
            struct.type == SurvivalItemType.GATE -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.38f, cy - cell * 0.34f), Size(cell * 0.18f, cell * 0.68f), CornerRadius(cell * 0.06f))
                drawRoundRect(struct.type.primaryColor, Offset(cx + cell * 0.20f, cy - cell * 0.34f), Size(cell * 0.18f, cell * 0.68f), CornerRadius(cell * 0.06f))
                drawRoundRect(struct.type.accentColor.copy(alpha = 0.6f), Offset(cx - cell * 0.20f, cy - cell * 0.05f), Size(cell * 0.40f, cell * 0.10f), CornerRadius(cell * 0.04f))
            }
            struct.type.isChestTile -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.26f), Size(cell * 0.68f, cell * 0.52f), CornerRadius(cell * 0.12f))
                drawRoundRect(struct.type.accentColor, Offset(cx - cell * 0.34f, cy - cell * 0.04f), Size(cell * 0.68f, cell * 0.10f), CornerRadius(cell * 0.03f))
                drawCircle(Color.White, cell * 0.06f, Offset(cx, cy + cell * 0.01f))
            }
            struct.type == SurvivalItemType.CAMPFIRE -> {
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
            struct.type == SurvivalItemType.FURNACE -> {
                val flicker = if (isBurning) 0.86f + 0.14f * sin(time * 11f + struct.gx) else 0f
                if (isBurning) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFF7D26).copy(alpha = 0.48f * flicker), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = cell * 1.05f
                        ),
                        radius = cell * 1.05f,
                        center = Offset(cx, cy)
                    )
                }
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.36f, cy - cell * 0.36f), Size(cell * 0.72f, cell * 0.72f), CornerRadius(cell * 0.14f))
                drawRoundRect(Color(0xFF2B313B), Offset(cx - cell * 0.26f, cy - cell * 0.26f), Size(cell * 0.52f, cell * 0.14f), CornerRadius(cell * 0.05f))
                drawRoundRect(Color(0xFF1A1E24), Offset(cx - cell * 0.22f, cy - cell * 0.02f), Size(cell * 0.44f, cell * 0.32f), CornerRadius(cell * 0.09f))
                if (isBurning) {
                    drawCircle(Color(0xFFFF682B), cell * 0.14f * flicker, Offset(cx, cy + cell * 0.15f))
                    drawCircle(Color(0xFFFFE57F), cell * 0.08f * flicker, Offset(cx, cy + cell * 0.16f))
                }
            }
            struct.type == SurvivalItemType.ANVIL -> {
                drawRoundRect(Color.Black.copy(alpha = 0.20f), Offset(cx - cell * 0.34f, cy + cell * 0.16f), Size(cell * 0.68f, cell * 0.16f), CornerRadius(cell * 0.08f))
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.22f), Size(cell * 0.68f, cell * 0.20f), CornerRadius(cell * 0.08f))
                drawRoundRect(struct.type.accentColor, Offset(cx - cell * 0.26f, cy - cell * 0.18f), Size(cell * 0.52f, cell * 0.07f), CornerRadius(cell * 0.04f))
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.16f, cy - cell * 0.02f), Size(cell * 0.32f, cell * 0.20f), CornerRadius(cell * 0.04f))
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.26f, cy + cell * 0.14f), Size(cell * 0.52f, cell * 0.14f), CornerRadius(cell * 0.06f))
            }
            struct.type == SurvivalItemType.WORKBENCH -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.36f, cy - cell * 0.28f), Size(cell * 0.72f, cell * 0.56f), CornerRadius(cell * 0.12f))
                drawRoundRect(struct.type.accentColor, Offset(cx - cell * 0.26f, cy - cell * 0.18f), Size(cell * 0.32f, cell * 0.16f), CornerRadius(cell * 0.05f))
                drawCircle(Color(0xFFD6E2ED), cell * 0.08f, Offset(cx + cell * 0.16f, cy + cell * 0.08f))
            }
            struct.type == SurvivalItemType.TORCH || struct.type == SurvivalItemType.LANTERN -> {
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
            struct.type.isBedTile -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.40f), Size(cell * 0.68f, cell * 0.80f), CornerRadius(cell * 0.12f))
                drawRoundRect(Color(0xFFFFF5EB), Offset(cx - cell * 0.24f, cy - cell * 0.32f), Size(cell * 0.48f, cell * 0.20f), CornerRadius(cell * 0.08f))
                drawRoundRect(struct.type.accentColor, Offset(cx - cell * 0.26f, cy - cell * 0.08f), Size(cell * 0.52f, cell * 0.40f), CornerRadius(cell * 0.08f))
            }
            struct.type == SurvivalItemType.RESOURCE_TRAP -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.30f, cy - cell * 0.30f), Size(cell * 0.60f, cell * 0.60f), CornerRadius(cell * 0.14f), style = Stroke(width = cell * 0.08f))
                drawCircle(struct.type.accentColor, cell * 0.14f, Offset(cx, cy))
            }
            struct.type == SurvivalItemType.DECOR_PLANT -> {
                drawCircle(struct.type.primaryColor, cell * 0.28f, Offset(cx, cy))
                drawCircle(struct.type.accentColor, cell * 0.08f, Offset(cx - cell * 0.09f, cy - cell * 0.06f))
                drawCircle(struct.type.accentColor, cell * 0.08f, Offset(cx + cell * 0.08f, cy + cell * 0.05f))
            }
            struct.type.isTableTile -> {
                drawRoundRect(struct.type.primaryColor, Offset(cx - cell * 0.34f, cy - cell * 0.26f), Size(cell * 0.68f, cell * 0.52f), CornerRadius(cell * 0.12f))
                drawCircle(struct.type.accentColor, cell * 0.12f, Offset(cx, cy))
            }
            struct.type == SurvivalItemType.ANIMAL_PEN -> {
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
    val alphaMult = rp.renderAlpha.coerceIn(0f, 1f)
    if (alphaMult <= 0.02f) return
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

        drawCircle(lerpColor(baseColor, tailColor, ratio).copy(alpha = alphaMult), radius, Offset(sx, sy))
        rp.armorTier?.let { tier ->
            drawCircle(tier.trimColor.copy(alpha = 0.85f * alphaMult), radius, Offset(sx, sy), style = Stroke(width = cell * 0.055f))
        }
        if (i == 0) {
            val deg = (rp.headAngleRad * 180f / PI.toFloat())
            rotate(degrees = deg, pivot = Offset(sx, sy)) {
                val headPx = radius * 2f
                val forward = headPx * 0.18f
                val spread = headPx * 0.22f
                val eyeR = headPx * 0.12f
                drawCircle(Color.White.copy(alpha = alphaMult), eyeR * 1.15f, Offset(sx + forward, sy - spread))
                drawCircle(Color.White.copy(alpha = alphaMult), eyeR * 1.15f, Offset(sx + forward, sy + spread))
                drawCircle(Color(0xFF141820).copy(alpha = alphaMult), eyeR * 0.65f, Offset(sx + forward + eyeR * 0.2f, sy - spread))
                drawCircle(Color(0xFF141820).copy(alpha = alphaMult), eyeR * 0.65f, Offset(sx + forward + eyeR * 0.2f, sy + spread))
            }

            // Overhead Player Name Pill
            drawIntoCanvas { canvas ->
                val textAlphaInt = (255f * alphaMult).toInt().coerceIn(0, 255)
                val bgAlphaInt = (175f * alphaMult).toInt().coerceIn(0, 255)
                labelPaint.textSize = cell * 0.24f
                labelPaint.color = android.graphics.Color.argb(textAlphaInt, 255, 255, 255)
                val prevBgAlpha = labelBgPaint.alpha
                labelBgPaint.alpha = bgAlphaInt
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
                labelBgPaint.alpha = prevBgAlpha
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
        val neckMaxIdx = minOf(3.4f, (n - 1).coerceAtLeast(1).toFloat() * 0.35f)
        for (pulse in state.swallowedPulses) {
            val rawT = (state.elapsedTime - pulse.eatenAtTime) / pulse.durationSec
            if (rawT in 0f..1f) {
                val pulseIndex = 0.3f + rawT * neckMaxIdx
                val dist = abs(i - pulseIndex)
                if (dist < 1.5f) {
                    val f = 1f - (dist / 1.5f)
                    val decay = sin(rawT * PI.toFloat()).coerceIn(0f, 1f) * (1f - rawT * 0.5f)
                    bulgeBoost = maxOf(bulgeBoost, 0.24f * f * f * decay)
                }
            }
        }

        val taper = if (i > n - 3 && n > 5) {
            val tailIdx = (n - 1 - i).coerceAtLeast(0)
            0.72f + tailIdx * 0.12f
        } else 1f
        val sizeScale = ((if (i == 0) 0.90f else (0.82f - ratio * 0.18f)) * taper) + growthWave + bulgeBoost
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
    camX: Float,
    camY: Float,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    val wInt = state.weatherIntensity.coerceIn(0f, 1f)
    val activeWeather = if (wInt > 0.01f && state.visualWeather != WeatherType.CLEAR) state.visualWeather else state.weather
    val safeCell = cell.coerceAtLeast(8f)
    val halfTilesW = halfW / safeCell + 5f
    val halfTilesH = halfH / safeCell + 5f

    if (!state.isUnderground && wInt > 0.01f) {
        when (activeWeather) {
            WeatherType.OVERCAST -> {
                drawRect(Color(0xFF3E4A59).copy(alpha = 0.10f * wInt))
            }
            WeatherType.FOG -> {
                drawRect(Color(0xFFD6E2EA).copy(alpha = 0.16f * wInt))
                val step = 9f
                val cxMin = kotlin.math.floor((camX - halfTilesW) / step).toInt() - 1
                val cxMax = kotlin.math.ceil((camX + halfTilesW) / step).toInt() + 1
                val cyMin = kotlin.math.floor((camY - halfTilesH) / step).toInt() - 1
                val cyMax = kotlin.math.ceil((camY + halfTilesH) / step).toInt() + 1
                for (cy in cyMin..cyMax) {
                    for (cx in cxMin..cxMax) {
                        val u = weatherHash01(cx, cy, 0, 11)
                        val v = weatherHash01(cx, cy, 0, 17)
                        val wx = cx * step + u * step + state.elapsedTime * 0.35f
                        val wy = cy * step + v * step + sin(state.elapsedTime * 0.4f + cx + cy) * 0.5f
                        val sx = halfW + (wx - camX) * safeCell
                        val sy = halfH + (wy - camY) * safeCell
                        val radius = safeCell * (3.6f + weatherHash01(cx, cy, 0, 23) * 2.2f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFF3F8FB).copy(alpha = 0.16f * wInt),
                                    Color(0xFFE0ECF2).copy(alpha = 0.07f * wInt),
                                    Color.Transparent
                                ),
                                center = Offset(sx, sy),
                                radius = radius
                            ),
                            radius = radius,
                            center = Offset(sx, sy)
                        )
                    }
                }
            }
            WeatherType.SANDSTORM -> {
                drawRect(Color(0xFFE5B45C).copy(alpha = 0.22f * wInt))
                val step = 4f
                val cxMin = kotlin.math.floor((camX - halfTilesW) / step).toInt() - 1
                val cxMax = kotlin.math.ceil((camX + halfTilesW) / step).toInt() + 1
                val cyMin = kotlin.math.floor((camY - halfTilesH) / step).toInt() - 1
                val cyMax = kotlin.math.ceil((camY + halfTilesH) / step).toInt() + 1
                for (cy in cyMin..cyMax) {
                    for (cx in cxMin..cxMax) {
                        val u = weatherHash01(cx, cy, 0, 31)
                        val v = weatherHash01(cx, cy, 0, 37)
                        val cycle = ((state.elapsedTime * (1.25f + u * 0.35f)) + v) % 1f
                        val wx = cx * step + u * step + cycle * step
                        val wy = cy * step + v * step + cycle * 0.9f
                        val sx = halfW + (wx - camX) * safeCell
                        val sy = halfH + (wy - camY) * safeCell
                        val fade = sin(cycle * PI.toFloat()).coerceIn(0f, 1f)
                        drawLine(
                            Color(0xFFFFDE9E).copy(alpha = 0.30f * wInt * fade),
                            Offset(sx, sy),
                            Offset(sx + safeCell * 1.15f, sy + safeCell * 0.28f),
                            strokeWidth = (safeCell * 0.055f).coerceAtLeast(1.8f),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            WeatherType.RAIN, WeatherType.HEAVY_RAIN, WeatherType.THUNDERSTORM, WeatherType.STORM, WeatherType.MAGIC_RAIN -> {
                val isHeavy = activeWeather == WeatherType.HEAVY_RAIN || activeWeather == WeatherType.THUNDERSTORM || activeWeather == WeatherType.STORM
                val isMagic = activeWeather == WeatherType.MAGIC_RAIN
                val smoothInt = wInt * wInt * (3f - 2f * wInt)
                drawRect(
                    (if (isMagic) Color(0xFF281C4D) else Color(0xFF172436)).copy(
                        alpha = (if (isHeavy) 0.18f else 0.09f) * smoothInt
                    )
                )
                val step = 3.5f
                val dropsPerCell = if (isHeavy) 2 else 1
                val fallTilesPerSec = if (isHeavy) 12.5f else 9.0f
                val fallDistTiles = 4.2f
                val slantTilesX = if (isHeavy) -0.95f else -0.48f
                val dropCol = if (isMagic) Color(0xFFD5A6FF) else Color(0xFFAAD8FF)
                val cxMin = kotlin.math.floor((camX - halfTilesW) / step).toInt() - 1
                val cxMax = kotlin.math.ceil((camX + halfTilesW) / step).toInt() + 1
                val cyMin = kotlin.math.floor((camY - halfTilesH - fallDistTiles) / step).toInt() - 1
                val cyMax = kotlin.math.ceil((camY + halfTilesH) / step).toInt() + 1
                for (cy in cyMin..cyMax) {
                    for (cx in cxMin..cxMax) {
                        for (k in 0 until dropsPerCell) {
                            // Gradually introduce/remove raindrops as intensity ramps up or fades down
                            val densityGate = weatherHash01(cx, cy, k, 113)
                            val dropPresence = ((smoothInt * 1.35f) - densityGate).coerceIn(0f, 1f)
                            if (dropPresence <= 0.02f) continue
                            val phase = weatherHash01(cx, cy, k, 101)
                            val u = weatherHash01(cx, cy, k, 103)
                            val v = weatherHash01(cx, cy, k, 107)
                            val spdMult = 0.86f + weatherHash01(cx, cy, k, 109) * 0.28f
                            val cycle = ((state.elapsedTime * (fallTilesPerSec * spdMult / fallDistTiles)) + phase) % 1f
                            val wx = cx * step + u * step + cycle * slantTilesX
                            val wy = cy * step + v * step + cycle * fallDistTiles
                            val sx = halfW + (wx - camX) * safeCell
                            val sy = halfH + (wy - camY) * safeCell
                            val lenScale = if (isHeavy) 0.56f else 0.38f
                            val dropFade = when {
                                cycle < 0.14f -> cycle / 0.14f
                                cycle > 0.86f -> (1f - cycle) / 0.14f
                                else -> 1f
                            }.coerceIn(0f, 1f)
                            drawLine(
                                dropCol.copy(alpha = 0.48f * smoothInt * dropPresence * dropFade),
                                Offset(sx, sy),
                                Offset(sx + slantTilesX * safeCell * 0.18f, sy + safeCell * lenScale),
                                strokeWidth = if (isHeavy) 2.3f else 1.7f,
                                cap = StrokeCap.Round
                            )
                            if (cycle > 0.84f) {
                                val ripple = (cycle - 0.84f) / 0.16f
                                drawCircle(
                                    dropCol.copy(alpha = 0.34f * smoothInt * dropPresence * (1f - ripple)),
                                    radius = safeCell * (0.07f + ripple * 0.26f),
                                    center = Offset(sx, sy),
                                    style = Stroke(width = 1.4f)
                                )
                            }
                        }
                    }
                }
            }
            WeatherType.LIGHT_SNOW, WeatherType.SNOW, WeatherType.BLIZZARD -> {
                val isBlizzard = activeWeather == WeatherType.BLIZZARD
                drawRect(Color(0xFFDCEFFF).copy(alpha = (if (isBlizzard) 0.18f else 0.08f) * wInt))
                val step = 3.8f
                val flakesPerCell = if (isBlizzard) 2 else 1
                val fallTilesPerSec = if (isBlizzard) 4.4f else 2.1f
                val fallDistTiles = 3.8f
                val cxMin = kotlin.math.floor((camX - halfTilesW) / step).toInt() - 1
                val cxMax = kotlin.math.ceil((camX + halfTilesW) / step).toInt() + 1
                val cyMin = kotlin.math.floor((camY - halfTilesH - fallDistTiles) / step).toInt() - 1
                val cyMax = kotlin.math.ceil((camY + halfTilesH) / step).toInt() + 1
                for (cy in cyMin..cyMax) {
                    for (cx in cxMin..cxMax) {
                        for (k in 0 until flakesPerCell) {
                            val phase = weatherHash01(cx, cy, k, 211)
                            val u = weatherHash01(cx, cy, k, 223)
                            val v = weatherHash01(cx, cy, k, 227)
                            val cycle = ((state.elapsedTime * (fallTilesPerSec / fallDistTiles)) + phase) % 1f
                            val driftX = if (isBlizzard) -cycle * 2.8f else sin(state.elapsedTime * 1.6f + cx * 1.3f + cy) * 0.45f
                            val wx = cx * step + u * step + driftX
                            val wy = cy * step + v * step + cycle * fallDistTiles
                            val sx = halfW + (wx - camX) * safeCell
                            val sy = halfH + (wy - camY) * safeCell
                            val fade = sin(cycle * PI.toFloat()).coerceIn(0f, 1f)
                            drawCircle(
                                Color.White.copy(alpha = 0.68f * wInt * fade),
                                radius = (if (isBlizzard) 3.4f else 2.6f),
                                center = Offset(sx, sy)
                            )
                        }
                    }
                }
            }
            WeatherType.LIGHT_WIND, WeatherType.STRONG_WIND -> {
                val isStrong = activeWeather == WeatherType.STRONG_WIND
                val step = 5.5f
                val cxMin = kotlin.math.floor((camX - halfTilesW) / step).toInt() - 1
                val cxMax = kotlin.math.ceil((camX + halfTilesW) / step).toInt() + 1
                val cyMin = kotlin.math.floor((camY - halfTilesH) / step).toInt() - 1
                val cyMax = kotlin.math.ceil((camY + halfTilesH) / step).toInt() + 1
                for (cy in cyMin..cyMax) {
                    for (cx in cxMin..cxMax) {
                        val phase = weatherHash01(cx, cy, 0, 307)
                        val u = weatherHash01(cx, cy, 0, 311)
                        val v = weatherHash01(cx, cy, 0, 313)
                        val cycle = ((state.elapsedTime * (if (isStrong) 0.9f else 0.45f)) + phase) % 1f
                        val wx = cx * step + u * step + cycle * step
                        val wy = cy * step + v * step
                        val sx = halfW + (wx - camX) * safeCell
                        val sy = halfH + (wy - camY) * safeCell
                        val fade = sin(cycle * PI.toFloat()).coerceIn(0f, 1f)
                        drawLine(
                            Color.White.copy(alpha = (if (isStrong) 0.24f else 0.13f) * fade),
                            Offset(sx - safeCell * 0.9f, sy),
                            Offset(sx + safeCell * 0.9f, sy + (if (isStrong) safeCell * 0.20f else safeCell * 0.08f)),
                            strokeWidth = if (isStrong) 2.4f else 1.6f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            else -> Unit
        }
    }

    val darknessAlpha = if (state.isUnderground) 0.70f else state.skyDarknessAlpha
    val overlayColor = if (state.isUnderground) Color(0xFF0A0D16) else state.skyTintColor

    if (darknessAlpha > 0.01f) {
        val playerLightMult = if (state.equipmentBonuses.hasLightSource) 7.4f else 5.3f

        drawIntoCanvas { canvas ->
            val bounds = androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)
            canvas.saveLayer(bounds, Paint())
            drawRect(color = overlayColor.copy(alpha = darknessAlpha.coerceIn(0f, 0.86f)))

            val head = state.snakePoints.firstOrNull()
            if (head != null) {
                val hx = halfW + (head.x - camX) * cell
                val hy = halfH + (head.y - camY) * cell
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
                    val lx = halfW + (struct.gx - camX) * cell
                    val ly = halfH + (struct.gy - camY) * cell
                    val r = cell * (if (struct.type == SurvivalItemType.LANTERN) 6.4f else 5.4f)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.Black, Color.Transparent), Offset(lx, ly), r),
                        radius = r,
                        center = Offset(lx, ly),
                        blendMode = BlendMode.DstOut
                    )
                }
            }

            if (!state.isUnderground) {
                for (cabin in state.visibleCabins) {
                    for ((pos, kind) in cabin.furniture) {
                        if (kind == CabinFurnitureKind.LANTERN_STAND) {
                            val lx = halfW + (pos.x - camX) * cell
                            val ly = halfH + (pos.y - camY) * cell
                            val r = cell * 3.8f
                            drawCircle(
                                brush = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent), Offset(lx, ly), r),
                                radius = r,
                                center = Offset(lx, ly),
                                blendMode = BlendMode.DstOut
                            )
                        }
                    }
                }
            }

            for (node in state.visibleNodes) {
                val isLitNode = node.type == ResourceNodeType.EVOLUTION_SHRINE ||
                    (state.isUnderground && (node.type == ResourceNodeType.CRYSTAL_CLUSTER ||
                        node.type == ResourceNodeType.GLOW_MUSHROOM_PICK ||
                        node.type == ResourceNodeType.UNDERGROUND_EXIT ||
                        node.type.chestTier != null))
                if (isLitNode) {
                    val lx = halfW + (node.centerX() - camX) * cell
                    val ly = halfH + (node.centerY() - camY) * cell
                    val r = cell * (if (node.type == ResourceNodeType.EVOLUTION_SHRINE) 4.4f else 2.9f)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent), Offset(lx, ly), r),
                        radius = r,
                        center = Offset(lx, ly),
                        blendMode = BlendMode.DstOut
                    )
                }
            }

            canvas.restore()
        }
    }

    if (!state.isUnderground && state.lightningFlashAlpha > 0.01f && state.lightningBolts.isNotEmpty()) {
        // Soft sky ambient tint weighted down compared to world-anchored bolt flashes so lightning stays spatially grounded
        drawRect(Color(0xFFCDEEFF).copy(alpha = state.lightningFlashAlpha * 0.12f))
    }

    if (!state.isUnderground && state.dayPhase == DayPhase.NIGHT && state.skyDarknessAlpha > 0.45f) {
        for (i in 0 until 14) {
            val sx = ((i * 97 + 41) % 100) / 100f * size.width
            val sy = ((i * 53 + 17) % 24) / 100f * size.height
            val twinkle = 0.35f + 0.5f * abs(sin(state.elapsedTime * 1.8f + i))
            drawCircle(Color.White.copy(alpha = twinkle), 2.5f, Offset(sx, sy))
        }
    }
}

internal fun weatherHash01(cx: Int, cy: Int, idx: Int, salt: Int): Float {
    var h = cx * 374761393 + cy * 668265263 + idx * 1442695041 + salt * 73856093
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return ((h ushr 1) and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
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

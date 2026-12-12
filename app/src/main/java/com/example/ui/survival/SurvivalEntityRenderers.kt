package com.example.ui.survival

import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import com.example.survival.engine.CrystalBeamSegment
import com.example.survival.engine.SurfaceStructureInfo
import com.example.survival.model.BossAttackTelegraph
import com.example.survival.model.DungeonClueNote
import com.example.survival.model.DungeonEnemy
import com.example.survival.model.DungeonEntranceStyle
import com.example.survival.model.DungeonPuzzleElement
import com.example.survival.model.DungeonPuzzleKind
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EnemyKind
import com.example.survival.model.LoopEffectEvent
import com.example.survival.model.PlacedStructure
import com.example.survival.model.ResourceNode
import com.example.survival.model.SurfaceStructureType
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.WorldDropItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws full-3x3 architectural Dungeon Entrances directly on the surface map around entrance nodes.
 */
fun DrawScope.drawArchitecturalDungeonEntrance(
    node: ResourceNode,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float
) {
    val style = node.entranceStyle ?: DungeonEntranceStyle.CAVE_PASSAGE
    val primary = style.primaryColor
    val accent = style.accentColor
    val pulse = 0.72f + 0.28f * sin(time * 2.4f + node.gx)

    // 3x3 paved stone/earth courtyard pad around the portal
    drawRoundRect(
        color = primary.copy(alpha = 0.24f),
        topLeft = Offset(cx - cell * 1.38f, cy - cell * 1.15f),
        size = Size(cell * 2.76f, cell * 2.30f),
        cornerRadius = CornerRadius(cell * 0.34f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.44f * pulse), Color.Transparent),
            center = Offset(cx, cy),
            radius = cell * 1.15f
        ),
        radius = cell * 1.15f,
        center = Offset(cx, cy)
    )

    when (style) {
        DungeonEntranceStyle.ABANDONED_MINE_SHAFT -> {
            // Timber archway + wooden sleepers + dark tunnel
            drawRoundRect(Color(0xFF5D412A), Offset(cx - cell * 0.92f, cy - cell * 0.65f), Size(cell * 0.28f, cell * 1.20f), CornerRadius(cell * 0.06f))
            drawRoundRect(Color(0xFF5D412A), Offset(cx + cell * 0.64f, cy - cell * 0.65f), Size(cell * 0.28f, cell * 1.20f), CornerRadius(cell * 0.06f))
            drawRoundRect(Color(0xFF7D5836), Offset(cx - cell * 1.05f, cy - cell * 0.85f), Size(cell * 2.10f, cell * 0.32f), CornerRadius(cell * 0.08f))
            drawRoundRect(Color(0xFF161311), Offset(cx - cell * 0.56f, cy - cell * 0.52f), Size(cell * 1.12f, cell * 1.04f), CornerRadius(cell * 0.22f))
            // Hanging mine lantern
            drawCircle(accent, cell * 0.14f, Offset(cx - cell * 0.74f, cy - cell * 0.35f))
            // Leading tracks
            drawLine(Color(0xFF9BA4B0), Offset(cx - cell * 0.22f, cy + cell * 0.10f), Offset(cx - cell * 0.22f, cy + cell * 0.96f), cell * 0.07f)
            drawLine(Color(0xFF9BA4B0), Offset(cx + cell * 0.22f, cy + cell * 0.10f), Offset(cx + cell * 0.22f, cy + cell * 0.96f), cell * 0.07f)
        }
        DungeonEntranceStyle.ANCIENT_DOOR -> {
            // Monolith pillars & golden glyph doorframe
            drawRoundRect(Color(0xFF3E4552), Offset(cx - cell * 0.88f, cy - cell * 0.88f), Size(cell * 1.76f, cell * 1.66f), CornerRadius(cell * 0.22f))
            drawRoundRect(Color(0xFF171A21), Offset(cx - cell * 0.50f, cy - cell * 0.45f), Size(cell * 1.00f, cell * 1.05f), CornerRadius(cell * 0.18f))
            drawRoundRect(accent, Offset(cx - cell * 0.62f, cy - cell * 0.68f), Size(cell * 1.24f, cell * 0.18f), CornerRadius(cell * 0.05f))
            drawCircle(accent, cell * 0.13f, Offset(cx - cell * 0.68f, cy))
            drawCircle(accent, cell * 0.13f, Offset(cx + cell * 0.68f, cy))
        }
        DungeonEntranceStyle.MAGIC_PORTAL -> {
            drawCircle(Color(0xFF1B1230), cell * 0.78f, Offset(cx, cy))
            drawCircle(accent.copy(alpha = 0.78f), cell * 0.68f, Offset(cx, cy), style = Stroke(width = cell * 0.12f))
            drawCircle(primary.copy(alpha = 0.75f * pulse), cell * 0.46f, Offset(cx, cy))
            // Floating rune stones at corners
            for (k in 0 until 4) {
                val ang = time * 0.9f + k * (PI.toFloat() * 0.5f)
                drawCircle(Color(0xFFEBD4FF), cell * 0.11f, Offset(cx + cos(ang) * cell * 0.92f, cy + sin(ang) * cell * 0.92f))
            }
        }
        DungeonEntranceStyle.HOLLOW_TREE -> {
            // Giant twisted roots + emerald mossy canopy around hollow dark core
            drawCircle(Color(0xFF3B6E47), cell * 1.06f, Offset(cx, cy - cell * 0.22f))
            drawRoundRect(Color(0xFF5D3F29), Offset(cx - cell * 0.76f, cy - cell * 0.54f), Size(cell * 1.52f, cell * 1.18f), CornerRadius(cell * 0.44f))
            drawCircle(Color(0xFF140E18), cell * 0.44f, Offset(cx, cy + cell * 0.06f))
            drawCircle(accent.copy(alpha = 0.85f), cell * 0.11f, Offset(cx - cell * 0.52f, cy - cell * 0.20f))
            drawCircle(Color(0xFFF279C8), cell * 0.10f, Offset(cx + cell * 0.55f, cy + cell * 0.28f))
        }
        DungeonEntranceStyle.STONE_RUINS -> {
            // Fallen ruined columns + mosaic stairs
            drawRoundRect(primary, Offset(cx - cell * 0.96f, cy - cell * 0.86f), Size(cell * 0.36f, cell * 0.92f), CornerRadius(cell * 0.08f))
            drawRoundRect(primary, Offset(cx + cell * 0.60f, cy - cell * 0.86f), Size(cell * 0.36f, cell * 0.78f), CornerRadius(cell * 0.08f))
            drawRoundRect(Color(0xFF151922), Offset(cx - cell * 0.48f, cy - cell * 0.44f), Size(cell * 0.96f, cell * 0.96f), CornerRadius(cell * 0.20f))
            drawCircle(accent, cell * 0.14f, Offset(cx - cell * 0.78f, cy - cell * 0.68f))
            drawCircle(accent, cell * 0.14f, Offset(cx + cell * 0.78f, cy - cell * 0.68f))
        }
        DungeonEntranceStyle.CAVE_PASSAGE -> {
            drawCircle(Color(0xFF384152), cell * 0.88f, Offset(cx, cy - cell * 0.06f))
            drawCircle(Color(0xFF12151C), cell * 0.54f, Offset(cx, cy + cell * 0.06f))
            drawCircle(accent, cell * 0.14f, Offset(cx - cell * 0.66f, cy - cell * 0.32f))
            drawCircle(accent, cell * 0.12f, Offset(cx + cell * 0.68f, cy + cell * 0.18f))
        }
    }
}

/**
 * Draws decorative 5x5 architectural walls, ruins, tents, and pillars around open-world surface structures.
 */
fun DrawScope.drawSurfaceStructureLandmark(
    info: SurfaceStructureInfo,
    ax: Float,
    ay: Float,
    cell: Float
) {
    when (info.type) {
        SurfaceStructureType.CAMP -> {
            // Paved circle + tent + wooden barrels
            drawCircle(Color(0xFF7D6344).copy(alpha = 0.22f), cell * 2.1f, Offset(ax, ay))
            val tent = Path().apply {
                moveTo(ax - cell * 1.4f, ay - cell * 1.4f)
                lineTo(ax - cell * 0.5f, ay - cell * 0.7f)
                lineTo(ax - cell * 1.9f, ay - cell * 0.5f)
                close()
            }
            drawPath(tent, Color(0xFFD96452))
            drawRoundRect(Color(0xFF9C6D44), Offset(ax + cell * 0.9f, ay - cell * 1.1f), Size(cell * 0.55f, cell * 0.55f), CornerRadius(cell * 0.14f))
        }
        SurfaceStructureType.RUINED_HOUSE -> {
            // Corner stone walls around the chest without blocking walkable paths
            val wallCol = Color(0xFF6B7380).copy(alpha = 0.55f)
            drawRoundRect(Color(0xFF9C7A52).copy(alpha = 0.26f), Offset(ax - cell * 1.8f, ay - cell * 1.8f), Size(cell * 3.6f, cell * 3.6f), CornerRadius(cell * 0.18f))
            drawRoundRect(wallCol, Offset(ax - cell * 1.8f, ay - cell * 1.8f), Size(cell * 1.5f, cell * 0.35f), CornerRadius(cell * 0.08f))
            drawRoundRect(wallCol, Offset(ax - cell * 1.8f, ay - cell * 1.8f), Size(cell * 0.35f, cell * 1.4f), CornerRadius(cell * 0.08f))
            drawRoundRect(wallCol, Offset(ax + cell * 0.4f, ay + cell * 1.45f), Size(cell * 1.4f, cell * 0.35f), CornerRadius(cell * 0.08f))
        }
        SurfaceStructureType.WATCHTOWER -> {
            drawRoundRect(Color(0xFF4F6078).copy(alpha = 0.30f), Offset(ax - cell * 1.6f, ay - cell * 1.6f), Size(cell * 3.2f, cell * 3.2f), CornerRadius(cell * 0.22f))
            drawCircle(Color(0xFF7FA8C9).copy(alpha = 0.55f), cell * 0.24f, Offset(ax - cell * 1.3f, ay - cell * 1.3f))
            drawCircle(Color(0xFF7FA8C9).copy(alpha = 0.55f), cell * 0.24f, Offset(ax + cell * 1.3f, ay - cell * 1.3f))
            drawCircle(Color(0xFF7FA8C9).copy(alpha = 0.55f), cell * 0.24f, Offset(ax - cell * 1.3f, ay + cell * 1.3f))
            drawCircle(Color(0xFF7FA8C9).copy(alpha = 0.55f), cell * 0.24f, Offset(ax + cell * 1.3f, ay + cell * 1.3f))
        }
        SurfaceStructureType.SHRINE -> {
            drawCircle(Color(0xFFB36BFF).copy(alpha = 0.18f), cell * 2.0f, Offset(ax, ay))
            drawCircle(Color(0xFFD6B8FF).copy(alpha = 0.45f), cell * 1.55f, Offset(ax, ay), style = Stroke(width = cell * 0.08f))
            drawCircle(Color(0xFFFFD54F), cell * 0.16f, Offset(ax, ay - cell * 1.55f))
            drawCircle(Color(0xFFFFD54F), cell * 0.16f, Offset(ax, ay + cell * 1.55f))
        }
        SurfaceStructureType.MINER_POST -> {
            drawRoundRect(Color(0xFF564B43).copy(alpha = 0.28f), Offset(ax - cell * 1.7f, ay - cell * 1.7f), Size(cell * 3.4f, cell * 3.4f), CornerRadius(cell * 0.18f))
            drawLine(Color(0xFF8C6239), Offset(ax - cell * 1.4f, ay + cell * 1.2f), Offset(ax + cell * 1.4f, ay + cell * 1.2f), cell * 0.10f)
        }
        SurfaceStructureType.HIDEOUT -> {
            drawRoundRect(Color(0xFF3E4F3D).copy(alpha = 0.25f), Offset(ax - cell * 1.6f, ay - cell * 1.6f), Size(cell * 3.2f, cell * 3.2f), CornerRadius(cell * 0.40f))
            drawCircle(Color(0xFFF285D0).copy(alpha = 0.40f), cell * 0.25f, Offset(ax - cell * 1.2f, ay - cell * 1.1f))
            drawCircle(Color(0xFFF285D0).copy(alpha = 0.40f), cell * 0.22f, Offset(ax + cell * 1.2f, ay + cell * 1.1f))
        }
    }
}

/**
 * Renders 1x1 full floor tiles cleanly underneath furniture, walls, and the snake.
 */
fun DrawScope.drawFullFloorStructure(struct: PlacedStructure, cx: Float, cy: Float, cell: Float) {
    val left = cx - cell * 0.50f
    val top = cy - cell * 0.50f
    val full = cell + 1f
    drawRect(struct.type.primaryColor, Offset(left, top), Size(full, full))
    when (struct.type) {
        SurvivalItemType.GOLD_HIVE_BLOCK -> {
            drawRoundRect(
                struct.type.accentColor.copy(alpha = 0.45f),
                Offset(cx - cell * 0.28f, cy - cell * 0.28f),
                Size(cell * 0.56f, cell * 0.56f),
                CornerRadius(cell * 0.14f),
                style = Stroke(width = cell * 0.05f)
            )
        }
        SurvivalItemType.MUSHROOM_PLANK, SurvivalItemType.SAKURA_PLANK -> {
            drawLine(struct.type.accentColor.copy(alpha = 0.55f), Offset(left, cy - cell * 0.16f), Offset(left + full, cy - cell * 0.16f), cell * 0.04f)
            drawLine(struct.type.accentColor.copy(alpha = 0.55f), Offset(left, cy + cell * 0.16f), Offset(left + full, cy + cell * 0.16f), cell * 0.04f)
        }
        else -> {
            // Planks with crisp border seam
            drawLine(struct.type.accentColor.copy(alpha = 0.65f), Offset(left, cy - cell * 0.18f), Offset(left + full, cy - cell * 0.18f), cell * 0.045f)
            drawLine(struct.type.accentColor.copy(alpha = 0.65f), Offset(left, cy + cell * 0.16f), Offset(left + full, cy + cell * 0.16f), cell * 0.045f)
            drawRect(struct.type.accentColor.copy(alpha = 0.35f), Offset(left, top), Size(full, full), style = Stroke(width = cell * 0.03f))
        }
    }
}

/**
 * Renders N/E/S/W auto-tiling seamless walls (Bitmask: 1=N, 2=E, 4=S, 8=W).
 */
fun DrawScope.drawAutoTiledWall(
    struct: PlacedStructure,
    connectMask: Int,
    cx: Float,
    cy: Float,
    cell: Float
) {
    val p = struct.type.primaryColor
    val a = struct.type.accentColor
    val left = cx - cell * 0.44f
    val top = cy - cell * 0.44f
    val core = cell * 0.88f

    if (struct.type == SurvivalItemType.FENCE) {
        drawCircle(p, cell * 0.18f, Offset(cx, cy))
        if ((connectMask and 1) != 0) drawRect(a, Offset(cx - cell * 0.08f, cy - cell * 0.5f), Size(cell * 0.16f, cell * 0.5f))
        if ((connectMask and 2) != 0) drawRect(a, Offset(cx, cy - cell * 0.08f), Size(cell * 0.5f, cell * 0.16f))
        if ((connectMask and 4) != 0) drawRect(a, Offset(cx - cell * 0.08f, cy), Size(cell * 0.16f, cell * 0.5f))
        if ((connectMask and 8) != 0) drawRect(a, Offset(cx - cell * 0.5f, cy - cell * 0.08f), Size(cell * 0.5f, cell * 0.16f))
        drawCircle(a, cell * 0.10f, Offset(cx, cy))
        return
    }

    // Core block + extend seamlessly to connected neighbors so zero gap appears between wall tiles
    val extL = if ((connectMask and 8) != 0) cx - cell * 0.52f else left
    val extT = if ((connectMask and 1) != 0) cy - cell * 0.52f else top
    val extR = if ((connectMask and 2) != 0) cx + cell * 0.52f else cx + cell * 0.44f
    val extB = if ((connectMask and 4) != 0) cy + cell * 0.52f else cy + cell * 0.44f

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(extL + cell * 0.04f, extT + cell * 0.07f),
        size = Size(extR - extL, extB - extT),
        cornerRadius = CornerRadius(cell * 0.08f)
    )
    drawRoundRect(
        color = p,
        topLeft = Offset(extL, extT),
        size = Size(extR - extL, extB - extT),
        cornerRadius = CornerRadius(cell * 0.08f)
    )
    // Highlight bevel cap
    drawRoundRect(
        color = a.copy(alpha = 0.42f),
        topLeft = Offset(cx - core * 0.34f, cy - core * 0.36f),
        size = Size(core * 0.68f, core * 0.32f),
        cornerRadius = CornerRadius(cell * 0.06f)
    )
    drawRoundRect(
        color = a.copy(alpha = 0.45f),
        topLeft = Offset(extL, extT),
        size = Size(extR - extL, extB - extT),
        cornerRadius = CornerRadius(cell * 0.08f),
        style = Stroke(width = cell * 0.045f)
    )
}

/**
 * Renders animated swinging doors & gates (`openRatio`: 0=closed, 1=open).
 */
fun DrawScope.drawAnimatedDoor(
    struct: PlacedStructure,
    openRatio: Float,
    cx: Float,
    cy: Float,
    cell: Float
) {
    val p = struct.type.primaryColor
    val a = struct.type.accentColor
    rotate(degrees = struct.rotation * 90f, pivot = Offset(cx, cy)) {
        // Side hinges / posts
        drawRoundRect(p, Offset(cx - cell * 0.46f, cy - cell * 0.36f), Size(cell * 0.16f, cell * 0.72f), CornerRadius(cell * 0.05f))
        drawRoundRect(p, Offset(cx + cell * 0.30f, cy - cell * 0.36f), Size(cell * 0.16f, cell * 0.72f), CornerRadius(cell * 0.05f))

        // Swing door leaf around left hinge (-78 deg when fully open)
        val swingAngle = -78f * openRatio.coerceIn(0f, 1f)
        val hinge = Offset(cx - cell * 0.30f, cy)
        rotate(degrees = swingAngle, pivot = hinge) {
            drawRoundRect(
                color = a,
                topLeft = Offset(hinge.x, cy - cell * 0.12f),
                size = Size(cell * 0.60f, cell * 0.24f),
                cornerRadius = CornerRadius(cell * 0.06f)
            )
            drawCircle(Color(0xFFFFD54F), cell * 0.055f, Offset(hinge.x + cell * 0.46f, cy))
        }
    }
}

/**
 * Draws bespoke extra dungeon tiles (`RAIL_FLOOR`, `PUZZLE_GATE`, `TEMP_BRIDGE`, `HEATED_FLOOR`).
 */
fun DrawScope.drawExtraDungeonTile(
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
        DungeonTileKind.RAIL_FLOOR -> {
            drawRect(if (checker) type.floorLight else type.floorDark, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
            drawRect(Color(0xFF6E4E32), Offset(left + cell * 0.12f, top + cell * 0.20f), Size(cell * 0.76f, cell * 0.12f))
            drawRect(Color(0xFF6E4E32), Offset(left + cell * 0.12f, top + cell * 0.68f), Size(cell * 0.76f, cell * 0.12f))
            drawLine(Color(0xFFB5C2CF), Offset(left + cell * 0.24f, top), Offset(left + cell * 0.24f, top + cell + 0.8f), cell * 0.07f)
            drawLine(Color(0xFFB5C2CF), Offset(left + cell * 0.76f, top), Offset(left + cell * 0.76f, top + cell + 0.8f), cell * 0.07f)
        }
        DungeonTileKind.PUZZLE_GATE -> {
            drawRect(Color(0xFF28201E), Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
            for (k in 0..2) {
                val barX = left + cell * (0.20f + k * 0.28f)
                drawLine(type.accentColor, Offset(barX, top + cell * 0.06f), Offset(barX, top + cell * 0.94f), cell * 0.09f, StrokeCap.Round)
            }
            drawRoundRect(type.accentColor, Offset(left + cell * 0.08f, top + cell * 0.36f), Size(cell * 0.84f, cell * 0.24f), CornerRadius(cell * 0.06f))
        }
        DungeonTileKind.TEMP_BRIDGE -> {
            drawRect(type.floorDark, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
            drawRoundRect(type.accentColor.copy(alpha = 0.75f), Offset(left + cell * 0.05f, top + cell * 0.05f), Size(cell * 0.90f, cell * 0.90f), CornerRadius(cell * 0.08f))
            drawLine(Color.White.copy(alpha = 0.40f), Offset(left + cell * 0.14f, top + cell * 0.5f), Offset(left + cell * 0.86f, top + cell * 0.5f), cell * 0.06f)
        }
        DungeonTileKind.HEATED_FLOOR -> {
            val glow = 0.7f + 0.3f * sin(time * 3.5f + gx + gy)
            drawRect(Color(0xFF4A1E1B), Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
            drawCircle(Color(0xFFFF6D3B).copy(alpha = 0.62f * glow), cell * 0.38f, Offset(left + cell * 0.5f, top + cell * 0.5f))
            drawCircle(Color(0xFFFFD15C).copy(alpha = 0.55f * glow), cell * 0.18f, Offset(left + cell * 0.5f, top + cell * 0.5f))
        }
        else -> Unit
    }
}

/**
 * Draws dungeon puzzle elements + clue steles + active crystal laser beams.
 */
fun DrawScope.drawDungeonPuzzleLayer(
    dungeonType: DungeonType?,
    width: Int,
    height: Int,
    tiles: List<DungeonTileKind>,
    puzzleElements: List<DungeonPuzzleElement>,
    clueNotes: List<DungeonClueNote>,
    camX: Float,
    camY: Float,
    halfW: Float,
    halfH: Float,
    cell: Float,
    time: Float
) {
    // 1. Live Crystal Beam Raycast when in CRYSTAL_LABYRINTH
    if (dungeonType == DungeonType.CRYSTAL_LABYRINTH && width > 0 && tiles.size >= width * height) {
        val beams = computeRenderCrystalBeams(width, height, tiles, puzzleElements)
        val pulse = 0.75f + 0.25f * sin(time * 6f)
        for (seg in beams) {
            val x1 = halfW + (seg.x1 - camX) * cell
            val y1 = halfH + (seg.y1 - camY) * cell
            val x2 = halfW + (seg.x2 - camX) * cell
            val y2 = halfH + (seg.y2 - camY) * cell
            drawLine(Color(0xFF4BE6DC).copy(alpha = 0.38f * pulse), Offset(x1, y1), Offset(x2, y2), strokeWidth = cell * 0.24f, cap = StrokeCap.Round)
            drawLine(Color(0xFFE6FFF9), Offset(x1, y1), Offset(x2, y2), strokeWidth = cell * 0.09f, cap = StrokeCap.Round)
        }
    }

    // 2. Interactive Puzzle Elements
    for (el in puzzleElements) {
        val sx = halfW + (el.gx - camX) * cell
        val sy = halfH + (el.gy - camY) * cell
        val active = el.state > 0
        val pulse = 0.75f + 0.25f * sin(time * 4f + el.gx)
        when (el.kind) {
            "lever", "rail_switch" -> {
                drawRoundRect(Color(0xFF454E59), Offset(sx - cell * 0.26f, sy - cell * 0.20f), Size(cell * 0.52f, cell * 0.40f), CornerRadius(cell * 0.10f))
                val leverAng = if (active) 35f else -35f
                rotate(leverAng, Offset(sx, sy)) {
                    drawLine(Color(0xFFFFD166), Offset(sx, sy), Offset(sx, sy - cell * 0.32f), cell * 0.09f, StrokeCap.Round)
                }
                drawCircle(if (active) Color(0xFF56F29A) else Color(0xFFE86A42), cell * 0.11f, Offset(sx, sy))
            }
            "mushroom_node" -> {
                val capCol = if (active) Color(0xFFFF82D8) else Color(0xFF7D4B6B)
                if (active) drawCircle(capCol.copy(alpha = 0.42f * pulse), cell * 0.52f, Offset(sx, sy))
                drawCircle(capCol, cell * 0.28f, Offset(sx, sy))
                drawCircle(Color.White.copy(alpha = if (active) 0.9f else 0.35f), cell * 0.10f, Offset(sx, sy))
            }
            "emitter" -> {
                drawCircle(Color(0xFF4BE6DC).copy(alpha = 0.40f), cell * 0.48f, Offset(sx, sy))
                drawCircle(Color(0xFF289CB0), cell * 0.26f, Offset(sx, sy))
                drawCircle(Color.White, cell * 0.11f, Offset(sx + cell * 0.12f, sy))
            }
            "receiver" -> {
                val litCol = if (active) Color(0xFF56F29A) else Color(0xFF4F6C7A)
                drawCircle(litCol.copy(alpha = 0.40f * pulse), cell * 0.46f, Offset(sx, sy))
                drawRoundRect(litCol, Offset(sx - cell * 0.22f, sy - cell * 0.22f), Size(cell * 0.44f, cell * 0.44f), CornerRadius(cell * 0.12f))
            }
            "mirror" -> {
                drawCircle(Color(0xFF2B4657), cell * 0.32f, Offset(sx, sy))
                val rotDeg = when (el.state % 4) {
                    1 -> -45f
                    2 -> 45f
                    3 -> 90f
                    else -> 0f
                }
                rotate(rotDeg, Offset(sx, sy)) {
                    drawRoundRect(Color(0xFFB8FFF9), Offset(sx - cell * 0.28f, sy - cell * 0.06f), Size(cell * 0.56f, cell * 0.12f), CornerRadius(cell * 0.04f))
                }
            }
            "rune_plate" -> {
                val col = if (active) Color(0xFFFFD54F) else Color(0xFF6B778C)
                drawRoundRect(Color(0xFF252B36), Offset(sx - cell * 0.34f, sy - cell * 0.34f), Size(cell * 0.68f, cell * 0.68f), CornerRadius(cell * 0.12f))
                drawCircle(col, cell * 0.20f, Offset(sx, sy), style = Stroke(width = cell * 0.06f))
                if (active) drawCircle(col.copy(alpha = 0.7f), cell * 0.10f, Offset(sx, sy))
            }
            "valve" -> {
                val col = if (active) Color(0xFF56E39F) else Color(0xFFFF6D3B)
                drawCircle(col, cell * 0.28f, Offset(sx, sy), style = Stroke(width = cell * 0.08f))
                drawLine(col, Offset(sx - cell * 0.24f, sy), Offset(sx + cell * 0.24f, sy), cell * 0.06f)
                drawLine(col, Offset(sx, sy - cell * 0.24f), Offset(sx, sy + cell * 0.24f), cell * 0.06f)
            }
        }
    }

    // 3. Clue Notes / Ancient Steles
    for (note in clueNotes) {
        val sx = halfW + (note.gx - camX) * cell
        val sy = halfH + (note.gy - camY) * cell
        drawCircle(Color(0xFFFFE57F).copy(alpha = 0.24f), cell * 0.44f, Offset(sx, sy))
        drawRoundRect(Color(0xFFE6C88A), Offset(sx - cell * 0.20f, sy - cell * 0.24f), Size(cell * 0.40f, cell * 0.48f), CornerRadius(cell * 0.08f))
        drawLine(Color(0xFF5E4226), Offset(sx - cell * 0.12f, sy - cell * 0.08f), Offset(sx + cell * 0.12f, sy - cell * 0.08f), cell * 0.04f)
        drawLine(Color(0xFF5E4226), Offset(sx - cell * 0.12f, sy + cell * 0.06f), Offset(sx + cell * 0.12f, sy + cell * 0.06f), cell * 0.04f)
    }
}

private fun computeRenderCrystalBeams(
    width: Int,
    height: Int,
    tiles: List<DungeonTileKind>,
    puzzleElements: List<DungeonPuzzleElement>
): List<CrystalBeamSegment> {
    val emitter = puzzleElements.firstOrNull { it.kind == "emitter" } ?: return emptyList()
    val receivers = puzzleElements.filter { it.kind == "receiver" }
    val mirrors = puzzleElements.filter { it.kind == "mirror" }.associateBy { it.gx to it.gy }
    val segments = ArrayList<CrystalBeamSegment>(6)
    var cx = emitter.gx
    var cy = emitter.gy
    var dx = 1
    var dy = 0
    var prevX = cx.toFloat()
    var prevY = cy.toFloat()
    var steps = 0
    while (steps < 36) {
        steps++
        cx += dx
        cy += dy
        if (cx !in 0 until width || cy !in 0 until height) break
        val tile = tiles[cy * width + cx]
        if (tile == DungeonTileKind.WALL || tile == DungeonTileKind.VOID) {
            segments.add(CrystalBeamSegment(prevX, prevY, cx - dx * 0.45f, cy - dy * 0.45f))
            break
        }
        if (receivers.any { it.gx == cx && it.gy == cy }) {
            segments.add(CrystalBeamSegment(prevX, prevY, cx.toFloat(), cy.toFloat()))
            break
        }
        val mir = mirrors[cx to cy]
        if (mir != null) {
            segments.add(CrystalBeamSegment(prevX, prevY, cx.toFloat(), cy.toFloat()))
            prevX = cx.toFloat()
            prevY = cy.toFloat()
            when (mir.state % 4) {
                1 -> { val ndx = -dy; val ndy = -dx; dx = ndx; dy = ndy }
                2 -> { val ndx = dy; val ndy = dx; dx = ndx; dy = ndy }
                3 -> { dx = -dx; dy = -dy }
            }
        }
    }
    return segments
}

/**
 * Draws detailed multi-part Mobs, Mini-Bosses & Main Bosses with Phase 2 aura and health/crit labels.
 */
fun DrawScope.drawDetailedDungeonEnemy(
    enemy: DungeonEnemy,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    labelPaint: AndroidPaint
) {
    val isBoss = enemy.kind.isBoss
    val isMini = enemy.isMiniBoss
    val scale = when {
        isBoss -> 0.56f
        isMini -> 0.40f
        else -> 0.30f
    }
    val r = cell * scale
    val bob = sin(time * 4.5f + enemy.x) * cell * 0.04f
    val hurtTint = enemy.hurtFlashSec > 0.02f
    val phase2 = enemy.phase >= 2

    if (phase2) {
        val ragePulse = 0.65f + 0.35f * sin(time * 7f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFF4D6D).copy(alpha = 0.46f * ragePulse), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.95f
            ),
            radius = r * 1.95f,
            center = Offset(cx, cy)
        )
    }

    if (enemy.pulseAlpha > 0.02f) {
        drawCircle(
            color = enemy.kind.accentColor.copy(alpha = enemy.pulseAlpha * 0.5f),
            radius = r * (2.1f - enemy.pulseAlpha * 0.4f),
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.08f)
        )
    }

    drawCircle(Color.Black.copy(alpha = 0.25f), r * 0.92f, Offset(cx, cy + r * 0.38f))

    val primaryCol = if (hurtTint) Color(0xFFFF9AA8) else enemy.kind.primaryColor
    val accentCol = enemy.kind.accentColor

    when (enemy.kind) {
        EnemyKind.STONE_BEETLE, EnemyKind.MINIBOSS_OVERSEER, EnemyKind.BOSS_STONE_GOLEM -> {
            // Segmented legs & horns
            for (s in -1..1) {
                drawLine(Color(0xFF2B3038), Offset(cx - r * 1.15f, cy + s * r * 0.4f + bob), Offset(cx + r * 1.15f, cy + s * r * 0.4f + bob), cell * 0.06f, StrokeCap.Round)
            }
            drawRoundRect(primaryCol, Offset(cx - r * 0.95f, cy - r * 0.85f + bob), Size(r * 1.9f, r * 1.7f), CornerRadius(r * 0.48f))
            drawRoundRect(accentCol.copy(alpha = 0.72f), Offset(cx - r * 0.65f, cy - r * 0.55f + bob), Size(r * 1.3f, r * 0.42f), CornerRadius(r * 0.22f))
            drawCircle(Color(0xFFFFE066), r * 0.16f, Offset(cx - r * 0.34f, cy - r * 0.12f + bob))
            drawCircle(Color(0xFFFFE066), r * 0.16f, Offset(cx + r * 0.34f, cy - r * 0.12f + bob))
        }
        EnemyKind.GLOW_SHROOM_FIEND, EnemyKind.MINIBOSS_SPORE_MATRIARCH, EnemyKind.BOSS_MUSHROOM_WARDEN -> {
            drawRoundRect(Color(0xFFF6E7D7), Offset(cx - r * 0.42f, cy - r * 0.05f + bob), Size(r * 0.84f, r * 0.90f), CornerRadius(r * 0.22f))
            drawRoundRect(primaryCol, Offset(cx - r * 1.05f, cy - r * 0.92f + bob), Size(r * 2.10f, r * 1.05f), CornerRadius(r * 0.56f))
            drawCircle(accentCol, r * 0.20f, Offset(cx - r * 0.44f, cy - r * 0.48f + bob))
            drawCircle(accentCol, r * 0.16f, Offset(cx + r * 0.40f, cy - r * 0.42f + bob))
            drawCircle(Color(0xFFFF3D7F), r * 0.13f, Offset(cx - r * 0.18f, cy + r * 0.24f + bob))
            drawCircle(Color(0xFFFF3D7F), r * 0.13f, Offset(cx + r * 0.18f, cy + r * 0.24f + bob))
        }
        EnemyKind.CRYSTAL_GUARD, EnemyKind.MINIBOSS_PRISM_GOLEM, EnemyKind.BOSS_CRYSTAL_DRAGON -> {
            drawCircle(accentCol.copy(alpha = 0.28f), r * 1.35f, Offset(cx, cy + bob))
            val diamond = Path().apply {
                moveTo(cx, cy - r * 1.18f + bob)
                lineTo(cx + r * 1.05f, cy + bob)
                lineTo(cx, cy + r * 1.08f + bob)
                lineTo(cx - r * 1.05f, cy + bob)
                close()
            }
            drawPath(diamond, primaryCol)
            drawPath(diamond, accentCol, style = Stroke(width = cell * 0.05f))
            drawCircle(Color.White, r * 0.22f, Offset(cx, cy - r * 0.16f + bob))
        }
        EnemyKind.ANCIENT_GUARDIAN, EnemyKind.MINIBOSS_RUIN_KNIGHT, EnemyKind.BOSS_ANCIENT_KEEPER -> {
            drawRoundRect(primaryCol, Offset(cx - r * 0.88f, cy - r * 0.92f + bob), Size(r * 1.76f, r * 1.84f), CornerRadius(r * 0.30f))
            drawCircle(accentCol, r * 0.58f, Offset(cx, cy + bob), style = Stroke(width = cell * 0.07f))
            drawCircle(Color(0xFFFFE57F), r * 0.18f, Offset(cx - r * 0.28f, cy - r * 0.18f + bob))
            drawCircle(Color(0xFFFFE57F), r * 0.18f, Offset(cx + r * 0.28f, cy - r * 0.18f + bob))
        }
        EnemyKind.MAGMA_ELEMENTAL, EnemyKind.MINIBOSS_MAGMA_DRAKE, EnemyKind.BOSS_INFERNO_TITAN -> {
            drawCircle(Color(0xFFFF6D3B).copy(alpha = 0.34f), r * 1.35f, Offset(cx, cy + bob))
            drawCircle(primaryCol, r, Offset(cx, cy + bob))
            drawCircle(accentCol, r * 0.54f, Offset(cx, cy - r * 0.10f + bob))
            drawCircle(Color.White, r * 0.16f, Offset(cx - r * 0.28f, cy - r * 0.12f + bob))
            drawCircle(Color.White, r * 0.16f, Offset(cx + r * 0.28f, cy - r * 0.12f + bob))
        }
        EnemyKind.UNDERGROUND_SLIME -> {
            drawRoundRect(primaryCol, Offset(cx - r, cy - r * 0.7f + bob), Size(r * 2f, r * 1.45f), CornerRadius(r * 0.8f))
            drawCircle(accentCol, r * 0.35f, Offset(cx - r * 0.25f, cy - r * 0.2f + bob))
        }
    }

    // Mini-boss & Boss crown badge
    if (isBoss || isMini) {
        val crownCol = if (isBoss) Color(0xFFFFD54F) else Color(0xFF70F5FF)
        drawCircle(crownCol, cell * 0.12f, Offset(cx, cy - r - cell * 0.08f + bob))
    }

    // Overhead HP Bar
    if (enemy.hp < enemy.maxHp || isBoss || isMini) {
        val barW = cell * (if (isBoss) 1.30f else if (isMini) 1.05f else 0.78f)
        val barH = cell * 0.11f
        val barTop = cy - r - cell * 0.25f
        drawRoundRect(Color(0xFF141820).copy(alpha = 0.85f), Offset(cx - barW * 0.5f, barTop), Size(barW, barH), CornerRadius(barH * 0.5f))
        val ratio = (enemy.hp / enemy.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        drawRoundRect(if (phase2) Color(0xFFFF3864) else Color(0xFFFF5E6C), Offset(cx - barW * 0.5f, barTop), Size(barW * ratio, barH), CornerRadius(barH * 0.5f))
    }

    val dmgTxt = enemy.lastDamageText
    if (dmgTxt != null && enemy.hurtFlashSec > 0.01f) {
        drawIntoCanvas { canvas ->
            labelPaint.textSize = cell * 0.26f
            labelPaint.color = if (dmgTxt.startsWith("КРИТ")) android.graphics.Color.rgb(255, 224, 92) else android.graphics.Color.WHITE
            canvas.nativeCanvas.drawText(dmgTxt, cx, cy - r - cell * 0.36f, labelPaint)
        }
    }
}

fun DrawScope.drawBossAttackTelegraph(
    t: BossAttackTelegraph,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float
) {
    val sx = halfW + (t.x - camX) * cell
    val sy = halfH + (t.y - camY) * cell
    val maxR = t.radius * cell
    val prog = (1f - (t.remainingSec / t.totalSec.coerceAtLeast(0.01f))).coerceIn(0f, 1f)
    val col = Color(t.colorArgb.toInt())
    drawCircle(col.copy(alpha = 0.16f + 0.18f * prog), maxR, Offset(sx, sy))
    drawCircle(col.copy(alpha = 0.82f), maxR * prog, Offset(sx, sy), style = Stroke(width = cell * 0.07f))
    drawCircle(col, maxR, Offset(sx, sy), style = Stroke(width = cell * 0.05f))
}

fun DrawScope.drawWorldDropItem(
    drop: WorldDropItem,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float,
    time: Float
) {
    val sx = halfW + (drop.x - camX) * cell
    val sy = halfH + (drop.y - camY) * cell + sin(time * 4f + drop.x) * cell * 0.05f
    val col = drop.item.primaryColor
    val rarityCol = drop.item.effectiveRarity.color
    drawCircle(rarityCol.copy(alpha = 0.35f), cell * 0.30f, Offset(sx, sy))
    drawCircle(col, cell * 0.19f, Offset(sx, sy))
    drawCircle(drop.item.accentColor, cell * 0.09f, Offset(sx - cell * 0.04f, sy - cell * 0.04f))
}

fun DrawScope.drawLoopHarvestEffect(
    eff: LoopEffectEvent,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float
) {
    if (eff.points.size < 3) return
    val alpha = (eff.remainingSec / eff.maxSec.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
    val path = Path()
    eff.points.forEachIndexed { idx, p ->
        val sx = halfW + (p.x - camX) * cell
        val sy = halfH + (p.y - camY) * cell
        if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
    }
    path.close()
    val col = Color(eff.accentHex.toInt())
    drawPath(path, col.copy(alpha = 0.22f * alpha))
    drawPath(path, col.copy(alpha = 0.85f * alpha), style = Stroke(width = cell * 0.12f, join = StrokeJoin.Round))
}

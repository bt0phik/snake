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
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.survival.engine.CrystalBeamSegment
import com.example.survival.engine.SurfaceStructureInfo
import com.example.survival.model.BossAttackTelegraph
import com.example.survival.model.CabinFurnitureKind
import com.example.survival.model.DayPhase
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
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SnakePoint
import com.example.survival.model.SurfaceCabinLayout
import com.example.survival.model.SurfaceStructureType
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.WorldDropItem
import com.example.ui.components.drawThematicEntranceSteps
import com.example.world.WorldNoise
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws full architectural Dungeon Buildings (~5.4 x 4.2 tiles) inside the 9x7 cleared courtyard.
 * Noticeably grander than surface cabins, with walls, roofs, windows, biome trim, and arched portals.
 */
fun DrawScope.drawArchitecturalDungeonEntrance(
    node: ResourceNode,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    openRatio: Float = 0f
) {
    val dType = node.dungeonType ?: DungeonType.ABANDONED_MINE
    val open = openRatio.coerceIn(0f, 1f)
    val smoothOpen = open * open * (3f - 2f * open)
    val pulse = 0.72f + 0.28f * sin(time * 2.4f + node.gx)

    val wallBase = when (dType) {
        DungeonType.ABANDONED_MINE -> Color(0xFF5D4635)
        DungeonType.MUSHROOM_DUNGEON -> Color(0xFF5B3B5C)
        DungeonType.CRYSTAL_LABYRINTH -> Color(0xFF284F66)
        DungeonType.ANCIENT_RUINS -> Color(0xFF7D7465)
        DungeonType.FIRE_CATACOMBS -> Color(0xFF2E2020)
    }
    val roofBase = when (dType) {
        DungeonType.ABANDONED_MINE -> Color(0xFF7D4E2D)
        DungeonType.MUSHROOM_DUNGEON -> Color(0xFF9C4786)
        DungeonType.CRYSTAL_LABYRINTH -> Color(0xFF347C99)
        DungeonType.ANCIENT_RUINS -> Color(0xFFA08C68)
        DungeonType.FIRE_CATACOMBS -> Color(0xFF7A2418)
    }
    val accent = dType.accentColor
    val wallShadow = lerpRendererColor(wallBase, Color.Black, 0.36f)
    val roofHi = lerpRendererColor(roofBase, Color.White, 0.22f)
    val roofShade = lerpRendererColor(roofBase, Color.Black, 0.28f)

    // Flagstone threshold courtyard plaza leading cleanly into the doorway
    drawRoundRect(
        color = wallShadow.copy(alpha = 0.30f),
        topLeft = Offset(cx - cell * 3.1f, cy - cell * 2.1f),
        size = Size(cell * 6.2f, cell * 4.9f),
        cornerRadius = CornerRadius(cell * 0.42f)
    )
    // Walk-in welcome path slab directly below doorway
    drawRoundRect(
        color = lerpRendererColor(wallBase, Color.White, 0.14f).copy(alpha = 0.45f),
        topLeft = Offset(cx - cell * 0.92f, cy + cell * 0.92f),
        size = Size(cell * 1.84f, cell * 1.45f),
        cornerRadius = CornerRadius(cell * 0.22f)
    )

    // Building footprint (~5.2 x 3.6 tiles) + drop shadow
    val bW = cell * 5.2f
    val bH = cell * 3.6f
    val bLeft = cx - bW * 0.5f
    val bTop = cy - bH * 0.58f

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(bLeft + cell * 0.18f, bTop + cell * 0.22f),
        size = Size(bW, bH),
        cornerRadius = CornerRadius(cell * 0.36f)
    )

    // Main architectural walls
    drawRoundRect(
        color = wallBase,
        topLeft = Offset(bLeft, bTop),
        size = Size(bW, bH),
        cornerRadius = CornerRadius(cell * 0.34f)
    )
    drawRoundRect(
        color = wallShadow,
        topLeft = Offset(bLeft, bTop),
        size = Size(bW, bH),
        cornerRadius = CornerRadius(cell * 0.34f),
        style = Stroke(width = cell * 0.12f)
    )

    // Distinct architectural roof & silhouette per DungeonType
    val roofW = bW - cell * 0.34f
    val roofH = bH * 0.54f
    val roofLeft = cx - roofW * 0.5f
    val roofTop = bTop + cell * 0.12f
    when (dType) {
        DungeonType.ANCIENT_RUINS -> {
            // Stepped weathered sandstone ziggurat temple with corner pillars
            drawRoundRect(roofBase, Offset(roofLeft, roofTop), Size(roofW, roofH), CornerRadius(cell * 0.22f))
            drawRoundRect(roofHi, Offset(roofLeft + cell * 0.42f, roofTop + cell * 0.20f), Size(roofW - cell * 0.84f, roofH - cell * 0.42f), CornerRadius(cell * 0.14f))
            drawRoundRect(roofShade, Offset(roofLeft + cell * 0.18f, roofTop + roofH * 0.46f), Size(roofW - cell * 0.36f, cell * 0.18f), CornerRadius(cell * 0.06f))
            // Corner carved temple pillars
            val pS = cell * 0.72f
            for (pt in listOf(
                Offset(bLeft - cell * 0.12f, bTop - cell * 0.12f),
                Offset(bLeft + bW - pS + cell * 0.12f, bTop - cell * 0.12f),
                Offset(bLeft - cell * 0.12f, bTop + bH - pS + cell * 0.12f),
                Offset(bLeft + bW - pS + cell * 0.12f, bTop + bH - pS + cell * 0.12f)
            )) {
                drawRoundRect(wallShadow, pt, Size(pS, pS), CornerRadius(cell * 0.12f))
                drawRoundRect(roofHi, Offset(pt.x + cell * 0.10f, pt.y + cell * 0.10f), Size(pS - cell * 0.20f, pS - cell * 0.20f), CornerRadius(cell * 0.08f))
            }
        }
        DungeonType.ABANDONED_MINE -> {
            // Sloped timber cabin roof with crossbeams & protruding mine rails
            drawRoundRect(roofBase, Offset(roofLeft, roofTop), Size(roofW, roofH), CornerRadius(cell * 0.20f))
            for (plank in 0..4) {
                val py = roofTop + cell * (0.20f + plank * 0.34f)
                if (py < roofTop + roofH - cell * 0.12f) {
                    drawLine(roofShade.copy(alpha = 0.70f), Offset(roofLeft + cell * 0.12f, py), Offset(roofLeft + roofW - cell * 0.12f, py), cell * 0.055f)
                }
            }
            // Mine rails emerging straight out of the walk-in portal
            for (tie in 0..3) {
                val ty = cy + cell * (0.85f + tie * 0.34f)
                drawRoundRect(Color(0xFF6B4C30), Offset(cx - cell * 0.42f, ty), Size(cell * 0.84f, cell * 0.10f), CornerRadius(cell * 0.04f))
            }
            drawLine(Color(0xFFBAC4D0), Offset(cx - cell * 0.24f, cy + cell * 0.25f), Offset(cx - cell * 0.24f, cy + cell * 2.15f), cell * 0.08f)
            drawLine(Color(0xFFBAC4D0), Offset(cx + cell * 0.24f, cy + cell * 0.25f), Offset(cx + cell * 0.24f, cy + cell * 2.15f), cell * 0.08f)
        }
        DungeonType.MUSHROOM_DUNGEON -> {
            // Giant hollowed toadstool cottage roof with spots & bioluminescent trim
            drawOval(roofShade, Offset(roofLeft - cell * 0.20f, roofTop - cell * 0.24f), Size(roofW + cell * 0.40f, roofH + cell * 0.56f))
            drawOval(roofBase, Offset(roofLeft - cell * 0.12f, roofTop - cell * 0.30f), Size(roofW + cell * 0.24f, roofH + cell * 0.44f))
            drawCircle(Color(0xFFFFD6F0).copy(alpha = 0.85f), cell * 0.30f, Offset(cx - cell * 1.15f, roofTop + cell * 0.45f))
            drawCircle(Color(0xFFFFD6F0).copy(alpha = 0.78f), cell * 0.22f, Offset(cx + cell * 1.25f, roofTop + cell * 0.56f))
            drawCircle(Color.White.copy(alpha = 0.82f), cell * 0.20f, Offset(cx + cell * 0.10f, roofTop + cell * 0.24f))
        }
        DungeonType.CRYSTAL_LABYRINTH -> {
            // Faceted crystal sanctum roof with geometric prism peak
            drawRoundRect(roofBase, Offset(roofLeft, roofTop), Size(roofW, roofH), CornerRadius(cell * 0.26f))
            val prism = Path().apply {
                moveTo(cx, roofTop - cell * 0.32f)
                lineTo(cx + cell * 1.25f, roofTop + roofH * 0.52f)
                lineTo(cx, roofTop + roofH * 0.96f)
                lineTo(cx - cell * 1.25f, roofTop + roofH * 0.52f)
                close()
            }
            drawPath(prism, roofHi.copy(alpha = 0.92f))
            drawPath(prism, Color(0xFFA8F7FF).copy(alpha = 0.55f * pulse), style = Stroke(width = cell * 0.08f))
            drawCircle(Color(0xFFD6FFFF).copy(alpha = 0.85f * pulse), cell * 0.26f, Offset(cx, roofTop + roofH * 0.48f))
        }
        DungeonType.FIRE_CATACOMBS -> {
            // Obsidian bastion citadel with iron-ridged roof & ember vents
            drawRoundRect(roofBase, Offset(roofLeft, roofTop), Size(roofW, roofH), CornerRadius(cell * 0.20f))
            drawRoundRect(wallShadow, Offset(roofLeft + cell * 0.18f, roofTop + cell * 0.18f), Size(roofW - cell * 0.36f, roofH - cell * 0.36f), CornerRadius(cell * 0.14f))
            drawRoundRect(Color(0xFFFF6D3B).copy(alpha = 0.72f * pulse), Offset(cx - cell * 1.35f, roofTop + roofH * 0.42f), Size(cell * 0.78f, cell * 0.22f), CornerRadius(cell * 0.08f))
            drawRoundRect(Color(0xFFFF6D3B).copy(alpha = 0.72f * pulse), Offset(cx + cell * 0.57f, roofTop + roofH * 0.42f), Size(cell * 0.78f, cell * 0.22f), CornerRadius(cell * 0.08f))
            // Corner fortress battlements
            val bS = cell * 0.64f
            for (pt in listOf(
                Offset(bLeft - cell * 0.08f, bTop - cell * 0.08f),
                Offset(bLeft + bW - bS + cell * 0.08f, bTop - cell * 0.08f),
                Offset(bLeft - cell * 0.08f, bTop + bH - bS + cell * 0.08f),
                Offset(bLeft + bW - bS + cell * 0.08f, bTop + bH - bS + cell * 0.08f)
            )) {
                drawRoundRect(Color(0xFF1A1214), pt, Size(bS, bS), CornerRadius(cell * 0.10f))
                drawCircle(Color(0xFFFF7A33).copy(alpha = 0.85f * pulse), cell * 0.14f, Offset(pt.x + bS * 0.5f, pt.y + bS * 0.5f))
            }
        }
    }

    // Flanking glowing facade windows / braziers
    val winY = bTop + bH * 0.70f
    for (wx in listOf(cx - cell * 1.65f, cx + cell * 1.23f)) {
        drawRoundRect(Color(0xFF151924), Offset(wx, winY), Size(cell * 0.44f, cell * 0.34f), CornerRadius(cell * 0.10f))
        drawRoundRect(accent.copy(alpha = 0.75f * pulse), Offset(wx + cell * 0.07f, winY + cell * 0.06f), Size(cell * 0.30f, cell * 0.22f), CornerRadius(cell * 0.06f))
    }

    // Deep walk-in doorway archway frame centered cleanly at (cx, cy + 0.35 * cell)
    val doorW = cell * 1.56f
    val doorH = cell * 1.48f
    val doorLeft = cx - doorW * 0.5f
    val doorTop = cy - cell * 0.28f

    // Stone/timber frame around the doorway
    drawRoundRect(
        color = wallShadow,
        topLeft = Offset(doorLeft - cell * 0.18f, doorTop - cell * 0.14f),
        size = Size(doorW + cell * 0.36f, doorH + cell * 0.24f),
        cornerRadius = CornerRadius(cell * 0.28f)
    )
    // Interior recessed dark doorway opening
    drawRoundRect(
        color = Color(0xFF0E1118),
        topLeft = Offset(doorLeft, doorTop),
        size = Size(doorW, doorH),
        cornerRadius = CornerRadius(cell * 0.20f)
    )
    // Glowing inviting interior aura (intensifies as door slides open!)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = (0.30f + 0.52f * smoothOpen) * pulse), Color.Transparent),
            center = Offset(cx, doorTop + doorH * 0.55f),
            radius = cell * (0.95f + 0.40f * smoothOpen)
        ),
        radius = cell * (0.95f + 0.40f * smoothOpen),
        center = Offset(cx, doorTop + doorH * 0.55f)
    )
    // Descending stone steps visible behind the animated door
    for (stepIdx in 0 until 3) {
        val sw = doorW * (0.76f - stepIdx * 0.11f)
        drawRoundRect(
            color = roofHi.copy(alpha = (0.28f + 0.38f * smoothOpen) * (1f - stepIdx * 0.18f)),
            topLeft = Offset(cx - sw * 0.5f, doorTop + cell * (0.36f + stepIdx * 0.26f)),
            size = Size(sw, cell * 0.14f),
            cornerRadius = CornerRadius(cell * 0.05f)
        )
    }

    // UNIQUE animated door mechanism per DungeonType driven by openRatio
    when (dType) {
        DungeonType.ANCIENT_RUINS -> {
            // Heavy carved stone slab that slides sideways with glowing rune & base dust puffs
            val slideX = doorW * 0.92f * smoothOpen
            val slabLeft = doorLeft + slideX
            drawRoundRect(
                color = Color(0xFF6A6559),
                topLeft = Offset(slabLeft, doorTop),
                size = Size(doorW, doorH),
                cornerRadius = CornerRadius(cell * 0.14f)
            )
            drawRoundRect(
                color = Color(0xFF9C9178),
                topLeft = Offset(slabLeft + cell * 0.10f, doorTop + cell * 0.10f),
                size = Size(doorW - cell * 0.20f, doorH - cell * 0.20f),
                cornerRadius = CornerRadius(cell * 0.10f),
                style = Stroke(width = cell * 0.06f)
            )
            // Carved spiral/rune glyph on the stone slab
            drawCircle(
                color = accent.copy(alpha = 0.72f * pulse),
                radius = cell * 0.24f,
                center = Offset(slabLeft + doorW * 0.5f, doorTop + doorH * 0.5f),
                style = Stroke(width = cell * 0.06f)
            )
            // Visible grinding dust plume right along the bottom edge while stone is sliding
            if (open in 0.03f..0.97f) {
                val dustAlpha = sin(open * PI.toFloat()).coerceIn(0f, 1f) * 0.72f
                for (di in 0..3) {
                    val dx = doorLeft + cell * (0.20f + di * 0.36f) + sin(time * 9f + di) * cell * 0.08f
                    val dy = doorTop + doorH - cell * (0.04f + abs(sin(time * 6f + di)) * 0.18f)
                    drawCircle(Color(0xFFD9CDBA).copy(alpha = dustAlpha), cell * (0.16f + (di % 2) * 0.08f), Offset(dx, dy))
                }
            }
        }
        DungeonType.ABANDONED_MINE -> {
            // Double timber plank doors sliding/parting outward with iron straps
            val leafW = doorW * 0.5f
            val shift = leafW * 0.88f * smoothOpen
            val plankCol = Color(0xFF7D5333)
            val ironCol = Color(0xFF3E444F)
            drawRoundRect(plankCol, Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.08f))
            drawRoundRect(plankCol, Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.08f))
            drawRect(ironCol, Offset(doorLeft - shift, doorTop + doorH * 0.26f), Size(leafW, cell * 0.10f))
            drawRect(ironCol, Offset(doorLeft - shift, doorTop + doorH * 0.68f), Size(leafW, cell * 0.10f))
            drawRect(ironCol, Offset(doorLeft + leafW + shift, doorTop + doorH * 0.26f), Size(leafW, cell * 0.10f))
            drawRect(ironCol, Offset(doorLeft + leafW + shift, doorTop + doorH * 0.68f), Size(leafW, cell * 0.10f))
            drawCircle(Color(0xFFFFD54F), cell * 0.06f, Offset(doorLeft + leafW - shift - cell * 0.12f, doorTop + doorH * 0.5f))
            drawCircle(Color(0xFFFFD54F), cell * 0.06f, Offset(doorLeft + leafW + shift + cell * 0.12f, doorTop + doorH * 0.5f))
        }
        DungeonType.MUSHROOM_DUNGEON -> {
            // Hanging bioluminescent spore-vine curtain parting smoothly to each side
            val strands = 6
            for (si in 0 until strands) {
                val baseT = (si + 0.5f) / strands.toFloat()
                val side = if (baseT < 0.5f) -1f else 1f
                val sway = sin(time * 2.8f + si) * cell * 0.05f
                val vx = doorLeft + doorW * baseT + side * doorW * 0.42f * smoothOpen + sway
                drawLine(
                    color = if (si % 2 == 0) Color(0xFF9C4786) else Color(0xFFDF7AD1),
                    start = Offset(vx, doorTop),
                    end = Offset(vx, doorTop + doorH * (0.94f - smoothOpen * 0.18f)),
                    strokeWidth = cell * 0.18f,
                    cap = StrokeCap.Round
                )
                drawCircle(accent.copy(alpha = 0.85f * pulse), cell * 0.07f, Offset(vx, doorTop + doorH * 0.62f))
            }
        }
        DungeonType.CRYSTAL_LABYRINTH -> {
            // Twin translucent prism crystal shutters parting horizontally
            val leafW = doorW * 0.5f
            val shift = leafW * 0.90f * smoothOpen
            val cCol = Color(0xFF47CBE8).copy(alpha = 0.88f)
            drawRoundRect(cCol, Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.12f))
            drawRoundRect(cCol, Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.12f))
            drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.12f), style = Stroke(width = cell * 0.05f))
            drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.12f), style = Stroke(width = cell * 0.05f))
        }
        DungeonType.FIRE_CATACOMBS -> {
            // Heavy forged iron portcullis rising vertically up into the archway
            val liftY = doorH * 0.86f * smoothOpen
            val visibleBottom = (doorTop + doorH - liftY).coerceAtLeast(doorTop + cell * 0.16f)
            val barCol = Color(0xFF282B34)
            for (bi in 0..3) {
                val bx = doorLeft + cell * (0.18f + bi * 0.39f)
                drawLine(barCol, Offset(bx, doorTop), Offset(bx, visibleBottom), cell * 0.10f, StrokeCap.Round)
            }
            if (visibleBottom > doorTop + cell * 0.32f) {
                drawLine(Color(0xFFFF7A33).copy(alpha = 0.85f * pulse), Offset(doorLeft, visibleBottom - cell * 0.24f), Offset(doorLeft + doorW, visibleBottom - cell * 0.24f), cell * 0.09f)
            }
            drawLine(barCol, Offset(doorLeft, visibleBottom - cell * 0.06f), Offset(doorLeft + doorW, visibleBottom - cell * 0.06f), cell * 0.10f)
        }
    }

    // Flanking lanterns / braziers
    drawCircle(accent.copy(alpha = 0.92f * pulse), cell * 0.16f, Offset(doorLeft - cell * 0.32f, doorTop + cell * 0.42f))
    drawCircle(accent.copy(alpha = 0.92f * pulse), cell * 0.16f, Offset(doorLeft + doorW + cell * 0.32f, doorTop + cell * 0.42f))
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

    drawSeamlessWallTile(
        cx = cx,
        cy = cy,
        cell = cell,
        connectMask = connectMask,
        baseColor = p,
        bevelColor = lerpRendererColor(a, Color.White, 0.25f).copy(alpha = 0.45f),
        shadowColor = lerpRendererColor(p, Color.Black, 0.35f)
    )
}

fun DrawScope.drawSeamlessWallTile(
    cx: Float,
    cy: Float,
    cell: Float,
    connectMask: Int,
    baseColor: Color,
    bevelColor: Color,
    shadowColor: Color
) {
    val hasN = (connectMask and 1) != 0
    val hasE = (connectMask and 2) != 0
    val hasS = (connectMask and 4) != 0
    val hasW = (connectMask and 8) != 0

    val hw = cell * 0.455f
    val seam = cell * 0.506f
    val l = if (hasW) cx - seam else cx - hw
    val t = if (hasN) cy - seam else cy - hw
    val r = if (hasE) cx + seam else cx + hw
    val b = if (hasS) cy + seam else cy + hw

    // Drop shadow underneath open bottom/right faces
    drawRect(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(l + cell * 0.04f, t + cell * 0.07f),
        size = Size(r - l, b - t)
    )

    // Solid rectangular core & arms: eliminates internal rounded corner cutouts and floor leaks
    drawRect(
        color = baseColor,
        topLeft = Offset(l, t),
        size = Size(r - l, b - t)
    )

    // Top highlight strip across open northern or continuous horizontal runs
    if (!hasN) {
        drawRect(
            color = bevelColor,
            topLeft = Offset(l + (if (hasW) 0f else cell * 0.05f), t + cell * 0.04f),
            size = Size((r - l) - (if (hasW) 0f else cell * 0.05f) - (if (hasE) 0f else cell * 0.05f), cell * 0.24f)
        )
    } else {
        drawRect(
            color = bevelColor.copy(alpha = bevelColor.alpha * 0.55f),
            topLeft = Offset(cx - hw * 0.65f, cy - hw * 0.55f),
            size = Size(hw * 1.30f, cell * 0.22f)
        )
    }

    // Outer perimeter border strokes ONLY along disconnected edges (zero internal seams)
    val strokeW = (cell * 0.055f).coerceAtLeast(1.2f)
    if (!hasN) {
        drawLine(shadowColor, Offset(l, t), Offset(r, t), strokeW)
    }
    if (!hasS) {
        drawLine(shadowColor, Offset(l, b), Offset(r, b), strokeW)
    }
    if (!hasW) {
        drawLine(shadowColor, Offset(l, t), Offset(l, b), strokeW)
    }
    if (!hasE) {
        drawLine(shadowColor, Offset(r, t), Offset(r, b), strokeW)
    }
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
    val rarityCol = drop.item.effectiveRarity.color
    val iconBox = cell * 0.52f
    drawCircle(rarityCol.copy(alpha = 0.26f), cell * 0.33f, Offset(sx, sy))
    drawCircle(Color(0xFF10151E).copy(alpha = 0.45f), cell * 0.23f, Offset(sx, sy + cell * 0.03f))
    drawProceduralItemVector(
        item = drop.item,
        boxWidth = iconBox,
        boxHeight = iconBox,
        offsetX = sx - iconBox * 0.5f,
        offsetY = sy - iconBox * 0.5f
    )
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

fun DrawScope.drawEnclosedCabinInterior(
    cabin: SurfaceCabinLayout,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float,
    time: Float
) {
    val floorCol = Color(cabin.floorColorArgb)
    val wallCol = Color(cabin.wallColorArgb)
    val plankLine = Color.Black.copy(alpha = 0.18f)

    // 1. Cozy plank/stone interior floor + doorway threshold & translucent entrance highlight (< 1 tile)
    val doorMatMain = lerpRendererColor(wallCol, Color.White, 0.12f)
    val doorMatAccent = lerpRendererColor(wallCol, floorCol, 0.45f)
    val doorGlow = 0.65f + 0.35f * sin(time * 3.0f + cabin.anchorGx)
    for (p in cabin.floorPositions) {
        val left = halfW + (p.x - camX) * cell - cell * 0.5f
        val top = halfH + (p.y - camY) * cell - cell * 0.5f
        drawRect(floorCol, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
        drawLine(plankLine, Offset(left, top + cell * 0.34f), Offset(left + cell + 0.8f, top + cell * 0.34f), cell * 0.04f)
        drawLine(plankLine, Offset(left, top + cell * 0.72f), Offset(left + cell + 0.8f, top + cell * 0.72f), cell * 0.04f)
        if (p == cabin.doorwayPos) {
            // Threshold plank/stone matching cabin's primary material + clear translucent rounded entrance pad (< 1 tile)
            val isHorizontalDoor = cabin.doorSide == 0 || cabin.doorSide == 2
            val sillLeft = if (isHorizontalDoor) left + cell * 0.06f else left + cell * 0.18f
            val sillTop = if (isHorizontalDoor) top + cell * 0.18f else top + cell * 0.06f
            val sillW = if (isHorizontalDoor) cell * 0.88f else cell * 0.64f
            val sillH = if (isHorizontalDoor) cell * 0.64f else cell * 0.88f
            drawRoundRect(
                color = doorMatMain,
                topLeft = Offset(sillLeft, sillTop),
                size = Size(sillW, sillH),
                cornerRadius = CornerRadius(cell * 0.12f)
            )
            // Translucent rounded entrance highlight slightly smaller than 1 tile (0.74 tile)
            drawRoundRect(
                color = Color(0xFFFFE599).copy(alpha = 0.30f * doorGlow),
                topLeft = Offset(left + cell * 0.13f, top + cell * 0.13f),
                size = Size(cell * 0.74f, cell * 0.74f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            drawRoundRect(
                color = doorMatAccent.copy(alpha = 0.70f),
                topLeft = Offset(left + cell * 0.13f, top + cell * 0.13f),
                size = Size(cell * 0.74f, cell * 0.74f),
                cornerRadius = CornerRadius(cell * 0.18f),
                style = Stroke(width = cell * 0.05f)
            )
        }
    }

    // 1.5. Thematic exterior entrance steps right outside the cabin doorway
    val (stepDx, stepDy) = when (cabin.doorSide) {
        0 -> 0 to -1
        1 -> 1 to 0
        2 -> 0 to 1
        else -> -1 to 0
    }
    val stepLeft = halfW + (cabin.doorwayPos.x + stepDx - camX) * cell - cell * 0.5f
    val stepTop = halfH + (cabin.doorwayPos.y + stepDy - camY) * cell - cell * 0.5f
    drawThematicEntranceSteps(
        tileLeft = stepLeft,
        tileTop = stepTop,
        cell = cell,
        doorSide = cabin.doorSide,
        baseColor = lerpRendererColor(wallCol, Color.White, 0.14f),
        accentColor = Color(0xFFFFE599),
        time = time,
        drawGuideChevron = true,
        isLanternSideLeft = true,
        isLanternSideRight = true
    )

    // 2. Interior furniture
    for ((pos, kind) in cabin.furniture) {
        val cx = halfW + (pos.x - camX) * cell
        val cy = halfH + (pos.y - camY) * cell
        when (kind) {
            CabinFurnitureKind.TABLE -> {
                drawRoundRect(Color(0xFF8C5A34), Offset(cx - cell * 0.34f, cy - cell * 0.24f), Size(cell * 0.68f, cell * 0.48f), CornerRadius(cell * 0.10f))
                drawCircle(Color(0xFFEBD2A4), cell * 0.10f, Offset(cx - cell * 0.10f, cy - cell * 0.02f))
            }
            CabinFurnitureKind.BARREL -> {
                drawCircle(Color(0xFF7D4E2B), cell * 0.28f, Offset(cx, cy))
                drawCircle(Color(0xFF565E6B), cell * 0.28f, Offset(cx, cy), style = Stroke(width = cell * 0.06f))
                drawCircle(Color(0xFFA87043), cell * 0.14f, Offset(cx, cy))
            }
            CabinFurnitureKind.BEDROLL -> {
                drawRoundRect(Color(0xFFD65A5A), Offset(cx - cell * 0.28f, cy - cell * 0.34f), Size(cell * 0.56f, cell * 0.68f), CornerRadius(cell * 0.12f))
                drawRoundRect(Color(0xFFFFF4E4), Offset(cx - cell * 0.20f, cy - cell * 0.28f), Size(cell * 0.40f, cell * 0.18f), CornerRadius(cell * 0.06f))
            }
            CabinFurnitureKind.BOOKSHELF -> {
                drawRoundRect(Color(0xFF6B4428), Offset(cx - cell * 0.38f, cy - cell * 0.22f), Size(cell * 0.76f, cell * 0.44f), CornerRadius(cell * 0.08f))
                drawRoundRect(Color(0xFFE06D53), Offset(cx - cell * 0.26f, cy - cell * 0.12f), Size(cell * 0.12f, cell * 0.24f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFF53A8E0), Offset(cx - cell * 0.08f, cy - cell * 0.12f), Size(cell * 0.12f, cell * 0.24f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFF72C978), Offset(cx + cell * 0.10f, cy - cell * 0.12f), Size(cell * 0.14f, cell * 0.24f), CornerRadius(cell * 0.03f))
            }
            CabinFurnitureKind.ANVIL -> {
                drawRoundRect(Color(0xFF3E444F), Offset(cx - cell * 0.30f, cy - cell * 0.18f), Size(cell * 0.60f, cell * 0.36f), CornerRadius(cell * 0.10f))
                drawRoundRect(Color(0xFF7B8799), Offset(cx - cell * 0.22f, cy - cell * 0.10f), Size(cell * 0.44f, cell * 0.16f), CornerRadius(cell * 0.05f))
            }
            CabinFurnitureKind.LANTERN_STAND -> {
                val flicker = 0.85f + 0.15f * sin(time * 6.5f + pos.x)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFFD86B).copy(alpha = 0.42f * flicker), Color.Transparent),
                        Offset(cx, cy),
                        cell * 0.90f
                    ),
                    radius = cell * 0.90f,
                    center = Offset(cx, cy)
                )
                drawCircle(Color(0xFF474D57), cell * 0.14f, Offset(cx, cy))
                drawCircle(Color(0xFFFFEB8A), cell * 0.09f * flicker, Offset(cx, cy))
            }
        }
    }

    // 3. Seamless auto-tiled solid collision walls around perimeter (zero L/T/cross corner gaps)
    val wallBevel = lerpRendererColor(wallCol, Color.White, 0.24f)
    val wallShadow = lerpRendererColor(wallCol, Color.Black, 0.35f)
    val wallSet = cabin.wallPositions
    for (p in wallSet) {
        val cx = halfW + (p.x - camX) * cell
        val cy = halfH + (p.y - camY) * cell
        var mask = 0
        if (GridPos(p.x, p.y - 1) in wallSet) mask = mask or 1
        if (GridPos(p.x + 1, p.y) in wallSet) mask = mask or 2
        if (GridPos(p.x, p.y + 1) in wallSet) mask = mask or 4
        if (GridPos(p.x - 1, p.y) in wallSet) mask = mask or 8
        drawSeamlessWallTile(
            cx = cx,
            cy = cy,
            cell = cell,
            connectMask = mask,
            baseColor = wallCol,
            bevelColor = wallBevel.copy(alpha = 0.48f),
            shadowColor = wallShadow
        )
    }
}

fun DrawScope.drawEnclosedCabinRoof(
    cabin: SurfaceCabinLayout,
    snakeHead: SnakePoint?,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float
) {
    val minX = cabin.minX
    val maxX = cabin.maxX
    val minY = cabin.minY
    val maxY = cabin.maxY
    val isInside = snakeHead != null && GridPos(snakeHead.x.roundToInt(), snakeHead.y.roundToInt()) in cabin.floorPositions
    val doorDist = if (snakeHead != null) hypot(snakeHead.x - cabin.doorwayPos.x, snakeHead.y - cabin.doorwayPos.y) else 99f
    val roofAlpha = when {
        isInside -> 0.10f
        doorDist < 1.35f -> {
            val t = ((doorDist - 0.55f) / 0.80f).coerceIn(0f, 1f)
            0.10f + (0.90f - 0.10f) * t
        }
        else -> 0.90f
    }
    val roofCol = Color(cabin.roofColorArgb)
    val roofShade = lerpRendererColor(roofCol, Color.Black, 0.24f)
    val roofHighlight = lerpRendererColor(roofCol, Color.White, 0.18f)

    if (cabin.roofShapeKind in listOf(1, 2, 4, 5)) {
        // Per-footprint roof shingles matching true L-shape / octagon / portico / cross-wing silhouette
        val allFootprint = cabin.wallPositions + cabin.floorPositions
        for (p in allFootprint) {
            val l = halfW + (p.x - camX) * cell - cell * 0.52f
            val t = halfH + (p.y - camY) * cell - cell * 0.52f
            val s = cell * 1.04f
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.18f * roofAlpha),
                topLeft = Offset(l + cell * 0.08f, t + cell * 0.12f),
                size = Size(s, s),
                cornerRadius = CornerRadius(cell * 0.16f)
            )
            val isUpper = p.y <= (minY + maxY) / 2
            drawRoundRect(
                color = (if (isUpper) roofHighlight else roofCol).copy(alpha = roofAlpha),
                topLeft = Offset(l, t),
                size = Size(s, s),
                cornerRadius = CornerRadius(cell * 0.16f)
            )
        }
        val midY = halfH + ((minY + maxY) * 0.5f - camY) * cell
        val ridgeLeft = halfW + (minX - camX) * cell - cell * 0.35f
        val ridgeW = (maxX - minX + 1) * cell * 0.72f
        drawRoundRect(
            color = roofShade.copy(alpha = 0.85f * roofAlpha),
            topLeft = Offset(ridgeLeft, midY - cell * 0.10f),
            size = Size(ridgeW, cell * 0.20f),
            cornerRadius = CornerRadius(cell * 0.08f)
        )
        return
    }

    val left = halfW + (minX - camX) * cell - cell * 0.56f
    val top = halfH + (minY - camY) * cell - cell * 0.56f
    val widthPx = cabin.width * cell + cell * 0.12f
    val heightPx = cabin.height * cell + cell * 0.12f

    // Roof overhang shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.24f * roofAlpha),
        topLeft = Offset(left + cell * 0.12f, top + cell * 0.18f),
        size = Size(widthPx, heightPx),
        cornerRadius = CornerRadius(cell * 0.24f)
    )
    // Main roof plane
    drawRoundRect(
        color = roofCol.copy(alpha = roofAlpha),
        topLeft = Offset(left, top),
        size = Size(widthPx, heightPx),
        cornerRadius = CornerRadius(cell * 0.24f)
    )
    // Upper shingled slope highlight
    drawRoundRect(
        color = roofHighlight.copy(alpha = 0.72f * roofAlpha),
        topLeft = Offset(left + cell * 0.14f, top + cell * 0.14f),
        size = Size(widthPx - cell * 0.28f, heightPx * 0.42f),
        cornerRadius = CornerRadius(cell * 0.18f)
    )
    // Center ridge timber beam
    drawRoundRect(
        color = roofShade.copy(alpha = 0.92f * roofAlpha),
        topLeft = Offset(left + cell * 0.10f, top + heightPx * 0.47f),
        size = Size(widthPx - cell * 0.20f, cell * 0.22f),
        cornerRadius = CornerRadius(cell * 0.08f)
    )
    if (cabin.roofShapeKind == 3) {
        // Cross ridge beam for twin-room sanctuary
        drawRoundRect(
            color = roofShade.copy(alpha = 0.92f * roofAlpha),
            topLeft = Offset(left + widthPx * 0.47f, top + cell * 0.10f),
            size = Size(cell * 0.22f, heightPx - cell * 0.20f),
            cornerRadius = CornerRadius(cell * 0.08f)
        )
    }
    drawRoundRect(
        color = roofShade.copy(alpha = 0.85f * roofAlpha),
        topLeft = Offset(left, top),
        size = Size(widthPx, heightPx),
        cornerRadius = CornerRadius(cell * 0.24f),
        style = Stroke(width = cell * 0.06f)
    )
}

fun DrawScope.drawEvolutionShrineNode(
    node: ResourceNode,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    isCompleted: Boolean
) {
    val branchCol = node.evolutionBranch?.color ?: Color(0xFFB380FF)
    val accentCol = if (isCompleted) Color(0xFFFFE066) else branchCol
    val pulse = 0.68f + 0.32f * sin(time * 2.8f + node.gx)

    drawCircle(
        brush = Brush.radialGradient(
            listOf(accentCol.copy(alpha = (if (isCompleted) 0.52f else 0.42f) * pulse), Color.Transparent),
            center = Offset(cx, cy),
            radius = cell * 1.15f
        ),
        radius = cell * 1.15f,
        center = Offset(cx, cy)
    )

    // Ancient stone dais + rune circle
    drawCircle(Color(0xFF343B48), cell * 0.74f, Offset(cx, cy))
    drawCircle(accentCol.copy(alpha = 0.75f * pulse), cell * 0.64f, Offset(cx, cy), style = Stroke(width = cell * 0.06f))
    drawCircle(Color(0xFF1F2430), cell * 0.42f, Offset(cx, cy))

    // Pillar stones at 4 quadrants
    val pillarDist = cell * 0.54f
    for (k in 0 until 4) {
        val ang = k * (PI.toFloat() * 0.5f) + 0.4f
        val px = cx + cos(ang) * pillarDist
        val py = cy + sin(ang) * pillarDist
        drawCircle(Color(0xFF6B7487), cell * 0.12f, Offset(px, py))
        drawCircle(accentCol.copy(alpha = 0.85f), cell * 0.06f, Offset(px, py))
    }

    // Floating crystalline core at center
    val floatY = cy - cell * 0.06f + sin(time * 3.4f) * cell * 0.06f
    val diamond = Path().apply {
        moveTo(cx, floatY - cell * 0.30f)
        lineTo(cx + cell * 0.22f, floatY)
        lineTo(cx, floatY + cell * 0.28f)
        lineTo(cx - cell * 0.22f, floatY)
        close()
    }
    drawPath(diamond, accentCol)
    drawCircle(Color.White.copy(alpha = 0.88f), cell * 0.08f, Offset(cx - cell * 0.04f, floatY - cell * 0.08f))
}

fun DrawScope.drawSwampWaterAndFlora(
    gx: Int,
    gy: Int,
    left: Float,
    top: Float,
    cell: Float,
    time: Float
) {
    val patchNoise = WorldNoise.valueNoise(gx * 0.22f, gy * 0.22f, 7777L)
    val r1 = WorldNoise.hashFloat01(gx, gy, 9413L)
    val cx = left + cell * 0.5f
    val cy = top + cell * 0.5f

    // Murky water bog pools with algae sheen and bubbles
    if (patchNoise > 0.60f) {
        drawRoundRect(
            color = Color(0xFF284129).copy(alpha = 0.72f),
            topLeft = Offset(left + cell * 0.04f, top + cell * 0.04f),
            size = Size(cell * 0.92f, cell * 0.92f),
            cornerRadius = CornerRadius(cell * 0.24f)
        )
        drawRoundRect(
            color = Color(0xFF4F7A38).copy(alpha = 0.42f),
            topLeft = Offset(left + cell * 0.14f, top + cell * 0.16f),
            size = Size(cell * 0.68f, cell * 0.58f),
            cornerRadius = CornerRadius(cell * 0.22f)
        )
        val bubble = 0.55f + 0.45f * sin(time * 2.5f + r1 * 6f)
        if (r1 < 0.55f) {
            drawCircle(Color(0xFFA7EB59).copy(alpha = 0.48f * bubble), cell * 0.055f, Offset(cx - cell * 0.10f, cy))
        }
        // Lily-pad near puddle edge
        if (r1 > 0.62f) {
            drawCircle(Color(0xFF4FA34B).copy(alpha = 0.85f), cell * 0.16f, Offset(cx + cell * 0.12f, cy + cell * 0.10f))
        }
    } else if (r1 < 0.095f) {
        // Cattail reeds (Рогоз)
        val stalkCol = Color(0xFF5D803A)
        val headCol = Color(0xFF593822)
        drawLine(stalkCol, Offset(cx - cell * 0.12f, cy + cell * 0.26f), Offset(cx - cell * 0.14f, cy - cell * 0.22f), cell * 0.05f, StrokeCap.Round)
        drawRoundRect(headCol, Offset(cx - cell * 0.19f, cy - cell * 0.24f), Size(cell * 0.10f, cell * 0.20f), CornerRadius(cell * 0.05f))
        drawLine(stalkCol, Offset(cx + cell * 0.10f, cy + cell * 0.28f), Offset(cx + cell * 0.14f, cy - cell * 0.12f), cell * 0.05f, StrokeCap.Round)
        drawRoundRect(headCol, Offset(cx + cell * 0.09f, cy - cell * 0.16f), Size(cell * 0.09f, cell * 0.18f), CornerRadius(cell * 0.04f))
    } else if (r1 in 0.10f..0.135f) {
        // Fallen gnarled driftwood log (Коряга)
        drawRoundRect(Color(0xFF4F3E2D), Offset(cx - cell * 0.30f, cy - cell * 0.06f), Size(cell * 0.60f, cell * 0.16f), CornerRadius(cell * 0.08f))
        drawCircle(Color(0xFF6BA648).copy(alpha = 0.78f), cell * 0.09f, Offset(cx - cell * 0.10f, cy - cell * 0.06f))
    }
}

fun DrawScope.drawBambooGroundFlora(
    gx: Int,
    gy: Int,
    left: Float,
    top: Float,
    cell: Float,
    time: Float
) {
    val patchNoise = WorldNoise.valueNoise(gx * 0.24f, gy * 0.24f, 6113L)
    val r1 = WorldNoise.hashFloat01(gx, gy, 4129L)
    val cx = left + cell * 0.5f
    val cy = top + cell * 0.5f

    if (patchNoise > 0.64f) {
        // Soft dappled bamboo canopy shadow on mossy floor
        drawRoundRect(
            color = Color(0xFF3E6E46).copy(alpha = 0.24f),
            topLeft = Offset(left + cell * 0.06f, top + cell * 0.08f),
            size = Size(cell * 0.88f, cell * 0.84f),
            cornerRadius = CornerRadius(cell * 0.30f)
        )
    }
    if (r1 < 0.09f) {
        // Sprouting young bamboo shoots + tiny river pebble
        val sway = sin(time * 2.0f + r1 * 12f) * cell * 0.025f
        drawLine(Color(0xFF2E7D4E), Offset(cx - cell * 0.10f, cy + cell * 0.20f), Offset(cx - cell * 0.12f + sway, cy - cell * 0.10f), cell * 0.055f, StrokeCap.Round)
        drawLine(Color(0xFF52B778), Offset(cx + cell * 0.08f, cy + cell * 0.22f), Offset(cx + cell * 0.12f + sway, cy - cell * 0.04f), cell * 0.048f, StrokeCap.Round)
        drawCircle(Color(0xFF9EAFA3).copy(alpha = 0.7f), cell * 0.055f, Offset(cx + cell * 0.16f, cy + cell * 0.18f))
    } else if (r1 in 0.10f..0.16f) {
        // Fallen jade bamboo leaves
        drawRoundRect(Color(0xFF499E64).copy(alpha = 0.72f), Offset(cx - cell * 0.20f, cy - cell * 0.06f), Size(cell * 0.16f, cell * 0.06f), CornerRadius(cell * 0.03f))
        drawRoundRect(Color(0xFF7FD497).copy(alpha = 0.65f), Offset(cx + cell * 0.04f, cy + cell * 0.08f), Size(cell * 0.15f, cell * 0.055f), CornerRadius(cell * 0.03f))
    }
}

fun DrawScope.drawSulfurGroundPools(
    gx: Int,
    gy: Int,
    left: Float,
    top: Float,
    cell: Float,
    time: Float
) {
    val patchNoise = WorldNoise.valueNoise(gx * 0.22f, gy * 0.22f, 8821L)
    val r1 = WorldNoise.hashFloat01(gx, gy, 5309L)
    val cx = left + cell * 0.5f
    val cy = top + cell * 0.5f

    if (patchNoise > 0.64f) {
        // Steaming travertine rim + glowing turquoise hot-spring water
        drawRoundRect(
            color = Color(0xFFF7F0CF).copy(alpha = 0.68f),
            topLeft = Offset(left + cell * 0.05f, top + cell * 0.07f),
            size = Size(cell * 0.90f, cell * 0.86f),
            cornerRadius = CornerRadius(cell * 0.30f)
        )
        drawRoundRect(
            color = Color(0xFF1BB3AB).copy(alpha = 0.76f),
            topLeft = Offset(left + cell * 0.12f, top + cell * 0.14f),
            size = Size(cell * 0.76f, cell * 0.72f),
            cornerRadius = CornerRadius(cell * 0.26f)
        )
        drawRoundRect(
            color = Color(0xFF7FF5EE).copy(alpha = 0.42f),
            topLeft = Offset(left + cell * 0.22f, top + cell * 0.22f),
            size = Size(cell * 0.48f, cell * 0.34f),
            cornerRadius = CornerRadius(cell * 0.18f)
        )
        val steam = (time * 0.8f + r1) % 1f
        drawCircle(
            color = Color(0xFFFFFCEB).copy(alpha = 0.38f * (1f - steam)),
            radius = cell * (0.06f + steam * 0.12f),
            center = Offset(cx + sin(time * 2f + r1 * 6f) * cell * 0.08f, cy - steam * cell * 0.22f)
        )
    } else if (r1 < 0.08f) {
        // Small warm mineral fissure releasing faint sulfur mist
        drawRoundRect(Color(0xFFC29E2F).copy(alpha = 0.72f), Offset(cx - cell * 0.16f, cy - cell * 0.06f), Size(cell * 0.32f, cell * 0.16f), CornerRadius(cell * 0.08f))
        drawCircle(Color(0xFF2B2412).copy(alpha = 0.55f), cell * 0.05f, Offset(cx, cy + cell * 0.02f))
        val p = (time * 0.9f + r1 * 5f) % 1f
        drawCircle(Color(0xFFE8FA9D).copy(alpha = 0.42f * (1f - p)), cell * (0.05f + p * 0.09f), Offset(cx, cy - p * cell * 0.24f))
    }
}

fun DrawScope.drawBiomeStylizedTree(
    node: ResourceNode,
    biome: BiomeType,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    nightBoost: Float
) {
    val isYoung = node.type == ResourceNodeType.YOUNG_TREE
    val isLarge = node.type == ResourceNodeType.LARGE_TREE
    val footprintAvg = (node.effectiveW + node.effectiveH) * 0.5f
    val baseScale = when {
        isLarge -> 1.18f
        isYoung -> 0.78f
        else -> 1.0f
    }
    // Scale tree architecture proportionally to its true multi-tile footprint (e.g., 2x2, 3x2, 3x3)
    val scale = baseScale * (1f + (footprintAvg - 1f) * 0.62f)
    val hash = abs(node.gx * 31 + node.gy * 17)

    if (node.isScorched) {
        val ember = 0.72f + 0.28f * sin(time * 4.2f + node.gx * 0.7f)
        val charredBark = Color(0xFF28262A)
        val ashHighlight = Color(0xFF454046)
        drawRoundRect(
            charredBark,
            Offset(cx - cell * 0.09f * scale, cy - cell * 0.06f * scale),
            Size(cell * 0.18f * scale, cell * 0.36f * scale),
            CornerRadius(cell * 0.05f)
        )
        drawLine(
            charredBark,
            Offset(cx, cy - cell * 0.04f * scale),
            Offset(cx - cell * 0.24f * scale, cy - cell * 0.28f * scale),
            cell * 0.08f * scale,
            StrokeCap.Round
        )
        drawLine(
            charredBark,
            Offset(cx, cy - cell * 0.10f * scale),
            Offset(cx + cell * 0.22f * scale, cy - cell * 0.26f * scale),
            cell * 0.07f * scale,
            StrokeCap.Round
        )
        drawCircle(ashHighlight.copy(alpha = 0.7f), cell * 0.14f * scale, Offset(cx, cy - cell * 0.16f * scale))
        drawCircle(Color(0xFFFF6B35).copy(alpha = 0.85f * ember), cell * 0.055f * scale, Offset(cx - cell * 0.03f, cy + cell * 0.04f))
        drawCircle(Color(0xFFFFB74D).copy(alpha = 0.80f * ember), cell * 0.045f * scale, Offset(cx + cell * 0.08f * scale, cy - cell * 0.14f * scale))
        return
    }

    val effectiveBiome = when (node.type) {
        ResourceNodeType.FROST_PINE -> BiomeType.ICE_LANDS
        ResourceNodeType.SAKURA_TREE -> BiomeType.CHERRY_BLOSSOM
        ResourceNodeType.AUTUMN_TREE -> BiomeType.AUTUMN_FOREST
        ResourceNodeType.HONEY_TREE -> BiomeType.HONEY_HIVE
        ResourceNodeType.DARK_TREE -> BiomeType.DARK_WASTES
        ResourceNodeType.MUSHROOM_TREE -> BiomeType.MUSHROOM_WASTES
        ResourceNodeType.CACTUS_TREE -> BiomeType.DESERT
        ResourceNodeType.MAGIC_TREE -> if (biome == BiomeType.LAVENDER_FIELDS) BiomeType.LAVENDER_FIELDS else BiomeType.ENCHANTED_FOREST
        else -> biome
    }

    when (effectiveBiome) {
        BiomeType.TOXIC_SWAMPS -> {
            // Mangrove tree: murky pool + arching aerial prop-roots + mossy hanging canopy
            drawRoundRect(
                Color(0xFF233924).copy(alpha = 0.85f),
                Offset(cx - cell * 0.44f * scale, cy - cell * 0.04f),
                Size(cell * 0.88f * scale, cell * 0.44f * scale),
                CornerRadius(cell * 0.24f)
            )
            val rootCol = Color(0xFF4D3E2D)
            // Arching mangrove roots plunging into bog water
            drawLine(rootCol, Offset(cx, cy - cell * 0.02f), Offset(cx - cell * 0.32f * scale, cy + cell * 0.28f * scale), cell * 0.075f, StrokeCap.Round)
            drawLine(rootCol, Offset(cx, cy - cell * 0.02f), Offset(cx + cell * 0.32f * scale, cy + cell * 0.28f * scale), cell * 0.075f, StrokeCap.Round)
            drawLine(rootCol, Offset(cx, cy + cell * 0.02f), Offset(cx - cell * 0.14f * scale, cy + cell * 0.34f * scale), cell * 0.065f, StrokeCap.Round)
            drawLine(rootCol, Offset(cx, cy + cell * 0.02f), Offset(cx + cell * 0.14f * scale, cy + cell * 0.34f * scale), cell * 0.065f, StrokeCap.Round)
            // Central gnarled trunk
            drawRoundRect(Color(0xFF5D4C37), Offset(cx - cell * 0.08f * scale, cy - cell * 0.18f * scale), Size(cell * 0.16f * scale, cell * 0.28f * scale), CornerRadius(cell * 0.05f))
            // Tiered mossy canopy + hanging vines
            drawCircle(Color(0xFF3E6932), cell * 0.34f * scale, Offset(cx, cy - cell * 0.20f * scale))
            drawCircle(Color(0xFF5B8F41), cell * 0.22f * scale, Offset(cx - cell * 0.12f * scale, cy - cell * 0.26f * scale))
            drawLine(Color(0xFF83B84E).copy(alpha = 0.85f), Offset(cx - cell * 0.22f * scale, cy - cell * 0.04f), Offset(cx - cell * 0.22f * scale, cy + cell * 0.18f * scale), cell * 0.05f, StrokeCap.Round)
            drawLine(Color(0xFF83B84E).copy(alpha = 0.85f), Offset(cx + cell * 0.20f * scale, cy - cell * 0.02f), Offset(cx + cell * 0.20f * scale, cy + cell * 0.20f * scale), cell * 0.05f, StrokeCap.Round)
        }
        BiomeType.LAVENDER_FIELDS -> {
            val s = scale
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFCBA6FF).copy(alpha = 0.28f * nightBoost), Color.Transparent),
                    Offset(cx, cy - cell * 0.10f * s),
                    cell * 0.58f * s
                ),
                radius = cell * 0.58f * s,
                center = Offset(cx, cy - cell * 0.10f * s)
            )
            drawRoundRect(Color(0xFF735449), Offset(cx - cell * 0.08f * s, cy + cell * 0.04f * s), Size(cell * 0.16f * s, cell * 0.26f * s), CornerRadius(cell * 0.04f))
            drawCircle(Color(0xFF7D54C7), cell * 0.31f * s, Offset(cx, cy - cell * 0.15f * s))
            drawCircle(Color(0xFFA478F0), cell * 0.21f * s, Offset(cx - cell * 0.11f * s, cy - cell * 0.20f * s))
            drawCircle(Color(0xFFDFC7FF), cell * 0.11f * s, Offset(cx + cell * 0.10f * s, cy - cell * 0.20f * s))
        }
        BiomeType.CHERRY_BLOSSOM -> {
            drawRoundRect(Color(0xFF613D4E), Offset(cx - cell * 0.08f * scale, cy + cell * 0.04f), Size(cell * 0.16f * scale, cell * 0.26f * scale), CornerRadius(cell * 0.04f))
            drawCircle(Color(0xFFF279AD), cell * 0.30f * scale, Offset(cx - cell * 0.08f * scale, cy - cell * 0.16f * scale))
            drawCircle(Color(0xFFFFA8CE), cell * 0.24f * scale, Offset(cx + cell * 0.14f * scale, cy - cell * 0.12f * scale))
            drawCircle(Color.White.copy(alpha = 0.72f), cell * 0.09f * scale, Offset(cx - cell * 0.10f * scale, cy - cell * 0.24f * scale))
        }
        BiomeType.AUTUMN_FOREST -> {
            val s = scale
            when (hash % 3) {
                0 -> {
                    // Crimson pointed maple
                    drawRoundRect(Color(0xFF6E432C), Offset(cx - cell * 0.08f * s, cy + cell * 0.04f * s), Size(cell * 0.16f * s, cell * 0.26f * s), CornerRadius(cell * 0.04f))
                    drawCircle(Color(0xFFBA3420), cell * 0.30f * s, Offset(cx, cy - cell * 0.15f * s))
                    drawCircle(Color(0xFFE0522A), cell * 0.21f * s, Offset(cx - cell * 0.13f * s, cy - cell * 0.20f * s))
                    drawCircle(Color(0xFFFF934F), cell * 0.14f * s, Offset(cx + cell * 0.12f * s, cy - cell * 0.22f * s))
                }
                1 -> {
                    // White-barked golden birch
                    drawRoundRect(Color(0xFFECE8DF), Offset(cx - cell * 0.07f * s, cy + cell * 0.02f * s), Size(cell * 0.14f * s, cell * 0.28f * s), CornerRadius(cell * 0.04f))
                    drawLine(Color(0xFF3A3538), Offset(cx - cell * 0.06f * s, cy + cell * 0.12f * s), Offset(cx + cell * 0.04f * s, cy + cell * 0.12f * s), cell * 0.03f)
                    drawLine(Color(0xFF3A3538), Offset(cx - cell * 0.03f * s, cy + cell * 0.22f * s), Offset(cx + cell * 0.06f * s, cy + cell * 0.22f * s), cell * 0.03f)
                    drawCircle(Color(0xFFEAB324), cell * 0.24f * s, Offset(cx - cell * 0.07f * s, cy - cell * 0.16f * s))
                    drawCircle(Color(0xFFFFD84D), cell * 0.22f * s, Offset(cx + cell * 0.10f * s, cy - cell * 0.20f * s))
                }
                else -> {
                    // Broad amber oak
                    drawRoundRect(Color(0xFF7D5031), Offset(cx - cell * 0.09f * s, cy + cell * 0.04f * s), Size(cell * 0.18f * s, cell * 0.26f * s), CornerRadius(cell * 0.05f))
                    drawCircle(Color(0xFFD46A1E), cell * 0.33f * s, Offset(cx, cy - cell * 0.14f * s))
                    drawCircle(Color(0xFFF09935), cell * 0.19f * s, Offset(cx + cell * 0.12f * s, cy - cell * 0.18f * s))
                    drawCircle(Color(0xFFFFCF66), cell * 0.12f * s, Offset(cx - cell * 0.12f * s, cy - cell * 0.22f * s))
                }
            }
        }
        BiomeType.ICE_LANDS -> {
            // Bright crisp frost spruce silhouette with snowy teal foliage & snow caps
            val trunkScale = scale
            drawRoundRect(Color(0xFF6E574C), Offset(cx - cell * 0.07f * trunkScale, cy + cell * 0.08f * trunkScale), Size(cell * 0.14f * trunkScale, cell * 0.24f * trunkScale), CornerRadius(cell * 0.04f))
            val topCone = Path().apply {
                moveTo(cx, cy - cell * 0.46f * trunkScale)
                lineTo(cx + cell * 0.24f * trunkScale, cy - cell * 0.10f * trunkScale)
                lineTo(cx - cell * 0.24f * trunkScale, cy - cell * 0.10f * trunkScale)
                close()
            }
            val botCone = Path().apply {
                moveTo(cx, cy - cell * 0.26f * trunkScale)
                lineTo(cx + cell * 0.34f * trunkScale, cy + cell * 0.14f * trunkScale)
                lineTo(cx - cell * 0.34f * trunkScale, cy + cell * 0.14f * trunkScale)
                close()
            }
            val pineBody = if (hash % 2 == 0) Color(0xFF4E8C88) else Color(0xFF5C9C97)
            val pineUpper = if (hash % 2 == 0) Color(0xFF72BCB5) else Color(0xFF83CBBF)
            drawPath(botCone, pineBody)
            drawPath(topCone, pineUpper)
            // Crisp snow caps on needles
            val snowCap = Path().apply {
                moveTo(cx, cy - cell * 0.46f * trunkScale)
                lineTo(cx + cell * 0.12f * trunkScale, cy - cell * 0.28f * trunkScale)
                lineTo(cx - cell * 0.12f * trunkScale, cy - cell * 0.28f * trunkScale)
                close()
            }
            drawPath(snowCap, Color(0xFFF2FAFF))
            drawCircle(Color(0xFFDFF4FF).copy(alpha = 0.85f), cell * 0.06f * trunkScale, Offset(cx - cell * 0.14f * trunkScale, cy + cell * 0.04f * trunkScale))
        }
        BiomeType.DESERT -> {
            // Desert palm tree or ribbed saguaro cactus
            val bark = Color(0xFF9C7242)
            drawRoundRect(bark, Offset(cx - cell * 0.07f * scale, cy - cell * 0.10f * scale), Size(cell * 0.14f * scale, cell * 0.40f * scale), CornerRadius(cell * 0.05f))
            drawRoundRect(Color(0xFF58A65C), Offset(cx - cell * 0.34f * scale, cy - cell * 0.22f * scale), Size(cell * 0.36f * scale, cell * 0.12f * scale), CornerRadius(cell * 0.06f))
            drawRoundRect(Color(0xFF6BBE6E), Offset(cx - cell * 0.02f, cy - cell * 0.28f * scale), Size(cell * 0.36f * scale, cell * 0.12f * scale), CornerRadius(cell * 0.06f))
            drawCircle(Color(0xFFE0A44B), cell * 0.07f * scale, Offset(cx, cy - cell * 0.12f * scale))
        }
        BiomeType.FIRE_LANDS -> {
            drawRoundRect(Color(0xFF2D2022), Offset(cx - cell * 0.09f * scale, cy + cell * 0.02f), Size(cell * 0.18f * scale, cell * 0.28f * scale), CornerRadius(cell * 0.05f))
            drawCircle(Color(0xFF4D231E), cell * 0.30f * scale, Offset(cx, cy - cell * 0.16f * scale))
            drawCircle(Color(0xFFFF6D3B).copy(alpha = 0.85f), cell * 0.13f * scale, Offset(cx - cell * 0.08f * scale, cy - cell * 0.18f * scale))
        }
        BiomeType.ENCHANTED_FOREST -> {
            val lightOutline = Color(0xCCE2D1FF)
            val outlinePad = (cell * 0.044f).coerceAtLeast(1.2f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFC38CFF).copy(alpha = 0.38f * nightBoost), Color.Transparent),
                    Offset(cx, cy - cell * 0.10f),
                    cell * 0.65f * scale
                ),
                radius = cell * 0.65f * scale,
                center = Offset(cx, cy - cell * 0.10f)
            )
            drawRoundRect(Color(0xFF5E4775), Offset(cx - cell * 0.08f * scale, cy + cell * 0.04f), Size(cell * 0.16f * scale, cell * 0.26f * scale), CornerRadius(cell * 0.04f))
            drawRoundRect(lightOutline, Offset(cx - cell * 0.08f * scale, cy + cell * 0.04f), Size(cell * 0.16f * scale, cell * 0.26f * scale), CornerRadius(cell * 0.04f), style = Stroke(width = outlinePad))
            drawCircle(Color(0xFF8E5CD9), cell * 0.31f * scale, Offset(cx, cy - cell * 0.16f * scale))
            drawCircle(lightOutline, cell * 0.31f * scale, Offset(cx, cy - cell * 0.16f * scale), style = Stroke(width = outlinePad))
            drawCircle(Color(0xFFEBD4FF), cell * 0.12f * scale, Offset(cx - cell * 0.08f * scale, cy - cell * 0.22f * scale))
        }
        BiomeType.MUSHROOM_WASTES -> {
            drawRoundRect(Color(0xFFFCEEF6), Offset(cx - cell * 0.10f * scale, cy - cell * 0.02f), Size(cell * 0.20f * scale, cell * 0.30f * scale), CornerRadius(cell * 0.07f))
            drawRoundRect(Color(0xFFD94A94), Offset(cx - cell * 0.34f * scale, cy - cell * 0.32f * scale), Size(cell * 0.68f * scale, cell * 0.36f * scale), CornerRadius(cell * 0.20f))
            drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.055f * scale, Offset(cx - cell * 0.14f * scale, cy - cell * 0.16f * scale))
            drawCircle(Color.White.copy(alpha = 0.80f), cell * 0.045f * scale, Offset(cx + cell * 0.12f * scale, cy - cell * 0.12f * scale))
        }
        BiomeType.CRYSTAL_CAVES -> {
            val spire = Path().apply {
                moveTo(cx, cy - cell * 0.42f * scale)
                lineTo(cx + cell * 0.24f * scale, cy - cell * 0.02f)
                lineTo(cx, cy + cell * 0.28f * scale)
                lineTo(cx - cell * 0.24f * scale, cy - cell * 0.02f)
                close()
            }
            drawPath(spire, Color(0xFF42E2D8))
            drawCircle(Color(0xFFE0FFFC), cell * 0.08f * scale, Offset(cx - cell * 0.05f * scale, cy - cell * 0.16f * scale))
        }
        BiomeType.DARK_WASTES -> {
            val mutedOutline = Color(0xB89AA6B8)
            val outlinePad = (cell * 0.048f).coerceAtLeast(1.3f)
            val bark = Color(0xFF4B4F5C)
            drawLine(mutedOutline, Offset(cx, cy - cell * 0.06f), Offset(cx - cell * 0.24f * scale, cy - cell * 0.28f * scale), cell * 0.08f + outlinePad * 1.6f, StrokeCap.Round)
            drawLine(mutedOutline, Offset(cx, cy - cell * 0.12f), Offset(cx + cell * 0.22f * scale, cy - cell * 0.30f * scale), cell * 0.07f + outlinePad * 1.6f, StrokeCap.Round)
            drawRoundRect(bark, Offset(cx - cell * 0.07f * scale, cy - cell * 0.24f * scale), Size(cell * 0.14f * scale, cell * 0.56f * scale), CornerRadius(cell * 0.04f))
            drawRoundRect(mutedOutline, Offset(cx - cell * 0.07f * scale, cy - cell * 0.24f * scale), Size(cell * 0.14f * scale, cell * 0.56f * scale), CornerRadius(cell * 0.04f), style = Stroke(width = outlinePad))
            drawLine(bark, Offset(cx, cy - cell * 0.06f), Offset(cx - cell * 0.24f * scale, cy - cell * 0.28f * scale), cell * 0.08f, StrokeCap.Round)
            drawLine(bark, Offset(cx, cy - cell * 0.12f), Offset(cx + cell * 0.22f * scale, cy - cell * 0.30f * scale), cell * 0.07f, StrokeCap.Round)
        }
        BiomeType.SKY_ISLANDS -> {
            drawRoundRect(Color(0xFFC49E66), Offset(cx - cell * 0.07f * scale, cy + cell * 0.06f), Size(cell * 0.14f * scale, cell * 0.24f * scale), CornerRadius(cell * 0.04f))
            drawCircle(Color(0xFF7BE8DF), cell * 0.24f * scale, Offset(cx - cell * 0.08f * scale, cy - cell * 0.12f * scale))
            drawCircle(Color(0xFFE0FFFC), cell * 0.20f * scale, Offset(cx + cell * 0.10f * scale, cy - cell * 0.18f * scale))
        }
        BiomeType.CORAL_REEF -> {
            val c = if (hash % 2 == 0) Color(0xFFFF7A6B) else Color(0xFF3FD6C6)
            drawRoundRect(c, Offset(cx - cell * 0.08f * scale, cy - cell * 0.22f * scale), Size(cell * 0.16f * scale, cell * 0.52f * scale), CornerRadius(cell * 0.08f))
            drawRoundRect(c, Offset(cx - cell * 0.26f * scale, cy - cell * 0.28f * scale), Size(cell * 0.14f * scale, cell * 0.26f * scale), CornerRadius(cell * 0.07f))
            drawRoundRect(Color(0xFFFFB599), Offset(cx + cell * 0.10f * scale, cy - cell * 0.24f * scale), Size(cell * 0.14f * scale, cell * 0.28f * scale), CornerRadius(cell * 0.07f))
        }
        BiomeType.HONEY_HIVE -> {
            // Amber bark + golden dripping honey canopy + shimmering nectar beads
            drawRoundRect(Color(0xFF7D4E1D), Offset(cx - cell * 0.09f * scale, cy + cell * 0.02f), Size(cell * 0.18f * scale, cell * 0.28f * scale), CornerRadius(cell * 0.05f))
            drawCircle(Color(0xFFE39E24), cell * 0.31f * scale, Offset(cx, cy - cell * 0.16f * scale))
            drawCircle(Color(0xFFFFD54F), cell * 0.20f * scale, Offset(cx - cell * 0.10f * scale, cy - cell * 0.20f * scale))
            drawCircle(Color(0xFFFFF59D), cell * 0.09f * scale, Offset(cx + cell * 0.12f * scale, cy - cell * 0.10f * scale))
            // Hanging honey drops
            val dropBob = sin(time * 3f + node.gx) * cell * 0.03f
            drawCircle(Color(0xFFFFC107), cell * 0.055f, Offset(cx - cell * 0.16f, cy + cell * 0.08f + dropBob))
            drawCircle(Color(0xFFFFC107), cell * 0.05f, Offset(cx + cell * 0.14f, cy + cell * 0.06f - dropBob))
        }
        BiomeType.BAMBOO_GROVE -> {
            // Lush glossy multi-culm jade bamboo grove with raised nodes & radiating pointed leaf sprays
            val sway = sin(time * 1.9f + node.gx * 0.5f) * cell * 0.032f
            val baseY = cy + cell * 0.28f * scale
            drawOval(Color(0xFF285C37).copy(alpha = 0.88f), Offset(cx - cell * 0.34f * scale, cy + cell * 0.12f * scale), Size(cell * 0.68f * scale, cell * 0.22f * scale))
            drawOval(Color(0xFF478F52).copy(alpha = 0.82f), Offset(cx - cell * 0.26f * scale, cy + cell * 0.14f * scale), Size(cell * 0.44f * scale, cell * 0.13f * scale))

            val stalkOffsets = if (footprintAvg >= 1.7f) floatArrayOf(-0.26f, -0.10f, 0.04f, 0.18f, 0.30f) else floatArrayOf(-0.20f, -0.04f, 0.10f, 0.22f)
            stalkOffsets.forEachIndexed { idx, ox ->
                val isBack = idx == 0 || idx == stalkOffsets.lastIndex
                val bx = cx + ox * cell * scale
                val h = cell * (0.56f + ((idx * 3) % 3) * 0.09f) * scale
                val topX = bx + (ox * 0.18f) * cell * scale + sway * (if (isBack) 0.55f else 1.0f)
                val topY = baseY - h
                val halfW = cell * (0.045f + if (idx == 2) 0.01f else 0f) * scale.coerceAtMost(1.85f)
                val stalkDark = if (isBack) Color(0xFF1E5E39) else Color(0xFF2C8A52)
                val stalkMid = if (isBack) Color(0xFF318A56) else Color(0xFF52BD76)
                val stalkSpec = if (isBack) Color(0xFF69C78A) else Color(0xFFB5F2BE)

                val p = Path().apply {
                    moveTo(bx - halfW, baseY)
                    quadraticTo((bx + topX) * 0.5f - halfW * 1.1f, (baseY + topY) * 0.5f, topX - halfW * 0.85f, topY)
                    lineTo(topX + halfW * 0.85f, topY)
                    quadraticTo((bx + topX) * 0.5f + halfW * 1.1f, (baseY + topY) * 0.5f, bx + halfW, baseY)
                    close()
                }
                drawPath(
                    path = p,
                    brush = Brush.horizontalGradient(
                        colors = listOf(stalkDark, stalkMid, stalkSpec, stalkDark),
                        startX = bx - halfW,
                        endX = bx + halfW
                    )
                )
                for (seg in 1..3) {
                    val t = seg / 4f
                    val ry = baseY - h * t
                    val rx = bx + (topX - bx) * t
                    drawLine(Color(0xFF154228), Offset(rx - halfW * 1.25f, ry), Offset(rx + halfW * 1.25f, ry), (cell * 0.028f).coerceAtLeast(1.2f), StrokeCap.Round)
                    drawLine(Color(0xFFCFF5C1), Offset(rx - halfW * 1.05f, ry - cell * 0.014f), Offset(rx + halfW * 1.05f, ry - cell * 0.014f), (cell * 0.018f).coerceAtLeast(0.9f), StrokeCap.Round)
                }

                // Pointed radiating leaf blades at top of each culm
                val angles = if (idx % 2 == 0) floatArrayOf(-155f, -120f, -40f) else floatArrayOf(-142f, -88f, -20f)
                for (la in angles) {
                    val rad = la * (PI.toFloat() / 180f)
                    val len = cell * 0.24f * scale
                    val tipX = topX + cos(rad) * len
                    val tipY = topY + sin(rad) * len * 0.82f
                    val px = -sin(rad) * cell * 0.048f * scale
                    val py = cos(rad) * cell * 0.048f * scale
                    val blade = Path().apply {
                        moveTo(topX, topY)
                        quadraticTo((topX + tipX) * 0.5f + px, (topY + tipY) * 0.5f + py, tipX, tipY)
                        quadraticTo((topX + tipX) * 0.5f - px, (topY + tipY) * 0.5f - py, topX, topY)
                        close()
                    }
                    drawPath(blade, if (la < -90f) Color(0xFF2D8E52) else Color(0xFF5DD484))
                }
            }
        }
        BiomeType.SULFUR_SPRINGS -> {
            // Tiered golden travertine fumarole cone with steaming turquoise crater
            val s = scale
            val coneBase = Path().apply {
                moveTo(cx - cell * 0.42f * s, cy + cell * 0.24f * s)
                lineTo(cx - cell * 0.20f * s, cy - cell * 0.22f * s)
                lineTo(cx + cell * 0.20f * s, cy - cell * 0.22f * s)
                lineTo(cx + cell * 0.42f * s, cy + cell * 0.24f * s)
                close()
            }
            drawPath(coneBase, Color(0xFFC29E38))
            drawRoundRect(Color(0xFFEBD173), Offset(cx - cell * 0.30f * s, cy - cell * 0.06f * s), Size(cell * 0.60f * s, cell * 0.18f * s), CornerRadius(cell * 0.08f * s))
            drawOval(Color(0xFF1EB8B0), Offset(cx - cell * 0.20f * s, cy - cell * 0.28f * s), Size(cell * 0.40f * s, cell * 0.16f * s))
            drawOval(Color(0xFF9EFFF9), Offset(cx - cell * 0.12f * s, cy - cell * 0.25f * s), Size(cell * 0.24f * s, cell * 0.09f * s))
            // Rising mineral steam puff
            val puff = (time * 0.7f + (hash % 7) * 0.14f) % 1f
            drawCircle(
                Color(0xFFFFFCEB).copy(alpha = 0.48f * (1f - puff)),
                cell * (0.10f + puff * 0.14f) * s.coerceAtMost(1.6f),
                Offset(cx + sin(time * 2.2f + hash) * cell * 0.08f, cy - cell * 0.28f * s - puff * cell * 0.34f * s)
            )
        }
        BiomeType.GREEN_PLAINS -> {
            val offsetShift = ((hash % 5) - 2) * 0.03f * cell
            drawRoundRect(node.type.accentColor, Offset(cx - cell * 0.09f * scale, cy + cell * 0.04f * scale), Size(cell * 0.18f * scale, cell * 0.26f * scale), CornerRadius(cell * 0.05f))
            drawCircle(node.type.primaryColor, cell * 0.31f * scale, Offset(cx + offsetShift, cy - cell * 0.14f * scale))
            if (footprintAvg >= 1.7f) {
                drawCircle(Color(0xFF3E8F5B), cell * 0.22f * scale, Offset(cx - cell * 0.20f * scale + offsetShift, cy - cell * 0.06f * scale))
                drawCircle(Color(0xFF52AD6E), cell * 0.21f * scale, Offset(cx + cell * 0.20f * scale + offsetShift, cy - cell * 0.08f * scale))
            }
            drawCircle(Color(0xFF7BC48E), cell * 0.16f * scale, Offset(cx - cell * 0.11f * scale + offsetShift, cy - cell * 0.20f * scale))
            drawCircle(Color(0xFF439E62), cell * 0.13f * scale, Offset(cx + cell * 0.12f * scale + offsetShift, cy - cell * 0.10f * scale))
        }
    }
}

private fun lerpRendererColor(a: Color, b: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * c,
        green = a.green + (b.green - a.green) * c,
        blue = a.blue + (b.blue - a.blue) * c,
        alpha = a.alpha + (b.alpha - a.alpha) * c
    )
}


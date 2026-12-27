package com.example.ui.survival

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
import androidx.compose.ui.graphics.lerp
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.survival.model.DungeonInteriorPropKind
import com.example.survival.model.DungeonType
import com.example.survival.model.SnakePoint
import com.example.survival.model.WalkInDungeonLayout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders the ground-level interior of a large multi-room Walk-In Surface Dungeon:
 * - Wide courtyard approach + 4-step thematic horizontal staircase + flanking biome guardian pillars
 * - Biome-styled dungeon floor tiles, woven carpet runners, glowing ancient rune circles & flickering braziers
 * - Solid seamless auto-tiled perimeter walls, room dividers & interior colonnade pillars
 * - Bright entrance framing pillars, asymmetric glowing oval porthole window & animated themed doorway
 */
fun DrawScope.drawWalkInDungeonInterior(
    dungeon: WalkInDungeonLayout,
    doorOpenRatio: Float,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float,
    time: Float
) {
    val p = paletteForBiomeDungeon(dungeon.biome)
    val open = doorOpenRatio.coerceIn(0f, 1f)
    val smoothOpen = open * open * (3f - 2f * open)
    val pulse = 0.74f + 0.26f * sin(time * 2.4f + dungeon.anchorGx * 0.7f)
    val sw = (cell * 0.05f).coerceAtLeast(1.5f)

    val floorLight = lerp(dungeon.dungeonType.floorLight, p.facadeBase, 0.28f)
    val floorDark = lerp(dungeon.dungeonType.floorDark, p.facadeShade, 0.30f)
    val groutCol = Color.Black.copy(alpha = 0.24f)

    val doorCx = halfW + (dungeon.doorwayPos.x - camX) * cell
    val doorCy = halfH + (dungeon.doorwayPos.y - camY) * cell

    // 1. Wide ambient courtyard plaza grounding the entrance & stairs
    drawRoundRect(
        color = p.outline.copy(alpha = 0.18f),
        topLeft = Offset(doorCx - cell * 3.1f, doorCy - cell * 0.4f),
        size = Size(cell * 6.2f, cell * 2.25f),
        cornerRadius = CornerRadius(cell * 0.55f)
    )

    // 2. Interior dungeon floor tiles with checkerboard flagstone texture & subtle seams
    for (pos in dungeon.floorPositions) {
        val left = halfW + (pos.x - camX) * cell - cell * 0.5f
        val top = halfH + (pos.y - camY) * cell - cell * 0.5f
        val isEven = (abs(pos.x + pos.y) % 2) == 0
        drawRect(if (isEven) floorLight else floorDark, Offset(left, top), Size(cell + 0.9f, cell + 0.9f))
        // Subtle stone slab seams
        drawLine(groutCol, Offset(left, top + cell * 0.5f), Offset(left + cell + 0.9f, top + cell * 0.5f), cell * 0.03f)
        drawLine(groutCol, Offset(left + cell * 0.5f, top), Offset(left + cell * 0.5f, top + cell + 0.9f), cell * 0.03f)
    }

    // 3. Interior atmospheric props (carpets, rune circles, braziers, crates, gold piles, spores, crystals)
    val carpetCol = lerp(p.facadePillar, p.wingWallShade, 0.35f)
    val trimCol = p.portholeCore.copy(alpha = 0.72f)
    for ((pos, kind) in dungeon.props) {
        val px = halfW + (pos.x - camX) * cell
        val py = halfH + (pos.y - camY) * cell
        when (kind) {
            DungeonInteriorPropKind.CARPET -> {
                drawRect(carpetCol.copy(alpha = 0.85f), Offset(px - cell * 0.34f, py - cell * 0.52f), Size(cell * 0.68f, cell * 1.04f))
                drawLine(trimCol, Offset(px - cell * 0.28f, py - cell * 0.52f), Offset(px - cell * 0.28f, py + cell * 0.52f), cell * 0.045f)
                drawLine(trimCol, Offset(px + cell * 0.28f, py - cell * 0.52f), Offset(px + cell * 0.28f, py + cell * 0.52f), cell * 0.045f)
            }
            DungeonInteriorPropKind.BANNER_RUG -> {
                drawRect(carpetCol.copy(alpha = 0.78f), Offset(px - cell * 0.52f, py - cell * 0.32f), Size(cell * 1.04f, cell * 0.64f))
                drawLine(trimCol, Offset(px - cell * 0.52f, py - cell * 0.26f), Offset(px + cell * 0.52f, py - cell * 0.26f), cell * 0.04f)
                drawLine(trimCol, Offset(px - cell * 0.52f, py + cell * 0.26f), Offset(px + cell * 0.52f, py + cell * 0.26f), cell * 0.04f)
            }
            DungeonInteriorPropKind.RUNE_CIRCLE -> {
                val r = cell * 0.85f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.portholeGlow.copy(alpha = 0.30f * pulse), Color.Transparent),
                        center = Offset(px, py),
                        radius = r * 1.25f
                    ),
                    radius = r * 1.25f,
                    center = Offset(px, py)
                )
                drawCircle(p.portholeGlow.copy(alpha = 0.72f * pulse), r * 0.78f, Offset(px, py), style = Stroke(width = cell * 0.06f))
                drawCircle(p.portholeCore.copy(alpha = 0.65f * pulse), r * 0.46f, Offset(px, py), style = Stroke(width = cell * 0.04f))
                drawCircle(p.portholeCore.copy(alpha = 0.80f * pulse), r * 0.14f, Offset(px, py))
            }
            DungeonInteriorPropKind.BRAZIER -> {
                val flicker = 0.84f + 0.16f * sin(time * 6.5f + pos.x * 1.3f + pos.y)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.portholeGlow.copy(alpha = 0.48f * flicker), Color.Transparent),
                        center = Offset(px, py),
                        radius = cell * 1.45f
                    ),
                    radius = cell * 1.45f,
                    center = Offset(px, py)
                )
                drawCircle(Color(0xFF2B242B), cell * 0.24f, Offset(px, py))
                drawCircle(p.portholeGlow, cell * 0.15f * flicker, Offset(px, py))
                drawCircle(p.portholeCore, cell * 0.08f * flicker, Offset(px, py))
            }
            DungeonInteriorPropKind.CRATE -> {
                drawRoundRect(Color(0xFF7D5333), Offset(px - cell * 0.26f, py - cell * 0.26f), Size(cell * 0.52f, cell * 0.52f), CornerRadius(cell * 0.08f))
                drawRoundRect(Color(0xFF4F311A), Offset(px - cell * 0.26f, py - cell * 0.26f), Size(cell * 0.52f, cell * 0.52f), CornerRadius(cell * 0.08f), style = Stroke(width = cell * 0.04f))
            }
            DungeonInteriorPropKind.GOLD_PILE -> {
                drawCircle(Color(0xFFD99E26), cell * 0.20f, Offset(px - cell * 0.10f, py + cell * 0.06f))
                drawCircle(Color(0xFFFFD54F), cell * 0.16f, Offset(px + cell * 0.08f, py - cell * 0.04f))
                drawCircle(Color(0xFFFFF5B3), cell * 0.08f, Offset(px + cell * 0.02f, py - cell * 0.10f))
            }
            DungeonInteriorPropKind.BONES -> {
                drawLine(Color(0xFFDCD6C9).copy(alpha = 0.72f), Offset(px - cell * 0.20f, py - cell * 0.10f), Offset(px + cell * 0.20f, py + cell * 0.12f), cell * 0.08f, StrokeCap.Round)
                drawLine(Color(0xFFDCD6C9).copy(alpha = 0.72f), Offset(px - cell * 0.16f, py + cell * 0.16f), Offset(px + cell * 0.16f, py - cell * 0.16f), cell * 0.07f, StrokeCap.Round)
            }
            DungeonInteriorPropKind.SPORE_PATCH -> {
                drawCircle(p.wingTrim.copy(alpha = 0.36f * pulse), cell * 0.26f, Offset(px - cell * 0.08f, py + cell * 0.04f))
                drawCircle(p.moteColor.copy(alpha = 0.55f * pulse), cell * 0.11f, Offset(px + cell * 0.10f, py - cell * 0.08f))
            }
            DungeonInteriorPropKind.CRYSTAL_SHARD -> {
                drawCircle(p.portholeGlow.copy(alpha = 0.38f * pulse), cell * 0.24f, Offset(px, py))
                val shard = Path().apply {
                    moveTo(px, py - cell * 0.26f)
                    lineTo(px + cell * 0.16f, py + cell * 0.06f)
                    lineTo(px, py + cell * 0.22f)
                    lineTo(px - cell * 0.14f, py + cell * 0.04f)
                    close()
                }
                drawPath(shard, p.portholeGlow)
                drawPath(shard, p.portholeCore.copy(alpha = 0.8f), style = Stroke(width = cell * 0.03f))
            }
        }
    }

    // 4. Wide horizontal 4-step entrance staircase right south of the doorway (matching user's sketch!)
    val stairTopY = doorCy + cell * 0.44f
    val stairTotalH = cell * 1.06f
    val eachH = stairTotalH / 4f
    for (si in 0 until 4) {
        val t = si / 3f
        val stairW = cell * (2.52f + t * 0.46f)
        val sy = stairTopY + si * eachH
        drawRoundRect(p.stepTread, Offset(doorCx - stairW * 0.5f, sy), Size(stairW, eachH * 0.62f), CornerRadius(cell * 0.05f))
        drawRoundRect(p.stepRiser, Offset(doorCx - stairW * 0.5f, sy + eachH * 0.52f), Size(stairW, eachH * 0.50f), CornerRadius(cell * 0.04f))
        drawRoundRect(p.outline.copy(alpha = 0.72f), Offset(doorCx - stairW * 0.5f, sy), Size(stairW, eachH), CornerRadius(cell * 0.05f), style = Stroke(width = sw * 0.55f))
    }
    if (dungeon.dungeonType == DungeonType.ABANDONED_MINE) {
        drawLine(Color(0xFFBAC4D0), Offset(doorCx - cell * 0.28f, stairTopY), Offset(doorCx - cell * 0.28f, stairTopY + stairTotalH + cell * 0.10f), cell * 0.08f, StrokeCap.Round)
        drawLine(Color(0xFFBAC4D0), Offset(doorCx + cell * 0.28f, stairTopY), Offset(doorCx + cell * 0.28f, stairTopY + stairTotalH + cell * 0.10f), cell * 0.08f, StrokeCap.Round)
    }

    // 5. Seamless auto-tiled solid walls & internal colonnade pillars (exact same auto-tiler as cabins!)
    val wallSet = dungeon.wallPositions
    val wallBevel = lerp(p.facadeBase, Color.White, 0.22f)
    for (pos in wallSet) {
        val cx = halfW + (pos.x - camX) * cell
        val cy = halfH + (pos.y - camY) * cell
        var mask = 0
        if (GridPos(pos.x, pos.y - 1) in wallSet) mask = mask or 1
        if (GridPos(pos.x + 1, pos.y) in wallSet) mask = mask or 2
        if (GridPos(pos.x, pos.y + 1) in wallSet) mask = mask or 4
        if (GridPos(pos.x - 1, pos.y) in wallSet) mask = mask or 8
        val isPillar = pos in dungeon.pillarPositions
        drawSeamlessWallTile(
            cx = cx,
            cy = cy,
            cell = cell,
            connectMask = if (isPillar) 0 else mask,
            baseColor = if (isPillar) p.facadePillar else p.facadeBase,
            bevelColor = wallBevel.copy(alpha = 0.52f),
            shadowColor = p.outline
        )
        if (isPillar) {
            drawCircle(p.portholeGlow.copy(alpha = 0.52f * pulse), cell * 0.18f, Offset(cx, cy))
            drawCircle(p.portholeCore.copy(alpha = 0.85f * pulse), cell * 0.08f, Offset(cx, cy))
        }
    }

    // 6. Signature bright entrance framing pillars flanking the front doorway (from user's sketch!)
    for (side in floatArrayOf(-1f, 1f)) {
        val px = doorCx + side * cell * 0.72f
        drawRoundRect(
            color = p.facadePillar,
            topLeft = Offset(px - cell * 0.16f, doorCy - cell * 0.54f),
            size = Size(cell * 0.32f, cell * 1.06f),
            cornerRadius = CornerRadius(cell * 0.10f)
        )
        drawRoundRect(
            color = p.outline,
            topLeft = Offset(px - cell * 0.16f, doorCy - cell * 0.54f),
            size = Size(cell * 0.32f, cell * 1.06f),
            cornerRadius = CornerRadius(cell * 0.10f),
            style = Stroke(width = sw * 0.75f)
        )
    }

    // 7. Signature glowing oval porthole window on the front-right facade wall beside the doorway
    val portCx = doorCx + cell * 1.38f
    val portCy = doorCy - cell * 0.08f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(p.portholeGlow.copy(alpha = 0.45f * pulse), Color.Transparent),
            center = Offset(portCx, portCy),
            radius = cell * 0.52f
        ),
        radius = cell * 0.52f,
        center = Offset(portCx, portCy)
    )
    drawOval(p.portholeOuter, Offset(portCx - cell * 0.22f, portCy - cell * 0.28f), Size(cell * 0.44f, cell * 0.56f))
    drawOval(p.portholeGlow, Offset(portCx - cell * 0.14f, portCy - cell * 0.18f), Size(cell * 0.28f, cell * 0.36f))
    drawOval(p.portholeCore, Offset(portCx - cell * 0.08f, portCy - cell * 0.12f), Size(cell * 0.14f, cell * 0.18f))

    // 8. Animated walk-in door mechanism right inside the open doorway threshold
    val dLeft = doorCx - cell * 0.56f
    val dTop = doorCy - cell * 0.46f
    val dW = cell * 1.12f
    val dH = cell * 0.92f
    drawWalkInDoorLeaves(dungeon.dungeonType, dLeft, dTop, dW, dH, cell, time, open, smoothOpen, pulse)

    // 9. Twin flanking biome guardian pillars (spotted mushrooms, obelisks, lanterns, braziers...)
    for (gp in dungeon.guardianPillars) {
        val gx = halfW + (gp.x - camX) * cell
        val gy = halfH + (gp.y - camY) * cell + cell * 0.36f
        drawBiomeDungeonGuardian(dungeon.biome, p, gx, gy, cell, time, isRight = gp.x > dungeon.anchorGx)
    }
}

/**
 * Draws the massive overhanging cutaway roof covering the full multi-room walk-in dungeon footprint.
 * Drawn AFTER the snake (same layer as [drawEnclosedCabinRoof]): solid & monumental outside,
 * fading cleanly transparent (~0.06f) the moment you crawl straight inside!
 */
fun DrawScope.drawWalkInDungeonRoof(
    dungeon: WalkInDungeonLayout,
    snakeHead: SnakePoint?,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float,
    time: Float
) {
    val p = paletteForBiomeDungeon(dungeon.biome)
    val pulse = 0.74f + 0.26f * sin(time * 2.4f + dungeon.anchorGx * 0.7f)
    val sw = (cell * 0.055f).coerceAtLeast(1.6f)

    val isInside = snakeHead != null && GridPos(snakeHead.x.roundToInt(), snakeHead.y.roundToInt()) in dungeon.floorPositions
    val doorDist = if (snakeHead != null) {
        hypot(snakeHead.x - dungeon.doorwayPos.x, snakeHead.y - dungeon.doorwayPos.y)
    } else 99f

    val roofAlpha = when {
        isInside -> 0.06f
        doorDist < 1.85f -> {
            val t = ((doorDist - 0.55f) / 1.30f).coerceIn(0f, 1f)
            0.06f + 0.88f * t
        }
        else -> 0.94f
    }
    if (roofAlpha <= 0.04f) return

    val allFootprint = dungeon.wallPositions + dungeon.floorPositions
    val midY = (dungeon.minY + dungeon.maxY) * 0.5f

    // 1. Soft drop shadow underneath the entire monumental roof silhouette
    if (roofAlpha > 0.20f) {
        for (pos in allFootprint) {
            val l = halfW + (pos.x - camX) * cell - cell * 0.56f
            val t = halfH + (pos.y - camY) * cell - cell * 0.56f
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.16f * roofAlpha),
                topLeft = Offset(l + cell * 0.10f, t + cell * 0.16f),
                size = Size(cell * 1.12f, cell * 1.12f),
                cornerRadius = CornerRadius(cell * 0.20f)
            )
        }
    }

    // 2. Main biome-matched roof shingles/canopy slabs matching the exact multi-room dungeon shape
    for (pos in allFootprint) {
        val l = halfW + (pos.x - camX) * cell - cell * 0.56f
        val t = halfH + (pos.y - camY) * cell - cell * 0.56f
        val isUpper = pos.y <= midY
        val isFrontEdge = GridPos(pos.x, pos.y + 1) !in allFootprint
        val isOuterEdge = GridPos(pos.x - 1, pos.y) !in allFootprint || GridPos(pos.x + 1, pos.y) !in allFootprint || GridPos(pos.x, pos.y - 1) !in allFootprint
        val tileCol = when {
            pos == dungeon.doorwayPos -> p.wingTrim
            isFrontEdge -> p.canopyDark
            isUpper -> p.canopyHighlight
            isOuterEdge -> p.wingWall
            else -> p.canopyMid
        }
        drawRoundRect(
            color = tileCol.copy(alpha = roofAlpha),
            topLeft = Offset(l, t),
            size = Size(cell * 1.12f, cell * 1.12f),
            cornerRadius = CornerRadius(cell * 0.18f)
        )
        // Subtle architectural border on exposed exterior roof edges
        if (isOuterEdge || isFrontEdge) {
            drawRoundRect(
                color = p.outline.copy(alpha = 0.48f * roofAlpha),
                topLeft = Offset(l, t),
                size = Size(cell * 1.12f, cell * 1.12f),
                cornerRadius = CornerRadius(cell * 0.18f),
                style = Stroke(width = sw * 0.65f)
            )
        }
    }

    // 3. Central monumental crest / biome roof signature details
    val centerX = halfW + ((dungeon.minX + dungeon.maxX) * 0.5f - camX) * cell
    val centerY = halfH + ((dungeon.minY + dungeon.maxY) * 0.5f - camY) * cell
    val roofW = dungeon.width * cell

    when (dungeon.biome) {
        BiomeType.MUSHROOM_WASTES -> {
            // Iconic white polka-dots across the giant plum-pink mushroom dungeon roof
            drawCircle(Color(0xFFFFE6F5).copy(alpha = 0.85f * roofAlpha), cell * 0.72f, Offset(centerX - roofW * 0.24f, centerY - cell * 1.1f))
            drawCircle(Color.White.copy(alpha = 0.88f * roofAlpha), cell * 0.62f, Offset(centerX + roofW * 0.18f, centerY - cell * 0.6f))
            drawCircle(Color(0xFFFFD6F0).copy(alpha = 0.78f * roofAlpha), cell * 0.52f, Offset(centerX - cell * 0.3f, centerY + cell * 1.4f))
            drawCircle(Color(0xFFFFD6F0).copy(alpha = 0.75f * roofAlpha), cell * 0.46f, Offset(centerX + roofW * 0.32f, centerY + cell * 0.9f))
            drawCircle(Color.White.copy(alpha = 0.72f * roofAlpha), cell * 0.42f, Offset(centerX - roofW * 0.36f, centerY + cell * 0.6f))
        }
        BiomeType.FIRE_LANDS -> {
            val crack = Path().apply {
                moveTo(centerX - roofW * 0.30f, centerY + cell * 1.2f)
                lineTo(centerX - cell * 0.8f, centerY - cell * 0.4f)
                lineTo(centerX + cell * 0.6f, centerY + cell * 0.2f)
                lineTo(centerX + roofW * 0.28f, centerY - cell * 1.4f)
            }
            drawPath(crack, Color(0xFFFF6D24).copy(alpha = 0.80f * pulse * roofAlpha), style = Stroke(width = cell * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(crack, Color(0xFFFFE07D).copy(alpha = 0.72f * pulse * roofAlpha), style = Stroke(width = cell * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> {
            val diamond = Path().apply {
                moveTo(centerX, centerY - cell * 1.9f)
                lineTo(centerX + cell * 2.1f, centerY)
                lineTo(centerX, centerY + cell * 1.9f)
                lineTo(centerX - cell * 2.1f, centerY)
                close()
            }
            drawPath(diamond, p.portholeGlow.copy(alpha = 0.45f * pulse * roofAlpha))
            drawPath(diamond, p.portholeCore.copy(alpha = 0.82f * pulse * roofAlpha), style = Stroke(width = cell * 0.14f, join = StrokeJoin.Round))
        }
        BiomeType.CHERRY_BLOSSOM -> {
            for (i in -3..3) {
                drawCircle(Color(0xFFFFCFE4).copy(alpha = 0.86f * roofAlpha), cell * (0.62f + (abs(i) % 2) * 0.18f), Offset(centerX + i * cell * 1.45f, centerY + (if (i % 2 == 0) -0.9f else 0.9f) * cell))
            }
        }
        BiomeType.HONEY_HIVE -> {
            for (i in -2..2) {
                drawCircle(Color(0xFFFFE885).copy(alpha = 0.55f * roofAlpha), cell * 0.68f, Offset(centerX + i * cell * 1.65f, centerY + (abs(i) % 2) * cell * 0.8f), style = Stroke(width = cell * 0.14f))
            }
        }
        else -> {
            // Bold ridge crest beam & glowing central medallion
            drawRoundRect(
                color = p.canopyDark.copy(alpha = 0.80f * roofAlpha),
                topLeft = Offset(centerX - roofW * 0.36f, centerY - cell * 0.24f),
                size = Size(roofW * 0.72f, cell * 0.48f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            drawCircle(p.portholeGlow.copy(alpha = 0.65f * pulse * roofAlpha), cell * 0.62f, Offset(centerX, centerY))
            drawCircle(p.portholeCore.copy(alpha = 0.85f * pulse * roofAlpha), cell * 0.28f, Offset(centerX, centerY))
        }
    }

    // Floating biome motes gently drifting over the monumental roof while outside
    if (roofAlpha > 0.35f) {
        val doorCx = halfW + (dungeon.doorwayPos.x - camX) * cell
        val doorCy = halfH + (dungeon.doorwayPos.y - camY) * cell
        drawDungeonAmbientMotes(dungeon.biome, p.moteColor, doorCx, doorCy, cell, time, dungeon.anchorGx * 13 + dungeon.anchorGy * 29)
    }
}

private fun DrawScope.drawWalkInDoorLeaves(
    dType: DungeonType,
    doorLeft: Float,
    doorTop: Float,
    doorW: Float,
    doorH: Float,
    cell: Float,
    time: Float,
    open: Float,
    smoothOpen: Float,
    pulse: Float
) {
    val accent = dType.accentColor
    when (dType) {
        DungeonType.ANCIENT_RUINS -> {
            val slideX = doorW * 0.92f * smoothOpen
            val slabLeft = doorLeft + slideX
            drawRoundRect(Color(0xFF6A6559), Offset(slabLeft, doorTop), Size(doorW, doorH), CornerRadius(cell * 0.10f))
            drawRoundRect(Color(0xFF9C9178), Offset(slabLeft + cell * 0.08f, doorTop + cell * 0.08f), Size(doorW - cell * 0.16f, doorH - cell * 0.16f), CornerRadius(cell * 0.08f), style = Stroke(width = cell * 0.05f))
            drawCircle(accent.copy(alpha = 0.78f * pulse), cell * 0.18f, Offset(slabLeft + doorW * 0.5f, doorTop + doorH * 0.5f), style = Stroke(width = cell * 0.05f))
            if (open in 0.03f..0.97f) {
                val dustAlpha = sin(open * PI.toFloat()).coerceIn(0f, 1f) * 0.72f
                for (di in 0..3) {
                    val dx = doorLeft + cell * (0.14f + di * 0.28f) + sin(time * 9f + di) * cell * 0.06f
                    val dy = doorTop + doorH - cell * (0.04f + abs(sin(time * 6f + di)) * 0.14f)
                    drawCircle(Color(0xFFD9CDBA).copy(alpha = dustAlpha), cell * 0.13f, Offset(dx, dy))
                }
            }
        }
        DungeonType.ABANDONED_MINE -> {
            val leafW = doorW * 0.5f
            val shift = leafW * 0.90f * smoothOpen
            drawRoundRect(Color(0xFF7D5333), Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.07f))
            drawRoundRect(Color(0xFF7D5333), Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.07f))
            drawRect(Color(0xFF3E444F), Offset(doorLeft - shift, doorTop + doorH * 0.30f), Size(leafW, cell * 0.08f))
            drawRect(Color(0xFF3E444F), Offset(doorLeft + leafW + shift, doorTop + doorH * 0.66f), Size(leafW, cell * 0.08f))
        }
        DungeonType.MUSHROOM_DUNGEON -> {
            val strands = 5
            for (si in 0 until strands) {
                val baseT = (si + 0.5f) / strands.toFloat()
                val side = if (baseT < 0.5f) -1f else 1f
                val sway = sin(time * 2.8f + si) * cell * 0.04f
                val vx = doorLeft + doorW * baseT + side * doorW * 0.44f * smoothOpen + sway
                drawLine(
                    color = if (si % 2 == 0) Color(0xFF9C4786) else Color(0xFFDF7AD1),
                    start = Offset(vx, doorTop),
                    end = Offset(vx, doorTop + doorH * (0.94f - smoothOpen * 0.22f)),
                    strokeWidth = cell * 0.15f,
                    cap = StrokeCap.Round
                )
                drawCircle(accent.copy(alpha = 0.85f * pulse), cell * 0.06f, Offset(vx, doorTop + doorH * 0.60f))
            }
        }
        DungeonType.CRYSTAL_LABYRINTH -> {
            val leafW = doorW * 0.5f
            val shift = leafW * 0.92f * smoothOpen
            val cCol = Color(0xFF47CBE8).copy(alpha = 0.86f)
            drawRoundRect(cCol, Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.09f))
            drawRoundRect(cCol, Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.09f))
        }
        DungeonType.FIRE_CATACOMBS -> {
            val liftY = doorH * 0.88f * smoothOpen
            val visibleBottom = (doorTop + doorH - liftY).coerceAtLeast(doorTop + cell * 0.14f)
            val barCol = Color(0xFF282B34)
            for (bi in 0..3) {
                val bx = doorLeft + cell * (0.14f + bi * 0.28f)
                drawLine(barCol, Offset(bx, doorTop), Offset(bx, visibleBottom), cell * 0.085f, StrokeCap.Round)
            }
            if (visibleBottom > doorTop + cell * 0.24f) {
                drawLine(Color(0xFFFF7A33).copy(alpha = 0.85f * pulse), Offset(doorLeft, visibleBottom - cell * 0.18f), Offset(doorLeft + doorW, visibleBottom - cell * 0.18f), cell * 0.075f)
            }
        }
    }
}

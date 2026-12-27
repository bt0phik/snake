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
import com.example.model.BiomeType
import com.example.survival.model.DungeonType
import com.example.survival.model.ResourceNode
import com.example.survival.model.SnakePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Draws a monumental biome-matched dungeon entrance across all 17 Survival biomes,
 * modeled directly after the user's hand-drawn example:
 * - Huge overhanging biome cliff/canopy roof spanning above the entrance
 * - Wide flaring wing walls extending left and right across the cleared courtyard
 * - Bold recessed central facade framed by bright vertical trim pillars
 * - Asymmetric glowing oval porthole window on the upper right of the facade
 * - Recessed walk-in doorway preserving each DungeonType's animated door mechanism
 * - Wide stepped horizontal staircase flanked by twin biome guardian pillars/sculptures
 */
fun DrawScope.drawMonumentalBiomeDungeonEntrance(
    node: ResourceNode,
    biome: BiomeType,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    openRatio: Float = 0f
) {
    drawMonumentalBiomeDungeonBase(node, biome, cx, cy, cell, time, openRatio)
    drawMonumentalBiomeDungeonRoof(node, biome, null, cx, cy, cell, time)
}

/**
 * Draws the solid ground-level half of the monumental biome dungeon (plaza, wing walls, central facade,
 * recessed doorway + animated door, wide horizontal staircase, and twin flanking guardians).
 * Rendered underneath the snake so it glides cleanly onto the stairs into the doorway.
 */
fun DrawScope.drawMonumentalBiomeDungeonBase(
    node: ResourceNode,
    biome: BiomeType,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    openRatio: Float = 0f
) {
    val dType = node.dungeonType ?: DungeonType.ABANDONED_MINE
    val p = paletteForBiomeDungeon(biome)
    val open = openRatio.coerceIn(0f, 1f)
    val smoothOpen = open * open * (3f - 2f * open)
    val pulse = 0.74f + 0.26f * sin(time * 2.4f + node.gx * 0.8f)
    val strokeW = (cell * 0.055f).coerceAtLeast(1.8f)

    // 1. Wide cleared plaza shadow grounding the entire monument
    drawRoundRect(
        color = p.outline.copy(alpha = 0.20f),
        topLeft = Offset(cx - cell * 4.85f, cy - cell * 2.85f),
        size = Size(cell * 9.70f, cell * 4.20f),
        cornerRadius = CornerRadius(cell * 0.85f)
    )
    // Soft stone/moss approach shadow right beneath the stairs & flanking guardians
    drawOval(
        color = p.outline.copy(alpha = 0.24f),
        topLeft = Offset(cx - cell * 2.45f, cy + cell * 0.72f),
        size = Size(cell * 4.90f, cell * 0.92f)
    )

    // 2. Massive flaring left & right wing walls behind the central facade (as drawn in user's sketch)
    drawWingButtressWalls(biome, p, cx, cy, cell, strokeW)

    // 3. Central tall monumental facade chamber framed by vertical bright accent pillars
    val facW = cell * 3.68f
    val facH = cell * 2.74f
    val facLeft = cx - facW * 0.5f
    val facTop = cy - cell * 2.52f
    val facBottom = facTop + facH

    // Ground contact shadow right beside central facade base
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(facLeft - cell * 0.06f, facBottom - cell * 0.14f),
        size = Size(facW + cell * 0.22f, cell * 0.34f),
        cornerRadius = CornerRadius(cell * 0.18f)
    )

    // Recessed main facade body
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(p.facadeShade, p.facadeBase, p.facadeBase),
            startY = facTop,
            endY = facBottom
        ),
        topLeft = Offset(facLeft, facTop),
        size = Size(facW, facH),
        cornerRadius = CornerRadius(cell * 0.22f)
    )

    // Subtle biome wall texture details on central facade
    drawFacadeSurfaceDetails(biome, p, facLeft, facTop, facW, facH, cell)

    // Left & right bright vertical framing pillars (matching bright pink vertical borders in sketch)
    val pillarW = cell * 0.30f
    drawRoundRect(
        color = p.facadePillar,
        topLeft = Offset(facLeft - cell * 0.06f, facTop - cell * 0.04f),
        size = Size(pillarW, facH + cell * 0.08f),
        cornerRadius = CornerRadius(cell * 0.12f)
    )
    drawRoundRect(
        color = p.facadePillar,
        topLeft = Offset(facLeft + facW - pillarW + cell * 0.06f, facTop - cell * 0.04f),
        size = Size(pillarW, facH + cell * 0.08f),
        cornerRadius = CornerRadius(cell * 0.12f)
    )
    drawRoundRect(
        color = p.outline,
        topLeft = Offset(facLeft - cell * 0.06f, facTop - cell * 0.04f),
        size = Size(pillarW, facH + cell * 0.08f),
        cornerRadius = CornerRadius(cell * 0.12f),
        style = Stroke(width = strokeW * 0.85f)
    )
    drawRoundRect(
        color = p.outline,
        topLeft = Offset(facLeft + facW - pillarW + cell * 0.06f, facTop - cell * 0.04f),
        size = Size(pillarW, facH + cell * 0.08f),
        cornerRadius = CornerRadius(cell * 0.12f),
        style = Stroke(width = strokeW * 0.85f)
    )
    // Crisp central facade outline
    drawRoundRect(
        color = p.outline,
        topLeft = Offset(facLeft, facTop),
        size = Size(facW, facH),
        cornerRadius = CornerRadius(cell * 0.22f),
        style = Stroke(width = strokeW)
    )

    // 4. Cast deep shadow from the overhanging cutaway roof onto top of central facade & wings
    drawRoundRect(
        color = p.outline.copy(alpha = 0.34f),
        topLeft = Offset(cx - cell * 4.55f, cy - cell * 2.38f),
        size = Size(cell * 9.10f, cell * 0.42f),
        cornerRadius = CornerRadius(cell * 0.20f)
    )

    // 5. Left subtle carved biome crest + Right asymmetric glowing oval porthole window (from sketch!)
    drawBiomeFacadeCrest(biome, p, cx - cell * 1.02f, cy - cell * 1.38f, cell * 0.30f)

    val portCx = cx + cell * 1.04f
    val portCy = cy - cell * 1.38f
    val portW = cell * 0.56f
    val portH = cell * 0.68f
    // Warm radiating window aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.portholeGlow.copy(alpha = 0.48f * pulse), Color.Transparent),
            center = Offset(portCx, portCy),
            radius = cell * 0.72f
        ),
        radius = cell * 0.72f,
        center = Offset(portCx, portCy)
    )
    // Thick recessed outer rim ring
    drawOval(
        color = p.portholeOuter,
        topLeft = Offset(portCx - portW * 0.5f, portCy - portH * 0.5f),
        size = Size(portW, portH)
    )
    // Glowing inner oval aperture
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(p.portholeCore, p.portholeGlow),
            center = Offset(portCx - portW * 0.08f, portCy - portH * 0.10f),
            radius = portH * 0.52f
        ),
        topLeft = Offset(portCx - portW * 0.32f, portCy - portH * 0.34f),
        size = Size(portW * 0.64f, portH * 0.68f)
    )
    drawOval(
        color = p.outline,
        topLeft = Offset(portCx - portW * 0.5f, portCy - portH * 0.5f),
        size = Size(portW, portH),
        style = Stroke(width = strokeW * 0.72f)
    )

    // 6. Recessed Walk-In Doorway & Animated Door Mechanism right above the top stair
    val doorW = cell * 1.66f
    val doorH = cell * 1.18f
    val doorLeft = cx - doorW * 0.5f
    val doorTop = facBottom - doorH - cell * 0.04f

    drawRoundRect(
        color = p.facadeShade,
        topLeft = Offset(doorLeft - cell * 0.16f, doorTop - cell * 0.14f),
        size = Size(doorW + cell * 0.32f, doorH + cell * 0.22f),
        cornerRadius = CornerRadius(cell * 0.26f)
    )
    drawRoundRect(
        color = Color(0xFF0E0B14),
        topLeft = Offset(doorLeft, doorTop),
        size = Size(doorW, doorH),
        cornerRadius = CornerRadius(cell * 0.18f)
    )
    // Inviting interior glow growing stronger as player approaches and door opens
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                p.portholeGlow.copy(alpha = (0.28f + 0.56f * smoothOpen) * pulse),
                Color.Transparent
            ),
            center = Offset(cx, doorTop + doorH * 0.58f),
            radius = cell * (0.95f + 0.42f * smoothOpen)
        ),
        radius = cell * (0.95f + 0.42f * smoothOpen),
        center = Offset(cx, doorTop + doorH * 0.58f)
    )
    // Interior descending steps visible through the open doorway
    for (s in 0 until 3) {
        val sw = doorW * (0.76f - s * 0.12f)
        drawRoundRect(
            color = p.stepTread.copy(alpha = (0.26f + 0.42f * smoothOpen) * (1f - s * 0.20f)),
            topLeft = Offset(cx - sw * 0.5f, doorTop + cell * (0.30f + s * 0.24f)),
            size = Size(sw, cell * 0.13f),
            cornerRadius = CornerRadius(cell * 0.04f)
        )
    }

    drawAnimatedDungeonDoorMechanism(
        dType = dType,
        accent = dType.accentColor,
        doorLeft = doorLeft,
        doorTop = doorTop,
        doorW = doorW,
        doorH = doorH,
        cell = cell,
        time = time,
        open = open,
        smoothOpen = smoothOpen,
        pulse = pulse
    )

    drawRoundRect(
        color = p.outline,
        topLeft = Offset(doorLeft - cell * 0.16f, doorTop - cell * 0.14f),
        size = Size(doorW + cell * 0.32f, doorH + cell * 0.22f),
        cornerRadius = CornerRadius(cell * 0.26f),
        style = Stroke(width = strokeW * 0.85f)
    )

    // 7. Wide horizontal stepped staircase leading up to the entrance (exact sketch layout!)
    val stairCount = 4
    val stairStartY = facBottom - cell * 0.06f
    val stepTotalH = cell * 1.12f
    val eachH = stepTotalH / stairCount.toFloat()
    for (si in 0 until stairCount) {
        val t = si / (stairCount - 1f)
        val sw = cell * (2.56f + t * 0.42f)
        val sy = stairStartY + si * eachH
        // Top sunlit tread
        drawRoundRect(
            color = p.stepTread,
            topLeft = Offset(cx - sw * 0.5f, sy),
            size = Size(sw, eachH * 0.62f),
            cornerRadius = CornerRadius(cell * 0.05f)
        )
        // Front darker riser bevel
        drawRoundRect(
            color = p.stepRiser,
            topLeft = Offset(cx - sw * 0.5f, sy + eachH * 0.52f),
            size = Size(sw, eachH * 0.50f),
            cornerRadius = CornerRadius(cell * 0.04f)
        )
        // Subtle step slab outline & edge bevel
        drawLine(
            color = p.outline.copy(alpha = 0.72f),
            start = Offset(cx - sw * 0.5f, sy + eachH * 0.96f),
            end = Offset(cx + sw * 0.5f, sy + eachH * 0.96f),
            strokeWidth = strokeW * 0.62f,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            color = p.outline.copy(alpha = 0.78f),
            topLeft = Offset(cx - sw * 0.5f, sy),
            size = Size(sw, eachH),
            cornerRadius = CornerRadius(cell * 0.05f),
            style = Stroke(width = strokeW * 0.55f)
        )
    }

    // Mine rails extend smoothly down the staircase on Abandoned Mine dungeons
    if (dType == DungeonType.ABANDONED_MINE) {
        drawLine(Color(0xFFBAC4D0), Offset(cx - cell * 0.28f, stairStartY + cell * 0.05f), Offset(cx - cell * 0.28f, stairStartY + stepTotalH + cell * 0.14f), cell * 0.08f, StrokeCap.Round)
        drawLine(Color(0xFFBAC4D0), Offset(cx + cell * 0.28f, stairStartY + cell * 0.05f), Offset(cx + cell * 0.28f, stairStartY + stepTotalH + cell * 0.14f), cell * 0.08f, StrokeCap.Round)
    }

    // 8. Twin biome-themed guardian pillars/sculptures flanking left & right of the stairs
    val guardY = stairStartY + stepTotalH * 0.90f
    drawBiomeDungeonGuardian(biome, p, cx - cell * 1.84f, guardY, cell, time, isRight = false)
    drawBiomeDungeonGuardian(biome, p, cx + cell * 1.84f, guardY, cell, time, isRight = true)

    // 9. Gentle drifting biome motes across the monumental entrance
    drawDungeonAmbientMotes(biome, p.moteColor, cx, cy, cell, time, node.gx * 17 + node.gy * 31)
}

/**
 * Draws the overhanging monumental roof/canopy on the cutaway roof layer (after the snake),
 * mirroring how surface cabin roofs layer over the world and softly fade as the snake nears the doorway.
 */
fun DrawScope.drawMonumentalBiomeDungeonRoof(
    node: ResourceNode,
    biome: BiomeType,
    snakeHead: SnakePoint?,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float
) {
    val p = paletteForBiomeDungeon(biome)
    val pulse = 0.74f + 0.26f * sin(time * 2.4f + node.gx * 0.8f)
    val strokeW = (cell * 0.055f).coerceAtLeast(1.8f)
    val doorDist = if (snakeHead != null) {
        hypot(snakeHead.x - node.centerX(), snakeHead.y - (node.centerY() + 0.35f))
    } else 99f
    val roofAlpha = if (doorDist < 1.35f) {
        val t = ((doorDist - 0.35f) / 1.0f).coerceIn(0f, 1f)
        0.38f + 0.62f * t
    } else 1f
    drawMonumentalOverhangCanopy(biome, p, cx, cy, cell, strokeW, pulse, roofAlpha)
}

private fun DrawScope.drawWingButtressWalls(
    biome: BiomeType,
    p: BiomeDungeonPalette,
    cx: Float,
    cy: Float,
    cell: Float,
    strokeW: Float
) {
    val wingTop = cy - cell * 2.55f
    val wingBottom = cy - cell * 0.16f
    val wingSpan = cell * 4.82f

    // Left flaring wing wall
    val leftWing = Path().apply {
        moveTo(cx - cell * 1.72f, wingTop)
        lineTo(cx - wingSpan, wingTop + cell * 0.28f)
        lineTo(cx - wingSpan - cell * 0.16f, wingBottom - cell * 0.12f)
        lineTo(cx - cell * 1.72f, wingBottom)
        close()
    }
    drawPath(leftWing, p.wingWall)
    // Lower shaded band for volume
    drawLine(
        color = p.wingWallShade,
        start = Offset(cx - wingSpan + cell * 0.06f, wingBottom - cell * 0.34f),
        end = Offset(cx - cell * 1.76f, wingBottom - cell * 0.22f),
        strokeWidth = cell * 0.24f,
        cap = StrokeCap.Round
    )
    // Bright top lip highlight matching the sketch's pink wing borders
    drawLine(
        color = p.wingTrim,
        start = Offset(cx - wingSpan + cell * 0.12f, wingTop + cell * 0.42f),
        end = Offset(cx - cell * 1.82f, wingTop + cell * 0.16f),
        strokeWidth = cell * 0.12f,
        cap = StrokeCap.Round
    )
    drawPath(leftWing, p.outline, style = Stroke(width = strokeW * 0.90f, join = StrokeJoin.Round))

    // Right flaring wing wall
    val rightWing = Path().apply {
        moveTo(cx + cell * 1.72f, wingTop)
        lineTo(cx + wingSpan, wingTop + cell * 0.28f)
        lineTo(cx + wingSpan + cell * 0.16f, wingBottom - cell * 0.12f)
        lineTo(cx + cell * 1.72f, wingBottom)
        close()
    }
    drawPath(rightWing, p.wingWall)
    drawLine(
        color = p.wingWallShade,
        start = Offset(cx + cell * 1.76f, wingBottom - cell * 0.22f),
        end = Offset(cx + wingSpan - cell * 0.06f, wingBottom - cell * 0.34f),
        strokeWidth = cell * 0.24f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = p.wingTrim,
        start = Offset(cx + cell * 1.82f, wingTop + cell * 0.16f),
        end = Offset(cx + wingSpan - cell * 0.12f, wingTop + cell * 0.42f),
        strokeWidth = cell * 0.12f,
        cap = StrokeCap.Round
    )
    drawPath(rightWing, p.outline, style = Stroke(width = strokeW * 0.90f, join = StrokeJoin.Round))

    // Biome-specific vertical ribs / masonry lines on wing walls
    for (side in floatArrayOf(-1f, 1f)) {
        for (i in 0..2) {
            val rx = cx + side * cell * (2.45f + i * 0.78f)
            when (biome) {
                BiomeType.BAMBOO_GROVE -> {
                    drawLine(Color(0xFFC7DEC2).copy(alpha = 0.72f), Offset(rx - cell * 0.22f, cy - cell * 1.35f), Offset(rx + cell * 0.22f, cy - cell * 1.35f), cell * 0.09f)
                    drawLine(p.outline.copy(alpha = 0.42f), Offset(rx, wingTop + cell * 0.30f), Offset(rx, wingBottom - cell * 0.18f), cell * 0.05f)
                }
                BiomeType.HONEY_HIVE -> {
                    drawCircle(p.wingTrim.copy(alpha = 0.45f), cell * 0.20f, Offset(rx, cy - cell * 1.25f + (i % 2) * cell * 0.30f), style = Stroke(width = cell * 0.07f))
                }
                BiomeType.MUSHROOM_WASTES -> {
                    drawCircle(p.wingTrim.copy(alpha = 0.55f), cell * (0.16f - i * 0.025f), Offset(rx, cy - cell * (1.55f - i * 0.22f)))
                }
                else -> {
                    drawLine(
                        color = p.wingWallShade.copy(alpha = 0.55f),
                        start = Offset(rx, wingTop + cell * 0.40f),
                        end = Offset(rx, wingBottom - cell * 0.24f),
                        strokeWidth = strokeW * 0.55f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawFacadeSurfaceDetails(
    biome: BiomeType,
    p: BiomeDungeonPalette,
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    cell: Float
) {
    val lineCol = p.facadeShade.copy(alpha = 0.55f)
    when (biome) {
        BiomeType.DESERT, BiomeType.GREEN_PLAINS, BiomeType.DARK_WASTES -> {
            // Carved stone courses
            for (r in 1..3) {
                val yy = top + h * (r * 0.22f)
                drawLine(lineCol, Offset(left + cell * 0.28f, yy), Offset(left + w - cell * 0.28f, yy), cell * 0.04f)
            }
        }
        BiomeType.HONEY_HIVE -> {
            for (i in 0..3) {
                drawCircle(p.facadePillar.copy(alpha = 0.26f), cell * 0.16f, Offset(left + w * (0.28f + i * 0.15f), top + cell * (0.55f + (i % 2) * 0.26f)))
            }
        }
        BiomeType.MUSHROOM_WASTES -> {
            drawCircle(p.wingTrim.copy(alpha = 0.24f), cell * 0.18f, Offset(left + w * 0.30f, top + cell * 0.56f))
            drawCircle(p.wingTrim.copy(alpha = 0.20f), cell * 0.13f, Offset(left + w * 0.54f, top + cell * 0.72f))
        }
        else -> {
            drawLine(lineCol, Offset(left + cell * 0.32f, top + cell * 0.45f), Offset(left + w - cell * 0.32f, top + cell * 0.45f), cell * 0.05f)
        }
    }
}

private fun DrawScope.drawMonumentalOverhangCanopy(
    biome: BiomeType,
    p: BiomeDungeonPalette,
    cx: Float,
    cy: Float,
    cell: Float,
    strokeW: Float,
    pulse: Float,
    alpha: Float = 1f
) {
    val canopyTop = cy - cell * 4.92f
    val canopyBottom = cy - cell * 2.26f
    val halfW = cell * 4.92f

    val silhouette = when (biome) {
        BiomeType.MUSHROOM_WASTES -> Path().apply {
            // Massive overhanging spotted mushroom-cap cliff matching the user's wide dark-plum sketch
            moveTo(cx - halfW, canopyBottom + cell * 0.18f)
            quadraticTo(cx - halfW * 1.02f, canopyTop + cell * 0.72f, cx - halfW * 0.52f, canopyTop + cell * 0.16f)
            quadraticTo(cx, canopyTop - cell * 0.36f, cx + halfW * 0.52f, canopyTop + cell * 0.16f)
            quadraticTo(cx + halfW * 1.02f, canopyTop + cell * 0.72f, cx + halfW, canopyBottom + cell * 0.18f)
            quadraticTo(cx + halfW * 0.48f, canopyBottom - cell * 0.28f, cx, canopyBottom + cell * 0.06f)
            quadraticTo(cx - halfW * 0.48f, canopyBottom - cell * 0.28f, cx - halfW, canopyBottom + cell * 0.18f)
            close()
        }
        BiomeType.ICE_LANDS, BiomeType.CRYSTAL_CAVES, BiomeType.DARK_WASTES -> Path().apply {
            // Jagged crystalline / monolith cliff overhang
            moveTo(cx - halfW, canopyBottom + cell * 0.06f)
            lineTo(cx - halfW * 0.88f, canopyTop + cell * 1.00f)
            lineTo(cx - halfW * 0.54f, canopyTop + cell * 0.20f)
            lineTo(cx - halfW * 0.24f, canopyTop + cell * 0.62f)
            lineTo(cx, canopyTop - cell * 0.28f)
            lineTo(cx + halfW * 0.28f, canopyTop + cell * 0.54f)
            lineTo(cx + halfW * 0.58f, canopyTop + cell * 0.16f)
            lineTo(cx + halfW * 0.90f, canopyTop + cell * 0.96f)
            lineTo(cx + halfW, canopyBottom + cell * 0.06f)
            lineTo(cx + cell * 1.9f, canopyBottom - cell * 0.18f)
            lineTo(cx, canopyBottom + cell * 0.08f)
            lineTo(cx - cell * 1.9f, canopyBottom - cell * 0.18f)
            close()
        }
        BiomeType.DESERT, BiomeType.SULFUR_SPRINGS -> Path().apply {
            // Monumental stepped sandstone mesa / travertine ziggurat cliff
            moveTo(cx - halfW, canopyBottom + cell * 0.04f)
            lineTo(cx - halfW * 0.92f, canopyTop + cell * 1.24f)
            lineTo(cx - halfW * 0.68f, canopyTop + cell * 1.24f)
            lineTo(cx - halfW * 0.60f, canopyTop + cell * 0.54f)
            lineTo(cx - halfW * 0.34f, canopyTop + cell * 0.54f)
            lineTo(cx - halfW * 0.26f, canopyTop)
            lineTo(cx + halfW * 0.26f, canopyTop)
            lineTo(cx + halfW * 0.34f, canopyTop + cell * 0.54f)
            lineTo(cx + halfW * 0.60f, canopyTop + cell * 0.54f)
            lineTo(cx + halfW * 0.68f, canopyTop + cell * 1.24f)
            lineTo(cx + halfW * 0.92f, canopyTop + cell * 1.24f)
            lineTo(cx + halfW, canopyBottom + cell * 0.04f)
            close()
        }
        BiomeType.CHERRY_BLOSSOM, BiomeType.BAMBOO_GROVE -> Path().apply {
            // Sweeping upturned curved temple pagoda eaves
            moveTo(cx - halfW * 1.04f, canopyBottom - cell * 0.16f)
            quadraticTo(cx - halfW * 0.62f, canopyBottom - cell * 0.48f, cx - halfW * 0.36f, canopyTop + cell * 0.48f)
            quadraticTo(cx, canopyTop - cell * 0.22f, cx + halfW * 0.36f, canopyTop + cell * 0.48f)
            quadraticTo(cx + halfW * 0.62f, canopyBottom - cell * 0.48f, cx + halfW * 1.04f, canopyBottom - cell * 0.16f)
            quadraticTo(cx, canopyBottom + cell * 0.26f, cx - halfW * 1.04f, canopyBottom - cell * 0.16f)
            close()
        }
        else -> Path().apply {
            // Lush scalloped cliff / dome overhang with organic billow lobes
            moveTo(cx - halfW, canopyBottom + cell * 0.12f)
            quadraticTo(cx - halfW * 0.98f, canopyTop + cell * 0.86f, cx - halfW * 0.55f, canopyTop + cell * 0.26f)
            quadraticTo(cx - halfW * 0.22f, canopyTop - cell * 0.18f, cx, canopyTop - cell * 0.12f)
            quadraticTo(cx + halfW * 0.26f, canopyTop - cell * 0.24f, cx + halfW * 0.58f, canopyTop + cell * 0.26f)
            quadraticTo(cx + halfW * 0.98f, canopyTop + cell * 0.86f, cx + halfW, canopyBottom + cell * 0.12f)
            quadraticTo(cx + halfW * 0.5f, canopyBottom - cell * 0.24f, cx, canopyBottom + cell * 0.08f)
            quadraticTo(cx - halfW * 0.5f, canopyBottom - cell * 0.24f, cx - halfW, canopyBottom + cell * 0.12f)
            close()
        }
    }

    drawPath(
        path = silhouette,
        brush = Brush.verticalGradient(
            colors = listOf(
                p.canopyHighlight.copy(alpha = alpha),
                p.canopyMid.copy(alpha = alpha),
                p.canopyDark.copy(alpha = alpha)
            ),
            startY = canopyTop,
            endY = canopyBottom + cell * 0.15f
        )
    )

    // Biome canopy signature details
    when (biome) {
        BiomeType.MUSHROOM_WASTES -> {
            drawCircle(Color(0xFFFFD8F0).copy(alpha = 0.80f * alpha), cell * 0.42f, Offset(cx - cell * 2.1f, canopyTop + cell * 1.15f))
            drawCircle(Color(0xFFFFE6F5).copy(alpha = 0.72f * alpha), cell * 0.30f, Offset(cx + cell * 2.4f, canopyTop + cell * 1.28f))
            drawCircle(Color.White.copy(alpha = 0.78f * alpha), cell * 0.34f, Offset(cx - cell * 0.15f, canopyTop + cell * 0.62f))
            drawCircle(Color(0xFFFFD8F0).copy(alpha = 0.62f * alpha), cell * 0.24f, Offset(cx + cell * 1.1f, canopyTop + cell * 1.02f))
            drawCircle(Color(0xFFFFD8F0).copy(alpha = 0.58f * alpha), cell * 0.22f, Offset(cx - cell * 3.4f, canopyTop + cell * 1.75f))
        }
        BiomeType.GREEN_PLAINS -> {
            // Layered leafy turf mounds, mossy stone arch keystone & drooping vines
            for (i in -3..3) {
                val tx = cx + i * cell * 1.20f
                val ty = canopyTop + cell * (0.95f + (abs(i) % 2) * 0.35f)
                drawCircle(p.canopyHighlight.copy(alpha = 0.62f * alpha), cell * (0.42f - abs(i) * 0.03f), Offset(tx, ty))
            }
            for (vx in floatArrayOf(-3.4f, -2.2f, 2.1f, 3.5f)) {
                val len = cell * (0.36f + (abs(vx.toInt()) % 2) * 0.22f)
                drawLine(Color(0xFF4F9E5D).copy(alpha = 0.85f * alpha), Offset(cx + vx * cell, canopyBottom - cell * 0.16f), Offset(cx + vx * cell, canopyBottom + len), cell * 0.11f, StrokeCap.Round)
                drawCircle(Color(0xFF83D487).copy(alpha = 0.90f * alpha), cell * 0.08f, Offset(cx + vx * cell, canopyBottom + len + cell * 0.04f))
            }
            // Carved stone keystone crest right above the doorway
            drawRoundRect(Color(0xFF9FB09E).copy(alpha = alpha), Offset(cx - cell * 0.52f, canopyBottom - cell * 0.56f), Size(cell * 1.04f, cell * 0.62f), CornerRadius(cell * 0.14f))
            drawRoundRect(p.outline.copy(alpha = alpha), Offset(cx - cell * 0.52f, canopyBottom - cell * 0.56f), Size(cell * 1.04f, cell * 0.62f), CornerRadius(cell * 0.14f), style = Stroke(width = strokeW * 0.7f))
            drawCircle(p.portholeGlow.copy(alpha = 0.72f * pulse * alpha), cell * 0.13f, Offset(cx, canopyBottom - cell * 0.25f))
        }
        BiomeType.FIRE_LANDS -> {
            // Glowing magma fissures running through the volcanic ridge
            val crack = Path().apply {
                moveTo(cx - cell * 2.4f, canopyBottom - cell * 0.45f)
                lineTo(cx - cell * 1.4f, canopyTop + cell * 1.20f)
                lineTo(cx - cell * 0.2f, canopyTop + cell * 1.55f)
                lineTo(cx + cell * 1.2f, canopyTop + cell * 0.92f)
                lineTo(cx + cell * 2.6f, canopyBottom - cell * 0.52f)
            }
            drawPath(crack, Color(0xFFFF6D24).copy(alpha = 0.78f * pulse * alpha), style = Stroke(width = cell * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(crack, Color(0xFFFFE07D).copy(alpha = 0.65f * pulse * alpha), style = Stroke(width = cell * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        BiomeType.TOXIC_SWAMPS -> {
            // Dripping neon-lime ooze stalactites hanging from overhang lip
            for (i in -3..3) {
                val dx = cx + i * cell * 1.12f
                val dropLen = cell * (0.28f + (abs(i) % 2) * 0.22f)
                drawLine(Color(0xFF9DE344).copy(alpha = 0.85f * pulse * alpha), Offset(dx, canopyBottom - cell * 0.18f), Offset(dx, canopyBottom + dropLen), cell * 0.12f, StrokeCap.Round)
                drawCircle(Color(0xFFD6FF7D).copy(alpha = 0.88f * pulse * alpha), cell * 0.07f, Offset(dx, canopyBottom + dropLen + cell * 0.08f))
            }
        }
        BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> {
            // Glowing ice/crystal crest prism highlight
            drawLine(p.portholeCore.copy(alpha = 0.65f * pulse * alpha), Offset(cx - cell * 1.8f, canopyTop + cell * 1.1f), Offset(cx, canopyTop + cell * 0.15f), cell * 0.09f, StrokeCap.Round)
            drawLine(p.portholeCore.copy(alpha = 0.50f * pulse * alpha), Offset(cx + cell * 1.9f, canopyTop + cell * 1.05f), Offset(cx, canopyTop + cell * 0.15f), cell * 0.07f, StrokeCap.Round)
        }
        BiomeType.HONEY_HIVE -> {
            // Golden honey drips along overhang
            for (i in -3..3) {
                val hx = cx + i * cell * 1.08f
                drawCircle(Color(0xFFFFDE66).copy(alpha = alpha), cell * 0.22f, Offset(hx, canopyTop + cell * 1.25f + (abs(i) % 2) * cell * 0.24f), style = Stroke(width = cell * 0.07f))
                drawLine(Color(0xFFFFC133).copy(alpha = alpha), Offset(hx, canopyBottom - cell * 0.10f), Offset(hx, canopyBottom + cell * (0.18f + (abs(i) % 2) * 0.16f)), cell * 0.11f, StrokeCap.Round)
            }
        }
        BiomeType.CHERRY_BLOSSOM -> {
            // Soft pink blossom clouds resting on the dark pagoda eaves
            for (i in -3..3) {
                drawCircle(Color(0xFFFFCFE4).copy(alpha = 0.86f * alpha), cell * (0.34f + (abs(i) % 2) * 0.08f), Offset(cx + i * cell * 1.15f, canopyTop + cell * 1.45f - (if (i == 0) cell * 0.5f else 0f)))
            }
        }
        else -> {
            drawLine(
                color = p.canopyHighlight.copy(alpha = 0.42f * alpha),
                start = Offset(cx - cell * 3.1f, canopyTop + cell * 0.88f),
                end = Offset(cx + cell * 2.8f, canopyTop + cell * 0.68f),
                strokeWidth = cell * 0.16f,
                cap = StrokeCap.Round
            )
        }
    }

    // Bold outer silhouette stroke unifying the massive overhanging landmark
    drawPath(silhouette, p.outline.copy(alpha = alpha), style = Stroke(width = strokeW * 1.12f, join = StrokeJoin.Round))
}

private fun DrawScope.drawAnimatedDungeonDoorMechanism(
    dType: DungeonType,
    accent: Color,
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
    when (dType) {
        DungeonType.ANCIENT_RUINS -> {
            val slideX = doorW * 0.90f * smoothOpen
            val slabLeft = doorLeft + slideX
            drawRoundRect(Color(0xFF6A6559), Offset(slabLeft, doorTop), Size(doorW, doorH), CornerRadius(cell * 0.12f))
            drawRoundRect(Color(0xFF9C9178), Offset(slabLeft + cell * 0.09f, doorTop + cell * 0.09f), Size(doorW - cell * 0.18f, doorH - cell * 0.18f), CornerRadius(cell * 0.09f), style = Stroke(width = cell * 0.055f))
            drawCircle(accent.copy(alpha = 0.72f * pulse), cell * 0.22f, Offset(slabLeft + doorW * 0.5f, doorTop + doorH * 0.5f), style = Stroke(width = cell * 0.055f))
            if (open in 0.03f..0.97f) {
                val dustAlpha = sin(open * PI.toFloat()).coerceIn(0f, 1f) * 0.72f
                for (di in 0..3) {
                    val dx = doorLeft + cell * (0.18f + di * 0.36f) + sin(time * 9f + di) * cell * 0.07f
                    val dy = doorTop + doorH - cell * (0.04f + abs(sin(time * 6f + di)) * 0.16f)
                    drawCircle(Color(0xFFD9CDBA).copy(alpha = dustAlpha), cell * (0.15f + (di % 2) * 0.07f), Offset(dx, dy))
                }
            }
        }
        DungeonType.ABANDONED_MINE -> {
            val leafW = doorW * 0.5f
            val shift = leafW * 0.88f * smoothOpen
            drawRoundRect(Color(0xFF7D5333), Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.08f))
            drawRoundRect(Color(0xFF7D5333), Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.08f))
            drawRect(Color(0xFF3E444F), Offset(doorLeft - shift, doorTop + doorH * 0.28f), Size(leafW, cell * 0.09f))
            drawRect(Color(0xFF3E444F), Offset(doorLeft - shift, doorTop + doorH * 0.68f), Size(leafW, cell * 0.09f))
            drawRect(Color(0xFF3E444F), Offset(doorLeft + leafW + shift, doorTop + doorH * 0.28f), Size(leafW, cell * 0.09f))
            drawRect(Color(0xFF3E444F), Offset(doorLeft + leafW + shift, doorTop + doorH * 0.68f), Size(leafW, cell * 0.09f))
            drawCircle(Color(0xFFFFD54F), cell * 0.055f, Offset(doorLeft + leafW - shift - cell * 0.12f, doorTop + doorH * 0.5f))
            drawCircle(Color(0xFFFFD54F), cell * 0.055f, Offset(doorLeft + leafW + shift + cell * 0.12f, doorTop + doorH * 0.5f))
        }
        DungeonType.MUSHROOM_DUNGEON -> {
            val strands = 6
            for (si in 0 until strands) {
                val baseT = (si + 0.5f) / strands.toFloat()
                val side = if (baseT < 0.5f) -1f else 1f
                val sway = sin(time * 2.8f + si) * cell * 0.045f
                val vx = doorLeft + doorW * baseT + side * doorW * 0.42f * smoothOpen + sway
                drawLine(
                    color = if (si % 2 == 0) Color(0xFF9C4786) else Color(0xFFDF7AD1),
                    start = Offset(vx, doorTop),
                    end = Offset(vx, doorTop + doorH * (0.94f - smoothOpen * 0.18f)),
                    strokeWidth = cell * 0.17f,
                    cap = StrokeCap.Round
                )
                drawCircle(accent.copy(alpha = 0.85f * pulse), cell * 0.065f, Offset(vx, doorTop + doorH * 0.62f))
            }
        }
        DungeonType.CRYSTAL_LABYRINTH -> {
            val leafW = doorW * 0.5f
            val shift = leafW * 0.90f * smoothOpen
            val cCol = Color(0xFF47CBE8).copy(alpha = 0.86f)
            drawRoundRect(cCol, Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.10f))
            drawRoundRect(cCol, Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.10f))
            drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(doorLeft - shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.10f), style = Stroke(width = cell * 0.045f))
            drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(doorLeft + leafW + shift, doorTop), Size(leafW, doorH), CornerRadius(cell * 0.10f), style = Stroke(width = cell * 0.045f))
        }
        DungeonType.FIRE_CATACOMBS -> {
            val liftY = doorH * 0.86f * smoothOpen
            val visibleBottom = (doorTop + doorH - liftY).coerceAtLeast(doorTop + cell * 0.16f)
            val barCol = Color(0xFF282B34)
            for (bi in 0..3) {
                val bx = doorLeft + cell * (0.20f + bi * 0.42f)
                drawLine(barCol, Offset(bx, doorTop), Offset(bx, visibleBottom), cell * 0.095f, StrokeCap.Round)
            }
            if (visibleBottom > doorTop + cell * 0.28f) {
                drawLine(Color(0xFFFF7A33).copy(alpha = 0.85f * pulse), Offset(doorLeft, visibleBottom - cell * 0.22f), Offset(doorLeft + doorW, visibleBottom - cell * 0.22f), cell * 0.085f)
            }
            drawLine(barCol, Offset(doorLeft, visibleBottom - cell * 0.05f), Offset(doorLeft + doorW, visibleBottom - cell * 0.05f), cell * 0.095f)
        }
    }
}

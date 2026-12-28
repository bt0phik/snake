package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.GridPos
import com.example.world.ClassicEntranceStyle
import com.example.world.ClassicInteriorPropKind
import com.example.world.ClassicRoofStyle
import com.example.world.ClassicStructureLayout
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Matches the bold rounded ink outline used on trees in WorldCanvas.kt
private val TREE_OUTLINE_COLOR = Color(0xA60F1419)

private fun treeOutlineStroke(cell: Float, scale: Float = 1f): Stroke = Stroke(
    width = (cell * 0.048f * scale).coerceAtLeast(1.2f),
    join = StrokeJoin.Round,
    cap = StrokeCap.Round
)

private fun blendCol(a: Color, b: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * c,
        green = a.green + (b.green - a.green) * c,
        blue = a.blue + (b.blue - a.blue) * c,
        alpha = a.alpha + (b.alpha - a.alpha) * c
    )
}

/**
 * Shared reusable thematic exterior steps / porch marker rendered outside any doorway
 * so both Classic structures and Survival cabins immediately telegraph where to enter.
 */
fun DrawScope.drawThematicEntranceSteps(
    tileLeft: Float,
    tileTop: Float,
    cell: Float,
    doorSide: Int, // 0=North, 1=East, 2=South, 3=West
    baseColor: Color,
    accentColor: Color,
    time: Float,
    drawGuideChevron: Boolean = true,
    isLanternSideLeft: Boolean = false,
    isLanternSideRight: Boolean = false
) {
    val stepDark = blendCol(baseColor, Color.Black, 0.34f)
    val stepLight = blendCol(baseColor, Color.White, 0.20f)
    val pulse = 0.65f + 0.35f * sin(time * 3.0f)
    val outlineStroke = treeOutlineStroke(cell, 0.85f)

    // Subtle ground contact shadow beneath steps
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.20f),
        topLeft = Offset(tileLeft + cell * 0.05f, tileTop + cell * 0.08f),
        size = Size(cell * 0.90f, cell * 0.88f),
        cornerRadius = CornerRadius(cell * 0.14f)
    )

    val isHorizontalDoor = doorSide == 0 || doorSide == 2
    val numSteps = 3
    for (i in 0 until numSteps) {
        val t = i.toFloat() / numSteps
        val col = blendCol(stepLight, baseColor, t * 0.65f)
        if (isHorizontalDoor) {
            val stepH = cell * 0.27f
            val y = if (doorSide == 2) {
                tileTop + cell * 0.04f + i * cell * 0.29f
            } else {
                tileTop + cell * 0.68f - i * cell * 0.29f
            }
            val padX = cell * (0.06f + i * 0.03f)
            drawRoundRect(
                color = col,
                topLeft = Offset(tileLeft + padX, y),
                size = Size(cell - padX * 2f, stepH),
                cornerRadius = CornerRadius(cell * 0.07f)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(tileLeft + padX + cell * 0.05f, y + cell * 0.04f),
                end = Offset(tileLeft + cell - padX - cell * 0.05f, y + cell * 0.04f),
                strokeWidth = (cell * 0.032f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = if (baseColor.alpha > 0.2f) TREE_OUTLINE_COLOR else stepDark.copy(alpha = 0.65f),
                topLeft = Offset(tileLeft + padX, y),
                size = Size(cell - padX * 2f, stepH),
                cornerRadius = CornerRadius(cell * 0.07f),
                style = outlineStroke
            )
        } else {
            val stepW = cell * 0.27f
            val x = if (doorSide == 1) {
                tileLeft + cell * 0.04f + i * cell * 0.29f
            } else {
                tileLeft + cell * 0.68f - i * cell * 0.29f
            }
            val padY = cell * (0.06f + i * 0.03f)
            drawRoundRect(
                color = col,
                topLeft = Offset(x, tileTop + padY),
                size = Size(stepW, cell - padY * 2f),
                cornerRadius = CornerRadius(cell * 0.07f)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(x + cell * 0.04f, tileTop + padY + cell * 0.05f),
                end = Offset(x + cell * 0.04f, tileTop + cell - padY - cell * 0.05f),
                strokeWidth = (cell * 0.032f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = if (baseColor.alpha > 0.2f) TREE_OUTLINE_COLOR else stepDark.copy(alpha = 0.65f),
                topLeft = Offset(x, tileTop + padY),
                size = Size(stepW, cell - padY * 2f),
                cornerRadius = CornerRadius(cell * 0.07f),
                style = outlineStroke
            )
        }
    }

    // Subtle pulsing directional chevron pointing toward the doorway
    if (drawGuideChevron) {
        val cx = tileLeft + cell * 0.5f
        val cy = tileTop + cell * 0.5f
        val dirX = when (doorSide) {
            1 -> -1f
            3 -> 1f
            else -> 0f
        }
        val dirY = when (doorSide) {
            0 -> 1f
            2 -> -1f
            else -> 0f
        }
        val perpX = -dirY
        val perpY = dirX
        val shift = sin(time * 3.4f) * cell * 0.04f
        val tip = Offset(cx + dirX * (cell * 0.16f + shift), cy + dirY * (cell * 0.16f + shift))
        val back = Offset(cx - dirX * (cell * 0.06f - shift), cy - dirY * (cell * 0.06f - shift))
        val chev = Path().apply {
            moveTo(back.x + perpX * cell * 0.17f, back.y + perpY * cell * 0.17f)
            lineTo(tip.x, tip.y)
            lineTo(back.x - perpX * cell * 0.17f, back.y - perpY * cell * 0.17f)
        }
        drawPath(
            path = chev,
            color = accentColor.copy(alpha = 0.85f * pulse),
            style = Stroke(width = (cell * 0.06f).coerceAtLeast(1.6f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // Warm welcome post-lanterns flanking the outer step edges
    if (isLanternSideLeft || isLanternSideRight) {
        val lanternOffsets = buildList {
            if (isLanternSideLeft) {
                when (doorSide) {
                    2 -> add(Offset(tileLeft + cell * 0.08f, tileTop + cell * 0.18f))
                    0 -> add(Offset(tileLeft + cell * 0.08f, tileTop + cell * 0.82f))
                    1 -> add(Offset(tileLeft + cell * 0.18f, tileTop + cell * 0.08f))
                    else -> add(Offset(tileLeft + cell * 0.82f, tileTop + cell * 0.08f))
                }
            }
            if (isLanternSideRight) {
                when (doorSide) {
                    2 -> add(Offset(tileLeft + cell * 0.92f, tileTop + cell * 0.18f))
                    0 -> add(Offset(tileLeft + cell * 0.92f, tileTop + cell * 0.82f))
                    1 -> add(Offset(tileLeft + cell * 0.18f, tileTop + cell * 0.92f))
                    else -> add(Offset(tileLeft + cell * 0.82f, tileTop + cell * 0.92f))
                }
            }
        }
        for (lp in lanternOffsets) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.52f * pulse), Color.Transparent),
                    center = lp,
                    radius = cell * 0.44f
                ),
                radius = cell * 0.44f,
                center = lp
            )
            drawCircle(stepDark, cell * 0.11f, lp)
            drawCircle(TREE_OUTLINE_COLOR, cell * 0.11f, lp, style = treeOutlineStroke(cell, 0.7f))
            drawCircle(accentColor.copy(alpha = 0.95f), cell * 0.068f, lp)
        }
    }
}

private fun stepColorsFor(style: ClassicEntranceStyle, fallbackAccent: Color): Pair<Color, Color> = when (style) {
    ClassicEntranceStyle.WOOD_STEPS -> Color(0xFFA87848) to Color(0xFFFFE599)
    ClassicEntranceStyle.STONE_STEPS -> Color(0xFF9AA3AD) to fallbackAccent
    ClassicEntranceStyle.TORII_STEPS -> Color(0xFFC9443A) to Color(0xFFFFDF8A)
    ClassicEntranceStyle.SANDSTONE_STEPS -> Color(0xFFD9B882) to Color(0xFFFFE68F)
    ClassicEntranceStyle.ICE_STEPS -> Color(0xFF9EDAF5) to Color(0xFFE6FAFF)
    ClassicEntranceStyle.IRON_GRATE_STEPS -> Color(0xFF565E69) to Color(0xFFFF9640)
    ClassicEntranceStyle.MOSSY_BOARDWALK -> Color(0xFF6B7349) to Color(0xFFB6FF6E)
    ClassicEntranceStyle.CORAL_SHELL_STEPS -> Color(0xFFE8A6B8) to Color(0xFFFFECF1)
    ClassicEntranceStyle.HONEY_TILE_STEPS -> Color(0xFFE6AA35) to Color(0xFFFFF2A6)
    ClassicEntranceStyle.CRYSTAL_SLAB_STEPS -> Color(0xFF4FB8D9) to Color(0xFFC4FCFF)
    ClassicEntranceStyle.CLOUD_MARBLE_STEPS -> Color(0xFFE3EDF5) to Color(0xFFFFEFA8)
    ClassicEntranceStyle.TERRACOTTA_STEPS -> Color(0xFFC97B5C) to Color(0xFFF0D4FF)
    ClassicEntranceStyle.BAMBOO_STEPPING_STONES -> Color(0xFF8C9E82) to Color(0xFFFFE28A)
    ClassicEntranceStyle.MINERAL_BATH_STEPS -> Color(0xFFD6C79C) to Color(0xFF9EFFF9)
}

fun DrawScope.drawClassicStructureExteriorSteps(
    s: ClassicStructureLayout,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float,
    time: Float
) {
    val (stepBase, stepAccent) = stepColorsFor(s.entranceStyle, Color(s.accentColorArgb))
    val stoneOutline = treeOutlineStroke(cell, 0.85f)

    // 1-tile main entrance staircase + flanking warm welcome lanterns
    s.stepPositions.forEachIndexed { idx, sp ->
        val left = halfW + (sp.x - camX) * cell - cell * 0.5f
        val top = halfH + (sp.y - camY) * cell - cell * 0.5f
        if (s.entranceStyle == ClassicEntranceStyle.BAMBOO_STEPPING_STONES) {
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(left + cell * 0.10f, top + cell * 0.14f), Size(cell * 0.80f, cell * 0.36f))
            drawOval(Color(0xFF8C9986), Offset(left + cell * 0.10f, top + cell * 0.10f), Size(cell * 0.80f, cell * 0.34f))
            drawOval(TREE_OUTLINE_COLOR, Offset(left + cell * 0.10f, top + cell * 0.10f), Size(cell * 0.80f, cell * 0.34f), style = stoneOutline)
            drawOval(Color(0xFFB4BFAD), Offset(left + cell * 0.18f, top + cell * 0.14f), Size(cell * 0.64f, cell * 0.22f))
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(left + cell * 0.16f, top + cell * 0.54f), Size(cell * 0.68f, cell * 0.32f))
            drawOval(Color(0xFF7B8A75), Offset(left + cell * 0.16f, top + cell * 0.50f), Size(cell * 0.68f, cell * 0.30f))
            drawOval(TREE_OUTLINE_COLOR, Offset(left + cell * 0.16f, top + cell * 0.50f), Size(cell * 0.68f, cell * 0.30f), style = stoneOutline)
            drawOval(Color(0xFFA7B59F), Offset(left + cell * 0.24f, top + cell * 0.54f), Size(cell * 0.52f, cell * 0.18f))
            drawThematicEntranceSteps(
                tileLeft = left,
                tileTop = top,
                cell = cell,
                doorSide = s.doorSide,
                baseColor = stepBase.copy(alpha = 0.01f),
                accentColor = stepAccent,
                time = time,
                drawGuideChevron = true,
                isLanternSideLeft = idx == 0,
                isLanternSideRight = idx == s.stepPositions.lastIndex
            )
        } else {
            drawThematicEntranceSteps(
                tileLeft = left,
                tileTop = top,
                cell = cell,
                doorSide = s.doorSide,
                baseColor = stepBase,
                accentColor = stepAccent,
                time = time,
                drawGuideChevron = true,
                isLanternSideLeft = idx == 0,
                isLanternSideRight = idx == s.stepPositions.lastIndex
            )
        }
    }

    // Opposite-side 1-tile back exit stepping mat
    s.backStepPos?.let { bsp ->
        val left = halfW + (bsp.x - camX) * cell - cell * 0.5f
        val top = halfH + (bsp.y - camY) * cell - cell * 0.5f
        val oppSide = (s.doorSide + 2) % 4
        drawThematicEntranceSteps(
            tileLeft = left,
            tileTop = top,
            cell = cell,
            doorSide = oppSide,
            baseColor = blendCol(stepBase, Color.Black, 0.10f),
            accentColor = stepAccent.copy(alpha = 0.80f),
            time = time,
            drawGuideChevron = true
        )
    }
}

fun DrawScope.drawClassicStructureInterior(
    s: ClassicStructureLayout,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float,
    time: Float
) {
    val floorCol = Color(s.floorColorArgb)
    val wallCol = Color(s.wallColorArgb)
    val accentCol = Color(s.accentColorArgb)
    val rugCol = Color(s.rugColorArgb)
    val plankShade = Color.Black.copy(alpha = 0.14f)
    val plankLight = Color.White.copy(alpha = 0.08f)
    val outlineStroke = treeOutlineStroke(cell)
    val propOutline = treeOutlineStroke(cell, 0.90f)

    // 1. Interior floors + doorway welcome thresholds
    for (p in s.floorPositions) {
        val left = halfW + (p.x - camX) * cell - cell * 0.5f
        val top = halfH + (p.y - camY) * cell - cell * 0.5f
        val altTint = if (((p.x + p.y) and 1) == 0) floorCol else blendCol(floorCol, Color.Black, 0.08f)
        drawRect(altTint, Offset(left - 1.5f, top - 1.5f), Size(cell + 3.0f, cell + 3.0f))
        drawLine(plankShade, Offset(left - 1.5f, top + cell * 0.34f), Offset(left + cell + 1.5f, top + cell * 0.34f), cell * 0.032f)
        drawLine(plankShade, Offset(left - 1.5f, top + cell * 0.70f), Offset(left + cell + 1.5f, top + cell * 0.70f), cell * 0.032f)
        drawLine(plankLight, Offset(left - 1.5f, top + cell * 0.37f), Offset(left + cell + 1.5f, top + cell * 0.37f), cell * 0.02f)

        if (p in s.entrancePositions || (s.backDoorPos != null && p == s.backDoorPos)) {
            val isMain = p in s.entrancePositions
            val pulse = 0.68f + 0.32f * sin(time * 3.0f + s.anchorGx)
            drawRoundRect(
                color = accentCol.copy(alpha = (if (isMain) 0.38f else 0.24f) * pulse),
                topLeft = Offset(left + cell * 0.09f, top + cell * 0.09f),
                size = Size(cell * 0.82f, cell * 0.82f),
                cornerRadius = CornerRadius(cell * 0.16f)
            )
            drawRoundRect(
                color = TREE_OUTLINE_COLOR,
                topLeft = Offset(left + cell * 0.09f, top + cell * 0.09f),
                size = Size(cell * 0.82f, cell * 0.82f),
                cornerRadius = CornerRadius(cell * 0.16f),
                style = treeOutlineStroke(cell, 0.75f)
            )
        }
    }

    // 2. Interior props: walkable carpets first, then outlined solid furniture along sides/corners
    for ((pos, kind) in s.props) {
        if (kind.isSolid) continue
        val cx = halfW + (pos.x - camX) * cell
        val cy = halfH + (pos.y - camY) * cell
        when (kind) {
            ClassicInteriorPropKind.RUG -> {
                drawRoundRect(rugCol.copy(alpha = 0.88f), Offset(cx - cell * 0.44f, cy - cell * 0.38f), Size(cell * 0.88f, cell * 0.76f), CornerRadius(cell * 0.10f))
                drawRoundRect(accentCol.copy(alpha = 0.68f), Offset(cx - cell * 0.36f, cy - cell * 0.30f), Size(cell * 0.72f, cell * 0.60f), CornerRadius(cell * 0.08f), style = Stroke(width = cell * 0.04f))
            }
            ClassicInteriorPropKind.TATAMI -> {
                drawRoundRect(Color(0xFFCBB678), Offset(cx - cell * 0.46f, cy - cell * 0.42f), Size(cell * 0.92f, cell * 0.84f), CornerRadius(cell * 0.06f))
                drawRoundRect(Color(0xFF2F5E3F), Offset(cx - cell * 0.46f, cy - cell * 0.42f), Size(cell * 0.92f, cell * 0.84f), CornerRadius(cell * 0.06f), style = Stroke(width = cell * 0.07f))
                drawLine(Color(0xFF9E8A54), Offset(cx - cell * 0.34f, cy), Offset(cx + cell * 0.34f, cy), cell * 0.025f)
            }
            else -> Unit
        }
    }

    for ((pos, kind) in s.props) {
        if (!kind.isSolid) continue
        val cx = halfW + (pos.x - camX) * cell
        val cy = halfH + (pos.y - camY) * cell
        // Ground contact shadow matching trees
        drawOval(
            color = Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(cx - cell * 0.34f, cy + cell * 0.16f),
            size = Size(cell * 0.68f, cell * 0.22f)
        )
        when (kind) {
            ClassicInteriorPropKind.TABLE -> {
                drawRoundRect(blendCol(wallCol, Color(0xFF6B4226), 0.55f), Offset(cx - cell * 0.34f, cy - cell * 0.24f), Size(cell * 0.68f, cell * 0.48f), CornerRadius(cell * 0.10f))
                drawRoundRect(TREE_OUTLINE_COLOR, Offset(cx - cell * 0.34f, cy - cell * 0.24f), Size(cell * 0.68f, cell * 0.48f), CornerRadius(cell * 0.10f), style = propOutline)
                drawCircle(Color(0xFFFFF0C9), cell * 0.10f, Offset(cx - cell * 0.10f, cy - cell * 0.02f))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.10f, Offset(cx - cell * 0.10f, cy - cell * 0.02f), style = treeOutlineStroke(cell, 0.55f))
                drawCircle(accentCol, cell * 0.06f, Offset(cx + cell * 0.14f, cy + cell * 0.04f))
            }
            ClassicInteriorPropKind.BED -> {
                drawRoundRect(Color(0xFF6E472D), Offset(cx - cell * 0.34f, cy - cell * 0.38f), Size(cell * 0.68f, cell * 0.76f), CornerRadius(cell * 0.12f))
                drawRoundRect(rugCol, Offset(cx - cell * 0.28f, cy - cell * 0.18f), Size(cell * 0.56f, cell * 0.50f), CornerRadius(cell * 0.10f))
                drawRoundRect(Color(0xFFFFF6E8), Offset(cx - cell * 0.22f, cy - cell * 0.32f), Size(cell * 0.44f, cell * 0.18f), CornerRadius(cell * 0.07f))
                drawRoundRect(TREE_OUTLINE_COLOR, Offset(cx - cell * 0.34f, cy - cell * 0.38f), Size(cell * 0.68f, cell * 0.76f), CornerRadius(cell * 0.12f), style = propOutline)
            }
            ClassicInteriorPropKind.BOOKSHELF -> {
                drawRoundRect(Color(0xFF5C3A21), Offset(cx - cell * 0.38f, cy - cell * 0.26f), Size(cell * 0.76f, cell * 0.52f), CornerRadius(cell * 0.08f))
                drawRoundRect(Color(0xFFE06D53), Offset(cx - cell * 0.28f, cy - cell * 0.13f), Size(cell * 0.12f, cell * 0.26f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFF56AEE0), Offset(cx - cell * 0.10f, cy - cell * 0.13f), Size(cell * 0.12f, cell * 0.26f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFF72C978), Offset(cx + cell * 0.08f, cy - cell * 0.13f), Size(cell * 0.12f, cell * 0.26f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFFF2C94C), Offset(cx + cell * 0.22f, cy - cell * 0.13f), Size(cell * 0.09f, cell * 0.26f), CornerRadius(cell * 0.03f))
                drawRoundRect(TREE_OUTLINE_COLOR, Offset(cx - cell * 0.38f, cy - cell * 0.26f), Size(cell * 0.76f, cell * 0.52f), CornerRadius(cell * 0.08f), style = propOutline)
            }
            ClassicInteriorPropKind.LANTERN -> {
                val flicker = 0.82f + 0.18f * sin(time * 5.2f + pos.x)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accentCol.copy(alpha = 0.50f * flicker), Color.Transparent),
                        Offset(cx, cy),
                        cell * 1.10f
                    ),
                    radius = cell * 1.10f,
                    center = Offset(cx, cy)
                )
                drawCircle(Color(0xFF3E454F), cell * 0.18f, Offset(cx, cy))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.18f, Offset(cx, cy), style = propOutline)
                drawCircle(accentCol, cell * 0.105f * flicker, Offset(cx, cy))
            }
            ClassicInteriorPropKind.BRAZIER -> {
                val flicker = 0.78f + 0.22f * sin(time * 8.0f + pos.y)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFF9B3D).copy(alpha = 0.55f * flicker), Color.Transparent),
                        Offset(cx, cy),
                        cell * 1.15f
                    ),
                    radius = cell * 1.15f,
                    center = Offset(cx, cy)
                )
                drawCircle(Color(0xFF2B2E33), cell * 0.23f, Offset(cx, cy))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.23f, Offset(cx, cy), style = propOutline)
                drawCircle(Color(0xFFFF6D2E), cell * 0.14f * flicker, Offset(cx, cy))
                drawCircle(Color(0xFFFFE57F), cell * 0.075f * flicker, Offset(cx, cy))
            }
            ClassicInteriorPropKind.FOUNTAIN -> {
                val ripple = 0.72f + 0.28f * sin(time * 3.1f + pos.x)
                drawCircle(Color(0xFFD5DCE0), cell * 0.32f, Offset(cx, cy))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.32f, Offset(cx, cy), style = propOutline)
                drawCircle(Color(0xFF2BC2CC), cell * 0.24f, Offset(cx, cy))
                drawCircle(Color(0xFFA8FFF9).copy(alpha = 0.75f * ripple), cell * (0.08f + 0.04f * ripple), Offset(cx, cy))
            }
            ClassicInteriorPropKind.POT_PLANT -> {
                drawCircle(Color(0xFFB86942), cell * 0.20f, Offset(cx, cy + cell * 0.07f))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.20f, Offset(cx, cy + cell * 0.07f), style = propOutline)
                drawCircle(Color(0xFF3D9C5E), cell * 0.18f, Offset(cx - cell * 0.09f, cy - cell * 0.06f))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.18f, Offset(cx - cell * 0.09f, cy - cell * 0.06f), style = treeOutlineStroke(cell, 0.78f))
                drawCircle(Color(0xFF5DC77E), cell * 0.16f, Offset(cx + cell * 0.09f, cy - cell * 0.08f))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.16f, Offset(cx + cell * 0.09f, cy - cell * 0.08f), style = treeOutlineStroke(cell, 0.78f))
                drawCircle(accentCol, cell * 0.06f, Offset(cx, cy - cell * 0.12f))
            }
            ClassicInteriorPropKind.ANVIL -> {
                drawRoundRect(Color(0xFF363C47), Offset(cx - cell * 0.32f, cy - cell * 0.20f), Size(cell * 0.64f, cell * 0.40f), CornerRadius(cell * 0.09f))
                drawRoundRect(Color(0xFF7D889C), Offset(cx - cell * 0.23f, cy - cell * 0.11f), Size(cell * 0.46f, cell * 0.17f), CornerRadius(cell * 0.05f))
                drawRoundRect(TREE_OUTLINE_COLOR, Offset(cx - cell * 0.32f, cy - cell * 0.20f), Size(cell * 0.64f, cell * 0.40f), CornerRadius(cell * 0.09f), style = propOutline)
            }
            ClassicInteriorPropKind.ALTAR -> {
                drawRoundRect(Color(0xFF6B6E7D), Offset(cx - cell * 0.32f, cy - cell * 0.26f), Size(cell * 0.64f, cell * 0.52f), CornerRadius(cell * 0.10f))
                drawRoundRect(TREE_OUTLINE_COLOR, Offset(cx - cell * 0.32f, cy - cell * 0.26f), Size(cell * 0.64f, cell * 0.52f), CornerRadius(cell * 0.10f), style = propOutline)
                drawCircle(accentCol.copy(alpha = 0.90f), cell * 0.14f, Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.90f), cell * 0.06f, Offset(cx, cy))
            }
            ClassicInteriorPropKind.HONEY_JAR -> {
                drawCircle(Color(0xFFCC7716), cell * 0.22f, Offset(cx, cy + cell * 0.04f))
                drawCircle(TREE_OUTLINE_COLOR, cell * 0.22f, Offset(cx, cy + cell * 0.04f), style = propOutline)
                drawCircle(Color(0xFFFFCA45), cell * 0.16f, Offset(cx, cy + cell * 0.02f))
                drawRoundRect(Color(0xFFFFF4CC), Offset(cx - cell * 0.10f, cy - cell * 0.19f), Size(cell * 0.20f, cell * 0.10f), CornerRadius(cell * 0.04f))
                drawRoundRect(TREE_OUTLINE_COLOR, Offset(cx - cell * 0.10f, cy - cell * 0.19f), Size(cell * 0.20f, cell * 0.10f), CornerRadius(cell * 0.04f), style = treeOutlineStroke(cell, 0.72f))
            }
            ClassicInteriorPropKind.CUSHION -> {
                drawRoundRect(rugCol, Offset(cx - cell * 0.24f, cy - cell * 0.24f), Size(cell * 0.48f, cell * 0.48f), CornerRadius(cell * 0.15f))
                drawRoundRect(TREE_OUTLINE_COLOR, Offset(cx - cell * 0.24f, cy - cell * 0.24f), Size(cell * 0.48f, cell * 0.48f), CornerRadius(cell * 0.15f), style = propOutline)
                drawCircle(accentCol.copy(alpha = 0.90f), cell * 0.07f, Offset(cx, cy))
            }
            else -> Unit
        }
    }

    // 3. Auto-tiled solid perimeter walls with crisp tree-style ink outline on exposed edges
    val wallBevel = blendCol(wallCol, Color.White, 0.24f)
    val wallShadow = blendCol(wallCol, Color.Black, 0.36f)
    val wallSet = s.wallPositions
    val floorSet = s.floorPositions
    val edgeStrokeW = (cell * 0.056f).coerceAtLeast(1.4f)
    for (p in wallSet) {
        val left = halfW + (p.x - camX) * cell - cell * 0.5f
        val top = halfH + (p.y - camY) * cell - cell * 0.5f
        val connectN = GridPos(p.x, p.y - 1) in wallSet
        val connectE = GridPos(p.x + 1, p.y) in wallSet
        val connectS = GridPos(p.x, p.y + 1) in wallSet
        val connectW = GridPos(p.x - 1, p.y) in wallSet
        val touchFloorN = GridPos(p.x, p.y - 1) in floorSet
        val touchFloorE = GridPos(p.x + 1, p.y) in floorSet
        val touchFloorS = GridPos(p.x, p.y + 1) in floorSet
        val touchFloorW = GridPos(p.x - 1, p.y) in floorSet

        val padN = if (connectN) -2.0f else if (touchFloorN) -1.5f else cell * 0.06f
        val padE = if (connectE) -2.0f else if (touchFloorE) -1.5f else cell * 0.06f
        val padS = if (connectS) -2.0f else if (touchFloorS) -1.5f else cell * 0.06f
        val padW = if (connectW) -2.0f else if (touchFloorW) -1.5f else cell * 0.06f

        val rx = left + padW
        val ry = top + padN
        val rw = cell - padW - padE
        val rh = cell - padN - padS

        // Bottom thickness shadow on exposed south edges
        if (!connectS) {
            drawRect(wallShadow, Offset(rx, ry + rh * 0.72f), Size(rw, rh * 0.28f + cell * 0.04f))
        }
        drawRect(wallCol, Offset(rx, ry), Size(rw, rh))

        // Top highlight trim
        if (!connectN) {
            drawLine(
                color = wallBevel.copy(alpha = 0.65f),
                start = Offset(rx + cell * 0.04f, ry + cell * 0.07f),
                end = Offset(rx + rw - cell * 0.04f, ry + cell * 0.07f),
                strokeWidth = (cell * 0.05f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
        }
        // Subtle mortar/timber seam on joined walls
        drawRect(
            color = wallShadow.copy(alpha = 0.22f),
            topLeft = Offset(rx, ry),
            size = Size(rw, rh),
            style = Stroke(width = (cell * 0.024f).coerceAtLeast(0.8f))
        )

        // Crisp tree-style outer ink outline on every exposed wall face
        if (!connectN) {
            drawLine(TREE_OUTLINE_COLOR, Offset(rx, ry), Offset(rx + rw, ry), edgeStrokeW, StrokeCap.Round)
        }
        if (!connectS) {
            drawLine(TREE_OUTLINE_COLOR, Offset(rx, ry + rh), Offset(rx + rw, ry + rh), edgeStrokeW, StrokeCap.Round)
        }
        if (!connectW) {
            drawLine(TREE_OUTLINE_COLOR, Offset(rx, ry), Offset(rx, ry + rh), edgeStrokeW, StrokeCap.Round)
        }
        if (!connectE) {
            drawLine(TREE_OUTLINE_COLOR, Offset(rx + rw, ry), Offset(rx + rw, ry + rh), edgeStrokeW, StrokeCap.Round)
        }
    }
    // Keep unused warning clean
    @Suppress("UNUSED_VARIABLE")
    val keepStroke = outlineStroke
}

fun DrawScope.drawClassicStructureRoof(
    s: ClassicStructureLayout,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float,
    roofAlpha: Float,
    time: Float
) {
    val footprint = s.footprintPositions
    val roofCol = Color(s.roofColorArgb)
    val roofShade = blendCol(roofCol, Color.Black, 0.28f)
    val roofHighlight = blendCol(roofCol, Color.White, 0.22f)
    val accentCol = Color(s.accentColorArgb)
    val overhang = cell * 0.08f
    val outlineW = (cell * 0.062f).coerceAtLeast(1.6f)
    val outlineCol = TREE_OUTLINE_COLOR.copy(alpha = (TREE_OUTLINE_COLOR.alpha * roofAlpha).coerceIn(0f, 0.9f))

    val cx = halfW + (s.anchorGx - camX) * cell
    val cy = halfH + (s.anchorGy - camY) * cell
    val widthPx = s.width * cell + overhang * 2f
    val heightPx = s.height * cell + overhang * 2f

    // Helper for per-cell footprint bounds
    fun cellRect(p: GridPos): Pair<Offset, Size> {
        val hasN = GridPos(p.x, p.y - 1) in footprint
        val hasE = GridPos(p.x + 1, p.y) in footprint
        val hasS = GridPos(p.x, p.y + 1) in footprint
        val hasW = GridPos(p.x - 1, p.y) in footprint
        val l = halfW + (p.x - camX) * cell - cell * 0.5f - (if (hasW) 1.8f else overhang)
        val t = halfH + (p.y - camY) * cell - cell * 0.5f - (if (hasN) 1.8f else overhang)
        val r = halfW + (p.x - camX) * cell + cell * 0.5f + (if (hasE) 1.8f else overhang)
        val b = halfH + (p.y - camY) * cell + cell * 0.5f + (if (hasS) 1.8f else overhang)
        return Offset(l, t) to Size(r - l, b - t)
    }

    // When roof is faded open, show a crisp light dashed perimeter silhouette following the real house shape
    if (roofAlpha < 0.22f) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(cell * 0.26f, cell * 0.16f))
        val strokeCol = accentCol.copy(alpha = 0.52f)
        val sw = (cell * 0.055f).coerceAtLeast(1.4f)
        for (p in footprint) {
            val (tl, sz) = cellRect(p)
            drawRect(roofCol.copy(alpha = (roofAlpha * 0.55f).coerceIn(0.03f, 0.12f)), tl, sz)
            if (GridPos(p.x, p.y - 1) !in footprint) drawLine(strokeCol, tl, Offset(tl.x + sz.width, tl.y), sw, StrokeCap.Round, dash)
            if (GridPos(p.x, p.y + 1) !in footprint) drawLine(strokeCol, Offset(tl.x, tl.y + sz.height), Offset(tl.x + sz.width, tl.y + sz.height), sw, StrokeCap.Round, dash)
            if (GridPos(p.x - 1, p.y) !in footprint) drawLine(strokeCol, tl, Offset(tl.x, tl.y + sz.height), sw, StrokeCap.Round, dash)
            if (GridPos(p.x + 1, p.y) !in footprint) drawLine(strokeCol, Offset(tl.x + sz.width, tl.y), Offset(tl.x + sz.width, tl.y + sz.height), sw, StrokeCap.Round, dash)
        }
        return
    }

    // 1. Footprint-accurate drop shadow beneath roof eaves
    val shadowShift = Offset(cell * 0.12f, cell * 0.18f)
    val shadowCol = Color.Black.copy(alpha = 0.25f * roofAlpha)
    for (p in footprint) {
        val (tl, sz) = cellRect(p)
        drawRect(shadowCol, tl + shadowShift, sz)
    }

    // 2. Footprint-accurate roof surface fill with subtle directional tile lighting
    val isVerticalRidge = s.height > s.width
    for (p in footprint) {
        val (tl, sz) = cellRect(p)
        val tileBase = when (s.roofStyle) {
            ClassicRoofStyle.FLAT_BASTION -> {
                val isOuter = GridPos(p.x, p.y - 1) !in footprint ||
                    GridPos(p.x, p.y + 1) !in footprint ||
                    GridPos(p.x - 1, p.y) !in footprint ||
                    GridPos(p.x + 1, p.y) !in footprint
                if (isOuter) roofHighlight else roofShade
            }
            ClassicRoofStyle.CRYSTAL_PEAK -> {
                val lightSide = if (p.x <= s.anchorGx && p.y <= s.anchorGy) 0.28f else if (p.y <= s.anchorGy) 0.14f else -0.10f
                if (lightSide >= 0f) blendCol(roofCol, Color.White, lightSide) else blendCol(roofCol, Color.Black, -lightSide)
            }
            else -> {
                val lit = if (isVerticalRidge) p.x < s.anchorGx else p.y < s.anchorGy
                val onRidge = if (isVerticalRidge) p.x == s.anchorGx else p.y == s.anchorGy
                when {
                    onRidge -> blendCol(roofCol, roofHighlight, 0.25f)
                    lit -> blendCol(roofCol, roofHighlight, 0.62f)
                    else -> blendCol(roofCol, roofShade, 0.25f)
                }
            }
        }
        drawRect(tileBase.copy(alpha = roofAlpha), tl, sz)

        // Subtle roof shingle / tile lines
        when (s.roofStyle) {
            ClassicRoofStyle.PITCHED_SHINGLE, ClassicRoofStyle.GOTHIC_SPIRE, ClassicRoofStyle.STILT_THATCH, ClassicRoofStyle.PAGODA_TIERED -> {
                val lineCol = roofShade.copy(alpha = 0.28f * roofAlpha)
                if (isVerticalRidge) {
                    drawLine(lineCol, Offset(tl.x + sz.width * 0.5f, tl.y), Offset(tl.x + sz.width * 0.5f, tl.y + sz.height), (cell * 0.032f).coerceAtLeast(1f))
                } else {
                    drawLine(lineCol, Offset(tl.x, tl.y + sz.height * 0.5f), Offset(tl.x + sz.width, tl.y + sz.height * 0.5f), (cell * 0.032f).coerceAtLeast(1f))
                }
                val seamCol = roofShade.copy(alpha = 0.18f * roofAlpha)
                drawLine(seamCol, Offset(tl.x + sz.width * 0.2f, tl.y), Offset(tl.x + sz.width * 0.2f, tl.y + sz.height), (cell * 0.02f).coerceAtLeast(0.7f))
            }
            else -> Unit
        }
    }

    // 3. Thematic architectural crest / center ornament sized to fit inside the shaped footprint
    val crestR = minOf(widthPx, heightPx) * 0.22f
    val pulse = 0.72f + 0.28f * sin(time * 2.8f + s.anchorGx)
    when (s.roofStyle) {
        ClassicRoofStyle.PAGODA_TIERED -> {
            val t2W = (minOf(widthPx, heightPx) * 0.54f)
            val t2H = (minOf(widthPx, heightPx) * 0.48f)
            drawRoundRect(Color.Black.copy(alpha = 0.20f * roofAlpha), Offset(cx - t2W * 0.5f, cy - t2H * 0.5f + cell * 0.10f), Size(t2W, t2H), CornerRadius(cell * 0.22f))
            drawRoundRect(roofHighlight.copy(alpha = roofAlpha), Offset(cx - t2W * 0.5f, cy - t2H * 0.5f), Size(t2W, t2H), CornerRadius(cell * 0.22f))
            drawRoundRect(outlineCol, Offset(cx - t2W * 0.5f, cy - t2H * 0.5f), Size(t2W, t2H), CornerRadius(cell * 0.22f), style = Stroke(width = outlineW * 0.85f))
            drawCircle(accentCol.copy(alpha = roofAlpha), cell * 0.22f, Offset(cx, cy))
            drawCircle(outlineCol, cell * 0.22f, Offset(cx, cy), style = Stroke(width = outlineW * 0.75f))
            drawCircle(Color.White.copy(alpha = 0.75f * roofAlpha), cell * 0.08f, Offset(cx - cell * 0.05f, cy - cell * 0.05f))
        }
        ClassicRoofStyle.DOMED_SAND, ClassicRoofStyle.IGLOO_DOME -> {
            val domeR = crestR * 1.18f
            drawCircle(Color.Black.copy(alpha = 0.20f * roofAlpha), domeR, Offset(cx, cy + cell * 0.10f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        blendCol(roofHighlight, Color.White, 0.40f).copy(alpha = roofAlpha),
                        roofHighlight.copy(alpha = roofAlpha),
                        roofShade.copy(alpha = roofAlpha)
                    ),
                    center = Offset(cx - domeR * 0.28f, cy - domeR * 0.28f),
                    radius = domeR * 1.45f
                ),
                radius = domeR,
                center = Offset(cx, cy)
            )
            drawCircle(outlineCol, domeR, Offset(cx, cy), style = Stroke(width = outlineW * 0.85f))
            drawCircle(accentCol.copy(alpha = 0.92f * roofAlpha), cell * 0.17f, Offset(cx, cy))
        }
        ClassicRoofStyle.MUSHROOM_CAP -> {
            val spots = listOf(
                -0.22f to -0.16f to 0.34f,
                0.20f to -0.18f to 0.26f,
                -0.02f to 0.14f to 0.30f,
                0.24f to 0.14f to 0.22f,
                -0.24f to 0.16f to 0.20f
            )
            for ((off, rr) in spots) {
                val sx = s.anchorGx + (off.first * s.width).toInt()
                val sy = s.anchorGy + (off.second * s.height).toInt()
                if (GridPos(sx, sy) !in footprint) continue
                val scx = cx + off.first * widthPx
                val scy = cy + off.second * heightPx
                drawCircle(accentCol.copy(alpha = 0.88f * roofAlpha), cell * rr, Offset(scx, scy))
                drawCircle(outlineCol, cell * rr, Offset(scx, scy), style = Stroke(width = outlineW * 0.65f))
            }
        }
        ClassicRoofStyle.CRYSTAL_PEAK -> {
            val d = crestR * 1.05f
            val gem = Path().apply {
                moveTo(cx, cy - d)
                lineTo(cx + d * 0.86f, cy)
                lineTo(cx, cy + d)
                lineTo(cx - d * 0.86f, cy)
                close()
            }
            drawPath(gem, accentCol.copy(alpha = 0.82f * roofAlpha * pulse))
            drawPath(gem, outlineCol, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
            drawCircle(Color.White.copy(alpha = 0.85f * roofAlpha), cell * 0.14f, Offset(cx, cy))
        }
        ClassicRoofStyle.HEX_HIVE -> {
            val hex = Path()
            val hr = crestR * 1.15f
            for (i in 0 until 6) {
                val a = i * (PI.toFloat() / 3f)
                val hx = cx + cos(a) * hr
                val hy = cy + sin(a) * hr
                if (i == 0) hex.moveTo(hx, hy) else hex.lineTo(hx, hy)
            }
            hex.close()
            drawPath(hex, accentCol.copy(alpha = 0.78f * roofAlpha))
            drawPath(hex, outlineCol, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
        }
        ClassicRoofStyle.FLAT_BASTION -> {
            drawCircle(accentCol.copy(alpha = 0.86f * roofAlpha * pulse), cell * 0.30f, Offset(cx, cy))
            drawCircle(outlineCol, cell * 0.30f, Offset(cx, cy), style = Stroke(width = outlineW * 0.85f))
        }
        else -> {
            // Ridge beam along main axis
            val beamLen = if (isVerticalRidge) (s.height - 2) * cell else (s.width - 2) * cell
            if (isVerticalRidge) {
                drawRoundRect(roofShade.copy(alpha = 0.94f * roofAlpha), Offset(cx - cell * 0.12f, cy - beamLen * 0.5f), Size(cell * 0.24f, beamLen), CornerRadius(cell * 0.08f))
                drawRoundRect(outlineCol, Offset(cx - cell * 0.12f, cy - beamLen * 0.5f), Size(cell * 0.24f, beamLen), CornerRadius(cell * 0.08f), style = Stroke(width = outlineW * 0.75f))
            } else {
                drawRoundRect(roofShade.copy(alpha = 0.94f * roofAlpha), Offset(cx - beamLen * 0.5f, cy - cell * 0.12f), Size(beamLen, cell * 0.24f), CornerRadius(cell * 0.08f))
                drawRoundRect(outlineCol, Offset(cx - beamLen * 0.5f, cy - cell * 0.12f), Size(beamLen, cell * 0.24f), CornerRadius(cell * 0.08f), style = Stroke(width = outlineW * 0.75f))
            }
            if (s.roofStyle == ClassicRoofStyle.GOTHIC_SPIRE) {
                drawCircle(accentCol.copy(alpha = 0.90f * roofAlpha), cell * 0.24f, Offset(cx, cy))
                drawCircle(outlineCol, cell * 0.24f, Offset(cx, cy), style = Stroke(width = outlineW * 0.80f))
                drawCircle(Color.White.copy(alpha = 0.65f * roofAlpha), cell * 0.09f, Offset(cx, cy))
            }
        }
    }

    // 4. Bold tree-style outer ink contour tracing the EXACT building silhouette!
    for (p in footprint) {
        val (tl, sz) = cellRect(p)
        if (GridPos(p.x, p.y - 1) !in footprint) {
            drawLine(outlineCol, tl, Offset(tl.x + sz.width, tl.y), outlineW, StrokeCap.Round)
        }
        if (GridPos(p.x, p.y + 1) !in footprint) {
            drawLine(outlineCol, Offset(tl.x, tl.y + sz.height), Offset(tl.x + sz.width, tl.y + sz.height), outlineW, StrokeCap.Round)
        }
        if (GridPos(p.x - 1, p.y) !in footprint) {
            drawLine(outlineCol, tl, Offset(tl.x, tl.y + sz.height), outlineW, StrokeCap.Round)
        }
        if (GridPos(p.x + 1, p.y) !in footprint) {
            drawLine(outlineCol, Offset(tl.x + sz.width, tl.y), Offset(tl.x + sz.width, tl.y + sz.height), outlineW, StrokeCap.Round)
        }
    }

    // 5. Doorway marker beam directly over the actual 1-tile main entrance & opposite exit
    fun drawDoorMarker(door: GridPos, side: Int, intensity: Float) {
        val dcx = halfW + (door.x - camX) * cell
        val dcy = halfH + (door.y - camY) * cell
        val mLen = cell * 0.92f
        val mThick = cell * 0.14f
        val glowCol = accentCol.copy(alpha = intensity * roofAlpha * pulse)
        val rect = when (side) {
            2 -> Offset(dcx - mLen * 0.5f, dcy + cell * 0.5f + overhang - mThick * 0.9f) to Size(mLen, mThick)
            0 -> Offset(dcx - mLen * 0.5f, dcy - cell * 0.5f - overhang - mThick * 0.1f) to Size(mLen, mThick)
            1 -> Offset(dcx + cell * 0.5f + overhang - mThick * 0.9f, dcy - mLen * 0.5f) to Size(mThick, mLen)
            else -> Offset(dcx - cell * 0.5f - overhang - mThick * 0.1f, dcy - mLen * 0.5f) to Size(mThick, mLen)
        }
        drawRoundRect(glowCol, rect.first, rect.second, CornerRadius(cell * 0.07f))
        drawRoundRect(outlineCol, rect.first, rect.second, CornerRadius(cell * 0.07f), style = Stroke(width = outlineW * 0.55f))
    }

    s.entrancePositions.firstOrNull()?.let { mainDoor ->
        drawDoorMarker(mainDoor, s.doorSide, 0.92f)
    }
    s.backDoorPos?.let { backDoor ->
        drawDoorMarker(backDoor, (s.doorSide + 2) % 4, 0.72f)
    }
}

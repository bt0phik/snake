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
        // Step 0 is closest to the doorway (brightest / highest); step 2 is furthest (outermost)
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
            // Crisp bevel highlight along step riser
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(tileLeft + padX + cell * 0.05f, y + cell * 0.04f),
                end = Offset(tileLeft + cell - padX - cell * 0.05f, y + cell * 0.04f),
                strokeWidth = (cell * 0.032f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = stepDark.copy(alpha = 0.72f),
                topLeft = Offset(tileLeft + padX, y),
                size = Size(cell - padX * 2f, stepH),
                cornerRadius = CornerRadius(cell * 0.07f),
                style = Stroke(width = (cell * 0.035f).coerceAtLeast(1f))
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
                color = stepDark.copy(alpha = 0.72f),
                topLeft = Offset(x, tileTop + padY),
                size = Size(stepW, cell - padY * 2f),
                cornerRadius = CornerRadius(cell * 0.07f),
                style = Stroke(width = (cell * 0.035f).coerceAtLeast(1f))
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

    // Optional warm welcome post-lanterns flanking the outer step edges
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
            drawCircle(accentColor.copy(alpha = 0.95f), cell * 0.07f, lp)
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

    // Wide 2-tile main entrance staircase + flanking warm welcome lanterns
    s.stepPositions.forEachIndexed { idx, sp ->
        val left = halfW + (sp.x - camX) * cell - cell * 0.5f
        val top = halfH + (sp.y - camY) * cell - cell * 0.5f
        if (s.entranceStyle == ClassicEntranceStyle.BAMBOO_STEPPING_STONES) {
            // Traditional flat mossy river stones + bamboo rail lantern
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(left + cell * 0.10f, top + cell * 0.14f), Size(cell * 0.80f, cell * 0.36f))
            drawOval(Color(0xFF8C9986), Offset(left + cell * 0.10f, top + cell * 0.10f), Size(cell * 0.80f, cell * 0.34f))
            drawOval(Color(0xFFB4BFAD), Offset(left + cell * 0.18f, top + cell * 0.14f), Size(cell * 0.64f, cell * 0.22f))
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(left + cell * 0.16f, top + cell * 0.54f), Size(cell * 0.68f, cell * 0.32f))
            drawOval(Color(0xFF7B8A75), Offset(left + cell * 0.16f, top + cell * 0.50f), Size(cell * 0.68f, cell * 0.30f))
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

    // Subtle opposite side back-door stepping mat
    s.backStepPos?.let { bsp ->
        val left = halfW + (bsp.x - camX) * cell - cell * 0.5f
        val top = halfH + (bsp.y - camY) * cell - cell * 0.5f
        val oppSide = (s.doorSide + 2) % 4
        drawThematicEntranceSteps(
            tileLeft = left,
            tileTop = top,
            cell = cell,
            doorSide = oppSide,
            baseColor = blendCol(stepBase, Color.Black, 0.12f),
            accentColor = stepAccent.copy(alpha = 0.72f),
            time = time,
            drawGuideChevron = false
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

    // 1. Interior floors + doorway welcome threshold
    for (p in s.floorPositions) {
        val left = halfW + (p.x - camX) * cell - cell * 0.5f
        val top = halfH + (p.y - camY) * cell - cell * 0.5f
        val altTint = if (((p.x + p.y) and 1) == 0) floorCol else blendCol(floorCol, Color.Black, 0.08f)
        drawRect(altTint, Offset(left, top), Size(cell + 0.8f, cell + 0.8f))
        drawLine(plankShade, Offset(left, top + cell * 0.34f), Offset(left + cell + 0.8f, top + cell * 0.34f), cell * 0.032f)
        drawLine(plankShade, Offset(left, top + cell * 0.70f), Offset(left + cell + 0.8f, top + cell * 0.70f), cell * 0.032f)
        drawLine(plankLight, Offset(left, top + cell * 0.37f), Offset(left + cell + 0.8f, top + cell * 0.37f), cell * 0.02f)

        if (p in s.entrancePositions || (s.backDoorPos != null && p == s.backDoorPos)) {
            val isMain = p in s.entrancePositions
            val pulse = 0.68f + 0.32f * sin(time * 3.0f + s.anchorGx)
            drawRoundRect(
                color = accentCol.copy(alpha = (if (isMain) 0.34f else 0.18f) * pulse),
                topLeft = Offset(left + cell * 0.10f, top + cell * 0.10f),
                size = Size(cell * 0.80f, cell * 0.80f),
                cornerRadius = CornerRadius(cell * 0.16f)
            )
            drawRoundRect(
                color = blendCol(wallCol, accentCol, 0.5f).copy(alpha = 0.75f),
                topLeft = Offset(left + cell * 0.10f, top + cell * 0.10f),
                size = Size(cell * 0.80f, cell * 0.80f),
                cornerRadius = CornerRadius(cell * 0.16f),
                style = Stroke(width = (cell * 0.045f).coerceAtLeast(1f))
            )
        }
    }

    // 2. Cozy walkable interior props & decorations
    for ((pos, kind) in s.props) {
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
            ClassicInteriorPropKind.TABLE -> {
                drawRoundRect(Color.Black.copy(alpha = 0.22f), Offset(cx - cell * 0.32f, cy - cell * 0.18f), Size(cell * 0.68f, cell * 0.48f), CornerRadius(cell * 0.10f))
                drawRoundRect(blendCol(wallCol, Color(0xFF6B4226), 0.55f), Offset(cx - cell * 0.34f, cy - cell * 0.24f), Size(cell * 0.68f, cell * 0.46f), CornerRadius(cell * 0.10f))
                drawCircle(Color(0xFFFFF0C9), cell * 0.10f, Offset(cx - cell * 0.10f, cy - cell * 0.02f))
                drawCircle(accentCol, cell * 0.06f, Offset(cx + cell * 0.14f, cy + cell * 0.04f))
            }
            ClassicInteriorPropKind.BED -> {
                drawRoundRect(Color(0xFF6E472D), Offset(cx - cell * 0.34f, cy - cell * 0.38f), Size(cell * 0.68f, cell * 0.76f), CornerRadius(cell * 0.12f))
                drawRoundRect(rugCol, Offset(cx - cell * 0.28f, cy - cell * 0.20f), Size(cell * 0.56f, cell * 0.52f), CornerRadius(cell * 0.10f))
                drawRoundRect(Color(0xFFFFF6E8), Offset(cx - cell * 0.22f, cy - cell * 0.32f), Size(cell * 0.44f, cell * 0.18f), CornerRadius(cell * 0.07f))
            }
            ClassicInteriorPropKind.BOOKSHELF -> {
                drawRoundRect(Color(0xFF5C3A21), Offset(cx - cell * 0.38f, cy - cell * 0.22f), Size(cell * 0.76f, cell * 0.44f), CornerRadius(cell * 0.08f))
                drawRoundRect(Color(0xFFE06D53), Offset(cx - cell * 0.28f, cy - cell * 0.12f), Size(cell * 0.12f, cell * 0.24f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFF56AEE0), Offset(cx - cell * 0.10f, cy - cell * 0.12f), Size(cell * 0.12f, cell * 0.24f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFF72C978), Offset(cx + cell * 0.08f, cy - cell * 0.12f), Size(cell * 0.12f, cell * 0.24f), CornerRadius(cell * 0.03f))
                drawRoundRect(Color(0xFFF2C94C), Offset(cx + cell * 0.22f, cy - cell * 0.12f), Size(cell * 0.09f, cell * 0.24f), CornerRadius(cell * 0.03f))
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
                drawCircle(Color(0xFF3E454F), cell * 0.15f, Offset(cx, cy))
                drawCircle(accentCol, cell * 0.095f * flicker, Offset(cx, cy))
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
                drawCircle(Color(0xFF2B2E33), cell * 0.20f, Offset(cx, cy))
                drawCircle(Color(0xFFFF6D2E), cell * 0.13f * flicker, Offset(cx, cy))
                drawCircle(Color(0xFFFFE57F), cell * 0.07f * flicker, Offset(cx, cy))
            }
            ClassicInteriorPropKind.FOUNTAIN -> {
                val ripple = 0.72f + 0.28f * sin(time * 3.1f + pos.x)
                drawCircle(Color(0xFFD5DCE0), cell * 0.30f, Offset(cx, cy))
                drawCircle(Color(0xFF2BC2CC), cell * 0.23f, Offset(cx, cy))
                drawCircle(Color(0xFFA8FFF9).copy(alpha = 0.75f * ripple), cell * (0.08f + 0.04f * ripple), Offset(cx, cy))
            }
            ClassicInteriorPropKind.POT_PLANT -> {
                drawCircle(Color(0xFFB86942), cell * 0.19f, Offset(cx, cy + cell * 0.06f))
                drawCircle(Color(0xFF3D9C5E), cell * 0.17f, Offset(cx - cell * 0.08f, cy - cell * 0.06f))
                drawCircle(Color(0xFF5DC77E), cell * 0.15f, Offset(cx + cell * 0.08f, cy - cell * 0.08f))
                drawCircle(accentCol, cell * 0.055f, Offset(cx, cy - cell * 0.12f))
            }
            ClassicInteriorPropKind.ANVIL -> {
                drawRoundRect(Color(0xFF363C47), Offset(cx - cell * 0.30f, cy - cell * 0.18f), Size(cell * 0.60f, cell * 0.36f), CornerRadius(cell * 0.09f))
                drawRoundRect(Color(0xFF7D889C), Offset(cx - cell * 0.22f, cy - cell * 0.10f), Size(cell * 0.44f, cell * 0.16f), CornerRadius(cell * 0.05f))
            }
            ClassicInteriorPropKind.ALTAR -> {
                drawRoundRect(Color(0xFF6B6E7D), Offset(cx - cell * 0.30f, cy - cell * 0.24f), Size(cell * 0.60f, cell * 0.48f), CornerRadius(cell * 0.10f))
                drawCircle(accentCol.copy(alpha = 0.85f), cell * 0.14f, Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.90f), cell * 0.06f, Offset(cx, cy))
            }
            ClassicInteriorPropKind.HONEY_JAR -> {
                drawCircle(Color(0xFFCC7716), cell * 0.21f, Offset(cx, cy + cell * 0.04f))
                drawCircle(Color(0xFFFFCA45), cell * 0.16f, Offset(cx, cy + cell * 0.02f))
                drawRoundRect(Color(0xFFFFF4CC), Offset(cx - cell * 0.10f, cy - cell * 0.18f), Size(cell * 0.20f, cell * 0.09f), CornerRadius(cell * 0.04f))
            }
            ClassicInteriorPropKind.CUSHION -> {
                drawRoundRect(rugCol, Offset(cx - cell * 0.22f, cy - cell * 0.22f), Size(cell * 0.44f, cell * 0.44f), CornerRadius(cell * 0.14f))
                drawCircle(accentCol.copy(alpha = 0.85f), cell * 0.06f, Offset(cx, cy))
            }
        }
    }

    // 3. Auto-tiled solid perimeter walls
    val wallBevel = blendCol(wallCol, Color.White, 0.24f)
    val wallShadow = blendCol(wallCol, Color.Black, 0.38f)
    val wallSet = s.wallPositions
    for (p in wallSet) {
        val left = halfW + (p.x - camX) * cell - cell * 0.5f
        val top = halfH + (p.y - camY) * cell - cell * 0.5f
        val connectN = GridPos(p.x, p.y - 1) in wallSet
        val connectE = GridPos(p.x + 1, p.y) in wallSet
        val connectS = GridPos(p.x, p.y + 1) in wallSet
        val connectW = GridPos(p.x - 1, p.y) in wallSet

        val padN = if (connectN) 0f else cell * 0.08f
        val padE = if (connectE) 0f else cell * 0.08f
        val padS = if (connectS) 0f else cell * 0.08f
        val padW = if (connectW) 0f else cell * 0.08f

        drawRoundRect(
            color = wallShadow,
            topLeft = Offset(left + padW, top + padN + cell * 0.06f),
            size = Size(cell - padW - padE, cell - padN - padS),
            cornerRadius = CornerRadius(cell * 0.10f)
        )
        drawRoundRect(
            color = wallCol,
            topLeft = Offset(left + padW, top + padN),
            size = Size(cell - padW - padE, cell - padN - padS - cell * 0.05f),
            cornerRadius = CornerRadius(cell * 0.10f)
        )
        // Top highlight trim
        if (!connectN) {
            drawLine(
                color = wallBevel.copy(alpha = 0.65f),
                start = Offset(left + padW + cell * 0.08f, top + padN + cell * 0.06f),
                end = Offset(left + cell - padE - cell * 0.08f, top + padN + cell * 0.06f),
                strokeWidth = (cell * 0.05f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
        }
        // Subtle inner-face brick/timber line
        drawRoundRect(
            color = wallShadow.copy(alpha = 0.55f),
            topLeft = Offset(left + padW, top + padN),
            size = Size(cell - padW - padE, cell - padN - padS),
            cornerRadius = CornerRadius(cell * 0.10f),
            style = Stroke(width = (cell * 0.03f).coerceAtLeast(1f))
        )
    }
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
    val left = halfW + (s.minX - camX) * cell - cell * 0.58f
    val top = halfH + (s.minY - camY) * cell - cell * 0.58f
    val widthPx = s.width * cell + cell * 0.16f
    val heightPx = s.height * cell + cell * 0.16f
    val cx = left + widthPx * 0.5f
    val cy = top + heightPx * 0.5f

    val roofCol = Color(s.roofColorArgb)
    val roofShade = blendCol(roofCol, Color.Black, 0.28f)
    val roofHighlight = blendCol(roofCol, Color.White, 0.22f)
    val accentCol = Color(s.accentColorArgb)

    // When roof is faded open, show a crisp light outline so the player still feels the cozy enclosure
    if (roofAlpha < 0.22f) {
        drawRoundRect(
            color = roofCol.copy(alpha = (roofAlpha * 0.75f).coerceIn(0.04f, 0.18f)),
            topLeft = Offset(left, top),
            size = Size(widthPx, heightPx),
            cornerRadius = CornerRadius(cell * 0.26f)
        )
        drawRoundRect(
            color = accentCol.copy(alpha = 0.45f),
            topLeft = Offset(left, top),
            size = Size(widthPx, heightPx),
            cornerRadius = CornerRadius(cell * 0.26f),
            style = Stroke(
                width = (cell * 0.055f).coerceAtLeast(1.4f),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.30f, cell * 0.18f))
            )
        )
        return
    }

    // Overhang shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.26f * roofAlpha),
        topLeft = Offset(left + cell * 0.14f, top + cell * 0.20f),
        size = Size(widthPx, heightPx),
        cornerRadius = CornerRadius(cell * 0.26f)
    )

    when (s.roofStyle) {
        ClassicRoofStyle.PAGODA_TIERED -> {
            // Tier 1 broad curved eaves
            drawRoundRect(roofShade.copy(alpha = roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.28f))
            drawRoundRect(roofCol.copy(alpha = roofAlpha), Offset(left + cell * 0.10f, top + cell * 0.10f), Size(widthPx - cell * 0.20f, heightPx - cell * 0.20f), CornerRadius(cell * 0.24f))
            // Ribbed tile ridges
            val cols = 6
            for (i in 1 until cols) {
                val rx = left + widthPx * (i.toFloat() / cols)
                drawLine(roofShade.copy(alpha = 0.48f * roofAlpha), Offset(rx, top + cell * 0.16f), Offset(rx, top + heightPx - cell * 0.16f), cell * 0.045f)
            }
            // Tier 2 elevated inner pagoda cap
            val t2W = widthPx * 0.66f
            val t2H = heightPx * 0.62f
            drawRoundRect(Color.Black.copy(alpha = 0.20f * roofAlpha), Offset(cx - t2W * 0.5f, cy - t2H * 0.5f + cell * 0.12f), Size(t2W, t2H), CornerRadius(cell * 0.22f))
            drawRoundRect(roofHighlight.copy(alpha = roofAlpha), Offset(cx - t2W * 0.5f, cy - t2H * 0.5f), Size(t2W, t2H), CornerRadius(cell * 0.22f))
            drawRoundRect(accentCol.copy(alpha = 0.85f * roofAlpha), Offset(cx - t2W * 0.5f, cy - t2H * 0.5f), Size(t2W, t2H), CornerRadius(cell * 0.22f), style = Stroke(width = cell * 0.06f))
            // Ridge beam & gilded finial
            drawRoundRect(roofShade.copy(alpha = roofAlpha), Offset(cx - t2W * 0.34f, cy - cell * 0.12f), Size(t2W * 0.68f, cell * 0.24f), CornerRadius(cell * 0.10f))
            drawCircle(accentCol.copy(alpha = roofAlpha), cell * 0.20f, Offset(cx, cy))
            drawCircle(Color.White.copy(alpha = 0.7f * roofAlpha), cell * 0.08f, Offset(cx - cell * 0.05f, cy - cell * 0.05f))
        }
        ClassicRoofStyle.DOMED_SAND, ClassicRoofStyle.IGLOO_DOME -> {
            drawRoundRect(roofCol.copy(alpha = roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.42f))
            drawRoundRect(roofShade.copy(alpha = 0.82f * roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.42f), style = Stroke(width = cell * 0.09f))
            val domeR = (minOf(widthPx, heightPx) * 0.38f)
            drawCircle(Color.Black.copy(alpha = 0.18f * roofAlpha), domeR, Offset(cx, cy + cell * 0.10f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        blendCol(roofHighlight, Color.White, 0.35f).copy(alpha = roofAlpha),
                        roofHighlight.copy(alpha = roofAlpha),
                        roofShade.copy(alpha = roofAlpha)
                    ),
                    center = Offset(cx - domeR * 0.30f, cy - domeR * 0.30f),
                    radius = domeR * 1.45f
                ),
                radius = domeR,
                center = Offset(cx, cy)
            )
            drawCircle(accentCol.copy(alpha = 0.90f * roofAlpha), cell * 0.16f, Offset(cx, cy))
        }
        ClassicRoofStyle.MUSHROOM_CAP -> {
            drawRoundRect(roofCol.copy(alpha = roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.52f))
            drawRoundRect(roofHighlight.copy(alpha = 0.58f * roofAlpha), Offset(left + cell * 0.25f, top + cell * 0.20f), Size(widthPx * 0.65f, heightPx * 0.45f), CornerRadius(cell * 0.40f))
            // Playful cream mushroom spots
            val spots = listOf(-0.28f to -0.18f to 0.34f, 0.24f to -0.22f to 0.26f, -0.04f to 0.16f to 0.30f, 0.30f to 0.18f to 0.22f, -0.32f to 0.20f to 0.20f)
            for ((pos, rr) in spots) {
                drawCircle(accentCol.copy(alpha = 0.88f * roofAlpha), cell * rr, Offset(cx + pos.first * widthPx, cy + pos.second * heightPx))
            }
            drawRoundRect(roofShade.copy(alpha = 0.85f * roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.52f), style = Stroke(width = cell * 0.08f))
        }
        ClassicRoofStyle.CRYSTAL_PEAK -> {
            drawRoundRect(roofCol.copy(alpha = roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.22f))
            // Faceted geometric crystal roof panes
            val topFacet = Path().apply {
                moveTo(left + cell * 0.12f, top + cell * 0.12f)
                lineTo(left + widthPx - cell * 0.12f, top + cell * 0.12f)
                lineTo(cx, cy)
                close()
            }
            val leftFacet = Path().apply {
                moveTo(left + cell * 0.12f, top + cell * 0.12f)
                lineTo(left + cell * 0.12f, top + heightPx - cell * 0.12f)
                lineTo(cx, cy)
                close()
            }
            drawPath(topFacet, roofHighlight.copy(alpha = 0.72f * roofAlpha))
            drawPath(leftFacet, blendCol(roofCol, accentCol, 0.30f).copy(alpha = 0.65f * roofAlpha))
            val pulse = 0.7f + 0.3f * sin(time * 2.8f + s.anchorGx)
            drawCircle(accentCol.copy(alpha = 0.90f * roofAlpha * pulse), cell * 0.24f, Offset(cx, cy))
            drawRoundRect(accentCol.copy(alpha = 0.68f * roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.22f), style = Stroke(width = cell * 0.07f))
        }
        ClassicRoofStyle.HEX_HIVE -> {
            drawRoundRect(roofCol.copy(alpha = roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.36f))
            drawRoundRect(roofHighlight.copy(alpha = 0.50f * roofAlpha), Offset(left + cell * 0.18f, top + cell * 0.16f), Size(widthPx - cell * 0.36f, heightPx * 0.44f), CornerRadius(cell * 0.28f))
            // Subtle honeycomb medallion in center
            val hex = Path()
            val hr = minOf(widthPx, heightPx) * 0.24f
            for (i in 0 until 6) {
                val a = i * (PI.toFloat() / 3f)
                val hx = cx + cos(a) * hr
                val hy = cy + sin(a) * hr
                if (i == 0) hex.moveTo(hx, hy) else hex.lineTo(hx, hy)
            }
            hex.close()
            drawPath(hex, accentCol.copy(alpha = 0.72f * roofAlpha))
            drawPath(hex, roofShade.copy(alpha = 0.85f * roofAlpha), style = Stroke(width = cell * 0.06f))
            drawRoundRect(roofShade.copy(alpha = 0.85f * roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.36f), style = Stroke(width = cell * 0.08f))
        }
        ClassicRoofStyle.FLAT_BASTION -> {
            drawRoundRect(roofCol.copy(alpha = roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.16f))
            drawRoundRect(roofShade.copy(alpha = 0.90f * roofAlpha), Offset(left + cell * 0.42f, top + cell * 0.42f), Size(widthPx - cell * 0.84f, heightPx - cell * 0.84f), CornerRadius(cell * 0.14f))
            // Battlement merlons around roof rim
            val merlon = cell * 0.44f
            for (mx in listOf(left + cell * 0.18f, cx - merlon * 0.5f, left + widthPx - cell * 0.62f)) {
                drawRoundRect(roofHighlight.copy(alpha = roofAlpha), Offset(mx, top - cell * 0.06f), Size(merlon, cell * 0.24f), CornerRadius(cell * 0.05f))
                drawRoundRect(roofHighlight.copy(alpha = roofAlpha), Offset(mx, top + heightPx - cell * 0.18f), Size(merlon, cell * 0.24f), CornerRadius(cell * 0.05f))
            }
            val pulse = 0.75f + 0.25f * sin(time * 4.2f + s.anchorGy)
            drawCircle(accentCol.copy(alpha = 0.85f * roofAlpha * pulse), cell * 0.26f, Offset(cx, cy))
        }
        else -> {
            // PITCHED_SHINGLE, GOTHIC_SPIRE, STILT_THATCH
            drawRoundRect(roofCol.copy(alpha = roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.24f))
            drawRoundRect(roofHighlight.copy(alpha = 0.68f * roofAlpha), Offset(left + cell * 0.14f, top + cell * 0.14f), Size(widthPx - cell * 0.28f, heightPx * 0.43f), CornerRadius(cell * 0.18f))
            // Shingle texture rows
            for (row in 1..3) {
                val ry = top + heightPx * (row * 0.24f)
                drawLine(roofShade.copy(alpha = 0.30f * roofAlpha), Offset(left + cell * 0.16f, ry), Offset(left + widthPx - cell * 0.16f, ry), cell * 0.038f)
            }
            // Center timber ridge beam
            drawRoundRect(roofShade.copy(alpha = 0.94f * roofAlpha), Offset(left + cell * 0.08f, cy - cell * 0.12f), Size(widthPx - cell * 0.16f, cell * 0.24f), CornerRadius(cell * 0.08f))
            if (s.roofStyle == ClassicRoofStyle.GOTHIC_SPIRE) {
                drawCircle(accentCol.copy(alpha = 0.90f * roofAlpha), cell * 0.24f, Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.65f * roofAlpha), cell * 0.10f, Offset(cx, cy))
            }
            drawRoundRect(roofShade.copy(alpha = 0.86f * roofAlpha), Offset(left, top), Size(widthPx, heightPx), CornerRadius(cell * 0.24f), style = Stroke(width = cell * 0.07f))
        }
    }

    // Subtle doorway marker beam on the roof overhang edge so entrance side pops immediately
    val markerW = cell * 1.45f
    val markerH = cell * 0.14f
    val pulse = 0.7f + 0.3f * sin(time * 3.0f + s.anchorGx)
    when (s.doorSide) {
        2 -> drawRoundRect(accentCol.copy(alpha = 0.85f * roofAlpha * pulse), Offset(cx - markerW * 0.5f, top + heightPx - markerH * 0.9f), Size(markerW, markerH), CornerRadius(cell * 0.07f))
        0 -> drawRoundRect(accentCol.copy(alpha = 0.85f * roofAlpha * pulse), Offset(cx - markerW * 0.5f, top - markerH * 0.1f), Size(markerW, markerH), CornerRadius(cell * 0.07f))
        1 -> drawRoundRect(accentCol.copy(alpha = 0.85f * roofAlpha * pulse), Offset(left + widthPx - markerH * 0.9f, cy - markerW * 0.5f), Size(markerH, markerW), CornerRadius(cell * 0.07f))
        else -> drawRoundRect(accentCol.copy(alpha = 0.85f * roofAlpha * pulse), Offset(left - markerH * 0.1f, cy - markerW * 0.5f), Size(markerH, markerW), CornerRadius(cell * 0.07f))
    }
}

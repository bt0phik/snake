package com.example.ui.components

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
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a crisp, chunky, unmistakable stylized bamboo clump inspired by Ghibli/cozy 2D games:
 * grounded mossy soil shadow, bold stacked cylindrical internode segments with warm cream
 * node rings, authentic cut hollow cane tops, drooping side-branching bamboo leaf sprays,
 * and a tiny layered bamboo shoot at the base.
 */
fun DrawScope.drawStylizedBambooCluster(
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    phase: Float = 0f,
    scale: Float = 1f,
    isLargeGrove: Boolean = false,
    outlineColor: Color = Color(0xFF0E301C)
) {
    val s = scale
    val sway = sin(time * 1.85f + phase) * cell * 0.024f * s
    val baseY = cy + cell * 0.28f * s
    val strokeW = (cell * 0.028f * s.coerceAtMost(1.35f)).coerceAtLeast(1.2f)

    // 1. Grounded contact shadow & dark mossy earth mound (high contrast against light jade tiles)
    drawOval(
        color = Color(0xFF0A2414).copy(alpha = 0.28f),
        topLeft = Offset(cx - cell * 0.41f * s, cy + cell * 0.13f * s),
        size = Size(cell * 0.82f * s, cell * 0.27f * s)
    )
    drawOval(
        color = Color(0xFF3A4E32),
        topLeft = Offset(cx - cell * 0.35f * s, cy + cell * 0.10f * s),
        size = Size(cell * 0.70f * s, cell * 0.23f * s)
    )
    drawOval(
        color = Color(0xFF567D42),
        topLeft = Offset(cx - cell * 0.29f * s, cy + cell * 0.11f * s),
        size = Size(cell * 0.50f * s, cell * 0.14f * s)
    )

    // 2. Define bold, spaced, well-proportioned cylindrical canes (back-to-front depth order)
    // Fields: baseOffsetX (cell), height (cell), width (cell), tiltDeg, segmentCount, showHollowCutTop, isBackLayer
    val count = if (isLargeGrove) 4 else 3
    val oxArr = if (isLargeGrove) floatArrayOf(-0.24f, 0.24f, -0.04f, 0.12f) else floatArrayOf(-0.18f, 0.17f, 0.0f)
    val hArr = if (isLargeGrove) floatArrayOf(0.56f, 0.62f, 0.74f, 0.42f) else floatArrayOf(0.54f, 0.42f, 0.70f)
    val wArr = if (isLargeGrove) floatArrayOf(0.145f, 0.145f, 0.168f, 0.138f) else floatArrayOf(0.150f, 0.140f, 0.172f)
    val tiltArr = if (isLargeGrove) floatArrayOf(-10f, 9f, -2f, 14f) else floatArrayOf(-9f, 12f, 2f)
    val segArr = if (isLargeGrove) intArrayOf(3, 3, 4, 2) else intArrayOf(3, 2, 4)
    val hollowArr = if (isLargeGrove) booleanArrayOf(true, true, false, true) else booleanArrayOf(true, true, false)
    val backArr = if (isLargeGrove) booleanArrayOf(true, true, false, false) else booleanArrayOf(true, false, false)

    for (i in 0 until count) {
        val bx = cx + oxArr[i] * cell * s
        val caneH = hArr[i] * cell * s
        val caneW = wArr[i] * cell * s.coerceAtMost(1.8f)
        val isBack = backArr[i]
        val tilt = tiltArr[i] + (sway / (cell * 0.024f * s.coerceAtLeast(0.01f))) * (if (isBack) 1.2f else 2.2f)
        val segs = segArr[i]
        val segH = caneH / segs

        val darkCol = if (isBack) Color(0xFF174E2E) else Color(0xFF1D663A)
        val midCol = if (isBack) Color(0xFF2D854C) else Color(0xFF3CAE5E)
        val specCol = if (isBack) Color(0xFF69C772) else Color(0xFFAEED8C)
        val ringCrease = Color(0xFF0F3820)
        val ringLight = if (isBack) Color(0xFFB5E39C) else Color(0xFFE6F7BA)

        rotate(degrees = tilt, pivot = Offset(bx, baseY)) {
            // Draw each distinct stacked cylindrical internode
            for (seg in 0 until segs) {
                val segBottom = baseY - seg * segH
                val segTop = segBottom - segH + cell * 0.012f * s
                val waist = caneW * 0.06f
                val hw = caneW * 0.5f

                val internode = Path().apply {
                    moveTo(bx - hw, segBottom)
                    quadraticTo(bx - hw + waist, (segBottom + segTop) * 0.5f, bx - hw, segTop)
                    lineTo(bx + hw, segTop)
                    quadraticTo(bx + hw - waist, (segBottom + segTop) * 0.5f, bx + hw, segBottom)
                    close()
                }
                drawPath(
                    path = internode,
                    brush = Brush.horizontalGradient(
                        colors = listOf(darkCol, midCol, specCol, midCol, darkCol),
                        startX = bx - hw,
                        endX = bx + hw
                    )
                )
                drawPath(
                    path = internode,
                    color = outlineColor,
                    style = Stroke(width = strokeW * 0.85f, join = StrokeJoin.Round)
                )

                // Raised pale cream bamboo node ring between segments
                if (seg < segs - 1 || !hollowArr[i]) {
                    val ry = segTop
                    val rw = caneW * 1.18f
                    val rh = (cell * 0.044f * s.coerceAtMost(1.7f)).coerceAtLeast(2.2f)
                    drawRoundRect(
                        color = ringCrease,
                        topLeft = Offset(bx - rw * 0.5f, ry - rh * 0.25f),
                        size = Size(rw, rh),
                        cornerRadius = CornerRadius(rh * 0.5f)
                    )
                    drawRoundRect(
                        color = ringLight,
                        topLeft = Offset(bx - rw * 0.48f, ry - rh * 0.62f),
                        size = Size(rw * 0.96f, rh * 0.68f),
                        cornerRadius = CornerRadius(rh * 0.45f)
                    )
                    drawRoundRect(
                        color = outlineColor,
                        topLeft = Offset(bx - rw * 0.5f, ry - rh * 0.62f),
                        size = Size(rw, rh * 1.25f),
                        cornerRadius = CornerRadius(rh * 0.5f),
                        style = Stroke(width = strokeW * 0.65f)
                    )
                }
            }

            // Iconic hollow cut bamboo cross-section on top of cut canes
            val topY = baseY - caneH
            if (hollowArr[i]) {
                val rimW = caneW * 1.06f
                val rimH = caneW * 0.44f
                drawOval(
                    color = Color(0xFFD9EAA8),
                    topLeft = Offset(bx - rimW * 0.5f, topY - rimH * 0.5f),
                    size = Size(rimW, rimH)
                )
                drawOval(
                    color = Color(0xFF476B37),
                    topLeft = Offset(bx - rimW * 0.30f, topY - rimH * 0.28f),
                    size = Size(rimW * 0.60f, rimH * 0.56f)
                )
                drawOval(
                    color = outlineColor,
                    topLeft = Offset(bx - rimW * 0.5f, topY - rimH * 0.5f),
                    size = Size(rimW, rimH),
                    style = Stroke(width = strokeW * 0.72f)
                )
            } else {
                // Graceful rounded living cane cap with drooping top leaf sprays
                val leafColorDeep = Color(0xFF237D43)
                val leafColorBright = Color(0xFF56CC70)
                val leafHighlight = Color(0xFFBAF5A4)
                drawBambooLeafSpray(
                    origin = Offset(bx - caneW * 0.32f, topY + segH * 0.45f),
                    leafLen = cell * 0.30f * s,
                    anglesDeg = floatArrayOf(196f, 165f, 138f),
                    darkColor = leafColorDeep,
                    brightColor = leafColorBright,
                    veinColor = leafHighlight,
                    outlineColor = outlineColor,
                    strokeW = strokeW * 0.62f
                )
                drawBambooLeafSpray(
                    origin = Offset(bx + caneW * 0.30f, topY + segH * 0.28f),
                    leafLen = cell * 0.29f * s,
                    anglesDeg = floatArrayOf(-24f, 6f, 32f),
                    darkColor = leafColorDeep,
                    brightColor = leafColorBright,
                    veinColor = leafHighlight,
                    outlineColor = outlineColor,
                    strokeW = strokeW * 0.62f
                )
                drawBambooLeafSpray(
                    origin = Offset(bx, topY + cell * 0.02f * s),
                    leafLen = cell * 0.26f * s,
                    anglesDeg = floatArrayOf(-135f, -92f, -48f),
                    darkColor = leafColorBright,
                    brightColor = Color(0xFF8BE880),
                    veinColor = leafHighlight,
                    outlineColor = outlineColor,
                    strokeW = strokeW * 0.58f
                )
            }

            // Extra delicate side-branch twig on outer back canes
            if (i == 0 && segs >= 3) {
                val twigY = baseY - segH * 1.95f
                drawBambooLeafSpray(
                    origin = Offset(bx - caneW * 0.46f, twigY),
                    leafLen = cell * 0.24f * s,
                    anglesDeg = floatArrayOf(198f, 162f),
                    darkColor = Color(0xFF1F6E3B),
                    brightColor = Color(0xFF4AC265),
                    veinColor = Color(0xFFA8EB98),
                    outlineColor = outlineColor,
                    strokeW = strokeW * 0.55f
                )
            }
        }
    }

    // 3. Cute foreground sprouting bamboo shoot with warm tan overlapping sheaths
    drawBambooShootSprout(
        cx = cx - cell * 0.16f * s,
        baseY = cy + cell * 0.26f * s,
        width = cell * 0.15f * s,
        height = cell * 0.20f * s,
        outlineColor = outlineColor,
        strokeW = strokeW * 0.65f
    )
    if (isLargeGrove) {
        drawBambooShootSprout(
            cx = cx + cell * 0.22f * s,
            baseY = cy + cell * 0.27f * s,
            width = cell * 0.12f * s,
            height = cell * 0.16f * s,
            outlineColor = outlineColor,
            strokeW = strokeW * 0.60f
        )
    }
}

private fun DrawScope.drawBambooLeafSpray(
    origin: Offset,
    leafLen: Float,
    anglesDeg: FloatArray,
    darkColor: Color,
    brightColor: Color,
    veinColor: Color,
    outlineColor: Color,
    strokeW: Float
) {
    anglesDeg.forEachIndexed { idx, deg ->
        val rad = deg * (Math.PI.toFloat() / 180f)
        val len = leafLen * (0.88f + (idx % 2) * 0.18f)
        val dx = cos(rad)
        val dy = sin(rad)
        // Slight natural downward gravity droop on leaf tips
        val droop = if (dy > -0.6f) len * 0.14f else 0f
        val tip = Offset(origin.x + dx * len, origin.y + dy * len + droop)
        val halfWid = len * 0.21f
        val perpX = -dy * halfWid
        val perpY = dx * halfWid
        val ctrlX = origin.x + dx * len * 0.44f
        val ctrlY = origin.y + dy * len * 0.44f + droop * 0.2f

        val blade = Path().apply {
            moveTo(origin.x, origin.y)
            quadraticTo(ctrlX + perpX, ctrlY + perpY, tip.x, tip.y)
            quadraticTo(ctrlX - perpX, ctrlY - perpY, origin.x, origin.y)
            close()
        }
        val fillCol = if (idx % 2 == 0) brightColor else darkColor
        drawPath(
            path = blade,
            brush = Brush.linearGradient(
                colors = listOf(darkColor, fillCol, veinColor.copy(alpha = 0.85f)),
                start = origin,
                end = tip
            )
        )
        drawLine(
            color = veinColor.copy(alpha = 0.65f),
            start = Offset(origin.x + dx * len * 0.14f, origin.y + dy * len * 0.14f),
            end = Offset(origin.x + dx * len * 0.72f, origin.y + dy * len * 0.72f + droop * 0.55f),
            strokeWidth = (strokeW * 0.55f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
        drawPath(
            path = blade,
            color = outlineColor.copy(alpha = 0.85f),
            style = Stroke(width = strokeW.coerceAtLeast(0.9f), join = StrokeJoin.Round)
        )
    }
}

/**
 * Draws a charming conical young bamboo shoot with layered warm tan-olive sheaths and emerald tip.
 */
fun DrawScope.drawBambooShootSprout(
    cx: Float,
    baseY: Float,
    width: Float,
    height: Float,
    outlineColor: Color = Color(0xFF0E301C),
    strokeW: Float = 1.2f
) {
    val hw = width * 0.5f
    val cone = Path().apply {
        moveTo(cx - hw, baseY)
        quadraticTo(cx - hw * 0.75f, baseY - height * 0.52f, cx, baseY - height)
        quadraticTo(cx + hw * 0.75f, baseY - height * 0.52f, cx + hw, baseY)
        close()
    }
    drawPath(
        path = cone,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF8BE070), Color(0xFFA89C5C), Color(0xFF7D6B3D)),
            startY = baseY - height,
            endY = baseY
        )
    )
    // Layered diagonal sheath overlap crease
    drawLine(
        color = Color(0xFF544726),
        start = Offset(cx - hw * 0.72f, baseY - height * 0.34f),
        end = Offset(cx + hw * 0.58f, baseY - height * 0.56f),
        strokeWidth = (strokeW * 0.75f).coerceAtLeast(0.9f),
        cap = StrokeCap.Round
    )
    drawPath(
        path = cone,
        color = outlineColor,
        style = Stroke(width = strokeW.coerceAtLeast(1f), join = StrokeJoin.Round)
    )
}

/**
 * Draws crisp pointed fallen bamboo leaves for subtle ground texture.
 */
fun DrawScope.drawFallenBambooLeaf(
    cx: Float,
    cy: Float,
    length: Float,
    angleDeg: Float,
    color: Color
) {
    rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
        val hl = length * 0.5f
        val hw = length * 0.22f
        val p = Path().apply {
            moveTo(cx - hl, cy)
            quadraticTo(cx, cy - hw, cx + hl, cy)
            quadraticTo(cx, cy + hw, cx - hl, cy)
            close()
        }
        drawPath(p, color)
    }
}

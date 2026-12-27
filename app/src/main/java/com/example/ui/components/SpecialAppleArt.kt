package com.example.ui.components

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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun buildNotchedApplePath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    val topDipY = cy - r * 0.62f
    val bottomDipY = cy + r * 0.88f
    moveTo(cx, topDipY)
    // Right lobe
    cubicTo(
        cx + r * 0.34f, cy - r * 1.05f,
        cx + r * 1.12f, cy - r * 0.64f,
        cx + r * 1.02f, cy + r * 0.14f
    )
    cubicTo(
        cx + r * 0.94f, cy + r * 0.72f,
        cx + r * 0.44f, cy + r * 1.02f,
        cx + r * 0.16f, cy + r * 0.92f
    )
    quadraticTo(cx, bottomDipY, cx - r * 0.16f, cy + r * 0.92f)
    // Left lobe
    cubicTo(
        cx - r * 0.44f, cy + r * 1.02f,
        cx - r * 0.94f, cy + r * 0.72f,
        cx - r * 1.02f, cy + r * 0.14f
    )
    cubicTo(
        cx - r * 1.12f, cy - r * 0.64f,
        cx - r * 0.34f, cy - r * 1.05f,
        cx, topDipY
    )
    close()
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    outerR: Float,
    color: Color
) {
    val innerR = outerR * 0.32f
    val p = Path().apply {
        moveTo(center.x, center.y - outerR)
        lineTo(center.x + innerR, center.y - innerR)
        lineTo(center.x + outerR, center.y)
        lineTo(center.x + innerR, center.y + innerR)
        lineTo(center.x, center.y + outerR)
        lineTo(center.x - innerR, center.y + innerR)
        lineTo(center.x - outerR, center.y)
        lineTo(center.x - innerR, center.y - innerR)
        close()
    }
    drawPath(p, color = color)
}

/**
 * Redesigned "Royal Sunburst" Golden Apple: notched double-lobed silhouette,
 * multi-stop champagne-to-amber gold gradient, diagonal metallic gleam,
 * gentle rotating sunburst rays, diamond sparkles, and golden-rimmed leaf.
 */
fun DrawScope.drawRoyalGoldenApple(
    cx: Float,
    cy: Float,
    radius: Float,
    time: Float,
    phaseOffset: Float = 0f,
    showHalo: Boolean = true,
    showSparkles: Boolean = true
) {
    val r = radius.coerceAtLeast(1f)
    val pulse = 0.85f + 0.15f * sin(time * 3.1f + phaseOffset)

    if (showHalo) {
        // Warm golden aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFE56D).copy(alpha = 0.56f * pulse),
                    Color(0xFFFFA826).copy(alpha = 0.22f * pulse),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 2.2f
            ),
            radius = r * 2.2f,
            center = Offset(cx, cy)
        )

        // Subtle rotating 6-ray sunburst glint behind the apple
        rotate(degrees = (time * 20f + phaseOffset * 30f) % 360f, pivot = Offset(cx, cy)) {
            for (i in 0 until 6) {
                val angle = i * (PI.toFloat() / 3f)
                val inner = r * 1.05f
                val outer = r * (if (i % 2 == 0) 1.72f else 1.46f)
                drawLine(
                    color = Color(0xFFFFF2A6).copy(alpha = 0.42f * pulse),
                    start = Offset(cx + cos(angle) * inner, cy + sin(angle) * inner),
                    end = Offset(cx + cos(angle) * outer, cy + sin(angle) * outer),
                    strokeWidth = r * 0.11f,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    val applePath = buildNotchedApplePath(cx, cy + r * 0.08f, r)

    // Base rich gold metallic fill
    drawPath(
        path = applePath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFF8C4),
                Color(0xFFFFD84D),
                Color(0xFFF3A712),
                Color(0xFFC46D08)
            ),
            start = Offset(cx - r * 0.85f, cy - r * 0.90f),
            end = Offset(cx + r * 0.90f, cy + r * 1.05f)
        )
    )

    // Warm inner crown glow from upper-left
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFFFE8).copy(alpha = 0.72f), Color.Transparent),
            center = Offset(cx - r * 0.34f, cy - r * 0.24f),
            radius = r * 0.78f
        ),
        radius = r * 0.78f,
        center = Offset(cx - r * 0.34f, cy - r * 0.24f)
    )

    // Crisp dark-bronze outer rim so it pops clearly against bright biomes
    drawPath(
        path = applePath,
        color = Color(0xFF7D4300),
        style = Stroke(width = (r * 0.13f).coerceAtLeast(1.2f), join = StrokeJoin.Round)
    )

    // Thin inner champagne specular rim along left lobe
    drawArc(
        color = Color(0xFFFFFDE0).copy(alpha = 0.86f),
        startAngle = 192f,
        sweepAngle = 56f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.80f, cy - r * 0.60f),
        size = Size(r * 1.56f, r * 1.44f),
        style = Stroke(width = r * 0.14f, cap = StrokeCap.Round)
    )

    // Small lower-right warm bounce highlight
    drawCircle(
        color = Color(0xFFFFE57F).copy(alpha = 0.75f),
        radius = r * 0.13f,
        center = Offset(cx + r * 0.42f, cy + r * 0.48f)
    )

    // Curved bronze stem
    val stemPath = Path().apply {
        moveTo(cx, cy - r * 0.56f)
        quadraticTo(cx + r * 0.04f, cy - r * 0.98f, cx + r * 0.22f, cy - r * 1.18f)
    }
    drawPath(
        path = stemPath,
        color = Color(0xFF6B3E16),
        style = Stroke(width = (r * 0.15f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
    )

    // Regal emerald-gold leaf
    val leafPath = Path().apply {
        moveTo(cx + r * 0.06f, cy - r * 0.86f)
        quadraticTo(cx + r * 0.56f, cy - r * 1.24f, cx + r * 0.82f, cy - r * 0.88f)
        quadraticTo(cx + r * 0.46f, cy - r * 0.62f, cx + r * 0.06f, cy - r * 0.86f)
        close()
    }
    drawPath(
        path = leafPath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFF09C), Color(0xFF7BE079)),
            start = Offset(cx + r * 0.1f, cy - r * 1.0f),
            end = Offset(cx + r * 0.8f, cy - r * 0.8f)
        )
    )
    drawPath(
        path = leafPath,
        color = Color(0xFF7D4300),
        style = Stroke(width = (r * 0.09f).coerceAtLeast(1f), join = StrokeJoin.Round)
    )

    if (showSparkles) {
        val tw1 = 0.55f + 0.45f * sin(time * 5.0f + phaseOffset)
        val tw2 = 0.55f + 0.45f * sin(time * 4.3f + phaseOffset + 2.1f)
        drawFourPointStar(
            center = Offset(cx - r * 0.56f, cy - r * 0.52f),
            outerR = r * 0.34f * tw1,
            color = Color(0xFFFFFFEE)
        )
        drawFourPointStar(
            center = Offset(cx + r * 0.72f, cy + r * 0.24f),
            outerR = r * 0.24f * tw2,
            color = Color(0xFFFFF2A6)
        )
    }
}

/**
 * Redesigned "Living Prism" Rainbow Apple: notched double-lobed silhouette filled
 * with a rotating multi-stop rainbow gradient so every hue is visible at once,
 * framed by a pearlescent outline, orbiting prismatic ring with twinkling motes,
 * crisp 4-point sparkles, and glowing mint-cyan leaf.
 */
fun DrawScope.drawPrismRainbowApple(
    cx: Float,
    cy: Float,
    radius: Float,
    time: Float,
    phaseOffset: Float = 0f,
    showHalo: Boolean = true,
    showSparkles: Boolean = true
) {
    val r = radius.coerceAtLeast(1f)
    val baseHue = (time * 95f + phaseOffset * 60f) % 360f
    val pulse = 0.86f + 0.14f * sin(time * 3.8f + phaseOffset)

    val rainbowColors = List(7) { i ->
        Color.hsv((baseHue + i * 51.4f) % 360f, 0.80f, 1.0f)
    }

    if (showHalo) {
        // Chromatic aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.hsv(baseHue, 0.55f, 1f).copy(alpha = 0.52f * pulse),
                    Color.hsv((baseHue + 140f) % 360f, 0.70f, 1f).copy(alpha = 0.24f * pulse),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 2.25f
            ),
            radius = r * 2.25f,
            center = Offset(cx, cy)
        )

        // Thin tilted orbiting prism ring + 3 glowing motes
        rotate(degrees = -18f + sin(time * 1.4f + phaseOffset) * 6f, pivot = Offset(cx, cy + r * 0.08f)) {
            drawOval(
                color = Color.White.copy(alpha = 0.58f),
                topLeft = Offset(cx - r * 1.48f, cy - r * 0.42f),
                size = Size(r * 2.96f, r * 1.00f),
                style = Stroke(width = (r * 0.09f).coerceAtLeast(1f))
            )
            for (i in 0 until 3) {
                val theta = time * 2.2f + phaseOffset + i * (2f * PI.toFloat() / 3f)
                val mx = cx + cos(theta) * r * 1.48f
                val my = cy + r * 0.08f + sin(theta) * r * 0.50f
                drawCircle(
                    color = Color.hsv((baseHue + i * 120f) % 360f, 0.72f, 1f),
                    radius = r * 0.16f,
                    center = Offset(mx, my)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = r * 0.07f,
                    center = Offset(mx, my)
                )
            }
        }
    }

    val applePath = buildNotchedApplePath(cx, cy + r * 0.08f, r)

    // Animated diagonal multi-stop spectrum inside the apple
    val angle = (time * 0.9f + phaseOffset)
    val dx = cos(angle) * r * 1.05f
    val dy = sin(angle) * r * 1.05f
    drawPath(
        path = applePath,
        brush = Brush.linearGradient(
            colors = rainbowColors,
            start = Offset(cx - dx, cy + r * 0.08f - dy),
            end = Offset(cx + dx, cy + r * 0.08f + dy)
        )
    )

    // Pearlescent glossy top-left sheen
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.68f), Color.Transparent),
            center = Offset(cx - r * 0.34f, cy - r * 0.24f),
            radius = r * 0.72f
        ),
        radius = r * 0.72f,
        center = Offset(cx - r * 0.34f, cy - r * 0.24f)
    )

    // Crisp pearlescent white rim
    drawPath(
        path = applePath,
        color = Color.White.copy(alpha = 0.92f),
        style = Stroke(width = (r * 0.13f).coerceAtLeast(1.2f), join = StrokeJoin.Round)
    )

    // Delicate inner facet glint
    drawArc(
        color = Color.White.copy(alpha = 0.90f),
        startAngle = 195f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.78f, cy - r * 0.58f),
        size = Size(r * 1.52f, r * 1.40f),
        style = Stroke(width = r * 0.13f, cap = StrokeCap.Round)
    )

    // Stem
    val stemPath = Path().apply {
        moveTo(cx, cy - r * 0.56f)
        quadraticTo(cx + r * 0.04f, cy - r * 0.98f, cx + r * 0.22f, cy - r * 1.18f)
    }
    drawPath(
        path = stemPath,
        color = Color(0xFF473766),
        style = Stroke(width = (r * 0.15f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
    )

    // Glowing mint-cyan prism leaf
    val leafPath = Path().apply {
        moveTo(cx + r * 0.06f, cy - r * 0.86f)
        quadraticTo(cx + r * 0.56f, cy - r * 1.24f, cx + r * 0.82f, cy - r * 0.88f)
        quadraticTo(cx + r * 0.46f, cy - r * 0.62f, cx + r * 0.06f, cy - r * 0.86f)
        close()
    }
    drawPath(
        path = leafPath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFA8FFF5), Color(0xFF7AE1FF), Color(0xFFC5A8FF)),
            start = Offset(cx + r * 0.08f, cy - r * 1.0f),
            end = Offset(cx + r * 0.82f, cy - r * 0.8f)
        )
    )
    drawPath(
        path = leafPath,
        color = Color.White.copy(alpha = 0.85f),
        style = Stroke(width = (r * 0.08f).coerceAtLeast(0.9f), join = StrokeJoin.Round)
    )

    if (showSparkles) {
        val tw1 = 0.55f + 0.45f * sin(time * 5.6f + phaseOffset)
        val tw2 = 0.55f + 0.45f * sin(time * 4.7f + phaseOffset + 1.8f)
        drawFourPointStar(
            center = Offset(cx - r * 0.56f, cy - r * 0.48f),
            outerR = r * 0.35f * tw1,
            color = Color.White
        )
        drawFourPointStar(
            center = Offset(cx + r * 0.64f, cy + r * 0.36f),
            outerR = r * 0.25f * tw2,
            color = Color(0xFFE6FCFF)
        )
    }
}

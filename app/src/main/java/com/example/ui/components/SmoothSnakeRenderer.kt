package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.example.game.GameRenderState
import com.example.model.Direction
import com.example.model.GridPos
import com.example.model.SnakeSkin
import com.example.survival.model.ArmorMaterialTier
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalRenderState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

fun DrawScope.drawSmoothGridSnake(
    state: GameRenderState,
    skin: SnakeSkin,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    val segments = state.snakeSegments
    if (segments.isEmpty()) return
    val prev = state.prevSnakeSegments
    val t = state.moveProgress.coerceIn(0f, 1f)
    val camX = state.cameraX
    val camY = state.cameraY
    val rainbowActive = skin.isRainbow || state.activeEffects.rainbowRemainingSec > 0f

    val spinePoints = buildGridSpineScreenPoints(
        segments = segments,
        prev = prev,
        moveProgress = t,
        halfW = halfW,
        halfH = halfH,
        camX = camX,
        camY = camY,
        cell = cell
    )
    if (spinePoints.isEmpty()) return

    val headScreen = spinePoints.first()
    val headWorld = run {
        val c = segments.first()
        val p = prev.firstOrNull() ?: c
        Offset(p.x + (c.x - p.x) * t, p.y + (c.y - p.y) * t)
    }

    var nearestAppleWorld: Offset? = null
    var nearestDist = Float.MAX_VALUE
    for (apple in state.apples) {
        val d = hypot(apple.pos.x - headWorld.x, apple.pos.y - headWorld.y)
        if (d < nearestDist) {
            nearestDist = d
            nearestAppleWorld = Offset(apple.pos.x.toFloat(), apple.pos.y.toFloat())
        }
    }
    val lookTargetScreen = if (nearestAppleWorld != null && nearestDist < 5.5f) {
        Offset(
            halfW + (nearestAppleWorld.x - camX) * cell,
            halfH + (nearestAppleWorld.y - camY) * cell
        )
    } else null

    val mouthOpenAmt = if (nearestDist < 2.25f) {
        (1f - ((nearestDist - 0.5f) / 1.75f)).coerceIn(0f, 1f)
    } else 0f

    val headAngleDeg = when {
        spinePoints.size >= 2 -> {
            val neck = spinePoints[1]
            val dx = headScreen.x - neck.x
            val dy = headScreen.y - neck.y
            if (hypot(dx, dy) > 1f) {
                atan2(dy, dx) * 180f / PI.toFloat()
            } else {
                directionToAngleDeg(state.direction)
            }
        }
        else -> directionToAngleDeg(state.direction)
    }

    val smoothPath = buildRoundedPolylinePath(spinePoints, cornerRadiusPx = cell * 0.40f)
    val tubeWidth = cell * 0.72f

    drawSmoothTubePath(
        path = smoothPath,
        headScreen = headScreen,
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = rainbowActive,
        elapsedTime = state.elapsedTime,
        armorTrimColor = null
    )

    drawSmoothSnakeHead(
        headCenter = headScreen,
        angleDeg = headAngleDeg,
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = rainbowActive,
        elapsedTime = state.elapsedTime,
        lookTargetScreen = lookTargetScreen,
        mouthOpenAmt = mouthOpenAmt
    )
}

fun DrawScope.drawSmoothSurvivalSnake(
    state: SurvivalRenderState,
    skin: SnakeSkin,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    val pts = state.snakePoints
    if (pts.isEmpty()) return
    val camX = state.cameraX
    val camY = state.cameraY
    val screenPts = pts.map { p ->
        Offset(halfW + (p.x - camX) * cell, halfH + (p.y - camY) * cell)
    }
    val headWorld = pts.first()
    val headScreen = screenPts.first()

    var nearestTargetWorld: Offset? = null
    var nearestDist = Float.MAX_VALUE
    for (node in state.visibleNodes) {
        val isFoodTarget = node.type == ResourceNodeType.APPLE_DROP ||
            node.type == ResourceNodeType.BERRY_BUSH ||
            node.type == ResourceNodeType.CARROT_PATCH ||
            node.type == ResourceNodeType.MUSHROOM_PICK ||
            node.type == ResourceNodeType.GLOW_MUSHROOM_PICK
        if (!node.looted && isFoodTarget) {
            val d = hypot(node.gx - headWorld.x, node.gy - headWorld.y)
            if (d < nearestDist) {
                nearestDist = d
                nearestTargetWorld = Offset(node.gx.toFloat(), node.gy.toFloat())
            }
        }
    }
    val lookTargetScreen = if (nearestTargetWorld != null && nearestDist < 5.5f) {
        Offset(
            halfW + (nearestTargetWorld.x - camX) * cell,
            halfH + (nearestTargetWorld.y - camY) * cell
        )
    } else null

    val mouthOpenAmt = if (nearestDist < 2.2f) {
        (1f - ((nearestDist - 0.5f) / 1.7f)).coerceIn(0f, 1f)
    } else 0f

    val smoothPath = buildContinuousSplinePath(screenPts)
    val growthBoost = if (state.growthAnimTimer > 0f) {
        0.08f * abs(sin(state.growthAnimTimer * 10f))
    } else 0f
    val tubeWidth = cell * (0.70f + growthBoost)
    val armorTier: ArmorMaterialTier? = state.equipmentBonuses.dominantArmorTier
    val headAngleDeg = state.headAngleRad * 180f / PI.toFloat()

    drawSmoothTubePath(
        path = smoothPath,
        headScreen = headScreen,
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = skin.isRainbow,
        elapsedTime = state.elapsedTime,
        armorTrimColor = armorTier?.trimColor
    )

    drawSmoothSnakeHead(
        headCenter = headScreen,
        angleDeg = headAngleDeg,
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = skin.isRainbow,
        elapsedTime = state.elapsedTime,
        lookTargetScreen = lookTargetScreen,
        mouthOpenAmt = mouthOpenAmt
    )
}

fun DrawScope.drawSmoothPreviewSnake(
    points: List<Offset>,
    headAngleDeg: Float,
    cell: Float,
    skin: SnakeSkin,
    elapsedTime: Float,
    lookTarget: Offset? = null,
    mouthOpenAmt: Float = 0f
) {
    if (points.isEmpty()) return
    val path = buildContinuousSplinePath(points)
    val tubeWidth = cell * 0.72f
    drawSmoothTubePath(
        path = path,
        headScreen = points.first(),
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = skin.isRainbow,
        elapsedTime = elapsedTime,
        armorTrimColor = null
    )
    drawSmoothSnakeHead(
        headCenter = points.first(),
        angleDeg = headAngleDeg,
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = skin.isRainbow,
        elapsedTime = elapsedTime,
        lookTargetScreen = lookTarget,
        mouthOpenAmt = mouthOpenAmt
    )
}

private fun DrawScope.drawSmoothTubePath(
    path: Path,
    headScreen: Offset,
    tubeWidth: Float,
    cell: Float,
    skin: SnakeSkin,
    rainbowActive: Boolean,
    elapsedTime: Float,
    armorTrimColor: Color?
) {
    val dropShadowStroke = Stroke(
        width = tubeWidth * 1.02f,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    val rimColor = armorTrimColor ?: darkenColor(skin.bodyEndColor, 0.76f)
    val rimStroke = Stroke(
        width = tubeWidth * if (armorTrimColor != null) 1.12f else 1.06f,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    val bodyStroke = Stroke(
        width = tubeWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    val glossStroke = Stroke(
        width = tubeWidth * 0.24f,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    // 1. Soft ground drop shadow
    translate(left = cell * 0.03f, top = cell * 0.08f) {
        drawPath(
            path = path,
            color = Color.Black.copy(alpha = 0.15f),
            style = dropShadowStroke
        )
    }

    // 2. Subtle outer rim / armor trim
    drawPath(
        path = path,
        color = rimColor,
        style = rimStroke
    )

    // 3. Seamless gradient or rainbow body along path length
    val measure = PathMeasure()
    measure.setPath(path, false)
    val totalLen = measure.length
    if (totalLen <= 1f) {
        val c = if (rainbowActive) Color.hsv((elapsedTime * 140f) % 360f, 0.72f, 0.96f) else skin.headColor
        drawCircle(c, tubeWidth * 0.5f, headScreen)
    } else if (!rainbowActive && skin.headColor == skin.bodyStartColor && skin.bodyStartColor == skin.bodyEndColor) {
        drawPath(path = path, color = skin.bodyStartColor, style = bodyStroke)
    } else {
        val sliceCount = 26
        val slicePath = Path()
        for (idx in sliceCount - 1 downTo 0) {
            val startFrac = idx.toFloat() / sliceCount.toFloat()
            val endFrac = (idx + 1).toFloat() / sliceCount.toFloat()
            // Slight overlap prevents hairline seams between slices
            val d0 = (totalLen * (startFrac - 0.015f)).coerceAtLeast(0f)
            val d1 = (totalLen * (endFrac + 0.015f)).coerceAtMost(totalLen)
            slicePath.reset()
            measure.getSegment(d0, d1, slicePath, true)

            val ratio = (startFrac + endFrac) * 0.5f
            val color = if (rainbowActive) {
                val hue = ((elapsedTime * 145f + ratio * 300f) % 360f)
                Color.hsv(hue, 0.72f, 0.96f)
            } else if (ratio < 0.18f) {
                lerpColorSmooth(skin.headColor, skin.bodyStartColor, ratio / 0.18f)
            } else {
                lerpColorSmooth(skin.bodyStartColor, skin.bodyEndColor, (ratio - 0.18f) / 0.82f)
            }
            drawPath(path = slicePath, color = color, style = bodyStroke)
        }
    }

    // 4. Glossy "wet" sheen highlight along the upper ridge
    translate(left = 0f, top = -tubeWidth * 0.17f) {
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.22f),
            style = glossStroke
        )
    }
}

private fun DrawScope.drawSmoothSnakeHead(
    headCenter: Offset,
    angleDeg: Float,
    tubeWidth: Float,
    cell: Float,
    skin: SnakeSkin,
    rainbowActive: Boolean,
    elapsedTime: Float,
    lookTargetScreen: Offset?,
    mouthOpenAmt: Float
) {
    val headColor = if (rainbowActive) {
        Color.hsv((elapsedTime * 145f) % 360f, 0.72f, 0.96f)
    } else {
        skin.headColor
    }
    val rimColor = darkenColor(headColor, 0.76f)
    val nostrilColor = darkenColor(headColor, 0.50f)
    val headR = tubeWidth * 0.56f

    // Precompute pupil offset toward target in local rotated frame
    val pupilMaxShift = cell * 0.042f
    val localLookOffset = if (lookTargetScreen != null) {
        val dx = lookTargetScreen.x - headCenter.x
        val dy = lookTargetScreen.y - headCenter.y
        val dist = hypot(dx, dy)
        if (dist > 2f) {
            val worldAngle = atan2(dy, dx)
            val relRad = worldAngle - (angleDeg * PI.toFloat() / 180f)
            Offset(cos(relRad) * pupilMaxShift, sin(relRad) * pupilMaxShift)
        } else {
            Offset(pupilMaxShift * 0.7f, 0f)
        }
    } else {
        Offset(pupilMaxShift * 0.75f, 0f)
    }

    rotate(degrees = angleDeg, pivot = headCenter) {
        // 1. Flickering red forked tongue (hidden when mouth opens wide)
        val tongueCycle = elapsedTime % 2.9f
        val tongueOut = if (mouthOpenAmt < 0.25f && tongueCycle < 0.45f) {
            sin((tongueCycle / 0.45f) * PI.toFloat())
        } else 0f

        if (tongueOut > 0.05f) {
            val baseStart = Offset(headCenter.x + headR * 0.78f, headCenter.y)
            val forkMid = Offset(headCenter.x + headR * 0.85f + cell * 0.24f * tongueOut, headCenter.y)
            val tipSpread = cell * 0.08f * tongueOut
            val tipLen = cell * 0.11f * tongueOut
            val tongueStroke = Stroke(width = cell * 0.055f, cap = StrokeCap.Round)
            val tongueColor = Color(0xFFEA4858)
            drawLine(tongueColor, baseStart, forkMid, strokeWidth = tongueStroke.width, cap = StrokeCap.Round)
            drawLine(
                tongueColor,
                forkMid,
                Offset(forkMid.x + tipLen, forkMid.y - tipSpread),
                strokeWidth = cell * 0.042f,
                cap = StrokeCap.Round
            )
            drawLine(
                tongueColor,
                forkMid,
                Offset(forkMid.x + tipLen, forkMid.y + tipSpread),
                strokeWidth = cell * 0.042f,
                cap = StrokeCap.Round
            )
        }

        // 2. Rounded head base + slight snout elongation
        val snoutCenter = Offset(headCenter.x + headR * 0.18f, headCenter.y)
        drawCircle(rimColor, headR * 1.04f, snoutCenter)
        drawCircle(headColor, headR, snoutCenter)

        // Subtle head highlight
        drawCircle(
            color = Color.White.copy(alpha = 0.20f),
            radius = headR * 0.42f,
            center = Offset(snoutCenter.x - headR * 0.10f, snoutCenter.y - headR * 0.24f)
        )

        // 3. Cute animated open mouth when approaching apple
        if (mouthOpenAmt > 0.05f) {
            val mouthX = snoutCenter.x + headR * 0.42f
            val mouthH = headR * 0.98f * mouthOpenAmt
            val mouthW = headR * 0.72f * mouthOpenAmt
            drawOval(
                color = Color(0xFF14224D),
                topLeft = Offset(mouthX - mouthW * 0.35f, headCenter.y - mouthH * 0.5f),
                size = Size(mouthW, mouthH)
            )
            drawOval(
                color = Color(0xFFE86A82),
                topLeft = Offset(mouthX - mouthW * 0.22f, headCenter.y - mouthH * 0.22f),
                size = Size(mouthW * 0.52f, mouthH * 0.44f)
            )
        } else {
            // 4. Tiny snout nostrils when mouth is closed
            val nostrilX = snoutCenter.x + headR * 0.56f
            val nostrilSpread = headR * 0.25f
            drawCircle(nostrilColor, cell * 0.028f, Offset(nostrilX, headCenter.y - nostrilSpread))
            drawCircle(nostrilColor, cell * 0.028f, Offset(nostrilX, headCenter.y + nostrilSpread))
        }

        // 5. Bulging Google-style eyes
        val eyeForward = -headR * 0.02f
        val eyeSpread = headR * 0.56f
        val socketR = cell * 0.205f
        val whiteR = cell * 0.155f
        val pupilR = cell * 0.082f
        val glintR = cell * 0.028f

        val eye1 = Offset(headCenter.x + eyeForward, headCenter.y - eyeSpread)
        val eye2 = Offset(headCenter.x + eyeForward, headCenter.y + eyeSpread)

        // Outer head-colored eye bumps
        drawCircle(rimColor, socketR * 1.05f, eye1)
        drawCircle(rimColor, socketR * 1.05f, eye2)
        drawCircle(headColor, socketR, eye1)
        drawCircle(headColor, socketR, eye2)

        // White eyeballs
        drawCircle(Color.White, whiteR, eye1)
        drawCircle(Color.White, whiteR, eye2)

        // Expressive tracking pupils + catchlights
        val p1 = eye1 + localLookOffset
        val p2 = eye2 + localLookOffset
        drawCircle(skin.eyeColor, pupilR, p1)
        drawCircle(skin.eyeColor, pupilR, p2)
        drawCircle(Color.White, glintR, p1 - Offset(pupilR * 0.35f, pupilR * 0.35f))
        drawCircle(Color.White, glintR, p2 - Offset(pupilR * 0.35f, pupilR * 0.35f))
    }
}

private fun buildGridSpineScreenPoints(
    segments: List<GridPos>,
    prev: List<GridPos>,
    moveProgress: Float,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float
): List<Offset> {
    val n = segments.size
    if (n == 0) return emptyList()

    val interpWorld = ArrayList<Offset>(n)
    for (i in 0 until n) {
        val cur = segments[i]
        val prv = prev.getOrElse(i) { cur }
        val wx = prv.x + (cur.x - prv.x) * moveProgress
        val wy = prv.y + (cur.y - prv.y) * moveProgress
        interpWorld.add(Offset(wx, wy))
    }

    val expandedWorld = ArrayList<Offset>(n * 2)
    expandedWorld.add(interpWorld[0])
    for (i in 1 until n) {
        val prevPt = interpWorld[i - 1]
        val curPt = interpWorld[i]
        val corner = segments[i]
        val dx = abs(prevPt.x - curPt.x)
        val dy = abs(prevPt.y - curPt.y)
        // When moving around a 90-degree turn, keep the true corner cell vertex so body bends around the corner instead of cutting diagonally
        if (dx > 0.02f && dy > 0.02f && dx < 1.5f && dy < 1.5f) {
            val cornerOffset = Offset(corner.x.toFloat(), corner.y.toFloat())
            if (hypot(cornerOffset.x - prevPt.x, cornerOffset.y - prevPt.y) > 0.02f &&
                hypot(cornerOffset.x - curPt.x, cornerOffset.y - curPt.y) > 0.02f
            ) {
                expandedWorld.add(cornerOffset)
            }
        }
        expandedWorld.add(curPt)
    }

    val screenPts = ArrayList<Offset>(expandedWorld.size)
    for (w in expandedWorld) {
        val sx = halfW + (w.x - camX) * cell
        val sy = halfH + (w.y - camY) * cell
        val pt = Offset(sx, sy)
        if (screenPts.isEmpty() || hypot(pt.x - screenPts.last().x, pt.y - screenPts.last().y) > 0.75f) {
            screenPts.add(pt)
        }
    }
    return screenPts
}

private fun buildRoundedPolylinePath(points: List<Offset>, cornerRadiusPx: Float): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return path
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }

    for (i in 1 until points.size - 1) {
        val a = points[i - 1]
        val b = points[i]
        val c = points[i + 1]
        val lenAB = hypot(b.x - a.x, b.y - a.y)
        val lenBC = hypot(c.x - b.x, c.y - b.y)
        if (lenAB < 0.5f || lenBC < 0.5f) {
            path.lineTo(b.x, b.y)
            continue
        }
        val ux = (b.x - a.x) / lenAB
        val uy = (b.y - a.y) / lenAB
        val vx = (c.x - b.x) / lenBC
        val vy = (c.y - b.y) / lenBC
        val dot = ux * vx + uy * vy

        if (dot > 0.992f) {
            path.lineTo(b.x, b.y)
        } else {
            val d = min(cornerRadiusPx, min(lenAB, lenBC) * 0.48f)
            val inX = b.x - ux * d
            val inY = b.y - uy * d
            val outX = b.x + vx * d
            val outY = b.y + vy * d
            path.lineTo(inX, inY)
            path.quadraticTo(b.x, b.y, outX, outY)
        }
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}

private fun buildContinuousSplinePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return path
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 1 until points.size - 1) {
        val p = points[i]
        val next = points[i + 1]
        val midX = (p.x + next.x) * 0.5f
        val midY = (p.y + next.y) * 0.5f
        path.quadraticTo(p.x, p.y, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}

private fun directionToAngleDeg(dir: Direction): Float = when (dir) {
    Direction.RIGHT -> 0f
    Direction.DOWN -> 90f
    Direction.LEFT -> 180f
    Direction.UP -> -90f
}

private fun darkenColor(c: Color, factor: Float): Color = Color(
    red = (c.red * factor).coerceIn(0f, 1f),
    green = (c.green * factor).coerceIn(0f, 1f),
    blue = (c.blue * factor).coerceIn(0f, 1f),
    alpha = c.alpha
)

private fun lerpColorSmooth(a: Color, b: Color, t: Float): Color {
    val clamped = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * clamped,
        green = a.green + (b.green - a.green) * clamped,
        blue = a.blue + (b.blue - a.blue) * clamped,
        alpha = a.alpha + (b.alpha - a.alpha) * clamped
    )
}

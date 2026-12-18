package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.example.game.GameRenderState
import com.example.model.Direction
import com.example.model.GameStatus
import com.example.model.GridPos
import com.example.model.SnakeSkin
import com.example.model.SwallowedFoodPulse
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
    cell: Float,
    smoothHeadAngleDeg: Float? = null
) {
    val segments = state.snakeSegments
    if (segments.isEmpty()) return
    val prev = state.prevSnakeSegments
    val t = state.moveProgress.coerceIn(0f, 1f)
    val camX = state.cameraX
    val camY = state.cameraY
    val rainbowActive = skin.isRainbow || state.activeEffects.rainbowRemainingSec > 0f

    val isCrashing = state.status == GameStatus.CRASHING
    val isGameOver = state.status == GameStatus.GAME_OVER
    val crashProgress = when {
        isCrashing -> (state.crashElapsedSec / 0.85f).coerceIn(0f, 1f)
        isGameOver -> 1f
        else -> 0f
    }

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

    val headAngleDeg = smoothHeadAngleDeg ?: directionToAngleDeg(state.direction)
    val headRad = headAngleDeg * PI.toFloat() / 180f

    // Recoil on crash impact just like Google Snake bump
    val crashRecoilPx = if (isCrashing && crashProgress < 0.45f) {
        -cell * 0.14f * sin((crashProgress / 0.45f) * PI.toFloat())
    } else 0f
    val headScreen = spinePoints.first() + Offset(cos(headRad) * crashRecoilPx, sin(headRad) * crashRecoilPx)
    val adjustedSpine = if (crashRecoilPx != 0f && spinePoints.size >= 2) {
        buildList(spinePoints.size) {
            add(headScreen)
            for (i in 1 until spinePoints.size) add(spinePoints[i])
        }
    } else {
        spinePoints
    }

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
    val lookTargetScreen = if (crashProgress == 0f && nearestAppleWorld != null && nearestDist < 5.5f) {
        Offset(
            halfW + (nearestAppleWorld.x - camX) * cell,
            halfH + (nearestAppleWorld.y - camY) * cell
        )
    } else null

    val mouthOpenAmt = if (crashProgress == 0f && nearestDist < 2.25f) {
        (1f - ((nearestDist - 0.5f) / 1.75f)).coerceIn(0f, 1f)
    } else 0f

    val smoothPath = buildRoundedPolylinePath(adjustedSpine, cornerRadiusPx = cell * 0.44f)
    val tubeWidth = cell * 0.72f

    drawSmoothTubePath(
        path = smoothPath,
        headScreen = headScreen,
        tailScreen = adjustedSpine.last(),
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = rainbowActive,
        elapsedTime = state.elapsedTime,
        armorTrimColor = null,
        swallowedPulses = state.swallowedPulses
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
        mouthOpenAmt = mouthOpenAmt,
        isDizzy = crashProgress > 0f,
        squashAmount = if (isCrashing && crashProgress < 0.35f) {
            sin((crashProgress / 0.35f) * PI.toFloat()) * 0.14f
        } else 0f
    )

    if (isCrashing) {
        drawGoogleCrashImpactStars(
            center = headScreen + Offset(cos(headRad) * cell * 0.25f, sin(headRad) * cell * 0.25f),
            headAngleDeg = headAngleDeg,
            cell = cell,
            progress = crashProgress
        )
    }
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
        0.05f * abs(sin(state.growthAnimTimer * 8f))
    } else 0f
    val tubeWidth = cell * (0.72f + growthBoost)
    val armorTier: ArmorMaterialTier? = state.equipmentBonuses.dominantArmorTier
    val headAngleDeg = state.headAngleRad * 180f / PI.toFloat()
    val isHurt = state.hurtFlashAlpha > 0.10f

    drawSmoothTubePath(
        path = smoothPath,
        headScreen = headScreen,
        tailScreen = screenPts.last(),
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = skin.isRainbow,
        elapsedTime = state.elapsedTime,
        armorTrimColor = armorTier?.trimColor,
        swallowedPulses = state.swallowedPulses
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
        mouthOpenAmt = mouthOpenAmt,
        isDizzy = isHurt,
        squashAmount = if (isHurt) state.hurtFlashAlpha * 0.10f else 0f
    )

    if (isHurt) {
        val headRad = headAngleDeg * PI.toFloat() / 180f
        val impactProgress = (1f - (state.hurtFlashAlpha / 0.65f)).coerceIn(0f, 1f)
        drawGoogleCrashImpactStars(
            center = headScreen + Offset(cos(headRad) * cell * 0.2f, sin(headRad) * cell * 0.2f),
            headAngleDeg = headAngleDeg,
            cell = cell,
            progress = impactProgress
        )
    }
}

fun DrawScope.drawSmoothPreviewSnake(
    points: List<Offset>,
    headAngleDeg: Float,
    cell: Float,
    skin: SnakeSkin,
    elapsedTime: Float,
    lookTarget: Offset? = null,
    mouthOpenAmt: Float = 0f,
    swallowedPulses: List<SwallowedFoodPulse> = emptyList(),
    crashProgress: Float = 0f
) {
    if (points.isEmpty()) return
    val path = buildContinuousSplinePath(points)
    val tubeWidth = cell * 0.72f
    drawSmoothTubePath(
        path = path,
        headScreen = points.first(),
        tailScreen = points.last(),
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = skin.isRainbow,
        elapsedTime = elapsedTime,
        armorTrimColor = null,
        swallowedPulses = swallowedPulses
    )
    drawSmoothSnakeHead(
        headCenter = points.first(),
        angleDeg = headAngleDeg,
        tubeWidth = tubeWidth,
        cell = cell,
        skin = skin,
        rainbowActive = skin.isRainbow,
        elapsedTime = elapsedTime,
        lookTargetScreen = if (crashProgress > 0f) null else lookTarget,
        mouthOpenAmt = if (crashProgress > 0f) 0f else mouthOpenAmt,
        isDizzy = crashProgress > 0f,
        squashAmount = if (crashProgress in 0.01f..0.4f) {
            sin((crashProgress / 0.4f) * PI.toFloat()) * 0.14f
        } else 0f
    )
    if (crashProgress in 0.01f..0.99f) {
        val headRad = headAngleDeg * PI.toFloat() / 180f
        drawGoogleCrashImpactStars(
            center = points.first() + Offset(cos(headRad) * cell * 0.25f, sin(headRad) * cell * 0.25f),
            headAngleDeg = headAngleDeg,
            cell = cell,
            progress = crashProgress
        )
    }
}

private fun smoothSnakeColorAtFraction(
    frac: Float,
    totalLen: Float,
    cell: Float,
    skin: SnakeSkin,
    rainbowActive: Boolean,
    elapsedTime: Float
): Color {
    val f = frac.coerceIn(0f, 1f)
    return when {
        rainbowActive -> Color.hsv((elapsedTime * 140f + f * 320f) % 360f, 0.72f, 0.96f)
        skin.bandColors.size >= 2 -> {
            val bandStepCount = (totalLen / (cell * 0.90f)).coerceAtLeast(4f)
            val pos = (f * bandStepCount).toInt()
            skin.bandColors[pos % skin.bandColors.size]
        }
        skin.headColor == skin.bodyStartColor && skin.bodyStartColor == skin.bodyEndColor -> skin.headColor
        f < 0.35f -> lerpColorSmooth(skin.headColor, skin.bodyStartColor, f / 0.35f)
        else -> lerpColorSmooth(skin.bodyStartColor, skin.bodyEndColor, (f - 0.35f) / 0.65f)
    }
}

private fun DrawScope.drawSmoothTubePath(
    path: Path,
    headScreen: Offset,
    tailScreen: Offset,
    tubeWidth: Float,
    cell: Float,
    skin: SnakeSkin,
    rainbowActive: Boolean,
    elapsedTime: Float,
    armorTrimColor: Color?,
    swallowedPulses: List<SwallowedFoodPulse>
) {
    val measure = PathMeasure()
    measure.setPath(path, false)
    val totalLen = measure.length
    if (totalLen <= 2f) {
        val col = if (rainbowActive) Color.hsv((elapsedTime * 140f) % 360f, 0.72f, 0.96f) else skin.headColor
        drawCircle(color = Color.Black.copy(alpha = 0.12f), radius = tubeWidth * 0.5f, center = headScreen + Offset(cell * 0.02f, cell * 0.06f))
        if (armorTrimColor != null) {
            drawCircle(color = armorTrimColor, radius = tubeWidth * 0.56f, center = headScreen)
        }
        drawCircle(color = col, radius = tubeWidth * 0.5f, center = headScreen)
        return
    }

    val steps = (totalLen / (cell * 0.18f)).toInt().coerceIn(28, 220)
    val centers = ArrayList<Offset>(steps + 1)
    val tangents = ArrayList<Offset>(steps + 1)
    val radii = FloatArray(steps + 1)
    val baseRadius = tubeWidth * 0.50f

    // Precompute active swallow pulse envelopes once per draw
    val activePulses = if (swallowedPulses.isEmpty()) emptyList() else swallowedPulses.mapNotNull { pulse ->
        val rawT = (elapsedTime - pulse.eatenAtTime) / pulse.durationSec
        if (rawT !in 0f..1f) null
        else {
            val progress = 0.03f + rawT * 0.24f
            val decay = (1f - rawT).coerceIn(0f, 1f)
            val bell = sin(rawT * PI.toFloat()).coerceIn(0f, 1f) * (0.45f + 0.55f * decay)
            progress to bell
        }
    }

    val tailSpanPx = minOf(totalLen * 0.18f, cell * 1.15f)
    val tailStartFrac = (1f - tailSpanPx / totalLen.coerceAtLeast(1f)).coerceIn(0.76f, 0.96f)

    for (i in 0..steps) {
        val frac = i.toFloat() / steps.toFloat()
        val dist = (frac * totalLen).coerceIn(0f, totalLen)
        val pos = measure.getPosition(dist)
        var tan = measure.getTangent(dist)
        val tLen = hypot(tan.x, tan.y)
        tan = if (tLen > 0.001f) Offset(tan.x / tLen, tan.y / tLen) else Offset(1f, 0f)

        // Uniform plump body with a gentle convex taper on the last segment so the tail stays nicely round
        val bodyTaper = 1f - 0.06f * frac
        val tailFactor = if (frac > tailStartFrac) {
            val tf = ((frac - tailStartFrac) / (1f - tailStartFrac).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            1f - 0.28f * (tf * tf)
        } else 1f

        var bulgeMult = 1f
        for ((pCenter, pBell) in activePulses) {
            val dFrac = abs(frac - pCenter)
            if (dFrac < 0.085f) {
                val u = dFrac / 0.085f
                val bump = 0.5f * (1f + cos(u * PI.toFloat()))
                bulgeMult = maxOf(bulgeMult, 1f + 0.26f * pBell * bump)
            }
        }

        centers.add(pos)
        tangents.add(tan)
        radii[i] = (baseRadius * bodyTaper * tailFactor * bulgeMult).coerceAtLeast(cell * 0.16f)
    }

    // Refine corner normals gently where curvature is high to avoid inner crease twists
    val leftPts = ArrayList<Offset>(steps + 1)
    val rightPts = ArrayList<Offset>(steps + 1)
    for (i in 0..steps) {
        val tan = tangents[i]
        val nx = -tan.y
        val ny = tan.x
        val r = radii[i]
        val c = centers[i]
        leftPts.add(Offset(c.x + nx * r, c.y + ny * r))
        rightPts.add(Offset(c.x - nx * r, c.y - ny * r))
    }

    val headCenter = centers.first()
    val headTan = tangents.first()
    val headR = radii.first()
    val headN = Offset(-headTan.y, headTan.x)
    val tailCenter = centers.last()
    val tailTan = tangents.last()
    val tailR = radii.last()
    val tailN = Offset(-tailTan.y, tailTan.x)
    val circleK = 0.5522848f

    // Unified smooth closed vector ribbon silhouette with true semicircular caps
    val ribbonPath = Path().apply {
        moveTo(leftPts[0].x, leftPts[0].y)
        for (i in 1..steps) {
            lineTo(leftPts[i].x, leftPts[i].y)
        }
        // True circular semicircle tail tip cap
        val tailTip = tailCenter + Offset(tailTan.x * tailR, tailTan.y * tailR)
        cubicTo(
            leftPts[steps].x + tailTan.x * tailR * circleK,
            leftPts[steps].y + tailTan.y * tailR * circleK,
            tailTip.x + tailN.x * tailR * circleK,
            tailTip.y + tailN.y * tailR * circleK,
            tailTip.x,
            tailTip.y
        )
        cubicTo(
            tailTip.x - tailN.x * tailR * circleK,
            tailTip.y - tailN.y * tailR * circleK,
            rightPts[steps].x + tailTan.x * tailR * circleK,
            rightPts[steps].y + tailTan.y * tailR * circleK,
            rightPts[steps].x,
            rightPts[steps].y
        )
        for (i in steps - 1 downTo 0) {
            lineTo(rightPts[i].x, rightPts[i].y)
        }
        // True circular semicircle cap behind head joint
        val headCap = headCenter - Offset(headTan.x * headR, headTan.y * headR)
        cubicTo(
            rightPts[0].x - headTan.x * headR * circleK,
            rightPts[0].y - headTan.y * headR * circleK,
            headCap.x - headN.x * headR * circleK,
            headCap.y - headN.y * headR * circleK,
            headCap.x,
            headCap.y
        )
        cubicTo(
            headCap.x + headN.x * headR * circleK,
            headCap.y + headN.y * headR * circleK,
            leftPts[0].x - headTan.x * headR * circleK,
            leftPts[0].y - headTan.y * headR * circleK,
            leftPts[0].x,
            leftPts[0].y
        )
        close()
    }

    // 1. Subtle soft ground shadow beneath entire continuous silhouette
    translate(left = cell * 0.02f, top = cell * 0.06f) {
        drawPath(
            path = ribbonPath,
            color = Color.Black.copy(alpha = 0.12f)
        )
    }

    // 2. Survival Armor Trim (continuous crisp outline along ribbon perimeter)
    if (armorTrimColor != null) {
        drawPath(
            path = ribbonPath,
            color = armorTrimColor,
            style = Stroke(
                width = (tubeWidth * 0.14f).coerceAtLeast(2.2f),
                join = StrokeJoin.Round
            )
        )
    }

    // 3. Fill continuous ribbon clipped cleanly to vector silhouette
    val isUniformSolid = !rainbowActive &&
        skin.bandColors.size < 2 &&
        skin.headColor == skin.bodyStartColor &&
        skin.bodyStartColor == skin.bodyEndColor

    if (isUniformSolid) {
        val solidColor = if (rainbowActive) {
            Color.hsv((elapsedTime * 140f) % 360f, 0.72f, 0.96f)
        } else {
            skin.headColor
        }
        drawPath(path = ribbonPath, color = solidColor)
    } else {
        // Clip to exact vector ribbon so sub-quads and rounded end caps blend seamlessly
        clipPath(ribbonPath) {
            val padExtend = 1.6f
            val quadPath = Path()
            for (i in 0 until steps) {
                val frac = (i + 0.5f) / steps.toFloat()
                val sliceColor = smoothSnakeColorAtFraction(
                    frac = frac,
                    totalLen = totalLen,
                    cell = cell,
                    skin = skin,
                    rainbowActive = rainbowActive,
                    elapsedTime = elapsedTime
                )
                val t0 = tangents[i]
                val t1 = tangents[i + 1]
                val n0 = Offset(-t0.y, t0.x)
                val n1 = Offset(-t1.y, t1.x)
                val r0 = radii[i] * 1.18f
                val r1 = radii[i + 1] * 1.18f
                val startExt = if (i == 0) headR * 1.35f + padExtend else padExtend
                val endExt = if (i == steps - 1) tailR * 1.35f + padExtend else padExtend
                val c0 = centers[i] - Offset(t0.x * startExt, t0.y * startExt)
                val c1 = centers[i + 1] + Offset(t1.x * endExt, t1.y * endExt)

                quadPath.reset()
                quadPath.moveTo(c0.x + n0.x * r0, c0.y + n0.y * r0)
                quadPath.lineTo(c1.x + n1.x * r1, c1.y + n1.y * r1)
                quadPath.lineTo(c1.x - n1.x * r1, c1.y - n1.y * r1)
                quadPath.lineTo(c0.x - n0.x * r0, c0.y - n0.y * r0)
                quadPath.close()
                drawPath(path = quadPath, color = sliceColor)
            }
            // Ensure both semicircular end caps are solidly filled to the outer clip edge
            val tailEndColor = smoothSnakeColorAtFraction(1f, totalLen, cell, skin, rainbowActive, elapsedTime)
            drawCircle(color = tailEndColor, radius = tailR * 1.25f, center = tailCenter)
        }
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
    mouthOpenAmt: Float,
    isDizzy: Boolean,
    squashAmount: Float
) {
    val headColor = if (rainbowActive) {
        Color.hsv((elapsedTime * 140f) % 360f, 0.72f, 0.96f)
    } else {
        skin.headColor
    }
    val nostrilColor = darkenColor(headColor, 0.45f)
    val mouthDarkColor = darkenColor(headColor, 0.32f)
    val headR = tubeWidth * 0.50f

    val pupilMaxShift = cell * 0.044f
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
        Offset(pupilMaxShift * 0.72f, 0f)
    }

    rotate(degrees = angleDeg, pivot = headCenter) {
        // 1. Flickering red forked tongue (hidden when eating or crashed)
        val tongueCycle = elapsedTime % 2.9f
        val tongueOut = if (!isDizzy && mouthOpenAmt < 0.22f && tongueCycle < 0.45f) {
            sin((tongueCycle / 0.45f) * PI.toFloat())
        } else 0f

        if (tongueOut > 0.05f) {
            val baseStart = Offset(headCenter.x + headR * 0.85f, headCenter.y)
            val forkMid = Offset(headCenter.x + headR * 0.92f + cell * 0.24f * tongueOut, headCenter.y)
            val tipSpread = cell * 0.08f * tongueOut
            val tipLen = cell * 0.11f * tongueOut
            val tongueColor = Color(0xFFEA4858)
            drawLine(tongueColor, baseStart, forkMid, strokeWidth = cell * 0.052f, cap = StrokeCap.Round)
            drawLine(
                tongueColor,
                forkMid,
                Offset(forkMid.x + tipLen, forkMid.y - tipSpread),
                strokeWidth = cell * 0.040f,
                cap = StrokeCap.Round
            )
            drawLine(
                tongueColor,
                forkMid,
                Offset(forkMid.x + tipLen, forkMid.y + tipSpread),
                strokeWidth = cell * 0.040f,
                cap = StrokeCap.Round
            )
        }

        // 2. Seamless snout cap matching tube width (with slight squash on crash impact)
        val snoutW = headR * 2f * (1f - squashAmount * 0.5f)
        val snoutH = headR * 2f * (1f + squashAmount)
        val snoutCenter = Offset(headCenter.x + headR * 0.22f, headCenter.y)
        drawOval(
            color = headColor,
            topLeft = Offset(snoutCenter.x - snoutW * 0.5f, snoutCenter.y - snoutH * 0.5f),
            size = Size(snoutW, snoutH)
        )

        // 3. Open wide mouth when approaching apple (matches Google Snake gulp)
        if (mouthOpenAmt > 0.05f) {
            val mouthX = snoutCenter.x + headR * 0.46f
            val mouthH = headR * 1.15f * mouthOpenAmt
            val mouthW = headR * 0.78f * mouthOpenAmt
            drawOval(
                color = mouthDarkColor,
                topLeft = Offset(mouthX - mouthW * 0.42f, headCenter.y - mouthH * 0.5f),
                size = Size(mouthW, mouthH)
            )
            drawOval(
                color = Color(0xFFE86A82),
                topLeft = Offset(mouthX - mouthW * 0.24f, headCenter.y - mouthH * 0.24f),
                size = Size(mouthW * 0.52f, mouthH * 0.48f)
            )
        } else {
            // 4. Tiny snout nostrils
            val nostrilX = snoutCenter.x + headR * 0.58f
            val nostrilSpread = headR * 0.24f
            drawCircle(nostrilColor, cell * 0.026f, Offset(nostrilX, headCenter.y - nostrilSpread))
            drawCircle(nostrilColor, cell * 0.026f, Offset(nostrilX, headCenter.y + nostrilSpread))
        }

        // 5. Google Snake eye sockets (clean flat head-colored bumps + white sclera + pupils / dizzy X)
        val eyeForward = headR * 0.02f
        val eyeSpread = headR * 0.60f
        val socketR = cell * 0.195f
        val whiteR = cell * 0.145f
        val pupilR = cell * 0.078f

        val eye1 = Offset(headCenter.x + eyeForward, headCenter.y - eyeSpread)
        val eye2 = Offset(headCenter.x + eyeForward, headCenter.y + eyeSpread)

        drawCircle(headColor, socketR, eye1)
        drawCircle(headColor, socketR, eye2)
        drawCircle(Color.White, whiteR, eye1)
        drawCircle(Color.White, whiteR, eye2)

        if (isDizzy) {
            // Stunned crossed X-eyes like Google Snake crash
            val r = pupilR * 0.85f
            val strokeW = cell * 0.038f
            val dizzyCol = skin.eyeColor
            for (eye in arrayOf(eye1, eye2)) {
                drawLine(dizzyCol, Offset(eye.x - r, eye.y - r), Offset(eye.x + r, eye.y + r), strokeW, StrokeCap.Round)
                drawLine(dizzyCol, Offset(eye.x - r, eye.y + r), Offset(eye.x + r, eye.y - r), strokeW, StrokeCap.Round)
            }
        } else {
            val p1 = eye1 + localLookOffset
            val p2 = eye2 + localLookOffset
            drawCircle(skin.eyeColor, pupilR, p1)
            drawCircle(skin.eyeColor, pupilR, p2)
        }
    }
}

private fun DrawScope.drawGoogleCrashImpactStars(
    center: Offset,
    headAngleDeg: Float,
    cell: Float,
    progress: Float
) {
    val alpha = (1f - progress * 0.85f).coerceIn(0f, 1f)
    if (alpha <= 0.02f) return
    val easeOut = 1f - (1f - progress) * (1f - progress)
    val starOffsetsDeg = floatArrayOf(-58f, -18f, 20f, 56f, 110f)
    val distScales = floatArrayOf(0.95f, 1.15f, 1.05f, 0.90f, 0.78f)
    val sizes = floatArrayOf(0.22f, 0.27f, 0.20f, 0.24f, 0.18f)

    for (i in starOffsetsDeg.indices) {
        val rad = (headAngleDeg + starOffsetsDeg[i]) * PI.toFloat() / 180f
        val dist = cell * (0.28f + easeOut * 0.85f * distScales[i])
        val pos = center + Offset(cos(rad) * dist, sin(rad) * dist)
        val starR = cell * sizes[i] * (0.65f + 0.55f * sin(progress * PI.toFloat()))
        drawFourPointStar(
            center = pos,
            radius = starR,
            rotationDeg = progress * 90f + i * 25f,
            color = Color.White.copy(alpha = alpha)
        )
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    rotationDeg: Float,
    color: Color
) {
    val innerR = radius * 0.32f
    val starPath = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + innerR, center.y - innerR)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + innerR, center.y + innerR)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - innerR, center.y + innerR)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - innerR, center.y - innerR)
        close()
    }
    rotate(degrees = rotationDeg, pivot = center) {
        drawPath(path = starPath, color = color)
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

    val worldPts = ArrayList<Offset>(n + 1)

    // 1. Interpolated head position (strictly along segment[1] -> segment[0])
    val curHead = segments[0]
    val prevHead = prev.firstOrNull() ?: curHead
    worldPts.add(
        Offset(
            prevHead.x + (curHead.x - prevHead.x) * moveProgress,
            prevHead.y + (curHead.y - prevHead.y) * moveProgress
        )
    )

    // 2. Stationary interior grid vertices so turns NEVER jitter or pop
    for (i in 1 until n - 1) {
        val seg = segments[i]
        worldPts.add(Offset(seg.x.toFloat(), seg.y.toFloat()))
    }

    // 3. Interpolated tail end (preserve corner vertex if tail is rounding a 90-degree turn)
    if (n >= 2) {
        val curTail = segments.last()
        val prevTail = prev.lastOrNull() ?: curTail
        val tailWorld = Offset(
            prevTail.x + (curTail.x - prevTail.x) * moveProgress,
            prevTail.y + (curTail.y - prevTail.y) * moveProgress
        )
        val anchorBeforeTail = segments[n - 2]
        if (abs(tailWorld.x - anchorBeforeTail.x) > 0.005f &&
            abs(tailWorld.y - anchorBeforeTail.y) > 0.005f
        ) {
            worldPts.add(Offset(curTail.x.toFloat(), curTail.y.toFloat()))
        }
        worldPts.add(tailWorld)
    }

    val screenPts = ArrayList<Offset>(worldPts.size)
    for (w in worldPts) {
        val sx = halfW + (w.x - camX) * cell
        val sy = halfH + (w.y - camY) * cell
        val pt = Offset(sx, sy)
        if (screenPts.isEmpty() || hypot(pt.x - screenPts.last().x, pt.y - screenPts.last().y) > 0.05f) {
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
        if (lenAB < 0.25f || lenBC < 0.25f) {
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
            val d = min(cornerRadiusPx, min(lenAB, lenBC) * 0.49f)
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

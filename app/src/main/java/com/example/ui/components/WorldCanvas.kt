package com.example.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.game.GameRenderState
import com.example.model.AppleItem
import com.example.model.AppleType
import com.example.model.BarrierExplosionEvent
import com.example.model.DecorType
import com.example.model.Direction
import com.example.model.GameStatus
import com.example.model.ObstacleType
import com.example.model.SecretItem
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.world.TileData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

@Composable
fun WorldCanvas(
    renderState: GameRenderState,
    skin: SnakeSkin,
    getTile: (Int, Int) -> TileData,
    getVisibleSecrets: (Int, Int, Int, Int) -> List<SecretItem>,
    onDirectionSwipe: (Direction) -> Unit,
    modifier: Modifier = Modifier,
    skinStyle: SnakeRenderStyle = SnakeRenderStyle.SEGMENTED,
    onDoubleTapBarrier: () -> Unit = {}
) {
    val targetAngle = when (renderState.direction) {
        Direction.RIGHT -> 0f
        Direction.DOWN -> 90f
        Direction.LEFT -> 180f
        Direction.UP -> -90f
    }
    val isCrashState = renderState.status == GameStatus.CRASHING || renderState.status == GameStatus.GAME_OVER
    var unwrappedAngle by remember { mutableFloatStateOf(targetAngle) }
    LaunchedEffect(targetAngle, isCrashState) {
        if (isCrashState) {
            unwrappedAngle = targetAngle
        } else {
            var delta = (targetAngle - unwrappedAngle) % 360f
            if (delta > 180f) delta -= 360f
            if (delta < -180f) delta += 360f
            unwrappedAngle += delta
        }
    }
    val smoothHeadAngleDeg by animateFloatAsState(
        targetValue = unwrappedAngle,
        animationSpec = tween(durationMillis = 75),
        label = "head_turn_angle"
    )
    val effectiveHeadAngleDeg = if (isCrashState) targetAngle else smoothHeadAngleDeg

    val latestOnDoubleTapBarrier by rememberUpdatedState(onDoubleTapBarrier)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val initialDeadzonePx = 28.dp.toPx()
                val turnStepPx = 30.dp.toPx()
                val reverseStepPx = 38.dp.toPx()
                val tapSlopPx = 18.dp.toPx()
                var lastTapTimeMs = 0L

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pointerId = down.id
                    val downPos = down.position
                    val downTimeMs = down.uptimeMillis
                    var anchorPos = downPos
                    var lastEmittedDir: Direction? = null
                    var lastTurnTimeMs = 0L
                    var maxDistSq = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        val moveDx = change.position.x - downPos.x
                        val moveDy = change.position.y - downPos.y
                        val distSq = moveDx * moveDx + moveDy * moveDy
                        if (distSq > maxDistSq) maxDistSq = distSq

                        if (!change.pressed) {
                            if (!change.isConsumed &&
                                lastEmittedDir == null &&
                                maxDistSq <= tapSlopPx * tapSlopPx &&
                                (change.uptimeMillis - downTimeMs) <= 260L
                            ) {
                                val upMs = change.uptimeMillis
                                if (lastTapTimeMs != 0L && (upMs - lastTapTimeMs) <= 340L) {
                                    lastTapTimeMs = 0L
                                    latestOnDoubleTapBarrier()
                                } else {
                                    lastTapTimeMs = upMs
                                }
                            }
                            break
                        }
                        if (change.isConsumed) break

                        val dx = change.position.x - anchorPos.x
                        val dy = change.position.y - anchorPos.y
                        val absX = abs(dx)
                        val absY = abs(dy)
                        val minReq = if (lastEmittedDir == null) initialDeadzonePx else turnStepPx

                        if (absX >= minReq || absY >= minReq) {
                            // Require clear axis dominance (1.3x) so diagonal wobble never triggers noisy turns
                            val candidateDir = when {
                                absX > absY * 1.3f -> if (dx > 0f) Direction.RIGHT else Direction.LEFT
                                absY > absX * 1.3f -> if (dy > 0f) Direction.DOWN else Direction.UP
                                else -> null
                            }
                            if (candidateDir != null) {
                                val now = change.uptimeMillis
                                if (candidateDir == lastEmittedDir) {
                                    // Keep anchor moving with finger along active travel direction
                                    anchorPos = change.position
                                } else {
                                    val isReverse = lastEmittedDir?.isOpposite(candidateDir) == true
                                    val requiredAxisDist = if (isReverse) reverseStepPx else minReq
                                    val minDelayMs = if (isReverse) 130L else 80L
                                    val axisDelta = if (candidateDir.dx != 0) absX else absY
                                    if (axisDelta >= requiredAxisDist && (lastTurnTimeMs == 0L || now - lastTurnTimeMs >= minDelayMs)) {
                                        onDirectionSwipe(candidateDir)
                                        lastEmittedDir = candidateDir
                                        lastTurnTimeMs = now
                                        anchorPos = change.position
                                    }
                                }
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        val cellSize = min(size.width, size.height) / 13.5f
        val shakeMag = if (renderState.status == GameStatus.CRASHING && renderState.crashElapsedSec < 0.28f) {
            val decay = 1f - (renderState.crashElapsedSec / 0.28f)
            cellSize * 0.14f * decay
        } else 0f
        val shakeX = if (shakeMag > 0f) sin(renderState.crashElapsedSec * 95f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0f) cos(renderState.crashElapsedSec * 110f) * shakeMag * 0.7f else 0f
        val halfW = size.width * 0.5f + shakeX
        val halfH = size.height * 0.5f + shakeY

        val camX = renderState.cameraX
        val camY = renderState.cameraY

        val minGx = floor(camX - halfW / cellSize).toInt() - 1
        val maxGx = ceil(camX + halfW / cellSize).toInt() + 1
        val minGy = floor(camY - halfH / cellSize).toInt() - 1
        val maxGy = ceil(camY + halfH / cellSize).toInt() + 1

        // 1. Crisp checkerboard tiles & flat ground decor
        for (gy in minGy..maxGy) {
            val screenY = halfH + (gy - camY) * cellSize - cellSize * 0.5f
            for (gx in minGx..maxGx) {
                val screenX = halfW + (gx - camX) * cellSize - cellSize * 0.5f
                val tile = getTile(gx, gy)
                drawRect(
                    color = Color(tile.tileArgb()),
                    topLeft = Offset(screenX, screenY),
                    size = Size(cellSize + 0.8f, cellSize + 0.8f)
                )
                if (tile.decor != DecorType.NONE) {
                    drawClassicTileDecor(tile, screenX, screenY, cellSize, renderState.elapsedTime)
                }
            }
        }

        // 2. World Secrets
        val secrets = getVisibleSecrets(minGx, maxGx, minGy, maxGy)
        for (secret in secrets) {
            val sx = halfW + (secret.pos.x - camX) * cellSize
            val sy = halfH + (secret.pos.y - camY) * cellSize
            drawSecret(secret, sx, sy, cellSize, renderState.elapsedTime)
        }

        // 3. Obstacles
        for (gy in minGy..maxGy) {
            val cy = halfH + (gy - camY) * cellSize
            for (gx in minGx..maxGx) {
                val tile = getTile(gx, gy)
                if (tile.obstacle != ObstacleType.NONE) {
                    val cx = halfW + (gx - camX) * cellSize
                    drawClassicObstacle(tile.obstacle, cx, cy, cellSize, renderState.elapsedTime, tile.decorVariant)
                }
            }
        }

        // 4. Apples
        for (apple in renderState.apples) {
            if (apple.pos.x in minGx..maxGx && apple.pos.y in minGy..maxGy) {
                val ax = halfW + (apple.pos.x - camX) * cellSize
                val ay = halfH + (apple.pos.y - camY) * cellSize
                drawClassicApple(apple, ax, ay, cellSize, renderState.elapsedTime)
            }
        }

        // 5. Snake (smoothly interpolated from tail to head)
        if (skinStyle == SnakeRenderStyle.SMOOTH_GOOGLE) {
            drawSmoothGridSnake(
                state = renderState,
                skin = skin,
                halfW = halfW,
                halfH = halfH,
                cell = cellSize,
                smoothHeadAngleDeg = effectiveHeadAngleDeg
            )
        } else {
            drawClassicSegmentedSnake(renderState, skin, halfW, halfH, cellSize)
        }

        // 6. Energy Barrier shield directly in front of snake head
        if (renderState.barrierActiveRemainingSec > 0f && renderState.status == GameStatus.PLAYING) {
            val head = renderState.snakeSegments.firstOrNull()
            val prevHead = renderState.prevSnakeSegments.firstOrNull() ?: head
            if (head != null && prevHead != null) {
                val t = renderState.moveProgress.coerceIn(0f, 1f)
                val wx = prevHead.x + (head.x - prevHead.x) * t
                val wy = prevHead.y + (head.y - prevHead.y) * t
                val headSx = halfW + (wx - camX) * cellSize
                val headSy = halfH + (wy - camY) * cellSize
                drawEnergyBarrierShield(
                    headPos = Offset(headSx, headSy),
                    angleDeg = effectiveHeadAngleDeg,
                    cell = cellSize,
                    time = renderState.elapsedTime,
                    spawnProgress = renderState.barrierSpawnProgress,
                    remainingSec = renderState.barrierActiveRemainingSec
                )
            }
        }

        // 7. Barrier 3x3 destruction shockwaves & shards
        for (explosion in renderState.barrierExplosions) {
            drawBarrierExplosion(
                explosion = explosion,
                halfW = halfW,
                halfH = halfH,
                camX = camX,
                camY = camY,
                cell = cellSize
            )
        }

        // 8. Floating particles (biome atmosphere & collection bursts)
        for (p in renderState.particles) {
            val px = halfW + (p.worldX - camX) * cellSize
            val py = halfH + (p.worldY - camY) * cellSize
            val progress = (p.life / p.maxLife).coerceIn(0f, 1f)
            val fade = if (progress < 0.2f) progress / 0.2f else 1f - ((progress - 0.2f) / 0.8f)
            drawCircle(
                color = p.color.copy(alpha = (p.alpha * fade).coerceIn(0f, 1f)),
                radius = p.radius * cellSize,
                center = Offset(px, py)
            )
        }
    }
}

internal fun DrawScope.drawClassicTileDecor(
    tile: TileData,
    left: Float,
    top: Float,
    cell: Float,
    time: Float
) {
    val cx = left + cell * 0.5f
    val cy = top + cell * 0.5f
    val v = tile.decorVariant
    when (tile.decor) {
        DecorType.GRASS_TUFT -> {
            val c = Color(0xFF69A864).copy(alpha = 0.62f)
            drawRoundRect(
                color = c,
                topLeft = Offset(cx - cell * 0.14f, cy - cell * 0.05f),
                size = Size(cell * 0.08f, cell * 0.22f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
            drawRoundRect(
                color = c,
                topLeft = Offset(cx + cell * 0.04f, cy - cell * 0.12f),
                size = Size(cell * 0.08f, cell * 0.26f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
        }
        DecorType.FLOWER -> {
            val petalColor = if (v > 0.5f) Color(0xFFFFD1DC) else Color(0xFFFFF4B8)
            val r = cell * 0.075f
            drawCircle(petalColor, r, Offset(cx - r, cy))
            drawCircle(petalColor, r, Offset(cx + r, cy))
            drawCircle(petalColor, r, Offset(cx, cy - r))
            drawCircle(petalColor, r, Offset(cx, cy + r))
            drawCircle(Color(0xFFF5B841), r * 0.7f, Offset(cx, cy))
        }
        DecorType.SAND_PATCH -> {
            drawRoundRect(
                color = Color(0xFFD69A42).copy(alpha = 0.38f),
                topLeft = Offset(left + cell * 0.15f, cy - cell * 0.05f),
                size = Size(cell * 0.7f, cell * 0.1f),
                cornerRadius = CornerRadius(cell * 0.05f)
            )
        }
        DecorType.GLOW_PLANT -> {
            val pulse = 0.65f + 0.35f * sin(time * 2.5f + v * 6f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFC594FF).copy(alpha = 0.38f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.48f
                ),
                radius = cell * 0.48f,
                center = Offset(cx, cy)
            )
            drawCircle(Color(0xFFD8B5FF), cell * 0.11f, Offset(cx - cell * 0.07f, cy))
            drawCircle(Color(0xFFA876FF), cell * 0.09f, Offset(cx + cell * 0.08f, cy + cell * 0.05f))
        }
        DecorType.SNOW_PATCH -> {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.55f),
                topLeft = Offset(left + cell * 0.18f, top + cell * 0.25f),
                size = Size(cell * 0.64f, cell * 0.45f),
                cornerRadius = CornerRadius(cell * 0.2f)
            )
        }
        DecorType.ICE_LAKE -> {
            drawRoundRect(
                color = Color(0xFF77C9EE).copy(alpha = 0.55f),
                topLeft = Offset(left + cell * 0.06f, top + cell * 0.06f),
                size = Size(cell * 0.88f, cell * 0.88f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.70f),
                start = Offset(left + cell * 0.25f, top + cell * 0.35f),
                end = Offset(left + cell * 0.48f, top + cell * 0.20f),
                strokeWidth = cell * 0.05f
            )
        }
        DecorType.EMBER_PATCH -> {
            val pulse = 0.7f + 0.3f * sin(time * 3f + v * 8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF863B).copy(alpha = 0.45f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.48f
                ),
                radius = cell * 0.48f,
                center = Offset(cx, cy)
            )
            drawCircle(Color(0xFFFFBC66).copy(alpha = 0.72f), cell * 0.10f, Offset(cx, cy))
        }
        DecorType.CLOUD_PATCH -> {
            val bob = sin(time * 1.4f + v * 6f) * cell * 0.03f
            val puffScale = 0.85f + v * 0.3f
            drawCircle(Color(0xFFD6EEF8).copy(alpha = 0.72f), cell * 0.21f * puffScale, Offset(cx - cell * 0.14f, cy + cell * 0.03f + bob))
            drawCircle(Color(0xFFD6EEF8).copy(alpha = 0.70f), cell * 0.19f * puffScale, Offset(cx + cell * 0.15f, cy + cell * 0.02f + bob))
            drawCircle(Color.White.copy(alpha = 0.84f), cell * 0.25f * puffScale, Offset(cx, cy - cell * 0.05f + bob))
        }
        DecorType.GLOW_MUSHROOM -> {
            val pulse = 0.7f + 0.3f * sin(time * 2.4f + v * 6.5f)
            val capColor = if (v > 0.5f) Color(0xFFFF6EBB) else Color(0xFFC272F5)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(capColor.copy(alpha = 0.42f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.48f
                ),
                radius = cell * 0.48f,
                center = Offset(cx, cy)
            )
            drawRoundRect(
                color = Color(0xFFFCEEF6),
                topLeft = Offset(cx - cell * 0.05f, cy),
                size = Size(cell * 0.10f, cell * 0.16f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
            drawRoundRect(
                color = capColor,
                topLeft = Offset(cx - cell * 0.15f, cy - cell * 0.12f),
                size = Size(cell * 0.30f, cell * 0.16f),
                cornerRadius = CornerRadius(cell * 0.10f)
            )
            drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.03f, Offset(cx - cell * 0.05f, cy - cell * 0.06f))
        }
        DecorType.GLOW_MINERAL -> {
            val pulse = 0.72f + 0.28f * sin(time * 2.8f + v * 5.2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF56F2E8).copy(alpha = 0.40f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.46f
                ),
                radius = cell * 0.46f,
                center = Offset(cx, cy)
            )
            drawCircle(Color(0xFF42E2D8), cell * 0.10f, Offset(cx - cell * 0.06f, cy + cell * 0.03f))
            drawCircle(Color(0xFF9EFFF9), cell * 0.07f, Offset(cx + cell * 0.08f, cy - cell * 0.05f))
        }
        DecorType.FALLEN_LEAVES -> {
            val c1 = if (v > 0.5f) Color(0xFFD95829) else Color(0xFFEBA834)
            val c2 = Color(0xFFC4432B)
            drawRoundRect(
                color = c1.copy(alpha = 0.82f),
                topLeft = Offset(cx - cell * 0.22f, cy - cell * 0.14f),
                size = Size(cell * 0.14f, cell * 0.09f),
                cornerRadius = CornerRadius(cell * 0.05f)
            )
            drawRoundRect(
                color = c2.copy(alpha = 0.78f),
                topLeft = Offset(cx + cell * 0.04f, cy + cell * 0.06f),
                size = Size(cell * 0.14f, cell * 0.09f),
                cornerRadius = CornerRadius(cell * 0.05f)
            )
            drawRoundRect(
                color = Color(0xFFF5BE49).copy(alpha = 0.78f),
                topLeft = Offset(cx - cell * 0.04f, cy - cell * 0.02f),
                size = Size(cell * 0.11f, cell * 0.08f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
        }
        DecorType.SMALL_MUSHROOM -> {
            drawRoundRect(
                color = Color(0xFFF3E4CE),
                topLeft = Offset(cx - cell * 0.04f, cy + cell * 0.01f),
                size = Size(cell * 0.08f, cell * 0.13f),
                cornerRadius = CornerRadius(cell * 0.03f)
            )
            drawRoundRect(
                color = if (v > 0.5f) Color(0xFFC95A3A) else Color(0xFFD9873E),
                topLeft = Offset(cx - cell * 0.13f, cy - cell * 0.08f),
                size = Size(cell * 0.26f, cell * 0.13f),
                cornerRadius = CornerRadius(cell * 0.08f)
            )
        }
        DecorType.SWAMP_PUDDLE -> {
            val ripple = 0.55f + 0.45f * sin(time * 2.1f + v * 7f)
            // Murky bog water puddle with mossy shore
            drawRoundRect(
                color = Color(0xFF42592B).copy(alpha = 0.50f),
                topLeft = Offset(left + cell * 0.08f, top + cell * 0.12f),
                size = Size(cell * 0.84f, cell * 0.76f),
                cornerRadius = CornerRadius(cell * 0.34f)
            )
            drawRoundRect(
                color = Color(0xFF284336).copy(alpha = 0.78f),
                topLeft = Offset(left + cell * 0.14f, top + cell * 0.18f),
                size = Size(cell * 0.72f, cell * 0.64f),
                cornerRadius = CornerRadius(cell * 0.28f)
            )
            // Lily pad
            drawCircle(
                color = Color(0xFF5D9442),
                radius = cell * 0.13f,
                center = Offset(cx - cell * 0.10f, cy - cell * 0.04f)
            )
            drawCircle(
                color = Color(0xFF284336),
                radius = cell * 0.04f,
                center = Offset(cx - cell * 0.04f, cy - cell * 0.04f)
            )
            // Subtle water bubble
            drawCircle(
                color = Color(0xFF88D482).copy(alpha = 0.48f * ripple),
                radius = cell * (0.04f + 0.02f * ripple),
                center = Offset(cx + cell * 0.14f, cy + cell * 0.10f)
            )
        }
        DecorType.TOXIC_GLOW_PLANT -> {
            val sway = sin(time * 2.2f + v * 5.8f) * cell * 0.03f
            // Cattail reeds + subtle marsh spore
            drawLine(
                color = Color(0xFF4F7836),
                start = Offset(cx - cell * 0.10f, cy + cell * 0.22f),
                end = Offset(cx - cell * 0.13f + sway, cy - cell * 0.18f),
                strokeWidth = cell * 0.055f,
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = Color(0xFF6B4828),
                topLeft = Offset(cx - cell * 0.16f + sway, cy - cell * 0.18f),
                size = Size(cell * 0.07f, cell * 0.12f),
                cornerRadius = CornerRadius(cell * 0.03f)
            )
            drawLine(
                color = Color(0xFF5E8C3E),
                start = Offset(cx + cell * 0.08f, cy + cell * 0.22f),
                end = Offset(cx + cell * 0.12f + sway * 0.8f, cy - cell * 0.12f),
                strokeWidth = cell * 0.05f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color(0xFF8BE872).copy(alpha = 0.55f),
                radius = cell * 0.06f,
                center = Offset(cx + cell * 0.06f, cy + cell * 0.06f)
            )
        }
        DecorType.LAVENDER_PATCH -> {
            // Lush Provence lavender hedgerow with swaying spikes and golden florets
            val sway = sin(time * 1.9f + v * 6.2f) * cell * 0.025f
            val baseLeaf = Color(0xFF6B8E58).copy(alpha = 0.85f)
            drawOval(
                color = baseLeaf,
                topLeft = Offset(cx - cell * 0.28f, cy + cell * 0.02f),
                size = Size(cell * 0.56f, cell * 0.24f)
            )
            val stalks = listOf(-0.18f to 0.26f, -0.06f to 0.34f, 0.07f to 0.32f, 0.18f to 0.24f)
            for ((idx, pair) in stalks.withIndex()) {
                val (ox, h) = pair
                val sx = cx + cell * ox
                drawLine(
                    color = Color(0xFF5E824D),
                    start = Offset(sx, cy + cell * 0.14f),
                    end = Offset(sx + sway * (0.7f + idx * 0.15f), cy - cell * (h - 0.10f)),
                    strokeWidth = cell * 0.042f,
                    cap = StrokeCap.Round
                )
                val tipX = sx + sway * (0.8f + idx * 0.15f)
                val tipY = cy - cell * (h - 0.08f)
                val col = if ((idx + (v * 3).toInt()) % 2 == 0) Color(0xFF8B5CE6) else Color(0xFFB48CF8)
                drawCircle(col, cell * 0.062f, Offset(tipX, tipY + cell * 0.08f))
                drawCircle(Color(0xFFCFAFFC), cell * 0.056f, Offset(tipX, tipY + cell * 0.02f))
                drawCircle(Color(0xFFEBD9FF), cell * 0.044f, Offset(tipX, tipY - cell * 0.04f))
            }
        }
        DecorType.LAVENDER_FLOWER -> {
            val sway = sin(time * 2.1f + v * 5.4f) * cell * 0.02f
            drawCircle(Color(0xFF6E925B).copy(alpha = 0.80f), cell * 0.11f, Offset(cx, cy + cell * 0.12f))
            // Warm Provence blossoms + tiny sunlit butterfly glint
            val petal = if (v > 0.5f) Color(0xFFB07FF5) else Color(0xFFD5A6FF)
            val fx = cx + sway
            val fy = cy - cell * 0.04f
            val r = cell * 0.072f
            drawCircle(petal, r, Offset(fx - r * 0.9f, fy))
            drawCircle(petal, r, Offset(fx + r * 0.9f, fy))
            drawCircle(petal, r, Offset(fx, fy - r * 0.9f))
            drawCircle(petal, r, Offset(fx, fy + r * 0.9f))
            drawCircle(Color(0xFFFFE078), r * 0.65f, Offset(fx, fy))
            if (v > 0.65f) {
                val flutter = sin(time * 4.5f + v * 10f) * cell * 0.03f
                drawCircle(Color(0xFFFFF3B0).copy(alpha = 0.82f), cell * 0.035f, Offset(fx + cell * 0.16f, fy - cell * 0.14f + flutter))
            }
        }
        DecorType.DARK_GLOW_PLANT -> {
            val pulse = 0.58f + 0.42f * sin(time * 2.1f + v * 6f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF8AA8D6).copy(alpha = 0.34f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.44f
                ),
                radius = cell * 0.44f,
                center = Offset(cx, cy)
            )
            drawCircle(Color(0xFFA9C3EB).copy(alpha = 0.85f), cell * 0.075f, Offset(cx - cell * 0.05f, cy))
            drawCircle(Color(0xFF7591BC).copy(alpha = 0.80f), cell * 0.06f, Offset(cx + cell * 0.08f, cy + cell * 0.06f))
        }
        DecorType.ANCIENT_TILE -> {
            drawRoundRect(
                color = Color(0x33FFFFFF),
                topLeft = Offset(left + cell * 0.10f, top + cell * 0.10f),
                size = Size(cell * 0.80f, cell * 0.80f),
                cornerRadius = CornerRadius(cell * 0.10f)
            )
            drawRoundRect(
                color = Color(0x28000000),
                topLeft = Offset(left + cell * 0.18f, top + cell * 0.18f),
                size = Size(cell * 0.64f, cell * 0.64f),
                cornerRadius = CornerRadius(cell * 0.06f)
            )
        }
        DecorType.SAKURA_PETALS -> {
            val p1 = Color(0xFFFFA1C5).copy(alpha = 0.85f)
            val p2 = Color(0xFFFFFFFF).copy(alpha = 0.80f)
            drawCircle(p1, cell * 0.055f, Offset(cx - cell * 0.16f, cy - cell * 0.08f))
            drawCircle(p2, cell * 0.045f, Offset(cx + cell * 0.12f, cy - cell * 0.10f))
            drawCircle(p1, cell * 0.050f, Offset(cx + cell * 0.04f, cy + cell * 0.14f))
        }
        DecorType.KOI_POND -> {
            drawRoundRect(
                color = Color(0xFF8CD6F2).copy(alpha = 0.68f),
                topLeft = Offset(left + cell * 0.08f, top + cell * 0.08f),
                size = Size(cell * 0.84f, cell * 0.84f),
                cornerRadius = CornerRadius(cell * 0.28f)
            )
            // Soft pink blossom floating on water + tiny golden koi accent
            drawCircle(Color(0xFFFFA8CC), cell * 0.07f, Offset(cx + cell * 0.14f, cy - cell * 0.12f))
            drawRoundRect(
                color = Color(0xFFFF9843),
                topLeft = Offset(cx - cell * 0.18f, cy + cell * 0.04f),
                size = Size(cell * 0.16f, cell * 0.08f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
        }
        DecorType.SEA_ANEMONE -> {
            val pulse = 0.72f + 0.28f * sin(time * 2.5f + v * 6f)
            val glow = Color(0xFFFF8F7A)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glow.copy(alpha = 0.36f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.44f
                ),
                radius = cell * 0.44f,
                center = Offset(cx, cy)
            )
            drawCircle(Color(0xFFFF7A66), cell * 0.085f, Offset(cx - cell * 0.07f, cy))
            drawCircle(Color(0xFFFFB86B), cell * 0.07f, Offset(cx + cell * 0.08f, cy - cell * 0.05f))
            drawCircle(Color(0xFF5CE8D8), cell * 0.06f, Offset(cx, cy + cell * 0.09f))
        }
        DecorType.BUBBLE_VENT -> {
            val bubble = 0.6f + 0.4f * sin(time * 3f + v * 6f)
            drawRoundRect(
                color = Color(0xFF39B5A8).copy(alpha = 0.42f),
                topLeft = Offset(left + cell * 0.14f, top + cell * 0.14f),
                size = Size(cell * 0.72f, cell * 0.72f),
                cornerRadius = CornerRadius(cell * 0.30f)
            )
            drawCircle(Color.White.copy(alpha = 0.75f * bubble), cell * 0.06f, Offset(cx - cell * 0.08f, cy - cell * 0.05f))
            drawCircle(Color.White.copy(alpha = 0.60f), cell * 0.045f, Offset(cx + cell * 0.12f, cy + cell * 0.08f))
        }
        DecorType.HONEY_PUDDLE -> {
            drawRoundRect(
                color = Color(0xFFE09119).copy(alpha = 0.48f),
                topLeft = Offset(left + cell * 0.10f, top + cell * 0.14f),
                size = Size(cell * 0.80f, cell * 0.72f),
                cornerRadius = CornerRadius(cell * 0.32f)
            )
            drawCircle(Color(0xFFFFF1A8).copy(alpha = 0.65f), cell * 0.07f, Offset(cx - cell * 0.12f, cy - cell * 0.08f))
        }
        DecorType.HEX_TILE -> {
            val hexPath = Path().apply {
                val r = cell * 0.30f
                moveTo(cx, cy - r)
                lineTo(cx + r * 0.86f, cy - r * 0.5f)
                lineTo(cx + r * 0.86f, cy + r * 0.5f)
                lineTo(cx, cy + r)
                lineTo(cx - r * 0.86f, cy + r * 0.5f)
                lineTo(cx - r * 0.86f, cy - r * 0.5f)
                close()
            }
            drawPath(hexPath, color = Color(0xFFD98B1C).copy(alpha = 0.32f))
        }
        DecorType.NONE -> Unit
    }
}

internal fun DrawScope.drawClassicObstacle(
    type: ObstacleType,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    variant: Float
) {
    // Soft ground contact shadow tucked naturally beneath the object base (no heavy dark pad/ring)
    drawOval(
        color = Color.Black.copy(alpha = 0.14f),
        topLeft = Offset(cx - cell * 0.29f, cy + cell * 0.16f),
        size = Size(cell * 0.58f, cell * 0.20f)
    )

    val outlineColor = Color(0xA60F1419)
    val outlineStroke = Stroke(width = (cell * 0.048f).coerceAtLeast(1.2f), join = StrokeJoin.Round, cap = StrokeCap.Round)

    when (type) {
        ObstacleType.PLAIN_TREE -> {
            drawRoundRect(
                color = Color(0xFF8B6B52),
                topLeft = Offset(cx - cell * 0.08f, cy + cell * 0.05f),
                size = Size(cell * 0.16f, cell * 0.26f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(cx - cell * 0.08f, cy + cell * 0.05f),
                size = Size(cell * 0.16f, cell * 0.26f),
                cornerRadius = CornerRadius(cell * 0.04f),
                style = outlineStroke
            )
            drawRoundRect(
                color = Color(0xFF5FA673),
                topLeft = Offset(cx - cell * 0.34f, cy - cell * 0.38f),
                size = Size(cell * 0.68f, cell * 0.60f),
                cornerRadius = CornerRadius(cell * 0.24f)
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(cx - cell * 0.34f, cy - cell * 0.38f),
                size = Size(cell * 0.68f, cell * 0.60f),
                cornerRadius = CornerRadius(cell * 0.24f),
                style = outlineStroke
            )
            drawCircle(
                color = Color(0xFF7BC48E),
                radius = cell * 0.16f,
                center = Offset(cx - cell * 0.1f, cy - cell * 0.16f)
            )
        }
        ObstacleType.CACTUS -> {
            val green = Color(0xFF59A86A)
            drawRoundRect(
                color = green,
                topLeft = Offset(cx - cell * 0.13f, cy - cell * 0.36f),
                size = Size(cell * 0.26f, cell * 0.68f),
                cornerRadius = CornerRadius(cell * 0.12f)
            )
            drawRoundRect(
                color = green,
                topLeft = Offset(cx - cell * 0.30f, cy - cell * 0.18f),
                size = Size(cell * 0.18f, cell * 0.12f),
                cornerRadius = CornerRadius(cell * 0.06f)
            )
            drawRoundRect(
                color = green,
                topLeft = Offset(cx + cell * 0.12f, cy - cell * 0.06f),
                size = Size(cell * 0.18f, cell * 0.12f),
                cornerRadius = CornerRadius(cell * 0.06f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.13f, cy - cell * 0.36f), Size(cell * 0.26f, cell * 0.68f), CornerRadius(cell * 0.12f), style = outlineStroke)
            drawRoundRect(outlineColor, Offset(cx - cell * 0.30f, cy - cell * 0.18f), Size(cell * 0.18f, cell * 0.12f), CornerRadius(cell * 0.06f), style = outlineStroke)
            drawRoundRect(outlineColor, Offset(cx + cell * 0.12f, cy - cell * 0.06f), Size(cell * 0.18f, cell * 0.12f), CornerRadius(cell * 0.06f), style = outlineStroke)
        }
        ObstacleType.DESERT_ROCK -> {
            drawRoundRect(
                color = Color(0xFFC2905B),
                topLeft = Offset(cx - cell * 0.33f, cy - cell * 0.25f),
                size = Size(cell * 0.66f, cell * 0.54f),
                cornerRadius = CornerRadius(cell * 0.2f)
            )
            drawRoundRect(
                color = Color(0xFFD6A874),
                topLeft = Offset(cx - cell * 0.22f, cy - cell * 0.18f),
                size = Size(cell * 0.35f, cell * 0.22f),
                cornerRadius = CornerRadius(cell * 0.1f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.33f, cy - cell * 0.25f), Size(cell * 0.66f, cell * 0.54f), CornerRadius(cell * 0.2f), style = outlineStroke)
        }
        ObstacleType.ENCHANTED_TREE -> {
            val glow = 0.7f + 0.3f * sin(time * 2.2f + variant * 6f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFB380FF).copy(alpha = 0.35f * glow), Color.Transparent),
                    center = Offset(cx, cy - cell * 0.06f),
                    radius = cell * 0.65f
                ),
                radius = cell * 0.65f,
                center = Offset(cx, cy - cell * 0.06f)
            )
            drawRoundRect(
                color = Color(0xFF5E4775),
                topLeft = Offset(cx - cell * 0.08f, cy + cell * 0.05f),
                size = Size(cell * 0.16f, cell * 0.25f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.08f, cy + cell * 0.05f), Size(cell * 0.16f, cell * 0.25f), CornerRadius(cell * 0.04f), style = outlineStroke)
            drawRoundRect(
                color = Color(0xFF8E5CD9),
                topLeft = Offset(cx - cell * 0.33f, cy - cell * 0.36f),
                size = Size(cell * 0.66f, cell * 0.56f),
                cornerRadius = CornerRadius(cell * 0.25f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.33f, cy - cell * 0.36f), Size(cell * 0.66f, cell * 0.56f), CornerRadius(cell * 0.25f), style = outlineStroke)
            drawCircle(Color(0xFFCFA8FF), cell * 0.13f, Offset(cx - cell * 0.08f, cy - cell * 0.16f))
        }
        ObstacleType.ICE_CRYSTAL -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF9EE4FF).copy(alpha = 0.35f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.55f
                ),
                radius = cell * 0.55f,
                center = Offset(cx, cy)
            )
            val path = Path().apply {
                moveTo(cx, cy - cell * 0.38f)
                lineTo(cx + cell * 0.28f, cy - cell * 0.04f)
                lineTo(cx + cell * 0.18f, cy + cell * 0.32f)
                lineTo(cx - cell * 0.20f, cy + cell * 0.32f)
                lineTo(cx - cell * 0.28f, cy - cell * 0.04f)
                close()
            }
            drawPath(path, color = Color(0xFF54B5E6))
            drawPath(path, color = outlineColor, style = outlineStroke)
            drawCircle(Color.White.copy(alpha = 0.65f), cell * 0.09f, Offset(cx - cell * 0.07f, cy - cell * 0.12f))
        }
        ObstacleType.VOLCANIC_ROCK -> {
            drawRoundRect(
                color = Color(0xFF2B1C20),
                topLeft = Offset(cx - cell * 0.34f, cy - cell * 0.30f),
                size = Size(cell * 0.68f, cell * 0.62f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.34f, cy - cell * 0.30f), Size(cell * 0.68f, cell * 0.62f), CornerRadius(cell * 0.18f), style = outlineStroke)
            drawLine(
                color = Color(0xFFFF783B),
                start = Offset(cx - cell * 0.15f, cy - cell * 0.12f),
                end = Offset(cx + cell * 0.14f, cy + cell * 0.12f),
                strokeWidth = cell * 0.06f
            )
        }
        ObstacleType.SKY_PILLAR -> {
            val bob = sin(time * 2.0f + variant * 5f) * cell * 0.045f
            drawCircle(Color(0xFFE0F7FA).copy(alpha = 0.80f), cell * 0.22f, Offset(cx - cell * 0.14f, cy + cell * 0.14f))
            drawCircle(Color(0xFFE0F7FA).copy(alpha = 0.76f), cell * 0.20f, Offset(cx + cell * 0.14f, cy + cell * 0.14f))
            val monolith = Path().apply {
                moveTo(cx, cy - cell * 0.42f + bob)
                lineTo(cx + cell * 0.26f, cy - cell * 0.08f + bob)
                lineTo(cx + cell * 0.18f, cy + cell * 0.24f + bob)
                lineTo(cx - cell * 0.18f, cy + cell * 0.24f + bob)
                lineTo(cx - cell * 0.26f, cy - cell * 0.08f + bob)
                close()
            }
            drawPath(monolith, Color(0xFF5DC7C2))
            drawPath(monolith, outlineColor, style = outlineStroke)
            drawCircle(Color(0xFFEFFFFE), cell * 0.11f, Offset(cx - cell * 0.05f, cy - cell * 0.14f + bob))
        }
        ObstacleType.GIANT_MUSHROOM -> {
            val scale = 0.88f + variant * 0.22f
            val capColor = when {
                variant < 0.33f -> Color(0xFFD94A94)
                variant < 0.66f -> Color(0xFFA652C9)
                else -> Color(0xFFE05C7A)
            }
            val glow = 0.72f + 0.28f * sin(time * 2.1f + variant * 5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(capColor.copy(alpha = 0.26f * glow), Color.Transparent),
                    center = Offset(cx, cy - cell * 0.08f),
                    radius = cell * 0.62f * scale
                ),
                radius = cell * 0.62f * scale,
                center = Offset(cx, cy - cell * 0.08f)
            )
            drawRoundRect(
                color = Color(0xFFFCEEF6),
                topLeft = Offset(cx - cell * 0.11f * scale, cy - cell * 0.02f),
                size = Size(cell * 0.22f * scale, cell * 0.34f * scale),
                cornerRadius = CornerRadius(cell * 0.08f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.11f * scale, cy - cell * 0.02f), Size(cell * 0.22f * scale, cell * 0.34f * scale), CornerRadius(cell * 0.08f), style = outlineStroke)
            drawRoundRect(
                color = capColor,
                topLeft = Offset(cx - cell * 0.38f * scale, cy - cell * 0.36f * scale),
                size = Size(cell * 0.76f * scale, cell * 0.40f * scale),
                cornerRadius = CornerRadius(cell * 0.24f * scale)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.38f * scale, cy - cell * 0.36f * scale), Size(cell * 0.76f * scale, cell * 0.40f * scale), CornerRadius(cell * 0.24f * scale), style = outlineStroke)
            drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.06f * scale, Offset(cx - cell * 0.16f * scale, cy - cell * 0.20f * scale))
            drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.05f * scale, Offset(cx + cell * 0.14f * scale, cy - cell * 0.15f * scale))
            drawCircle(Color.White.copy(alpha = 0.80f), cell * 0.04f * scale, Offset(cx + cell * 0.02f, cy - cell * 0.26f * scale))
        }
        ObstacleType.HUGE_CRYSTAL -> {
            val glow = 0.75f + 0.25f * sin(time * 2.5f + variant * 6f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF42E2D8).copy(alpha = 0.42f * glow), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = cell * 0.68f
                ),
                radius = cell * 0.68f,
                center = Offset(cx, cy)
            )
            val leftShard = Path().apply {
                moveTo(cx - cell * 0.24f, cy - cell * 0.22f)
                lineTo(cx - cell * 0.06f, cy + cell * 0.02f)
                lineTo(cx - cell * 0.14f, cy + cell * 0.30f)
                lineTo(cx - cell * 0.34f, cy + cell * 0.18f)
                close()
            }
            drawPath(leftShard, Color(0xFF28A4B8))
            drawPath(leftShard, outlineColor, style = outlineStroke)

            val spire = Path().apply {
                moveTo(cx + cell * 0.02f, cy - cell * 0.42f)
                lineTo(cx + cell * 0.30f, cy - cell * 0.05f)
                lineTo(cx + cell * 0.20f, cy + cell * 0.34f)
                lineTo(cx - cell * 0.18f, cy + cell * 0.34f)
                lineTo(cx - cell * 0.24f, cy - cell * 0.08f)
                close()
            }
            drawPath(spire, Color(0xFF4BE6DC))
            drawPath(spire, outlineColor, style = outlineStroke)
            drawCircle(Color(0xFFD6FFFC).copy(alpha = 0.80f), cell * 0.08f, Offset(cx - cell * 0.04f, cy - cell * 0.18f))
        }
        ObstacleType.CAVE_FORMATION -> {
            drawRoundRect(
                color = Color(0xFF394D63),
                topLeft = Offset(cx - cell * 0.34f, cy - cell * 0.26f),
                size = Size(cell * 0.68f, cell * 0.56f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.34f, cy - cell * 0.26f), Size(cell * 0.68f, cell * 0.56f), CornerRadius(cell * 0.18f), style = outlineStroke)
            drawRoundRect(
                color = Color(0xFF516E8A),
                topLeft = Offset(cx - cell * 0.20f, cy - cell * 0.36f),
                size = Size(cell * 0.38f, cell * 0.42f),
                cornerRadius = CornerRadius(cell * 0.14f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.20f, cy - cell * 0.36f), Size(cell * 0.38f, cell * 0.42f), CornerRadius(cell * 0.14f), style = outlineStroke)
            drawCircle(Color(0xFF70EFE6).copy(alpha = 0.72f), cell * 0.055f, Offset(cx + cell * 0.10f, cy + cell * 0.05f))
        }
        ObstacleType.AUTUMN_TREE -> {
            val canopy = when {
                variant < 0.35f -> Color(0xFFC94422)
                variant < 0.70f -> Color(0xFFDE7021)
                else -> Color(0xFFE6A325)
            }
            val highlight = if (variant < 0.35f) Color(0xFFF27B4B) else Color(0xFFFFD166)
            drawRoundRect(
                color = Color(0xFF7A5238),
                topLeft = Offset(cx - cell * 0.08f, cy + cell * 0.05f),
                size = Size(cell * 0.16f, cell * 0.26f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.08f, cy + cell * 0.05f), Size(cell * 0.16f, cell * 0.26f), CornerRadius(cell * 0.04f), style = outlineStroke)
            drawRoundRect(
                color = canopy,
                topLeft = Offset(cx - cell * 0.34f, cy - cell * 0.38f),
                size = Size(cell * 0.68f, cell * 0.60f),
                cornerRadius = CornerRadius(cell * 0.24f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.34f, cy - cell * 0.38f), Size(cell * 0.68f, cell * 0.60f), CornerRadius(cell * 0.24f), style = outlineStroke)
            drawCircle(highlight, cell * 0.15f, Offset(cx - cell * 0.10f, cy - cell * 0.16f))
        }
        ObstacleType.SWAMP_WILLOW -> {
            drawRoundRect(
                color = Color(0xFF284336).copy(alpha = 0.78f),
                topLeft = Offset(cx - cell * 0.42f, cy + cell * 0.04f),
                size = Size(cell * 0.84f, cell * 0.36f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            val rootColor = Color(0xFF564733)
            drawLine(rootColor, Offset(cx, cy + cell * 0.02f), Offset(cx - cell * 0.28f, cy + cell * 0.30f), cell * 0.08f, StrokeCap.Round)
            drawLine(rootColor, Offset(cx, cy + cell * 0.02f), Offset(cx + cell * 0.28f, cy + cell * 0.30f), cell * 0.08f, StrokeCap.Round)
            drawRoundRect(
                color = rootColor,
                topLeft = Offset(cx - cell * 0.09f, cy - cell * 0.08f),
                size = Size(cell * 0.18f, cell * 0.34f),
                cornerRadius = CornerRadius(cell * 0.05f)
            )
            drawRoundRect(
                color = Color(0xFF3E6630),
                topLeft = Offset(cx - cell * 0.38f, cy - cell * 0.40f),
                size = Size(cell * 0.76f, cell * 0.52f),
                cornerRadius = CornerRadius(cell * 0.26f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.38f, cy - cell * 0.40f), Size(cell * 0.76f, cell * 0.52f), CornerRadius(cell * 0.26f), style = outlineStroke)
            drawRoundRect(
                color = Color(0xFF5A8A3E),
                topLeft = Offset(cx - cell * 0.28f, cy - cell * 0.34f),
                size = Size(cell * 0.56f, cell * 0.34f),
                cornerRadius = CornerRadius(cell * 0.18f)
            )
            val vineColor = Color(0xFF7CB046).copy(alpha = 0.88f)
            drawRoundRect(vineColor, Offset(cx - cell * 0.28f, cy - cell * 0.06f), Size(cell * 0.07f, cell * 0.26f), CornerRadius(cell * 0.03f))
            drawRoundRect(vineColor, Offset(cx - cell * 0.14f, cy - cell * 0.02f), Size(cell * 0.06f, cell * 0.22f), CornerRadius(cell * 0.03f))
            drawRoundRect(vineColor, Offset(cx + cell * 0.19f, cy - cell * 0.05f), Size(cell * 0.07f, cell * 0.25f), CornerRadius(cell * 0.03f))
        }
        ObstacleType.LAVENDER_CYPRESS -> {
            if (variant > 0.66f) {
                drawRoundRect(
                    color = Color(0xFFBEB2C9),
                    topLeft = Offset(cx - cell * 0.24f, cy + cell * 0.02f),
                    size = Size(cell * 0.48f, cell * 0.26f),
                    cornerRadius = CornerRadius(cell * 0.08f)
                )
                drawRoundRect(outlineColor, Offset(cx - cell * 0.24f, cy + cell * 0.02f), Size(cell * 0.48f, cell * 0.26f), CornerRadius(cell * 0.08f), style = outlineStroke)
                drawRoundRect(
                    color = Color(0xFF9C8EAD),
                    topLeft = Offset(cx - cell * 0.28f, cy - cell * 0.02f),
                    size = Size(cell * 0.56f, cell * 0.10f),
                    cornerRadius = CornerRadius(cell * 0.05f)
                )
                drawCircle(Color(0xFF7B52C7), cell * 0.20f, Offset(cx, cy - cell * 0.14f))
                drawCircle(outlineColor, cell * 0.20f, Offset(cx, cy - cell * 0.14f), style = outlineStroke)
                drawCircle(Color(0xFFA87CF5), cell * 0.14f, Offset(cx - cell * 0.08f, cy - cell * 0.18f))
                drawCircle(Color(0xFFD5B6FF), cell * 0.10f, Offset(cx + cell * 0.08f, cy - cell * 0.22f))
            } else {
                drawRoundRect(
                    color = Color(0xFF6B4F43),
                    topLeft = Offset(cx - cell * 0.065f, cy + cell * 0.08f),
                    size = Size(cell * 0.13f, cell * 0.24f),
                    cornerRadius = CornerRadius(cell * 0.04f)
                )
                val spireColor = if (variant < 0.33f) Color(0xFF47695E) else Color(0xFF554A8A)
                val tierMid = if (variant < 0.33f) Color(0xFF5D8776) else Color(0xFF7761B5)
                val tierTop = if (variant < 0.33f) Color(0xFF81B09A) else Color(0xFFA992E6)
                val outerSpire = Path().apply {
                    moveTo(cx, cy - cell * 0.46f)
                    quadraticTo(cx + cell * 0.26f, cy - cell * 0.10f, cx + cell * 0.20f, cy + cell * 0.16f)
                    lineTo(cx - cell * 0.20f, cy + cell * 0.16f)
                    quadraticTo(cx - cell * 0.26f, cy - cell * 0.10f, cx, cy - cell * 0.46f)
                    close()
                }
                drawPath(outerSpire, spireColor)
                drawPath(outerSpire, outlineColor, style = outlineStroke)
                drawOval(
                    color = tierMid,
                    topLeft = Offset(cx - cell * 0.15f, cy - cell * 0.30f),
                    size = Size(cell * 0.30f, cell * 0.38f)
                )
                drawCircle(tierTop, cell * 0.085f, Offset(cx - cell * 0.04f, cy - cell * 0.25f))
                drawCircle(Color(0xFFCBA6FF), cell * 0.045f, Offset(cx + cell * 0.09f, cy + cell * 0.06f))
            }
        }
        ObstacleType.DEAD_TREE -> {
            val bark = Color(0xFF4B4F5C)
            drawRoundRect(
                color = bark,
                topLeft = Offset(cx - cell * 0.08f, cy - cell * 0.28f),
                size = Size(cell * 0.16f, cell * 0.60f),
                cornerRadius = CornerRadius(cell * 0.05f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.08f, cy - cell * 0.28f), Size(cell * 0.16f, cell * 0.60f), CornerRadius(cell * 0.05f), style = outlineStroke)
            drawLine(
                color = bark,
                start = Offset(cx, cy - cell * 0.06f),
                end = Offset(cx - cell * 0.26f, cy - cell * 0.30f),
                strokeWidth = cell * 0.09f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = bark,
                start = Offset(cx, cy - cell * 0.12f),
                end = Offset(cx + cell * 0.24f, cy - cell * 0.32f),
                strokeWidth = cell * 0.08f,
                cap = StrokeCap.Round
            )
            drawCircle(Color(0xFF7A8B9E).copy(alpha = 0.65f), cell * 0.05f, Offset(cx - cell * 0.26f, cy - cell * 0.30f))
        }
        ObstacleType.RUINED_STONE -> {
            drawRoundRect(
                color = Color(0xFF565E6E),
                topLeft = Offset(cx - cell * 0.32f, cy - cell * 0.30f),
                size = Size(cell * 0.64f, cell * 0.60f),
                cornerRadius = CornerRadius(cell * 0.12f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.32f, cy - cell * 0.30f), Size(cell * 0.64f, cell * 0.60f), CornerRadius(cell * 0.12f), style = outlineStroke)
            drawRoundRect(
                color = Color(0xFF737E94),
                topLeft = Offset(cx - cell * 0.24f, cy - cell * 0.22f),
                size = Size(cell * 0.38f, cell * 0.24f),
                cornerRadius = CornerRadius(cell * 0.08f)
            )
            drawLine(
                color = Color(0xFF9AC0E8).copy(alpha = 0.7f),
                start = Offset(cx - cell * 0.10f, cy - cell * 0.05f),
                end = Offset(cx + cell * 0.14f, cy + cell * 0.16f),
                strokeWidth = cell * 0.045f
            )
        }
        ObstacleType.SAKURA_TREE -> {
            drawRoundRect(
                color = Color(0xFF6B4254),
                topLeft = Offset(cx - cell * 0.08f, cy + cell * 0.05f),
                size = Size(cell * 0.16f, cell * 0.26f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.08f, cy + cell * 0.05f), Size(cell * 0.16f, cell * 0.26f), CornerRadius(cell * 0.04f), style = outlineStroke)
            drawRoundRect(
                color = Color(0xFFF279AD),
                topLeft = Offset(cx - cell * 0.35f, cy - cell * 0.38f),
                size = Size(cell * 0.70f, cell * 0.58f),
                cornerRadius = CornerRadius(cell * 0.26f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.35f, cy - cell * 0.38f), Size(cell * 0.70f, cell * 0.58f), CornerRadius(cell * 0.26f), style = outlineStroke)
            drawCircle(Color(0xFFFFC4DE), cell * 0.16f, Offset(cx - cell * 0.11f, cy - cell * 0.16f))
            drawCircle(Color.White.copy(alpha = 0.75f), cell * 0.08f, Offset(cx + cell * 0.12f, cy - cell * 0.08f))
        }
        ObstacleType.TORII_LANTERN -> {
            val glow = 0.75f + 0.25f * sin(time * 2.4f + variant * 6f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFD480).copy(alpha = 0.42f * glow), Color.Transparent),
                    center = Offset(cx, cy - cell * 0.06f),
                    radius = cell * 0.55f
                ),
                radius = cell * 0.55f,
                center = Offset(cx, cy - cell * 0.06f)
            )
            drawRoundRect(
                color = Color(0xFF8C7A82),
                topLeft = Offset(cx - cell * 0.14f, cy - cell * 0.12f),
                size = Size(cell * 0.28f, cell * 0.42f),
                cornerRadius = CornerRadius(cell * 0.06f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.14f, cy - cell * 0.12f), Size(cell * 0.28f, cell * 0.42f), CornerRadius(cell * 0.06f), style = outlineStroke)
            drawRoundRect(
                color = Color(0xFF6B5C63),
                topLeft = Offset(cx - cell * 0.28f, cy - cell * 0.30f),
                size = Size(cell * 0.56f, cell * 0.18f),
                cornerRadius = CornerRadius(cell * 0.08f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.28f, cy - cell * 0.30f), Size(cell * 0.56f, cell * 0.18f), CornerRadius(cell * 0.08f), style = outlineStroke)
            drawCircle(Color(0xFFFFE599), cell * 0.08f, Offset(cx, cy - cell * 0.02f))
        }
        ObstacleType.CORAL_BRANCH -> {
            val c = if (variant > 0.5f) Color(0xFFFF7A6B) else Color(0xFFFF9859)
            drawRoundRect(
                color = c,
                topLeft = Offset(cx - cell * 0.10f, cy - cell * 0.24f),
                size = Size(cell * 0.20f, cell * 0.56f),
                cornerRadius = CornerRadius(cell * 0.10f)
            )
            drawRoundRect(
                color = c,
                topLeft = Offset(cx - cell * 0.28f, cy - cell * 0.32f),
                size = Size(cell * 0.18f, cell * 0.28f),
                cornerRadius = CornerRadius(cell * 0.09f)
            )
            drawRoundRect(
                color = Color(0xFFFFB599),
                topLeft = Offset(cx + cell * 0.08f, cy - cell * 0.28f),
                size = Size(cell * 0.18f, cell * 0.32f),
                cornerRadius = CornerRadius(cell * 0.09f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.10f, cy - cell * 0.24f), Size(cell * 0.20f, cell * 0.56f), CornerRadius(cell * 0.10f), style = outlineStroke)
            drawRoundRect(outlineColor, Offset(cx - cell * 0.28f, cy - cell * 0.32f), Size(cell * 0.18f, cell * 0.28f), CornerRadius(cell * 0.09f), style = outlineStroke)
            drawRoundRect(outlineColor, Offset(cx + cell * 0.08f, cy - cell * 0.28f), Size(cell * 0.18f, cell * 0.32f), CornerRadius(cell * 0.09f), style = outlineStroke)
        }
        ObstacleType.PEARL_SHELL -> {
            drawRoundRect(
                color = Color(0xFF478F9E),
                topLeft = Offset(cx - cell * 0.34f, cy - cell * 0.24f),
                size = Size(cell * 0.68f, cell * 0.52f),
                cornerRadius = CornerRadius(cell * 0.24f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.34f, cy - cell * 0.24f), Size(cell * 0.68f, cell * 0.52f), CornerRadius(cell * 0.24f), style = outlineStroke)
            drawCircle(Color(0xFFE8FFFC), cell * 0.14f, Offset(cx, cy - cell * 0.02f))
            drawCircle(Color.White, cell * 0.05f, Offset(cx - cell * 0.04f, cy - cell * 0.06f))
        }
        ObstacleType.HONEYCOMB_PILLAR -> {
            drawRoundRect(
                color = Color(0xFFD98716),
                topLeft = Offset(cx - cell * 0.30f, cy - cell * 0.32f),
                size = Size(cell * 0.60f, cell * 0.62f),
                cornerRadius = CornerRadius(cell * 0.16f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.30f, cy - cell * 0.32f), Size(cell * 0.60f, cell * 0.62f), CornerRadius(cell * 0.16f), style = outlineStroke)
            drawCircle(Color(0xFFFFD86B), cell * 0.09f, Offset(cx - cell * 0.10f, cy - cell * 0.10f))
            drawCircle(Color(0xFFFFD86B), cell * 0.09f, Offset(cx + cell * 0.10f, cy - cell * 0.04f))
            drawCircle(Color(0xFFFFD86B), cell * 0.08f, Offset(cx, cy + cell * 0.12f))
        }
        ObstacleType.AMBER_TREE -> {
            drawRoundRect(
                color = Color(0xFF8A5D2A),
                topLeft = Offset(cx - cell * 0.08f, cy + cell * 0.05f),
                size = Size(cell * 0.16f, cell * 0.26f),
                cornerRadius = CornerRadius(cell * 0.04f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.08f, cy + cell * 0.05f), Size(cell * 0.16f, cell * 0.26f), CornerRadius(cell * 0.04f), style = outlineStroke)
            drawRoundRect(
                color = Color(0xFFE39E24),
                topLeft = Offset(cx - cell * 0.34f, cy - cell * 0.38f),
                size = Size(cell * 0.68f, cell * 0.60f),
                cornerRadius = CornerRadius(cell * 0.24f)
            )
            drawRoundRect(outlineColor, Offset(cx - cell * 0.34f, cy - cell * 0.38f), Size(cell * 0.68f, cell * 0.60f), CornerRadius(cell * 0.24f), style = outlineStroke)
            drawCircle(Color(0xFFFFDF73), cell * 0.15f, Offset(cx - cell * 0.10f, cy - cell * 0.16f))
        }
        ObstacleType.NONE -> Unit
    }
}

private fun DrawScope.drawSecret(
    secret: SecretItem,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float
) {
    val pulse = 0.72f + 0.28f * sin(time * 3.1f)
    val glowAlpha = if (secret.discovered) 0.16f else 0.46f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secret.type.glowColor.copy(alpha = glowAlpha), Color.Transparent),
            center = Offset(cx, cy),
            radius = cell * 0.85f
        ),
        radius = cell * 0.85f,
        center = Offset(cx, cy)
    )

    val ringAlpha = if (secret.discovered) 0.32f else 0.85f
    val diamond = Path().apply {
        moveTo(cx, cy - cell * 0.34f)
        lineTo(cx + cell * 0.30f, cy)
        lineTo(cx, cy + cell * 0.34f)
        lineTo(cx - cell * 0.30f, cy)
        close()
    }
    drawPath(diamond, color = secret.type.color.copy(alpha = ringAlpha))
    drawCircle(
        color = Color.White.copy(alpha = if (secret.discovered) 0.4f else 0.9f),
        radius = cell * 0.10f,
        center = Offset(cx, cy)
    )
}

internal fun DrawScope.drawClassicApple(
    apple: AppleItem,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float
) {
    val ageSec = (time - apple.spawnTimeSec).coerceAtLeast(0f)
    val popScale = when {
        apple.spawnTimeSec <= 0f -> 1f
        ageSec < 0.16f -> (ageSec / 0.16f) * 1.18f
        ageSec < 0.30f -> 1.18f - ((ageSec - 0.16f) / 0.14f) * 0.18f
        else -> 1f
    }.coerceIn(0.05f, 1.25f)

    val bob = sin(time * 3.4f + apple.phaseOffset) * cell * 0.06f * popScale
    val y = cy + bob

    val mainColor = if (apple.type == AppleType.RAINBOW) {
        val hue = ((time * 120f + apple.phaseOffset * 57f) % 360f)
        Color.hsv(hue, 0.74f, 0.98f)
    } else {
        apple.type.primaryColor
    }

    if (apple.spawnTimeSec > 0f && ageSec in 0f..0.34f) {
        val ringT = (ageSec / 0.34f).coerceIn(0f, 1f)
        drawCircle(
            color = mainColor.copy(alpha = 0.70f * (1f - ringT)),
            radius = cell * (0.20f + ringT * 0.56f),
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.055f * (1f - ringT * 0.5f))
        )
    }

    // Soft glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(mainColor.copy(alpha = if (apple.type.isRare) 0.48f else 0.26f), Color.Transparent),
            center = Offset(cx, y),
            radius = cell * 0.65f * popScale
        ),
        radius = cell * 0.65f * popScale,
        center = Offset(cx, y)
    )

    // Soft contact oval below apple
    drawOval(
        color = Color.Black.copy(alpha = 0.13f),
        topLeft = Offset(cx - cell * 0.22f * popScale, cy + cell * 0.19f),
        size = Size(cell * 0.44f * popScale, cell * 0.15f * popScale)
    )

    // Apple body with subtle shading rim
    val bodySize = cell * 0.56f * popScale
    drawRoundRect(
        color = mainColor.copy(
            red = (mainColor.red * 0.72f).coerceIn(0f, 1f),
            green = (mainColor.green * 0.72f).coerceIn(0f, 1f),
            blue = (mainColor.blue * 0.72f).coerceIn(0f, 1f)
        ),
        topLeft = Offset(cx - bodySize * 0.52f, y - bodySize * 0.46f),
        size = Size(bodySize * 1.04f, bodySize * 0.98f),
        cornerRadius = CornerRadius(bodySize * 0.44f)
    )
    drawRoundRect(
        color = mainColor,
        topLeft = Offset(cx - bodySize * 0.5f, y - bodySize * 0.44f),
        size = Size(bodySize, bodySize * 0.94f),
        cornerRadius = CornerRadius(bodySize * 0.42f)
    )

    // Dual crisp specular highlights
    drawCircle(
        color = apple.type.highlightColor.copy(alpha = 0.88f),
        radius = cell * 0.082f * popScale,
        center = Offset(cx - cell * 0.10f * popScale, y - cell * 0.11f * popScale)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.70f),
        radius = cell * 0.036f * popScale,
        center = Offset(cx - cell * 0.03f * popScale, y - cell * 0.19f * popScale)
    )

    // Biome-exclusive subtle apple accents
    when (apple.type) {
        AppleType.MUSHROOM -> {
            drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.045f * popScale, Offset(cx + cell * 0.10f * popScale, y - cell * 0.08f * popScale))
            drawCircle(Color.White.copy(alpha = 0.80f), cell * 0.035f * popScale, Offset(cx + cell * 0.04f * popScale, y + cell * 0.09f * popScale))
        }
        AppleType.CRYSTAL, AppleType.PEARL -> {
            drawCircle(Color.White.copy(alpha = 0.92f), cell * 0.045f * popScale, Offset(cx + cell * 0.11f * popScale, y + cell * 0.08f * popScale))
        }
        AppleType.SAKURA -> {
            drawCircle(Color(0xFFFFF0F6), cell * 0.05f * popScale, Offset(cx + cell * 0.10f * popScale, y - cell * 0.06f * popScale))
        }
        AppleType.HONEY -> {
            drawCircle(Color(0xFFFFF3B8), cell * 0.055f * popScale, Offset(cx + cell * 0.09f * popScale, y + cell * 0.07f * popScale))
        }
        AppleType.VOID -> {
            drawCircle(Color(0xFFC7DCFF).copy(alpha = 0.72f), cell * 0.06f * popScale, Offset(cx, y))
        }
        else -> Unit
    }

    // Crisp stem + minimalist leaf
    drawLine(
        color = Color(0xFF6B4B32),
        start = Offset(cx, y - bodySize * 0.42f),
        end = Offset(cx + cell * 0.03f * popScale, y - cell * 0.37f * popScale),
        strokeWidth = cell * 0.045f * popScale,
        cap = StrokeCap.Round
    )
    val leafColor = when (apple.type) {
        AppleType.FIRE, AppleType.HONEY -> Color(0xFFFFCA58)
        AppleType.MUSHROOM, AppleType.SAKURA -> Color(0xFFFFB8DE)
        AppleType.CRYSTAL, AppleType.PEARL -> Color(0xFF9DF7F0)
        AppleType.VOID -> Color(0xFFA7BFE0)
        else -> Color(0xFF66BA7E)
    }
    drawRoundRect(
        color = leafColor,
        topLeft = Offset(cx + cell * 0.02f * popScale, y - cell * 0.38f * popScale),
        size = Size(cell * 0.16f * popScale, cell * 0.10f * popScale),
        cornerRadius = CornerRadius(cell * 0.05f * popScale)
    )
}

internal fun DrawScope.drawClassicSegmentedSnake(
    state: GameRenderState,
    skin: SnakeSkin,
    halfW: Float,
    halfH: Float,
    cell: Float
) {
    val segments = state.snakeSegments
    val prev = state.prevSnakeSegments
    if (segments.isEmpty()) return

    val t = state.moveProgress.coerceIn(0f, 1f)
    val camX = state.cameraX
    val camY = state.cameraY
    val rainbowActive = skin.isRainbow || state.activeEffects.rainbowRemainingSec > 0f
    val n = segments.size

    val isCrashing = state.status == GameStatus.CRASHING
    val isGameOver = state.status == GameStatus.GAME_OVER
    val crashProgress = when {
        isCrashing -> (state.crashElapsedSec / 0.85f).coerceIn(0f, 1f)
        isGameOver -> 1f
        else -> 0f
    }

    var headScreenPos = Offset.Zero

    // Draw from tail to head
    for (i in n - 1 downTo 0) {
        val cur = segments[i]
        val prv = prev.getOrElse(i) { cur }
        val wx = prv.x + (cur.x - prv.x) * t
        val wy = prv.y + (cur.y - prv.y) * t

        var sx = halfW + (wx - camX) * cell
        var sy = halfH + (wy - camY) * cell

        val ratio = if (n <= 1) 0f else i.toFloat() / (n - 1).toFloat()
        val wave = sin(state.elapsedTime * 5f - i * 0.65f) * 0.02f

        // Localized neck gulp bulge (first few segments near throat only)
        var bulgeBoost = 0f
        val neckMaxIdx = minOf(3.2f, (n - 1).coerceAtLeast(1).toFloat() * 0.35f)
        for (pulse in state.swallowedPulses) {
            val rawT = (state.elapsedTime - pulse.eatenAtTime) / pulse.durationSec
            if (rawT in 0f..1f) {
                val pulseIndex = 0.3f + rawT * neckMaxIdx
                val dist = abs(i - pulseIndex)
                if (dist < 1.35f) {
                    val f = 1f - (dist / 1.35f)
                    val decay = sin(rawT * PI.toFloat()).coerceIn(0f, 1f) * (1f - rawT * 0.5f)
                    bulgeBoost = maxOf(bulgeBoost, 0.24f * f * f * decay)
                }
            }
        }

        // Custom Segmented domino wobble on crash
        var tiltDeg = 0f
        var flashAlpha = 0f
        if (isCrashing) {
            val wavePhase = (crashProgress * 2.4f - i * 0.09f).coerceIn(0f, 1f)
            if (wavePhase > 0f && wavePhase < 1f) {
                val amp = sin(wavePhase * PI.toFloat())
                sx += sin(i * 2.3f + crashProgress * 18f) * cell * 0.08f * amp
                sy += cos(i * 1.9f + crashProgress * 16f) * cell * 0.08f * amp
                tiltDeg = sin(i * 1.7f + crashProgress * 20f) * 14f * amp
                flashAlpha = if (wavePhase < 0.35f) 0.45f * (1f - wavePhase / 0.35f) else 0f
            }
        } else if (isGameOver) {
            tiltDeg = ((i % 3) - 1) * 6f
        }

        val taper = if (i > n - 3 && n > 5) 0.72f + (n - 1 - i) * 0.12f else 1f
        val sizeScale = if (i == 0) {
            0.94f + bulgeBoost * 0.4f
        } else {
            ((0.84f - ratio * 0.20f + wave + bulgeBoost) * taper).coerceIn(0.46f, 1.12f)
        }
        val segPx = cell * sizeScale
        val corner = segPx * if (i == 0) 0.34f else 0.28f

        if (i == 0) {
            headScreenPos = Offset(sx, sy)
        }

        val segColor = when {
            rainbowActive -> {
                val hue = ((state.elapsedTime * 160f + i * 26f) % 360f)
                Color.hsv(hue, 0.68f, 0.96f)
            }
            i == 0 -> skin.headColor
            skin.bandColors.isNotEmpty() -> skin.bandColors[i % skin.bandColors.size]
            else -> lerpColor(skin.bodyStartColor, skin.bodyEndColor, ratio)
        }

        rotate(degrees = tiltDeg, pivot = Offset(sx, sy)) {
            // Soft shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.14f),
                topLeft = Offset(sx - segPx * 0.5f + cell * 0.04f, sy - segPx * 0.5f + cell * 0.07f),
                size = Size(segPx, segPx),
                cornerRadius = CornerRadius(corner)
            )

            // Head glow
            if (i == 0) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (rainbowActive) segColor.copy(alpha = 0.45f) else skin.glowColor),
                            Color.Transparent
                        ),
                        center = Offset(sx, sy),
                        radius = cell * 0.92f
                    ),
                    radius = cell * 0.92f,
                    center = Offset(sx, sy)
                )
            }

            // Segment body
            drawRoundRect(
                color = segColor,
                topLeft = Offset(sx - segPx * 0.5f, sy - segPx * 0.5f),
                size = Size(segPx, segPx),
                cornerRadius = CornerRadius(corner)
            )

            if (flashAlpha > 0.01f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = flashAlpha),
                    topLeft = Offset(sx - segPx * 0.5f, sy - segPx * 0.5f),
                    size = Size(segPx, segPx),
                    cornerRadius = CornerRadius(corner)
                )
            }

            // Expressive eyes on head
            if (i == 0) {
                drawHeadEyes(sx, sy, segPx, state.direction, skin.eyeColor, isDizzy = crashProgress > 0f)
            }
        }
    }

    if (isCrashing) {
        drawSegmentedCrashShockwave(
            center = headScreenPos,
            cell = cell,
            primaryColor = skin.headColor,
            accentColor = skin.bodyEndColor,
            progress = crashProgress
        )
    }
}

fun DrawScope.drawSegmentedCrashShockwave(
    center: Offset,
    cell: Float,
    primaryColor: Color,
    accentColor: Color,
    progress: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    if (alpha <= 0.02f) return
    val ease = 1f - (1f - progress) * (1f - progress)

    // 1. Expanding shockwave ring
    drawCircle(
        color = Color.White.copy(alpha = alpha * 0.65f),
        radius = cell * (0.45f + ease * 1.95f),
        center = center,
        style = Stroke(width = cell * 0.10f * alpha)
    )

    // 2. Flying square cube shards
    val shardCount = 8
    for (k in 0 until shardCount) {
        val ang = k * (2f * PI.toFloat() / shardCount) + 0.35f
        val dist = cell * (0.35f + ease * (1.25f + (k % 2) * 0.35f))
        val shardCenter = center + Offset(cos(ang) * dist, sin(ang) * dist)
        val shardSize = cell * (0.24f - 0.08f * progress)
        val col = if (k % 2 == 0) primaryColor else accentColor
        rotate(degrees = progress * 240f + k * 37f, pivot = shardCenter) {
            drawRoundRect(
                color = col.copy(alpha = alpha),
                topLeft = Offset(shardCenter.x - shardSize * 0.5f, shardCenter.y - shardSize * 0.5f),
                size = Size(shardSize, shardSize),
                cornerRadius = CornerRadius(shardSize * 0.25f)
            )
        }
    }
}

private fun DrawScope.drawHeadEyes(
    cx: Float,
    cy: Float,
    headSize: Float,
    dir: Direction,
    eyeColor: Color,
    isDizzy: Boolean = false
) {
    val forward = headSize * 0.17f
    val spread = headSize * 0.22f
    val eyeR = headSize * 0.115f
    val pupilR = eyeR * 0.42f

    val (e1, e2) = when (dir) {
        Direction.RIGHT -> Offset(cx + forward, cy - spread) to Offset(cx + forward, cy + spread)
        Direction.LEFT -> Offset(cx - forward, cy - spread) to Offset(cx - forward, cy + spread)
        Direction.UP -> Offset(cx - spread, cy - forward) to Offset(cx + spread, cy - forward)
        Direction.DOWN -> Offset(cx - spread, cy + forward) to Offset(cx + spread, cy + forward)
    }

    val lookOffset = Offset(dir.dx * eyeR * 0.25f, dir.dy * eyeR * 0.25f)

    drawCircle(Color.White.copy(alpha = 0.95f), eyeR * 1.25f, e1)
    drawCircle(Color.White.copy(alpha = 0.95f), eyeR * 1.25f, e2)

    if (isDizzy) {
        val xr = eyeR * 0.65f
        val sw = eyeR * 0.34f
        for (e in arrayOf(e1, e2)) {
            drawLine(eyeColor, Offset(e.x - xr, e.y - xr), Offset(e.x + xr, e.y + xr), sw, StrokeCap.Round)
            drawLine(eyeColor, Offset(e.x - xr, e.y + xr), Offset(e.x + xr, e.y - xr), sw, StrokeCap.Round)
        }
    } else {
        drawCircle(eyeColor, eyeR * 0.82f, e1 + lookOffset)
        drawCircle(eyeColor, eyeR * 0.82f, e2 + lookOffset)

        drawCircle(Color.White, pupilR, e1 + lookOffset - Offset(pupilR * 0.4f, pupilR * 0.4f))
        drawCircle(Color.White, pupilR, e2 + lookOffset - Offset(pupilR * 0.4f, pupilR * 0.4f))
    }
}

private fun DrawScope.drawEnergyBarrierShield(
    headPos: Offset,
    angleDeg: Float,
    cell: Float,
    time: Float,
    spawnProgress: Float,
    remainingSec: Float
) {
    val sp = spawnProgress.coerceIn(0f, 1f)
    val u = sp - 1f
    val popScale = (1f + 2.2f * u * u * u + 1.2f * u * u).coerceIn(0.25f, 1.18f)
    val endBlink = if (remainingSec < 0.75f) 0.55f + 0.45f * sin(time * 24f) else 1f
    val alpha = ((sp * 1.45f).coerceIn(0.15f, 1f) * endBlink).coerceIn(0f, 1f)

    val rad = angleDeg * (PI.toFloat() / 180f)
    val fx = cos(rad)
    val fy = sin(rad)
    val pulse = sin(time * 8.5f) * cell * 0.025f
    val radius = cell * (0.76f * popScale) + pulse
    val glowCenter = headPos + Offset(fx, fy) * (radius * 0.85f)

    // Strong volumetric cyan-teal energy glow in front of the head
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF5CF9FF).copy(alpha = 0.42f * alpha),
                Color(0xFF00B4D8).copy(alpha = 0.16f * alpha),
                Color.Transparent
            ),
            center = glowCenter,
            radius = cell * 1.25f * popScale
        ),
        radius = cell * 1.25f * popScale,
        center = glowCenter
    )

    val sweepDeg = 148f * (0.45f + 0.55f * sp)
    val startAngle = angleDeg - sweepDeg * 0.5f
    val arcTopLeft = Offset(headPos.x - radius, headPos.y - radius)
    val arcSize = Size(radius * 2f, radius * 2f)

    // Outer bloom arc
    drawArc(
        color = Color(0xFF00E5FF).copy(alpha = 0.34f * alpha),
        startAngle = startAngle,
        sweepAngle = sweepDeg,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = cell * 0.24f * popScale, cap = StrokeCap.Round)
    )
    // Primary neon barrier rim
    drawArc(
        color = Color(0xFF42F5FF).copy(alpha = 0.86f * alpha),
        startAngle = startAngle,
        sweepAngle = sweepDeg,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = cell * 0.11f * popScale, cap = StrokeCap.Round)
    )
    // Crisp white-hot core filament
    drawArc(
        color = Color(0xFFE8FFFF).copy(alpha = 0.96f * alpha),
        startAngle = startAngle + sweepDeg * 0.08f,
        sweepAngle = sweepDeg * 0.84f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = cell * 0.042f * popScale, cap = StrokeCap.Round)
    )

    // Orbiting plasma sparks riding along the curved barrier
    for (k in -1..1) {
        val sparkOffsetDeg = k * 34f + sin(time * 5.2f + k * 1.7f) * 14f
        val sparkRad = (angleDeg + sparkOffsetDeg) * (PI.toFloat() / 180f)
        val sx = headPos.x + cos(sparkRad) * radius
        val sy = headPos.y + sin(sparkRad) * radius
        drawCircle(
            color = Color.White.copy(alpha = 0.92f * alpha),
            radius = cell * 0.055f,
            center = Offset(sx, sy)
        )
    }
}

private fun DrawScope.drawBarrierExplosion(
    explosion: BarrierExplosionEvent,
    halfW: Float,
    halfH: Float,
    camX: Float,
    camY: Float,
    cell: Float
) {
    val p = (explosion.ageSec / explosion.maxAgeSec).coerceIn(0f, 1f)
    val ease = 1f - (1f - p) * (1f - p)
    val alpha = (1f - p).coerceIn(0f, 1f)
    val cx = halfW + (explosion.centerGx - camX) * cell
    val cy = halfH + (explosion.centerGy - camY) * cell

    // Circular radial blast wave matching destruction radius (~1.65 tiles)
    val flashAlpha = (1f - p * 1.45f).coerceIn(0f, 1f)
    if (flashAlpha > 0.01f) {
        val blastRadius = cell * (0.95f + ease * 0.95f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF9DFBFF).copy(alpha = 0.42f * flashAlpha),
                    Color(0xFF42F5FF).copy(alpha = 0.24f * flashAlpha),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = blastRadius
            ),
            radius = blastRadius,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color(0xFF9DFBFF).copy(alpha = 0.52f * flashAlpha),
            radius = blastRadius * 0.92f,
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.065f)
        )
    }

    // Core bright blast flash
    if (p < 0.45f) {
        val coreAlpha = 1f - (p / 0.45f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.72f * coreAlpha),
                    Color(0xFF3BF5FF).copy(alpha = 0.35f * coreAlpha),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = cell * (0.85f + ease * 1.1f)
            ),
            radius = cell * (0.85f + ease * 1.1f),
            center = Offset(cx, cy)
        )
    }

    // Expanding circular shockwave rings
    drawCircle(
        color = Color(0xFF3BF5FF).copy(alpha = 0.85f * alpha),
        radius = cell * (0.38f + ease * 1.72f),
        center = Offset(cx, cy),
        style = Stroke(width = cell * 0.14f * alpha)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.70f * alpha),
        radius = cell * (0.22f + ease * 1.48f),
        center = Offset(cx, cy),
        style = Stroke(width = cell * 0.065f * alpha)
    )

    // Flying splinter shards for each destroyed obstacle inside the 3x3 zone
    for ((idx, shard) in explosion.destroyedShards.withIndex()) {
        val sx0 = halfW + (shard.gx - camX) * cell
        val sy0 = halfH + (shard.gy - camY) * cell
        val baseAngle = if (shard.gx == explosion.centerGx && shard.gy == explosion.centerGy) {
            idx * 0.9f
        } else {
            kotlin.math.atan2(
                (shard.gy - explosion.centerGy).toFloat(),
                (shard.gx - explosion.centerGx).toFloat()
            )
        }
        val shardColor = Color(shard.colorArgb.toInt())
        for (sub in 0..2) {
            val ang = baseAngle + (sub - 1) * 0.52f
            val dist = cell * (0.12f + ease * (0.78f + sub * 0.24f))
            val px = sx0 + cos(ang) * dist
            val py = sy0 + sin(ang) * dist - sin(p * PI.toFloat()) * cell * 0.22f
            val fragSize = cell * (0.22f - 0.10f * p)
            rotate(degrees = p * 260f + idx * 43f + sub * 60f, pivot = Offset(px, py)) {
                drawRoundRect(
                    color = shardColor.copy(alpha = alpha),
                    topLeft = Offset(px - fragSize * 0.5f, py - fragSize * 0.5f),
                    size = Size(fragSize, fragSize),
                    cornerRadius = CornerRadius(fragSize * 0.24f)
                )
            }
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val clamped = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * clamped,
        green = a.green + (b.green - a.green) * clamped,
        blue = a.blue + (b.blue - a.blue) * clamped,
        alpha = a.alpha + (b.alpha - a.alpha) * clamped
    )
}

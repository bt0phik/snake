package com.example.survival.engine

import com.example.model.Direction
import com.example.survival.model.ResourceNode
import com.example.survival.model.SnakePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object SurvivalMovementEngine {

    const val SEGMENT_SPACING = 0.56f

    data class ContinuousMoveResult(
        val headAngleRad: Float,
        val moved: Boolean,
        val isReversing: Boolean
    )

    data class EnclosureResult(
        val harvestableIds: Set<String>,
        val tooShortNodes: List<ResourceNode>
    )

    fun angleToNearestCardinal(angleRad: Float): Direction {
        val c = cos(angleRad)
        val s = sin(angleRad)
        return if (abs(c) >= abs(s)) {
            if (c >= 0f) Direction.RIGHT else Direction.LEFT
        } else {
            if (s >= 0f) Direction.DOWN else Direction.UP
        }
    }

    /**
     * Smooth 360-degree top-down snake movement with analog joystick vector (inputX, inputY).
     * - Magnitude near 0 => snake stops completely (no auto-movement).
     * - Forward/Diagonal/Curving => smooth turn & obstacle-sliding forward motion.
     * - Pulling directly opposite to head facing (dot < -0.35f) => smooth natural reverse
     *   by sliding the tail back and pulling the body along, keeping head orientation intact.
     */
    fun stepContinuousMovement(
        points: MutableList<SnakePoint>,
        currentHeadAngleRad: Float,
        inputX: Float,
        inputY: Float,
        maxSpeedTilesPerSec: Float,
        dt: Float,
        isBlocked: (Float, Float) -> Boolean
    ): ContinuousMoveResult {
        if (points.isEmpty()) return ContinuousMoveResult(currentHeadAngleRad, moved = false, isReversing = false)
        val mag = hypot(inputX, inputY)
        if (mag < 0.08f) {
            return ContinuousMoveResult(currentHeadAngleRad, moved = false, isReversing = false)
        }

        val clampedMag = mag.coerceAtMost(1f)
        val ux = inputX / mag
        val uy = inputY / mag
        val stepDist = maxSpeedTilesPerSec * clampedMag * dt

        val hx = cos(currentHeadAngleRad)
        val hy = sin(currentHeadAngleRad)
        val forwardDot = ux * hx + uy * hy

        return if (forwardDot < -0.35f && points.size >= 2) {
            // Natural Reverse without flipping the snake 180 degrees
            val tailIdx = points.lastIndex
            val tail = points[tailIdx]
            val movedTail = trySlideMove(tail.x, tail.y, ux * stepDist * 0.85f, uy * stepDist * 0.85f, isBlocked)
            if (movedTail.x == tail.x && movedTail.y == tail.y) {
                return ContinuousMoveResult(currentHeadAngleRad, moved = false, isReversing = true)
            }
            points[tailIdx] = movedTail
            // Pull segments backward from tail toward head
            for (i in tailIdx - 1 downTo 0) {
                val anchor = points[i + 1]
                val cur = points[i]
                val dx = cur.x - anchor.x
                val dy = cur.y - anchor.y
                val d = hypot(dx, dy)
                if (d > 0.001f) {
                    points[i] = SnakePoint(
                        anchor.x + (dx / d) * SEGMENT_SPACING,
                        anchor.y + (dy / d) * SEGMENT_SPACING
                    )
                }
            }
            // Keep head pointing cleanly away from neck without 180° flip
            val neck = points[1]
            val hd = points[0]
            val stableAngle = if (hypot(hd.x - neck.x, hd.y - neck.y) > 0.05f) {
                atan2(hd.y - neck.y, hd.x - neck.x)
            } else {
                currentHeadAngleRad
            }
            ContinuousMoveResult(stableAngle, moved = true, isReversing = true)
        } else {
            // Smooth forward / diagonal / curved steering
            val targetAngle = atan2(uy, ux)
            val newAngle = rotateAngleTowards(currentHeadAngleRad, targetAngle, 12.5f * dt)
            val moveDirX = cos(newAngle)
            val moveDirY = sin(newAngle)

            val head = points[0]
            var nextHead = trySlideMove(head.x, head.y, moveDirX * stepDist, moveDirY * stepDist, isBlocked)

            // Gentle soft repulsion against distant non-neck body segments so body stays readable
            if (points.size >= 6) {
                for (i in 4 until points.size) {
                    val seg = points[i]
                    val dx = nextHead.x - seg.x
                    val dy = nextHead.y - seg.y
                    val d = hypot(dx, dy)
                    if (d in 0.001f..0.34f) {
                        val push = (0.34f - d) * 0.45f
                        val candidateX = nextHead.x + (dx / d) * push
                        val candidateY = nextHead.y + (dy / d) * push
                        if (!isBlocked(candidateX, candidateY)) {
                            nextHead = SnakePoint(candidateX, candidateY)
                        }
                    }
                }
            }

            if (nextHead.x == head.x && nextHead.y == head.y) {
                return ContinuousMoveResult(newAngle, moved = false, isReversing = false)
            }

            points[0] = nextHead
            for (i in 1 until points.size) {
                val anchor = points[i - 1]
                val cur = points[i]
                val dx = cur.x - anchor.x
                val dy = cur.y - anchor.y
                val d = hypot(dx, dy)
                if (d > 0.001f) {
                    points[i] = SnakePoint(
                        anchor.x + (dx / d) * SEGMENT_SPACING,
                        anchor.y + (dy / d) * SEGMENT_SPACING
                    )
                }
            }
            ContinuousMoveResult(newAngle, moved = true, isReversing = false)
        }
    }

    private fun trySlideMove(
        x: Float,
        y: Float,
        dx: Float,
        dy: Float,
        isBlocked: (Float, Float) -> Boolean
    ): SnakePoint {
        val nx = x + dx
        val ny = y + dy
        if (!isBlocked(nx, ny)) return SnakePoint(nx, ny)
        if (abs(dx) > 0.0005f && !isBlocked(nx, y)) return SnakePoint(nx, y)
        if (abs(dy) > 0.0005f && !isBlocked(x, ny)) return SnakePoint(x, ny)
        return SnakePoint(x, y)
    }

    private fun rotateAngleTowards(current: Float, target: Float, maxDelta: Float): Float {
        var diff = target - current
        while (diff > PI.toFloat()) diff -= (2.0 * PI).toFloat()
        while (diff < -PI.toFloat()) diff += (2.0 * PI).toFloat()
        return if (abs(diff) <= maxDelta) target else current + if (diff > 0f) maxDelta else -maxDelta
    }

    /**
     * Evaluates continuous snake body loops around resource nodes (trees, rocks, ore, meteorites).
     * Uses both angular wrap sweep (~238°+) and closed polygon ray-casting so encircling trees feels smooth and reliable.
     */
    fun evaluateEnclosure(
        points: List<SnakePoint>,
        nodes: List<ResourceNode>
    ): EnclosureResult {
        if (points.size < 5 || nodes.isEmpty()) return EnclosureResult(emptySet(), emptyList())

        var minSx = Float.MAX_VALUE
        var maxSx = -Float.MAX_VALUE
        var minSy = Float.MAX_VALUE
        var maxSy = -Float.MAX_VALUE
        for (p in points) {
            if (p.x < minSx) minSx = p.x
            if (p.x > maxSx) maxSx = p.x
            if (p.y < minSy) minSy = p.y
            if (p.y > maxSy) maxSy = p.y
        }

        val harvestable = HashSet<String>()
        val tooShort = ArrayList<ResourceNode>()

        for (node in nodes) {
            if (!node.type.requiresLoop || node.looted || node.regrowthRemainingSec > 0f) continue
            val nx = node.gx.toFloat()
            val ny = node.gy.toFloat()
            if (nx < minSx - 0.5f || nx > maxSx + 0.5f || ny < minSy - 0.5f || ny > maxSy + 0.5f) continue

            if (isPointSurrounded(points, nx, ny)) {
                if (points.size >= node.type.requiredSnakeLength) {
                    harvestable.add(node.id)
                } else {
                    tooShort.add(node)
                }
            }
        }
        return EnclosureResult(harvestable, tooShort)
    }

    fun isPointSurrounded(points: List<SnakePoint>, tx: Float, ty: Float): Boolean {
        if (points.size < 5) return false

        // 1. Signed angular sweep around target
        var totalSweep = 0.0
        var minDist = Float.MAX_VALUE
        var nearbyCount = 0
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            val d = hypot(a.x - tx, a.y - ty)
            if (d < minDist) minDist = d
            if (d <= 4.2f) nearbyCount++

            val ang1 = atan2((a.y - ty).toDouble(), (a.x - tx).toDouble())
            val ang2 = atan2((b.y - ty).toDouble(), (b.x - tx).toDouble())
            var diff = ang2 - ang1
            while (diff > PI) diff -= 2.0 * PI
            while (diff < -PI) diff += 2.0 * PI
            totalSweep += diff
        }
        val last = points.last()
        val dLast = hypot(last.x - tx, last.y - ty)
        if (dLast < minDist) minDist = dLast
        if (dLast <= 4.2f) nearbyCount++

        if (abs(totalSweep) >= 1.30 * PI && minDist <= 2.9f && nearbyCount >= 5) {
            return true
        }

        // 2. Closed loop polygon check if snake has coiled head near any body segment
        val head = points[0]
        for (k in 5 until points.size) {
            if (hypot(head.x - points[k].x, head.y - points[k].y) <= 2.1f) {
                if (pointInPolygon(points, k + 1, tx, ty)) return true
            }
        }
        return false
    }

    private fun pointInPolygon(poly: List<SnakePoint>, count: Int, px: Float, py: Float): Boolean {
        var inside = false
        var j = count - 1
        for (i in 0 until count) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val intersect = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).let { if (abs(it) < 1e-5f) 1e-5f else it }) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }
}

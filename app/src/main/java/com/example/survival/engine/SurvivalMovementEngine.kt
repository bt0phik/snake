package com.example.survival.engine

import com.example.model.Direction
import com.example.survival.model.DungeonEnemy
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SnakePoint
import com.example.survival.model.WorldDropItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object SurvivalMovementEngine {

    const val SEGMENT_SPACING = 0.54f
    const val HEAD_RADIUS = 0.27f
    const val BODY_RADIUS = 0.21f

    data class ContinuousMoveResult(
        val headAngleRad: Float,
        val moved: Boolean,
        val isReversing: Boolean
    )

    data class EnclosureResult(
        val harvestableIds: Set<String>,
        val tooShortNodes: List<ResourceNode>,
        val wrapRatios: Map<String, Float>
    )

    data class ClosedLoopEvaluation(
        val polygonPoints: List<SnakePoint>,
        val enclosedNodeIds: Set<String>,
        val enclosedDropIds: Set<String>,
        val enclosedEnemyIds: Set<String>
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
     * Substepped continuous 360° top-down movement with Circle-AABB push-out collision.
     * - Magnitude < 0.04f => stopped cleanly.
     * - Forward/Diagonal/Curving => swept substeps resolve wall & corner contacts without snagging.
     * - Body segments follow smoothly and also respect solid walls/trees so they never clip through obstacles.
     * - Reverse mode (requested when dragging directly behind tail) pulls tail backward smoothly without 180° head flip.
     */
    fun stepContinuousMovement(
        points: MutableList<SnakePoint>,
        currentHeadAngleRad: Float,
        inputX: Float,
        inputY: Float,
        allowReverse: Boolean,
        maxSpeedTilesPerSec: Float,
        dt: Float,
        resolveCollision: (fx: Float, fy: Float, radius: Float) -> Pair<Float, Float>
    ): ContinuousMoveResult {
        if (points.isEmpty()) return ContinuousMoveResult(currentHeadAngleRad, moved = false, isReversing = false)

        // Always ensure head isn't overlapping any solid wall even while idle
        val (cleanHx, cleanHy) = resolveCollision(points[0].x, points[0].y, HEAD_RADIUS)
        if (cleanHx != points[0].x || cleanHy != points[0].y) {
            points[0] = SnakePoint(cleanHx, cleanHy)
        }

        val mag = hypot(inputX, inputY)
        if (mag < 0.04f || maxSpeedTilesPerSec <= 0.01f) {
            return ContinuousMoveResult(currentHeadAngleRad, moved = false, isReversing = false)
        }

        val clampedMag = mag.coerceAtMost(1f)
        val ux = inputX / mag
        val uy = inputY / mag
        val totalDist = maxSpeedTilesPerSec * clampedMag * dt

        val hx = cos(currentHeadAngleRad)
        val hy = sin(currentHeadAngleRad)
        val forwardDot = ux * hx + uy * hy

        return if (allowReverse && forwardDot < -0.72f && points.size >= 2) {
            // Smooth Natural Reverse (tail-first)
            val substeps = ceil((totalDist / 0.11f).toDouble()).toInt().coerceIn(1, 6)
            val subDist = (totalDist * 0.85f) / substeps
            val tailIdx = points.lastIndex
            var movedAny = false

            repeat(substeps) {
                val tail = points[tailIdx]
                val candX = tail.x + ux * subDist
                val candY = tail.y + uy * subDist
                val (resX, resY) = resolveCollision(candX, candY, BODY_RADIUS)
                if (hypot(resX - tail.x, resY - tail.y) > 0.002f) {
                    movedAny = true
                    points[tailIdx] = SnakePoint(resX, resY)
                    for (i in tailIdx - 1 downTo 0) {
                        val anchor = points[i + 1]
                        val cur = points[i]
                        val dx = cur.x - anchor.x
                        val dy = cur.y - anchor.y
                        val d = hypot(dx, dy)
                        if (d > 0.001f) {
                            val r = if (i == 0) HEAD_RADIUS else BODY_RADIUS
                            val targetX = anchor.x + (dx / d) * SEGMENT_SPACING
                            val targetY = anchor.y + (dy / d) * SEGMENT_SPACING
                            val (sx, sy) = resolveCollision(targetX, targetY, r)
                            points[i] = SnakePoint(sx, sy)
                        }
                    }
                }
            }

            val neck = points[1]
            val hd = points[0]
            val stableAngle = if (hypot(hd.x - neck.x, hd.y - neck.y) > 0.05f) {
                atan2(hd.y - neck.y, hd.x - neck.x)
            } else {
                currentHeadAngleRad
            }
            ContinuousMoveResult(stableAngle, moved = movedAny, isReversing = true)
        } else {
            // Smooth forward / diagonal / curved touch steering
            val targetAngle = atan2(uy, ux)
            val newAngle = rotateAngleTowards(currentHeadAngleRad, targetAngle, 14.5f * dt)
            val moveDirX = cos(newAngle)
            val moveDirY = sin(newAngle)

            val substeps = ceil((totalDist / 0.11f).toDouble()).toInt().coerceIn(1, 6)
            val subDist = totalDist / substeps
            val startHead = points[0]
            var curHx = startHead.x
            var curHy = startHead.y

            repeat(substeps) {
                val candX = curHx + moveDirX * subDist
                val candY = curHy + moveDirY * subDist
                val (resX, resY) = resolveCollision(candX, candY, HEAD_RADIUS)
                curHx = resX
                curHy = resY
            }

            // Gentle soft repulsion against distant non-neck body segments so body remains clearly readable
            if (points.size >= 6) {
                for (i in 4 until points.size) {
                    val seg = points[i]
                    val dx = curHx - seg.x
                    val dy = curHy - seg.y
                    val d = hypot(dx, dy)
                    if (d in 0.001f..0.30f) {
                        val push = (0.30f - d) * 0.40f
                        val (rx, ry) = resolveCollision(curHx + (dx / d) * push, curHy + (dy / d) * push, HEAD_RADIUS)
                        curHx = rx
                        curHy = ry
                    }
                }
            }

            val actuallyMoved = hypot(curHx - startHead.x, curHy - startHead.y) > 0.002f
            points[0] = SnakePoint(curHx, curHy)

            if (actuallyMoved) {
                for (i in 1 until points.size) {
                    val anchor = points[i - 1]
                    val cur = points[i]
                    val dx = cur.x - anchor.x
                    val dy = cur.y - anchor.y
                    val d = hypot(dx, dy)
                    if (d > 0.001f) {
                        val rawX = anchor.x + (dx / d) * SEGMENT_SPACING
                        val rawY = anchor.y + (dy / d) * SEGMENT_SPACING
                        val (sx, sy) = resolveCollision(rawX, rawY, BODY_RADIUS)
                        points[i] = SnakePoint(sx, sy)
                    }
                }
            }
            ContinuousMoveResult(newAngle, moved = actuallyMoved, isReversing = false)
        }
    }

    private fun rotateAngleTowards(current: Float, target: Float, maxDelta: Float): Float {
        var diff = target - current
        while (diff > PI.toFloat()) diff -= (2.0 * PI).toFloat()
        while (diff < -PI.toFloat()) diff += (2.0 * PI).toFloat()
        return if (abs(diff) <= maxDelta) target else current + if (diff > 0f) maxDelta else -maxDelta
    }

    /**
     * Robust tree/rock enclosure detection:
     * - Tolerates natural oval/square coiling and small gaps between head and tail.
     * - Rejects false positives when merely passing beside a tree (requires >= 3 quadrants + polygon closure OR 4 quadrants + >= 274° sweep).
     * - Emits wrapRatios (0..1) so the UI renders an encirclement visual preview while coiling.
     */
    fun evaluateEnclosure(
        points: List<SnakePoint>,
        nodes: List<ResourceNode>
    ): EnclosureResult {
        if (points.size < 5 || nodes.isEmpty()) return EnclosureResult(emptySet(), emptyList(), emptyMap())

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
        val wrapRatios = HashMap<String, Float>()

        for (node in nodes) {
            if (!node.type.requiresLoop || node.looted || node.regrowthRemainingSec > 0f) continue
            val nx = node.centerX()
            val ny = node.centerY()
            val maxDim = maxOf(node.effectiveW, node.effectiveH)
            val margin = 2.2f + (maxDim - 1) * 0.65f
            if (nx < minSx - margin || nx > maxSx + margin || ny < minSy - margin || ny > maxSy + margin) continue

            val ratio = computeWrapRatio(points, nx, ny, node.effectiveW, node.effectiveH)
            if (ratio >= 0.45f) {
                wrapRatios[node.id] = ratio
            }
            if (ratio >= 1.0f) {
                val reqLen = node.type.requiredSnakeLength + (maxDim - 1).coerceAtLeast(0) * 4
                if (points.size >= reqLen) {
                    harvestable.add(node.id)
                } else {
                    tooShort.add(node)
                }
            }
        }
        return EnclosureResult(harvestable, tooShort, wrapRatios)
    }

    fun isPointSurrounded(points: List<SnakePoint>, tx: Float, ty: Float): Boolean {
        return computeWrapRatio(points, tx, ty) >= 1.0f
    }

    fun computeWrapRatio(
        points: List<SnakePoint>,
        tx: Float,
        ty: Float,
        targetSizeW: Int = 1,
        targetSizeH: Int = 1
    ): Float {
        if (points.size < 5) return 0f

        val halfW = (targetSizeW.coerceAtLeast(1) - 1) * 0.5f + 0.32f
        val halfH = (targetSizeH.coerceAtLeast(1) - 1) * 0.5f + 0.32f
        val maxSize = maxOf(targetSizeW, targetSizeH).coerceAtLeast(1)
        val sizeExpand = (maxSize - 1) * 0.62f
        val outerLimit = 3.7f + sizeExpand
        val edgeInnerLimit = 2.25f + (maxSize - 1) * 0.25f
        val gapTol = 2.2f + (maxSize - 1) * 0.70f

        var totalSweep = 0.0
        var minEdgeDist = Float.MAX_VALUE
        var nearbyCount = 0
        var quadMask = 0

        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            val dx = a.x - tx
            val dy = a.y - ty
            val edgeDx = maxOf(0f, abs(dx) - halfW)
            val edgeDy = maxOf(0f, abs(dy) - halfH)
            val edgeDist = hypot(edgeDx, edgeDy)
            if (edgeDist < minEdgeDist) minEdgeDist = edgeDist
            val d = hypot(dx, dy)
            if (d <= outerLimit || edgeDist <= edgeInnerLimit + 0.85f) {
                nearbyCount++
                val q = (if (dx >= 0f) 0 else 1) or (if (dy >= 0f) 0 else 2)
                quadMask = quadMask or (1 shl q)

                val bDx = b.x - tx
                val bDy = b.y - ty
                val bEdgeDist = hypot(maxOf(0f, abs(bDx) - halfW), maxOf(0f, abs(bDy) - halfH))
                val dNext = hypot(bDx, bDy)
                if (dNext <= outerLimit + 0.35f || bEdgeDist <= edgeInnerLimit + 1.10f) {
                    val ang1 = atan2(dy.toDouble(), dx.toDouble())
                    val ang2 = atan2(bDy.toDouble(), bDx.toDouble())
                    var diff = ang2 - ang1
                    while (diff > PI) diff -= 2.0 * PI
                    while (diff < -PI) diff += 2.0 * PI
                    totalSweep += diff
                }
            }
        }
        val last = points.last()
        val ldx = last.x - tx
        val ldy = last.y - ty
        val edgeLast = hypot(maxOf(0f, abs(ldx) - halfW), maxOf(0f, abs(ldy) - halfH))
        val dLast = hypot(ldx, ldy)
        if (edgeLast < minEdgeDist) minEdgeDist = edgeLast
        if (dLast <= outerLimit || edgeLast <= edgeInnerLimit + 0.85f) {
            nearbyCount++
            val q = (if (ldx >= 0f) 0 else 1) or (if (ldy >= 0f) 0 else 2)
            quadMask = quadMask or (1 shl q)
        }

        if (minEdgeDist > edgeInnerLimit || nearbyCount < 5) return 0f

        val quadCount = Integer.bitCount(quadMask)
        val targetSweep = 1.50 * PI // ~270 degrees across all 4 quadrants

        // Full 4-quadrant wrap (>= 270°)
        if (quadCount == 4 && abs(totalSweep) >= targetSweep) {
            return 1.0f
        }

        // Closed or nearly closed body contour around target (head near body segment k >= 5)
        if (quadCount >= 3) {
            val head = points[0]
            for (k in 5 until points.size) {
                if (hypot(head.x - points[k].x, head.y - points[k].y) <= gapTol) {
                    if (pointInPolygon(points, k + 1, tx, ty)) {
                        return 1.0f
                    }
                }
            }
        }

        // Preview ratio while actively coiling around trunk (at least 2 quadrants)
        return if (quadCount >= 2) {
            (abs(totalSweep) / targetSweep).toFloat().coerceIn(0f, 0.95f)
        } else {
            0f
        }
    }

    /**
     * Detects a true closed loop formed by head coming near body segment [k >= 6]
     * with meaningful enclosed polygon area (>= 1.8 tiles^2), avoiding false triggers on straight slithering.
     */
    fun detectClosedLoopPolygon(points: List<SnakePoint>): List<SnakePoint>? {
        if (points.size < 8) return null
        val head = points[0]
        for (k in 6 until points.size) {
            val d = hypot(head.x - points[k].x, head.y - points[k].y)
            if (d <= 1.20f) {
                val poly = points.subList(0, k + 1)
                if (polygonArea(poly) >= 1.8f) {
                    return poly.toList()
                }
            }
        }
        return null
    }

    fun isPointInClosedLoop(points: List<SnakePoint>, px: Float, py: Float): List<SnakePoint>? {
        val poly = detectClosedLoopPolygon(points) ?: return null
        return if (pointInPolygon(poly, poly.size, px, py)) poly else null
    }

    fun evaluateClosedLoopEffects(
        points: List<SnakePoint>,
        nodes: List<ResourceNode>,
        drops: List<WorldDropItem>,
        enemies: List<DungeonEnemy>
    ): ClosedLoopEvaluation? {
        val poly = detectClosedLoopPolygon(points) ?: return null
        val count = poly.size
        val nodeIds = HashSet<String>()
        for (n in nodes) {
            if (n.looted || n.regrowthRemainingSec > 0f) continue
            if (n.type == ResourceNodeType.UNDERGROUND_ENTRANCE ||
                n.type == ResourceNodeType.UNDERGROUND_EXIT ||
                n.type.chestTier != null ||
                n.type == ResourceNodeType.MINECART_PROP ||
                n.type == ResourceNodeType.STUMP ||
                n.type == ResourceNodeType.EVOLUTION_SHRINE ||
                n.type == ResourceNodeType.FROZEN_POND ||
                n.type == ResourceNodeType.METEOR_CRATER
            ) continue
            if (n.type.requiresLoop && points.size < n.type.requiredSnakeLength) continue
            if (pointInPolygon(poly, count, n.centerX(), n.centerY())) {
                nodeIds.add(n.id)
            }
        }
        val dropIds = HashSet<String>()
        for (dr in drops) {
            if (pointInPolygon(poly, count, dr.x, dr.y)) {
                dropIds.add(dr.id)
            }
        }
        val enemyIds = HashSet<String>()
        for (en in enemies) {
            if (en.hp > 0f && pointInPolygon(poly, count, en.x, en.y)) {
                enemyIds.add(en.id)
            }
        }
        if (nodeIds.isEmpty() && dropIds.isEmpty() && enemyIds.isEmpty()) return null
        return ClosedLoopEvaluation(
            polygonPoints = poly,
            enclosedNodeIds = nodeIds,
            enclosedDropIds = dropIds,
            enclosedEnemyIds = enemyIds
        )
    }

    private fun polygonArea(poly: List<SnakePoint>): Float {
        if (poly.size < 3) return 0f
        var sum = 0f
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[(i + 1) % poly.size]
            sum += (a.x * b.y - b.x * a.y)
        }
        return abs(sum) * 0.5f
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

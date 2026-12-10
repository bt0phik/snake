package com.example.survival.engine

import com.example.model.Direction
import com.example.model.GridPos
import com.example.model.packPos
import com.example.survival.model.ResourceNode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

object SurvivalMovementEngine {

    /**
     * Computes the next segment list when reversing backwards without turning the snake 180 degrees.
     * The head moves back into segments[1], the body slides backward, and the tail extends away from
     * segments[n - 2] (falling back to any open neighbor of tail if needed).
     * Returns null if blocked by an obstacle or own body.
     */
    fun computeReverseStep(
        segments: List<GridPos>,
        headDirection: Direction,
        isBlocked: (Int, Int) -> Boolean
    ): List<GridPos>? {
        if (segments.isEmpty()) return null
        if (segments.size == 1) {
            val back = GridPos(segments[0].x - headDirection.dx, segments[0].y - headDirection.dy)
            return if (isBlocked(back.x, back.y)) null else listOf(back)
        }

        val n = segments.size
        val tail = segments[n - 1]
        val prevTail = segments[n - 2]
        val preferredDx = (tail.x - prevTail.x).coerceIn(-1, 1)
        val preferredDy = (tail.y - prevTail.y).coerceIn(-1, 1)

        val occupiedExceptHead = HashSet<Long>(n)
        for (i in 1 until n) {
            occupiedExceptHead.add(packPos(segments[i].x, segments[i].y))
        }

        val candidates = ArrayList<GridPos>(4)
        if (preferredDx != 0 || preferredDy != 0) {
            candidates.add(GridPos(tail.x + preferredDx, tail.y + preferredDy))
        }
        for (dir in Direction.entries) {
            val p = tail.move(dir)
            if (p != prevTail && p !in candidates) {
                candidates.add(p)
            }
        }

        val chosenNewTail = candidates.firstOrNull { cand ->
            !isBlocked(cand.x, cand.y) && packPos(cand.x, cand.y) !in occupiedExceptHead
        } ?: return null

        val result = ArrayList<GridPos>(n)
        for (i in 1 until n) {
            result.add(segments[i])
        }
        result.add(chosenNewTail)
        return result
    }

    /**
     * Forgiving enclosure detector: returns IDs of surroundable resource nodes that lie inside a
     * closed or ~255-degree coiled loop of the snake's body (or flood-fill bounded within 5 tiles).
     */
    fun findSurroundedNodeIds(
        segments: List<GridPos>,
        nodes: List<ResourceNode>
    ): Set<String> {
        if (segments.size < 4 || nodes.isEmpty()) return emptySet()

        var minSx = Int.MAX_VALUE
        var maxSx = Int.MIN_VALUE
        var minSy = Int.MAX_VALUE
        var maxSy = Int.MIN_VALUE
        val bodySet = HashSet<Long>(segments.size * 2)
        for (s in segments) {
            if (s.x < minSx) minSx = s.x
            if (s.x > maxSx) maxSx = s.x
            if (s.y < minSy) minSy = s.y
            if (s.y > maxSy) maxSy = s.y
            bodySet.add(packPos(s.x, s.y))
        }

        val surrounded = HashSet<String>()
        for (node in nodes) {
            if (!node.type.requiresLoop || node.looted || node.regrowthRemainingSec > 0f) continue
            if (node.gx !in minSx..maxSx || node.gy !in minSy..maxSy) continue

            // Sum signed angular sweep around the resource node along the snake's body
            var totalSweep = 0.0
            var minSegDist = Float.MAX_VALUE
            var nearbySegments = 0
            for (i in 0 until segments.lastIndex) {
                val a = segments[i]
                val b = segments[i + 1]
                val d = hypot((a.x - node.gx).toFloat(), (a.y - node.gy).toFloat())
                if (d < minSegDist) minSegDist = d
                if (d <= 3.8f) nearbySegments++

                val ang1 = atan2((a.y - node.gy).toDouble(), (a.x - node.gx).toDouble())
                val ang2 = atan2((b.y - node.gy).toDouble(), (b.x - node.gx).toDouble())
                var diff = ang2 - ang1
                while (diff > PI) diff -= 2.0 * PI
                while (diff < -PI) diff += 2.0 * PI
                totalSweep += diff
            }
            val last = segments.last()
            val dLast = hypot((last.x - node.gx).toFloat(), (last.y - node.gy).toFloat())
            if (dLast < minSegDist) minSegDist = dLast
            if (dLast <= 3.8f) nearbySegments++

            // ~250 degrees angular wrap + snake coils close enough (or strict flood-fill enclosed)
            val sweepEnough = abs(totalSweep) >= 1.38 * PI && minSegDist <= 2.6f && nearbySegments >= 5
            if (sweepEnough || isFloodFillEnclosed(node.gx, node.gy, bodySet, minSx - 1, maxSx + 1, minSy - 1, maxSy + 1)) {
                surrounded.add(node.id)
            }
        }
        return surrounded
    }

    private fun isFloodFillEnclosed(
        startX: Int,
        startY: Int,
        walls: Set<Long>,
        boundMinX: Int,
        boundMaxX: Int,
        boundMinY: Int,
        boundMaxY: Int
    ): Boolean {
        if ((boundMaxX - boundMinX) > 12 || (boundMaxY - boundMinY) > 12) return false
        val visited = HashSet<Long>(64)
        val queue = ArrayDeque<GridPos>(64)
        queue.addLast(GridPos(startX, startY))
        visited.add(packPos(startX, startY))

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur.x <= boundMinX || cur.x >= boundMaxX || cur.y <= boundMinY || cur.y >= boundMaxY) {
                return false // Reached outside bounding box -> not enclosed
            }
            for (dir in Direction.entries) {
                val nx = cur.x + dir.dx
                val ny = cur.y + dir.dy
                val key = packPos(nx, ny)
                if (key !in walls && key !in visited) {
                    visited.add(key)
                    if (visited.size > 80) return false
                    queue.addLast(GridPos(nx, ny))
                }
            }
        }
        return true
    }
}

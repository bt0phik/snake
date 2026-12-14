package com.example.survival.multiplayer

import com.example.survival.model.RemotePlayerState
import com.example.survival.model.SnakePoint
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class RemotePlayerInterpolator {

    private data class BufferedSnapshot(
        val state: RemotePlayerState,
        val correctedTimeMs: Long
    )

    private class PlayerBuffer {
        val snapshots = ArrayList<BufferedSnapshot>(16)
        var estimatedOffsetMs: Long? = null
        var lastLocalReceiveMs: Long = 0L
        var departingAtLocalMs: Long? = null
    }

    private val buffers = ConcurrentHashMap<String, PlayerBuffer>()

    fun pushSnapshot(raw: RemotePlayerState, localReceiveMs: Long = System.currentTimeMillis()) {
        if (raw.playerId.isBlank()) return
        val buf = buffers.computeIfAbsent(raw.playerId) { PlayerBuffer() }
        synchronized(buf) {
            buf.departingAtLocalMs = null
            buf.lastLocalReceiveMs = localReceiveMs

            val correctedMs = if (raw.timestampMs > 0L) {
                val sampleOffset = localReceiveMs - raw.timestampMs
                val prevOffset = buf.estimatedOffsetMs
                val updatedOffset = if (prevOffset == null || abs(sampleOffset - prevOffset) > 4_000L) {
                    sampleOffset
                } else {
                    (prevOffset * 0.85 + sampleOffset * 0.15).toLong()
                }
                buf.estimatedOffsetMs = updatedOffset
                raw.timestampMs + updatedOffset
            } else {
                localReceiveMs
            }

            val prevLatest = buf.snapshots.lastOrNull()
            if (prevLatest != null &&
                (prevLatest.state.isUnderground != raw.isUnderground || prevLatest.state.dungeonId != raw.dungeonId)
            ) {
                // Layer/dimension switch: reset buffer so we don't lerp across surface <-> dungeon
                buf.snapshots.clear()
            }

            val lastTime = buf.snapshots.lastOrNull()?.correctedTimeMs ?: Long.MIN_VALUE
            val monotonicTime = if (correctedMs <= lastTime) lastTime + 16L else correctedMs
            buf.snapshots.add(BufferedSnapshot(raw, monotonicTime))
            while (buf.snapshots.size > MAX_BUFFER_SIZE) {
                buf.snapshots.removeAt(0)
            }
        }
    }

    fun markDeparting(playerId: String, nowMs: Long = System.currentTimeMillis()) {
        val buf = buffers[playerId] ?: return
        synchronized(buf) {
            if (buf.departingAtLocalMs == null) {
                buf.departingAtLocalMs = nowMs
            }
        }
    }

    fun remove(playerId: String) {
        buffers.remove(playerId)
    }

    fun clear() {
        buffers.clear()
    }

    fun sampleInterpolated(nowMs: Long = System.currentTimeMillis()): List<RemotePlayerState> {
        if (buffers.isEmpty()) return emptyList()
        val result = ArrayList<RemotePlayerState>(buffers.size)
        val targetRenderMs = nowMs - RENDER_DELAY_MS
        val toRemove = ArrayList<String>()

        for ((playerId, buf) in buffers) {
            synchronized(buf) {
                val depMs = buf.departingAtLocalMs
                val alpha = when {
                    depMs != null -> {
                        val elapsed = (nowMs - depMs).coerceAtLeast(0L)
                        if (elapsed >= DEPART_FADE_MS) {
                            toRemove.add(playerId)
                            continue
                        }
                        1f - (elapsed.toFloat() / DEPART_FADE_MS.toFloat())
                    }
                    else -> {
                        val staleMs = (nowMs - buf.lastLocalReceiveMs).coerceAtLeast(0L)
                        when {
                            staleMs <= STALE_FADE_START_MS -> 1f
                            staleMs >= STALE_REMOVE_MS -> {
                                toRemove.add(playerId)
                                continue
                            }
                            else -> {
                                val t = (staleMs - STALE_FADE_START_MS).toFloat() / (STALE_REMOVE_MS - STALE_FADE_START_MS).toFloat()
                                (1f - t * 0.72f).coerceIn(0.28f, 1f)
                            }
                        }
                    }
                }

                val snaps = buf.snapshots
                if (snaps.isEmpty()) continue
                if (snaps.size == 1) {
                    result.add(snaps[0].state.copy(renderAlpha = alpha))
                    continue
                }

                val first = snaps.first()
                val last = snaps.last()

                val interpolated = when {
                    targetRenderMs <= first.correctedTimeMs -> {
                        first.state.copy(renderAlpha = alpha)
                    }
                    targetRenderMs >= last.correctedTimeMs -> {
                        // Bounded dead-reckoning extrapolation on last velocity
                        val prev = snaps[snaps.size - 2]
                        val dtPacketMs = (last.correctedTimeMs - prev.correctedTimeMs).coerceAtLeast(16L)
                        val extrapMs = (targetRenderMs - last.correctedTimeMs).coerceIn(0L, MAX_EXTRAPOLATE_MS)
                        if (extrapMs <= 0L || last.state.snakePoints.isEmpty() || prev.state.snakePoints.isEmpty()) {
                            last.state.copy(renderAlpha = alpha)
                        } else {
                            val h0 = prev.state.snakePoints.first()
                            val h1 = last.state.snakePoints.first()
                            val dtPacketSec = dtPacketMs / 1000f
                            var vx = (h1.x - h0.x) / dtPacketSec
                            var vy = (h1.y - h0.y) / dtPacketSec
                            val speed = hypot(vx, vy)
                            if (speed > MAX_EXTRAP_SPEED_TILES_PER_SEC) {
                                val s = MAX_EXTRAP_SPEED_TILES_PER_SEC / speed
                                vx *= s
                                vy *= s
                            }
                            val extrapSec = extrapMs / 1000f
                            val dx = vx * extrapSec
                            val dy = vy * extrapSec
                            val shiftedPts = last.state.snakePoints.map { pt ->
                                SnakePoint(pt.x + dx, pt.y + dy)
                            }
                            last.state.copy(snakePoints = shiftedPts, renderAlpha = alpha)
                        }
                    }
                    else -> {
                        var loIdx = 0
                        for (i in 0 until snaps.size - 1) {
                            if (snaps[i + 1].correctedTimeMs >= targetRenderMs) {
                                loIdx = i
                                break
                            }
                        }
                        val a = snaps[loIdx]
                        val b = snaps[loIdx + 1]
                        val span = (b.correctedTimeMs - a.correctedTimeMs).coerceAtLeast(1L)
                        val t = ((targetRenderMs - a.correctedTimeMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                        blendStates(a.state, b.state, t, alpha)
                    }
                }
                result.add(interpolated)
            }
        }

        for (id in toRemove) {
            buffers.remove(id)
        }
        return result
    }

    private fun blendStates(
        a: RemotePlayerState,
        b: RemotePlayerState,
        t: Float,
        alpha: Float
    ): RemotePlayerState {
        val ptsA = a.snakePoints
        val ptsB = b.snakePoints
        val blendedPts = when {
            ptsA.isEmpty() -> ptsB
            ptsB.isEmpty() -> ptsA
            else -> {
                val headDist = hypot(ptsB.first().x - ptsA.first().x, ptsB.first().y - ptsA.first().y)
                if (headDist > TELEPORT_SNAP_THRESHOLD) {
                    if (t < 0.5f) ptsA else ptsB
                } else {
                    val targetCount = maxOf(ptsA.size, ptsB.size).coerceIn(2, 48)
                    val resA = resamplePolyline(ptsA, targetCount)
                    val resB = resamplePolyline(ptsB, targetCount)
                    List(targetCount) { idx ->
                        val pa = resA[idx]
                        val pb = resB[idx]
                        SnakePoint(
                            x = pa.x + (pb.x - pa.x) * t,
                            y = pa.y + (pb.y - pa.y) * t
                        )
                    }
                }
            }
        }

        val angleDelta = atan2(
            sin((b.headAngleRad - a.headAngleRad).toDouble()),
            cos((b.headAngleRad - a.headAngleRad).toDouble())
        ).toFloat()
        val blendedAngle = a.headAngleRad + angleDelta * t

        return b.copy(
            snakePoints = blendedPts,
            headAngleRad = blendedAngle,
            hp = a.hp + (b.hp - a.hp) * t,
            renderAlpha = alpha
        )
    }

    private fun resamplePolyline(pts: List<SnakePoint>, count: Int): List<SnakePoint> {
        if (pts.size <= 1) {
            val only = pts.firstOrNull() ?: SnakePoint(0f, 0f)
            return List(count) { only }
        }
        val cumLen = FloatArray(pts.size)
        var total = 0f
        for (i in 1 until pts.size) {
            total += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
            cumLen[i] = total
        }
        if (total <= 0.001f) {
            return List(count) { pts.first() }
        }
        val out = ArrayList<SnakePoint>(count)
        var segIdx = 0
        for (k in 0 until count) {
            val targetD = (k.toFloat() / (count - 1).coerceAtLeast(1)) * total
            while (segIdx < pts.size - 2 && cumLen[segIdx + 1] < targetD) {
                segIdx++
            }
            val segStart = cumLen[segIdx]
            val segEnd = cumLen[segIdx + 1]
            val segSpan = (segEnd - segStart).coerceAtLeast(0.0001f)
            val f = ((targetD - segStart) / segSpan).coerceIn(0f, 1f)
            val p0 = pts[segIdx]
            val p1 = pts[segIdx + 1]
            out.add(SnakePoint(p0.x + (p1.x - p0.x) * f, p0.y + (p1.y - p0.y) * f))
        }
        return out
    }

    companion object {
        private const val MAX_BUFFER_SIZE = 16
        private const val RENDER_DELAY_MS = 85L
        private const val MAX_EXTRAPOLATE_MS = 180L
        private const val MAX_EXTRAP_SPEED_TILES_PER_SEC = 9.0f
        private const val TELEPORT_SNAP_THRESHOLD = 9.0f
        private const val DEPART_FADE_MS = 750L
        private const val STALE_FADE_START_MS = 2_800L
        private const val STALE_REMOVE_MS = 9_000L
    }
}

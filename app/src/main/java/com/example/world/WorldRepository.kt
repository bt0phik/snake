package com.example.world

import com.example.model.AppleItem
import com.example.model.AppleType
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.model.SecretItem
import com.example.model.packPos
import kotlin.math.hypot
import kotlin.random.Random

class WorldRepository(
    seed: Long = 20261210L
) {
    private var generator = WorldGenerator(seed)

    // LRU chunk cache keeping at most 72 nearby chunks in memory
    private val chunkCache = object : LinkedHashMap<Long, WorldChunk>(80, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, WorldChunk>?): Boolean {
            return size > 72
        }
    }

    // Explored world cells stored at 2x2 granularity for memory-efficient minimap rendering
    private val exploredCells = HashSet<Long>(4096)
    private val discoveredSecretPositions = HashSet<Long>()
    private val activeApples = LinkedHashMap<Long, AppleItem>()

    fun resetForNewRun(seed: Long) {
        generator = WorldGenerator(seed)
        chunkCache.clear()
        exploredCells.clear()
        discoveredSecretPositions.clear()
        activeApples.clear()
    }

    fun getChunk(cx: Int, cy: Int): WorldChunk {
        val key = packPos(cx, cy)
        return chunkCache[key] ?: generator.generateChunk(cx, cy).also { chunkCache[key] = it }
    }

    fun getTile(gx: Int, gy: Int): TileData {
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        return getChunk(cx, cy).tileAt(lx, ly)
    }

    fun getBiomeAt(gx: Int, gy: Int): BiomeType = getTile(gx, gy).dominantBiome

    fun isObstacleAt(gx: Int, gy: Int): Boolean = getTile(gx, gy).obstacle != ObstacleType.NONE

    fun ensureChunksAround(centerGx: Int, centerGy: Int, chunkRadius: Int = 2) {
        val ccx = Math.floorDiv(centerGx, CHUNK_SIZE)
        val ccy = Math.floorDiv(centerGy, CHUNK_SIZE)
        for (dy in -chunkRadius..chunkRadius) {
            for (dx in -chunkRadius..chunkRadius) {
                getChunk(ccx + dx, ccy + dy)
            }
        }
    }

    fun markExploredAround(gx: Int, gy: Int, radiusTiles: Int = 7) {
        if (exploredCells.size > 30_000) return
        val rSq = radiusTiles * radiusTiles
        for (dy in -radiusTiles..radiusTiles) {
            for (dx in -radiusTiles..radiusTiles) {
                if (dx * dx + dy * dy <= rSq) {
                    val ex = Math.floorDiv(gx + dx, 2)
                    val ey = Math.floorDiv(gy + dy, 2)
                    exploredCells.add(packPos(ex, ey))
                }
            }
        }
    }

    fun isExplored(gx: Int, gy: Int): Boolean {
        val ex = Math.floorDiv(gx, 2)
        val ey = Math.floorDiv(gy, 2)
        return packPos(ex, ey) in exploredCells
    }

    fun exploredCount(): Int = exploredCells.size

    fun getVisibleSecrets(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<SecretItem> {
        val minCx = Math.floorDiv(minGx, CHUNK_SIZE)
        val maxCx = Math.floorDiv(maxGx, CHUNK_SIZE)
        val minCy = Math.floorDiv(minGy, CHUNK_SIZE)
        val maxCy = Math.floorDiv(maxGy, CHUNK_SIZE)
        val result = ArrayList<SecretItem>()
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                val secret = getChunk(cx, cy).secret ?: continue
                if (secret.pos.x in minGx..maxGx && secret.pos.y in minGy..maxGy) {
                    val key = packPos(secret.pos.x, secret.pos.y)
                    result.add(secret.copy(discovered = key in discoveredSecretPositions))
                }
            }
        }
        return result
    }

    fun checkAndDiscoverSecretNear(head: GridPos): SecretItem? {
        val minCx = Math.floorDiv(head.x - 1, CHUNK_SIZE)
        val maxCx = Math.floorDiv(head.x + 1, CHUNK_SIZE)
        val minCy = Math.floorDiv(head.y - 1, CHUNK_SIZE)
        val maxCy = Math.floorDiv(head.y + 1, CHUNK_SIZE)
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                val secret = getChunk(cx, cy).secret ?: continue
                val key = packPos(secret.pos.x, secret.pos.y)
                if (key !in discoveredSecretPositions) {
                    val dx = kotlin.math.abs(secret.pos.x - head.x)
                    val dy = kotlin.math.abs(secret.pos.y - head.y)
                    if (dx <= 1 && dy <= 1) {
                        discoveredSecretPositions.add(key)
                        return secret.copy(discovered = true)
                    }
                }
            }
        }
        return null
    }

    fun getApplesSnapshot(): List<AppleItem> = activeApples.values.toList()

    fun consumeAppleAt(pos: GridPos): AppleItem? {
        return activeApples.remove(packPos(pos.x, pos.y))
    }

    fun maintainApplesAround(
        head: GridPos,
        snakeBodySet: Set<Long>,
        random: Random,
        targetCount: Int = 22
    ) {
        // Despawn apples that are too far from the snake
        val iterator = activeApples.entries.iterator()
        var nearbyCount = 0
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val pos = entry.value.pos
            val dist = hypot((pos.x - head.x).toFloat(), (pos.y - head.y).toFloat())
            if (dist > 36f) {
                iterator.remove()
            } else if (dist <= 12f) {
                nearbyCount++
            }
        }

        // Guarantee a couple of close apples right away for immediate reward
        var attempts = 0
        while (nearbyCount < 3 && attempts < 40) {
            attempts++
            val angle = random.nextFloat() * 6.283185f
            val r = 4f + random.nextFloat() * 7f
            val ax = head.x + kotlin.math.round(kotlin.math.cos(angle) * r).toInt()
            val ay = head.y + kotlin.math.round(kotlin.math.sin(angle) * r).toInt()
            if (tryPlaceApple(ax, ay, snakeBodySet, random, forceStarterVariety = activeApples.isEmpty())) {
                nearbyCount++
            }
        }

        // Fill remaining apples in wider exploration ring (8..26 tiles)
        attempts = 0
        while (activeApples.size < targetCount && attempts < 80) {
            attempts++
            val angle = random.nextFloat() * 6.283185f
            val r = 7f + random.nextFloat() * 19f
            val ax = head.x + kotlin.math.round(kotlin.math.cos(angle) * r).toInt()
            val ay = head.y + kotlin.math.round(kotlin.math.sin(angle) * r).toInt()
            tryPlaceApple(ax, ay, snakeBodySet, random, forceStarterVariety = false)
        }
    }

    private fun tryPlaceApple(
        gx: Int,
        gy: Int,
        snakeBodySet: Set<Long>,
        random: Random,
        forceStarterVariety: Boolean
    ): Boolean {
        val key = packPos(gx, gy)
        if (key in activeApples || key in snakeBodySet) return false
        val tile = getTile(gx, gy)
        if (tile.obstacle != ObstacleType.NONE) return false

        val appleType = if (forceStarterVariety) {
            AppleType.RED
        } else {
            generator.pickAppleTypeForBiome(tile.dominantBiome, random.nextFloat())
        }
        activeApples[key] = AppleItem(
            pos = GridPos(gx, gy),
            type = appleType,
            phaseOffset = random.nextFloat() * 6.283185f
        )
        return true
    }
}

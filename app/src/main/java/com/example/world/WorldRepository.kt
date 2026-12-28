package com.example.world

import com.example.model.AppleItem
import com.example.model.AppleType
import com.example.model.BiomeType
import com.example.model.DecorType
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.model.SecretItem
import com.example.model.packPos
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random

class WorldRepository(
    seed: Long = FIXED_WORLD_SEED,
    private val smallBiomes: Boolean = false
) {
    private var generator = WorldGenerator(seed, worldGenVersion = if (smallBiomes) 2 else 1, smallBiomes = smallBiomes)
    private var noObstacles: Boolean = false

    // LRU chunk cache keeping up to 120 nearby chunks in memory so backtracking is instant
    private val chunkCache = object : LinkedHashMap<Long, WorldChunk>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, WorldChunk>?): Boolean {
            return size > 120
        }
    }

    // Explored world cells stored at 2x2 granularity for memory-efficient minimap fog-of-war
    private val exploredCells = HashSet<Long>(8192)
    // Exact trail cells (2x2 buckets) directly visited by the snake head
    private val visitedTrailCells = HashSet<Long>(2048)
    private val discoveredSecretPositions = HashSet<Long>()
    private val spawnedRewardGroves = HashSet<Long>()
    private val destroyedObstacles = HashMap<Long, ObstacleType>()
    private val activeApples = LinkedHashMap<Long, AppleItem>()
    private val classicStructureCache = object : LinkedHashMap<Long, ClassicStructureLayout?>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ClassicStructureLayout?>?): Boolean {
            return size > 128
        }
    }

    fun resetForNewRun(seed: Long = FIXED_WORLD_SEED, noObstacles: Boolean = false) {
        this.noObstacles = noObstacles
        generator = WorldGenerator(
            seed = seed,
            worldGenVersion = if (smallBiomes) 2 else 1,
            smallBiomes = smallBiomes,
            noObstacles = noObstacles
        )
        chunkCache.clear()
        exploredCells.clear()
        visitedTrailCells.clear()
        discoveredSecretPositions.clear()
        spawnedRewardGroves.clear()
        destroyedObstacles.clear()
        activeApples.clear()
        classicStructureCache.clear()
    }

    fun getClassicStructureInSector(sx: Int, sy: Int): ClassicStructureLayout? {
        if (smallBiomes) return null
        val key = packPos(sx, sy)
        if (classicStructureCache.containsKey(key)) return classicStructureCache[key]
        val candidate = ClassicStructureGenerator.generateInSector(
            sx = sx,
            sy = sy,
            seed = generator.seed,
            biomeProvider = { gx, gy -> generator.evaluateBiomeAndColors(gx, gy).dominantBiome }
        )
        // Never overlap a chunk secret landmark
        val finalLayout = if (candidate != null && overlapsAnySecret(candidate)) null else candidate
        classicStructureCache[key] = finalLayout
        return finalLayout
    }

    private fun overlapsAnySecret(s: ClassicStructureLayout): Boolean {
        val minCx = Math.floorDiv(s.minX - 3, CHUNK_SIZE)
        val maxCx = Math.floorDiv(s.maxX + 3, CHUNK_SIZE)
        val minCy = Math.floorDiv(s.minY - 3, CHUNK_SIZE)
        val maxCy = Math.floorDiv(s.maxY + 3, CHUNK_SIZE)
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                val secret = chunkCache[packPos(cx, cy)]?.secret ?: continue
                if (secret.pos.x in (s.minX - 3)..(s.maxX + 3) &&
                    secret.pos.y in (s.minY - 3)..(s.maxY + 3)
                ) {
                    return true
                }
            }
        }
        return false
    }

    fun getVisibleClassicStructures(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int): List<ClassicStructureLayout> {
        if (smallBiomes) return emptyList()
        val range = ClassicStructureGenerator.sectorRangeForArea(minGx, maxGx, minGy, maxGy)
        val list = ArrayList<ClassicStructureLayout>(6)
        for (sy in range[2]..range[3]) {
            for (sx in range[0]..range[1]) {
                val st = getClassicStructureInSector(sx, sy) ?: continue
                if (st.maxX + 2 >= minGx && st.minX - 2 <= maxGx && st.maxY + 2 >= minGy && st.minY - 2 <= maxGy) {
                    list.add(st)
                }
            }
        }
        return list
    }

    fun isInsideStructureClearing(gx: Int, gy: Int): Boolean {
        if (smallBiomes) return false
        val list = getVisibleClassicStructures(gx - 2, gx + 2, gy - 2, gy + 2)
        return list.any { it.isInClearing(gx, gy) }
    }

    fun isStructureWallAt(gx: Int, gy: Int): Boolean {
        if (smallBiomes) return false
        val p = GridPos(gx, gy)
        val list = getVisibleClassicStructures(gx, gx, gy, gy)
        return list.any { p in it.wallPositions || p in it.solidPropPositions }
    }

    fun getChunk(cx: Int, cy: Int): WorldChunk {
        val key = packPos(cx, cy)
        val existing = chunkCache[key]
        if (existing != null) return existing
        val created = generator.generateChunk(cx, cy)
        if (destroyedObstacles.isNotEmpty()) {
            val baseX = cx * CHUNK_SIZE
            val baseY = cy * CHUNK_SIZE
            for (ly in 0 until CHUNK_SIZE) {
                for (lx in 0 until CHUNK_SIZE) {
                    val idx = ly * CHUNK_SIZE + lx
                    if (created.tiles[idx].obstacle != ObstacleType.NONE &&
                        packPos(baseX + lx, baseY + ly) in destroyedObstacles
                    ) {
                        created.tiles[idx] = created.tiles[idx].copy(obstacle = ObstacleType.NONE)
                    }
                }
            }
        }
        if (!smallBiomes) {
            val baseX = cx * CHUNK_SIZE
            val baseY = cy * CHUNK_SIZE
            val structures = getVisibleClassicStructures(baseX - 2, baseX + CHUNK_SIZE + 1, baseY - 2, baseY + CHUNK_SIZE + 1)
            if (structures.isNotEmpty()) {
                for (ly in 0 until CHUNK_SIZE) {
                    for (lx in 0 until CHUNK_SIZE) {
                        val idx = ly * CHUNK_SIZE + lx
                        if (created.tiles[idx].obstacle != ObstacleType.NONE) {
                            val gx = baseX + lx
                            val gy = baseY + ly
                            if (structures.any { it.isInClearing(gx, gy) }) {
                                created.tiles[idx] = created.tiles[idx].copy(obstacle = ObstacleType.NONE)
                            }
                        }
                    }
                }
            }
        }
        chunkCache[key] = created
        return created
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

    fun isDestructibleObstacle(type: ObstacleType): Boolean = type != ObstacleType.NONE

    fun destroyObstacleAt(gx: Int, gy: Int): ObstacleType? {
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        val chunk = getChunk(cx, cy)
        val idx = ly * CHUNK_SIZE + lx
        val tile = chunk.tiles[idx]
        if (!isDestructibleObstacle(tile.obstacle)) return null
        val removed = tile.obstacle
        chunk.tiles[idx] = tile.copy(obstacle = ObstacleType.NONE)
        destroyedObstacles[packPos(gx, gy)] = removed
        return removed
    }

    fun restoreDestroyedObstacle(
        gx: Int,
        gy: Int,
        snakeBodySet: Set<Long> = emptySet()
    ): ObstacleType? {
        if (noObstacles) return null
        val key = packPos(gx, gy)
        val original = destroyedObstacles[key] ?: return null
        if (key in snakeBodySet || key in activeApples) return null
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        val chunk = chunkCache[packPos(cx, cy)]
        if (chunk != null) {
            val idx = ly * CHUNK_SIZE + lx
            chunk.tiles[idx] = chunk.tiles[idx].copy(obstacle = original)
        }
        destroyedObstacles.remove(key)
        return original
    }

    fun consumeDestroyedObstacleRecord(gx: Int, gy: Int): ObstacleType? {
        return destroyedObstacles.remove(packPos(gx, gy))
    }

    fun canPlaceDynamicObstacleAt(gx: Int, gy: Int): Boolean {
        if (noObstacles) return false
        if (hypot(gx.toFloat(), gy.toFloat()) < 7f) return false
        if ((gx and 1) == 0 && (gy and 1) == 0) return false
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        val chunk = getChunk(cx, cy)
        val secret = chunk.secret
        if (secret != null && abs(gx - secret.pos.x) <= 2 && abs(gy - secret.pos.y) <= 2) {
            return false
        }
        if (isInsideStructureClearing(gx, gy)) return false
        val tile = chunk.tileAt(lx, ly)
        return tile.obstacle == ObstacleType.NONE && tile.decor != DecorType.ANCIENT_TILE
    }

    fun countObstaclesInRadius(gx: Int, gy: Int, radius: Int): Int {
        var count = 0
        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                if (isObstacleAt(gx + dx, gy + dy)) {
                    count++
                }
            }
        }
        return count
    }

    fun placeDynamicObstacleAt(
        gx: Int,
        gy: Int,
        preferredObstacle: ObstacleType? = null,
        rVar: Float = 0.5f
    ): ObstacleType? {
        if (!canPlaceDynamicObstacleAt(gx, gy)) return null
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        val lx = Math.floorMod(gx, CHUNK_SIZE)
        val ly = Math.floorMod(gy, CHUNK_SIZE)
        val chunk = getChunk(cx, cy)
        val idx = ly * CHUNK_SIZE + lx
        val tile = chunk.tiles[idx]
        val chosen = preferredObstacle?.takeIf { it != ObstacleType.NONE }
            ?: generator.pickObstacleForBiome(tile.tileBiome, rVar)
        chunk.tiles[idx] = tile.copy(
            obstacle = chosen,
            decor = DecorType.NONE,
            decorVariant = rVar
        )
        return chosen
    }

    fun ensureChunksAround(centerGx: Int, centerGy: Int, chunkRadius: Int = 2, elapsedTimeSec: Float = 0f) {
        val ccx = Math.floorDiv(centerGx, CHUNK_SIZE)
        val ccy = Math.floorDiv(centerGy, CHUNK_SIZE)
        for (dy in -chunkRadius..chunkRadius) {
            for (dx in -chunkRadius..chunkRadius) {
                val chunk = getChunk(ccx + dx, ccy + dy)
                if (chunk.isRewardGrove && chunk.secret != null) {
                    val groveKey = packPos(ccx + dx, ccy + dy)
                    if (spawnedRewardGroves.add(groveKey)) {
                        spawnGroveRewardApples(chunk.secret.pos, chunk.tiles[0].dominantBiome, elapsedTimeSec)
                    }
                }
            }
        }
    }

    private fun spawnGroveRewardApples(center: GridPos, biome: BiomeType, elapsedTimeSec: Float = 0f) {
        val offsets = listOf(GridPos(-1, 0), GridPos(1, 0), GridPos(0, -1), GridPos(0, 1))
        var placed = 0
        for (off in offsets) {
            if (placed >= 2) break
            val ax = center.x + off.x
            val ay = center.y + off.y
            val key = packPos(ax, ay)
            if (key !in activeApples && !isObstacleAt(ax, ay) && !isStructureWallAt(ax, ay)) {
                val rareApple = generator.pickAppleTypeForBiome(biome, 0.55f + placed * 0.25f)
                activeApples[key] = AppleItem(
                    pos = GridPos(ax, ay),
                    type = rareApple,
                    phaseOffset = placed * 1.4f,
                    spawnTimeSec = elapsedTimeSec
                )
                placed++
            }
        }
    }

    fun markExploredAround(gx: Int, gy: Int, radiusTiles: Int = 9) {
        if (visitedTrailCells.size < 16_000) {
            visitedTrailCells.add(packPos(Math.floorDiv(gx, 2), Math.floorDiv(gy, 2)))
        }
        if (exploredCells.size > 60_000) return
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

    fun isVisitedTrail(gx: Int, gy: Int): Boolean {
        val ex = Math.floorDiv(gx, 2)
        val ey = Math.floorDiv(gy, 2)
        return packPos(ex, ey) in visitedTrailCells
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
                    val dx = abs(secret.pos.x - head.x)
                    val dy = abs(secret.pos.y - head.y)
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

    fun hasAppleAt(gx: Int, gy: Int): Boolean = packPos(gx, gy) in activeApples

    fun consumeAppleAt(pos: GridPos): AppleItem? {
        return activeApples.remove(packPos(pos.x, pos.y))
    }

    fun maintainApplesAround(
        head: GridPos,
        snakeBodySet: Set<Long>,
        random: Random,
        targetCount: Int = 16,
        elapsedTimeSec: Float = 0f
    ) {
        val iterator = activeApples.entries.iterator()
        var nearbyCount = 0
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val pos = entry.value.pos
            val dist = hypot((pos.x - head.x).toFloat(), (pos.y - head.y).toFloat())
            if (dist > 36f) {
                iterator.remove()
            } else if (dist <= 14f) {
                nearbyCount++
            }
        }

        val initialSeedBudget = if (activeApples.size < 4) targetCount else 2
        var spawnedThisStep = 0

        var attempts = 0
        while (nearbyCount < 2 && spawnedThisStep < initialSeedBudget && attempts < 36) {
            attempts++
            val angle = random.nextFloat() * 6.283185f
            val r = 5f + random.nextFloat() * 8f
            val ax = head.x + round(cos(angle) * r).toInt()
            val ay = head.y + round(sin(angle) * r).toInt()
            if (tryPlaceApple(ax, ay, head, snakeBodySet, random, forceStarterVariety = activeApples.isEmpty(), elapsedTimeSec = elapsedTimeSec)) {
                nearbyCount++
                spawnedThisStep++
            }
        }

        attempts = 0
        while (activeApples.size < targetCount && spawnedThisStep < initialSeedBudget && attempts < 60) {
            attempts++
            val angle = random.nextFloat() * 6.283185f
            val r = 9f + random.nextFloat() * 17f
            val ax = head.x + round(cos(angle) * r).toInt()
            val ay = head.y + round(sin(angle) * r).toInt()
            if (tryPlaceApple(ax, ay, head, snakeBodySet, random, forceStarterVariety = false, elapsedTimeSec = elapsedTimeSec)) {
                spawnedThisStep++
            }
        }
    }

    private fun tryPlaceApple(
        gx: Int,
        gy: Int,
        head: GridPos,
        snakeBodySet: Set<Long>,
        random: Random,
        forceStarterVariety: Boolean,
        elapsedTimeSec: Float = 0f
    ): Boolean {
        val key = packPos(gx, gy)
        if (key in activeApples || key in snakeBodySet) return false
        if (!forceStarterVariety && hypot((gx - head.x).toFloat(), (gy - head.y).toFloat()) < 3.2f) return false
        if (!forceStarterVariety) {
            for (existing in activeApples.values) {
                if (abs(existing.pos.x - gx) <= 2 && abs(existing.pos.y - gy) <= 2) {
                    return false
                }
            }
        }
        val tile = getTile(gx, gy)
        if (tile.obstacle != ObstacleType.NONE || isStructureWallAt(gx, gy)) return false

        val appleType = if (forceStarterVariety) {
            AppleType.RED
        } else {
            generator.pickAppleTypeForBiome(tile.tileBiome, random.nextFloat())
        }
        activeApples[key] = AppleItem(
            pos = GridPos(gx, gy),
            type = appleType,
            phaseOffset = random.nextFloat() * 6.283185f,
            spawnTimeSec = elapsedTimeSec
        )
        return true
    }
}

package com.example.survival.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.packPos
import com.example.survival.model.CreatureKind
import com.example.survival.model.DungeonEntranceStyle
import com.example.survival.model.DungeonInstance
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.MerchantNpc
import com.example.survival.model.MerchantOffer
import com.example.survival.model.PlacedStructure
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalItemType
import com.example.world.CHUNK_SIZE
import com.example.world.WorldGenerator
import com.example.world.WorldNoise
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

data class PersistedDungeonSummary(
    val id: String,
    val seed: Long,
    val type: DungeonType,
    val returnSurfaceGx: Int,
    val returnSurfaceGy: Int,
    val openedNodeIds: Set<String>,
    val defeatedEnemyIds: Set<String>,
    val openedSecrets: Set<Int>,
    val bossDefeated: Boolean
)

class SurvivalWorldManager(
    var seed: Long = 20261215L
) {
    private var surfaceGen = WorldGenerator(seed)

    // Key: "sf:gx:gy" -> modified/persisted surface node state
    val nodeOverrides = HashMap<String, ResourceNode>(512)
    // Dynamically spawned surface nodes (meteorites, weather mushrooms, planted crops, etc.)
    val dynamicNodes = HashMap<String, ResourceNode>(128)
    // Placed player structures keyed by "sf/ug:gx:gy"
    val structures = HashMap<String, PlacedStructure>(256)
    // Explored 2x2 buckets on surface and underground
    val exploredSurface = HashSet<Long>(8192)
    val exploredUnderground = HashSet<Long>(4096)

    val creatures = ArrayList<WorldCreatureWrapper>(48)
    val merchants = HashMap<String, MerchantNpc>(8)

    // Procedural Dungeons keyed by entrance node ID
    val dungeons = HashMap<String, DungeonInstance>(16)
    val savedDungeonSummaries = HashMap<String, PersistedDungeonSummary>(16)

    class WorldCreatureWrapper(
        var data: com.example.survival.model.WorldCreature
    )

    private val chunkNodeCache = object : LinkedHashMap<String, List<ResourceNode>>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<ResourceNode>>?): Boolean {
            return size > 120
        }
    }

    fun reset(newSeed: Long) {
        seed = newSeed
        surfaceGen = WorldGenerator(newSeed)
        nodeOverrides.clear()
        dynamicNodes.clear()
        structures.clear()
        exploredSurface.clear()
        exploredUnderground.clear()
        creatures.clear()
        merchants.clear()
        dungeons.clear()
        savedDungeonSummaries.clear()
        chunkNodeCache.clear()
    }

    fun layerPrefix(isUnderground: Boolean): String = if (isUnderground) "ug" else "sf"

    fun keyAt(isUnderground: Boolean, gx: Int, gy: Int): String = "${layerPrefix(isUnderground)}:$gx:$gy"

    fun surfaceBiomeAt(gx: Int, gy: Int): BiomeType = surfaceGen.evaluateBiomeAndColors(gx, gy).dominantBiome

    fun surfaceTileArgb(gx: Int, gy: Int): Int {
        val eval = surfaceGen.evaluateBiomeAndColors(gx, gy)
        return if (((gx + gy) and 1) == 0) eval.lightArgb else eval.darkArgb
    }

    fun getOrCreateDungeon(entranceNode: ResourceNode): DungeonInstance {
        val dId = entranceNode.id
        dungeons[dId]?.let { return it }

        val summary = savedDungeonSummaries[dId]
        val dSeed = summary?.seed ?: (seed xor (entranceNode.gx.toLong() * 73856093L) xor (entranceNode.gy.toLong() * 19349663L))
        val dType = summary?.type ?: entranceNode.dungeonType ?: DungeonType.ABANDONED_MINE
        val instance = DungeonGenerator.generate(
            id = dId,
            seed = dSeed,
            type = dType,
            returnSurfaceGx = summary?.returnSurfaceGx ?: entranceNode.gx,
            returnSurfaceGy = summary?.returnSurfaceGy ?: entranceNode.gy,
            openedNodeIds = summary?.openedNodeIds ?: emptySet(),
            defeatedEnemyIds = summary?.defeatedEnemyIds ?: emptySet(),
            openedSecrets = summary?.openedSecrets ?: emptySet(),
            bossDefeated = summary?.bossDefeated ?: false
        )
        dungeons[dId] = instance
        return instance
    }

    fun exportDungeonSummaries(): List<PersistedDungeonSummary> {
        val out = HashMap<String, PersistedDungeonSummary>(savedDungeonSummaries)
        for ((id, d) in dungeons) {
            val openedNodes = d.nodes.values.filter { it.looted }.map { it.id }.toSet()
            val allEnemyIds = HashSet<String>()
            // Derive defeated enemies cleanly by tracking saved + missing IDs
            val prevDefeated = out[id]?.defeatedEnemyIds ?: emptySet()
            val activeIds = d.enemies.map { it.id }.toSet()
            allEnemyIds.addAll(prevDefeated)
            // Note: defeatedEnemyIds is also updated directly on enemy death in ViewModel
            out[id] = PersistedDungeonSummary(
                id = id,
                seed = d.seed,
                type = d.type,
                returnSurfaceGx = d.returnSurfaceGx,
                returnSurfaceGy = d.returnSurfaceGy,
                openedNodeIds = openedNodes,
                defeatedEnemyIds = allEnemyIds.filter { it !in activeIds }.toSet(),
                openedSecrets = d.openedSecretTiles.toSet(),
                bossDefeated = d.bossDefeated
            )
        }
        return out.values.toList()
    }

    fun markExploredAround(gx: Int, gy: Int, radiusTiles: Int, isUnderground: Boolean) {
        val targetSet = if (isUnderground) exploredUnderground else exploredSurface
        if (targetSet.size > 60_000) return
        val rSq = radiusTiles * radiusTiles
        for (dy in -radiusTiles..radiusTiles) {
            for (dx in -radiusTiles..radiusTiles) {
                if (dx * dx + dy * dy <= rSq) {
                    targetSet.add(packPos(Math.floorDiv(gx + dx, 2), Math.floorDiv(gy + dy, 2)))
                }
            }
        }
    }

    fun isExplored(gx: Int, gy: Int, isUnderground: Boolean): Boolean {
        val set = if (isUnderground) exploredUnderground else exploredSurface
        return packPos(Math.floorDiv(gx, 2), Math.floorDiv(gy, 2)) in set
    }

    fun getStructureAt(gx: Int, gy: Int, isUnderground: Boolean, dungeonId: String? = null): PlacedStructure? {
        if (isUnderground && dungeonId != null) {
            structures["$dungeonId:$gx:$gy"]?.let { return it }
        }
        return structures[keyAt(isUnderground, gx, gy)]
    }

    fun getNodeAt(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): ResourceNode? {
        if (isUnderground && activeDungeon != null) {
            return activeDungeon.nodes.values.firstOrNull { it.gx == gx && it.gy == gy }
        }
        val k = keyAt(false, gx, gy)
        nodeOverrides[k]?.let { return it }
        dynamicNodes[k]?.let { return it }
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        return getBaseSurfaceChunkNodes(cx, cy).firstOrNull { it.gx == gx && it.gy == gy }
    }

    fun obstacleHalfExtentAt(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): Float {
        if (isUnderground && activeDungeon != null) {
            if (gx !in 0 until activeDungeon.width || gy !in 0 until activeDungeon.height) return 0.49f
            val tile = activeDungeon.tiles[gy * activeDungeon.width + gx]
            if (tile == DungeonTileKind.WALL || tile == DungeonTileKind.VOID || tile == DungeonTileKind.SECRET_WALL) {
                return 0.48f
            }
        }
        val struct = getStructureAt(gx, gy, isUnderground, activeDungeon?.id)
        if (struct != null && struct.type.blocksMovement) {
            return 0.43f
        }
        val node = getNodeAt(gx, gy, isUnderground, activeDungeon) ?: return 0f
        if (!node.type.blocksMovement || node.looted || node.regrowthRemainingSec > 0f) return 0f
        return when (node.type) {
            ResourceNodeType.LARGE_TREE -> 0.40f
            else -> 0.34f
        }
    }

    fun isMovementBlocked(gx: Int, gy: Int, isUnderground: Boolean, activeDungeon: DungeonInstance? = null): Boolean {
        return obstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon) > 0f
    }

    /**
     * Unified Circle-vs-Tile-AABB collision push-out resolver.
     * Ensures the snake head and body segments slide cleanly along walls, corners,
     * trees, and structures without ever penetrating or snagging between objects.
     */
    fun resolveCircleCollision(
        fx: Float,
        fy: Float,
        radius: Float,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance?
    ): Pair<Float, Float> {
        var cx = fx
        var cy = fy

        repeat(3) {
            val baseGx = cx.roundToInt()
            val baseGy = cy.roundToInt()
            for (gy in (baseGy - 1)..(baseGy + 1)) {
                for (gx in (baseGx - 1)..(baseGx + 1)) {
                    val half = obstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon)
                    if (half <= 0f) continue

                    val minX = gx - half
                    val maxX = gx + half
                    val minY = gy - half
                    val maxY = gy + half

                    val closestX = cx.coerceIn(minX, maxX)
                    val closestY = cy.coerceIn(minY, maxY)
                    val dx = cx - closestX
                    val dy = cy - closestY
                    val distSq = dx * dx + dy * dy

                    if (distSq < radius * radius) {
                        if (distSq > 1e-6f) {
                            val dist = kotlin.math.sqrt(distSq)
                            val push = radius - dist + 0.002f
                            cx += (dx / dist) * push
                            cy += (dy / dist) * push
                        } else {
                            // Deep inside obstacle center -> eject toward nearest unblocked neighbor face
                            val leftBlocked = obstacleHalfExtentAt(gx - 1, gy, isUnderground, activeDungeon) > 0f
                            val rightBlocked = obstacleHalfExtentAt(gx + 1, gy, isUnderground, activeDungeon) > 0f
                            val topBlocked = obstacleHalfExtentAt(gx, gy - 1, isUnderground, activeDungeon) > 0f
                            val bottomBlocked = obstacleHalfExtentAt(gx, gy + 1, isUnderground, activeDungeon) > 0f
                            val leftDist = abs(cx - minX) + if (leftBlocked) 10f else 0f
                            val rightDist = abs(maxX - cx) + if (rightBlocked) 10f else 0f
                            val topDist = abs(cy - minY) + if (topBlocked) 10f else 0f
                            val bottomDist = abs(maxY - cy) + if (bottomBlocked) 10f else 0f
                            val minEdge = minOf(leftDist, rightDist, topDist, bottomDist)
                            when (minEdge) {
                                leftDist -> cx = minX - radius - 0.005f
                                rightDist -> cx = maxX + radius + 0.005f
                                topDist -> cy = minY - radius - 0.005f
                                else -> cy = maxY + radius + 0.005f
                            }
                        }
                    }
                }
            }
        }
        return cx to cy
    }

    fun isContinuousPositionBlocked(
        fx: Float,
        fy: Float,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance?,
        radius: Float = 0.27f
    ): Boolean {
        val baseGx = fx.roundToInt()
        val baseGy = fy.roundToInt()
        for (gy in (baseGy - 1)..(baseGy + 1)) {
            for (gx in (baseGx - 1)..(baseGx + 1)) {
                val half = obstacleHalfExtentAt(gx, gy, isUnderground, activeDungeon)
                if (half <= 0f) continue
                val closestX = fx.coerceIn(gx - half, gx + half)
                val closestY = fy.coerceIn(gy - half, gy + half)
                val dx = fx - closestX
                val dy = fy - closestY
                if (dx * dx + dy * dy < radius * radius) {
                    return true
                }
            }
        }
        return false
    }

    fun getNodesInArea(
        minGx: Int,
        maxGx: Int,
        minGy: Int,
        maxGy: Int,
        isUnderground: Boolean,
        activeDungeon: DungeonInstance? = null
    ): List<ResourceNode> {
        if (isUnderground && activeDungeon != null) {
            return activeDungeon.nodes.values.filter {
                it.gx in minGx..maxGx && it.gy in minGy..maxGy
            }
        }
        val minCx = Math.floorDiv(minGx, CHUNK_SIZE)
        val maxCx = Math.floorDiv(maxGx, CHUNK_SIZE)
        val minCy = Math.floorDiv(minGy, CHUNK_SIZE)
        val maxCy = Math.floorDiv(maxGy, CHUNK_SIZE)

        val seen = HashMap<String, ResourceNode>(64)
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                for (n in getBaseSurfaceChunkNodes(cx, cy)) {
                    if (n.gx in minGx..maxGx && n.gy in minGy..maxGy) {
                        seen[n.id] = nodeOverrides[n.id] ?: n
                    }
                }
            }
        }
        for ((k, dn) in dynamicNodes) {
            if (!dn.isUnderground && dn.gx in minGx..maxGx && dn.gy in minGy..maxGy) {
                seen[k] = nodeOverrides[k] ?: dn
            }
        }
        return seen.values.toList()
    }

    private fun getBaseSurfaceChunkNodes(cx: Int, cy: Int): List<ResourceNode> {
        val cacheKey = "sf:$cx:$cy"
        chunkNodeCache[cacheKey]?.let { return it }

        val list = ArrayList<ResourceNode>(18)
        val baseX = cx * CHUNK_SIZE
        val baseY = cy * CHUNK_SIZE

        val starterYoungTrees = setOf(packPos(3, -3), packPos(-4, 2))
        val starterTrees = setOf(packPos(6, -1), packPos(-6, -3), packPos(4, 5))
        val starterLargeTrees = setOf(packPos(-8, 6))
        val starterRocks = setOf(packPos(3, 3), packPos(-3, -4))
        val starterApples = setOf(packPos(2, 1), packPos(-2, -1), packPos(5, 2))

        for (ly in 0 until CHUNK_SIZE) {
            for (lx in 0 until CHUNK_SIZE) {
                val gx = baseX + lx
                val gy = baseY + ly
                val dist0 = hypot(gx.toFloat(), gy.toFloat())
                val id = keyAt(false, gx, gy)
                val pKey = packPos(gx, gy)

                // Guaranteed starter dungeon entrances near spawn
                if (gx == 8 && gy == -6) {
                    list.add(
                        ResourceNode(
                            id, gx, gy, false,
                            ResourceNodeType.UNDERGROUND_ENTRANCE,
                            dungeonType = DungeonType.ABANDONED_MINE,
                            entranceStyle = DungeonEntranceStyle.ABANDONED_MINE_SHAFT
                        )
                    )
                    continue
                }
                if (gx == -10 && gy == 8) {
                    list.add(
                        ResourceNode(
                            id, gx, gy, false,
                            ResourceNodeType.UNDERGROUND_ENTRANCE,
                            dungeonType = DungeonType.MUSHROOM_DUNGEON,
                            entranceStyle = DungeonEntranceStyle.MAGIC_PORTAL
                        )
                    )
                    continue
                }

                if (pKey in starterYoungTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterLargeTrees) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD))
                    continue
                }
                if (pKey in starterRocks) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE))
                    continue
                }
                if (pKey in starterApples) {
                    list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.RED_APPLE))
                    continue
                }
                if (dist0 < 4.5f) continue

                // Periodic varied Dungeon Entrances across the world (~every 28 tiles)
                if (abs(gx % 28) == 9 && abs(gy % 28) == 7) {
                    val dHash = abs((gx * 31 + gy * 17) xor seed.toInt())
                    val dType = DungeonType.entries[dHash % DungeonType.entries.size]
                    val eStyle = styleForDungeon(dType, dHash)
                    list.add(
                        ResourceNode(
                            id, gx, gy, false,
                            ResourceNodeType.UNDERGROUND_ENTRANCE,
                            dungeonType = dType,
                            entranceStyle = eStyle
                        )
                    )
                    continue
                }

                val biome = surfaceGen.evaluateBiomeAndColors(gx, gy).tileBiome
                val r1 = WorldNoise.hashFloat01(gx, gy, seed + 1201L)
                val r2 = WorldNoise.hashFloat01(gx, gy, seed + 2203L)
                val node = pickSurfaceNode(id, gx, gy, biome, r1, r2)
                if (node != null) list.add(node)
            }
        }
        chunkNodeCache[cacheKey] = list
        return list
    }

    private fun styleForDungeon(type: DungeonType, hash: Int): DungeonEntranceStyle = when (type) {
        DungeonType.ABANDONED_MINE -> if (hash % 2 == 0) DungeonEntranceStyle.ABANDONED_MINE_SHAFT else DungeonEntranceStyle.CAVE_PASSAGE
        DungeonType.MUSHROOM_DUNGEON -> if (hash % 2 == 0) DungeonEntranceStyle.HOLLOW_TREE else DungeonEntranceStyle.MAGIC_PORTAL
        DungeonType.CRYSTAL_LABYRINTH -> if (hash % 2 == 0) DungeonEntranceStyle.CAVE_PASSAGE else DungeonEntranceStyle.MAGIC_PORTAL
        DungeonType.ANCIENT_RUINS -> if (hash % 3 == 0) DungeonEntranceStyle.ANCIENT_DOOR else DungeonEntranceStyle.STONE_RUINS
        DungeonType.FIRE_CATACOMBS -> if (hash % 3 == 0) DungeonEntranceStyle.ANCIENT_DOOR else DungeonEntranceStyle.STONE_RUINS
    }

    private fun pickSurfaceNode(
        id: String,
        gx: Int,
        gy: Int,
        biome: BiomeType,
        r1: Float,
        r2: Float
    ): ResourceNode? {
        // Leave spacing so snake can comfortably coil around trees & rocks
        val onSparseLattice = Math.floorMod(gx, 3) == 1 && Math.floorMod(gy, 3) == 1
        if (onSparseLattice && r1 < 0.24f) {
            return when (biome) {
                BiomeType.DESERT -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CACTUS_TREE, SurvivalItemType.CACTUS_WOOD)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }
                BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.MAGIC_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                }
                BiomeType.MUSHROOM_WASTES -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD)
                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.OBSIDIAN_NODE, SurvivalItemType.OBSIDIAN)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }
                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.55f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }
                else -> when {
                    r2 < 0.28f -> ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
                    r2 < 0.58f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD)
                    r2 < 0.88f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    r2 < 0.95f -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }
            }
        }

        // Touch-gatherable pickups & Growth Apples
        if (!onSparseLattice && r1 < 0.052f) {
            return when {
                r2 < 0.24f -> {
                    val appleItem = when {
                        r1 < 0.004f -> SurvivalItemType.RAINBOW_APPLE
                        r1 < 0.014f -> SurvivalItemType.MAGIC_APPLE
                        r1 < 0.028f -> SurvivalItemType.GOLDEN_APPLE
                        else -> SurvivalItemType.RED_APPLE
                    }
                    ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, appleItem)
                }
                biome == BiomeType.DESERT -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND)
                    r2 < 0.90f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CHEST_WOODEN)
                }
                biome == BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.55f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.MAGIC_APPLE)
                }
                biome == BiomeType.ICE_LANDS -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.ICE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FROST_CRYSTAL)
                }
                biome == BiomeType.FIRE_LANDS -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FIRE_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.GOLDEN_APPLE)
                }
                else -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BERRY)
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    r2 < 0.82f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT)
                    r2 < 0.94f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CHEST_WOODEN)
                }
            }
        }
        return null
    }

    fun ensureCreaturesAround(head: GridPos, isUnderground: Boolean, random: Random) {
        if (isUnderground) return // Dungeons spawn real DungeonEnemy monsters instead
        creatures.removeAll { !it.data.tamed && hypot(it.data.x - head.x, it.data.y - head.y) > 36f }
        val nearbyCount = creatures.count { !it.data.isUnderground && hypot(it.data.x - head.x, it.data.y - head.y) <= 28f }
        if (nearbyCount >= 7) return

        for (i in 0 until (7 - nearbyCount)) {
            val angle = random.nextFloat() * 6.28318f
            val dist = 6f + random.nextFloat() * 14f
            val cx = head.x + kotlin.math.cos(angle) * dist
            val cy = head.y + kotlin.math.sin(angle) * dist
            val gx = cx.roundToInt()
            val gy = cy.roundToInt()
            if (isMovementBlocked(gx, gy, false)) continue

            val kind = creatureForBiome(surfaceBiomeAt(gx, gy), random)
            creatures.add(
                WorldCreatureWrapper(
                    com.example.survival.model.WorldCreature(
                        id = "cr_${System.nanoTime()}_$i",
                        kind = kind,
                        x = cx,
                        y = cy,
                        vx = (random.nextFloat() - 0.5f) * 1.1f,
                        vy = (random.nextFloat() - 0.5f) * 1.1f,
                        isUnderground = false
                    )
                )
            )
        }
    }

    fun creatureForBiome(biome: BiomeType, random: Random): CreatureKind = when (biome) {
        BiomeType.GREEN_PLAINS, BiomeType.CHERRY_BLOSSOM, BiomeType.LAVENDER_FIELDS -> when (random.nextInt(3)) {
            0 -> CreatureKind.RABBIT
            1 -> CreatureKind.BUTTERFLY
            else -> CreatureKind.BIRD
        }
        BiomeType.DESERT, BiomeType.HONEY_HIVE -> CreatureKind.LIZARD
        BiomeType.ENCHANTED_FOREST -> CreatureKind.FIREFLY
        BiomeType.ICE_LANDS -> if (random.nextBoolean()) CreatureKind.PENGUIN else CreatureKind.SNOW_FOX
        BiomeType.MUSHROOM_WASTES -> CreatureKind.SHROOM_SPRITE
        BiomeType.AUTUMN_FOREST -> CreatureKind.SQUIRREL
        BiomeType.TOXIC_SWAMPS, BiomeType.CORAL_REEF -> CreatureKind.FROG
        BiomeType.CRYSTAL_CAVES -> CreatureKind.CRYSTAL_CRITTER
        else -> CreatureKind.BIRD
    }

    fun ensureMerchantNearby(head: GridPos, isUnderground: Boolean, random: Random): MerchantNpc? {
        if (isUnderground) return null
        val existing = merchants.values.firstOrNull { hypot((it.gx - head.x).toFloat(), (it.gy - head.y).toFloat()) <= 26f }
        if (existing != null) return existing

        val spot = if (hypot(head.x.toFloat(), head.y.toFloat()) < 22f && "m_starter" !in merchants) {
            GridPos(11, 5)
        } else {
            null
        } ?: return null

        val biome = surfaceBiomeAt(spot.x, spot.y)
        val npc = createMerchant("m_starter", spot.x, spot.y, biome, random)
        merchants[npc.id] = npc
        return npc
    }

    fun createMerchant(id: String, gx: Int, gy: Int, biome: BiomeType, random: Random): MerchantNpc {
        val names = listOf("Путник Тихон", "Торговец Лис", "Странник Орион", "Купец Янтарь")
        val offers = listOf(
            MerchantOffer("buy_ancient_key", costCoins = 22, rewardItem = SurvivalItemType.ANCIENT_KEY, rewardCount = 1),
            MerchantOffer("buy_healing_potion", costCoins = 16, rewardItem = SurvivalItemType.HEALING_POTION, rewardCount = 1),
            MerchantOffer("buy_teleport_crystal", costCoins = 26, rewardItem = SurvivalItemType.TELEPORT_CRYSTAL, rewardCount = 1),
            MerchantOffer("buy_berry_seeds", costCoins = 6, rewardItem = SurvivalItemType.BERRY_SEEDS, rewardCount = 3),
            MerchantOffer("buy_glow_seeds", costCoins = 12, rewardItem = SurvivalItemType.GLOW_SEEDS, rewardCount = 2),
            MerchantOffer("buy_golden_apple", costCoins = 18, rewardItem = SurvivalItemType.GOLDEN_APPLE, rewardCount = 1),
            MerchantOffer("buy_explorer_amulet", costCoins = 42, rewardItem = SurvivalItemType.EXPLORER_AMULET, rewardCount = 1),
            MerchantOffer("buy_protective_amulet", costCoins = 45, rewardItem = SurvivalItemType.PROTECTIVE_AMULET, rewardCount = 1),
            MerchantOffer("sell_wood", costCoins = 0, rewardItem = SurvivalItemType.WOOD, rewardCount = 5, sellSourceItem = SurvivalItemType.WOOD, sellSourceCount = 5, sellCoinsReward = 14),
            MerchantOffer("sell_crystal", costCoins = 0, rewardItem = SurvivalItemType.CRYSTAL, rewardCount = 2, sellSourceItem = SurvivalItemType.CRYSTAL, sellSourceCount = 2, sellCoinsReward = 24)
        )
        return MerchantNpc(
            id = id,
            gx = gx,
            gy = gy,
            nameRu = names[random.nextInt(names.size)],
            biome = biome,
            offers = offers
        )
    }
}

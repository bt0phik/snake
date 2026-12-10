package com.example.survival.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.packPos
import com.example.survival.model.CreatureKind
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
import kotlin.random.Random

class SurvivalWorldManager(
    var seed: Long = 20261215L
) {
    private var surfaceGen = WorldGenerator(seed)

    // Key: "surface/ug:gx:gy" -> modified/persisted node state
    val nodeOverrides = HashMap<String, ResourceNode>(512)
    // Dynamically spawned nodes (meteorites, weather mushrooms, planted crops, etc.)
    val dynamicNodes = HashMap<String, ResourceNode>(128)
    // Placed player structures keyed by "surface/ug:gx:gy"
    val structures = HashMap<String, PlacedStructure>(256)
    // Explored 2x2 buckets on surface and underground
    val exploredSurface = HashSet<Long>(8192)
    val exploredUnderground = HashSet<Long>(4096)

    val creatures = ArrayList<WorldCreatureWrapper>(48)
    val merchants = HashMap<String, MerchantNpc>(8)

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
        chunkNodeCache.clear()
    }

    fun layerPrefix(isUnderground: Boolean): String = if (isUnderground) "ug" else "sf"

    fun keyAt(isUnderground: Boolean, gx: Int, gy: Int): String = "${layerPrefix(isUnderground)}:$gx:$gy"

    fun surfaceBiomeAt(gx: Int, gy: Int): BiomeType = surfaceGen.evaluateBiomeAndColors(gx, gy).dominantBiome

    fun surfaceTileArgb(gx: Int, gy: Int): Int {
        val eval = surfaceGen.evaluateBiomeAndColors(gx, gy)
        return if (((gx + gy) and 1) == 0) eval.lightArgb else eval.darkArgb
    }

    fun undergroundTileArgb(gx: Int, gy: Int): Int {
        val chamberNoise = WorldNoise.fbm(gx * 0.09f, gy * 0.09f, seed + 551L, 2)
        val isMineHall = abs(gx % 16) in 5..10 && abs(gy % 16) in 5..10
        val light = when {
            isMineHall -> Color(0xFF3E3530)
            chamberNoise > 0.62f -> Color(0xFF28485E)
            else -> Color(0xFF2A2E38)
        }
        val dark = when {
            isMineHall -> Color(0xFF302824)
            chamberNoise > 0.62f -> Color(0xFF1F384A)
            else -> Color(0xFF20232B)
        }
        return (if (((gx + gy) and 1) == 0) light else dark).toArgb()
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

    fun getStructureAt(gx: Int, gy: Int, isUnderground: Boolean): PlacedStructure? =
        structures[keyAt(isUnderground, gx, gy)]

    fun getNodeAt(gx: Int, gy: Int, isUnderground: Boolean): ResourceNode? {
        val k = keyAt(isUnderground, gx, gy)
        nodeOverrides[k]?.let { return it }
        dynamicNodes[k]?.let { return it }
        val cx = Math.floorDiv(gx, CHUNK_SIZE)
        val cy = Math.floorDiv(gy, CHUNK_SIZE)
        return getBaseChunkNodes(cx, cy, isUnderground).firstOrNull { it.gx == gx && it.gy == gy }
    }

    fun isMovementBlocked(gx: Int, gy: Int, isUnderground: Boolean): Boolean {
        val struct = getStructureAt(gx, gy, isUnderground)
        if (struct != null) {
            return struct.type.blocksMovement
        }
        val node = getNodeAt(gx, gy, isUnderground) ?: return false
        return node.type.blocksMovement && !node.looted && node.regrowthRemainingSec <= 0f
    }

    fun getNodesInArea(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int, isUnderground: Boolean): List<ResourceNode> {
        val minCx = Math.floorDiv(minGx, CHUNK_SIZE)
        val maxCx = Math.floorDiv(maxGx, CHUNK_SIZE)
        val minCy = Math.floorDiv(minGy, CHUNK_SIZE)
        val maxCy = Math.floorDiv(maxGy, CHUNK_SIZE)

        val seen = HashMap<String, ResourceNode>(64)
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                for (n in getBaseChunkNodes(cx, cy, isUnderground)) {
                    if (n.gx in minGx..maxGx && n.gy in minGy..maxGy) {
                        seen[n.id] = nodeOverrides[n.id] ?: n
                    }
                }
            }
        }
        for ((k, dn) in dynamicNodes) {
            if (dn.isUnderground == isUnderground && dn.gx in minGx..maxGx && dn.gy in minGy..maxGy) {
                seen[k] = nodeOverrides[k] ?: dn
            }
        }
        return seen.values.toList()
    }

    private fun getBaseChunkNodes(cx: Int, cy: Int, isUnderground: Boolean): List<ResourceNode> {
        val cacheKey = "${layerPrefix(isUnderground)}:$cx:$cy"
        chunkNodeCache[cacheKey]?.let { return it }

        val list = ArrayList<ResourceNode>(16)
        val baseX = cx * CHUNK_SIZE
        val baseY = cy * CHUNK_SIZE

        // Starter surface clearing around (0, 0) guarantees immediate nearby wood/stone/berries safely
        val starterTreeCoords = setOf(
            packPos(5, -2), packPos(-5, 3), packPos(4, 5),
            packPos(-6, -4), packPos(7, 2)
        )
        val starterRockCoords = setOf(
            packPos(3, 4), packPos(-4, -3), packPos(6, -5)
        )

        for (ly in 0 until CHUNK_SIZE) {
            for (lx in 0 until CHUNK_SIZE) {
                val gx = baseX + lx
                val gy = baseY + ly
                val dist0 = hypot(gx.toFloat(), gy.toFloat())
                val id = keyAt(isUnderground, gx, gy)

                if (!isUnderground) {
                    // Starter guaranteed resources + cave entrance near spawn
                    if (gx == 8 && gy == -6) {
                        list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.UNDERGROUND_ENTRANCE))
                        continue
                    }
                    val pKey = packPos(gx, gy)
                    if (pKey in starterTreeCoords) {
                        list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD))
                        continue
                    }
                    if (pKey in starterRockCoords) {
                        list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE))
                        continue
                    }
                    if (dist0 < 4.5f) continue

                    // Periodic cave entrances across world
                    if (abs(gx % 36) == 8 && abs(gy % 36) == 8) {
                        list.add(ResourceNode(id, gx, gy, false, ResourceNodeType.UNDERGROUND_ENTRANCE))
                        continue
                    }

                    val biome = surfaceGen.evaluateBiomeAndColors(gx, gy).tileBiome
                    val r1 = WorldNoise.hashFloat01(gx, gy, seed + 1201L)
                    val r2 = WorldNoise.hashFloat01(gx, gy, seed + 2203L)

                    val node = pickSurfaceNode(id, gx, gy, biome, r1, r2)
                    if (node != null) list.add(node)
                } else {
                    // Underground layer: safe ladder back up at every (8 mod 36, 8 mod 36) including (8, -6)
                    if ((gx == 8 && gy == -6) || (abs(gx % 36) == 8 && abs(gy % 36) == 8)) {
                        list.add(ResourceNode(id, gx, gy, true, ResourceNodeType.UNDERGROUND_EXIT))
                        continue
                    }
                    if (hypot((gx - 8).toFloat(), (gy + 6).toFloat()) < 3f) continue

                    val r1 = WorldNoise.hashFloat01(gx, gy, seed + 3307L)
                    val r2 = WorldNoise.hashFloat01(gx, gy, seed + 4409L)
                    val node = pickUndergroundNode(id, gx, gy, r1, r2)
                    if (node != null) list.add(node)
                }
            }
        }
        chunkNodeCache[cacheKey] = list
        return list
    }

    private fun pickSurfaceNode(
        id: String,
        gx: Int,
        gy: Int,
        biome: BiomeType,
        r1: Float,
        r2: Float
    ): ResourceNode? {
        // Leave spacing so snake can coil around trees/rocks easily
        val onOddLattice = (gx and 1) != 0 && (gy and 1) != 0
        if (onOddLattice && r1 < 0.14f) {
            return when (biome) {
                BiomeType.DESERT -> when {
                    r2 < 0.42f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CACTUS_TREE, SurvivalItemType.CACTUS_WOOD)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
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
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    r2 < 0.94f -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }
            }
        }

        // Touch-gatherable surface pickups (~3.8% density)
        if (!onOddLattice && r1 < 0.042f) {
            return when (biome) {
                BiomeType.GREEN_PLAINS -> when {
                    r2 < 0.35f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BERRY)
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT)
                    r2 < 0.92f -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.RED_APPLE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CHEST_LOOT)
                }
                BiomeType.DESERT -> when {
                    r2 < 0.55f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CHEST_LOOT)
                }
                BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.MAGIC_FRUIT)
                }
                BiomeType.ICE_LANDS -> when {
                    r2 < 0.62f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.ICE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FROST_CRYSTAL)
                }
                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FIRE_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.GOLDEN_APPLE)
                }
                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.55f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                }
                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.FOREST_FRUIT)
                }
                BiomeType.CHERRY_BLOSSOM, BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BERRY)
                }
                BiomeType.CORAL_REEF -> when {
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.BLUEBERRY)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CHEST_LOOT)
                }
                BiomeType.HONEY_HIVE -> when {
                    r2 < 0.55f -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.GOLDEN_APPLE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                }
                else -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY)
                    r2 < 0.85f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.GLOW_SPORE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CHEST_LOOT)
                }
            }
        }
        return null
    }

    private fun pickUndergroundNode(id: String, gx: Int, gy: Int, r1: Float, r2: Float): ResourceNode? {
        val onOddLattice = (gx and 1) != 0 && (gy and 1) != 0
        if (onOddLattice && r1 < 0.16f) {
            return when {
                r2 < 0.36f -> ResourceNode(id, gx, gy, true, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                r2 < 0.62f -> ResourceNode(id, gx, gy, true, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                r2 < 0.88f -> ResourceNode(id, gx, gy, true, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                else -> ResourceNode(id, gx, gy, true, ResourceNodeType.ROCK, SurvivalItemType.STONE)
            }
        }
        if (!onOddLattice && r1 < 0.032f) {
            return when {
                r2 < 0.45f -> ResourceNode(id, gx, gy, true, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                r2 < 0.78f -> ResourceNode(id, gx, gy, true, ResourceNodeType.RARE_HERB, SurvivalItemType.ENERGY_SHARD)
                else -> ResourceNode(id, gx, gy, true, ResourceNodeType.CHEST_LOOT)
            }
        }
        return null
    }

    fun ensureCreaturesAround(head: GridPos, isUnderground: Boolean, random: Random) {
        // Keep up to 14 active untamed/wild creatures nearby + all tamed pets
        creatures.removeAll { !it.data.tamed && hypot(it.data.x - head.x, it.data.y - head.y) > 36f }
        val nearbyCount = creatures.count { it.data.isUnderground == isUnderground && hypot(it.data.x - head.x, it.data.y - head.y) <= 28f }
        if (nearbyCount >= 7) return

        for (i in 0 until (7 - nearbyCount)) {
            val angle = random.nextFloat() * 6.28318f
            val dist = 6f + random.nextFloat() * 14f
            val cx = head.x + kotlin.math.cos(angle) * dist
            val cy = head.y + kotlin.math.sin(angle) * dist
            val gx = kotlin.math.round(cx).toInt()
            val gy = kotlin.math.round(cy).toInt()
            if (isMovementBlocked(gx, gy, isUnderground)) continue

            val kind = if (isUnderground) {
                CreatureKind.CRYSTAL_CRITTER
            } else {
                creatureForBiome(surfaceBiomeAt(gx, gy), random)
            }
            creatures.add(
                WorldCreatureWrapper(
                    com.example.survival.model.WorldCreature(
                        id = "cr_${System.nanoTime()}_$i",
                        kind = kind,
                        x = cx,
                        y = cy,
                        vx = (random.nextFloat() - 0.5f) * 1.1f,
                        vy = (random.nextFloat() - 0.5f) * 1.1f,
                        isUnderground = isUnderground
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

        // Deterministic rare merchant spots or starter wandering merchant near (12, 6)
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
            MerchantOffer("buy_berry_seeds", costCoins = 6, rewardItem = SurvivalItemType.BERRY_SEEDS, rewardCount = 3),
            MerchantOffer("buy_glow_seeds", costCoins = 12, rewardItem = SurvivalItemType.GLOW_SEEDS, rewardCount = 2),
            MerchantOffer("buy_magic_fruit", costCoins = 18, rewardItem = SurvivalItemType.MAGIC_FRUIT, rewardCount = 1),
            MerchantOffer("buy_explorer_amulet", costCoins = 42, rewardItem = SurvivalItemType.EXPLORER_AMULET, rewardCount = 1),
            MerchantOffer("buy_ice_stone", costCoins = 38, rewardItem = SurvivalItemType.ICE_STONE, rewardCount = 1),
            MerchantOffer("buy_forest_talisman", costCoins = 40, rewardItem = SurvivalItemType.FOREST_TALISMAN, rewardCount = 1),
            MerchantOffer("buy_decor_lantern", costCoins = 14, rewardItem = SurvivalItemType.LANTERN, rewardCount = 1),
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

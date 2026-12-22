package com.example.survival.engine

import com.example.model.BiomeType
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalItemType

/**
 * Biome-specific surface ecosystems (Update 9.0):
 * - Dark Wastes: dead/charred trees, dry branches, somber shrubs, dark slate rocks, pale roots, void apples ONLY (NO mushrooms, NO magic essence, NO red apples, NO obsidian).
 * - Ice Lands: frost pines, varied ice spires, frozen ponds, ice shards, frost apples ONLY (NO magic essence, NO red apples).
 * - Crystal Caves: 2x2 and 3x3 cohesive crystal formations, compact sharp crystal shards, crystal apples ONLY (NO energy shard, NO red apples).
 * - Toxic Swamps: swamp trees, swamp reeds, spore/toxic flora, swamp fruit ONLY (NO pink/blue/red/rainbow apples).
 * - Fire Lands: volcanic basalt veins (no purple!), ash rocks, coal veins, fire crystals/heat material, fire apples ONLY (NO purple anywhere).
 * - Sky Islands: clouds, sky boulders, celestial flowers, glowing sky flora, sky fruit ONLY (NO berry bushes, NO ordinary young trees, NO crystal clusters).
 */
object SurvivalEcosystems {

    private fun pickMultiRect(r2: Float): Pair<Int, Int> = when {
        r2 < 0.25f -> 2 to 2
        r2 < 0.50f -> 2 to 3
        r2 < 0.75f -> 3 to 2
        else -> 3 to 3
    }

    private fun multiNode(
        id: String,
        gx: Int,
        gy: Int,
        type: ResourceNodeType,
        item: SurvivalItemType,
        w: Int,
        h: Int,
        variant: Int
    ): ResourceNode = ResourceNode(
        id = id,
        gx = gx,
        gy = gy,
        isUnderground = false,
        type = type,
        subtypeItem = item,
        sizeTiles = maxOf(w, h),
        sizeW = w,
        sizeH = h,
        variant = variant
    )

    fun pickSurfaceNode(
        id: String,
        gx: Int,
        gy: Int,
        biome: BiomeType,
        r1: Float,
        r2: Float
    ): ResourceNode? {
        val onSparseLattice = Math.floorMod(gx, 3) == 1 && Math.floorMod(gy, 3) == 1
        val variant = (((gx * 73856093L xor gy * 19349663L xor (r1 * 10000f).toLong()).let { kotlin.math.abs(it) }) % 4L).toInt()
        val rect = pickMultiRect(r2)

        if (onSparseLattice && r1 < 0.28f) {
            val isMulti = r1 < 0.085f
            return when (biome) {
                BiomeType.GREEN_PLAINS -> when {
                    isMulti && r2 < 0.60f -> multiNode(id, gx, gy, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ROCK, SurvivalItemType.STONE, 2, 2, variant)
                    r2 < 0.34f -> ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD, variant = variant)
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD, variant = variant)
                    r2 < 0.86f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL, variant = variant)
                }

                BiomeType.DESERT -> when {
                    isMulti && r2 < 0.55f -> multiNode(id, gx, gy, ResourceNodeType.CACTUS_TREE, SurvivalItemType.CACTUS_WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ROCK, SurvivalItemType.STONE, rect.first, rect.second, variant)
                    r2 < 0.56f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CACTUS_TREE, SurvivalItemType.CACTUS_WOOD, variant = variant)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE, variant = variant)
                }

                BiomeType.ENCHANTED_FOREST -> when {
                    isMulti && r2 < 0.58f -> multiNode(id, gx, gy, ResourceNodeType.MAGIC_TREE, SurvivalItemType.MAGIC_WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL, rect.first, rect.second, variant)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.MAGIC_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL, variant = variant)
                }

                BiomeType.ICE_LANDS -> when {
                    // ICE_LANDS: NO IRON_VEIN! FROZEN_POND strictly multi-tile (2x2..3x3), ICE_SPIRE 1x1..3x2
                    r1 < 0.055f -> multiNode(id, gx, gy, ResourceNodeType.FROZEN_POND, SurvivalItemType.FROST_CRYSTAL, rect.first, rect.second, variant)
                    isMulti && r2 < 0.52f -> multiNode(id, gx, gy, ResourceNodeType.ICE_SPIRE, SurvivalItemType.ICE, if (r2 < 0.25f) 2 else 3, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.FROST_PINE, SurvivalItemType.FROST_WOOD, 2, 2, variant)
                    r2 < 0.42f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FROST_PINE, SurvivalItemType.FROST_WOOD, variant = variant)
                    r2 < 0.76f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SPIRE, SurvivalItemType.ICE, sizeTiles = 1, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.FROST_CRYSTAL, sizeTiles = 2, sizeW = 2, sizeH = 2, variant = variant)
                }

                BiomeType.FIRE_LANDS -> when {
                    // FIRE_LANDS: basalt/ash rocks up to 3x3, NO purple, NO sand mound
                    isMulti && r2 < 0.52f -> multiNode(id, gx, gy, ResourceNodeType.BASALT_VEIN, SurvivalItemType.OBSIDIAN, rect.first, rect.second, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ASH_ROCK, SurvivalItemType.HEAT_MATERIAL, rect.first, rect.second, variant)
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BASALT_VEIN, SurvivalItemType.OBSIDIAN, variant = variant)
                    r2 < 0.76f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ASH_ROCK, SurvivalItemType.ASH_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL, variant = variant)
                }

                BiomeType.SKY_ISLANDS -> when {
                    isMulti && r2 < 0.55f -> multiNode(id, gx, gy, ResourceNodeType.SKY_BOULDER, SurvivalItemType.SOLAR_CRYSTAL, rect.first, rect.second, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.SKY_CLOUD_NODE, SurvivalItemType.SKY_FRUIT, 2, 2, variant)
                    r2 < 0.58f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SKY_BOULDER, SurvivalItemType.SOLAR_CRYSTAL, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.SKY_CLOUD_NODE, SurvivalItemType.SKY_FRUIT, variant = variant)
                }

                BiomeType.MUSHROOM_WASTES -> when {
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD, rect.first, 2, variant)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                }

                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.74f -> {
                        val (cw, ch) = if (r1 < 0.09f) rect else 2 to 2
                        multiNode(id, gx, gy, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL, cw, ch, variant)
                    }
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL, variant = variant)
                }

                BiomeType.AUTUMN_FOREST -> when {
                    isMulti && r2 < 0.65f -> multiNode(id, gx, gy, ResourceNodeType.LARGE_TREE, SurvivalItemType.AUTUMN_WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ROCK, SurvivalItemType.STONE, 2, 2, variant)
                    r2 < 0.62f -> ResourceNode(id, gx, gy, false, ResourceNodeType.AUTUMN_TREE, SurvivalItemType.AUTUMN_WOOD, variant = variant)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.AUTUMN_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                }

                BiomeType.TOXIC_SWAMPS -> when {
                    isMulti && r2 < 0.62f -> multiNode(id, gx, gy, ResourceNodeType.LARGE_TREE, SurvivalItemType.SWAMP_WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL, 2, 2, variant)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.SWAMP_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL, variant = variant)
                }

                BiomeType.LAVENDER_FIELDS -> when {
                    isMulti && r2 < 0.72f -> multiNode(id, gx, gy, ResourceNodeType.MAGIC_TREE, SurvivalItemType.LAVENDER_WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ROCK, SurvivalItemType.STONE, 2, 2, variant)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.LAVENDER_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                }

                BiomeType.DARK_WASTES -> when {
                    isMulti && r2 < 0.55f -> multiNode(id, gx, gy, ResourceNodeType.DARK_TREE, SurvivalItemType.DARK_WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ROCK, SurvivalItemType.DARK_STONE, rect.first, rect.second, variant)
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.DARK_TREE, SurvivalItemType.DARK_WOOD, variant = variant)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.DARK_STONE, variant = variant)
                    r2 < 0.90f -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE, variant = variant)
                }

                BiomeType.CHERRY_BLOSSOM -> when {
                    isMulti && r2 < 0.70f -> multiNode(id, gx, gy, ResourceNodeType.SAKURA_TREE, SurvivalItemType.SAKURA_WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ROCK, SurvivalItemType.STONE, 2, 2, variant)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAKURA_TREE, SurvivalItemType.SAKURA_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                }

                BiomeType.CORAL_REEF -> when {
                    isMulti && r2 < 0.68f -> multiNode(id, gx, gy, ResourceNodeType.CORAL_CLUSTER, SurvivalItemType.CORAL_WOOD, rect.first, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.ENERGY_SHARD, 2, 2, variant)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CORAL_CLUSTER, SurvivalItemType.CORAL_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.ENERGY_SHARD, variant = variant)
                }

                BiomeType.HONEY_HIVE -> when {
                    // HONEY_HIVE: ZERO CRYSTAL_CLUSTER spawns; cohesive multi-tile honey groves & hives
                    isMulti && r2 < 0.74f -> multiNode(id, gx, gy, ResourceNodeType.HONEY_TREE, SurvivalItemType.HONEY_WOOD, rect.first, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.HONEY_HIVE_NODE, SurvivalItemType.HONEYCOMB, 2, 2, variant)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.HONEY_TREE, SurvivalItemType.HONEY_WOOD, variant = variant)
                    r2 < 0.88f -> ResourceNode(id, gx, gy, false, ResourceNodeType.HONEY_HIVE_NODE, SurvivalItemType.HONEYCOMB, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.NECTAR_FLOWER, SurvivalItemType.ROYAL_NECTAR, variant = variant)
                }

                BiomeType.BAMBOO_GROVE -> when {
                    isMulti && r2 < 0.72f -> multiNode(id, gx, gy, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD, 2, 2, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.ROCK, SurvivalItemType.STONE, 2, 2, variant)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                }

                BiomeType.SULFUR_SPRINGS -> when {
                    isMulti && r2 < 0.55f -> multiNode(id, gx, gy, ResourceNodeType.BASALT_VEIN, SurvivalItemType.HEAT_MATERIAL, rect.first, rect.second, variant)
                    isMulti -> multiNode(id, gx, gy, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.SOLAR_CRYSTAL, 2, 2, variant)
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE, variant = variant)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE, variant = variant)
                }
            }
        }

        if (!onSparseLattice && r1 < 0.068f) {
            if (r2 < 0.20f) {
                val appleItem = pickBiomeAppleItem(biome, r1)
                return ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, appleItem, variant = variant)
            }
            return when (biome) {
                BiomeType.DESERT -> when {
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.SOLAR_CRYSTAL, variant = variant)
                }

                BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.56f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM, variant = variant)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY, variant = variant)
                }

                BiomeType.ICE_LANDS -> when {
                    // FROZEN_POND here is strictly 2x2+ multi-tile!
                    r2 < 0.36f -> multiNode(id, gx, gy, ResourceNodeType.FROZEN_POND, SurvivalItemType.FROST_CRYSTAL, rect.first, rect.second, variant)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.ICE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SPIRE, SurvivalItemType.FROST_CRYSTAL, variant = variant)
                }

                BiomeType.FIRE_LANDS -> when {
                    // FIRE_LANDS: volcanic ember/cinder formations instead of SAND_MOUND
                    r2 < 0.54f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FIRE_CRYSTAL, variant = variant)
                    r2 < 0.82f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ASH_ROCK, SurvivalItemType.HEAT_MATERIAL, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BASALT_VEIN, SurvivalItemType.OBSIDIAN, variant = variant)
                }

                BiomeType.SKY_ISLANDS -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CELESTIAL_FLOWER, SurvivalItemType.SKY_FRUIT, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.SKY_CLOUD_NODE, SurvivalItemType.SOLAR_CRYSTAL, variant = variant)
                }

                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM, variant = variant)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_SPORE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MUSHROOM_FIBER, variant = variant)
                }

                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.CRYSTAL, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.CRYSTAL_APPLE, variant = variant)
                }

                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM, variant = variant)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT, variant = variant)
                }

                BiomeType.TOXIC_SWAMPS -> when {
                    r2 < 0.48f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SWAMP_REED, SurvivalItemType.SWAMP_WOOD, variant = variant)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.GLOW_SPORE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.SWAMP_FRUIT, variant = variant)
                }

                BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.56f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE, variant = variant)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FLOWER_DYE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY, variant = variant)
                }

                BiomeType.DARK_WASTES -> when {
                    r2 < 0.48f -> ResourceNode(id, gx, gy, false, ResourceNodeType.DEAD_BRANCH, SurvivalItemType.PALE_ROOT, variant = variant)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BLEAK_SHRUB, SurvivalItemType.DARK_WOOD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.PALE_ROOT, variant = variant)
                }

                BiomeType.CHERRY_BLOSSOM -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT, variant = variant)
                }

                BiomeType.CORAL_REEF -> when {
                    // CORAL_REEF: diversified underwater flora & corals, NO SAND_MOUND, NO ICE_SHARD
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CORAL_CLUSTER, SurvivalItemType.CORAL_WOOD, variant = variant)
                    r2 < 0.76f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.ENERGY_SHARD, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.CORAL_WOOD, variant = variant)
                }

                BiomeType.HONEY_HIVE -> when {
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.NECTAR_FLOWER, SurvivalItemType.ROYAL_NECTAR, variant = variant)
                    r2 < 0.82f -> ResourceNode(id, gx, gy, false, ResourceNodeType.HONEY_HIVE_NODE, SurvivalItemType.HONEYCOMB, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.BEESWAX, variant = variant)
                }

                BiomeType.BAMBOO_GROVE -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT, variant = variant)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE, variant = variant)
                }

                BiomeType.SULFUR_SPRINGS -> when {
                    r2 < 0.48f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.SOLAR_CRYSTAL, variant = variant)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL, variant = variant)
                }

                BiomeType.GREEN_PLAINS -> when {
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BERRY, variant = variant)
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE, variant = variant)
                    r2 < 0.86f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT, variant = variant)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM, variant = variant)
                }
            }
        }
        return null
    }

    fun pickBiomeAppleItem(biome: BiomeType, r1: Float): SurvivalItemType = when (biome) {
        BiomeType.DARK_WASTES -> SurvivalItemType.VOID_APPLE
        BiomeType.ICE_LANDS -> SurvivalItemType.FROST_APPLE
        BiomeType.CRYSTAL_CAVES -> SurvivalItemType.CRYSTAL_APPLE
        BiomeType.TOXIC_SWAMPS -> SurvivalItemType.SWAMP_FRUIT
        BiomeType.FIRE_LANDS -> if (r1 < 0.015f) SurvivalItemType.GOLDEN_APPLE else SurvivalItemType.FIRE_APPLE
        BiomeType.SKY_ISLANDS -> if (r1 < 0.004f) SurvivalItemType.RAINBOW_APPLE else SurvivalItemType.SKY_FRUIT
        BiomeType.ENCHANTED_FOREST -> if (r1 < 0.024f) SurvivalItemType.MAGIC_APPLE else SurvivalItemType.MAGIC_FRUIT
        BiomeType.DESERT, BiomeType.HONEY_HIVE -> if (r1 < 0.032f) SurvivalItemType.GOLDEN_APPLE else SurvivalItemType.RED_APPLE
        BiomeType.BAMBOO_GROVE -> if (r1 < 0.028f) SurvivalItemType.MAGIC_APPLE else SurvivalItemType.FOREST_FRUIT
        BiomeType.SULFUR_SPRINGS -> if (r1 < 0.026f) SurvivalItemType.GOLDEN_APPLE else SurvivalItemType.FIRE_APPLE
        else -> when {
            r1 < 0.0012f -> SurvivalItemType.RAINBOW_APPLE
            r1 < 0.014f -> SurvivalItemType.MAGIC_APPLE
            r1 < 0.026f -> SurvivalItemType.GOLDEN_APPLE
            else -> SurvivalItemType.RED_APPLE
        }
    }
}

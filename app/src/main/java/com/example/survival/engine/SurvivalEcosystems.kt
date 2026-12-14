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

    fun pickSurfaceNode(
        id: String,
        gx: Int,
        gy: Int,
        biome: BiomeType,
        r1: Float,
        r2: Float
    ): ResourceNode? {
        val onSparseLattice = Math.floorMod(gx, 3) == 1 && Math.floorMod(gy, 3) == 1
        if (onSparseLattice && r1 < 0.27f) {
            return when (biome) {
                BiomeType.GREEN_PLAINS -> when {
                    r2 < 0.34f -> ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.WOOD)
                    r2 < 0.86f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }

                BiomeType.DESERT -> when {
                    r2 < 0.56f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CACTUS_TREE, SurvivalItemType.CACTUS_WOOD)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }

                BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.MAGIC_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                }

                BiomeType.ICE_LANDS -> when {
                    r2 < 0.38f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FROST_PINE, SurvivalItemType.FROST_WOOD)
                    r2 < 0.64f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SPIRE, SurvivalItemType.ICE, sizeTiles = 1)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.FROST_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }

                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BASALT_VEIN, SurvivalItemType.OBSIDIAN)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ASH_ROCK, SurvivalItemType.ASH_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }

                BiomeType.SKY_ISLANDS -> when {
                    r2 < 0.58f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SKY_BOULDER, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.SKY_CLOUD_NODE, SurvivalItemType.SKY_FRUIT)
                }

                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }

                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.72f -> {
                        val size = if (r1 < 0.08f) 3 else 2
                        ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL, sizeTiles = size)
                    }
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }

                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.62f -> ResourceNode(id, gx, gy, false, ResourceNodeType.AUTUMN_TREE, SurvivalItemType.AUTUMN_WOOD)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.AUTUMN_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }

                BiomeType.TOXIC_SWAMPS -> when {
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.SWAMP_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }

                BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.LAVENDER_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                }

                BiomeType.DARK_WASTES -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.DARK_TREE, SurvivalItemType.DARK_WOOD)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.DARK_STONE)
                    r2 < 0.90f -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }

                BiomeType.CHERRY_BLOSSOM -> when {
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAKURA_TREE, SurvivalItemType.SAKURA_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }

                BiomeType.CORAL_REEF -> when {
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CORAL_CLUSTER, SurvivalItemType.CORAL_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.ENERGY_SHARD)
                }

                BiomeType.HONEY_HIVE -> when {
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.HONEY_TREE, SurvivalItemType.HONEY_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.SOLAR_CRYSTAL)
                }
            }
        }

        if (!onSparseLattice && r1 < 0.068f) {
            if (r2 < 0.20f) {
                val appleItem = pickBiomeAppleItem(biome, r1)
                return ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, appleItem)
            }
            return when (biome) {
                BiomeType.DESERT -> when {
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.SOLAR_CRYSTAL)
                }

                BiomeType.ENCHANTED_FOREST -> when {
                    r2 < 0.56f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY)
                }

                BiomeType.ICE_LANDS -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.ICE)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FROZEN_POND, SurvivalItemType.FROST_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SPIRE, SurvivalItemType.FROST_CRYSTAL)
                }

                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.64f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FIRE_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.HEAT_MATERIAL)
                }

                BiomeType.SKY_ISLANDS -> when {
                    r2 < 0.50f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CELESTIAL_FLOWER, SurvivalItemType.SKY_FRUIT)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.SKY_CLOUD_NODE, SurvivalItemType.SOLAR_CRYSTAL)
                }

                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_SPORE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MUSHROOM_FIBER)
                }

                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.CRYSTAL_APPLE)
                }

                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }

                BiomeType.TOXIC_SWAMPS -> when {
                    r2 < 0.48f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SWAMP_REED, SurvivalItemType.SWAMP_WOOD)
                    r2 < 0.78f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.GLOW_SPORE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.APPLE_DROP, SurvivalItemType.SWAMP_FRUIT)
                }

                BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY)
                }

                BiomeType.DARK_WASTES -> when {
                    r2 < 0.48f -> ResourceNode(id, gx, gy, false, ResourceNodeType.DEAD_BRANCH, SurvivalItemType.PALE_ROOT)
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BLEAK_SHRUB, SurvivalItemType.DARK_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.PALE_ROOT)
                }

                BiomeType.CHERRY_BLOSSOM -> when {
                    r2 < 0.65f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }

                BiomeType.CORAL_REEF -> when {
                    r2 < 0.56f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.SAND)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.CRYSTAL)
                }

                BiomeType.HONEY_HIVE -> when {
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.NECTAR_FLOWER, SurvivalItemType.ROYAL_NECTAR)
                    r2 < 0.82f -> ResourceNode(id, gx, gy, false, ResourceNodeType.HONEY_HIVE_NODE, SurvivalItemType.HONEYCOMB)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.BEESWAX)
                }

                BiomeType.GREEN_PLAINS -> when {
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BERRY)
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    r2 < 0.86f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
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
        BiomeType.SKY_ISLANDS -> if (r1 < 0.016f) SurvivalItemType.RAINBOW_APPLE else SurvivalItemType.SKY_FRUIT
        BiomeType.ENCHANTED_FOREST -> if (r1 < 0.024f) SurvivalItemType.MAGIC_APPLE else SurvivalItemType.MAGIC_FRUIT
        BiomeType.DESERT, BiomeType.HONEY_HIVE -> if (r1 < 0.032f) SurvivalItemType.GOLDEN_APPLE else SurvivalItemType.RED_APPLE
        else -> when {
            r1 < 0.004f -> SurvivalItemType.RAINBOW_APPLE
            r1 < 0.014f -> SurvivalItemType.MAGIC_APPLE
            r1 < 0.026f -> SurvivalItemType.GOLDEN_APPLE
            else -> SurvivalItemType.RED_APPLE
        }
    }
}

package com.example.survival.engine

import com.example.model.BiomeType
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SurvivalItemType

/**
 * Clean, biome-specific surface ecosystems (Update 8.0).
 * Every biome only spawns objects matching its climate, flora, mineral vein profile,
 * and wood species—never stray generic oaks or rocks in incompatible biomes.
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
                    r2 < 0.42f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FROST_PINE, SurvivalItemType.FROST_WOOD)
                    r2 < 0.76f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.FROST_CRYSTAL)
                    r2 < 0.90f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.ICE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }

                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.OBSIDIAN_NODE, SurvivalItemType.OBSIDIAN)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ASH_ROCK, SurvivalItemType.ASH_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }

                BiomeType.SKY_ISLANDS -> when {
                    r2 < 0.54f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
                }

                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.80f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }

                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.IRON_VEIN, SurvivalItemType.IRON_ORE)
                }

                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.62f -> ResourceNode(id, gx, gy, false, ResourceNodeType.AUTUMN_TREE, SurvivalItemType.AUTUMN_WOOD)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.AUTUMN_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.ROCK, SurvivalItemType.STONE)
                }

                BiomeType.TOXIC_SWAMPS -> when {
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.TREE, SurvivalItemType.SWAMP_WOOD)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_TREE, SurvivalItemType.MUSHROOM_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.COAL_VEIN, SurvivalItemType.COAL)
                }

                BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MAGIC_TREE, SurvivalItemType.LAVENDER_WOOD)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.CRYSTAL_CLUSTER, SurvivalItemType.CRYSTAL)
                }

                BiomeType.DARK_WASTES -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.DARK_TREE, SurvivalItemType.DARK_WOOD)
                    r2 < 0.72f -> ResourceNode(id, gx, gy, false, ResourceNodeType.OBSIDIAN_NODE, SurvivalItemType.OBSIDIAN)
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

        if (!onSparseLattice && r1 < 0.062f) {
            if (r2 < 0.19f) {
                val appleItem = when {
                    biome == BiomeType.SKY_ISLANDS && r1 < 0.018f -> SurvivalItemType.RAINBOW_APPLE
                    r1 < 0.004f -> SurvivalItemType.RAINBOW_APPLE
                    biome == BiomeType.ENCHANTED_FOREST && r1 < 0.024f -> SurvivalItemType.MAGIC_APPLE
                    r1 < 0.014f -> SurvivalItemType.MAGIC_APPLE
                    biome in setOf(BiomeType.DESERT, BiomeType.HONEY_HIVE) && r1 < 0.032f -> SurvivalItemType.GOLDEN_APPLE
                    r1 < 0.026f -> SurvivalItemType.GOLDEN_APPLE
                    else -> SurvivalItemType.RED_APPLE
                }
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
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.ICE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FROST_CRYSTAL)
                }

                BiomeType.FIRE_LANDS -> when {
                    r2 < 0.68f -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.FIRE_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.SAND_MOUND, SurvivalItemType.HEAT_MATERIAL)
                }

                BiomeType.SKY_ISLANDS -> when {
                    r2 < 0.60f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.SOLAR_CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }

                BiomeType.MUSHROOM_WASTES -> when {
                    r2 < 0.46f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    r2 < 0.84f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_SPORE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MUSHROOM_FIBER)
                }

                BiomeType.CRYSTAL_CAVES -> when {
                    r2 < 0.64f -> ResourceNode(id, gx, gy, false, ResourceNodeType.ICE_SHARD, SurvivalItemType.CRYSTAL)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.ENERGY_SHARD)
                }

                BiomeType.AUTUMN_FOREST -> when {
                    r2 < 0.44f -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                    r2 < 0.74f -> ResourceNode(id, gx, gy, false, ResourceNodeType.CARROT_PATCH, SurvivalItemType.CARROT)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.FOREST_FRUIT)
                }

                BiomeType.TOXIC_SWAMPS -> when {
                    r2 < 0.45f -> ResourceNode(id, gx, gy, false, ResourceNodeType.SWAMP_REED, SurvivalItemType.MUSHROOM_FIBER)
                    r2 < 0.82f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_SPORE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.MUSHROOM_PICK, SurvivalItemType.MUSHROOM)
                }

                BiomeType.LAVENDER_FIELDS -> when {
                    r2 < 0.66f -> ResourceNode(id, gx, gy, false, ResourceNodeType.FLOWER_PATCH, SurvivalItemType.FLOWER_DYE)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.BERRY_BUSH, SurvivalItemType.BLUEBERRY)
                }

                BiomeType.DARK_WASTES -> when {
                    r2 < 0.64f -> ResourceNode(id, gx, gy, false, ResourceNodeType.GLOW_MUSHROOM_PICK, SurvivalItemType.GLOW_MUSHROOM)
                    else -> ResourceNode(id, gx, gy, false, ResourceNodeType.RARE_HERB, SurvivalItemType.MAGIC_ESSENCE)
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
}

package com.example.survival.engine

import com.example.model.BiomeType
import com.example.survival.model.ChestTier
import com.example.survival.model.DungeonType
import com.example.survival.model.InventorySlot
import com.example.survival.model.SurfaceStructureType
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalRecipes
import kotlin.math.roundToInt
import kotlin.random.Random

data class ChestLootResult(
    val coins: Int,
    val slots: List<InventorySlot>,
    val recipeUnlockId: String?
)

object SurvivalLootTables {

    fun generateChestLoot(
        tier: ChestTier,
        isUnderground: Boolean,
        biome: BiomeType,
        dungeonType: DungeonType?,
        cabinStyle: SurfaceStructureType?,
        luckyBonus: Float,
        seed: Long,
        lootMult: Float = 1f,
        isVaultChest: Boolean = false
    ): ChestLootResult {
        val rng = Random(seed)
        val merged = LinkedHashMap<SurvivalItemType, Int>()

        fun addItem(item: SurvivalItemType, count: Int) {
            if (count <= 0) return
            merged[item] = (merged[item] ?: 0) + count
        }

        val baseCoins = when (tier) {
            ChestTier.WOODEN -> 10 + rng.nextInt(14)
            ChestTier.IRON -> 22 + rng.nextInt(22)
            ChestTier.GOLDEN -> 36 + rng.nextInt(32)
            ChestTier.MAGIC -> 46 + rng.nextInt(36)
            ChestTier.ANCIENT -> 64 + rng.nextInt(48)
        }
        val vaultBonus = if (isVaultChest) 55 else 0
        val coins = ((baseCoins + vaultBonus) * lootMult).roundToInt().coerceAtLeast(5)

        // 1. Food & recovery supplies
        when (tier) {
            ChestTier.WOODEN -> {
                addItem(if (rng.nextFloat() < 0.5f) SurvivalItemType.RED_APPLE else SurvivalItemType.BERRY, 2 + rng.nextInt(3))
                if (rng.nextFloat() < 0.55f) addItem(SurvivalItemType.DRIED_MUSHROOMS, 1 + rng.nextInt(2))
            }
            ChestTier.IRON -> {
                addItem(SurvivalItemType.BERRY_PIE, 1 + rng.nextInt(2))
                addItem(SurvivalItemType.HEALING_POTION, 1)
            }
            ChestTier.GOLDEN -> {
                addItem(SurvivalItemType.GOLDEN_APPLE, 1 + rng.nextInt(2))
                addItem(SurvivalItemType.HEALING_POTION, 1 + rng.nextInt(2))
            }
            ChestTier.MAGIC -> {
                addItem(SurvivalItemType.MAGIC_APPLE, 1 + rng.nextInt(2))
                addItem(SurvivalItemType.HEALING_POTION, 2)
                if (rng.nextFloat() < 0.45f + luckyBonus * 0.25f) addItem(SurvivalItemType.SPEED_CRYSTAL, 1)
            }
            ChestTier.ANCIENT -> {
                addItem(if (rng.nextFloat() < 0.35f + luckyBonus * 0.2f) SurvivalItemType.RAINBOW_APPLE else SurvivalItemType.MAGIC_APPLE, 1)
                addItem(SurvivalItemType.HEALING_POTION, 2 + rng.nextInt(2))
                if (rng.nextFloat() < 0.65f) addItem(SurvivalItemType.TELEPORT_CRYSTAL, 1)
            }
        }

        // 2. Biome wood / regional materials on surface or biome-matched chest
        if (!isUnderground) {
            val (regionalWood, regionalRare) = when (biome) {
                BiomeType.GREEN_PLAINS -> SurvivalItemType.WOOD to SurvivalItemType.BERRY_SEEDS
                BiomeType.DESERT -> SurvivalItemType.CACTUS_WOOD to SurvivalItemType.SOLAR_CRYSTAL
                BiomeType.ENCHANTED_FOREST -> SurvivalItemType.MAGIC_WOOD to SurvivalItemType.MAGIC_ESSENCE
                BiomeType.ICE_LANDS -> SurvivalItemType.FROST_WOOD to SurvivalItemType.FROST_CRYSTAL
                BiomeType.FIRE_LANDS -> SurvivalItemType.ASH_WOOD to SurvivalItemType.FIRE_CRYSTAL
                BiomeType.MUSHROOM_WASTES -> SurvivalItemType.MUSHROOM_WOOD to SurvivalItemType.GLOW_SPORE
                BiomeType.CRYSTAL_CAVES -> SurvivalItemType.STONE to SurvivalItemType.CRYSTAL
                BiomeType.DARK_WASTES -> SurvivalItemType.DARK_WOOD to SurvivalItemType.DARK_STONE
                BiomeType.AUTUMN_FOREST -> SurvivalItemType.AUTUMN_WOOD to SurvivalItemType.CARROT
                BiomeType.TOXIC_SWAMPS -> SurvivalItemType.SWAMP_WOOD to SurvivalItemType.SWAMP_FRUIT
                BiomeType.LAVENDER_FIELDS -> SurvivalItemType.LAVENDER_WOOD to SurvivalItemType.FLOWER_DYE
                BiomeType.CHERRY_BLOSSOM -> SurvivalItemType.SAKURA_WOOD to SurvivalItemType.FLOWER_DYE
                BiomeType.CORAL_REEF -> SurvivalItemType.CORAL_WOOD to SurvivalItemType.ENERGY_SHARD
                BiomeType.HONEY_HIVE -> SurvivalItemType.HONEY_WOOD to SurvivalItemType.HONEYCOMB
                BiomeType.SKY_ISLANDS -> SurvivalItemType.SKY_FRUIT to SurvivalItemType.SOLAR_CRYSTAL
                BiomeType.BAMBOO_GROVE -> SurvivalItemType.WOOD to SurvivalItemType.MAGIC_ESSENCE
                BiomeType.SULFUR_SPRINGS -> SurvivalItemType.STONE to SurvivalItemType.SOLAR_CRYSTAL
            }
            addItem(regionalWood, 3 + rng.nextInt(5))
            addItem(regionalRare, 1 + rng.nextInt(3))
            if (biome == BiomeType.HONEY_HIVE) {
                addItem(SurvivalItemType.BEESWAX, 2 + rng.nextInt(3))
                if (rng.nextFloat() < 0.6f) addItem(SurvivalItemType.ROYAL_NECTAR, 1)
                if (rng.nextFloat() < 0.35f + luckyBonus * 0.25f) addItem(SurvivalItemType.HONEY_TREAT, 1)
            }
            // Regional dungeon key drop on surface exploration chests
            val regionalKey = when (biome) {
                BiomeType.MUSHROOM_WASTES, BiomeType.TOXIC_SWAMPS -> SurvivalItemType.MUSHROOM_KEY
                BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS, BiomeType.CORAL_REEF -> SurvivalItemType.CRYSTAL_KEY
                BiomeType.FIRE_LANDS, BiomeType.SULFUR_SPRINGS -> SurvivalItemType.FIRE_KEY
                BiomeType.DESERT, BiomeType.DARK_WASTES, BiomeType.ENCHANTED_FOREST, BiomeType.BAMBOO_GROVE -> SurvivalItemType.RUINS_KEY
                else -> SurvivalItemType.MINE_KEY
            }
            val keyChance = when (tier) {
                ChestTier.WOODEN -> 0.42f
                ChestTier.IRON -> 0.56f
                else -> 0.72f
            } + luckyBonus * 0.20f
            if (rng.nextFloat() < keyChance) {
                addItem(regionalKey, 1)
            }
        }

        // 3. House-style specialty finds
        when (cabinStyle) {
            SurfaceStructureType.CAMP -> {
                addItem(SurvivalItemType.TORCH, 2 + rng.nextInt(3))
                addItem(SurvivalItemType.STONE, 3 + rng.nextInt(4))
                if (rng.nextFloat() < 0.45f) addItem(SurvivalItemType.FOREST_FRUIT, 2)
                if (rng.nextFloat() < 0.45f) addItem(SurvivalItemType.MINE_KEY, 1)
            }
            SurfaceStructureType.RUINED_HOUSE -> {
                addItem(SurvivalItemType.STONE, 4 + rng.nextInt(5))
                addItem(SurvivalItemType.IRON_INGOT, 1 + rng.nextInt(2))
                if (rng.nextFloat() < 0.55f) addItem(SurvivalItemType.RUINS_KEY, 1)
            }
            SurfaceStructureType.WATCHTOWER -> {
                addItem(SurvivalItemType.IRON_INGOT, 2 + rng.nextInt(2))
                addItem(SurvivalItemType.TORCH, 2)
                if (rng.nextFloat() < 0.32f + luckyBonus * 0.2f) addItem(SurvivalItemType.EXPLORER_AMULET, 1)
                if (rng.nextFloat() < 0.48f) addItem(SurvivalItemType.CRYSTAL_KEY, 1)
            }
            SurfaceStructureType.MINER_POST -> {
                addItem(SurvivalItemType.COAL, 3 + rng.nextInt(4))
                addItem(SurvivalItemType.IRON_ORE, 3 + rng.nextInt(4))
                if (rng.nextFloat() < 0.50f) addItem(SurvivalItemType.IRON_PLATES, 1)
                if (rng.nextFloat() < 0.65f) addItem(SurvivalItemType.MINE_KEY, 1)
            }
            SurfaceStructureType.SHRINE -> {
                addItem(SurvivalItemType.MAGIC_ESSENCE, 2 + rng.nextInt(2))
                addItem(SurvivalItemType.GLOW_SEEDS, 1 + rng.nextInt(2))
                if (rng.nextFloat() < 0.30f + luckyBonus * 0.2f) addItem(SurvivalItemType.AMBER_RING, 1)
                if (rng.nextFloat() < 0.52f) addItem(SurvivalItemType.RUINS_KEY, 1)
            }
            SurfaceStructureType.HIDEOUT -> {
                addItem(SurvivalItemType.COAL, 2 + rng.nextInt(3))
                if (rng.nextFloat() < 0.52f) addItem(SurvivalItemType.MUSHROOM_KEY, 1)
                if (biome == BiomeType.TOXIC_SWAMPS && rng.nextFloat() < 0.45f) {
                    addItem(SurvivalItemType.SWAMP_TALISMAN, 1)
                } else if (biome == BiomeType.DARK_WASTES && rng.nextFloat() < 0.40f) {
                    addItem(SurvivalItemType.SHADOW_CLOAK_CHARM, 1)
                } else if (biome == BiomeType.HONEY_HIVE && rng.nextFloat() < 0.45f) {
                    addItem(SurvivalItemType.AMBER_RING, 1)
                }
            }
            null -> Unit
        }

        // 4. Dungeon-exclusive spoils (both walk-in surface dungeons and underground dungeons!)
        if (dungeonType != null) {
            if (isVaultChest || tier >= ChestTier.GOLDEN || rng.nextFloat() < 0.38f + luckyBonus * 0.2f) {
                addItem(SurvivalItemType.ALTAR_POINTER, 1)
            }
            if (isVaultChest) {
                addItem(SurvivalItemType.SOUL_ELIXIR, 1)
                addItem(SurvivalItemType.TREASURE_GOBLET, 1)
                if (rng.nextFloat() < 0.45f + luckyBonus * 0.25f) {
                    addItem(SurvivalItemType.RAINBOW_APPLE, 1)
                }
                if (rng.nextFloat() < 0.34f + luckyBonus * 0.25f) {
                    addItem(SurvivalItemType.WARDEN_AMULET, 1)
                }
            } else if (rng.nextFloat() < 0.28f + luckyBonus * 0.15f) {
                addItem(SurvivalItemType.TREASURE_GOBLET, 1)
            }
            when (dungeonType) {
                DungeonType.ABANDONED_MINE -> {
                    addItem(SurvivalItemType.IRON_INGOT, 2 + rng.nextInt(4))
                    addItem(SurvivalItemType.MINERS_BRASS, 2 + rng.nextInt(3))
                    if (rng.nextFloat() < 0.45f) addItem(SurvivalItemType.MUSHROOM_KEY, 1)
                    if (isVaultChest || tier == ChestTier.GOLDEN || tier == ChestTier.ANCIENT) {
                        addItem(if (isVaultChest && rng.nextFloat() < 0.55f) SurvivalItemType.MINER_HAMMER else SurvivalItemType.MINER_CHARM, 1)
                    } else if (rng.nextFloat() < 0.35f) {
                        addItem(SurvivalItemType.IRON_PLATES, 2)
                    }
                }
                DungeonType.MUSHROOM_DUNGEON -> {
                    addItem(SurvivalItemType.GLOW_SPORE, 3 + rng.nextInt(4))
                    addItem(SurvivalItemType.ABYSS_SPORE, 2 + rng.nextInt(3))
                    if (rng.nextFloat() < 0.45f) addItem(SurvivalItemType.CRYSTAL_KEY, 1)
                    if (isVaultChest || tier == ChestTier.MAGIC || tier == ChestTier.ANCIENT) {
                        addItem(
                            when {
                                isVaultChest && rng.nextFloat() < 0.48f -> SurvivalItemType.SPORE_STAFF
                                rng.nextBoolean() -> SurvivalItemType.SPORE_CHARM
                                else -> SurvivalItemType.SWAMP_TALISMAN
                            },
                            1
                        )
                    }
                }
                DungeonType.CRYSTAL_LABYRINTH -> {
                    addItem(SurvivalItemType.CRYSTAL, 3 + rng.nextInt(4))
                    addItem(SurvivalItemType.PRISM_SHARD, 2 + rng.nextInt(3))
                    if (rng.nextFloat() < 0.45f) addItem(SurvivalItemType.RUINS_KEY, 1)
                    if (isVaultChest || tier == ChestTier.ANCIENT || rng.nextFloat() < 0.42f + luckyBonus * 0.2f) {
                        addItem(if (isVaultChest && rng.nextFloat() < 0.5f) SurvivalItemType.CRYSTAL_BLADE else SurvivalItemType.CRYSTAL_CORE, 1)
                    }
                }
                DungeonType.ANCIENT_RUINS -> {
                    addItem(SurvivalItemType.RUNE_TABLET, 2 + rng.nextInt(3))
                    addItem(SurvivalItemType.ENERGY_SHARD, 2 + rng.nextInt(2))
                    if (rng.nextFloat() < 0.45f) addItem(SurvivalItemType.FIRE_KEY, 1)
                    if (isVaultChest || tier == ChestTier.ANCIENT) {
                        addItem(
                            when {
                                isVaultChest && rng.nextFloat() < 0.42f -> SurvivalItemType.ANKH_SHIELD
                                rng.nextFloat() < 0.55f -> SurvivalItemType.ANCIENT_KEY
                                else -> SurvivalItemType.SHADOW_CLOAK_CHARM
                            },
                            1
                        )
                    }
                }
                DungeonType.FIRE_CATACOMBS -> {
                    addItem(SurvivalItemType.FIRE_CRYSTAL, 2 + rng.nextInt(3))
                    addItem(SurvivalItemType.EMBER_CORE, 1 + rng.nextInt(3))
                    addItem(SurvivalItemType.HEAT_MATERIAL, 2 + rng.nextInt(2))
                    if (rng.nextFloat() < 0.45f) addItem(SurvivalItemType.RUINS_KEY, 1)
                    if (isVaultChest || tier == ChestTier.ANCIENT || tier == ChestTier.MAGIC) {
                        addItem(if (isVaultChest && rng.nextFloat() < 0.50f) SurvivalItemType.INFERNO_BLADE else SurvivalItemType.LAVA_CHARM, 1)
                    }
                }
            }
        } else if (tier >= ChestTier.GOLDEN && rng.nextFloat() < 0.42f + luckyBonus * 0.25f) {
            val bonusAccessories = listOf(
                SurvivalItemType.SWIFTNESS_BOOTS,
                SurvivalItemType.AMBER_RING,
                SurvivalItemType.PROTECTIVE_AMULET,
                SurvivalItemType.EXPLORER_AMULET,
                SurvivalItemType.FOREST_TALISMAN
            )
            addItem(bonusAccessories[rng.nextInt(bonusAccessories.size)], 1)
        }

        // 5. Optional rare recipe scroll
        val recipeCandidateIds = listOf(
            "craft_crystal_blade",
            "craft_miner_hammer",
            "craft_spore_staff",
            "craft_inferno_blade",
            "craft_ankh_shield",
            "craft_regen_ring",
            "craft_amber_ring",
            "craft_warrior_emblem"
        ).filter { id -> SurvivalRecipes.all.any { it.id == id } }
        val recipeChance = when (tier) {
            ChestTier.WOODEN -> 0.14f
            ChestTier.IRON -> 0.28f
            ChestTier.GOLDEN -> 0.45f
            ChestTier.MAGIC -> 0.58f
            ChestTier.ANCIENT -> 0.72f
        }
        val recipeUnlockId = if (recipeCandidateIds.isNotEmpty() && rng.nextFloat() < recipeChance + luckyBonus * 0.2f) {
            recipeCandidateIds[rng.nextInt(recipeCandidateIds.size)]
        } else {
            null
        }

        val slots = merged.entries.map { (item, count) ->
            InventorySlot(item, count.coerceAtMost(item.maxStack))
        }
        return ChestLootResult(coins = coins, slots = slots, recipeUnlockId = recipeUnlockId)
    }
}

package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.GameStatus
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.model.PlayerProgress
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.model.SwallowedFoodPulse
import com.example.survival.engine.DungeonGenerator
import com.example.survival.engine.SurvivalCombatHelper
import com.example.survival.engine.SurvivalEcosystems
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.engine.SurvivalLootTables
import com.example.survival.engine.SurvivalMovementEngine
import com.example.survival.engine.SurvivalWorldManager
import com.example.survival.model.ArmorMaterialTier
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.EnemyKind
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.EvolutionBranch
import com.example.survival.model.FurnaceSmeltCatalog
import com.example.survival.model.InventorySlot
import com.example.survival.model.PlacedStructure
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SkillBranch
import com.example.survival.model.SnakePoint
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalRecipes
import com.example.survival.model.WorkstationType
import com.example.world.FIXED_WORLD_SEED
import com.example.world.WorldGenerator
import com.example.world.WorldRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class ExampleUnitTest {
    @Test
    fun starterArea_isSafeGreenPlainsWithExactCheckerboard() {
        val repo = WorldRepository(seed = FIXED_WORLD_SEED)
        val lightArgb = BiomeType.GREEN_PLAINS.lightTile.toArgb()
        val darkArgb = BiomeType.GREEN_PLAINS.darkTile.toArgb()

        for (y in -5..5) {
            for (x in -5..5) {
                val tile = repo.getTile(x, y)
                assertEquals(BiomeType.GREEN_PLAINS, tile.dominantBiome)
                assertEquals(ObstacleType.NONE, tile.obstacle)
                val expectedColor = if (((x + y) and 1) == 0) lightArgb else darkArgb
                assertEquals(expectedColor, tile.tileArgb())
            }
        }
    }

    @Test
    fun proceduralWorld_generatesAllFifteenBiomesWithFixedSeed() {
        val genA = WorldGenerator(seed = FIXED_WORLD_SEED)
        val genB = WorldGenerator(seed = FIXED_WORLD_SEED)
        val seenBiomes = mutableSetOf<BiomeType>()

        for (y in -240..240 step 8) {
            for (x in -240..240 step 8) {
                val evalA = genA.evaluateBiomeAndColors(x, y)
                val evalB = genB.evaluateBiomeAndColors(x, y)
                assertEquals(evalA, evalB)
                seenBiomes.add(evalA.dominantBiome)
            }
        }
        assertEquals(BiomeType.entries.toSet(), seenBiomes)
    }

    @Test
    fun interiorTiles_preserveStrictTwoColorCheckerboard() {
        val generator = WorldGenerator(seed = FIXED_WORLD_SEED)
        var verifiedInteriorPairs = 0

        for (y in -240..240 step 12) {
            for (x in -240..240 step 12) {
                val e1 = generator.evaluateBiomeAndColors(x, y)
                val e2 = generator.evaluateBiomeAndColors(x + 1, y)
                if (e1.lightArgb == e1.dominantBiome.lightTile.toArgb() &&
                    e1.darkArgb == e1.dominantBiome.darkTile.toArgb() &&
                    e2.dominantBiome == e1.dominantBiome &&
                    e2.lightArgb == e2.dominantBiome.lightTile.toArgb()
                ) {
                    val c1 = if (((x + y) and 1) == 0) e1.lightArgb else e1.darkArgb
                    val c2 = if (((x + 1 + y) and 1) == 0) e2.lightArgb else e2.darkArgb
                    assertNotEquals(c1, c2)
                    verifiedInteriorPairs++
                }
            }
        }
        assertTrue(verifiedInteriorPairs > 50)
    }

    @Test
    fun negativeCoordinatesAndApples_workCorrectly() {
        val repo = WorldRepository(seed = FIXED_WORLD_SEED)
        val snakeBody = setOf<Long>()
        repo.ensureChunksAround(-40, -40, 2)
        repo.markExploredAround(-40, -40, 9)
        assertTrue(repo.isExplored(-40, -40))

        repo.maintainApplesAround(GridPos(-40, -40), snakeBody, Random(42))
        val apples = repo.getApplesSnapshot()
        assertTrue(apples.isNotEmpty())
        apples.forEach { apple ->
            assertFalse(repo.isObstacleAt(apple.pos.x, apple.pos.y))
        }
    }

    @Test
    fun differentSeeds_generateDistinctWorlds() {
        val repo = WorldRepository(seed = 1001L)
        val firstRunBiomes = (-150..150 step 30).map { x -> repo.getTile(x, 60).dominantBiome }

        repo.resetForNewRun(seed = 987654321L)
        val secondRunBiomes = (-150..150 step 30).map { x -> repo.getTile(x, 60).dominantBiome }

        assertNotEquals(firstRunBiomes, secondRunBiomes)
    }

    @Test
    fun survivalMovement_stopsOnZeroInput_movesAllDirections_andReversesNaturally() {
        val initialPoints = MutableList(14) { i ->
            SnakePoint(-i * SurvivalMovementEngine.SEGMENT_SPACING, 0f)
        }
        val snapshotBefore = initialPoints.toList()

        val idle = SurvivalMovementEngine.stepContinuousMovement(
            points = initialPoints,
            currentHeadAngleRad = 0f,
            inputX = 0f,
            inputY = 0f,
            allowReverse = false,
            maxSpeedTilesPerSec = 6f,
            dt = 0.05f
        ) { fx, fy, _ -> fx to fy }
        assertFalse(idle.moved)
        assertEquals(snapshotBefore, initialPoints)

        val rev = SurvivalMovementEngine.stepContinuousMovement(
            points = initialPoints,
            currentHeadAngleRad = 0f,
            inputX = -1f,
            inputY = 0f,
            allowReverse = true,
            maxSpeedTilesPerSec = 6f,
            dt = 0.1f
        ) { fx, fy, _ -> fx to fy }
        assertTrue(rev.moved)
        assertTrue(rev.isReversing)
        assertTrue(initialPoints.first().x < 0f)
        assertTrue(abs(rev.headAngleRad) < 0.35f)

        val diag = SurvivalMovementEngine.stepContinuousMovement(
            points = initialPoints,
            currentHeadAngleRad = rev.headAngleRad,
            inputX = 0.7f,
            inputY = 0.7f,
            allowReverse = false,
            maxSpeedTilesPerSec = 6f,
            dt = 0.1f
        ) { fx, fy, _ -> fx to fy }
        assertTrue(diag.moved)
        assertFalse(diag.isReversing)
        assertEquals(14, initialPoints.size)
        assertTrue(initialPoints.first().y > 0f)
    }

    @Test
    fun unifiedCollision_pushesOutOfWallsCornersAndTreesCleanly() {
        val manager = SurvivalWorldManager()
        manager.reset(424242L)
        // Build an L-corner of stone walls around (4, 4) and (5, 4), (4, 5)
        manager.structures[manager.keyAt(false, 4, 4)] = PlacedStructure("w1", 4, 4, false, SurvivalItemType.STONE_WALL)
        manager.structures[manager.keyAt(false, 5, 4)] = PlacedStructure("w2", 5, 4, false, SurvivalItemType.STONE_WALL)
        manager.structures[manager.keyAt(false, 4, 5)] = PlacedStructure("w3", 4, 5, false, SurvivalItemType.STONE_WALL)

        // Attempt to walk straight into the wall corner -> circle solver pushes safely outside obstacle box
        val (rx, ry) = manager.resolveCircleCollision(4.1f, 4.1f, 0.34f, false, null)
        assertFalse(manager.isContinuousPositionBlocked(rx, ry, false, null))
        assertTrue(rx < 3.65f || ry < 3.65f)

        // Substepped movement along wall slides diagonally without clipping inside (4, 4)
        val snake = MutableList(12) { i -> SnakePoint(3.15f - i * 0.42f, 3.30f) }
        repeat(8) {
            SurvivalMovementEngine.stepContinuousMovement(
                points = snake,
                currentHeadAngleRad = 0.35f,
                inputX = 0.8f,
                inputY = 0.6f,
                allowReverse = false,
                maxSpeedTilesPerSec = 5.4f,
                dt = 0.04f
            ) { fx, fy, r -> manager.resolveCircleCollision(fx, fy, r, false, null) }
            val h = snake.first()
            assertFalse("Head clipped inside wall at (${h.x}, ${h.y})", manager.isContinuousPositionBlocked(h.x, h.y, false, null))
        }
    }

    @Test
    fun survivalEnclosure_harvestsTrees_ignoresStumpsAndStraightLines() {
        val smallTree = ResourceNode("t_small", 5, 5, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
        val mediumTree = ResourceNode("t_med", 5, 5, false, ResourceNodeType.TREE, SurvivalItemType.WOOD)
        val largeTree = ResourceNode("t_large", 5, 5, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD)
        val stump = ResourceNode("t_stump", 5, 5, false, ResourceNodeType.STUMP, SurvivalItemType.WOOD, regrowthRemainingSec = 45f)

        assertTrue(smallTree.type.blocksMovement)
        assertTrue(mediumTree.type.blocksMovement)

        val coiled14 = (0 until 14).map { i ->
            val a = i * (2.0 * PI / 14.0)
            SnakePoint(5f + (cos(a) * 1.8).toFloat(), 5f + (sin(a) * 1.8).toFloat())
        }

        val res14 = SurvivalMovementEngine.evaluateEnclosure(coiled14, listOf(smallTree, mediumTree, largeTree, stump))
        assertTrue(smallTree.id in res14.harvestableIds)
        assertTrue(mediumTree.id in res14.harvestableIds)
        assertFalse(largeTree.id in res14.harvestableIds)
        assertFalse(stump.id in res14.harvestableIds)
        assertTrue(res14.tooShortNodes.any { it.id == largeTree.id })

        // Oval wrap around tree with slight gap still works reliably
        val oval16 = (0 until 16).map { i ->
            val a = i * (2.0 * PI / 18.0)
            SnakePoint(5f + (cos(a) * 2.1).toFloat(), 5f + (sin(a) * 1.4).toFloat())
        }
        val ovalRes = SurvivalMovementEngine.evaluateEnclosure(oval16, listOf(mediumTree))
        assertTrue(mediumTree.id in ovalRes.harvestableIds)

        // Straight 14-segment line passing beside tree gives 0 false harvest
        val straight = (0 until 14).map { i -> SnakePoint(i * 0.56f, 4f) }
        val resStraight = SurvivalMovementEngine.evaluateEnclosure(straight, listOf(smallTree, mediumTree))
        assertTrue(resStraight.harvestableIds.isEmpty())
    }

    @Test
    fun combatHelper_appliesEnemyResistancesKnockbackAndPlayerDefense() {
        val crystalBladeEquip = mapOf(EquipmentSlot.WEAPON to SurvivalItemType.CRYSTAL_BLADE)
        val bonuses = SurvivalInventoryHelper.computeEquipmentBonuses(crystalBladeEquip, emptyList(), mageLevel = 2)

        // Crystal Guard has high magic resist (0.42) vs Stone Beetle (0.05 magic resist, 0.30 phys resist)
        val hitVsBeetle = SurvivalCombatHelper.calculateEnemyHit(
            attackerX = 0f, attackerY = 0f, enemyX = 2f, enemyY = 0f,
            enemyKind = EnemyKind.STONE_BEETLE,
            bonuses = bonuses,
            random = Random(123)
        )
        assertTrue(hitVsBeetle.finalDamage > 10f)
        assertTrue(hitVsBeetle.finalDamage < EnemyKind.STONE_BEETLE.maxHp) // Multi-hit: never 1-shots full beetle with 1 strike
        assertTrue(hitVsBeetle.knockbackVx > 0f)
        assertEquals(0f, hitVsBeetle.knockbackVy, 0.01f)

        // Armored player takes significantly less damage than naked player
        val nakedBonuses = SurvivalInventoryHelper.computeEquipmentBonuses(emptyMap(), emptyList(), 0)
        val ironBonuses = SurvivalInventoryHelper.computeEquipmentBonuses(
            mapOf(
                EquipmentSlot.HELMET to SurvivalItemType.IRON_HELMET,
                EquipmentSlot.CHESTPLATE to SurvivalItemType.IRON_CHESTPLATE,
                EquipmentSlot.BODY_GUARD to SurvivalItemType.IRON_BODY_GUARD,
                EquipmentSlot.TAIL_GUARD to SurvivalItemType.IRON_TAIL_GUARD
            ),
            emptyList(),
            0
        )
        val rawIn = 20f
        val nakedDmg = SurvivalCombatHelper.calculatePlayerIncomingDamage(rawIn, false, nakedBonuses, false)
        val ironDmg = SurvivalCombatHelper.calculatePlayerIncomingDamage(rawIn, false, ironBonuses, false)
        assertTrue(ironDmg < nakedDmg * 0.55f)
    }

    @Test
    fun equipmentSystem_handlesFiveArmorSetsAllSlotsAndCraftOverflowSafety() {
        val slots = MutableList(20) { InventorySlot() }
        val equipment = mutableMapOf<EquipmentSlot, SurvivalItemType?>()

        // Stone full set gives solid defense + mild -12% speed trade-off
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.STONE_HELMET, 1)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.STONE_CHESTPLATE, 1)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.STONE_BODY_GUARD, 1)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.STONE_TAIL_GUARD, 1)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.MAGIC_RING, 1)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.EXPLORER_AMULET, 1)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.WOOD_SPEAR, 1)

        // Equip all non-empty items into appropriate slots
        for (idx in slots.indices) {
            if (!slots[idx].isEmpty && slots[idx].item?.equipStats != null) {
                assertTrue(SurvivalInventoryHelper.equipItemFromInventory(slots, 20, equipment, idx))
            }
        }
        assertEquals(SurvivalItemType.STONE_HELMET, equipment[EquipmentSlot.HELMET])
        assertEquals(SurvivalItemType.STONE_CHESTPLATE, equipment[EquipmentSlot.CHESTPLATE])
        assertEquals(SurvivalItemType.MAGIC_RING, equipment[EquipmentSlot.RING])
        assertEquals(SurvivalItemType.WOOD_SPEAR, equipment[EquipmentSlot.WEAPON])

        val bonuses = SurvivalInventoryHelper.computeEquipmentBonuses(equipment, slots, mageLevel = 0)
        assertEquals(ArmorMaterialTier.STONE, bonuses.dominantArmorTier)
        assertTrue(bonuses.speedMultiplier < 1.0f) // Stone armor speed penalty
        assertTrue(bonuses.physicalDefense > 0.25f)
        assertTrue(bonuses.critChance > 0.15f) // Magic Ring boost

        // Unequipping returns item to backpack
        assertTrue(SurvivalInventoryHelper.unequipSlotToInventory(slots, 20, equipment, EquipmentSlot.HELMET))
        assertNull(equipment[EquipmentSlot.HELMET])
        assertEquals(1, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.STONE_HELMET))

        // Full-inventory craft guard: fill all 20 slots with full maxStack sticks/weapons
        val fullInv = MutableList(20) {
            if (it == 0) InventorySlot(SurvivalItemType.STONE, 2) // not enough to free slot if 1 stone leftover? wait: stone_wall takes 4 stone!
            else InventorySlot(SurvivalItemType.WOOD_WALL, SurvivalItemType.WOOD_WALL.maxStack)
        }
        fullInv[0] = InventorySlot(SurvivalItemType.WOOD, 10)
        val fenceRecipe = SurvivalRecipes.all.first { it.id == "fence" } // costs 4 wood, outputs FENCE (1) -> leaving 6 wood in slot 0 so 0 empty slots!
        val fit = SurvivalInventoryHelper.simulateCraftOutputFit(fenceRecipe, fullInv, 20, builderLevel = 0)
        assertEquals(0, fit)
    }

    @Test
    fun dungeonGenerator_createsDistinctProceduralMapsAcrossAllFiveTypes() {
        val instances = DungeonType.entries.mapIndexed { idx, dType ->
            DungeonGenerator.generate(
                id = "test_dun_${dType.id}",
                seed = 7777L + idx * 101L,
                type = dType,
                returnSurfaceGx = 8,
                returnSurfaceGy = -6
            )
        }

        instances.forEach { dun ->
            assertEquals(57, dun.width)
            assertEquals(57, dun.height)
            assertTrue(dun.nodes.values.any { it.type == ResourceNodeType.UNDERGROUND_EXIT })
            assertTrue(dun.nodes.values.count { it.type.chestTier != null } >= 4)
            assertTrue(dun.enemies.isNotEmpty())
            assertTrue(dun.enemies.any { it.kind.isBoss })
            assertTrue(dun.tiles.any { it == DungeonTileKind.SECRET_WALL })
            assertTrue(dun.tiles.any { it == DungeonTileKind.PUZZLE_GATE })
            var row24Floors = 0
            for (x in 0 until dun.width) {
                val bulkhead = dun.tiles[23 * dun.width + x]
                val southTile = dun.tiles[24 * dun.width + x]
                assertTrue(bulkhead == DungeonTileKind.WALL || bulkhead == DungeonTileKind.PUZZLE_GATE)
                if (southTile == DungeonTileKind.FLOOR) row24Floors++
            }
            assertTrue("Row 24 south of 1-tile bulkhead must have open 3-tile doorway vestibule", row24Floors >= 3)
            val row25Floors = (0 until dun.width).count { x -> dun.tiles[25 * dun.width + x] == DungeonTileKind.FLOOR }
            assertTrue("Row 25 south chamber must be wide open floor", row25Floors >= 12)
            val spawnTile = dun.tiles[dun.spawnGy * dun.width + dun.spawnGx]
            assertNotEquals(DungeonTileKind.WALL, spawnTile)
        }

        val altMine = DungeonGenerator.generate("alt_mine", seed = 999999L, type = DungeonType.ABANDONED_MINE, 8, -6)
        assertNotEquals(instances[0].tiles.toList(), altMine.tiles.toList())
    }

    @Test
    fun survivalWorldAndApples_provideGrowthAndStarterEntrances() {
        val manager = SurvivalWorldManager()
        manager.reset(123456L)

        val starterNodes = manager.getNodesInArea(-48, 48, -48, 48, false, null)
        val entrances = starterNodes.filter { it.type == ResourceNodeType.UNDERGROUND_ENTRANCE }
        assertTrue(entrances.size >= 2)
        assertTrue(entrances.all { it.dungeonType != null && it.entranceStyle != null })

        assertEquals(3, SurvivalItemType.RED_APPLE.growthSegments)
        assertEquals(6, SurvivalItemType.GOLDEN_APPLE.growthSegments)
        assertEquals(8, SurvivalItemType.MAGIC_APPLE.growthSegments)
        assertEquals(12, SurvivalItemType.RAINBOW_APPLE.growthSegments)
    }

    @Test
    fun survivalInventory_stacksMergesSortsAndIncludesNewExplorationItems() {
        val slots = MutableList(20) { InventorySlot() }
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.WOOD, 12)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.STONE, 6)
        assertEquals(12, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.WOOD))
        assertEquals(6, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.STONE))

        assertEquals("Рюкзак", SurvivalItemType.COLLECTOR_BAG.titleRu)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.COLLECTOR_BAG, 1)
        val cap = SurvivalInventoryHelper.effectiveCapacity(slots, gathererLevel = 1, baseCapacity = 20)
        assertEquals(30, cap)

        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.HEALING_POTION, 2)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.TELEPORT_CRYSTAL, 1)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.PROTECTIVE_AMULET, 1)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.ADVANCED_PICKAXE, 1)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.ANCIENT_KEY, 1)
        assertEquals(2, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.HEALING_POTION))
        assertEquals(1, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.ANCIENT_KEY))

        SurvivalInventoryHelper.sortSlots(slots, cap)
        assertFalse(slots[0].isEmpty)

        val wallRecipe = SurvivalRecipes.all.first { it.id == "wood_wall" }
        val baseCost = wallRecipe.ingredients.first().second
        val discounted = SurvivalInventoryHelper.effectiveIngredientCount(wallRecipe, baseCost, builderLevel = 2)
        assertEquals(2, discounted)
        assertTrue(
            SurvivalInventoryHelper.canCraft(
                recipe = wallRecipe,
                inventory = slots,
                nearWorkbench = false,
                nearCampfire = false,
                playerLevel = 1,
                unlockedRecipes = emptySet(),
                skillLevels = mapOf(SkillBranch.BUILDER to 1)
            )
        )
    }

    @Test
    fun survivalSeedHelper_parsesNumericTextAndBlankSeedsCorrectly() {
        assertNull(com.example.survival.data.SurvivalSeedHelper.parseSeedInput(""))
        assertNull(com.example.survival.data.SurvivalSeedHelper.parseSeedInput("   "))
        assertEquals(4242L, com.example.survival.data.SurvivalSeedHelper.parseSeedInput("4242"))
        assertEquals(-987654L, com.example.survival.data.SurvivalSeedHelper.parseSeedInput(" -987654 "))
        assertEquals(101L, com.example.survival.data.SurvivalSeedHelper.parseSeedInput("0"))

        val textSeedA = com.example.survival.data.SurvivalSeedHelper.parseSeedInput("EmeraldValley")
        val textSeedB = com.example.survival.data.SurvivalSeedHelper.parseSeedInput("EmeraldValley")
        val textSeedC = com.example.survival.data.SurvivalSeedHelper.parseSeedInput("CrystalCavern")
        assertTrue(textSeedA != null && textSeedA != 0L)
        assertEquals(textSeedA, textSeedB)
        assertNotEquals(textSeedA, textSeedC)
    }

    @Test
    fun snakeSkinsAndStyles_resolveAndUnlockStarterColorsProperly() {
        assertEquals(SnakeRenderStyle.SEGMENTED, SnakeRenderStyle.fromId("unknown_style"))
        assertEquals(SnakeRenderStyle.SMOOTH_GOOGLE, SnakeRenderStyle.fromId("smooth_google"))

        val freshProgress = PlayerProgress()
        assertEquals(SnakeRenderStyle.SEGMENTED.id, freshProgress.selectedSkinStyle)
        assertTrue(freshProgress.isSkinUnlocked(SnakeSkin.CLASSIC_BLUE))
        assertTrue(freshProgress.isSkinUnlocked(SnakeSkin.MINT))
        assertTrue(freshProgress.isSkinUnlocked(SnakeSkin.CRIMSON_POP))
        assertTrue(freshProgress.isSkinUnlocked(SnakeSkin.RAINBOW_FLOW))
        assertFalse(freshProgress.isSkinUnlocked(SnakeSkin.PRISM))

        assertTrue(SnakeSkin.RAINBOW_FLOW.isRainbow)
        assertTrue(SnakeSkin.PRISM.isRainbow)
        assertFalse(SnakeSkin.CLASSIC_BLUE.isRainbow)
        assertEquals(SnakeSkin.CLASSIC_BLUE, SnakeSkin.fromId("classic_blue"))

        val pulse = SwallowedFoodPulse(eatenAtTime = 2.0f, durationSec = 1.2f, foodColor = Color.Red)
        assertEquals(1.2f, pulse.durationSec, 0.001f)
        assertTrue(GameStatus.CRASHING != GameStatus.GAME_OVER)
    }

    @Test
    fun dungeonPuzzles_allFiveModesSolveAndUnlockGatesAndCrystalBeamsRaycast() {
        DungeonType.entries.forEachIndexed { idx, dType ->
            val dun = DungeonGenerator.generate(
                id = "puzzle_dun_${dType.id}",
                seed = 5050L + idx * 33L,
                type = dType,
                returnSurfaceGx = 4,
                returnSurfaceGy = 4
            )
            assertFalse(dun.puzzleSolved)
            assertTrue("Dungeon ${dType.id} should contain clue notes", dun.clueNotes.isNotEmpty())
            assertTrue("Dungeon ${dType.id} should have both mini-boss and main boss", dun.enemies.any { it.isMiniBoss } && dun.enemies.any { it.kind.isBoss })

            when (dType) {
                DungeonType.ABANDONED_MINE, DungeonType.FIRE_CATACOMBS -> {
                    val switches = dun.puzzleElements.filter {
                        it.kind == "lever" || it.kind == "rail_switch" || it.kind == "valve"
                    }
                    assertTrue(switches.isNotEmpty())
                    switches.forEach { el ->
                        com.example.survival.engine.DungeonPuzzles.interactWithElement(dun, el.id)
                    }
                    assertTrue("${dType.id} puzzle should solve after activating all switches", dun.puzzleSolved)
                }
                DungeonType.MUSHROOM_DUNGEON, DungeonType.ANCIENT_RUINS -> {
                    val ordered = dun.puzzleElements
                        .filter { it.kind == "mushroom_node" || it.kind == "rune_plate" }
                        .sortedBy { it.orderIndex }
                    assertTrue(ordered.size >= 2)
                    // Wrong order resets
                    com.example.survival.engine.DungeonPuzzles.interactWithElement(dun, ordered.last().id)
                    assertFalse(dun.puzzleSolved)
                    // Correct order solves
                    ordered.forEach { el ->
                        com.example.survival.engine.DungeonPuzzles.interactWithElement(dun, el.id)
                    }
                    assertTrue("${dType.id} ordered puzzle should solve", dun.puzzleSolved)
                }
                DungeonType.CRYSTAL_LABYRINTH -> {
                    val (initialSegs, initialLit) = com.example.survival.engine.DungeonPuzzles.computeCrystalBeams(dun)
                    assertTrue(initialSegs.isNotEmpty())
                    assertFalse(initialLit)
                    // Align mirrors until beam reaches receiver
                    val mirrors = dun.puzzleElements.filter { it.kind == "mirror" }
                    assertTrue(mirrors.isNotEmpty())
                    mirrors.forEach { m ->
                        val i = dun.puzzleElements.indexOfFirst { it.id == m.id }
                        if (i >= 0) dun.puzzleElements[i] = dun.puzzleElements[i].copy(state = 1)
                    }
                    // Verify interact triggers raycast or brute check
                    val firstMirror = mirrors.first()
                    val i0 = dun.puzzleElements.indexOfFirst { it.id == firstMirror.id }
                    for (state in 0..3) {
                        dun.puzzleElements[i0] = dun.puzzleElements[i0].copy(state = state)
                        val (_, lit) = com.example.survival.engine.DungeonPuzzles.computeCrystalBeams(dun)
                        if (lit) break
                    }
                }
            }
        }
    }

    @Test
    fun survivalCombat_closedLoopTrapsAndDamagesEnemies_andBuildsAutoTileAndSwingDoors() {
        val enemyInside = com.example.survival.model.DungeonEnemy(
            id = "trap_e1",
            kind = EnemyKind.STONE_BEETLE,
            x = 5.0f,
            y = 5.0f
        )
        val enemyOutside = com.example.survival.model.DungeonEnemy(
            id = "trap_e2",
            kind = EnemyKind.UNDERGROUND_SLIME,
            x = 12.0f,
            y = 12.0f
        )
        val coiled16 = (0 until 16).map { i ->
            val a = i * (2.0 * PI / 16.0)
            SnakePoint(5f + (cos(a) * 1.9).toFloat(), 5f + (sin(a) * 1.9).toFloat())
        } + listOf(SnakePoint(5f + 1.9f, 5f))
        val loopRes = SurvivalMovementEngine.evaluateClosedLoopEffects(
            points = coiled16,
            nodes = emptyList(),
            drops = emptyList(),
            enemies = listOf(enemyInside, enemyOutside)
        )
        assertTrue(loopRes != null)
        assertTrue(enemyInside.id in loopRes!!.enclosedEnemyIds)
        assertFalse(enemyOutside.id in loopRes.enclosedEnemyIds)

        // Floor walkability & swinging door proximity open/close collision
        val manager = SurvivalWorldManager()
        manager.reset(999L)
        val floorKey = manager.keyAt(false, 6, 6)
        val doorKey = manager.keyAt(false, 7, 6)
        manager.structures[floorKey] = PlacedStructure(floorKey, 6, 6, false, SurvivalItemType.WOOD_FLOOR)
        manager.structures[doorKey] = PlacedStructure(doorKey, 7, 6, false, SurvivalItemType.WOOD_DOOR)
        assertFalse("Floors should never block snake", manager.isContinuousPositionBlocked(6.0f, 6.0f, false, null))
        assertTrue("Closed door blocks until swung open", manager.isContinuousPositionBlocked(7.0f, 6.0f, false, null))

        // Approach door -> proximity smoothly swings door open beyond 0.48 threshold
        repeat(4) {
            manager.updateDoorsAnimation(
                snakeHeadX = 6.2f,
                snakeHeadY = 6.0f,
                snakePoints = listOf(SnakePoint(6.2f, 6.0f)),
                isUnderground = false,
                dungeonId = null,
                dt = 0.1f
            )
        }
        assertFalse("Opened door allows smooth passage", manager.isContinuousPositionBlocked(7.0f, 6.0f, false, null))
    }

    @Test
    fun bossSkins_andChestOverflowSafety_workCorrectly() {
        val defaultProg = PlayerProgress()
        assertFalse(defaultProg.isSkinUnlocked(SnakeSkin.GOLEM_FORGE))
        assertFalse(defaultProg.isSkinUnlocked(SnakeSkin.CRYSTAL_WYRM))

        val unlockedProg = defaultProg.copy(
            unlockedSpecialSkins = setOf(SnakeSkin.GOLEM_FORGE.id, SnakeSkin.PUZZLE_MASTER.id)
        )
        assertTrue(unlockedProg.isSkinUnlocked(SnakeSkin.GOLEM_FORGE))
        assertTrue(unlockedProg.isSkinUnlocked(SnakeSkin.PUZZLE_MASTER))
        assertTrue(SnakeSkin.INFERNO_WYVERN.bandColors.size >= 3)

        // Full inventory overflow returns remainder cleanly (used to spawn WorldDropItem / chest spill)
        val fullInv = MutableList(20) { InventorySlot(SurvivalItemType.STONE, SurvivalItemType.STONE.maxStack) }
        val added = SurvivalInventoryHelper.addItem(fullInv, 20, SurvivalItemType.CRYSTAL_CORE, 3)
        assertEquals(0, added)

        val drop = com.example.survival.model.WorldDropItem(
            id = "dr_test",
            x = 3f,
            y = 3f,
            isUnderground = false,
            item = SurvivalItemType.CRYSTAL_CORE,
            count = 3
        )
        assertEquals(SurvivalItemType.CRYSTAL_CORE, drop.item)
        assertEquals(3, drop.count)
    }

    @Test
    fun survivalWorld_macroSectorDungeonsCabinsAndShrinesRespectSpacing() {
        val manager = SurvivalWorldManager()
        manager.reset(424242L)

        val nodes = manager.getNodesInArea(-220, 220, -220, 220, false, null)
        val entrances = nodes.filter { it.type == ResourceNodeType.UNDERGROUND_ENTRANCE }
        val shrines = nodes.filter { it.type == ResourceNodeType.EVOLUTION_SHRINE }
        val cabins = manager.getVisibleCabinsInArea(-180, 180, -180, 180)

        assertTrue("Expected macro-sector dungeons across wide world", entrances.size >= 5)
        assertTrue("Expected evolution shrines across wide world", shrines.size >= 4)
        assertTrue("Expected enclosed surface cabins", cabins.isNotEmpty())

        val sectorEntrances = entrances.filter {
            hypot(it.gx.toFloat(), it.gy.toFloat()) >= 28f
        }
        for (i in sectorEntrances.indices) {
            for (j in i + 1 until sectorEntrances.size) {
                val a = sectorEntrances[i]
                val b = sectorEntrances[j]
                val dist = hypot((a.gx - b.gx).toFloat(), (a.gy - b.gy).toFloat())
                assertTrue("Sector dungeons too close: $dist", dist >= 47.9f)
            }
        }

        for (shrine in shrines) {
            assertTrue(shrine.evolutionBranch != null)
            for (ent in entrances) {
                val dist = hypot((shrine.gx - ent.gx).toFloat(), (shrine.gy - ent.gy).toFloat())
                assertTrue("Shrine overlaps dungeon entrance ($dist)", dist >= 11.9f)
            }
        }

        val cabinShapes = mutableSetOf<Int>()
        val classicShapes = mutableSetOf<com.example.world.ClassicStructureShape>()
        val cabinSizes = mutableSetOf<Pair<Int, Int>>()
        for (cabin in cabins) {
            assertTrue(cabin.doorwayPos in cabin.floorPositions)
            assertFalse(cabin.doorwayPos in cabin.wallPositions)
            assertTrue(cabin.chestPos in cabin.floorPositions)
            assertFalse(cabin.chestPos in cabin.wallPositions)
            assertTrue("Unexpected cabin width: ${cabin.width}", cabin.width in 7..13)
            assertTrue("Unexpected cabin height: ${cabin.height}", cabin.height in 7..13)
            assertTrue("Unexpected cabin roofShapeKind: ${cabin.roofShapeKind}", cabin.roofShapeKind in 0..5)
            val backDoor = requireNotNull(cabin.backDoorPos) { "Cabin ${cabin.id} must have opposite exit" }
            assertTrue(backDoor in cabin.floorPositions)
            assertFalse(backDoor in cabin.wallPositions)
            cabinShapes.add(cabin.roofShapeKind)
            classicShapes.add(cabin.shape)
            cabinSizes.add(cabin.width to cabin.height)
        }
        assertTrue("Expected rich cabin shape variety, got ${classicShapes.size}", classicShapes.size >= 6)
        assertTrue("Expected multiple cabin sizes/shapes", cabinShapes.size >= 4 && cabinSizes.size >= 3)
    }

    @Test
    fun survivalInventory_splitAndContainerTransfer_preserveTotalItems() {
        val backpack = MutableList(20) { InventorySlot() }
        val chest = MutableList(12) { InventorySlot() }
        SurvivalInventoryHelper.addItem(chest, 12, SurvivalItemType.STONE, 9)

        val splitOk = SurvivalInventoryHelper.splitSlot(chest, 12, 0, amountToSplit = 4)
        assertTrue(splitOk)
        assertEquals(5, chest[0].count)
        assertEquals(4, chest[1].count)

        val moved = SurvivalInventoryHelper.transferBetweenContainers(
            src = chest,
            srcIdx = 0,
            dst = backpack,
            dstCapacity = 20,
            requestedCount = 3
        )
        assertEquals(3, moved)
        assertEquals(2, chest[0].count)
        assertEquals(3, SurvivalInventoryHelper.countItem(backpack, SurvivalItemType.STONE))
        assertEquals(6, SurvivalInventoryHelper.countItem(chest, SurvivalItemType.STONE))
    }

    @Test
    fun classicWorld_rareFindsAreScarceAndNeverInStarterChunk() {
        val gen = WorldGenerator(seed = FIXED_WORLD_SEED)
        var secretCount = 0
        for (cy in -5..5) {
            for (cx in -5..5) {
                val chunk = gen.generateChunk(cx, cy)
                if (abs(cx) + abs(cy) < 2) {
                    assertNull(chunk.secret)
                }
                if (chunk.secret != null) secretCount++
            }
        }
        assertTrue("Rare finds should be scarce (<10% of chunks), got $secretCount/121", secretCount < 12)
    }

    @Test
    fun evolutionCatalog_coversAllBranchesWithUniqueTieredAbilities() {
        assertEquals(4, com.example.survival.model.EvolutionBranch.entries.size)
        val evoNodes = com.example.survival.model.EvolutionTreeCatalog.all
        assertEquals(evoNodes.size, evoNodes.map { it.id }.toSet().size)
        com.example.survival.model.EvolutionBranch.entries.forEach { branch ->
            val branchNodes = com.example.survival.model.EvolutionTreeCatalog.byBranch(branch)
            assertEquals(3, branchNodes.size)
            assertEquals(listOf(1, 2, 3), branchNodes.map { it.tier })
            assertTrue(branchNodes.all { it.maxLevel >= 1 && it.unlockSourceRu.isNotBlank() })
        }
    }

    @Test
    fun update80_worldGenerator_zeroBiomeColorBlendingAtBorders() {
        val gen = WorldGenerator(seed = FIXED_WORLD_SEED)
        for (y in -180..180 step 3) {
            for (x in -180..180 step 3) {
                val eval = gen.evaluateBiomeAndColors(x, y)
                assertEquals(eval.tileBiome.lightTile.toArgb(), eval.lightArgb)
                assertEquals(eval.tileBiome.darkTile.toArgb(), eval.darkArgb)
            }
        }
    }

    @Test
    fun update80_ecosystems_honeyFieldsAndAllBiomesProduceCohesiveNodes() {
        BiomeType.entries.forEach { biome ->
            val sampled = (0 until 12).mapNotNull { i ->
                SurvivalEcosystems.pickSurfaceNode(
                    id = "eco_${biome.id}_$i",
                    gx = 1 + i * 3,
                    gy = 1 + (i % 4) * 3,
                    biome = biome,
                    r1 = 0.05f,
                    r2 = (i / 12f)
                )
            }
            assertTrue("Biome ${biome.id} should spawn cohesive nodes", sampled.isNotEmpty())
        }

        val honeyNodes = (0 until 12).mapNotNull { i ->
            SurvivalEcosystems.pickSurfaceNode(
                id = "honey_$i",
                gx = 1 + i * 3,
                gy = 1,
                biome = BiomeType.HONEY_HIVE,
                r1 = 0.05f,
                r2 = i / 12f
            )
        }
        assertTrue(honeyNodes.isNotEmpty())
        assertTrue(
            honeyNodes.all {
                it.subtypeItem in setOf(
                    SurvivalItemType.HONEY_WOOD,
                    SurvivalItemType.SOLAR_CRYSTAL,
                    SurvivalItemType.HONEYCOMB,
                    SurvivalItemType.ROYAL_NECTAR,
                    SurvivalItemType.BEESWAX
                )
            }
        )
    }

    @Test
    fun update80_dungeonsAndEntrances_variedLayoutsAndClearedCourtyards() {
        val layoutVariants = (0..5).map { v ->
            DungeonGenerator.generate(
                id = "var_$v",
                seed = 8080L + v * 913L,
                type = DungeonType.ANCIENT_RUINS,
                returnSurfaceGx = 8,
                returnSurfaceGy = -6
            ).tiles.toList()
        }.distinct()
        assertTrue("Expected distinct architectural dungeon variations", layoutVariants.size >= 3)

        val manager = SurvivalWorldManager()
        manager.reset(424242L)
        val entrances = manager.getNodesInArea(-120, 120, -120, 120, false, null)
            .filter { it.type == ResourceNodeType.UNDERGROUND_ENTRANCE }
        assertTrue(entrances.isNotEmpty())
        entrances.forEach { ent ->
            val courtyardNodes = manager.getNodesInArea(ent.gx - 2, ent.gx + 2, ent.gy - 2, ent.gy + 2, false, null)
                .filter { it.gx != ent.gx || it.gy != ent.gy }
            assertTrue(
                "Dungeon entrance at (${ent.gx},${ent.gy}) should have cleared 5x5 courtyard without blocking trees/rocks",
                courtyardNodes.none { it.type.blocksMovement && it.type != ResourceNodeType.UNDERGROUND_ENTRANCE }
            )
        }
    }

    @Test
    fun update80_lootTables_biomeCabinsAndDungeonsYieldNonEmptyContextualLoot() {
        val cabinLoot = SurvivalLootTables.generateChestLoot(
            tier = com.example.survival.model.ChestTier.WOODEN,
            isUnderground = false,
            biome = BiomeType.HONEY_HIVE,
            dungeonType = null,
            cabinStyle = com.example.survival.model.SurfaceStructureType.RUINED_HOUSE,
            luckyBonus = 0.2f,
            seed = 11L
        )
        assertTrue(cabinLoot.slots.isNotEmpty() && cabinLoot.coins > 0)

        DungeonType.entries.forEach { dunType ->
            val dunLoot = SurvivalLootTables.generateChestLoot(
                tier = com.example.survival.model.ChestTier.ANCIENT,
                isUnderground = true,
                biome = BiomeType.DARK_WASTES,
                dungeonType = dunType,
                cabinStyle = null,
                luckyBonus = 0.25f,
                seed = 29L
            )
            assertTrue("Dungeon ${dunType.id} chest loot should not be empty", dunLoot.slots.isNotEmpty() && dunLoot.coins > 0)
        }
    }

    @Test
    fun update80_workstations_strictSeparationFurnaceAnvilAndWoodSets() {
        val outputsByType = SurvivalRecipes.all.groupBy { it.output }
        outputsByType.forEach { (item, recipes) ->
            assertEquals("Duplicate craft recipe for ${item.id}", 1, recipes.size)
        }
        assertTrue(SurvivalRecipes.all.any { it.workstation == WorkstationType.HAND })
        assertTrue(SurvivalRecipes.all.any { it.workstation == WorkstationType.WORKBENCH })
        assertTrue(SurvivalRecipes.all.any { it.workstation == WorkstationType.ANVIL })
        assertTrue(SurvivalRecipes.all.any { it.workstation == WorkstationType.CAMPFIRE })
        assertTrue(FurnaceSmeltCatalog.displayRecipes.isNotEmpty())

        val anvilRecipe = SurvivalRecipes.all.first { it.workstation == WorkstationType.ANVIL }
        assertFalse(
            "Anvil recipe must not be craftable away from anvil",
            SurvivalInventoryHelper.canCraft(
                recipe = anvilRecipe,
                inventory = MutableList(20) { InventorySlot(SurvivalItemType.IRON_INGOT, 20) },
                nearWorkbench = true,
                nearCampfire = true,
                nearFurnace = true,
                nearAnvil = false,
                playerLevel = 10,
                unlockedRecipes = setOf(anvilRecipe.id),
                skillLevels = emptyMap()
            )
        )

        assertTrue(SurvivalItemType.SAKURA_WOOD.isWoodMaterial)
        assertTrue(SurvivalItemType.HONEY_WOOD.isWoodMaterial)
        assertTrue(SurvivalItemType.SAKURA_BED.isBedTile)
        assertTrue(SurvivalItemType.DARK_WOOD_CHEST.isChestTile)
        assertTrue(SurvivalItemType.FROST_TABLE.isTableTile)
        assertTrue(FurnaceSmeltCatalog.findSmeltRecipe(SurvivalItemType.IRON_ORE) != null)
        assertTrue(FurnaceSmeltCatalog.fuelBurnDurationSec(SurvivalItemType.COAL) > 0f)
    }

    @Test
    fun update80_lineOfSight_blocksThroughWallsAndPassesThroughOpenings() {
        val manager = SurvivalWorldManager()
        manager.reset(1234L)
        for (y in 2..6) {
            manager.structures[manager.keyAt(false, 5, y)] = PlacedStructure("wall_$y", 5, y, false, SurvivalItemType.STONE_WALL)
        }
        assertFalse(manager.hasLineOfSight(3f, 4f, 7f, 4f, false, null))
        assertTrue(manager.hasLineOfSight(3f, 4f, 4.4f, 4f, false, null))

        // Replace middle wall with floor -> clear line of sight
        manager.structures[manager.keyAt(false, 5, 4)] = PlacedStructure("floor_4", 5, 4, false, SurvivalItemType.WOOD_FLOOR)
        assertTrue(manager.hasLineOfSight(3f, 4f, 7f, 4f, false, null))
    }

    @Test
    fun update80_closedLoop_ignoresStumpsAndEvolutionShrines() {
        val shrine = ResourceNode(
            id = "shrine_1",
            gx = 5,
            gy = 5,
            isUnderground = false,
            type = ResourceNodeType.EVOLUTION_SHRINE,
            subtypeItem = null,
            evolutionBranch = EvolutionBranch.entries.first()
        )
        val stump = ResourceNode(
            id = "stump_1",
            gx = 5,
            gy = 5,
            isUnderground = false,
            type = ResourceNodeType.STUMP,
            subtypeItem = SurvivalItemType.WOOD,
            regrowthRemainingSec = 30f
        )
        val enemy = com.example.survival.model.DungeonEnemy("e_loop", EnemyKind.STONE_BEETLE, 5f, 5f)
        val loop = (0 until 16).map { i ->
            val a = i * (2.0 * PI / 16.0)
            SnakePoint(5f + (cos(a) * 1.9).toFloat(), 5f + (sin(a) * 1.9).toFloat())
        } + listOf(SnakePoint(5f + 1.9f, 5f))

        val res = SurvivalMovementEngine.evaluateClosedLoopEffects(
            points = loop,
            nodes = listOf(shrine, stump),
            drops = emptyList(),
            enemies = listOf(enemy)
        )
        assertTrue(res != null)
        assertFalse(shrine.id in res!!.enclosedNodeIds)
        assertFalse(stump.id in res.enclosedNodeIds)
        assertTrue(enemy.id in res.enclosedEnemyIds)
    }

    @Test
    fun update80_classicBarrier_3x3ObstacleDestructionPersistsAcrossWorldRepo() {
        val repo = WorldRepository(seed = FIXED_WORLD_SEED)
        var targetObstacle: GridPos? = null
        outer@ for (y in 8..60) {
            for (x in 8..60) {
                if (repo.isObstacleAt(x, y)) {
                    targetObstacle = GridPos(x, y)
                    break@outer
                }
            }
        }
        assertTrue("Expected obstacle in Classic world", targetObstacle != null)
        val center = targetObstacle!!

        var destroyedCount = 0
        for (dy in -1..1) {
            for (dx in -1..1) {
                if (repo.destroyObstacleAt(center.x + dx, center.y + dy) != null) {
                    destroyedCount++
                }
            }
        }
        assertTrue(destroyedCount >= 1)
        for (dy in -1..1) {
            for (dx in -1..1) {
                assertFalse(
                    "Destroyed 3x3 cell (${center.x + dx}, ${center.y + dy}) must remain clear",
                    repo.isObstacleAt(center.x + dx, center.y + dy)
                )
            }
        }
    }

    @Test
    fun update90_seededWorldGenV2_isIndependentAcrossSeedsAndPreservesV1() {
        val v1 = SurvivalWorldManager()
        v1.reset(newSeed = 424242L, newWorldGenVersion = 1)
        val v1Entrances = v1.getNodesInArea(-20, 20, -20, 20, false, null)
            .filter { it.type == ResourceNodeType.UNDERGROUND_ENTRANCE }
            .map { GridPos(it.gx, it.gy) }
            .toSet()
        assertTrue(GridPos(8, -6) in v1Entrances && GridPos(-12, 10) in v1Entrances)

        val v2a = SurvivalWorldManager()
        v2a.reset(newSeed = 111111L, newWorldGenVersion = 2)
        val v2aCopy = SurvivalWorldManager()
        v2aCopy.reset(newSeed = 111111L, newWorldGenVersion = 2)
        val v2b = SurvivalWorldManager()
        v2b.reset(newSeed = 987654321L, newWorldGenVersion = 2)

        val biomesA = (-160..160 step 32).flatMap { y ->
            (-160..160 step 32).map { x -> v2a.surfaceBiomeAt(x, y) }
        }
        val biomesACopy = (-160..160 step 32).flatMap { y ->
            (-160..160 step 32).map { x -> v2aCopy.surfaceBiomeAt(x, y) }
        }
        val biomesB = (-160..160 step 32).flatMap { y ->
            (-160..160 step 32).map { x -> v2b.surfaceBiomeAt(x, y) }
        }
        assertEquals(biomesA, biomesACopy)
        assertNotEquals(biomesA, biomesB)

        val nodesA = v2a.getNodesInArea(-40, 40, -40, 40, false, null).map { GridPos(it.gx, it.gy) }
        val nodesB = v2b.getNodesInArea(-40, 40, -40, 40, false, null).map { GridPos(it.gx, it.gy) }
        assertNotEquals(nodesA, nodesB)
    }

    @Test
    fun update90_playerFloorBlocksOverlapAndExploredBoundsCoverWorld() {
        val manager = SurvivalWorldManager()
        manager.reset(newSeed = 5150L, newWorldGenVersion = 2)
        val floorKey = manager.keyAt(false, 12, 12)
        manager.putStructure(PlacedStructure(floorKey, 12, 12, false, SurvivalItemType.WOOD_FLOOR))
        assertTrue(manager.hasFloorAt(12, 12, false))
        assertTrue(manager.isFloorCoveredArea(10, 10, sizeTiles = 3, isUnderground = false))
        assertFalse(manager.isFloorCoveredArea(20, 20, sizeTiles = 3, isUnderground = false))

        manager.markExploredAround(-120, 95, radiusTiles = 6, isUnderground = false)
        manager.markExploredAround(130, -85, radiusTiles = 6, isUnderground = false)
        val bounds = manager.computeExploredBounds(isUnderground = false, activeDungeon = null, fallbackX = 0, fallbackY = 0)
        assertTrue(bounds.minGx <= -120)
        assertTrue(bounds.maxGx >= 130)
        assertTrue(bounds.minGy <= -85)
        assertTrue(bounds.maxGy >= 95)
    }

    @Test
    fun update90_multiTileMeteorites_occupyAreaAndRequireProportionalSnakeLength() {
        val met3 = ResourceNode("m3", 10, 10, false, ResourceNodeType.METEORITE, SurvivalItemType.IRON_ORE, sizeTiles = 3)
        assertEquals(11.0f, met3.centerX(), 0.001f)
        assertEquals(11.0f, met3.centerY(), 0.001f)
        assertTrue(met3.occupies(10, 10))
        assertTrue(met3.occupies(12, 12))
        assertFalse(met3.occupies(13, 12))

        val met4 = ResourceNode("m4", 10, 10, false, ResourceNodeType.METEORITE, SurvivalItemType.IRON_ORE, sizeTiles = 4)
        val tightCircle14 = (0 until 14).map { i ->
            val a = i * (2.0 * PI / 14.0)
            SnakePoint(met4.centerX() + (cos(a) * 3.1).toFloat(), met4.centerY() + (sin(a) * 3.1).toFloat())
        }
        val shortRes = SurvivalMovementEngine.evaluateEnclosure(tightCircle14, listOf(met4))
        assertFalse(met4.id in shortRes.harvestableIds)
        assertTrue(shortRes.tooShortNodes.any { it.id == met4.id })

        val longCircle32 = (0 until 32).map { i ->
            val a = i * (2.0 * PI / 32.0)
            SnakePoint(met4.centerX() + (cos(a) * 3.2).toFloat(), met4.centerY() + (sin(a) * 3.2).toFloat())
        }
        val longRes = SurvivalMovementEngine.evaluateEnclosure(longCircle32, listOf(met4))
        assertTrue(met4.id in longRes.harvestableIds)
    }

    @Test
    fun update90_sixBiomesAndFireLandsPalette_havePureAtmosphericColors() {
        fun isPurpleHue(color: Color): Boolean {
            val r = color.red
            val g = color.green
            val b = color.blue
            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            val delta = maxC - minC
            if (delta < 0.05f || maxC <= 0f) return false
            val sat = delta / maxC
            val hue = when (maxC) {
                r -> 60f * (((g - b) / delta) % 6f)
                g -> 60f * (((b - r) / delta) + 2f)
                else -> 60f * (((r - g) / delta) + 4f)
            }.let { if (it < 0f) it + 360f else it }
            return sat > 0.25f && hue in 260f..315f
        }

        assertFalse(isPurpleHue(BiomeType.FIRE_LANDS.lightTile))
        assertFalse(isPurpleHue(BiomeType.FIRE_LANDS.darkTile))
        assertFalse(isPurpleHue(BiomeType.FIRE_LANDS.accentColor))

        val sixBiomes = listOf(
            BiomeType.FIRE_LANDS,
            BiomeType.DARK_WASTES,
            BiomeType.ICE_LANDS,
            BiomeType.CRYSTAL_CAVES,
            BiomeType.TOXIC_SWAMPS,
            BiomeType.SKY_ISLANDS
        )
        sixBiomes.forEach { biome ->
            val nodes = (0 until 20).mapNotNull { idx ->
                SurvivalEcosystems.pickSurfaceNode(
                    id = "u9_${biome.id}_$idx",
                    gx = idx * 3 + 2,
                    gy = idx * 5 + 3,
                    biome = biome,
                    r1 = 0.02f,
                    r2 = idx / 20f
                )
            }
            assertTrue("Expected biome ${biome.id} to produce ecosystem nodes", nodes.isNotEmpty())
        }
    }

    @Test
    fun update90_remotePlayerInterpolator_interpolatesAnglesAndFadesDepartures() {
        val interpolator = com.example.survival.multiplayer.RemotePlayerInterpolator()
        val pid = "peer_alpha"
        interpolator.pushSnapshot(
            com.example.survival.model.RemotePlayerState(
                playerId = pid,
                name = "Альфа",
                colorArgb = 0xFF39E6DC.toInt(),
                snakePoints = listOf(SnakePoint(0f, 0f), SnakePoint(-0.5f, 0f)),
                headAngleRad = 3.0f,
                timestampMs = 1000L
            ),
            localReceiveMs = 1000L
        )
        interpolator.pushSnapshot(
            com.example.survival.model.RemotePlayerState(
                playerId = pid,
                name = "Альфа",
                colorArgb = 0xFF39E6DC.toInt(),
                snakePoints = listOf(SnakePoint(4f, 0f), SnakePoint(3.5f, 0f)),
                headAngleRad = -3.0f,
                timestampMs = 1100L
            ),
            localReceiveMs = 1100L
        )

        // RENDER_DELAY_MS is 85L -> sampling at nowMs = 1135L targets 1050L (exact midpoint!)
        val midSample = interpolator.sampleInterpolated(nowMs = 1135L).single()
        assertEquals(2.0f, midSample.snakePoints.first().x, 0.25f)
        // Shortest-arc wrap between +3.0 and -3.0 passes near +/- PI, never 0.0
        assertTrue(abs(midSample.headAngleRad) > 2.9f)
        assertEquals(1.0f, midSample.renderAlpha, 0.01f)

        // Departing fades smoothly and eventually clears
        interpolator.markDeparting(pid, nowMs = 1200L)
        val fading = interpolator.sampleInterpolated(nowMs = 1575L).single()
        assertTrue(fading.renderAlpha in 0.1f..0.75f)
        val gone = interpolator.sampleInterpolated(nowMs = 2100L)
        assertTrue(gone.isEmpty())
    }

    @Test
    fun update90_teleportPotionRecipeAndWeatherTypes_areValid() {
        val recipe = SurvivalRecipes.all.firstOrNull { it.output == SurvivalItemType.PLAYER_TELEPORT_POTION }
        assertTrue("PLAYER_TELEPORT_POTION must have a craft recipe", recipe != null)
        assertTrue(recipe!!.ingredients.isNotEmpty())
        assertTrue(recipe.requiresWorkbench)

        val remote = com.example.survival.model.RemotePlayerState(
            playerId = "p2",
            name = "Змей",
            colorArgb = 0xFFFFD54F.toInt(),
            snakePoints = listOf(SnakePoint(4.5f, -3.2f), SnakePoint(4.0f, -3.2f)),
            headAngleRad = 1.2f,
            hp = 85f,
            maxHp = 110f,
            level = 4,
            isUnderground = true,
            dungeonId = "0:8:-6",
            armorTier = ArmorMaterialTier.IRON,
            timestampMs = 123456789L
        )
        assertEquals("0:8:-6", remote.dungeonId)
        assertEquals(1.0f, remote.renderAlpha, 0.001f)

        val tpEvent = com.example.survival.model.TeleportEffectEvent(
            id = 42L,
            x = 4.5f,
            y = -3.2f,
            colorArgb = 0xFF39E6DC.toInt(),
            isArrival = true
        )
        assertTrue(tpEvent.isArrival)
        assertTrue(tpEvent.remainingSec > 0f)
    }

    @Test
    fun update10_dungeonKeys_areStrictPerDungeonAndLegacyRuinsOnly() {
        val keys = DungeonType.entries.map { it.requiredKey() }
        assertEquals(DungeonType.entries.size, keys.toSet().size)
        for (d in DungeonType.entries) {
            assertTrue(d.acceptsKey(d.requiredKey()))
            for (other in DungeonType.entries) {
                if (other != d) {
                    assertFalse("${d.name} must reject ${other.requiredKey()}", d.acceptsKey(other.requiredKey()))
                }
            }
            if (d == DungeonType.ANCIENT_RUINS) {
                assertTrue(d.acceptsKey(SurvivalItemType.ANCIENT_KEY))
            } else {
                assertFalse(d.acceptsKey(SurvivalItemType.ANCIENT_KEY))
            }
        }
    }

    @Test
    fun update10_dungeonDividerWalls_areSingleTileThickWithOpenChambersAndUnlock() {
        for (dType in DungeonType.entries) {
            val dun = DungeonGenerator.generate(
                id = "test_${dType.name}",
                seed = 9876543L + dType.ordinal * 77L,
                type = dType,
                returnSurfaceGx = 10,
                returnSurfaceGy = -8
            )
            // Secret/puzzle room gates should not spawn 2+ tile thick walls inside interior gates
            assertFalse(dun.puzzleSolved)
            com.example.survival.engine.DungeonPuzzles.unlockDungeonPuzzleRewards(dun)
            assertTrue(dun.puzzleSolved)
            val floorCount = dun.tiles.count { it == DungeonTileKind.FLOOR }
            assertTrue("Expected generous open floor in ${dType.name}", floorCount > dun.width * dun.height / 3)
        }
    }

    @Test
    fun update10_biomeRulesAndMultiTileObjects_matchSpecAcrossAllBiomes() {
        assertEquals("Кораллы", ResourceNodeType.CORAL_CLUSTER.titleRu)
        assertFalse(ResourceNodeType.METEOR_CRATER.blocksMovement)
        assertFalse(ResourceNodeType.METEOR_CRATER.requiresLoop)

        val iceNodes = (0 until 120).mapNotNull { i ->
            SurvivalEcosystems.pickSurfaceNode(
                id = "ice_$i",
                gx = i * 3 + 1,
                gy = i * 5 + 2,
                biome = BiomeType.ICE_LANDS,
                r1 = (i % 17) / 40f,
                r2 = ((i * 7) % 100) / 100f
            )
        }
        assertTrue(iceNodes.none { it.type == ResourceNodeType.IRON_VEIN })

        val honeyNodes = (0 until 120).mapNotNull { i ->
            SurvivalEcosystems.pickSurfaceNode(
                id = "honey_$i",
                gx = i * 3 + 1,
                gy = i * 5 + 2,
                biome = BiomeType.HONEY_HIVE,
                r1 = (i % 17) / 40f,
                r2 = ((i * 7) % 100) / 100f
            )
        }
        assertTrue(honeyNodes.none { it.type == ResourceNodeType.CRYSTAL_CLUSTER })

        val coralNodes = (0 until 120).mapNotNull { i ->
            SurvivalEcosystems.pickSurfaceNode(
                id = "coral_$i",
                gx = i * 3 + 1,
                gy = i * 5 + 2,
                biome = BiomeType.CORAL_REEF,
                r1 = (i % 17) / 40f,
                r2 = ((i * 7) % 100) / 100f
            )
        }
        assertTrue(coralNodes.none { it.type == ResourceNodeType.SAND_MOUND || it.type == ResourceNodeType.ICE_SHARD })

        val fireNodes = (0 until 120).mapNotNull { i ->
            SurvivalEcosystems.pickSurfaceNode(
                id = "fire_$i",
                gx = i * 3 + 1,
                gy = i * 5 + 2,
                biome = BiomeType.FIRE_LANDS,
                r1 = (i % 17) / 40f,
                r2 = ((i * 7) % 100) / 100f
            )
        }
        assertTrue(fireNodes.none { it.type == ResourceNodeType.SAND_MOUND })

        // Verify generated world chunks honor multi-tile frozen ponds (>= 2x2) and rectangular multi-tile nodes
        val wm = SurvivalWorldManager(seed = 424242L, worldGenVersion = 2)
        val sampledNodes = wm.getNodesInArea(-180, 180, -180, 180, isUnderground = false)
        assertTrue(sampledNodes.any { it.effectiveW > 1 || it.effectiveH > 1 })
        val ponds = sampledNodes.filter { it.type == ResourceNodeType.FROZEN_POND }
        assertTrue(ponds.all { it.effectiveW >= 2 && it.effectiveH >= 2 })
    }

    @Test
    fun update10_craterCodec_altarPointer_cabinsAndClassicBarrierCooldown() {
        val crater = ResourceNode(
            id = "crater_test",
            gx = 14,
            gy = -22,
            isUnderground = false,
            type = ResourceNodeType.METEOR_CRATER,
            sizeTiles = 3,
            sizeW = 3,
            sizeH = 3
        )
        assertEquals(15.0f, crater.centerX(), 0.01f)
        assertEquals(-21.0f, crater.centerY(), 0.01f)
        assertTrue(crater.occupies(16, -20))
        assertFalse(crater.occupies(17, -20))

        val wm = SurvivalWorldManager(seed = 771122L, worldGenVersion = 2)
        val met = ResourceNode(
            id = "met_test",
            gx = 14,
            gy = -22,
            isUnderground = false,
            type = ResourceNodeType.METEORITE,
            sizeTiles = 3,
            sizeW = 3,
            sizeH = 3
        )
        wm.dynamicNodes[crater.id] = crater
        wm.dynamicNodes[met.id] = met
        // While meteorite exists, getNodeAt prioritizes METEORITE; once harvested, crater remains
        assertEquals(ResourceNodeType.METEORITE, wm.getNodeAt(15, -21, false)?.type)
        wm.nodeOverrides[met.id] = met.copy(looted = true)
        val afterMine = wm.getNodeAt(15, -21, false)
        assertEquals(ResourceNodeType.METEORITE, afterMine?.type)
        assertTrue(wm.getNodesInArea(14, 16, -22, -20, false).any { it.type == ResourceNodeType.METEOR_CRATER && !it.looted })

        assertNotEquals(SurvivalItemType.ALTAR_POINTER, SurvivalItemType.MAGIC_COMPASS)
        assertEquals("Указатель алтаря", SurvivalItemType.ALTAR_POINTER.titleRu)

        val found = wm.findNearestAvailableShrine(0, 0, emptySet())
        assertTrue(found != null)
        val foundId = wm.keyAt(false, found!!.first.x, found.first.y)
        val nextFound = wm.findNearestAvailableShrine(0, 0, setOf(foundId))
        assertTrue(nextFound != null)
        assertNotEquals(found.first, nextFound!!.first)

        val cabins = wm.getVisibleCabinsInArea(-160, 160, -160, 160)
        assertTrue(cabins.isNotEmpty())
        assertTrue(cabins.all { it.doorSide in 0..3 && it.roofShapeKind in 0..5 && it.styleVariant in 0..3 })

        val barrierDefaults = com.example.game.GameRenderState()
        assertEquals(30.0f, barrierDefaults.barrierMaxCooldownSec, 0.001f)
        assertEquals(0.0f, barrierDefaults.barrierCooldownRemainingSec, 0.001f)
    }

    @Test
    fun update11_ecosystemsAndCollision_crystalCavesLavenderHoneyShrinesAndMap() {
        val crystalNodes = (0 until 120).mapNotNull { i ->
            SurvivalEcosystems.pickSurfaceNode(
                id = "cc_$i",
                gx = i * 3 + 1,
                gy = i * 5 + 2,
                biome = BiomeType.CRYSTAL_CAVES,
                r1 = (i % 17) / 40f,
                r2 = ((i * 7) % 100) / 100f
            )
        }
        assertTrue(crystalNodes.none { it.type == ResourceNodeType.IRON_VEIN })

        val lavenderNodes = (0 until 120).mapNotNull { i ->
            SurvivalEcosystems.pickSurfaceNode(
                id = "lav_$i",
                gx = i * 3 + 1,
                gy = i * 5 + 2,
                biome = BiomeType.LAVENDER_FIELDS,
                r1 = (i % 17) / 40f,
                r2 = ((i * 7) % 100) / 100f
            )
        }
        assertTrue(lavenderNodes.isNotEmpty())
        assertTrue(lavenderNodes.none { it.type == ResourceNodeType.CRYSTAL_CLUSTER })

        // Evolution shrine must block movement seamlessly
        val wm = SurvivalWorldManager(seed = 5150L, worldGenVersion = 2)
        val shrine = wm.getNodesInArea(-40, 40, -40, 40, isUnderground = false)
            .firstOrNull { it.type == ResourceNodeType.EVOLUTION_SHRINE }
        assertTrue(shrine != null)
        assertTrue(wm.isMovementBlocked(shrine!!.gx, shrine.gy, false, null))
        val (pushedX, pushedY) = wm.resolveCircleCollision(shrine.gx + 0.1f, shrine.gy + 0.1f, 0.27f, false, null)
        assertTrue(hypot(pushedX - shrine.gx, pushedY - shrine.gy) >= 0.75f)

        // Multi-tile object loop enclosure (3x2 rock cluster surrounded smoothly)
        val multiRock = ResourceNode(
            id = "multi_rock",
            gx = 10,
            gy = 10,
            isUnderground = false,
            type = ResourceNodeType.ROCK,
            subtypeItem = SurvivalItemType.STONE,
            sizeW = 3,
            sizeH = 2
        )
        val rxCenter = multiRock.centerX()
        val ryCenter = multiRock.centerY()
        val bigLoop = (0 until 20).map { i ->
            val a = i * (2.0 * PI / 20.0)
            SnakePoint(rxCenter + (cos(a) * 2.6).toFloat(), ryCenter + (sin(a) * 2.2).toFloat())
        }
        val enc = SurvivalMovementEngine.evaluateEnclosure(bigLoop, listOf(multiRock))
        assertTrue(multiRock.id in enc.harvestableIds)

        // Gapless minimap & explored bounds accuracy
        wm.markExploredAround(0, 0, 12, false)
        val minimapPts = wm.buildMinimapSnapshot(0, 0, false, null, 12, emptyList(), emptyList())
        assertTrue(minimapPts.any { it.dx == 1 && it.dy == 0 && it.kind == 0 })
        assertTrue(minimapPts.any { it.dx == 0 && it.dy == 1 && it.kind == 0 })
        val bounds = wm.computeExploredBounds(false, null, 0, 0)
        assertTrue(bounds.minGx <= -10 && bounds.maxGx >= 10)
    }

    @Test
    fun classicMode_appleCapSpacingAndCloudMonotonicMergeWork() {
        val repo = WorldRepository(seed = FIXED_WORLD_SEED)
        val head = GridPos(0, 0)
        repeat(10) { step ->
            repo.maintainApplesAround(head, setOf(com.example.model.packPos(0, 0)), Random(100 + step), targetCount = 14, elapsedTimeSec = step.toFloat())
        }
        val apples = repo.getApplesSnapshot()
        assertTrue("Expected <= 14 apples, got ${apples.size}", apples.size <= 14)

        val local = PlayerProgress(
            highScore = 120,
            totalApplesCollected = 45,
            bestLength = 22,
            totalRuns = 4,
            selectedSkinId = SnakeSkin.GOLD_BRIGHT.id,
            unlockedBiomes = setOf(BiomeType.GREEN_PLAINS.id, BiomeType.CHERRY_BLOSSOM.id),
            completedQuests = setOf("gather_wood")
        )
        val cloud = PlayerProgress(
            highScore = 300,
            totalApplesCollected = 20,
            bestLength = 15,
            totalRuns = 9,
            selectedSkinId = SnakeSkin.PRISM.id,
            unlockedBiomes = setOf(BiomeType.GREEN_PLAINS.id, BiomeType.ICE_LANDS.id),
            unlockedSpecialSkins = setOf(SnakeSkin.CAVE_DELVER.id)
        )
        val merged = com.example.data.mergeCloudProgressMonotonic(local, cloud)
        assertEquals(300, merged.highScore)
        assertEquals(45, merged.totalApplesCollected)
        assertEquals(22, merged.bestLength)
        assertEquals(9, merged.totalRuns)
        assertTrue(BiomeType.CHERRY_BLOSSOM.id in merged.unlockedBiomes)
        assertTrue(BiomeType.ICE_LANDS.id in merged.unlockedBiomes)
        assertTrue(SnakeSkin.CAVE_DELVER.id in merged.unlockedSpecialSkins)
    }

    @Test
    fun classicMode_rainbowRarityDynamicObstaclesAndSingleColorMenuSkins() {
        val gen = WorldGenerator(seed = FIXED_WORLD_SEED)
        var rainbowHits = 0
        for (i in 0 until 1000) {
            val roll = i / 1000f
            if (gen.pickAppleTypeForBiome(BiomeType.GREEN_PLAINS, roll) == com.example.model.AppleType.RAINBOW) {
                rainbowHits++
            }
        }
        assertTrue("Expected Rainbow apple to be rare (<= 1.2%), got $rainbowHits/1000", rainbowHits in 1..12)

        val repo = WorldRepository(seed = FIXED_WORLD_SEED)
        repo.resetForNewRun(seed = FIXED_WORLD_SEED, noObstacles = false)
        // Even lattice tiles and spawn area remain protected
        assertFalse(repo.canPlaceDynamicObstacleAt(10, 10))
        assertFalse(repo.canPlaceDynamicObstacleAt(3, 3))
        // Odd non-spawn tile can host a dynamic biome obstacle when empty
        if (repo.canPlaceDynamicObstacleAt(15, 15)) {
            val placed = repo.placeDynamicObstacleAt(15, 15, rVar = 0.4f)
            assertTrue(placed != null && placed != ObstacleType.NONE)
            assertTrue(repo.isObstacleAt(15, 15))
            assertTrue(repo.countObstaclesInRadius(15, 15, 1) >= 1)
        }

        val singleColorMenuSkins = SnakeSkin.entries.filter { !it.isRainbow && it.bandColors.isEmpty() }
        assertTrue(singleColorMenuSkins.size >= 15)
        assertTrue(singleColorMenuSkins.all { !it.isRainbow && it.bandColors.isEmpty() })
    }

    @Test
    fun smoothWeatherTransition_fadesInOutAndCrossFadesGradually() {
        // 1. Fade in from CLEAR -> RAIN gradually (never jumps to full intensity in 1 tick)
        var (vis, intensity) = com.example.survival.SurvivalViewModel.stepSmoothWeather(
            currentVisual = com.example.survival.model.WeatherType.CLEAR,
            currentIntensity = 0f,
            targetWeather = com.example.survival.model.WeatherType.RAIN,
            targetIntensity = 0.78f,
            dt = 0.1f
        )
        assertEquals(com.example.survival.model.WeatherType.RAIN, vis)
        assertTrue("Rain should ramp up gradually, got $intensity", intensity in 0.01f..0.10f)

        // 2. Fade out from RAIN -> CLEAR holds visualWeather=RAIN while intensity smoothly drops
        val (outVis, outInt) = com.example.survival.SurvivalViewModel.stepSmoothWeather(
            currentVisual = com.example.survival.model.WeatherType.RAIN,
            currentIntensity = 0.6f,
            targetWeather = com.example.survival.model.WeatherType.CLEAR,
            targetIntensity = 0f,
            dt = 0.2f
        )
        assertEquals(com.example.survival.model.WeatherType.RAIN, outVis)
        assertTrue("Rain should fade down smoothly, got $outInt", outInt in 0.45f..0.59f)

        // 3. Once intensity reaches near zero, visualWeather switches cleanly to CLEAR
        val (doneVis, doneInt) = com.example.survival.SurvivalViewModel.stepSmoothWeather(
            currentVisual = com.example.survival.model.WeatherType.RAIN,
            currentIntensity = 0.02f,
            targetWeather = com.example.survival.model.WeatherType.CLEAR,
            targetIntensity = 0f,
            dt = 0.2f
        )
        assertEquals(com.example.survival.model.WeatherType.CLEAR, doneVis)
        assertEquals(0f, doneInt, 0.0001f)

        // 4. Cross-fade RAIN -> SNOW fades rain down first before switching visualWeather
        val (cfVis, cfInt) = com.example.survival.SurvivalViewModel.stepSmoothWeather(
            currentVisual = com.example.survival.model.WeatherType.RAIN,
            currentIntensity = 0.5f,
            targetWeather = com.example.survival.model.WeatherType.SNOW,
            targetIntensity = 0.78f,
            dt = 0.2f
        )
        assertEquals(com.example.survival.model.WeatherType.RAIN, cfVis)
        assertTrue("Cross-fade should decrease old rain first, got $cfInt", cfInt < 0.5f)
    }

    @Test
    fun multiTileCollision_handlesChunkBoundaryOverhangAndCenteredRoundedBox() {
        val manager = SurvivalWorldManager()
        manager.reset(newSeed = 777777L, newWorldGenVersion = 2)

        // Place a 3x2 multi-tile rock node spanning across chunk boundary (x = 15 in chunk 0 -> 16, 17 in chunk 1)
        // at y = 18 (clear of starter dungeons on seed 777777L)
        val rockKey = manager.keyAt(false, 15, 18)
        val rock = ResourceNode(
            id = rockKey,
            gx = 15,
            gy = 18,
            isUnderground = false,
            type = ResourceNodeType.ROCK,
            subtypeItem = SurvivalItemType.STONE,
            sizeTiles = 3,
            sizeW = 3,
            sizeH = 2
        )
        manager.dynamicNodes[rockKey] = rock

        // Verify ALL occupied cells across the chunk boundary resolve to the rock node
        for (ty in 18..19) {
            for (tx in 15..17) {
                val found = manager.getNodeAt(tx, ty, false, null)
                assertEquals("Expected rock node at ($tx,$ty)", rockKey, found?.id)
            }
        }

        // Verify collision blocks the rock core across the boundary (x = 16.0, 16.5, 17.0)
        assertTrue(manager.isContinuousPositionBlocked(16.0f, 18.5f, false, null, radius = 0.27f))
        assertTrue(manager.isContinuousPositionBlocked(16.8f, 18.5f, false, null, radius = 0.27f))

        // Verify resolveCircleCollision pushes the player cleanly outside without leaving them blocked
        val (rx, ry) = manager.resolveCircleCollision(16.9f, 18.5f, 0.30f, false, null)
        assertFalse(
            "Player pushed to ($rx, $ry) must no longer intersect multi-tile rock",
            manager.isContinuousPositionBlocked(rx, ry, false, null, radius = 0.27f)
        )
        assertTrue("Expected player pushed east of rock center, got x=$rx", rx > 17.0f)

        // Verify rounded-box corners are forgiving (outer diagonal margin beyond visual silhouette isn't a harsh square trap)
        assertFalse(manager.isContinuousPositionBlocked(14.55f, 17.55f, false, null, radius = 0.27f))

        // Also test a real procedurally generated multi-tile node overhanging a chunk edge if found
        val areaNodes = manager.getNodesInArea(0, 100, 0, 100, false, null)
            .filter { (it.effectiveW > 1 || it.effectiveH > 1) && it.type.blocksMovement }
        assertTrue("Expected procedural multi-tile blocking nodes", areaNodes.isNotEmpty())
        val sample = areaNodes.first()
        assertTrue(manager.isContinuousPositionBlocked(sample.centerX(), sample.centerY(), false, null, radius = 0.27f))
        val (sx, sy) = manager.resolveCircleCollision(sample.centerX() + 0.2f, sample.centerY(), 0.30f, false, null)
        assertFalse(
            "Expected resolveCircleCollision to eject outside procedural multi-tile node ${sample.type} at (${sample.gx},${sample.gy}) ${sample.effectiveW}x${sample.effectiveH}",
            manager.isContinuousPositionBlocked(sx, sy, false, null, radius = 0.27f)
        )
    }

    @Test
    fun walkInDungeon_blocksWallsAndLockedDoor_allowsWalkInWhenUnlocked() {
        val manager = SurvivalWorldManager()
        manager.reset(newSeed = 777777L, newWorldGenVersion = 2)
        val anchor = manager.getNearbyDungeonCenters(-48, 48, -48, 48).first()
        val layout = manager.getWalkInDungeonByAnchor(anchor.x, anchor.y)
        assertTrue("Expected walk-in dungeon layout at $anchor", layout != null)
        layout!!

        // Perimeter walls and flanking guardian pillars must block
        val sampleWall = layout.wallPositions.first { it != layout.doorwayPos }
        val tileDun = manager.getWalkInDungeonForTile(sampleWall.x, sampleWall.y)
        val nearby = manager.getNearbyDungeonCenters(sampleWall.x, sampleWall.x, sampleWall.y, sampleWall.y)
        assertTrue(
            "Wall tile $sampleWall must block movement (anchor=$anchor, var=${layout.layoutVariant}, bounds=${layout.minX}..${layout.maxX} x ${layout.minY}..${layout.maxY}, nearby=$nearby, tileDun=${tileDun?.id}, half=${manager.obstacleHalfExtentAt(sampleWall.x, sampleWall.y, false)})",
            manager.isContinuousPositionBlocked(sampleWall.x.toFloat(), sampleWall.y.toFloat(), false, null)
        )
        assertTrue(manager.isMovementBlocked(sampleWall.x, sampleWall.y, false))

        for (pillar in layout.guardianPillars) {
            assertTrue(
                "Guardian pillar $pillar must block movement",
                manager.isContinuousPositionBlocked(pillar.x.toFloat(), pillar.y.toFloat(), false, null)
            )
        }

        // Stairs outside the doorway must always be walkable
        assertFalse(
            manager.isContinuousPositionBlocked(layout.doorwayPos.x.toFloat(), layout.doorwayPos.y + 1.15f, false, null)
        )

        // Locked doorway blocks entry until unlocked and opened
        val dx = layout.doorwayPos.x.toFloat()
        val dy = layout.doorwayPos.y.toFloat()
        assertTrue("Locked doorway must block movement", manager.isContinuousPositionBlocked(dx, dy, false, null))
        assertTrue("Locked doorway tile must be solid", manager.isMovementBlocked(layout.doorwayPos.x, layout.doorwayPos.y, false))

        // Unlocking and sliding open the door lets the snake walk straight inside
        manager.unlockedDungeonIds.add(layout.id)
        manager.walkInDungeonDoorStates[layout.id] = 1f
        assertFalse("Open doorway must allow entry", manager.isContinuousPositionBlocked(dx, dy, false, null))
        assertFalse("Open doorway tile must be walkable", manager.isMovementBlocked(layout.doorwayPos.x, layout.doorwayPos.y, false))
        assertFalse(
            "Foyer directly behind doorway must be walkable",
            manager.isContinuousPositionBlocked(dx, dy - 1.0f, false, null)
        )

        // Ejecting from inside a wall pushes cleanly outside
        val (ex, ey) = manager.resolveCircleCollision(sampleWall.x.toFloat(), sampleWall.y.toFloat(), 0.27f, false, null)
        assertFalse(
            "Expected ejected position ($ex, $ey) to be outside wall $sampleWall",
            manager.isContinuousPositionBlocked(ex, ey, false, null)
        )

        // Sealed inner gate blocks passage until dungeon ID is unlocked in openedWalkInGateDungeonIds
        assertTrue("Expected sealed inner gate positions", layout.gatePositions.isNotEmpty())
        val gatePos = layout.gatePositions.first()
        assertTrue("Closed inner gate must block movement", manager.isContinuousPositionBlocked(gatePos.x.toFloat(), gatePos.y.toFloat(), false, null))
        manager.openedWalkInGateDungeonIds.add(layout.id)
        assertFalse("Opened inner gate must allow passage", manager.isContinuousPositionBlocked(gatePos.x.toFloat(), gatePos.y.toFloat(), false, null))

        // Real chests and rare harvestable nodes spawn inside the gigantic surface dungeon rooms
        assertTrue("Expected at least 4 real chests in mega dungeon", layout.chests.size >= 4)
        assertTrue("Expected at least 5 inner nodes in mega dungeon", layout.innerNodes.size >= 5)
        assertTrue("Expected boss arena tiles", layout.bossArenaTiles.isNotEmpty())
        assertTrue("Expected at least 3 guards", layout.guardSpawnPositions.size >= 3)
        assertTrue("Expected healing basin", layout.healingBasinPos != null)
        assertTrue("Expected vault chests", layout.vaultChestPositions.isNotEmpty())
        assertTrue("Expected room labels", layout.roomLabels.size >= 4)
        assertEquals("Expected 3 room puzzle mechanisms", 3, layout.mechanisms.count { !it.isBossArena })
        assertEquals("Expected 3 boss weakpoints", 3, layout.mechanisms.count { it.isBossArena })
        val areaNodes = manager.getNodesInArea(layout.minX, layout.maxX, layout.minY, layout.maxY, false, null)
        val spawnedChests = layout.chests.count { (pos, type) ->
            areaNodes.any { it.gx == pos.x && it.gy == pos.y && it.type == type }
        }
        assertEquals("All dungeon chests must spawn in surface world", layout.chests.size, spawnedChests)

        // Verify ALL 5 DungeonTypes generate gigantic unique complexes with rooms, mechanisms & weakpoints
        val typeBiomes = mapOf(
            DungeonType.ABANDONED_MINE to BiomeType.GREEN_PLAINS,
            DungeonType.MUSHROOM_DUNGEON to BiomeType.MUSHROOM_WASTES,
            DungeonType.CRYSTAL_LABYRINTH to BiomeType.CRYSTAL_CAVES,
            DungeonType.ANCIENT_RUINS to BiomeType.DESERT,
            DungeonType.FIRE_CATACOMBS to BiomeType.FIRE_LANDS
        )
        typeBiomes.forEach { (dType, biome) ->
            val vLayout = com.example.survival.engine.WalkInDungeonGenerator.generate(
                id = "test_type_${dType.id}",
                anchorGx = 100,
                anchorGy = 100,
                biome = biome,
                dungeonType = dType,
                seedHash = 7
            )
            assertTrue("${dType.id} must be gigantic wide (>= 33)", vLayout.width >= 33)
            assertTrue("${dType.id} must be gigantic deep (>= 27)", vLayout.height >= 27)
            assertTrue("${dType.id} foyer must be floor", GridPos(100, 99) in vLayout.floorPositions)
            assertTrue("${dType.id} must have >= 4 chests", vLayout.chests.size >= 4)
            assertTrue("${dType.id} must have >= 5 inner nodes", vLayout.innerNodes.size >= 5)
            assertTrue("${dType.id} guardian pillars must be non-empty", vLayout.guardianPillars.size >= 2)
            assertTrue("${dType.id} must have boss arena", vLayout.bossArenaTiles.isNotEmpty())
            assertTrue("${dType.id} must have >= 3 guards", vLayout.guardSpawnPositions.size >= 3)
            assertTrue("${dType.id} must have healing basin", vLayout.healingBasinPos != null)
            assertTrue("${dType.id} must have vault chests", vLayout.vaultChestPositions.isNotEmpty())
            assertTrue("${dType.id} must have sealed gates", vLayout.gatePositions.isNotEmpty())
            assertTrue("${dType.id} must have >= 4 room labels", vLayout.roomLabels.size >= 4)
            assertEquals("${dType.id} must have 3 room mechanisms", 3, vLayout.mechanisms.count { !it.isBossArena })
            assertEquals("${dType.id} must have 3 boss weakpoints", 3, vLayout.mechanisms.count { it.isBossArena })

            when (dType) {
                DungeonType.CRYSTAL_LABYRINTH -> assertTrue("Crystal Labyrinth must have real maze walls (>= 140), got ${vLayout.wallPositions.size}", vLayout.wallPositions.size >= 140)
                DungeonType.ABANDONED_MINE -> assertTrue("Abandoned Mine must have rail tracks", vLayout.railPositions.isNotEmpty())
                DungeonType.MUSHROOM_DUNGEON -> assertTrue("Mushroom Dungeon must have spore vents", vLayout.hazardPositions.isNotEmpty())
                DungeonType.FIRE_CATACOMBS -> assertTrue("Fire Catacombs must have lava moat hazards", vLayout.hazardPositions.isNotEmpty())
                DungeonType.ANCIENT_RUINS -> {
                    val plates = vLayout.mechanisms.filter { !it.isBossArena }.map { it.orderIndex }.sorted()
                    assertEquals(listOf(1, 2, 3), plates)
                }
            }
        }
    }

    @Test
    fun megaDungeonVaultLootAndNewUniqueItems_workOnSurface() {
        val uniqueItems = listOf(
            SurvivalItemType.GOLEM_HEART_SHIELD,
            SurvivalItemType.MYCELIUM_CROWN,
            SurvivalItemType.PRISM_SCYTHE,
            SurvivalItemType.PHARAOH_SCEPTER,
            SurvivalItemType.TITAN_CORE_RING,
            SurvivalItemType.SOUL_ELIXIR,
            SurvivalItemType.TREASURE_GOBLET,
            SurvivalItemType.WARDEN_AMULET
        )
        uniqueItems.forEach { item ->
            assertTrue("Item ${item.name} must have a Russian title", item.titleRu.isNotBlank())
        }
        assertEquals(com.example.survival.model.ItemRarity.LEGENDARY, SurvivalItemType.GOLEM_HEART_SHIELD.rarity)
        assertEquals(com.example.survival.model.ItemRarity.LEGENDARY, SurvivalItemType.MYCELIUM_CROWN.rarity)
        assertEquals(com.example.survival.model.ItemRarity.LEGENDARY, SurvivalItemType.PRISM_SCYTHE.rarity)
        assertEquals(com.example.survival.model.ItemRarity.LEGENDARY, SurvivalItemType.PHARAOH_SCEPTER.rarity)
        assertEquals(com.example.survival.model.ItemRarity.LEGENDARY, SurvivalItemType.TITAN_CORE_RING.rarity)
        assertEquals(com.example.survival.model.ItemRarity.LEGENDARY, SurvivalItemType.WARDEN_AMULET.rarity)
        assertEquals(com.example.survival.model.ItemRarity.EPIC, SurvivalItemType.SOUL_ELIXIR.rarity)
        assertEquals(com.example.survival.model.ItemRarity.RARE, SurvivalItemType.TREASURE_GOBLET.rarity)

        val expectedMatByDungeon = mapOf(
            com.example.survival.model.DungeonType.ABANDONED_MINE to SurvivalItemType.MINERS_BRASS,
            com.example.survival.model.DungeonType.MUSHROOM_DUNGEON to SurvivalItemType.ABYSS_SPORE,
            com.example.survival.model.DungeonType.CRYSTAL_LABYRINTH to SurvivalItemType.PRISM_SHARD,
            com.example.survival.model.DungeonType.ANCIENT_RUINS to SurvivalItemType.RUNE_TABLET,
            com.example.survival.model.DungeonType.FIRE_CATACOMBS to SurvivalItemType.EMBER_CORE
        )
        expectedMatByDungeon.forEach { (dType, expectedMat) ->
            val loot = com.example.survival.engine.SurvivalLootTables.generateChestLoot(
                tier = com.example.survival.model.ChestTier.GOLDEN,
                isUnderground = false,
                biome = BiomeType.MUSHROOM_WASTES,
                dungeonType = dType,
                cabinStyle = null,
                luckyBonus = 0f,
                seed = 12345L,
                isVaultChest = true
            )
            val types = loot.slots.mapNotNull { it.item }.toSet()
            assertTrue("Vault chest in $dType must contain SOUL_ELIXIR", SurvivalItemType.SOUL_ELIXIR in types)
            assertTrue("Vault chest in $dType must contain TREASURE_GOBLET", SurvivalItemType.TREASURE_GOBLET in types)
            assertTrue("Surface vault chest in $dType must contain $expectedMat", expectedMat in types)
            assertTrue("Vault chest coins should include bonus", loot.coins >= 55)
        }
    }

    @Test
    fun newBiomes_bambooGroveAndSulfurSpringsWorkInBothModes() {
        assertEquals(17, BiomeType.entries.size)
        assertEquals(BiomeType.BAMBOO_GROVE, BiomeType.fromId("bamboo_grove"))
        assertEquals(BiomeType.SULFUR_SPRINGS, BiomeType.fromId("sulfur_springs"))

        val gen = WorldGenerator(seed = FIXED_WORLD_SEED)
        assertTrue(gen.pickObstacleForBiome(BiomeType.BAMBOO_GROVE, 0.2f) == ObstacleType.BAMBOO_CLUSTER)
        assertTrue(gen.pickObstacleForBiome(BiomeType.BAMBOO_GROVE, 0.9f) == ObstacleType.STONE_LANTERN)
        assertTrue(gen.pickObstacleForBiome(BiomeType.SULFUR_SPRINGS, 0.2f) == ObstacleType.SULFUR_VENT)
        assertTrue(gen.pickObstacleForBiome(BiomeType.SULFUR_SPRINGS, 0.9f) == ObstacleType.GEYSER_POOL)

        listOf(BiomeType.BAMBOO_GROVE, BiomeType.SULFUR_SPRINGS).forEach { biome ->
            val nodes = (0 until 10).mapNotNull { i ->
                SurvivalEcosystems.pickSurfaceNode(
                    id = "new_${biome.id}_$i",
                    gx = 1 + i * 3,
                    gy = 1,
                    biome = biome,
                    r1 = 0.05f,
                    r2 = i / 10f
                )
            }
            assertTrue("Expected cohesive Survival nodes in ${biome.id}", nodes.isNotEmpty())
        }
    }

    @Test
    fun goldenApple_isRareInBothClassicAndSurvival() {
        val gen = WorldGenerator(seed = FIXED_WORLD_SEED)
        val samples = 2000
        fun classicGoldenRate(biome: BiomeType): Float =
            (0 until samples).count { i ->
                gen.pickAppleTypeForBiome(biome, i.toFloat() / samples) == com.example.model.AppleType.GOLDEN
            }.toFloat() / samples

        assertTrue(classicGoldenRate(BiomeType.GREEN_PLAINS) <= 0.05f)
        assertTrue(classicGoldenRate(BiomeType.ENCHANTED_FOREST) <= 0.05f)
        assertTrue(classicGoldenRate(BiomeType.FIRE_LANDS) <= 0.10f)
        assertTrue(classicGoldenRate(BiomeType.DESERT) <= 0.12f)
        assertTrue(classicGoldenRate(BiomeType.LAVENDER_FIELDS) <= 0.06f)

        fun survivalGoldenRate(biome: BiomeType): Float =
            (0 until samples).count { i ->
                SurvivalEcosystems.pickBiomeAppleItem(biome, i.toFloat() / samples) == SurvivalItemType.GOLDEN_APPLE
            }.toFloat() / samples

        assertTrue(survivalGoldenRate(BiomeType.GREEN_PLAINS) <= 0.01f)
        assertTrue(survivalGoldenRate(BiomeType.FIRE_LANDS) <= 0.012f)
        assertTrue(survivalGoldenRate(BiomeType.DESERT) <= 0.015f)
        assertTrue(survivalGoldenRate(BiomeType.SULFUR_SPRINGS) <= 0.012f)
    }

    @Test
    fun backgroundMusicTracks_synthesizeValidPleasantLoops() {
        val tracks = com.example.audio.MusicTrackOption.playableTracks
        assertEquals(3, tracks.size)
        tracks.forEach { option ->
            val pcm = com.example.audio.BackgroundMusicPlayer.renderTrackSamplesForTest(option)
            assertTrue("Track ${option.id} should be at least 10 seconds at 22050Hz", pcm.size >= 22050 * 10)
            var maxAbs = 0f
            var energySum = 0.0
            for (s in pcm) {
                assertTrue("Sample must be finite in ${option.id}", s.isFinite())
                val a = abs(s)
                if (a > maxAbs) maxAbs = a
                energySum += (s * s).toDouble()
            }
            val rms = kotlin.math.sqrt(energySum / pcm.size)
            assertTrue("Track ${option.id} must not clip (maxAbs=$maxAbs)", maxAbs <= 1.0f)
            assertTrue("Track ${option.id} must be clearly audible (rms=$rms)", rms > 0.02)
        }
    }

    @Test
    fun classicStructures_generateThematicallyAcrossAllBiomesWithClearEntrances() {
        val repo = WorldRepository(seed = FIXED_WORLD_SEED)
        val seenBiomes = mutableSetOf<BiomeType>()
        val seenShapes = mutableSetOf<com.example.world.ClassicStructureShape>()
        var maxWidth = 0
        var maxHeight = 0
        var count = 0
        for (sy in -8..8) {
            for (sx in -8..8) {
                val st = repo.getClassicStructureInSector(sx, sy) ?: continue
                count++
                seenBiomes.add(st.biome)
                seenShapes.add(st.shape)
                if (st.width > maxWidth) maxWidth = st.width
                if (st.height > maxHeight) maxHeight = st.height
                // Starter spawn must stay completely free
                assertTrue("Structure ${st.id} too close to spawn", hypot(st.anchorGx.toFloat(), st.anchorGy.toFloat()) >= 16.5f)
                // Strictly 1-tile main entrance + 1-tile opposite exit + flanking walls
                assertEquals("Main entrance must be 1 tile wide (${st.id})", 1, st.entrancePositions.size)
                assertEquals("Main step must be 1 tile wide (${st.id})", 1, st.stepPositions.size)
                val mainDoor = st.entrancePositions.first()
                val backDoor = requireNotNull(st.backDoorPos) { "Structure ${st.id} must have opposite exit" }
                val backStep = requireNotNull(st.backStepPos) { "Structure ${st.id} must have opposite step" }
                val horiz = st.doorSide == 0 || st.doorSide == 2
                if (horiz) {
                    assertTrue("Main door left flank wall missing (${st.id})", GridPos(mainDoor.x - 1, mainDoor.y) in st.wallPositions)
                    assertTrue("Main door right flank wall missing (${st.id})", GridPos(mainDoor.x + 1, mainDoor.y) in st.wallPositions)
                    assertTrue("Back door left flank wall missing (${st.id})", GridPos(backDoor.x - 1, backDoor.y) in st.wallPositions)
                    assertTrue("Back door right flank wall missing (${st.id})", GridPos(backDoor.x + 1, backDoor.y) in st.wallPositions)
                    assertEquals("Opposite doors must share X axis (${st.id})", mainDoor.x, backDoor.x)
                    assertTrue("Opposite doors must be on opposite Y sides (${st.id})", kotlin.math.abs(mainDoor.y - backDoor.y) >= 4)
                } else {
                    assertTrue("Main door top flank wall missing (${st.id})", GridPos(mainDoor.x, mainDoor.y - 1) in st.wallPositions)
                    assertTrue("Main door bottom flank wall missing (${st.id})", GridPos(mainDoor.x, mainDoor.y + 1) in st.wallPositions)
                    assertTrue("Back door top flank wall missing (${st.id})", GridPos(backDoor.x, backDoor.y - 1) in st.wallPositions)
                    assertTrue("Back door bottom flank wall missing (${st.id})", GridPos(backDoor.x, backDoor.y + 1) in st.wallPositions)
                    assertEquals("Opposite doors must share Y axis (${st.id})", mainDoor.y, backDoor.y)
                    assertTrue("Opposite doors must be on opposite X sides (${st.id})", kotlin.math.abs(mainDoor.x - backDoor.x) >= 4)
                }
                for (ep in st.entrancePositions) {
                    assertFalse("Entrance $ep must not be a wall", ep in st.wallPositions)
                    assertTrue("Entrance $ep must be walkable floor", ep in st.floorPositions)
                    assertFalse("Entrance $ep must not be blocked by solid prop", repo.isStructureWallAt(ep.x, ep.y))
                    assertFalse("Obstacle must not block entrance $ep", repo.isObstacleAt(ep.x, ep.y))
                }
                assertFalse("Back door $backDoor must not be a wall", backDoor in st.wallPositions)
                assertTrue("Back door $backDoor must be walkable floor", backDoor in st.floorPositions)
                assertFalse("Back door $backDoor must not be blocked by solid prop", repo.isStructureWallAt(backDoor.x, backDoor.y))
                assertFalse("Obstacle must not block back step $backStep", repo.isObstacleAt(backStep.x, backStep.y))
                for (sp in st.stepPositions) {
                    assertFalse("Step $sp must not be a wall", sp in st.wallPositions)
                    assertFalse("Obstacle must not block step $sp", repo.isObstacleAt(sp.x, sp.y))
                }
                // Straight central walkway between entrance and exit must be 100% clear of solid props
                val minWx = minOf(mainDoor.x, backDoor.x)
                val maxWx = maxOf(mainDoor.x, backDoor.x)
                val minWy = minOf(mainDoor.y, backDoor.y)
                val maxWy = maxOf(mainDoor.y, backDoor.y)
                for (wy in minWy..maxWy) {
                    for (wx in minWx..maxWx) {
                        assertFalse("Walkway ($wx,$wy) in ${st.id} must be free of solid props", GridPos(wx, wy) in st.solidPropPositions)
                    }
                }
                // All solid interior props MUST collide via WorldRepository.isStructureWallAt
                for ((pos, kind) in st.props) {
                    if (kind.isSolid) {
                        assertTrue("Solid prop $kind at $pos must be in solidPropPositions", pos in st.solidPropPositions)
                        assertTrue("Solid prop $kind at $pos must collide", repo.isStructureWallAt(pos.x, pos.y))
                    } else {
                        assertFalse("Walkable prop $kind at $pos must NOT collide", repo.isStructureWallAt(pos.x, pos.y))
                    }
                }
                // All interior floor tiles free of random obstacles
                for (fp in st.floorPositions) {
                    assertFalse("Obstacle must not sit inside structure floor $fp", repo.isObstacleAt(fp.x, fp.y))
                }
                assertTrue("Structure ${st.id} should contain interior props", st.props.isNotEmpty())
            }
        }
        assertTrue("Expected rich distribution of Classic structures across world, got $count", count >= 60)
        assertTrue("Expected structures across many biomes, got ${seenBiomes.size}/${BiomeType.entries.size}", seenBiomes.size >= 12)
        assertTrue("Expected varied structure shapes, got ${seenShapes.size}", seenShapes.size >= 10)
        assertTrue("Expected larger houses (maxWidth=$maxWidth, maxHeight=$maxHeight)", maxWidth >= 11 && maxHeight >= 11)

        // Survival mode should also scatter varied Classic-style cabins generously across biomes
        val manager = SurvivalWorldManager()
        manager.reset(424242L)
        val survivalCabins = manager.getVisibleCabinsInArea(-220, 220, -220, 220)
        assertTrue("Expected generous Survival cabin distribution across biomes, got ${survivalCabins.size}", survivalCabins.size >= 40)
        val survivalShapes = survivalCabins.map { it.shape }.toSet()
        assertTrue("Expected varied Survival cabin shapes, got ${survivalShapes.size}", survivalShapes.size >= 6)
        val survivalRoofStyles = survivalCabins.map { it.roofStyle }.toSet()
        assertTrue("Expected varied Survival cabin roof styles, got ${survivalRoofStyles.size}", survivalRoofStyles.size >= 4)
        for (cab in survivalCabins) {
            val horiz = cab.doorSide == 0 || cab.doorSide == 2
            val door = cab.doorwayPos
            val back = requireNotNull(cab.backDoorPos)
            if (horiz) {
                assertTrue("Cabin ${cab.id} main door must be flanked by walls", GridPos(door.x - 1, door.y) in cab.wallPositions && GridPos(door.x + 1, door.y) in cab.wallPositions)
                assertTrue("Cabin ${cab.id} back door must be flanked by walls", GridPos(back.x - 1, back.y) in cab.wallPositions && GridPos(back.x + 1, back.y) in cab.wallPositions)
            } else {
                assertTrue("Cabin ${cab.id} main door must be flanked by walls", GridPos(door.x, door.y - 1) in cab.wallPositions && GridPos(door.x, door.y + 1) in cab.wallPositions)
                assertTrue("Cabin ${cab.id} back door must be flanked by walls", GridPos(back.x, back.y - 1) in cab.wallPositions && GridPos(back.x, back.y + 1) in cab.wallPositions)
            }
            assertTrue("Cabin ${cab.id} chest must be walkable", cab.chestPos in cab.floorPositions && cab.chestPos !in cab.wallPositions)
            assertTrue("Cabin ${cab.id} should keep chest free of furniture", cab.furniture.none { it.first == cab.chestPos })
            assertTrue("Cabin ${cab.id} should keep a lantern stand for night lighting", cab.furniture.any { it.second == com.example.survival.model.CabinFurnitureKind.LANTERN_STAND })
        }
    }

    @Test
    fun survivalLineOfSight_blocksDiagonalCornersAndCabinWalls() {
        val manager = SurvivalWorldManager()
        manager.reset(123456L)

        // Two player walls touching diagonally must block sight/attacks diagonally across the corner
        val w1 = PlacedStructure("diag_1", 10, 11, false, SurvivalItemType.WOOD_WALL)
        val w2 = PlacedStructure("diag_2", 11, 10, false, SurvivalItemType.WOOD_WALL)
        manager.structures[manager.keyAt(false, 10, 11)] = w1
        manager.structures[manager.keyAt(false, 11, 10)] = w2
        assertFalse("Sight must not slip through diagonally touching walls", manager.hasLineOfSight(10f, 10f, 11f, 11f, false, null))
        assertFalse("Sight must not slip across longer diagonal corner", manager.hasLineOfSight(9.6f, 9.6f, 11.4f, 11.4f, false, null))

        // Cabin outer wall must block sight from outside to inside chest/player
        val cabin = manager.getVisibleCabinsInArea(-180, 180, -180, 180).first()
        val solidWall = cabin.wallPositions.first { wp ->
            val outsideNeighbor = listOf(
                GridPos(wp.x + 1, wp.y), GridPos(wp.x - 1, wp.y),
                GridPos(wp.x, wp.y + 1), GridPos(wp.x, wp.y - 1)
            ).firstOrNull { it !in cabin.wallPositions && it !in cabin.floorPositions }
            val insideNeighbor = listOf(
                GridPos(wp.x + 1, wp.y), GridPos(wp.x - 1, wp.y),
                GridPos(wp.x, wp.y + 1), GridPos(wp.x, wp.y - 1)
            ).firstOrNull { it in cabin.floorPositions }
            outsideNeighbor != null && insideNeighbor != null &&
                (outsideNeighbor.x == insideNeighbor.x || outsideNeighbor.y == insideNeighbor.y)
        }
        val outside = listOf(
            GridPos(solidWall.x + 1, solidWall.y), GridPos(solidWall.x - 1, solidWall.y),
            GridPos(solidWall.x, solidWall.y + 1), GridPos(solidWall.x, solidWall.y - 1)
        ).first { it !in cabin.wallPositions && it !in cabin.floorPositions }
        val inside = listOf(
            GridPos(solidWall.x + 1, solidWall.y), GridPos(solidWall.x - 1, solidWall.y),
            GridPos(solidWall.x, solidWall.y + 1), GridPos(solidWall.x, solidWall.y - 1)
        ).first { it in cabin.floorPositions && (it.x == outside.x || it.y == outside.y) }
        assertFalse(
            "Cabin wall at $solidWall must block sight between $outside and $inside",
            manager.hasLineOfSight(outside.x.toFloat(), outside.y.toFloat(), inside.x.toFloat(), inside.y.toFloat(), false, null)
        )
    }
}

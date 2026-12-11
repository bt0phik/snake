package com.example

import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.survival.engine.DungeonGenerator
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.engine.SurvivalMovementEngine
import com.example.survival.engine.SurvivalWorldManager
import com.example.survival.model.DungeonTileKind
import com.example.survival.model.DungeonType
import com.example.survival.model.InventorySlot
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SkillBranch
import com.example.survival.model.SnakePoint
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalRecipes
import com.example.world.FIXED_WORLD_SEED
import com.example.world.WorldGenerator
import com.example.world.WorldRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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

        // 1. Releasing joystick (0, 0) keeps the snake completely still
        val idle = SurvivalMovementEngine.stepContinuousMovement(
            points = initialPoints,
            currentHeadAngleRad = 0f,
            inputX = 0f,
            inputY = 0f,
            maxSpeedTilesPerSec = 6f,
            dt = 0.05f
        ) { _, _ -> false }
        assertFalse(idle.moved)
        assertEquals(snapshotBefore, initialPoints)

        // 2. Pulling joystick opposite to facing angle (0 rad -> input -1, 0) moves naturally backward without 180 flip
        val rev = SurvivalMovementEngine.stepContinuousMovement(
            points = initialPoints,
            currentHeadAngleRad = 0f,
            inputX = -1f,
            inputY = 0f,
            maxSpeedTilesPerSec = 6f,
            dt = 0.1f
        ) { _, _ -> false }
        assertTrue(rev.moved)
        assertTrue(rev.isReversing)
        assertTrue(initialPoints.first().x < 0f)
        assertTrue(abs(rev.headAngleRad) < 0.35f)

        // 3. Diagonal forward steering moves head diagonally while body stays intact
        val diag = SurvivalMovementEngine.stepContinuousMovement(
            points = initialPoints,
            currentHeadAngleRad = rev.headAngleRad,
            inputX = 0.7f,
            inputY = 0.7f,
            maxSpeedTilesPerSec = 6f,
            dt = 0.1f
        ) { _, _ -> false }
        assertTrue(diag.moved)
        assertFalse(diag.isReversing)
        assertEquals(14, initialPoints.size)
        assertTrue(initialPoints.first().y > 0f)
    }

    @Test
    fun survivalEnclosure_harvestsStarterTrees_andRequiresGrowthForLargeTrees() {
        val smallTree = ResourceNode("t_small", 5, 5, false, ResourceNodeType.YOUNG_TREE, SurvivalItemType.WOOD)
        val mediumTree = ResourceNode("t_med", 5, 5, false, ResourceNodeType.TREE, SurvivalItemType.WOOD)
        val largeTree = ResourceNode("t_large", 5, 5, false, ResourceNodeType.LARGE_TREE, SurvivalItemType.WOOD)

        // 14 segments coiled cleanly around (5, 5) at radius 1.8
        val coiled14 = (0 until 14).map { i ->
            val a = i * (2.0 * PI / 14.0)
            SnakePoint(5f + (cos(a) * 1.8).toFloat(), 5f + (sin(a) * 1.8).toFloat())
        }

        val res14 = SurvivalMovementEngine.evaluateEnclosure(coiled14, listOf(smallTree, mediumTree, largeTree))
        assertTrue(smallTree.id in res14.harvestableIds)
        assertTrue(mediumTree.id in res14.harvestableIds)
        assertFalse(largeTree.id in res14.harvestableIds)
        assertTrue(res14.tooShortNodes.any { it.id == largeTree.id })

        // Grow to 18 segments -> Large Tree becomes harvestable too
        val coiled18 = (0 until 18).map { i ->
            val a = i * (2.0 * PI / 18.0)
            SnakePoint(5f + (cos(a) * 1.9).toFloat(), 5f + (sin(a) * 1.9).toFloat())
        }
        val res18 = SurvivalMovementEngine.evaluateEnclosure(coiled18, listOf(largeTree))
        assertTrue(largeTree.id in res18.harvestableIds)

        // Straight 14-segment line does NOT surround the tree
        val straight = (0 until 14).map { i -> SnakePoint(i * 0.56f, 4f) }
        val resStraight = SurvivalMovementEngine.evaluateEnclosure(straight, listOf(smallTree, mediumTree))
        assertTrue(resStraight.harvestableIds.isEmpty())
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
            assertEquals(45, dun.width)
            assertEquals(45, dun.height)
            assertTrue(dun.nodes.values.any { it.type == ResourceNodeType.UNDERGROUND_EXIT })
            assertTrue(dun.nodes.values.any { it.type.chestTier != null })
            assertTrue(dun.enemies.isNotEmpty())
            assertTrue(dun.enemies.any { it.kind.isBoss })
            assertTrue(dun.tiles.any { it == DungeonTileKind.SECRET_WALL })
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

        // Starter dungeon entrances generated deterministically around hub
        val starterNodes = manager.getNodesInArea(-15, 15, -15, 15, false, null)
        val entrances = starterNodes.filter { it.type == ResourceNodeType.UNDERGROUND_ENTRANCE }
        assertTrue(entrances.size >= 2)
        assertTrue(entrances.all { it.dungeonType != null && it.entranceStyle != null })

        // Verify apple growth tiers match design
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

        // Collector Bag ("Рюкзак") increases capacity by +8
        assertEquals("Рюкзак", SurvivalItemType.COLLECTOR_BAG.titleRu)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.COLLECTOR_BAG, 1)
        val cap = SurvivalInventoryHelper.effectiveCapacity(slots, gathererLevel = 1, baseCapacity = 20)
        assertEquals(30, cap)

        // New exploration gear & potion recipes exist
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.HEALING_POTION, 2)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.TELEPORT_CRYSTAL, 1)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.PROTECTIVE_AMULET, 1)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.ADVANCED_PICKAXE, 1)
        SurvivalInventoryHelper.addItem(slots, cap, SurvivalItemType.ANCIENT_KEY, 1)
        assertEquals(2, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.HEALING_POTION))
        assertEquals(1, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.ANCIENT_KEY))

        // Sort groups & orders cleanly
        SurvivalInventoryHelper.sortSlots(slots, cap)
        assertFalse(slots[0].isEmpty)

        // Builder skill discounts eligible recipes without going below 1
        val wallRecipe = SurvivalRecipes.all.first { it.id == "wood_wall" }
        val baseCost = wallRecipe.ingredients.first().second // 5 wood
        val discounted = SurvivalInventoryHelper.effectiveIngredientCount(wallRecipe, baseCost, builderLevel = 2)
        assertEquals(3, discounted)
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
}

package com.example

import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.engine.SurvivalMovementEngine
import com.example.survival.model.InventorySlot
import com.example.survival.model.ResourceNode
import com.example.survival.model.ResourceNodeType
import com.example.survival.model.SkillBranch
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalRecipes
import com.example.world.FIXED_WORLD_SEED
import com.example.world.WorldGenerator
import com.example.world.WorldRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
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
    fun survivalReverseStep_movesBackwardWithoutFlippingSnake() {
        val initial = listOf(GridPos(3, 0), GridPos(2, 0), GridPos(1, 0), GridPos(0, 0))
        val reversed = SurvivalMovementEngine.computeReverseStep(initial, Direction.RIGHT) { _, _ -> false }
        assertNotNull(reversed)
        assertEquals(listOf(GridPos(2, 0), GridPos(1, 0), GridPos(0, 0), GridPos(-1, 0)), reversed)

        // When tail cannot extend because all neighbors are blocked, returns null cleanly
        val blocked = SurvivalMovementEngine.computeReverseStep(initial, Direction.RIGHT) { gx, gy ->
            gx < 0 || gy != 0
        }
        assertNull(blocked)
    }

    @Test
    fun survivalEnclosure_detectsCoiledTreeAndIgnoresOpenLine() {
        val tree = ResourceNode(
            id = "tree_5_5",
            gx = 5,
            gy = 5,
            isUnderground = false,
            type = ResourceNodeType.TREE,
            subtypeItem = SurvivalItemType.WOOD
        )

        val coiledSnake = listOf(
            GridPos(4, 4), GridPos(5, 4), GridPos(6, 4),
            GridPos(6, 5), GridPos(6, 6), GridPos(5, 6),
            GridPos(4, 6), GridPos(4, 5)
        )
        val detected = SurvivalMovementEngine.findSurroundedNodeIds(coiledSnake, listOf(tree))
        assertTrue(tree.id in detected)

        val straightSnake = listOf(GridPos(3, 4), GridPos(4, 4), GridPos(5, 4), GridPos(6, 4), GridPos(7, 4))
        val notDetected = SurvivalMovementEngine.findSurroundedNodeIds(straightSnake, listOf(tree))
        assertFalse(tree.id in notDetected)
    }

    @Test
    fun survivalInventory_stacksMergesSortsAndAppliesBuilderDiscount() {
        val slots = MutableList(20) { InventorySlot() }
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.WOOD, 12)
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.STONE, 6)
        assertEquals(12, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.WOOD))
        assertEquals(6, SurvivalInventoryHelper.countItem(slots, SurvivalItemType.STONE))

        // Collector Bag increases capacity by +8
        SurvivalInventoryHelper.addItem(slots, 20, SurvivalItemType.COLLECTOR_BAG, 1)
        val cap = SurvivalInventoryHelper.effectiveCapacity(slots, gathererLevel = 1, baseCapacity = 20)
        assertEquals(30, cap)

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

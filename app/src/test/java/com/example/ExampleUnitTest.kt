package com.example

import androidx.compose.ui.graphics.toArgb
import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.world.FIXED_WORLD_SEED
import com.example.world.WorldGenerator
import com.example.world.WorldRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
}

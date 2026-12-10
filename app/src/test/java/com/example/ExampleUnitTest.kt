package com.example

import com.example.model.BiomeType
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.world.WorldGenerator
import com.example.world.WorldRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExampleUnitTest {
    @Test
    fun starterArea_isSafeGreenPlains() {
        val repo = WorldRepository(seed = 20261210L)
        for (y in -5..5) {
            for (x in -5..5) {
                val tile = repo.getTile(x, y)
                assertEquals(BiomeType.GREEN_PLAINS, tile.dominantBiome)
                assertEquals(ObstacleType.NONE, tile.obstacle)
            }
        }
    }

    @Test
    fun proceduralWorld_generatesAllSixBiomes() {
        val generator = WorldGenerator(seed = 20261210L)
        val seenBiomes = mutableSetOf<BiomeType>()
        for (y in -180..180 step 6) {
            for (x in -180..180 step 6) {
                val (biome, _, _) = generator.evaluateBiomeAndColors(x, y)
                seenBiomes.add(biome)
            }
        }
        assertEquals(BiomeType.entries.toSet(), seenBiomes)
    }

    @Test
    fun negativeCoordinatesAndApples_workCorrectly() {
        val repo = WorldRepository(seed = 12345L)
        val snakeBody = setOf<Long>()
        repo.ensureChunksAround(-40, -40, 2)
        repo.markExploredAround(-40, -40, 6)
        assertTrue(repo.isExplored(-40, -40))

        repo.maintainApplesAround(GridPos(-40, -40), snakeBody, Random(42))
        val apples = repo.getApplesSnapshot()
        assertTrue(apples.isNotEmpty())
        apples.forEach { apple ->
            assertFalse(repo.isObstacleAt(apple.pos.x, apple.pos.y))
        }
    }
}

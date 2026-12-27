package com.example.world

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.AppleType
import com.example.model.BiomeType
import com.example.model.DecorType
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.model.SecretItem
import com.example.model.SecretType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

const val CHUNK_SIZE = 16
const val FIXED_WORLD_SEED = 20261210L

data class TileData(
    val gx: Int,
    val gy: Int,
    val dominantBiome: BiomeType,
    val tileBiome: BiomeType,
    val lightArgb: Int,
    val darkArgb: Int,
    val obstacle: ObstacleType,
    val decor: DecorType,
    val decorVariant: Float
) {
    fun tileArgb(): Int = if (((gx + gy) and 1) == 0) lightArgb else darkArgb
}

class WorldChunk(
    val cx: Int,
    val cy: Int,
    val tiles: Array<TileData>,
    val secret: SecretItem?,
    val isRewardGrove: Boolean
) {
    fun tileAt(localX: Int, localY: Int): TileData = tiles[localY * CHUNK_SIZE + localX]
}

class WorldGenerator(
    private val seed: Long = FIXED_WORLD_SEED,
    private val worldGenVersion: Int = 1,
    private val smallBiomes: Boolean = false,
    private val noObstacles: Boolean = false
) {

    private companion object {
        const val REGION_SIZE = 76f
        const val TRANSITION_MARGIN = 14f
    }

    private val regionSize: Float = when {
        smallBiomes -> 14.5f
        worldGenVersion >= 2 -> 56f + WorldNoise.hashFloat01(11, 23, seed + 511L) * 38f
        else -> REGION_SIZE
    }

    private val transitionMargin: Float = when {
        smallBiomes -> 3.0f
        worldGenVersion >= 2 -> 10f + WorldNoise.hashFloat01(31, 47, seed + 619L) * 8f
        else -> TRANSITION_MARGIN
    }

    private val warpScale: Float = when {
        smallBiomes -> 0.048f
        worldGenVersion >= 2 -> 0.009f + WorldNoise.hashFloat01(59, 71, seed + 733L) * 0.008f
        else -> 0.012f
    }

    private val warpAmp: Float = when {
        smallBiomes -> 4.8f
        worldGenVersion >= 2 -> 15f + WorldNoise.hashFloat01(83, 97, seed + 857L) * 17f
        else -> 20f
    }

    private val ringRotIndex: Int = if (worldGenVersion >= 2) {
        ((WorldNoise.hash2D(13, 29, seed + 911L) and Long.MAX_VALUE) % 8L).toInt()
    } else {
        0
    }

    private val allBiomes = BiomeType.entries
    private val ringBiomes: List<BiomeType> = buildList {
        val nonStarter = allBiomes.filter { it != BiomeType.GREEN_PLAINS }.toMutableList()
        // Deterministic shuffle using seed so all biomes are reachable while ordered uniquely per seed
        for (i in nonStarter.lastIndex downTo 1) {
            val j = ((WorldNoise.hash2D(i, 77, seed + 1337L) and Long.MAX_VALUE) % (i + 1)).toInt()
            val tmp = nonStarter[i]
            nonStarter[i] = nonStarter[j]
            nonStarter[j] = tmp
        }
        addAll(nonStarter)
    }

    // Seed-specific biome frequency table (v2) so each world has distinct dominant biomes & layouts
    private val weightedBiomeBag: List<BiomeType> = if (worldGenVersion >= 2) {
        buildList {
            for (b in allBiomes) {
                val w = 1 + ((WorldNoise.hash2D(b.ordinal, 919, seed + 4243L) and Long.MAX_VALUE) % 3L).toInt()
                repeat(w) { add(b) }
            }
        }
    } else {
        allBiomes
    }

    private fun biomeForCell(cellX: Int, cellY: Int): BiomeType {
        if (cellX == 0 && cellY == 0) return BiomeType.GREEN_PLAINS
        val ring = max(abs(cellX), abs(cellY))
        if (ring == 1) {
            val ringIdx = (ringIndex1(cellX, cellY) + ringRotIndex) % 8
            return ringBiomes[ringIdx % ringBiomes.size]
        }
        if (ring == 2) {
            val ringIdx = ringIndex2(cellX, cellY)
            return if (ringIdx < 8) {
                ringBiomes[(8 + ringIdx) % ringBiomes.size]
            } else {
                val h = WorldNoise.hash2D(cellX, cellY, seed + 701L) and Long.MAX_VALUE
                weightedBiomeBag[(h % weightedBiomeBag.size).toInt()]
            }
        }
        val h = WorldNoise.hash2D(cellX, cellY, seed + 701L) and Long.MAX_VALUE
        return weightedBiomeBag[(h % weightedBiomeBag.size).toInt()]
    }

    private fun ringIndex1(cx: Int, cy: Int): Int = when {
        cx == 1 && cy == 0 -> 0
        cx == 1 && cy == 1 -> 1
        cx == 0 && cy == 1 -> 2
        cx == -1 && cy == 1 -> 3
        cx == -1 && cy == 0 -> 4
        cx == -1 && cy == -1 -> 5
        cx == 0 && cy == -1 -> 6
        else -> 7
    }

    private fun ringIndex2(cx: Int, cy: Int): Int {
        return when {
            cx == 2 && cy == 0 -> 0
            cx == 0 && cy == 2 -> 1
            cx == -2 && cy == 0 -> 2
            cx == 0 && cy == -2 -> 3
            cx == 2 && cy == 2 -> 4
            cx == -2 && cy == -2 -> 5
            cx == 2 && cy == -2 -> 6
            cx == -2 && cy == 2 -> 7
            else -> (abs(cx * 5 + cy * 3) % 8) + 8
        }
    }

    private fun sitePosition(cellX: Int, cellY: Int): Pair<Float, Float> {
        if (cellX == 0 && cellY == 0) return 0f to 0f
        val jitterFactor = if (worldGenVersion >= 2) 0.54f else 0.46f
        val jx = (WorldNoise.hashFloat01(cellX, cellY, seed + 311L) - 0.5f) * (regionSize * jitterFactor)
        val jy = (WorldNoise.hashFloat01(cellX, cellY, seed + 419L) - 0.5f) * (regionSize * jitterFactor)
        return (cellX * regionSize + jx) to (cellY * regionSize + jy)
    }

    data class BiomeEval(
        val dominantBiome: BiomeType,
        val tileBiome: BiomeType,
        val lightArgb: Int,
        val darkArgb: Int
    )

    fun evaluateBiomeAndColors(gx: Int, gy: Int): BiomeEval {
        // Low-frequency domain warp for natural winding borders
        val warpX = (WorldNoise.fbm(gx * warpScale, gy * warpScale, seed + 101L, 2) - 0.5f) * warpAmp
        val warpY = (WorldNoise.fbm(gx * warpScale, gy * warpScale, seed + 211L, 2) - 0.5f) * warpAmp
        val wx = gx + warpX
        val wy = gy + warpY

        val baseCx = (wx / regionSize).roundToInt()
        val baseCy = (wy / regionSize).roundToInt()

        var bestDist = Float.MAX_VALUE
        var secondDist = Float.MAX_VALUE
        var bestBiome = BiomeType.GREEN_PLAINS
        var secondBiome = BiomeType.GREEN_PLAINS

        for (dy in -1..1) {
            for (dx in -1..1) {
                val cx = baseCx + dx
                val cy = baseCy + dy
                val (sx, sy) = sitePosition(cx, cy)
                val dist = hypot(wx - sx, wy - sy)
                val b = biomeForCell(cx, cy)
                if (dist < bestDist) {
                    secondDist = bestDist
                    secondBiome = bestBiome
                    bestDist = dist
                    bestBiome = b
                } else if (dist < secondDist) {
                    secondDist = dist
                    secondBiome = b
                }
            }
        }

        val edgeMargin = secondDist - bestDist
        if (bestBiome == secondBiome || edgeMargin >= transitionMargin) {
            // Pure biome interior: 100% stable two-color checkerboard
            return BiomeEval(
                dominantBiome = bestBiome,
                tileBiome = bestBiome,
                lightArgb = bestBiome.lightTile.toArgb(),
                darkArgb = bestBiome.darkTile.toArgb()
            )
        }

        // Border transition zone: gradual scattered tiles + gentle seam softening
        val t = (edgeMargin / transitionMargin).coerceIn(0f, 1f)
        val smoothT = t * t * (3f - 2f * t)
        val keepProb = 0.5f + 0.5f * smoothT

        val patchNoise = WorldNoise.valueNoise(gx * 0.34f, gy * 0.34f, seed + 811L)
        val cellNoise = WorldNoise.hashFloat01(gx, gy, seed + 823L)
        val scatterRoll = patchNoise * 0.38f + cellNoise * 0.62f

        val tileBiome = if (scatterRoll <= keepProb) bestBiome else secondBiome

        return BiomeEval(
            dominantBiome = bestBiome,
            tileBiome = tileBiome,
            lightArgb = tileBiome.lightTile.toArgb(),
            darkArgb = tileBiome.darkTile.toArgb()
        )
    }

    fun generateChunk(cx: Int, cy: Int): WorldChunk {
        val baseX = cx * CHUNK_SIZE
        val baseY = cy * CHUNK_SIZE

        // Decide if this chunk hosts a unique biome rare find (scarce, never near spawn)
        var secretPos: GridPos? = null
        var secretTypeCandidate: SecretType? = null
        var isRewardGrove = false
        if (abs(cx) + abs(cy) >= 2) {
            val secretRoll = WorldNoise.hashFloat01(cx, cy, seed + 9001L)
            if (secretRoll < 0.038f) {
                val sx = baseX + 4 + (WorldNoise.hashFloat01(cx, cy, seed + 9011L) * 7f).toInt().coerceIn(0, 7)
                val sy = baseY + 4 + (WorldNoise.hashFloat01(cx, cy, seed + 9023L) * 7f).toInt().coerceIn(0, 7)
                secretPos = GridPos(sx, sy)
                isRewardGrove = WorldNoise.hashFloat01(cx, cy, seed + 9049L) < 0.45f
            }
        }

        val tiles = Array(CHUNK_SIZE * CHUNK_SIZE) { index ->
            val lx = index % CHUNK_SIZE
            val ly = index / CHUNK_SIZE
            val gx = baseX + lx
            val gy = baseY + ly

            val eval = evaluateBiomeAndColors(gx, gy)
            val distFromSpawn = hypot(gx.toFloat(), gy.toFloat())

            val dxSecret = if (secretPos != null) abs(gx - secretPos.x) else 999
            val dySecret = if (secretPos != null) abs(gy - secretPos.y) else 999
            val isSecretSpot = dxSecret == 0 && dySecret == 0
            val inSecretGrove = secretPos != null && dxSecret <= 2 && dySecret <= 2

            if (isSecretSpot) {
                secretTypeCandidate = secretForBiome(eval.dominantBiome)
            }

            val rObs = WorldNoise.hashFloat01(gx, gy, seed + 4001L)
            val rDecor = WorldNoise.hashFloat01(gx, gy, seed + 5003L)
            val rVar = WorldNoise.hashFloat01(gx, gy, seed + 6007L)

            val obstacle = when {
                noObstacles -> ObstacleType.NONE
                distFromSpawn < 7f || isSecretSpot -> ObstacleType.NONE
                inSecretGrove -> {
                    // Symmetrical miniature ruin pillars/structures on the 4 corners of the landmark clearing
                    if (dxSecret == 2 && dySecret == 2) {
                        groveCornerObstacle(eval.dominantBiome)
                    } else {
                        ObstacleType.NONE
                    }
                }
                // Keep alternating even lattice free of obstacles so paths never dead-end
                ((gx and 1) == 0 && (gy and 1) == 0) -> ObstacleType.NONE
                else -> generateObstacle(eval.tileBiome, rObs, rVar)
            }

            val decor = when {
                isSecretSpot -> DecorType.ANCIENT_TILE
                inSecretGrove && obstacle == ObstacleType.NONE && (dxSecret + dySecret) <= 2 -> DecorType.ANCIENT_TILE
                obstacle == ObstacleType.NONE -> generateDecor(eval.tileBiome, gx, gy, rDecor)
                else -> DecorType.NONE
            }

            TileData(
                gx = gx,
                gy = gy,
                dominantBiome = eval.dominantBiome,
                tileBiome = eval.tileBiome,
                lightArgb = eval.lightArgb,
                darkArgb = eval.darkArgb,
                obstacle = obstacle,
                decor = decor,
                decorVariant = rVar
            )
        }

        val secret = if (secretPos != null && secretTypeCandidate != null) {
            SecretItem(pos = secretPos, type = secretTypeCandidate, discovered = false)
        } else {
            null
        }

        return WorldChunk(
            cx = cx,
            cy = cy,
            tiles = tiles,
            secret = secret,
            isRewardGrove = isRewardGrove
        )
    }

    private fun groveCornerObstacle(biome: BiomeType): ObstacleType = when (biome) {
        BiomeType.GREEN_PLAINS -> ObstacleType.PLAIN_TREE
        BiomeType.DESERT -> ObstacleType.DESERT_ROCK
        BiomeType.ENCHANTED_FOREST -> ObstacleType.ENCHANTED_TREE
        BiomeType.ICE_LANDS -> ObstacleType.ICE_CRYSTAL
        BiomeType.FIRE_LANDS -> ObstacleType.VOLCANIC_ROCK
        BiomeType.SKY_ISLANDS -> ObstacleType.SKY_PILLAR
        BiomeType.MUSHROOM_WASTES -> ObstacleType.GIANT_MUSHROOM
        BiomeType.CRYSTAL_CAVES -> ObstacleType.HUGE_CRYSTAL
        BiomeType.AUTUMN_FOREST -> ObstacleType.AUTUMN_TREE
        BiomeType.TOXIC_SWAMPS -> ObstacleType.SWAMP_WILLOW
        BiomeType.LAVENDER_FIELDS -> ObstacleType.LAVENDER_CYPRESS
        BiomeType.DARK_WASTES -> ObstacleType.RUINED_STONE
        BiomeType.CHERRY_BLOSSOM -> ObstacleType.TORII_LANTERN
        BiomeType.CORAL_REEF -> ObstacleType.PEARL_SHELL
        BiomeType.HONEY_HIVE -> ObstacleType.HONEYCOMB_PILLAR
        BiomeType.BAMBOO_GROVE -> ObstacleType.BAMBOO_CLUSTER
        BiomeType.SULFUR_SPRINGS -> ObstacleType.SULFUR_VENT
    }

    fun pickObstacleForBiome(biome: BiomeType, rVar: Float = 0.5f): ObstacleType {
        return when (biome) {
            BiomeType.GREEN_PLAINS -> ObstacleType.PLAIN_TREE
            BiomeType.DESERT -> if (rVar < 0.60f) ObstacleType.CACTUS else ObstacleType.DESERT_ROCK
            BiomeType.ENCHANTED_FOREST -> ObstacleType.ENCHANTED_TREE
            BiomeType.ICE_LANDS -> ObstacleType.ICE_CRYSTAL
            BiomeType.FIRE_LANDS -> ObstacleType.VOLCANIC_ROCK
            BiomeType.SKY_ISLANDS -> ObstacleType.SKY_PILLAR
            BiomeType.MUSHROOM_WASTES -> ObstacleType.GIANT_MUSHROOM
            BiomeType.CRYSTAL_CAVES -> if (rVar < 0.66f) ObstacleType.HUGE_CRYSTAL else ObstacleType.CAVE_FORMATION
            BiomeType.AUTUMN_FOREST -> ObstacleType.AUTUMN_TREE
            BiomeType.TOXIC_SWAMPS -> ObstacleType.SWAMP_WILLOW
            BiomeType.LAVENDER_FIELDS -> ObstacleType.LAVENDER_CYPRESS
            BiomeType.DARK_WASTES -> if (rVar < 0.56f) ObstacleType.DEAD_TREE else ObstacleType.RUINED_STONE
            BiomeType.CHERRY_BLOSSOM -> if (rVar < 0.72f) ObstacleType.SAKURA_TREE else ObstacleType.TORII_LANTERN
            BiomeType.CORAL_REEF -> if (rVar < 0.68f) ObstacleType.CORAL_BRANCH else ObstacleType.PEARL_SHELL
            BiomeType.HONEY_HIVE -> if (rVar < 0.65f) ObstacleType.HONEYCOMB_PILLAR else ObstacleType.AMBER_TREE
            BiomeType.BAMBOO_GROVE -> if (rVar < 0.72f) ObstacleType.BAMBOO_CLUSTER else ObstacleType.STONE_LANTERN
            BiomeType.SULFUR_SPRINGS -> if (rVar < 0.62f) ObstacleType.SULFUR_VENT else ObstacleType.GEYSER_POOL
        }
    }

    private fun generateObstacle(biome: BiomeType, rObs: Float, rVar: Float): ObstacleType {
        // Balanced ~3.2%-4.5% obstacle density for clean open-world exploration
        return when (biome) {
            BiomeType.GREEN_PLAINS -> if (rObs < 0.030f) ObstacleType.PLAIN_TREE else ObstacleType.NONE
            BiomeType.DESERT -> when {
                rObs < 0.022f -> ObstacleType.CACTUS
                rObs < 0.036f -> ObstacleType.DESERT_ROCK
                else -> ObstacleType.NONE
            }
            BiomeType.ENCHANTED_FOREST -> if (rObs < 0.040f) ObstacleType.ENCHANTED_TREE else ObstacleType.NONE
            BiomeType.ICE_LANDS -> if (rObs < 0.036f) ObstacleType.ICE_CRYSTAL else ObstacleType.NONE
            BiomeType.FIRE_LANDS -> if (rObs < 0.038f) ObstacleType.VOLCANIC_ROCK else ObstacleType.NONE
            BiomeType.SKY_ISLANDS -> if (rObs < 0.028f && rVar > 0.25f) ObstacleType.SKY_PILLAR else ObstacleType.NONE
            BiomeType.MUSHROOM_WASTES -> if (rObs < 0.042f) ObstacleType.GIANT_MUSHROOM else ObstacleType.NONE
            BiomeType.CRYSTAL_CAVES -> when {
                rObs < 0.028f -> ObstacleType.HUGE_CRYSTAL
                rObs < 0.042f -> ObstacleType.CAVE_FORMATION
                else -> ObstacleType.NONE
            }
            BiomeType.AUTUMN_FOREST -> if (rObs < 0.038f) ObstacleType.AUTUMN_TREE else ObstacleType.NONE
            BiomeType.TOXIC_SWAMPS -> if (rObs < 0.034f) ObstacleType.SWAMP_WILLOW else ObstacleType.NONE
            BiomeType.LAVENDER_FIELDS -> if (rObs < 0.024f) ObstacleType.LAVENDER_CYPRESS else ObstacleType.NONE
            BiomeType.DARK_WASTES -> when {
                rObs < 0.024f -> ObstacleType.DEAD_TREE
                rObs < 0.042f -> ObstacleType.RUINED_STONE
                else -> ObstacleType.NONE
            }
            BiomeType.CHERRY_BLOSSOM -> when {
                rObs < 0.028f -> ObstacleType.SAKURA_TREE
                rObs < 0.038f -> ObstacleType.TORII_LANTERN
                else -> ObstacleType.NONE
            }
            BiomeType.CORAL_REEF -> when {
                rObs < 0.028f -> ObstacleType.CORAL_BRANCH
                rObs < 0.040f -> ObstacleType.PEARL_SHELL
                else -> ObstacleType.NONE
            }
            BiomeType.HONEY_HIVE -> when {
                rObs < 0.026f -> ObstacleType.HONEYCOMB_PILLAR
                rObs < 0.038f -> ObstacleType.AMBER_TREE
                else -> ObstacleType.NONE
            }
            BiomeType.BAMBOO_GROVE -> when {
                rObs < 0.029f -> ObstacleType.BAMBOO_CLUSTER
                rObs < 0.039f -> ObstacleType.STONE_LANTERN
                else -> ObstacleType.NONE
            }
            BiomeType.SULFUR_SPRINGS -> when {
                rObs < 0.025f -> ObstacleType.SULFUR_VENT
                rObs < 0.037f -> ObstacleType.GEYSER_POOL
                else -> ObstacleType.NONE
            }
        }
    }

    private fun generateDecor(biome: BiomeType, gx: Int, gy: Int, rDecor: Float): DecorType {
        val patchNoise = WorldNoise.valueNoise(gx * 0.22f, gy * 0.22f, seed + 7777L)
        return when (biome) {
            BiomeType.GREEN_PLAINS -> when {
                rDecor < 0.055f -> DecorType.FLOWER
                rDecor < 0.14f -> DecorType.GRASS_TUFT
                else -> DecorType.NONE
            }
            BiomeType.DESERT -> when {
                patchNoise > 0.65f -> DecorType.SAND_PATCH
                else -> DecorType.NONE
            }
            BiomeType.ENCHANTED_FOREST -> when {
                rDecor < 0.11f -> DecorType.GLOW_PLANT
                else -> DecorType.NONE
            }
            BiomeType.ICE_LANDS -> when {
                patchNoise > 0.72f -> DecorType.ICE_LAKE
                patchNoise > 0.56f -> DecorType.SNOW_PATCH
                else -> DecorType.NONE
            }
            BiomeType.FIRE_LANDS -> when {
                patchNoise > 0.63f -> DecorType.EMBER_PATCH
                else -> DecorType.NONE
            }
            BiomeType.SKY_ISLANDS -> when {
                patchNoise > 0.57f -> DecorType.CLOUD_PATCH
                else -> DecorType.NONE
            }
            BiomeType.MUSHROOM_WASTES -> when {
                rDecor < 0.12f -> DecorType.GLOW_MUSHROOM
                else -> DecorType.NONE
            }
            BiomeType.CRYSTAL_CAVES -> when {
                rDecor < 0.11f -> DecorType.GLOW_MINERAL
                else -> DecorType.NONE
            }
            BiomeType.AUTUMN_FOREST -> when {
                rDecor < 0.045f -> DecorType.SMALL_MUSHROOM
                rDecor < 0.16f -> DecorType.FALLEN_LEAVES
                else -> DecorType.NONE
            }
            BiomeType.TOXIC_SWAMPS -> when {
                patchNoise > 0.63f -> DecorType.SWAMP_PUDDLE
                rDecor < 0.115f -> DecorType.TOXIC_GLOW_PLANT
                else -> DecorType.NONE
            }
            BiomeType.LAVENDER_FIELDS -> when {
                patchNoise > 0.58f -> DecorType.LAVENDER_PATCH
                rDecor < 0.12f -> DecorType.LAVENDER_FLOWER
                else -> DecorType.NONE
            }
            BiomeType.DARK_WASTES -> when {
                rDecor < 0.055f -> DecorType.DARK_GLOW_PLANT
                else -> DecorType.NONE
            }
            BiomeType.CHERRY_BLOSSOM -> when {
                patchNoise > 0.72f -> DecorType.KOI_POND
                rDecor < 0.15f -> DecorType.SAKURA_PETALS
                else -> DecorType.NONE
            }
            BiomeType.CORAL_REEF -> when {
                patchNoise > 0.67f -> DecorType.BUBBLE_VENT
                rDecor < 0.10f -> DecorType.SEA_ANEMONE
                else -> DecorType.NONE
            }
            BiomeType.HONEY_HIVE -> when {
                patchNoise > 0.68f -> DecorType.HONEY_PUDDLE
                rDecor < 0.13f -> DecorType.HEX_TILE
                else -> DecorType.NONE
            }
            BiomeType.BAMBOO_GROVE -> when {
                rDecor < 0.08f -> DecorType.BAMBOO_SHOOTS
                rDecor < 0.16f -> DecorType.JADE_LEAVES
                else -> DecorType.NONE
            }
            BiomeType.SULFUR_SPRINGS -> when {
                patchNoise > 0.66f -> DecorType.MINERAL_POOL
                rDecor < 0.095f -> DecorType.STEAM_VENT
                else -> DecorType.NONE
            }
        }
    }

    private fun secretForBiome(biome: BiomeType): SecretType = when (biome) {
        BiomeType.GREEN_PLAINS -> SecretType.ANCIENT_OBELISK
        BiomeType.DESERT -> SecretType.OASIS_SPRING
        BiomeType.ENCHANTED_FOREST -> SecretType.GLOWING_LOTUS
        BiomeType.ICE_LANDS -> SecretType.CRYSTAL_HEART
        BiomeType.FIRE_LANDS -> SecretType.RUNE_ALTAR
        BiomeType.SKY_ISLANDS -> SecretType.SKY_BEACON
        BiomeType.MUSHROOM_WASTES -> SecretType.SPORE_SHRINE
        BiomeType.CRYSTAL_CAVES -> SecretType.PRISM_GEODE
        BiomeType.AUTUMN_FOREST -> SecretType.AMBER_ARCH
        BiomeType.TOXIC_SWAMPS -> SecretType.SUNKEN_TOTEM
        BiomeType.LAVENDER_FIELDS -> SecretType.LAVENDER_GAZEBO
        BiomeType.DARK_WASTES -> SecretType.VOID_MONOLITH
        BiomeType.CHERRY_BLOSSOM -> SecretType.SAKURA_SHRINE
        BiomeType.CORAL_REEF -> SecretType.SUNKEN_PEARL
        BiomeType.HONEY_HIVE -> SecretType.ROYAL_NECTAR
        BiomeType.BAMBOO_GROVE -> SecretType.JADE_SHRINE
        BiomeType.SULFUR_SPRINGS -> SecretType.THERMAL_OBELISK
    }

    fun pickAppleTypeForBiome(biome: BiomeType, roll: Float): AppleType {
        return when (biome) {
            BiomeType.GREEN_PLAINS -> when {
                roll < 0.82f -> AppleType.RED
                roll < 0.86f -> AppleType.GOLDEN // 4% (rare)
                roll < 0.93f -> AppleType.PURPLE
                roll < 0.992f -> AppleType.BLUE
                else -> AppleType.RAINBOW
            }
            BiomeType.DESERT -> when {
                roll < 0.70f -> AppleType.RED
                roll < 0.80f -> AppleType.GOLDEN // 10%
                roll < 0.91f -> AppleType.FIRE
                roll < 0.992f -> AppleType.BLUE
                else -> AppleType.RAINBOW
            }
            BiomeType.ENCHANTED_FOREST -> when {
                roll < 0.43f -> AppleType.RED
                roll < 0.84f -> AppleType.PURPLE
                roll < 0.952f -> AppleType.MUSHROOM
                roll < 0.992f -> AppleType.GOLDEN // 4%
                else -> AppleType.RAINBOW
            }
            BiomeType.ICE_LANDS -> AppleType.BLUE
            BiomeType.FIRE_LANDS -> when {
                roll < 0.92f -> AppleType.FIRE
                else -> AppleType.GOLDEN // 8%
            }
            BiomeType.SKY_ISLANDS -> when {
                roll < 0.68f -> AppleType.RED
                roll < 0.79f -> AppleType.GOLDEN // 11%
                roll < 0.988f -> AppleType.PEARL
                else -> AppleType.RAINBOW
            }
            BiomeType.MUSHROOM_WASTES -> when {
                roll < 0.38f -> AppleType.RED
                roll < 0.81f -> AppleType.MUSHROOM
                roll < 0.952f -> AppleType.PURPLE
                roll < 0.992f -> AppleType.GOLDEN // 4%
                else -> AppleType.RAINBOW
            }
            BiomeType.CRYSTAL_CAVES -> AppleType.CRYSTAL
            BiomeType.AUTUMN_FOREST -> when {
                roll < 0.69f -> AppleType.RED
                roll < 0.79f -> AppleType.GOLDEN // 10%
                roll < 0.91f -> AppleType.MUSHROOM
                roll < 0.992f -> AppleType.PURPLE
                else -> AppleType.RAINBOW
            }
            BiomeType.TOXIC_SWAMPS -> AppleType.SWAMP
            BiomeType.LAVENDER_FIELDS -> when {
                roll < 0.51f -> AppleType.RED
                roll < 0.80f -> AppleType.PURPLE
                roll < 0.85f -> AppleType.GOLDEN // 5%
                roll < 0.992f -> AppleType.MUSHROOM
                else -> AppleType.RAINBOW
            }
            BiomeType.DARK_WASTES -> AppleType.VOID
            BiomeType.CHERRY_BLOSSOM -> when {
                roll < 0.43f -> AppleType.RED
                roll < 0.86f -> AppleType.SAKURA
                roll < 0.90f -> AppleType.GOLDEN // 4%
                roll < 0.992f -> AppleType.PURPLE
                else -> AppleType.RAINBOW
            }
            BiomeType.CORAL_REEF -> when {
                roll < 0.32f -> AppleType.RED
                roll < 0.74f -> AppleType.PEARL
                roll < 0.88f -> AppleType.BLUE
                roll < 0.992f -> AppleType.CRYSTAL
                else -> AppleType.RAINBOW
            }
            BiomeType.HONEY_HIVE -> when {
                roll < 0.45f -> AppleType.RED
                roll < 0.87f -> AppleType.HONEY
                roll < 0.92f -> AppleType.GOLDEN // 5%
                roll < 0.992f -> AppleType.FIRE
                else -> AppleType.RAINBOW
            }
            BiomeType.BAMBOO_GROVE -> when {
                roll < 0.56f -> AppleType.RED
                roll < 0.64f -> AppleType.GOLDEN // 8%
                roll < 0.82f -> AppleType.BLUE
                roll < 0.992f -> AppleType.PURPLE
                else -> AppleType.RAINBOW
            }
            BiomeType.SULFUR_SPRINGS -> when {
                roll < 0.59f -> AppleType.FIRE
                roll < 0.68f -> AppleType.GOLDEN // 9%
                roll < 0.86f -> AppleType.CRYSTAL
                roll < 0.992f -> AppleType.PEARL
                else -> AppleType.RAINBOW
            }
        }
    }

    private fun lerpColor(a: Color, b: Color, t: Float): Color {
        val c = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * c,
            green = a.green + (b.green - a.green) * c,
            blue = a.blue + (b.blue - a.blue) * c,
            alpha = 1f
        )
    }
}

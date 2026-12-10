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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

const val CHUNK_SIZE = 16

data class TileData(
    val gx: Int,
    val gy: Int,
    val dominantBiome: BiomeType,
    val blendedLightArgb: Int,
    val blendedDarkArgb: Int,
    val obstacle: ObstacleType,
    val decor: DecorType,
    val decorVariant: Float
) {
    fun tileArgb(): Int = if (((gx + gy) and 1) == 0) blendedLightArgb else blendedDarkArgb
}

class WorldChunk(
    val cx: Int,
    val cy: Int,
    val tiles: Array<TileData>,
    val secret: SecretItem?
) {
    fun tileAt(localX: Int, localY: Int): TileData = tiles[localY * CHUNK_SIZE + localX]
}

class WorldGenerator(private val seed: Long = 20261210L) {

    private val biomes = BiomeType.entries

    fun evaluateBiomeAndColors(gx: Int, gy: Int): Triple<BiomeType, Int, Int> {
        val dist = hypot(gx.toFloat(), gy.toFloat())

        // Domain warping for organic curvy biome borders
        val warpX = (WorldNoise.fbm(gx * 0.028f, gy * 0.028f, seed + 101L, 2) - 0.5f) * 20f
        val warpY = (WorldNoise.fbm(gx * 0.028f, gy * 0.028f, seed + 211L, 2) - 0.5f) * 20f
        val wx = gx + warpX
        val wy = gy + warpY

        val rawTemp = WorldNoise.fbm(wx * 0.021f, wy * 0.021f, seed + 307L, 3)
        val rawAura = WorldNoise.fbm(wx * 0.021f + 47.3f, wy * 0.021f - 29.1f, seed + 503L, 3)

        val temp = ((rawTemp - 0.5f) * 1.55f + 0.5f + 0.22f * sin(wx * 0.027f)).coerceIn(0f, 1f)
        val aura = ((rawAura - 0.5f) * 1.55f + 0.5f + 0.22f * cos(wy * 0.027f)).coerceIn(0f, 1f)

        val weights = FloatArray(biomes.size)
        var weightSum = 0f
        val sharpness = 14.5f

        for (i in biomes.indices) {
            val b = biomes[i]
            val dt = temp - b.climateTemp
            val da = aura - b.climateAura
            var w = exp(-(dt * dt + da * da) * sharpness)

            // Starter meadow guarantee around (0,0) with smooth transition from r=8..17
            if (b == BiomeType.GREEN_PLAINS && dist < 17f) {
                val t = ((17f - dist) / 9f).coerceIn(0f, 1f)
                val smoothStarter = t * t * (3f - 2f * t)
                w += smoothStarter * 12f
            }
            weights[i] = w
            weightSum += w
        }

        var maxWeight = -1f
        var dominant = BiomeType.GREEN_PLAINS
        var lr = 0f
        var lg = 0f
        var lb = 0f
        var dr = 0f
        var dg = 0f
        var db = 0f

        for (i in biomes.indices) {
            val nw = weights[i] / weightSum
            val b = biomes[i]
            if (nw > maxWeight) {
                maxWeight = nw
                dominant = b
            }
            lr += b.lightTile.red * nw
            lg += b.lightTile.green * nw
            lb += b.lightTile.blue * nw

            dr += b.darkTile.red * nw
            dg += b.darkTile.green * nw
            db += b.darkTile.blue * nw
        }

        val lightArgb = Color(lr.coerceIn(0f, 1f), lg.coerceIn(0f, 1f), lb.coerceIn(0f, 1f), 1f).toArgb()
        val darkArgb = Color(dr.coerceIn(0f, 1f), dg.coerceIn(0f, 1f), db.coerceIn(0f, 1f), 1f).toArgb()
        return Triple(dominant, lightArgb, darkArgb)
    }

    fun generateChunk(cx: Int, cy: Int): WorldChunk {
        val baseX = cx * CHUNK_SIZE
        val baseY = cy * CHUNK_SIZE

        // Decide if this chunk hosts a world secret (never in starter chunk 0,0)
        var secretPos: GridPos? = null
        var secretTypeCandidate: SecretType? = null
        if (cx != 0 || cy != 0) {
            val secretRoll = WorldNoise.hashFloat01(cx, cy, seed + 9001L)
            if (secretRoll < 0.22f) {
                val sx = baseX + 4 + (WorldNoise.hashFloat01(cx, cy, seed + 9011L) * 8f).toInt().coerceIn(0, 7)
                val sy = baseY + 4 + (WorldNoise.hashFloat01(cx, cy, seed + 9023L) * 8f).toInt().coerceIn(0, 7)
                secretPos = GridPos(sx, sy)
            }
        }

        val tiles = Array(CHUNK_SIZE * CHUNK_SIZE) { index ->
            val lx = index % CHUNK_SIZE
            val ly = index / CHUNK_SIZE
            val gx = baseX + lx
            val gy = baseY + ly

            val (biome, lightArgb, darkArgb) = evaluateBiomeAndColors(gx, gy)
            val distFromSpawn = hypot(gx.toFloat(), gy.toFloat())
            val isSecretSpot = secretPos?.let { it.x == gx && it.y == gy } == true

            if (isSecretSpot) {
                secretTypeCandidate = secretForBiome(biome)
            }

            val rObs = WorldNoise.hashFloat01(gx, gy, seed + 4001L)
            val rDecor = WorldNoise.hashFloat01(gx, gy, seed + 5003L)
            val rVar = WorldNoise.hashFloat01(gx, gy, seed + 6007L)

            // Keep 3-tile spacing grid softly clean & spawn area obstacle-free
            val obstacle = if (distFromSpawn < 6.5f || isSecretSpot || ((gx and 1) == 0 && (gy and 1) == 0)) {
                ObstacleType.NONE
            } else {
                generateObstacle(biome, rObs, rVar)
            }

            val decor = if (obstacle == ObstacleType.NONE && !isSecretSpot) {
                generateDecor(biome, gx, gy, rDecor)
            } else {
                DecorType.NONE
            }

            TileData(
                gx = gx,
                gy = gy,
                dominantBiome = biome,
                blendedLightArgb = lightArgb,
                blendedDarkArgb = darkArgb,
                obstacle = obstacle,
                decor = decor,
                decorVariant = rVar
            )
        }

        val secret = if (secretPos != null && secretTypeCandidate != null) {
            SecretItem(pos = secretPos, type = secretTypeCandidate!!, discovered = false)
        } else {
            null
        }

        return WorldChunk(cx = cx, cy = cy, tiles = tiles, secret = secret)
    }

    private fun generateObstacle(biome: BiomeType, rObs: Float, rVar: Float): ObstacleType {
        // Keep obstacle density around ~3-4.5% so open world exploration feels fluid and fair
        return when (biome) {
            BiomeType.GREEN_PLAINS -> if (rObs < 0.032f) ObstacleType.PLAIN_TREE else ObstacleType.NONE
            BiomeType.DESERT -> when {
                rObs < 0.022f -> ObstacleType.CACTUS
                rObs < 0.036f -> ObstacleType.DESERT_ROCK
                else -> ObstacleType.NONE
            }
            BiomeType.ENCHANTED_FOREST -> if (rObs < 0.042f) ObstacleType.ENCHANTED_TREE else ObstacleType.NONE
            BiomeType.ICE_LANDS -> if (rObs < 0.038f) ObstacleType.ICE_CRYSTAL else ObstacleType.NONE
            BiomeType.FIRE_LANDS -> if (rObs < 0.040f) ObstacleType.VOLCANIC_ROCK else ObstacleType.NONE
            BiomeType.SKY_ISLANDS -> if (rObs < 0.028f && rVar > 0.3f) ObstacleType.SKY_PILLAR else ObstacleType.NONE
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
                patchNoise > 0.66f -> DecorType.SAND_PATCH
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
                patchNoise > 0.64f -> DecorType.EMBER_PATCH
                else -> DecorType.NONE
            }
            BiomeType.SKY_ISLANDS -> when {
                patchNoise > 0.58f -> DecorType.CLOUD_PATCH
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
    }

    fun pickAppleTypeForBiome(biome: BiomeType, roll: Float): AppleType {
        return when (biome) {
            BiomeType.GREEN_PLAINS -> when {
                roll < 0.72f -> AppleType.RED
                roll < 0.84f -> AppleType.GOLDEN
                roll < 0.91f -> AppleType.PURPLE
                roll < 0.97f -> AppleType.BLUE
                else -> AppleType.RAINBOW
            }
            BiomeType.DESERT -> when {
                roll < 0.45f -> AppleType.RED
                roll < 0.80f -> AppleType.GOLDEN
                roll < 0.88f -> AppleType.PURPLE
                roll < 0.95f -> AppleType.BLUE
                else -> AppleType.RAINBOW
            }
            BiomeType.ENCHANTED_FOREST -> when {
                roll < 0.40f -> AppleType.RED
                roll < 0.77f -> AppleType.PURPLE
                roll < 0.87f -> AppleType.GOLDEN
                roll < 0.94f -> AppleType.BLUE
                else -> AppleType.RAINBOW
            }
            BiomeType.ICE_LANDS -> when {
                roll < 0.42f -> AppleType.RED
                roll < 0.78f -> AppleType.BLUE
                roll < 0.88f -> AppleType.GOLDEN
                roll < 0.94f -> AppleType.PURPLE
                else -> AppleType.RAINBOW
            }
            BiomeType.FIRE_LANDS -> when {
                roll < 0.34f -> AppleType.RED
                roll < 0.66f -> AppleType.GOLDEN
                roll < 0.86f -> AppleType.PURPLE
                roll < 0.92f -> AppleType.BLUE
                else -> AppleType.RAINBOW
            }
            BiomeType.SKY_ISLANDS -> when {
                roll < 0.22f -> AppleType.RED
                roll < 0.48f -> AppleType.GOLDEN
                roll < 0.68f -> AppleType.BLUE
                roll < 0.84f -> AppleType.PURPLE
                else -> AppleType.RAINBOW
            }
        }
    }
}

package com.example.model

import androidx.compose.ui.graphics.Color

enum class ScreenRoute {
    MAIN_MENU,
    GAME,
    SURVIVAL,
    MULTIPLAYER,
    SKINS,
    CODEX,
    SETTINGS
}

enum class GameStatus {
    IDLE,
    PLAYING,
    PAUSED,
    CRASHING,
    GAME_OVER
}

enum class SpeedEffectType {
    NONE,
    SPEED_BOOST,
    SLOW_DOWN
}

data class ActiveEffects(
    val speedEffect: SpeedEffectType = SpeedEffectType.NONE,
    val speedRemainingSec: Float = 0f,
    val rainbowRemainingSec: Float = 0f
)

data class SwallowedFoodPulse(
    val eatenAtTime: Float,
    val durationSec: Float,
    val foodColor: Color
)

data class BarrierDestroyedShard(
    val gx: Int,
    val gy: Int,
    val colorArgb: Long
)

data class BarrierExplosionEvent(
    val id: Long,
    val centerGx: Int,
    val centerGy: Int,
    val ageSec: Float = 0f,
    val maxAgeSec: Float = 0.55f,
    val destroyedShards: List<BarrierDestroyedShard> = emptyList()
)

data class WorldBannerEvent(
    val id: Long,
    val title: String,
    val subtitle: String,
    val accentHex: Long
)

data class RunSummary(
    val score: Int = 0,
    val length: Int = 4,
    val applesCollected: Int = 0,
    val newRecord: Boolean = false,
    val crashReasonRu: String = "",
    val biomesVisitedCount: Int = 1,
    val secretsFoundInRun: Int = 0
)

data class AudioSettings(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.75f,
    val showTouchDpad: Boolean = true,
    val controlMode: String = "swipe",
    val graphicsQuality: String = "high",
    val language: String = "ru",
    val showHudHints: Boolean = true
)

data class PlayerProgress(
    val highScore: Int = 0,
    val totalApplesCollected: Int = 0,
    val bestLength: Int = 4,
    val totalRuns: Int = 0,
    val selectedSkinId: String = SnakeSkin.MINT.id,
    val selectedSkinStyle: String = SnakeRenderStyle.SEGMENTED.id,
    val unlockedBiomes: Set<String> = setOf(BiomeType.GREEN_PLAINS.id),
    val appleCollectionCounts: Map<String, Int> = emptyMap(),
    val discoveredSecrets: Set<String> = emptySet(),
    val completedQuests: Set<String> = emptySet(),
    val unlockedSpecialSkins: Set<String> = emptySet()
) {
    fun isSkinUnlocked(skin: SnakeSkin): Boolean = when (skin) {
        SnakeSkin.CLASSIC_BLUE,
        SnakeSkin.MINT,
        SnakeSkin.CRIMSON_POP,
        SnakeSkin.SUNNY_ORANGE,
        SnakeSkin.ROYAL_VIOLET,
        SnakeSkin.TURQUOISE_SKY,
        SnakeSkin.PINK_CANDY,
        SnakeSkin.GOLD_BRIGHT,
        SnakeSkin.RAINBOW_FLOW -> true
        SnakeSkin.AMBER_DUNE -> totalApplesCollected >= 10
        SnakeSkin.AMETHYST -> BiomeType.ENCHANTED_FOREST.id in unlockedBiomes
        SnakeSkin.GLACIER -> BiomeType.ICE_LANDS.id in unlockedBiomes
        SnakeSkin.EMBER -> BiomeType.FIRE_LANDS.id in unlockedBiomes
        SnakeSkin.CELESTIAL -> BiomeType.SKY_ISLANDS.id in unlockedBiomes
        SnakeSkin.SPORE_CAP -> BiomeType.MUSHROOM_WASTES.id in unlockedBiomes
        SnakeSkin.CRYSTAL_SHARD -> BiomeType.CRYSTAL_CAVES.id in unlockedBiomes
        SnakeSkin.AUTUMN_LEAF -> BiomeType.AUTUMN_FOREST.id in unlockedBiomes
        SnakeSkin.TOXIC_NEON -> BiomeType.TOXIC_SWAMPS.id in unlockedBiomes
        SnakeSkin.LAVENDER_MIST -> BiomeType.LAVENDER_FIELDS.id in unlockedBiomes
        SnakeSkin.OBSIDIAN_STAR -> BiomeType.DARK_WASTES.id in unlockedBiomes
        SnakeSkin.SAKURA_SILK -> BiomeType.CHERRY_BLOSSOM.id in unlockedBiomes
        SnakeSkin.CORAL_WAVE -> BiomeType.CORAL_REEF.id in unlockedBiomes
        SnakeSkin.GOLDEN_NECTAR -> BiomeType.HONEY_HIVE.id in unlockedBiomes
        SnakeSkin.PRISM -> (appleCollectionCounts[AppleType.RAINBOW.id] ?: 0) >= 1 || bestLength >= 25
        SnakeSkin.GOLEM_FORGE,
        SnakeSkin.SHROOM_MYCELIUM,
        SnakeSkin.CRYSTAL_WYRM,
        SnakeSkin.RUNIC_SENTINEL,
        SnakeSkin.INFERNO_WYVERN,
        SnakeSkin.ARCHITECT_GOLD,
        SnakeSkin.PUZZLE_MASTER -> skin.id in unlockedSpecialSkins
    }
}

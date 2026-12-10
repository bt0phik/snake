package com.example.survival.model

import androidx.compose.ui.graphics.Color
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.GridPos

enum class ResourceNodeType(
    val titleRu: String,
    val requiresLoop: Boolean,
    val blocksMovement: Boolean,
    val primaryColor: Color,
    val accentColor: Color,
    val harvestDurationSec: Float = 0.85f
) {
    TREE("Дерево", requiresLoop = true, blocksMovement = true, Color(0xFF4E945F), Color(0xFF8B6B52), 0.75f),
    CACTUS_TREE("Кактус", requiresLoop = true, blocksMovement = true, Color(0xFF4CA862), Color(0xFF83D496), 0.75f),
    MAGIC_TREE("Магическое дерево", requiresLoop = true, blocksMovement = true, Color(0xFF8E5CD9), Color(0xFFD5B0FF), 0.9f),
    MUSHROOM_TREE("Гигантский гриб", requiresLoop = true, blocksMovement = true, Color(0xFFDF68AB), Color(0xFFFFD1EE), 0.8f),
    ROCK("Камень", requiresLoop = true, blocksMovement = true, Color(0xFF7D8794), Color(0xFFB5BFC9), 0.85f),
    IRON_VEIN("Железная руда", requiresLoop = true, blocksMovement = true, Color(0xFF8A6756), Color(0xFFE0B499), 0.95f),
    COAL_VEIN("Угольная жила", requiresLoop = true, blocksMovement = true, Color(0xFF2D3138), Color(0xFF6B7382), 0.8f),
    CRYSTAL_CLUSTER("Кристалл", requiresLoop = true, blocksMovement = true, Color(0xFF39E6DC), Color(0xFFC2FFF9), 0.95f),
    OBSIDIAN_NODE("Залежи обсидиана", requiresLoop = true, blocksMovement = true, Color(0xFF362742), Color(0xFFFF7A3B), 1.0f),
    STUMP("Пень", requiresLoop = false, blocksMovement = false, Color(0xFF9C724D), Color(0xFFC99B70)),
    MUSHROOM_PICK("Гриб", requiresLoop = false, blocksMovement = false, Color(0xFFD96A43), Color(0xFFF5E6D3)),
    GLOW_MUSHROOM_PICK("Светящийся гриб", requiresLoop = false, blocksMovement = false, Color(0xFFE378DD), Color(0xFFFFD6FC)),
    BERRY_BUSH("Ягодный куст", requiresLoop = false, blocksMovement = false, Color(0xFF4B995E), Color(0xFFE84F74)),
    FLOWER_PATCH("Цветы", requiresLoop = false, blocksMovement = false, Color(0xFFFF96BF), Color(0xFFFFF0A1)),
    CARROT_PATCH("Дикая морковь", requiresLoop = false, blocksMovement = false, Color(0xFFF58831), Color(0xFF66BA7E)),
    SAND_MOUND("Песчаная насыпь", requiresLoop = false, blocksMovement = false, Color(0xFFF0C96E), Color(0xFFFFF0B8)),
    ICE_SHARD("Ледяной осколок", requiresLoop = false, blocksMovement = false, Color(0xFF7ED8FA), Color(0xFFFFFFFF)),
    RARE_HERB("Особое растение", requiresLoop = false, blocksMovement = false, Color(0xFF9DE344), Color(0xFFE3FFB5)),
    APPLE_DROP("Дикое яблоко", requiresLoop = false, blocksMovement = false, Color(0xFFEB5E5E), Color(0xFFFF9E9E)),
    UNDERGROUND_ENTRANCE("Вход в пещеру", requiresLoop = false, blocksMovement = false, Color(0xFF262A36), Color(0xFF45E0D5)),
    UNDERGROUND_EXIT("Лестница наверх", requiresLoop = false, blocksMovement = false, Color(0xFFB38252), Color(0xFFFFE58F)),
    CHEST_LOOT("Древний сундук", requiresLoop = false, blocksMovement = false, Color(0xFF9C6938), Color(0xFFFFD54F)),
    METEORITE("Метеорит", requiresLoop = true, blocksMovement = true, Color(0xFF4B475C), Color(0xFFFF8C42), 1.0f),
    PLANTED_CROP("Росток", requiresLoop = false, blocksMovement = false, Color(0xFF63BA68), Color(0xFFA8EBA6))
}

data class ResourceNode(
    val id: String,
    val gx: Int,
    val gy: Int,
    val isUnderground: Boolean,
    val type: ResourceNodeType,
    val subtypeItem: SurvivalItemType? = null,
    val harvestProgress: Float = 0f,
    val regrowthRemainingSec: Float = 0f,
    val looted: Boolean = false
)

data class PlacedStructure(
    val id: String,
    val gx: Int,
    val gy: Int,
    val isUnderground: Boolean,
    val type: SurvivalItemType,
    val rotation: Int = 0
)

enum class CreatureKind(
    val titleRu: String,
    val bodyColor: Color,
    val accentColor: Color,
    val tameFood: SurvivalItemType,
    val produceItem: SurvivalItemType
) {
    RABBIT("Кролик", Color(0xFFF5EFE6), Color(0xFFFFB5C2), SurvivalItemType.CARROT, SurvivalItemType.ANIMAL_WOOL),
    BUTTERFLY("Бабочка", Color(0xFFFFD166), Color(0xFFFF7AA8), SurvivalItemType.FLOWER_DYE, SurvivalItemType.FLOWER_DYE),
    BIRD("Птичка", Color(0xFF5DC4F5), Color(0xFFFFFFFF), SurvivalItemType.BERRY, SurvivalItemType.BERRY_SEEDS),
    LIZARD("Ящерица", Color(0xFFE09F42), Color(0xFFF7D46B), SurvivalItemType.BERRY, SurvivalItemType.SOLAR_CRYSTAL),
    FIREFLY("Светлячок", Color(0xFFD596FF), Color(0xFFFFF3A1), SurvivalItemType.MAGIC_FRUIT, SurvivalItemType.MAGIC_ESSENCE),
    PENGUIN("Пингвин", Color(0xFF2B3442), Color(0xFFFFFFFF), SurvivalItemType.BLUEBERRY, SurvivalItemType.ICE),
    SNOW_FOX("Снежный лис", Color(0xFFE8F6FC), Color(0xFF9CD8F5), SurvivalItemType.FOREST_FRUIT, SurvivalItemType.FROST_CRYSTAL),
    SHROOM_SPRITE("Грибничок", Color(0xFFF288C4), Color(0xFFFFFFFF), SurvivalItemType.MUSHROOM, SurvivalItemType.GLOW_SPORE),
    SQUIRREL("Белка", Color(0xFFD47438), Color(0xFFF5C99B), SurvivalItemType.FOREST_FRUIT, SurvivalItemType.BERRY_SEEDS),
    FROG("Лягушка", Color(0xFF7FD944), Color(0xFFC8FF8C), SurvivalItemType.MUSHROOM, SurvivalItemType.GLOW_SPORE),
    CRYSTAL_CRITTER("Кристаллик", Color(0xFF39E6DC), Color(0xFFE3FFFC), SurvivalItemType.GLOW_MUSHROOM, SurvivalItemType.CRYSTAL)
}

data class WorldCreature(
    val id: String,
    val kind: CreatureKind,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val restTimer: Float = 0f,
    val tamed: Boolean = false,
    val hasProduce: Boolean = false,
    val produceTimer: Float = 25f,
    val isUnderground: Boolean = false
)

data class MerchantOffer(
    val id: String,
    val costCoins: Int,
    val rewardItem: SurvivalItemType,
    val rewardCount: Int,
    val sellSourceItem: SurvivalItemType? = null,
    val sellSourceCount: Int = 1,
    val sellCoinsReward: Int = 0
)

data class MerchantNpc(
    val id: String,
    val gx: Int,
    val gy: Int,
    val nameRu: String,
    val biome: BiomeType,
    val offers: List<MerchantOffer>
)

enum class DayPhase(val titleRu: String, val darknessAlpha: Float, val tintColor: Color) {
    MORNING("Утро", 0.08f, Color(0xFFFFDFB0)),
    DAY("День", 0.0f, Color.Transparent),
    EVENING("Вечер", 0.24f, Color(0xFFEB7D5C)),
    NIGHT("Ночь", 0.46f, Color(0xFF0E162B))
}

enum class WeatherType(val titleRu: String) {
    CLEAR("Ясно"),
    LIGHT_WIND("Лёгкий ветер"),
    RAIN("Дождь"),
    STORM("Гроза"),
    SNOW("Снег"),
    FOG("Туман"),
    SANDSTORM("Песчаная буря"),
    MAGIC_RAIN("Магический дождь")
}

enum class SkillBranch(
    val id: String,
    val titleRu: String,
    val summaryRu: String,
    val color: Color
) {
    EXPLORER("explorer", "Исследователь", "Дальше обзор карты и выше шанс редких находок", Color(0xFF39B8A8)),
    GATHERER("gatherer", "Собиратель", "Быстрее добыча, больше ресурсов и вместительнее сумка", Color(0xFF66BA6E)),
    BUILDER("builder", "Строитель", "Дешевле постройки и бонус опыта за строительство", Color(0xFFE09132)),
    MAGE("mage", "Маг", "Сильнее эффекты кристаллов, больше редкой магии", Color(0xFFA66BFF))
}

data class SurvivalQuest(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val target: Int,
    val progress: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val completed: Boolean
)

data class SurvivalBuffState(
    val hasteRemainingSec: Float = 0f,
    val speedRemainingSec: Float = 0f,
    val coldShieldRemainingSec: Float = 0f
)

enum class SurvivalPanel {
    NONE,
    INVENTORY,
    CRAFTING,
    SKILLS_QUESTS,
    MERCHANT
}

data class SurvivalHudNotice(
    val id: Long,
    val title: String,
    val subtitle: String,
    val accentHex: Long
)

data class SurvivalMinimapPoint(
    val dx: Int,
    val dy: Int,
    val colorArgb: Int,
    val kind: Int // 0 = terrain, 1 = structure, 2 = cave/chest/merchant, 3 = pet
)

data class SurvivalRenderState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val hideHud: Boolean = false,
    val snakeSegments: List<GridPos> = listOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0)),
    val prevSnakeSegments: List<GridPos> = listOf(GridPos(0, 0), GridPos(-1, 0), GridPos(-2, 0), GridPos(-3, 0)),
    val direction: Direction = Direction.RIGHT,
    val moveProgress: Float = 1f,
    val isStopped: Boolean = false,
    val isReversing: Boolean = false,
    val isCreepSlow: Boolean = false,
    val cameraX: Float = 0f,
    val cameraY: Float = 0f,
    val elapsedTime: Float = 0f,
    val isUnderground: Boolean = false,
    val currentBiome: BiomeType = BiomeType.GREEN_PLAINS,
    val dayPhase: DayPhase = DayPhase.MORNING,
    val weather: WeatherType = WeatherType.CLEAR,
    val weatherBonusLabel: String? = null,
    val hunger: Float = 100f,
    val energy: Float = 100f,
    val coins: Int = 15,
    val level: Int = 1,
    val xp: Int = 0,
    val xpForNextLevel: Int = 100,
    val skillPoints: Int = 0,
    val skillLevels: Map<SkillBranch, Int> = emptyMap(),
    val buffs: SurvivalBuffState = SurvivalBuffState(),
    val inventory: List<InventorySlot> = emptyList(),
    val inventoryCapacity: Int = 20,
    val baseStorage: List<InventorySlot> = emptyList(),
    val baseStorageCapacity: Int = 24,
    val structures: List<PlacedStructure> = emptyList(),
    val visibleNodes: List<ResourceNode> = emptyList(),
    val creatures: List<WorldCreature> = emptyList(),
    val merchants: List<MerchantNpc> = emptyList(),
    val unlockedRecipes: Set<String> = emptySet(),
    val unlockedBiomes: Set<String> = setOf(BiomeType.GREEN_PLAINS.id),
    val quests: List<SurvivalQuest> = emptyList(),
    val buildModeItem: SurvivalItemType? = null,
    val buildRotation: Int = 0,
    val buildPreviewPos: GridPos = GridPos(1, 0),
    val buildPreviewValid: Boolean = false,
    val openPanel: SurvivalPanel = SurvivalPanel.NONE,
    val nearWorkbench: Boolean = false,
    val nearCampfire: Boolean = false,
    val nearChest: Boolean = false,
    val nearBed: Boolean = false,
    val nearMerchant: MerchantNpc? = null,
    val contextActionLabel: String? = null,
    val activeNotice: SurvivalHudNotice? = null,
    val compassBearing: Pair<Float, Float>? = null,
    val minimapPoints: List<SurvivalMinimapPoint> = emptyList()
)

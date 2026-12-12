package com.example.survival.model

import androidx.compose.ui.graphics.Color
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.GridPos
import com.example.model.SwallowedFoodPulse

data class SnakePoint(
    val x: Float,
    val y: Float
)

enum class DungeonType(
    val id: String,
    val titleRu: String,
    val floorLight: Color,
    val floorDark: Color,
    val wallColor: Color,
    val accentColor: Color
) {
    ABANDONED_MINE(
        "abandoned_mine",
        "Заброшенная шахта",
        Color(0xFF3E3A36),
        Color(0xFF332F2C),
        Color(0xFF1F1D1B),
        Color(0xFFE0A958)
    ),
    MUSHROOM_DUNGEON(
        "mushroom_dungeon",
        "Грибное подземелье",
        Color(0xFF3E294A),
        Color(0xFF33203E),
        Color(0xFF1E1226),
        Color(0xFFF279C8)
    ),
    CRYSTAL_LABYRINTH(
        "crystal_labyrinth",
        "Кристальный лабиринт",
        Color(0xFF214254),
        Color(0xFF1A3544),
        Color(0xFF0F222E),
        Color(0xFF4BE6DC)
    ),
    ANCIENT_RUINS(
        "ancient_ruins",
        "Древние руины",
        Color(0xFF3A414D),
        Color(0xFF2F3540),
        Color(0xFF1B1F27),
        Color(0xFFF0C654)
    ),
    FIRE_CATACOMBS(
        "fire_catacombs",
        "Огненные катакомбы",
        Color(0xFF3E2522),
        Color(0xFF321D1B),
        Color(0xFF1C1010),
        Color(0xFFFF6D3B)
    );

    companion object {
        fun fromId(id: String): DungeonType = entries.firstOrNull { it.id == id } ?: ABANDONED_MINE
    }
}

enum class DungeonEntranceStyle(
    val titleRu: String,
    val primaryColor: Color,
    val accentColor: Color,
    val requiresKey: Boolean = false
) {
    STONE_RUINS("Каменные руины", Color(0xFF6B7380), Color(0xFFF0C654)),
    ABANDONED_MINE_SHAFT("Заброшенная шахта", Color(0xFF7D5836), Color(0xFFFFD166)),
    ANCIENT_DOOR("Древняя дверь", Color(0xFF4A5363), Color(0xFFFFD54F), requiresKey = true),
    CAVE_PASSAGE("Пещерный проход", Color(0xFF2B313D), Color(0xFF45E0D5)),
    MAGIC_PORTAL("Магический портал", Color(0xFF7F4CE0), Color(0xFFD6B8FF)),
    HOLLOW_TREE("Дупло огромного дерева", Color(0xFF6E4E34), Color(0xFF66BA7E))
}

enum class ChestTier(
    val titleRu: String,
    val primaryColor: Color,
    val accentColor: Color
) {
    WOODEN("Деревянный сундук", Color(0xFF9C6938), Color(0xFFE0B46B)),
    IRON("Железный сундук", Color(0xFF67788C), Color(0xFFDCE6F0)),
    GOLDEN("Золотой сундук", Color(0xFFD49A1C), Color(0xFFFFF0A1)),
    MAGIC("Магический сундук", Color(0xFF8C4DE0), Color(0xFFEBD4FF)),
    ANCIENT("Древний сундук", Color(0xFF3D4756), Color(0xFF4BE6DC))
}

enum class ResourceNodeType(
    val titleRu: String,
    val requiresLoop: Boolean,
    val blocksMovement: Boolean,
    val primaryColor: Color,
    val accentColor: Color,
    val harvestDurationSec: Float = 0.75f,
    val requiredSnakeLength: Int = 4,
    val chestTier: ChestTier? = null
) {
    YOUNG_TREE("Молодое дерево", requiresLoop = true, blocksMovement = true, Color(0xFF6BC47D), Color(0xFF9C724D), 0.55f, requiredSnakeLength = 6),
    TREE("Обычное дерево", requiresLoop = true, blocksMovement = true, Color(0xFF4E945F), Color(0xFF8B6B52), 0.75f, requiredSnakeLength = 10),
    LARGE_TREE("Крупное дерево", requiresLoop = true, blocksMovement = true, Color(0xFF2E7346), Color(0xFF6E4B32), 1.05f, requiredSnakeLength = 18),
    CACTUS_TREE("Кактус", requiresLoop = true, blocksMovement = true, Color(0xFF4CA862), Color(0xFF83D496), 0.70f, requiredSnakeLength = 8),
    MAGIC_TREE("Магическое дерево", requiresLoop = true, blocksMovement = true, Color(0xFF8E5CD9), Color(0xFFD5B0FF), 0.90f, requiredSnakeLength = 12),
    MUSHROOM_TREE("Гигантский гриб", requiresLoop = true, blocksMovement = true, Color(0xFFDF68AB), Color(0xFFFFD1EE), 0.75f, requiredSnakeLength = 10),
    ROCK("Камень", requiresLoop = true, blocksMovement = true, Color(0xFF7D8794), Color(0xFFB5BFC9), 0.75f, requiredSnakeLength = 8),
    IRON_VEIN("Железная руда", requiresLoop = true, blocksMovement = true, Color(0xFF8A6756), Color(0xFFE0B499), 0.85f, requiredSnakeLength = 10),
    COAL_VEIN("Угольная жила", requiresLoop = true, blocksMovement = true, Color(0xFF2D3138), Color(0xFF6B7382), 0.70f, requiredSnakeLength = 8),
    CRYSTAL_CLUSTER("Кристалл", requiresLoop = true, blocksMovement = true, Color(0xFF39E6DC), Color(0xFFC2FFF9), 0.85f, requiredSnakeLength = 10),
    OBSIDIAN_NODE("Залежи обсидиана", requiresLoop = true, blocksMovement = true, Color(0xFF362742), Color(0xFFFF7A3B), 0.95f, requiredSnakeLength = 14),
    STUMP("Пень", requiresLoop = false, blocksMovement = false, Color(0xFF9C724D), Color(0xFFC99B70)),
    MUSHROOM_PICK("Гриб", requiresLoop = false, blocksMovement = false, Color(0xFFD96A43), Color(0xFFF5E6D3)),
    GLOW_MUSHROOM_PICK("Светящийся гриб", requiresLoop = false, blocksMovement = false, Color(0xFFE378DD), Color(0xFFFFD6FC)),
    BERRY_BUSH("Ягодный куст", requiresLoop = false, blocksMovement = false, Color(0xFF4B995E), Color(0xFFE84F74)),
    FLOWER_PATCH("Цветы", requiresLoop = false, blocksMovement = false, Color(0xFFFF96BF), Color(0xFFFFF0A1)),
    CARROT_PATCH("Дикая морковь", requiresLoop = false, blocksMovement = false, Color(0xFFF58831), Color(0xFF66BA7E)),
    SAND_MOUND("Песчаная насыпь", requiresLoop = false, blocksMovement = false, Color(0xFFF0C96E), Color(0xFFFFF0B8)),
    ICE_SHARD("Ледяной осколок", requiresLoop = false, blocksMovement = false, Color(0xFF7ED8FA), Color(0xFFFFFFFF)),
    RARE_HERB("Особое растение", requiresLoop = false, blocksMovement = false, Color(0xFF9DE344), Color(0xFFE3FFB5)),
    APPLE_DROP("Яблоко", requiresLoop = false, blocksMovement = false, Color(0xFFEB5E5E), Color(0xFFFF9E9E)),
    UNDERGROUND_ENTRANCE("Вход в пещеру", requiresLoop = false, blocksMovement = false, Color(0xFF262A36), Color(0xFF45E0D5)),
    UNDERGROUND_EXIT("Выход на поверхность", requiresLoop = false, blocksMovement = false, Color(0xFFB38252), Color(0xFFFFE58F)),
    CHEST_LOOT("Древний сундук", requiresLoop = false, blocksMovement = false, Color(0xFF9C6938), Color(0xFFFFD54F), chestTier = ChestTier.ANCIENT),
    CHEST_WOODEN("Деревянный сундук", requiresLoop = false, blocksMovement = false, ChestTier.WOODEN.primaryColor, ChestTier.WOODEN.accentColor, chestTier = ChestTier.WOODEN),
    CHEST_IRON("Железный сундук", requiresLoop = false, blocksMovement = false, ChestTier.IRON.primaryColor, ChestTier.IRON.accentColor, chestTier = ChestTier.IRON),
    CHEST_GOLDEN("Золотой сундук", requiresLoop = false, blocksMovement = false, ChestTier.GOLDEN.primaryColor, ChestTier.GOLDEN.accentColor, chestTier = ChestTier.GOLDEN),
    CHEST_MAGIC("Магический сундук", requiresLoop = false, blocksMovement = false, ChestTier.MAGIC.primaryColor, ChestTier.MAGIC.accentColor, chestTier = ChestTier.MAGIC),
    CHEST_ANCIENT("Древний сундук", requiresLoop = false, blocksMovement = false, ChestTier.ANCIENT.primaryColor, ChestTier.ANCIENT.accentColor, chestTier = ChestTier.ANCIENT),
    MINECART_PROP("Старая вагонетка", requiresLoop = false, blocksMovement = true, Color(0xFF565F6B), Color(0xFFE0A958)),
    METEORITE("Метеорит", requiresLoop = true, blocksMovement = true, Color(0xFF4B475C), Color(0xFFFF8C42), 0.95f, requiredSnakeLength = 12),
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
    val wrapPreviewRatio: Float = 0f,
    val regrowthRemainingSec: Float = 0f,
    val looted: Boolean = false,
    val dungeonType: DungeonType? = null,
    val entranceStyle: DungeonEntranceStyle? = null
)

enum class WorldDifficulty(
    val id: String,
    val titleRu: String,
    val enemyDamageMult: Float,
    val enemyHpMult: Float,
    val lootMult: Float
) {
    EASY("easy", "Лёгкая", 0.72f, 0.80f, 1.15f),
    NORMAL("normal", "Обычная", 1.0f, 1.0f, 1.0f),
    HARD("hard", "Сложная", 1.38f, 1.35f, 1.25f);

    companion object {
        fun fromId(id: String): WorldDifficulty = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class DungeonPuzzleKind {
    MINE_RAILS_LEVERS,
    MUSHROOM_SEQUENCE,
    CRYSTAL_BEAMS,
    RUINS_RUNES,
    FIRE_VALVES
}

enum class SurfaceStructureType(val titleRu: String) {
    CAMP("Лагерь путников"),
    RUINED_HOUSE("Разрушенный дом"),
    WATCHTOWER("Сторожевая башня"),
    SHRINE("Древнее святилище"),
    MINER_POST("Шахтёрский пост"),
    HIDEOUT("Забытый схрон")
}

data class DungeonPuzzleElement(
    val id: String,
    val gx: Int,
    val gy: Int,
    val kind: String, // "lever", "rail_switch", "mushroom_node", "mirror", "rune_plate", "valve", "emitter", "receiver", "lock_gate", "bridge"
    val label: String = "",
    val state: Int = 0, // 0..3 rotation / 0..1 active / 0..2 color state
    val maxStates: Int = 2,
    val orderIndex: Int = -1
)

data class DungeonClueNote(
    val id: String,
    val gx: Int,
    val gy: Int,
    val titleRu: String,
    val textRu: String
)

data class WorldDropItem(
    val id: String,
    val x: Float,
    val y: Float,
    val isUnderground: Boolean,
    val dungeonId: String? = null,
    val item: SurvivalItemType,
    val count: Int,
    val spawnTime: Float = 0f
)

data class LoopEffectEvent(
    val id: Long,
    val points: List<SnakePoint>,
    val accentHex: Long,
    val remainingSec: Float = 0.65f,
    val maxSec: Float = 0.65f
)

data class BossAttackTelegraph(
    val id: String,
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorArgb: Long,
    val remainingSec: Float,
    val totalSec: Float,
    val damage: Float,
    val isMagic: Boolean = true
)

data class MapSnapshotTile(
    val gx: Int,
    val gy: Int,
    val colorArgb: Int,
    val kind: Int // 0 = biome, 1 = structure, 2 = dungeon, 3 = chest/loot, 4 = npc
)

data class PlacedStructure(
    val id: String,
    val gx: Int,
    val gy: Int,
    val isUnderground: Boolean,
    val type: SurvivalItemType,
    val rotation: Int = 0
)

enum class EnemyKind(
    val titleRu: String,
    val maxHp: Float,
    val damage: Float,
    val moveSpeed: Float,
    val primaryColor: Color,
    val accentColor: Color,
    val isBoss: Boolean = false,
    val defense: Float = 2f,
    val physicalResist: Float = 0.10f,
    val magicResist: Float = 0.10f
) {
    STONE_BEETLE("Каменный жук", 68f, 11f, 1.50f, Color(0xFF636B78), Color(0xFFE0B46B), defense = 5f, physicalResist = 0.30f, magicResist = 0.05f),
    GLOW_SHROOM_FIEND("Грибное существо", 76f, 12f, 1.45f, Color(0xFFD95BB0), Color(0xFFFFD6F4), defense = 3f, physicalResist = 0.10f, magicResist = 0.25f),
    UNDERGROUND_SLIME("Подземный слизень", 56f, 9f, 1.90f, Color(0xFF52D17A), Color(0xFFC2FFD6), defense = 2f, physicalResist = 0.20f, magicResist = 0.05f),
    CRYSTAL_GUARD("Кристальный страж", 94f, 14f, 2.05f, Color(0xFF39C9D6), Color(0xFFE0FFFF), defense = 4f, physicalResist = 0.15f, magicResist = 0.42f),
    ANCIENT_GUARDIAN("Древний страж", 108f, 15f, 1.70f, Color(0xFF4A5363), Color(0xFFF5C84C), defense = 6f, physicalResist = 0.25f, magicResist = 0.25f),
    MAGMA_ELEMENTAL("Магмовый элементаль", 112f, 16f, 1.80f, Color(0xFFE04826), Color(0xFFFFD15C), defense = 5f, physicalResist = 0.20f, magicResist = 0.35f),

    // Mini-bosses
    MINIBOSS_OVERSEER("Бригадир шахты", 165f, 16f, 1.55f, Color(0xFF7D5836), Color(0xFFD4A039), isBoss = false, defense = 6f, physicalResist = 0.25f, magicResist = 0.10f),
    MINIBOSS_SPORE_MATRIARCH("Грибная матка", 180f, 17f, 1.60f, Color(0xFFB83E88), Color(0xFFFFB5E2), isBoss = false, defense = 5f, physicalResist = 0.15f, magicResist = 0.30f),
    MINIBOSS_PRISM_GOLEM("Призма-страж", 195f, 18f, 1.75f, Color(0xFF289CB0), Color(0xFFBAF9F5), isBoss = false, defense = 6f, physicalResist = 0.20f, magicResist = 0.35f),
    MINIBOSS_RUIN_KNIGHT("Рунный рыцарь", 210f, 19f, 1.65f, Color(0xFF434E61), Color(0xFFFFD54F), isBoss = false, defense = 7f, physicalResist = 0.25f, magicResist = 0.25f),
    MINIBOSS_MAGMA_DRAKE("Огненный ящер", 220f, 20f, 1.85f, Color(0xFFC9341E), Color(0xFFFFB240), isBoss = false, defense = 6f, physicalResist = 0.22f, magicResist = 0.35f),

    // Main Dungeon Bosses
    BOSS_STONE_GOLEM("БОСС: Каменный голем", 280f, 19f, 1.38f, Color(0xFF5A6270), Color(0xFFFF9B42), isBoss = true, defense = 8f, physicalResist = 0.35f, magicResist = 0.12f),
    BOSS_MUSHROOM_WARDEN("БОСС: Грибной страж", 310f, 20f, 1.52f, Color(0xFFC94494), Color(0xFFFFE0F4), isBoss = true, defense = 6f, physicalResist = 0.18f, magicResist = 0.32f),
    BOSS_CRYSTAL_DRAGON("БОСС: Кристальный дракон", 340f, 22f, 1.95f, Color(0xFF2FB8D6), Color(0xFFBFFBFF), isBoss = true, defense = 7f, physicalResist = 0.20f, magicResist = 0.45f),
    BOSS_ANCIENT_KEEPER("БОСС: Древний хранитель", 370f, 24f, 1.72f, Color(0xFF343C4A), Color(0xFFFFD54F), isBoss = true, defense = 9f, physicalResist = 0.28f, magicResist = 0.28f),
    BOSS_INFERNO_TITAN("БОСС: Титан Инферно", 410f, 26f, 1.65f, Color(0xFFD6321E), Color(0xFFFFCF54), isBoss = true, defense = 9f, physicalResist = 0.30f, magicResist = 0.40f)
}

data class DungeonEnemy(
    val id: String,
    val kind: EnemyKind,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val hp: Float = kind.maxHp,
    val maxHp: Float = kind.maxHp,
    val actionTimer: Float = 2f,
    val pulseAlpha: Float = 0f,
    val hitCooldownSec: Float = 0f,
    val hurtFlashSec: Float = 0f,
    val knockbackVx: Float = 0f,
    val knockbackVy: Float = 0f,
    val lastDamageText: String? = null,
    val phase: Int = 1,
    val specialCooldown: Float = 3.5f,
    val arenaCenterX: Float = x,
    val arenaCenterY: Float = y,
    val isMiniBoss: Boolean = kind.name.startsWith("MINIBOSS_")
)

enum class DungeonTileKind {
    VOID,
    WALL,
    FLOOR,
    SECRET_WALL,
    HEATED_FLOOR,
    RUNE_FLOOR,
    RAIL_FLOOR,
    PUZZLE_GATE,
    TEMP_BRIDGE
}

data class DungeonInstance(
    val id: String,
    val seed: Long,
    val type: DungeonType,
    val width: Int,
    val height: Int,
    val spawnGx: Int,
    val spawnGy: Int,
    val returnSurfaceGx: Int,
    val returnSurfaceGy: Int,
    val tiles: Array<DungeonTileKind>,
    val nodes: MutableMap<String, ResourceNode>,
    val enemies: MutableList<DungeonEnemy>,
    val openedSecretTiles: MutableSet<Int> = mutableSetOf(),
    var bossDefeated: Boolean = false,
    val puzzleKind: DungeonPuzzleKind = DungeonPuzzleKind.MINE_RAILS_LEVERS,
    val puzzleElements: MutableList<DungeonPuzzleElement> = mutableListOf(),
    val clueNotes: List<DungeonClueNote> = emptyList(),
    var puzzleSolved: Boolean = false,
    val bossArenaMinGx: Int = 0,
    val bossArenaMaxGx: Int = 0,
    val bossArenaMinGy: Int = 0,
    val bossArenaMaxGy: Int = 0,
    val variantIndex: Int = 0
) {
    fun isInsideBossArena(gx: Int, gy: Int): Boolean {
        if (bossArenaMaxGx <= bossArenaMinGx) return false
        return gx in bossArenaMinGx..bossArenaMaxGx && gy in bossArenaMinGy..bossArenaMaxGy
    }
}

data class ChestLootReveal(
    val id: Long,
    val tier: ChestTier,
    val coinsGained: Int,
    val itemsGained: List<Pair<SurvivalItemType, Int>>,
    val unlockedRecipeTitle: String? = null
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
    EXPLORER("explorer", "Исследователь", "Больше обзор карты, +4 к макс. длине змейки за уровень и редкие находки", Color(0xFF39B8A8)),
    GATHERER("gatherer", "Собиратель", "Быстрее добыча, больше ресурсов, +4 к макс. длине и +2 слота сумки", Color(0xFF66BA6E)),
    BUILDER("builder", "Строитель", "Дешевле постройки, +10 к макс. здоровью и бонус опыта за стройку", Color(0xFFE09132)),
    MAGE("mage", "Маг", "Сильнее кристаллы, выше урон по врагам и больше редкой магии", Color(0xFFA66BFF))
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
    EQUIPMENT,
    CRAFTING,
    SKILLS_QUESTS,
    MERCHANT,
    TRADE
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
    val kind: Int // 0 = terrain, 1 = structure, 2 = dungeon/chest/merchant, 3 = pet/enemy, 4 = remote player
)

enum class MultiplayerRole {
    SOLO,
    HOST,
    CLIENT
}

data class RemotePlayerState(
    val playerId: String,
    val name: String,
    val colorArgb: Int,
    val snakePoints: List<SnakePoint> = emptyList(),
    val headAngleRad: Float = 0f,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val level: Int = 1,
    val isUnderground: Boolean = false,
    val dungeonId: String? = null,
    val armorTier: ArmorMaterialTier? = null
)

data class TradeOfferEntry(
    val item: SurvivalItemType,
    val count: Int
)

data class TradeSessionState(
    val sessionId: String,
    val partnerId: String,
    val partnerName: String,
    val myOffer: List<TradeOfferEntry> = emptyList(),
    val myCoins: Int = 0,
    val myConfirmed: Boolean = false,
    val partnerOffer: List<TradeOfferEntry> = emptyList(),
    val partnerCoins: Int = 0,
    val partnerConfirmed: Boolean = false
)

data class IncomingTradeInvite(
    val sessionId: String,
    val fromPlayerId: String,
    val fromPlayerName: String
)

data class SurvivalRenderState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val hideHud: Boolean = false,
    val snakePoints: List<SnakePoint> = emptyList(),
    val snakeSegments: List<GridPos> = emptyList(),
    val headAngleRad: Float = 0f,
    val direction: Direction = Direction.RIGHT,
    val snakeLength: Int = 14,
    val maxSnakeLength: Int = 24,
    val growthAnimTimer: Float = 0f,
    val swallowedPulses: List<SwallowedFoodPulse> = emptyList(),
    val isReversing: Boolean = false,
    val isMoving: Boolean = false,
    val touchTargetWorld: SnakePoint? = null,
    val cameraX: Float = 0f,
    val cameraY: Float = 0f,
    val elapsedTime: Float = 0f,
    val isUnderground: Boolean = false,
    val currentDungeonType: DungeonType? = null,
    val dungeonWidth: Int = 0,
    val dungeonHeight: Int = 0,
    val dungeonTiles: List<DungeonTileKind> = emptyList(),
    val currentBiome: BiomeType = BiomeType.GREEN_PLAINS,
    val dayPhase: DayPhase = DayPhase.MORNING,
    val weather: WeatherType = WeatherType.CLEAR,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val hurtFlashAlpha: Float = 0f,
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
    val equipment: Map<EquipmentSlot, SurvivalItemType?> = emptyMap(),
    val equipmentBonuses: ComputedEquipmentBonuses = ComputedEquipmentBonuses(),
    val craftHoldingSlot: InventorySlot? = null,
    val baseStorage: List<InventorySlot> = emptyList(),
    val baseStorageCapacity: Int = 24,
    val structures: List<PlacedStructure> = emptyList(),
    val visibleNodes: List<ResourceNode> = emptyList(),
    val creatures: List<WorldCreature> = emptyList(),
    val enemies: List<DungeonEnemy> = emptyList(),
    val activeBoss: DungeonEnemy? = null,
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
    val attackCooldownRatio: Float = 0f,
    val activeNotice: SurvivalHudNotice? = null,
    val chestReveal: ChestLootReveal? = null,
    val compassBearing: Pair<Float, Float>? = null,
    val minimapPoints: List<SurvivalMinimapPoint> = emptyList(),
    val multiplayerRole: MultiplayerRole = MultiplayerRole.SOLO,
    val multiplayerRoomLabel: String? = null,
    val connectionWarning: String? = null,
    val remotePlayers: List<RemotePlayerState> = emptyList(),
    val incomingTrade: IncomingTradeInvite? = null,
    val activeTrade: TradeSessionState? = null,
    val activeSlotName: String = "Мой мир",
    val activeWorldSeed: Long = 0L,
    val onlineRoomCode: String? = null,
    val characterName: String = "Путник",
    val difficulty: WorldDifficulty = WorldDifficulty.NORMAL,
    val worldDrops: List<WorldDropItem> = emptyList(),
    val loopEffects: List<LoopEffectEvent> = emptyList(),
    val bossTelegraphs: List<BossAttackTelegraph> = emptyList(),
    val dungeonClues: List<DungeonClueNote> = emptyList(),
    val puzzleElements: List<DungeonPuzzleElement> = emptyList(),
    val puzzleSolved: Boolean = false,
    val activeClueNote: DungeonClueNote? = null,
    val doorOpenStates: Map<String, Float> = emptyMap(),
    val activeChestNodeId: String? = null,
    val activeChestSlots: List<InventorySlot> = emptyList(),
    val nearbyDismantleId: String? = null,
    val mapSnapshotTiles: List<MapSnapshotTile> = emptyList()
)

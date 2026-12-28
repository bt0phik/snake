package com.example.survival.model

import androidx.compose.ui.graphics.Color
import com.example.model.BiomeType
import com.example.model.Direction
import com.example.model.GridPos
import com.example.model.SwallowedFoodPulse
import com.example.world.ClassicEntranceStyle
import com.example.world.ClassicRoofStyle
import com.example.world.ClassicStructureShape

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

    fun requiredKey(): SurvivalItemType = when (this) {
        ABANDONED_MINE -> SurvivalItemType.MINE_KEY
        MUSHROOM_DUNGEON -> SurvivalItemType.MUSHROOM_KEY
        CRYSTAL_LABYRINTH -> SurvivalItemType.CRYSTAL_KEY
        ANCIENT_RUINS -> SurvivalItemType.RUINS_KEY
        FIRE_CATACOMBS -> SurvivalItemType.FIRE_KEY
    }

    fun acceptsKey(item: SurvivalItemType): Boolean = when (this) {
        ABANDONED_MINE -> item == SurvivalItemType.MINE_KEY
        MUSHROOM_DUNGEON -> item == SurvivalItemType.MUSHROOM_KEY
        CRYSTAL_LABYRINTH -> item == SurvivalItemType.CRYSTAL_KEY
        ANCIENT_RUINS -> item == SurvivalItemType.RUINS_KEY || item == SurvivalItemType.ANCIENT_KEY
        FIRE_CATACOMBS -> item == SurvivalItemType.FIRE_KEY
    }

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
    HONEY_TREE("Медовое дерево", requiresLoop = true, blocksMovement = true, Color(0xFFF2AE2E), Color(0xFF8A5629), 0.80f, requiredSnakeLength = 10),
    SAKURA_TREE("Сакура", requiresLoop = true, blocksMovement = true, Color(0xFFF28AB8), Color(0xFF7A5248), 0.75f, requiredSnakeLength = 9),
    AUTUMN_TREE("Осенний клён", requiresLoop = true, blocksMovement = true, Color(0xFFE0713B), Color(0xFF7D5236), 0.80f, requiredSnakeLength = 10),
    FROST_PINE("Северная ель", requiresLoop = true, blocksMovement = true, Color(0xFF4E8C88), Color(0xFFCDEEFF), 0.80f, requiredSnakeLength = 10),
    ICE_SPIRE("Ледяной шпиль", requiresLoop = true, blocksMovement = true, Color(0xFF5DC4F5), Color(0xFFEBF9FF), 0.85f, requiredSnakeLength = 10),
    DARK_TREE("Обугленное дерево", requiresLoop = true, blocksMovement = true, Color(0xFF454242), Color(0xFF827C78), 0.88f, requiredSnakeLength = 12),
    ROCK("Камень", requiresLoop = true, blocksMovement = true, Color(0xFF7D8794), Color(0xFFB5BFC9), 0.75f, requiredSnakeLength = 8),
    ASH_ROCK("Вулканическая порода", requiresLoop = true, blocksMovement = true, Color(0xFF4A363B), Color(0xFFFF7A3B), 0.88f, requiredSnakeLength = 12),
    BASALT_VEIN("Базальтовая жила", requiresLoop = true, blocksMovement = true, Color(0xFF28201E), Color(0xFFFF7A3B), 0.90f, requiredSnakeLength = 12),
    SKY_BOULDER("Парящий валун", requiresLoop = true, blocksMovement = true, Color(0xFF7C9CB0), Color(0xFFD6F9FF), 0.80f, requiredSnakeLength = 9),
    IRON_VEIN("Железная руда", requiresLoop = true, blocksMovement = true, Color(0xFF8A6756), Color(0xFFE0B499), 0.85f, requiredSnakeLength = 10),
    COAL_VEIN("Угольная жила", requiresLoop = true, blocksMovement = true, Color(0xFF2D3138), Color(0xFF6B7382), 0.70f, requiredSnakeLength = 8),
    CRYSTAL_CLUSTER("Кристальная формация", requiresLoop = true, blocksMovement = true, Color(0xFF39E6DC), Color(0xFFC2FFF9), 0.85f, requiredSnakeLength = 10),
    OBSIDIAN_NODE("Залежи базальта", requiresLoop = true, blocksMovement = true, Color(0xFF28201E), Color(0xFFFF7A3B), 0.95f, requiredSnakeLength = 14),
    CORAL_CLUSTER("Кораллы", requiresLoop = true, blocksMovement = true, Color(0xFFFF6D8A), Color(0xFF70F5FF), 0.75f, requiredSnakeLength = 8),
    HONEY_HIVE_NODE("Пчелиный улей", requiresLoop = false, blocksMovement = false, Color(0xFFF5B82E), Color(0xFFFFF0A1)),
    NECTAR_FLOWER("Нектарный цветок", requiresLoop = false, blocksMovement = false, Color(0xFFFFD147), Color(0xFFFF8AA8)),
    SWAMP_REED("Болотный камыш", requiresLoop = false, blocksMovement = false, Color(0xFF689E4A), Color(0xFF9CD46A)),
    FROZEN_POND("Замёрзший пруд", requiresLoop = false, blocksMovement = false, Color(0xFF7FD5FA), Color(0xFFE6FAFF)),
    BLEAK_SHRUB("Мрачный куст", requiresLoop = false, blocksMovement = false, Color(0xFF3E444F), Color(0xFF7B8FA8)),
    DEAD_BRANCH("Сухие ветви", requiresLoop = false, blocksMovement = false, Color(0xFF544B48), Color(0xFF8C827D)),
    SKY_CLOUD_NODE("Облачный остров", requiresLoop = false, blocksMovement = false, Color(0xFFF0FCFF), Color(0xFF99F0EB)),
    CELESTIAL_FLOWER("Небесный цветок", requiresLoop = false, blocksMovement = false, Color(0xFF6BF2E3), Color(0xFFFFFFFF)),
    STUMP("Пень", requiresLoop = false, blocksMovement = false, Color(0xFF9C724D), Color(0xFFC99B70)),
    MUSHROOM_PICK("Гриб", requiresLoop = false, blocksMovement = false, Color(0xFFD96A43), Color(0xFFF5E6D3)),
    GLOW_MUSHROOM_PICK("Светящийся гриб", requiresLoop = false, blocksMovement = false, Color(0xFFE378DD), Color(0xFFFFD6FC)),
    BERRY_BUSH("Ягодный куст", requiresLoop = false, blocksMovement = false, Color(0xFF4B995E), Color(0xFFE84F74)),
    FLOWER_PATCH("Цветы", requiresLoop = false, blocksMovement = false, Color(0xFFFF96BF), Color(0xFFFFF0A1)),
    CARROT_PATCH("Дикая морковь", requiresLoop = false, blocksMovement = false, Color(0xFFF58831), Color(0xFF66BA7E)),
    SAND_MOUND("Песчаная насыпь", requiresLoop = false, blocksMovement = false, Color(0xFFF0C96E), Color(0xFFFFF0B8)),
    ICE_SHARD("Осколок", requiresLoop = false, blocksMovement = false, Color(0xFF7ED8FA), Color(0xFFFFFFFF)),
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
    METEOR_CRATER("Метеоритный кратер", requiresLoop = false, blocksMovement = false, Color(0xFF423A3B), Color(0xFFFF7A3B)),
    PLANTED_CROP("Росток", requiresLoop = false, blocksMovement = false, Color(0xFF63BA68), Color(0xFFA8EBA6)),
    EVOLUTION_SHRINE("Место силы", requiresLoop = false, blocksMovement = false, Color(0xFFA66BFF), Color(0xFFFFE082));

    val isTree: Boolean
        get() = this == YOUNG_TREE || this == TREE || this == LARGE_TREE ||
            this == CACTUS_TREE || this == MAGIC_TREE || this == MUSHROOM_TREE ||
            this == HONEY_TREE || this == SAKURA_TREE || this == AUTUMN_TREE ||
            this == FROST_PINE || this == DARK_TREE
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
    val entranceStyle: DungeonEntranceStyle? = null,
    val evolutionBranch: EvolutionBranch? = null,
    val sizeTiles: Int = 1,
    val isScorched: Boolean = false,
    val spawnTimeSec: Float = -10f,
    val sizeW: Int = sizeTiles,
    val sizeH: Int = sizeTiles,
    val variant: Int = 0
) {
    val effectiveW: Int get() = maxOf(sizeW, sizeTiles).coerceAtLeast(1)
    val effectiveH: Int get() = maxOf(sizeH, sizeTiles).coerceAtLeast(1)
    fun centerX(): Float = gx + (effectiveW - 1) * 0.5f
    fun centerY(): Float = gy + (effectiveH - 1) * 0.5f
    fun occupies(tx: Int, ty: Int): Boolean =
        tx >= gx && tx < gx + effectiveW && ty >= gy && ty < gy + effectiveH
}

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
    val isMiniBoss: Boolean = kind.name.startsWith("MINIBOSS_"),
    val shieldActive: Boolean = false,
    val stunRemainingSec: Float = 0f,
    val shieldCooldownSec: Float = 0f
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
    DAWN("Рассвет", 0.16f, Color(0xFFFFBA82)),
    MORNING("Утро", 0.03f, Color(0xFFFFE8C4)),
    DAY("День", 0.0f, Color.Transparent),
    SUNSET("Закат", 0.22f, Color(0xFFEB7856)),
    EVENING("Вечер", 0.36f, Color(0xFF362E63)),
    NIGHT("Ночь", 0.56f, Color(0xFF0A1024))
}

enum class WeatherType(val titleRu: String) {
    CLEAR("Ясно"),
    OVERCAST("Пасмурно"),
    LIGHT_WIND("Лёгкий ветер"),
    STRONG_WIND("Сильный ветер"),
    RAIN("Дождь"),
    HEAVY_RAIN("Сильный дождь"),
    THUNDERSTORM("Гроза"),
    STORM("Шторм"),
    FOG("Туман"),
    SANDSTORM("Песчаная буря"),
    LIGHT_SNOW("Лёгкий снегопад"),
    BLIZZARD("Снежная буря"),
    SNOW("Снег"),
    MAGIC_RAIN("Магический дождь");

    fun isRainy(): Boolean = this == RAIN || this == HEAVY_RAIN || this == THUNDERSTORM || this == STORM || this == MAGIC_RAIN
    fun isSnowy(): Boolean = this == SNOW || this == LIGHT_SNOW || this == BLIZZARD
    fun isWindy(): Boolean = this == LIGHT_WIND || this == STRONG_WIND || this == THUNDERSTORM || this == STORM || this == BLIZZARD || this == SANDSTORM
    fun hasLightning(): Boolean = this == THUNDERSTORM || this == STORM
}

enum class SkillBranch(
    val id: String,
    val titleRu: String,
    val summaryRu: String,
    val color: Color
) {
    EXPLORER("explorer", "Исследовательское развитие", "Обнаружение секретов, редкие ресурсы и исследование данжей", Color(0xFF39B8A8)),
    GATHERER("gatherer", "Развитие тела", "Атака и добыча при окружении, урон контуром и сбор ресурсов", Color(0xFF52C97E)),
    BUILDER("builder", "Физическое развитие", "Здоровье, защита, скорость и сопротивление эффектам", Color(0xFFE85F4A)),
    MAGE("mage", "Магическое развитие", "Биомные способности, усиления, щиты и поиск редких объектов", Color(0xFFA66BFF))
}

enum class EvolutionBranch(
    val id: String,
    val titleRu: String,
    val summaryRu: String,
    val locationTitleRu: String,
    val locationHintRu: String,
    val color: Color,
    val legacySkillBranch: SkillBranch
) {
    PHYSICAL(
        id = "physical",
        titleRu = "Физическое развитие",
        summaryRu = "Увеличивает здоровье, защиту, скорость передвижения и сопротивление негативным эффектам.",
        locationTitleRu = "Древний бастион и каменные святилища",
        locationHintRu = "Ищите Бастионы силы на равнинах, в пустынях и горах",
        color = Color(0xFFE85F4A),
        legacySkillBranch = SkillBranch.BUILDER
    ),
    BODY(
        id = "body",
        titleRu = "Развитие тела",
        summaryRu = "Усиливает окружение врагов и ресурсов, урон при замыкании контура и сбор внутри петли.",
        locationTitleRu = "Охотничьи алтари и лесные капища",
        locationHintRu = "Ищите Алтари змея в лесах, рощах и болотах",
        color = Color(0xFF52C97E),
        legacySkillBranch = SkillBranch.GATHERER
    ),
    MAGIC(
        id = "magic",
        titleRu = "Магическое развитие",
        summaryRu = "Открывает биомные чары, продлевает эффекты, даёт защитные ауры и поиск редких объектов.",
        locationTitleRu = "Кристальные и зачарованные источники",
        locationHintRu = "Ищите Магические источники в зачарованных и кристальных краях",
        color = Color(0xFFA66BFF),
        legacySkillBranch = SkillBranch.MAGE
    ),
    EXPLORATION(
        id = "exploration",
        titleRu = "Исследовательское развитие",
        summaryRu = "Улучшает обнаружение секретов, поиск редких ресурсов и эффективность в подземельях.",
        locationTitleRu = "Забытые обсерватории и механизмы",
        locationHintRu = "Ищите Обсерватории и залы тайн на окраинах биомов",
        color = Color(0xFF39B8A8),
        legacySkillBranch = SkillBranch.EXPLORER
    )
}

data class EvolutionAbilityDef(
    val id: String,
    val branch: EvolutionBranch,
    val tier: Int,
    val titleRu: String,
    val descriptionRu: String,
    val unlockSourceRu: String,
    val maxLevel: Int = 3
)

object EvolutionTreeCatalog {
    val all: List<EvolutionAbilityDef> = listOf(
        // PHYSICAL
        EvolutionAbilityDef(
            id = "phys_vitality",
            branch = EvolutionBranch.PHYSICAL,
            tier = 1,
            titleRu = "Закалённая чешуя",
            descriptionRu = "+20 к макс. здоровью и +5% к физической защите за уровень",
            unlockSourceRu = "Испытание в Бастионе силы"
        ),
        EvolutionAbilityDef(
            id = "phys_swiftness",
            branch = EvolutionBranch.PHYSICAL,
            tier = 2,
            titleRu = "Стремительный рывок",
            descriptionRu = "+6% к скорости передвижения и мягче повороты за уровень",
            unlockSourceRu = "Огненный/пустынный Бастион силы"
        ),
        EvolutionAbilityDef(
            id = "phys_resilience",
            branch = EvolutionBranch.PHYSICAL,
            tier = 3,
            titleRu = "Стойкость стихиям",
            descriptionRu = "+15% сопротивления холоду/жаре/усталости и ускоренное восстановление",
            unlockSourceRu = "Глубокое святилище стойкости"
        ),
        // BODY
        EvolutionAbilityDef(
            id = "body_coil",
            branch = EvolutionBranch.BODY,
            tier = 1,
            titleRu = "Мощный виток",
            descriptionRu = "+24% к урону при замыкании контура и +18% к скорости добычи за уровень",
            unlockSourceRu = "Испытание на Алтаре змея"
        ),
        EvolutionAbilityDef(
            id = "body_harvest",
            branch = EvolutionBranch.BODY,
            tier = 2,
            titleRu = "Полный охват",
            descriptionRu = "+1 дополнительный ресурс из замкнутой области и шире захват дропа",
            unlockSourceRu = "Охотничий алтарь леса"
        ),
        EvolutionAbilityDef(
            id = "body_crush",
            branch = EvolutionBranch.BODY,
            tier = 3,
            titleRu = "Древнее кольцо",
            descriptionRu = "+5 к макс. длине змейки и усиленный удар по врагам внутри кольца",
            unlockSourceRu = "Святилище стального витка"
        ),
        // MAGIC
        EvolutionAbilityDef(
            id = "magic_affinity",
            branch = EvolutionBranch.MAGIC,
            tier = 1,
            titleRu = "Резонанс биомов",
            descriptionRu = "+25% к длительности усилений и +8% к маг. защите за уровень",
            unlockSourceRu = "Магический источник стихий"
        ),
        EvolutionAbilityDef(
            id = "magic_arcane",
            branch = EvolutionBranch.MAGIC,
            tier = 2,
            titleRu = "Аура кристаллов",
            descriptionRu = "+15% к магическому урону и шанс защитного барьера в бою",
            unlockSourceRu = "Кристальный алтарь маны"
        ),
        EvolutionAbilityDef(
            id = "magic_sight",
            branch = EvolutionBranch.MAGIC,
            tier = 3,
            titleRu = "Взор арканы",
            descriptionRu = "Подсвечивает редкие жилы, кристаллы и древние тайники поблизости",
            unlockSourceRu = "Зачарованный источник прозрения"
        ),
        // EXPLORATION
        EvolutionAbilityDef(
            id = "exp_cartography",
            branch = EvolutionBranch.EXPLORATION,
            tier = 1,
            titleRu = "Чуткий горизонт",
            descriptionRu = "+2 клетки к радиусу открытия карты и миникарты за уровень",
            unlockSourceRu = "Забытая обсерватория"
        ),
        EvolutionAbilityDef(
            id = "exp_treasure",
            branch = EvolutionBranch.EXPLORATION,
            tier = 2,
            titleRu = "Искатель редкостей",
            descriptionRu = "+12% к шансу редких ресурсов, кристаллов и наград сундуков",
            unlockSourceRu = "Механизм следопыта"
        ),
        EvolutionAbilityDef(
            id = "exp_delver",
            branch = EvolutionBranch.EXPLORATION,
            tier = 3,
            titleRu = "Ключник подземелий",
            descriptionRu = "+14% к урону в данжах и +2 слота рюкзака за уровень",
            unlockSourceRu = "Тайная обсерватория руин"
        )
    )

    fun byBranch(branch: EvolutionBranch): List<EvolutionAbilityDef> =
        all.filter { it.branch == branch }.sortedBy { it.tier }
}

data class EvolutionTrialPrompt(
    val shrineId: String,
    val branch: EvolutionBranch,
    val shrineTitleRu: String,
    val trialDescriptionRu: String,
    val candidateAbility: EvolutionAbilityDef,
    val currentLevel: Int,
    val trialType: String, // "collect_shards", "defeat_guardian", "coil_altar"
    val requiredProgress: Int,
    val currentProgress: Int,
    val completed: Boolean
)

enum class CabinFurnitureKind {
    TABLE,
    BARREL,
    BEDROLL,
    BOOKSHELF,
    ANVIL,
    LANTERN_STAND
}

data class SurfaceCabinLayout(
    val id: String,
    val anchorGx: Int,
    val anchorGy: Int,
    val styleType: SurfaceStructureType,
    val width: Int,
    val height: Int,
    val wallPositions: Set<GridPos>,
    val doorwayPos: GridPos,
    val floorPositions: Set<GridPos>,
    val chestPos: GridPos,
    val furniture: List<Pair<GridPos, CabinFurnitureKind>>,
    val wallColorArgb: Int,
    val roofColorArgb: Int,
    val floorColorArgb: Int,
    val roofShapeKind: Int = 0,
    val doorSide: Int = 2, // 0=North, 1=East, 2=South, 3=West
    val styleVariant: Int = 0,
    val titleRu: String = "",
    val accentColorArgb: Int = 0xFFFFE599.toInt(),
    val rugColorArgb: Int = 0xFFD96B52.toInt(),
    val roofStyle: ClassicRoofStyle = ClassicRoofStyle.PITCHED_SHINGLE,
    val entranceStyle: ClassicEntranceStyle = ClassicEntranceStyle.WOOD_STEPS,
    val shape: ClassicStructureShape = ClassicStructureShape.RECTANGLE,
    val backDoorPos: GridPos? = null,
    val backStepPos: GridPos? = null
) {
    val minX: Int
        get() = minOf(
            wallPositions.minOfOrNull { it.x } ?: (anchorGx - 3),
            floorPositions.minOfOrNull { it.x } ?: (anchorGx - 3)
        )
    val maxX: Int
        get() = maxOf(
            wallPositions.maxOfOrNull { it.x } ?: (anchorGx + 3),
            floorPositions.maxOfOrNull { it.x } ?: (anchorGx + 3)
        )
    val minY: Int
        get() = minOf(
            wallPositions.minOfOrNull { it.y } ?: (anchorGy - 3),
            floorPositions.minOfOrNull { it.y } ?: (anchorGy - 3)
        )
    val maxY: Int
        get() = maxOf(
            wallPositions.maxOfOrNull { it.y } ?: (anchorGy + 2),
            floorPositions.maxOfOrNull { it.y } ?: (anchorGy + 2)
        )
}

enum class DungeonInteriorPropKind {
    BRAZIER,
    CARPET,
    RUNE_CIRCLE,
    CRATE,
    GOLD_PILE,
    BONES,
    SPORE_PATCH,
    CRYSTAL_SHARD,
    BANNER_RUG,
    BOSS_THRONE_SIGIL,
    HEALING_BASIN,
    STATUE,
    SARCOPHAGUS,
    CAULDRON,
    TREASURE_PEDESTAL,
    TORCH_PILLAR,
    RAIL_TRACK_H,
    RAIL_TRACK_V,
    MINECART,
    ORE_HEAP,
    GLOW_SHROOM_CLUSTER,
    MYCELIUM_RING,
    SPORE_VENT,
    CRYSTAL_OBELISK,
    PRISM_PAD,
    RUNE_SLAB,
    SUN_DIAL,
    OBELISK,
    LAVA_CHANNEL,
    STONE_BRIDGE,
    MAGMA_GRATE,
    FORGE_ANVIL
}

enum class DungeonMechanismKind(val titleRu: String) {
    MINE_LEVER("Рычаг шахты"),
    SPORE_NODE("Споровый узел"),
    PRISM_BEACON("Призма-маяк"),
    RUNE_PLATE("Рунная плита"),
    COOLING_VALVE("Охлаждающий вентиль"),
    BOSS_PILLAR_CORE("Опорная колонна"),
    BOSS_SPORE_POD("Взрывная спора"),
    BOSS_PRISM_MIRROR("Зеркало призмы"),
    BOSS_RUNE_SEAL("Печать суда"),
    BOSS_FROST_ORB("Сфера холода")
}

data class WalkInMechanism(
    val id: String,
    val pos: GridPos,
    val kind: DungeonMechanismKind,
    val orderIndex: Int = 0,
    val isBossArena: Boolean = false
)

data class WalkInRoomLabel(
    val titleRu: String,
    val centerPos: GridPos,
    val accentArgb: Long
)

data class BossLaserBeamEffect(
    val id: Long,
    val points: List<Pair<Float, Float>>,
    val colorArgb: Long,
    val remainingSec: Float,
    val maxSec: Float,
    val isBolt: Boolean = false
)

data class WalkInDungeonLayout(
    val id: String,
    val anchorGx: Int,
    val anchorGy: Int,
    val biome: BiomeType,
    val dungeonType: DungeonType,
    val layoutVariant: Int,
    val wallPositions: Set<GridPos>,
    val floorPositions: Set<GridPos>,
    val doorwayPos: GridPos,
    val pillarPositions: Set<GridPos>,
    val guardianPillars: List<GridPos>,
    val chests: List<Pair<GridPos, ResourceNodeType>>,
    val innerNodes: List<Triple<GridPos, ResourceNodeType, SurvivalItemType?>>,
    val props: List<Pair<GridPos, DungeonInteriorPropKind>>,
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
    val bossSpawnPos: GridPos = GridPos(anchorGx, anchorGy - 5),
    val bossArenaTiles: Set<GridPos> = emptySet(),
    val guardSpawnPositions: List<GridPos> = emptyList(),
    val healingBasinPos: GridPos? = null,
    val vaultChestPositions: Set<GridPos> = emptySet(),
    val gatePositions: Set<GridPos> = emptySet(),
    val hazardPositions: Set<GridPos> = emptySet(),
    val railPositions: Set<GridPos> = emptySet(),
    val mechanisms: List<WalkInMechanism> = emptyList(),
    val roomLabels: List<WalkInRoomLabel> = emptyList(),
    val themeFeatureNameRu: String = ""
) {
    val width: Int get() = (maxX - minX + 1)
    val height: Int get() = (maxY - minY + 1)
}

data class MapPin(
    val id: String,
    val gx: Int,
    val gy: Int,
    val isUnderground: Boolean,
    val titleRu: String,
    val colorArgb: Int
)

data class SurvivalQuest(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val target: Int,
    val progress: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val completed: Boolean,
    val rewardSkinId: String? = null,
    val rewardItem: SurvivalItemType? = null,
    val rewardItemCount: Int = 0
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
    FURNACE,
    ANVIL,
    SKILLS_QUESTS,
    MERCHANT,
    TRADE
}

data class FurnaceSmeltRecipe(
    val input: SurvivalItemType,
    val inputCount: Int,
    val output: SurvivalItemType,
    val outputCount: Int,
    val smeltDurationSec: Float = 3.0f
)

data class FurnaceState(
    val id: String,
    val inputItem: SurvivalItemType? = null,
    val inputCount: Int = 0,
    val fuelItem: SurvivalItemType? = null,
    val fuelCount: Int = 0,
    val outputItem: SurvivalItemType? = null,
    val outputCount: Int = 0,
    val burnRemainingSec: Float = 0f,
    val burnTotalSec: Float = 0f,
    val smeltProgress: Float = 0f,
    val smeltDurationSec: Float = 3.0f
) {
    val isBurning: Boolean get() = burnRemainingSec > 0.01f
}

object FurnaceSmeltCatalog {
    fun findSmeltRecipe(item: SurvivalItemType?): FurnaceSmeltRecipe? {
        if (item == null) return null
        return when (item) {
            SurvivalItemType.IRON_ORE -> FurnaceSmeltRecipe(item, 1, SurvivalItemType.IRON_INGOT, 1, 3.2f)
            SurvivalItemType.SAND -> FurnaceSmeltRecipe(item, 2, SurvivalItemType.CRYSTAL_BRICK, 1, 3.0f)
            SurvivalItemType.OBSIDIAN -> FurnaceSmeltRecipe(item, 2, SurvivalItemType.HEAT_MATERIAL, 1, 3.8f)
            SurvivalItemType.DARK_STONE -> FurnaceSmeltRecipe(item, 2, SurvivalItemType.STONE, 2, 2.8f)
            SurvivalItemType.HONEYCOMB -> FurnaceSmeltRecipe(item, 1, SurvivalItemType.BEESWAX, 2, 2.2f)
            SurvivalItemType.PALE_ROOT -> FurnaceSmeltRecipe(item, 2, SurvivalItemType.COAL, 1, 2.2f)
            else -> if (item.isWoodMaterial) {
                FurnaceSmeltRecipe(item, 2, SurvivalItemType.COAL, 1, 2.6f)
            } else {
                null
            }
        }
    }

    fun fuelBurnDurationSec(item: SurvivalItemType?): Float {
        if (item == null) return 0f
        return when {
            item == SurvivalItemType.COAL -> 16f
            item == SurvivalItemType.BEESWAX -> 10f
            item == SurvivalItemType.PALE_ROOT -> 6f
            item.isWoodMaterial -> 7f
            item == SurvivalItemType.FENCE || item == SurvivalItemType.WOOD_WALL -> 6f
            else -> 0f
        }
    }

    val displayRecipes: List<FurnaceSmeltRecipe> = listOf(
        FurnaceSmeltRecipe(SurvivalItemType.IRON_ORE, 1, SurvivalItemType.IRON_INGOT, 1, 3.2f),
        FurnaceSmeltRecipe(SurvivalItemType.SAND, 2, SurvivalItemType.CRYSTAL_BRICK, 1, 3.0f),
        FurnaceSmeltRecipe(SurvivalItemType.OBSIDIAN, 2, SurvivalItemType.HEAT_MATERIAL, 1, 3.8f),
        FurnaceSmeltRecipe(SurvivalItemType.HONEYCOMB, 1, SurvivalItemType.BEESWAX, 2, 2.2f),
        FurnaceSmeltRecipe(SurvivalItemType.WOOD, 2, SurvivalItemType.COAL, 1, 2.6f)
    )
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
    val armorTier: ArmorMaterialTier? = null,
    val timestampMs: Long = 0L,
    val renderAlpha: Float = 1f
)

data class FallingMeteoriteEvent(
    val id: String,
    val startX: Float,
    val startY: Float,
    val targetGx: Int,
    val targetGy: Int,
    val sizeTiles: Int,
    val elapsedSec: Float = 0f,
    val durationSec: Float = 1.15f
)

data class MeteorImpactEffect(
    val id: String,
    val cx: Float,
    val cy: Float,
    val sizeTiles: Int,
    val remainingSec: Float = 2.4f,
    val maxSec: Float = 2.4f
)

data class WorldLightningBolt(
    val id: String,
    val gx: Int,
    val gy: Int,
    val seed: Int,
    val remainingSec: Float = 0.55f,
    val maxSec: Float = 0.55f
)

data class TeleportEffectEvent(
    val id: Long,
    val x: Float,
    val y: Float,
    val colorArgb: Int,
    val isArrival: Boolean,
    val remainingSec: Float = 0.72f,
    val maxSec: Float = 0.72f
)

data class MapExploredBounds(
    val minGx: Int = -20,
    val maxGx: Int = 20,
    val minGy: Int = -20,
    val maxGy: Int = 20,
    val hasData: Boolean = false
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
    val nearFurnace: Boolean = false,
    val nearAnvil: Boolean = false,
    val nearChest: Boolean = false,
    val nearBed: Boolean = false,
    val nearMerchant: MerchantNpc? = null,
    val activeFurnaceId: String? = null,
    val activeFurnaceState: FurnaceState? = null,
    val burningFurnaceIds: Set<String> = emptySet(),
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
    val dungeonDoorOpenStates: Map<String, Float> = emptyMap(),
    val activeChestNodeId: String? = null,
    val activeChestSlots: List<InventorySlot> = emptyList(),
    val nearbyDismantleId: String? = null,
    val mapSnapshotTiles: List<MapSnapshotTile> = emptyList(),
    val dayTimeNormalized: Float = 0.25f,
    val skyDarknessAlpha: Float = 0f,
    val skyTintColor: Color = Color.Transparent,
    val weatherIntensity: Float = 0f,
    val visualWeather: WeatherType = WeatherType.CLEAR,
    val lightningFlashAlpha: Float = 0f,
    val lightningSeed: Int = 0,
    val evolutionLevels: Map<String, Int> = emptyMap(),
    val completedTrialShrineIds: Set<String> = emptySet(),
    val activeTrialPrompt: EvolutionTrialPrompt? = null,
    val mapPins: List<MapPin> = emptyList(),
    val visibleCabins: List<SurfaceCabinLayout> = emptyList(),
    val visibleDungeons: List<WalkInDungeonLayout> = emptyList(),
    val usedWalkInFountainIds: Set<String> = emptySet(),
    val defeatedWalkInBossIds: Set<String> = emptySet(),
    val activatedWalkInMechanismIds: Set<String> = emptySet(),
    val openedWalkInGateDungeonIds: Set<String> = emptySet(),
    val quenchedWalkInDungeonIds: Set<String> = emptySet(),
    val activeBossBeams: List<BossLaserBeamEffect> = emptyList(),
    val activeChestTitle: String = "Содержимое сундука",
    val worldGenVersion: Int = 2,
    val fallingMeteorites: List<FallingMeteoriteEvent> = emptyList(),
    val meteorImpacts: List<MeteorImpactEffect> = emptyList(),
    val lightningBolts: List<WorldLightningBolt> = emptyList(),
    val teleportEffects: List<TeleportEffectEvent> = emptyList(),
    val screenShakeMagnitude: Float = 0f,
    val mapExploredBounds: MapExploredBounds = MapExploredBounds(),
    val mapTileStride: Int = 1,
    val altarPointerTarget: GridPos? = null,
    val altarPointerBearing: Pair<Float, Float>? = null
)

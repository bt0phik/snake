package com.example.model

import androidx.compose.ui.graphics.Color

data class GridPos(val x: Int, val y: Int) {
    fun move(dir: Direction): GridPos = GridPos(x + dir.dx, y + dir.dy)
}

fun packPos(x: Int, y: Int): Long = (x.toLong() shl 32) or (y.toLong() and 0xFFFFFFFFL)

fun unpackX(packed: Long): Int = (packed shr 32).toInt()

fun unpackY(packed: Long): Int = packed.toInt()

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun isOpposite(other: Direction): Boolean = dx == -other.dx && dy == -other.dy
}

enum class ObstacleType {
    NONE,
    PLAIN_TREE,
    CACTUS,
    DESERT_ROCK,
    ENCHANTED_TREE,
    ICE_CRYSTAL,
    VOLCANIC_ROCK,
    SKY_PILLAR,
    GIANT_MUSHROOM,
    HUGE_CRYSTAL,
    CAVE_FORMATION,
    AUTUMN_TREE,
    SWAMP_WILLOW,
    LAVENDER_CYPRESS,
    DEAD_TREE,
    RUINED_STONE,
    SAKURA_TREE,
    TORII_LANTERN,
    CORAL_BRANCH,
    PEARL_SHELL,
    HONEYCOMB_PILLAR,
    AMBER_TREE,
    BAMBOO_CLUSTER,
    STONE_LANTERN,
    SULFUR_VENT,
    GEYSER_POOL
}

enum class DecorType {
    NONE,
    GRASS_TUFT,
    FLOWER,
    SAND_PATCH,
    GLOW_PLANT,
    SNOW_PATCH,
    ICE_LAKE,
    EMBER_PATCH,
    CLOUD_PATCH,
    GLOW_MUSHROOM,
    GLOW_MINERAL,
    FALLEN_LEAVES,
    SMALL_MUSHROOM,
    SWAMP_PUDDLE,
    TOXIC_GLOW_PLANT,
    LAVENDER_PATCH,
    LAVENDER_FLOWER,
    DARK_GLOW_PLANT,
    ANCIENT_TILE,
    SAKURA_PETALS,
    KOI_POND,
    SEA_ANEMONE,
    BUBBLE_VENT,
    HONEY_PUDDLE,
    HEX_TILE,
    BAMBOO_SHOOTS,
    JADE_LEAVES,
    STEAM_VENT,
    MINERAL_POOL
}

enum class SecretType(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val color: Color,
    val glowColor: Color,
    val bonusPoints: Int
) {
    ANCIENT_OBELISK(
        id = "ancient_obelisk",
        titleRu = "Древний обелиск",
        descriptionRu = "Молчаливый каменный монолит, хранящий память первых равнин.",
        color = Color(0xFF6BA687),
        glowColor = Color(0x8899E0B7),
        bonusPoints = 75
    ),
    OASIS_SPRING(
        id = "oasis_spring",
        titleRu = "Оазисный источник",
        descriptionRu = "Прохладный бирюзовый ключ среди бесконечных песчаных дюн.",
        color = Color(0xFF3CC2C9),
        glowColor = Color(0x887DF2F7),
        bonusPoints = 75
    ),
    GLOWING_LOTUS(
        id = "glowing_lotus",
        titleRu = "Светящийся лотос",
        descriptionRu = "Редкий цветок Зачарованного леса, излучающий мягкий фиолетовый свет.",
        color = Color(0xFFD08CFF),
        glowColor = Color(0x99E5B8FF),
        bonusPoints = 85
    ),
    CRYSTAL_HEART(
        id = "crystal_heart",
        titleRu = "Кристальное сердце",
        descriptionRu = "Идеально симметричный ледяной самоцвет, звенящий на морозе.",
        color = Color(0xFF70DAFF),
        glowColor = Color(0x99B8F0FF),
        bonusPoints = 85
    ),
    RUNE_ALTAR(
        id = "rune_altar",
        titleRu = "Рунический алтарь",
        descriptionRu = "Вулканический камень, в сердце которого тлеет золотой огонь.",
        color = Color(0xFFFF8847),
        glowColor = Color(0x99FFB67A),
        bonusPoints = 95
    ),
    SKY_BEACON(
        id = "sky_beacon",
        titleRu = "Небесный маяк",
        descriptionRu = "Парящая сфера света на краю облачных островов.",
        color = Color(0xFF6BF2E3),
        glowColor = Color(0x99C4FFF7),
        bonusPoints = 110
    ),
    SPORE_SHRINE(
        id = "spore_shrine",
        titleRu = "Грибное святилище",
        descriptionRu = "Старинный круг светящихся шляпок, осыпающий землю сказочными спорами.",
        color = Color(0xFFEB75B8),
        glowColor = Color(0x99FFC2E7),
        bonusPoints = 95
    ),
    PRISM_GEODE(
        id = "prism_geode",
        titleRu = "Сияющая жеода",
        descriptionRu = "Скрытая пещерная друза, переливающаяся бирюзовым светом.",
        color = Color(0xFF42E2D8),
        glowColor = Color(0x99A8FFF9),
        bonusPoints = 100
    ),
    AMBER_ARCH(
        id = "amber_arch",
        titleRu = "Янтарная арка",
        descriptionRu = "Заросшая осенним плющом каменная арка в глубине золотой рощи.",
        color = Color(0xFFE68338),
        glowColor = Color(0x99FFCA8A),
        bonusPoints = 90
    ),
    SUNKEN_TOTEM(
        id = "sunken_totem",
        titleRu = "Затонувший тотем",
        descriptionRu = "Древний знак на отмели, вокруг которого светятся болотные огни.",
        color = Color(0xFF9EE843),
        glowColor = Color(0x99D4FF99),
        bonusPoints = 100
    ),
    LAVENDER_GAZEBO(
        id = "lavender_gazebo",
        titleRu = "Цветочный камень",
        descriptionRu = "Тихий памятник в сердце лавандового моря, укрытый ароматом цветов.",
        color = Color(0xFFA986F2),
        glowColor = Color(0x99DECFFF),
        bonusPoints = 90
    ),
    VOID_MONOLITH(
        id = "void_monolith",
        titleRu = "Монолит пустоты",
        descriptionRu = "Расколотый обсидиановый осколок среди руин забытых пустошей.",
        color = Color(0xFF8AA4CC),
        glowColor = Color(0x99CFE0FF),
        bonusPoints = 120
    ),
    SAKURA_SHRINE(
        id = "sakura_shrine",
        titleRu = "Святилище сакуры",
        descriptionRu = "Древний фонарь под вековой цветущей вишней, усыпанной лепестками.",
        color = Color(0xFFFF7AA8),
        glowColor = Color(0x99FFD4E5),
        bonusPoints = 115
    ),
    SUNKEN_PEARL(
        id = "sunken_pearl",
        titleRu = "Жемчужина лагуны",
        descriptionRu = "Крупная сияющая жемчужина, хранимая коралловым рифом.",
        color = Color(0xFF2ED9C8),
        glowColor = Color(0x99B8FFF7),
        bonusPoints = 125
    ),
    ROYAL_NECTAR(
        id = "royal_nectar",
        titleRu = "Королевский нектар",
        descriptionRu = "Золотая сота с древним янтарным мёдом в глубине улья.",
        color = Color(0xFFF5AA25),
        glowColor = Color(0x99FFE799),
        bonusPoints = 115
    ),
    JADE_SHRINE(
        id = "jade_shrine",
        titleRu = "Нефритовое святилище",
        descriptionRu = "Тихий резной камень в сердце бамбуковой рощи, хранящий свежесть ветра.",
        color = Color(0xFF33B572),
        glowColor = Color(0x99A6F5C8),
        bonusPoints = 115
    ),
    THERMAL_OBELISK(
        id = "thermal_obelisk",
        titleRu = "Термальный обелиск",
        descriptionRu = "Древняя минеральная стела над дымящимися бирюзовыми источниками.",
        color = Color(0xFF22CFC6),
        glowColor = Color(0x99B5FFF9),
        bonusPoints = 125
    );

    companion object {
        fun fromId(id: String): SecretType = entries.firstOrNull { it.id == id } ?: ANCIENT_OBELISK
    }
}

data class AppleItem(
    val pos: GridPos,
    val type: AppleType,
    val phaseOffset: Float,
    val spawnTimeSec: Float = -10f
)

data class SecretItem(
    val pos: GridPos,
    val type: SecretType,
    val discovered: Boolean = false
)

data class FloatingParticle(
    val worldX: Float,
    val worldY: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val color: Color,
    val alpha: Float,
    val life: Float,
    val maxLife: Float
)

data class QuestDefinition(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val targetCount: Int,
    val rewardSkin: SnakeSkin? = null
)

object GameQuests {
    val all: List<QuestDefinition> = listOf(
        QuestDefinition(
            id = "apples_10",
            titleRu = "Первые плоды",
            descriptionRu = "Соберите 10 яблок за всё время",
            targetCount = 10,
            rewardSkin = SnakeSkin.AMBER_DUNE
        ),
        QuestDefinition(
            id = "biomes_3",
            titleRu = "Путник горизонтов",
            descriptionRu = "Откройте 3 различных биома",
            targetCount = 3,
            rewardSkin = SnakeSkin.TRAILBLAZER
        ),
        QuestDefinition(
            id = "biomes_6",
            titleRu = "Исследователь континентов",
            descriptionRu = "Откройте 6 различных биомов",
            targetCount = 6,
            rewardSkin = SnakeSkin.CONTINENT_VOYAGER
        ),
        QuestDefinition(
            id = "biomes_12",
            titleRu = "Странник горизонтов",
            descriptionRu = "Исследуйте 12 различных биомов мира",
            targetCount = 12,
            rewardSkin = SnakeSkin.WORLD_WALKER
        ),
        QuestDefinition(
            id = "biomes_15",
            titleRu = "Владыка всех 15 земель",
            descriptionRu = "Откройте все 15 уникальных биомов бесконечного мира",
            targetCount = 15,
            rewardSkin = SnakeSkin.CROWN_ATLAS
        ),
        QuestDefinition(
            id = "rainbow_1",
            titleRu = "Ловец призмы",
            descriptionRu = "Найдите и соберите Радужное яблоко",
            targetCount = 1,
            rewardSkin = SnakeSkin.PRISM
        ),
        QuestDefinition(
            id = "secrets_3",
            titleRu = "Искатель реликвий",
            descriptionRu = "Найдите 3 редкие находки мира",
            targetCount = 3,
            rewardSkin = SnakeSkin.RELIC_HUNTER
        ),
        QuestDefinition(
            id = "secrets_8",
            titleRu = "Летописец руин",
            descriptionRu = "Найдите 8 уникальных редких находок мира",
            targetCount = 8,
            rewardSkin = SnakeSkin.RUIN_CHRONICLER
        ),
        QuestDefinition(
            id = "secrets_12",
            titleRu = "Мастер всех легенд",
            descriptionRu = "Найдите 12 уникальных редких находок мира",
            targetCount = 12,
            rewardSkin = SnakeSkin.LEGEND_MASTER
        ),
        QuestDefinition(
            id = "length_25",
            titleRu = "Длинный след",
            descriptionRu = "Достигните длины змейки 25",
            targetCount = 25,
            rewardSkin = SnakeSkin.SERPENT_TITAN
        ),
        QuestDefinition(
            id = "apples_50",
            titleRu = "Садовник бесконечности",
            descriptionRu = "Соберите 50 яблок за всё время",
            targetCount = 50,
            rewardSkin = SnakeSkin.ORCHARD_GUARD
        ),
        QuestDefinition(
            id = "apples_100",
            titleRu = "Хранитель урожая",
            descriptionRu = "Соберите 100 яблок за всё время",
            targetCount = 100,
            rewardSkin = SnakeSkin.HARVEST_PHOENIX
        )
    )
}

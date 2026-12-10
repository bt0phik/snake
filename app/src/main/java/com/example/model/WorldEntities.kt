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
    SKY_PILLAR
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
    CLOUD_PATCH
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
    );

    companion object {
        fun fromId(id: String): SecretType = entries.firstOrNull { it.id == id } ?: ANCIENT_OBELISK
    }
}

data class AppleItem(
    val pos: GridPos,
    val type: AppleType,
    val phaseOffset: Float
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
            targetCount = 3
        ),
        QuestDefinition(
            id = "biomes_6",
            titleRu = "Покоритель всех земель",
            descriptionRu = "Исследуйте все 6 биомов мира",
            targetCount = 6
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
            titleRu = "Хранитель тайн",
            descriptionRu = "Обнаружьте 3 секрета мира",
            targetCount = 3
        ),
        QuestDefinition(
            id = "length_25",
            titleRu = "Длинный след",
            descriptionRu = "Достигните длины змейки 25",
            targetCount = 25
        ),
        QuestDefinition(
            id = "apples_50",
            titleRu = "Садовник бесконечности",
            descriptionRu = "Соберите 50 яблок за всё время",
            targetCount = 50
        )
    )
}

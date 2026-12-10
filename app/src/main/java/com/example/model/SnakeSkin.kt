package com.example.model

import androidx.compose.ui.graphics.Color

enum class SnakeSkin(
    val id: String,
    val titleRu: String,
    val unlockHintRu: String,
    val headColor: Color,
    val bodyStartColor: Color,
    val bodyEndColor: Color,
    val glowColor: Color,
    val eyeColor: Color = Color(0xFF1A241E)
) {
    MINT(
        id = "mint",
        titleRu = "Мятный росток",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFF47B581),
        bodyStartColor = Color(0xFF67D29A),
        bodyEndColor = Color(0xFFA2ECC2),
        glowColor = Color(0x5567D29A)
    ),
    AMBER_DUNE(
        id = "amber_dune",
        titleRu = "Песчаный янтарь",
        unlockHintRu = "Соберите 10 яблок",
        headColor = Color(0xFFE08E36),
        bodyStartColor = Color(0xFFF0AD54),
        bodyEndColor = Color(0xFFF9D593),
        glowColor = Color(0x55F0AD54)
    ),
    AMETHYST(
        id = "amethyst",
        titleRu = "Сумеречный аметист",
        unlockHintRu = "Откройте Зачарованный лес",
        headColor = Color(0xFF8854E0),
        bodyStartColor = Color(0xFFA87AF5),
        bodyEndColor = Color(0xFFD5BCFF),
        glowColor = Color(0x66A87AF5),
        eyeColor = Color(0xFF1D1230)
    ),
    GLACIER(
        id = "glacier",
        titleRu = "Ледяной кристалл",
        unlockHintRu = "Откройте Ледяные земли",
        headColor = Color(0xFF3A9CD4),
        bodyStartColor = Color(0xFF63BCEB),
        bodyEndColor = Color(0xFFAFE5FA),
        glowColor = Color(0x5563BCEB)
    ),
    EMBER(
        id = "ember",
        titleRu = "Угольный закат",
        unlockHintRu = "Откройте Огненные земли",
        headColor = Color(0xFFDE4B39),
        bodyStartColor = Color(0xFFF07148),
        bodyEndColor = Color(0xFFF9AE6E),
        glowColor = Color(0x66F07148)
    ),
    CELESTIAL(
        id = "celestial",
        titleRu = "Небесный перламутр",
        unlockHintRu = "Откройте Небесные острова",
        headColor = Color(0xFF28B8B0),
        bodyStartColor = Color(0xFF64D9D2),
        bodyEndColor = Color(0xFFBEF5F1),
        glowColor = Color(0x6664D9D2)
    ),
    SPORE_CAP(
        id = "spore_cap",
        titleRu = "Грибной бархат",
        unlockHintRu = "Откройте Грибные пустоши",
        headColor = Color(0xFFD95B9E),
        bodyStartColor = Color(0xFFEC8AC0),
        bodyEndColor = Color(0xFFFACAE4),
        glowColor = Color(0x66EC8AC0)
    ),
    CRYSTAL_SHARD(
        id = "crystal_shard",
        titleRu = "Пещерный аквамарин",
        unlockHintRu = "Откройте Кристальные пещеры",
        headColor = Color(0xFF1FB8B2),
        bodyStartColor = Color(0xFF4BE2DC),
        bodyEndColor = Color(0xFFACF7F4),
        glowColor = Color(0x664BE2DC)
    ),
    AUTUMN_LEAF(
        id = "autumn_leaf",
        titleRu = "Кленовый лист",
        unlockHintRu = "Откройте Осенний лес",
        headColor = Color(0xFFD45B2A),
        bodyStartColor = Color(0xFFEB8442),
        bodyEndColor = Color(0xFFF7C36A),
        glowColor = Color(0x55EB8442)
    ),
    TOXIC_NEON(
        id = "toxic_neon",
        titleRu = "Болотный неон",
        unlockHintRu = "Откройте Токсичные болота",
        headColor = Color(0xFF6AB82A),
        bodyStartColor = Color(0xFF9BE34B),
        bodyEndColor = Color(0xFFD1F79E),
        glowColor = Color(0x669BE34B)
    ),
    LAVENDER_MIST(
        id = "lavender_mist",
        titleRu = "Лавандовый шёпот",
        unlockHintRu = "Откройте Лавандовые поля",
        headColor = Color(0xFF835CD4),
        bodyStartColor = Color(0xFFB090F0),
        bodyEndColor = Color(0xFFE0D1FF),
        glowColor = Color(0x66B090F0)
    ),
    OBSIDIAN_STAR(
        id = "obsidian_star",
        titleRu = "Звёздный графит",
        unlockHintRu = "Откройте Тёмные пустоши",
        headColor = Color(0xFF53637D),
        bodyStartColor = Color(0xFF7D90AD),
        bodyEndColor = Color(0xFFC4D2E6),
        glowColor = Color(0x667D90AD),
        eyeColor = Color(0xFF0E121A)
    ),
    SAKURA_SILK(
        id = "sakura_silk",
        titleRu = "Шёлк сакуры",
        unlockHintRu = "Откройте Сакуровую рощу",
        headColor = Color(0xFFE6538A),
        bodyStartColor = Color(0xFFFF88B5),
        bodyEndColor = Color(0xFFFFD6E7),
        glowColor = Color(0x66FF88B5)
    ),
    CORAL_WAVE(
        id = "coral_wave",
        titleRu = "Коралловый риф",
        unlockHintRu = "Откройте Коралловую лагуну",
        headColor = Color(0xFF19A89B),
        bodyStartColor = Color(0xFF45D6C7),
        bodyEndColor = Color(0xFFB3FAF2),
        glowColor = Color(0x6645D6C7)
    ),
    GOLDEN_NECTAR(
        id = "golden_nectar",
        titleRu = "Медовый янтарь",
        unlockHintRu = "Откройте Медовые соты",
        headColor = Color(0xFFDB8A14),
        bodyStartColor = Color(0xFFF7B538),
        bodyEndColor = Color(0xFFFFE799),
        glowColor = Color(0x66F7B538)
    ),
    PRISM(
        id = "prism",
        titleRu = "Призматик",
        unlockHintRu = "Найдите Радужное яблоко",
        headColor = Color(0xFFFF6BA8),
        bodyStartColor = Color(0xFF67D2FF),
        bodyEndColor = Color(0xFFFFE066),
        glowColor = Color(0x77FF8FD8)
    );

    companion object {
        fun fromId(id: String): SnakeSkin = entries.firstOrNull { it.id == id } ?: MINT
    }
}

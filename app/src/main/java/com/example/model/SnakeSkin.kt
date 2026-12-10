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

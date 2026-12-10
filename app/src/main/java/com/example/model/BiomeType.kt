package com.example.model

import androidx.compose.ui.graphics.Color

enum class BiomeType(
    val id: String,
    val titleRu: String,
    val subtitleRu: String,
    val descriptionRu: String,
    val lightTile: Color,
    val darkTile: Color,
    val accentColor: Color,
    val particleColor: Color,
    val glowColor: Color,
    val isDarkBiome: Boolean,
    val climateTemp: Float,
    val climateAura: Float
) {
    GREEN_PLAINS(
        id = "green_plains",
        titleRu = "Зелёные равнины",
        subtitleRu = "Стартовый край",
        descriptionRu = "Спокойные пастельные луга с мягкой травой, полевыми цветами и невысокими деревьями.",
        lightTile = Color(0xFFDDF0D8),
        darkTile = Color(0xFFCDE5C7),
        accentColor = Color(0xFF4F9D7A),
        particleColor = Color(0xFF8FD9A8),
        glowColor = Color(0xFFA7EBC0),
        isDarkBiome = false,
        climateTemp = 0.50f,
        climateAura = 0.44f
    ),
    DESERT(
        id = "desert",
        titleRu = "Пустыня",
        subtitleRu = "Золотые барханы",
        descriptionRu = "Тёплые песочные и абрикосовые клетки, кактусы, камни и частые золотые яблоки.",
        lightTile = Color(0xFFF6E6BC),
        darkTile = Color(0xFFEAD29A),
        accentColor = Color(0xFFE09742),
        particleColor = Color(0xFFF5C16C),
        glowColor = Color(0xFFFFDA8A),
        isDarkBiome = false,
        climateTemp = 0.83f,
        climateAura = 0.24f
    ),
    ENCHANTED_FOREST(
        id = "enchanted_forest",
        titleRu = "Зачарованный лес",
        subtitleRu = "Сияющая чаща",
        descriptionRu = "Тёмно-пурпурные тропы со светящимися растениями, магическими частицами и фиолетовыми яблоками.",
        lightTile = Color(0xFF3E3056),
        darkTile = Color(0xFF322647),
        accentColor = Color(0xFFB685FF),
        particleColor = Color(0xFFD5B0FF),
        glowColor = Color(0xFFC396FF),
        isDarkBiome = true,
        climateTemp = 0.30f,
        climateAura = 0.78f
    ),
    ICE_LANDS(
        id = "ice_lands",
        titleRu = "Ледяные земли",
        subtitleRu = "Хрустальный север",
        descriptionRu = "Прозрачные голубые просторы со снежными полями, ледяными озёрами и замороженными яблоками.",
        lightTile = Color(0xFFDBF0FA),
        darkTile = Color(0xFFC6E4F5),
        accentColor = Color(0xFF479FD6),
        particleColor = Color(0xFF9DE2FF),
        glowColor = Color(0xFFB5ECFF),
        isDarkBiome = false,
        climateTemp = 0.18f,
        climateAura = 0.28f
    ),
    FIRE_LANDS(
        id = "fire_lands",
        titleRu = "Огненные земли",
        subtitleRu = "Пепел и жар",
        descriptionRu = "Бордовые и тёмно-красные клетки с вулканическими камнями, искрами жара и раскалёнными участками.",
        lightTile = Color(0xFF522328),
        darkTile = Color(0xFF421A1F),
        accentColor = Color(0xFFF26B3A),
        particleColor = Color(0xFFFF9654),
        glowColor = Color(0xFFFF7947),
        isDarkBiome = true,
        climateTemp = 0.84f,
        climateAura = 0.77f
    ),
    SKY_ISLANDS(
        id = "sky_islands",
        titleRu = "Небесные острова",
        subtitleRu = "Заоблачная высь",
        descriptionRu = "Светлые облачные и бирюзовые клетки высоко над землёй, где чаще встречаются радужные яблоки.",
        lightTile = Color(0xFFF0FAFC),
        darkTile = Color(0xFFD9F1F6),
        accentColor = Color(0xFF2DC0B8),
        particleColor = Color(0xFF99F0EB),
        glowColor = Color(0xFFB3FAF5),
        isDarkBiome = false,
        climateTemp = 0.52f,
        climateAura = 0.93f
    );

    companion object {
        fun fromId(id: String): BiomeType = entries.firstOrNull { it.id == id } ?: GREEN_PLAINS
    }
}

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
    val isDarkBiome: Boolean
) {
    GREEN_PLAINS(
        id = "green_plains",
        titleRu = "Зелёные равнины",
        subtitleRu = "Стартовый край",
        descriptionRu = "Спокойные луга со светло-зелёными и травяными клетками, полевыми цветами и невысокими деревьями.",
        lightTile = Color(0xFFC8EBC0),
        darkTile = Color(0xFFAAD8A1),
        accentColor = Color(0xFF4F9D7A),
        particleColor = Color(0xFF8FD9A8),
        glowColor = Color(0xFFA7EBC0),
        isDarkBiome = false
    ),
    DESERT(
        id = "desert",
        titleRu = "Пустыня",
        subtitleRu = "Золотые барханы",
        descriptionRu = "Жаркие жёлтые и оранжевые клетки, кактусы, камни, песчаные участки и частые золотые яблоки.",
        lightTile = Color(0xFFF7DC79),
        darkTile = Color(0xFFEDA953),
        accentColor = Color(0xFFE09742),
        particleColor = Color(0xFFF5C16C),
        glowColor = Color(0xFFFFDA8A),
        isDarkBiome = false
    ),
    ENCHANTED_FOREST(
        id = "enchanted_forest",
        titleRu = "Зачарованный лес",
        subtitleRu = "Сияющая чаща",
        descriptionRu = "Фиолетовые и глубокие пурпурные тропы со светящимися растениями, магическими частицами и фиолетовыми яблоками.",
        lightTile = Color(0xFF5C3887),
        darkTile = Color(0xFF44266B),
        accentColor = Color(0xFFB685FF),
        particleColor = Color(0xFFD5B0FF),
        glowColor = Color(0xFFC396FF),
        isDarkBiome = true
    ),
    ICE_LANDS(
        id = "ice_lands",
        titleRu = "Ледяные земли",
        subtitleRu = "Хрустальный север",
        descriptionRu = "Светло-голубые и прохладные голубые просторы со снежными полями, ледяными озёрами и замороженными яблоками.",
        lightTile = Color(0xFFC4ECFC),
        darkTile = Color(0xFF9CD8F5),
        accentColor = Color(0xFF479FD6),
        particleColor = Color(0xFF9DE2FF),
        glowColor = Color(0xFFB5ECFF),
        isDarkBiome = false
    ),
    FIRE_LANDS(
        id = "fire_lands",
        titleRu = "Огненные земли",
        subtitleRu = "Пепел и жар",
        descriptionRu = "Оранжево-красные и тёмно-красные земли с вулканическими камнями, искрами жара и огненными яблоками.",
        lightTile = Color(0xFFC94B2D),
        darkTile = Color(0xFF992C21),
        accentColor = Color(0xFFF26B3A),
        particleColor = Color(0xFFFF9654),
        glowColor = Color(0xFFFF7947),
        isDarkBiome = true
    ),
    SKY_ISLANDS(
        id = "sky_islands",
        titleRu = "Небесные острова",
        subtitleRu = "Заоблачная высь",
        descriptionRu = "Нежно-голубые и бирюзовые клетки высоко среди облаков, где чаще встречаются радужные яблоки.",
        lightTile = Color(0xFFCFF4FA),
        darkTile = Color(0xFFA2E6EC),
        accentColor = Color(0xFF2DC0B8),
        particleColor = Color(0xFF99F0EB),
        glowColor = Color(0xFFB3FAF5),
        isDarkBiome = false
    ),
    MUSHROOM_WASTES(
        id = "mushroom_wastes",
        titleRu = "Грибные пустоши",
        subtitleRu = "Споры и сказка",
        descriptionRu = "Розовые и пурпурные поля с огромными грибами, светящимися шляпками и парящими спорами.",
        lightTile = Color(0xFFF3B8DC),
        darkTile = Color(0xFFD990CE),
        accentColor = Color(0xFFD964A6),
        particleColor = Color(0xFFFFB5E2),
        glowColor = Color(0xFFFFCEF0),
        isDarkBiome = false
    ),
    CRYSTAL_CAVES(
        id = "crystal_caves",
        titleRu = "Кристальные пещеры",
        subtitleRu = "Самоцветные гроты",
        descriptionRu = "Синие и более тёмные бирюзово-синие глубины с огромными кристаллами и светящимися минералами.",
        lightTile = Color(0xFF28587A),
        darkTile = Color(0xFF1D4061),
        accentColor = Color(0xFF42E2D8),
        particleColor = Color(0xFF8BF5EE),
        glowColor = Color(0xFFA6FFF9),
        isDarkBiome = true
    ),
    AUTUMN_FOREST(
        id = "autumn_forest",
        titleRu = "Осенний лес",
        subtitleRu = "Золотой листопад",
        descriptionRu = "Тёплые оранжевые и рыжие поляны с осенними деревьями, опавшими листьями и небольшими грибами.",
        lightTile = Color(0xFFF0B16E),
        darkTile = Color(0xFFD98B4C),
        accentColor = Color(0xFFD96934),
        particleColor = Color(0xFFF7A94B),
        glowColor = Color(0xFFFFD080),
        isDarkBiome = false
    ),
    TOXIC_SWAMPS(
        id = "toxic_swamps",
        titleRu = "Токсичные болота",
        subtitleRu = "Туманные топи",
        descriptionRu = "Болотно-зелёные и тёмно-зелёные топи с пузырящимися лужами, светящимися растениями и туманом.",
        lightTile = Color(0xFF566E36),
        darkTile = Color(0xFF3E5426),
        accentColor = Color(0xFF9DE344),
        particleColor = Color(0xFFBDF56E),
        glowColor = Color(0xFFD1FF8C),
        isDarkBiome = true
    ),
    LAVENDER_FIELDS(
        id = "lavender_fields",
        titleRu = "Лавандовые поля",
        subtitleRu = "Ароматный край",
        descriptionRu = "Нежные сиреневые поля с душистыми кустами лаванды, мягкими фиалковыми деревьями и цветами.",
        lightTile = Color(0xFFE7DAFD),
        darkTile = Color(0xFFCCB2F7),
        accentColor = Color(0xFF8352DB),
        particleColor = Color(0xFFE0C8FF),
        glowColor = Color(0xFFEDDFFF),
        isDarkBiome = false
    ),
    DARK_WASTES(
        id = "dark_wastes",
        titleRu = "Тёмные пустоши",
        subtitleRu = "Забытый край",
        descriptionRu = "Графитовые и почти чёрные земли с сухими деревьями, руинами и редкими светящимися растениями.",
        lightTile = Color(0xFF353944),
        darkTile = Color(0xFF252831),
        accentColor = Color(0xFF7B8FA8),
        particleColor = Color(0xFFA2B6CC),
        glowColor = Color(0xFFB9CCE0),
        isDarkBiome = true
    ),
    CHERRY_BLOSSOM(
        id = "cherry_blossom",
        titleRu = "Сакуровая роща",
        subtitleRu = "Шёпот лепестков",
        descriptionRu = "Нежные розовые и пудрово-розовые тропы, цветущие сакуры, каменные фонари и тихие пруды с лепестками.",
        lightTile = Color(0xFFFADCE8),
        darkTile = Color(0xFFF0C2D6),
        accentColor = Color(0xFFE85D95),
        particleColor = Color(0xFFFFC4DE),
        glowColor = Color(0xFFFFDDF0),
        isDarkBiome = false
    ),
    CORAL_REEF(
        id = "coral_reef",
        titleRu = "Коралловая лагуна",
        subtitleRu = "Жемчужные отмели",
        descriptionRu = "Чистые аквамариновые и бирюзовые мелководья с ветвистыми кораллами, раковинами и пузырьками.",
        lightTile = Color(0xFF9EE8DC),
        darkTile = Color(0xFF7AD6C8),
        accentColor = Color(0xFF1DB8A8),
        particleColor = Color(0xFFBDFCF2),
        glowColor = Color(0xFFD6FFF9),
        isDarkBiome = false
    ),
    HONEY_HIVE(
        id = "honey_hive",
        titleRu = "Медовые соты",
        subtitleRu = "Янтарный улей",
        descriptionRu = "Солнечные золотистые и тёплые янтарные поляны с шестигранными сотами, медовыми озерцами и пыльцой.",
        lightTile = Color(0xFFFCE49C),
        darkTile = Color(0xFFF2CC6B),
        accentColor = Color(0xFFE09119),
        particleColor = Color(0xFFFFE57F),
        glowColor = Color(0xFFFFF0A8),
        isDarkBiome = false
    ),
    BAMBOO_GROVE(
        id = "bamboo_grove",
        titleRu = "Бамбуковая роща",
        subtitleRu = "Нефритовый лес",
        descriptionRu = "Тихие нефритово-зелёные чащи с высоким бамбуком, каменными фонарями и парящей листвой.",
        lightTile = Color(0xFFB5DFB8),
        darkTile = Color(0xFF8FC496),
        accentColor = Color(0xFF2E8B57),
        particleColor = Color(0xFFA8F0B4),
        glowColor = Color(0xFFC2FAD0),
        isDarkBiome = false
    ),
    SULFUR_SPRINGS(
        id = "sulfur_springs",
        titleRu = "Серные источники",
        subtitleRu = "Пар и минералы",
        descriptionRu = "Тёплые охристые террасы с бирюзовыми горячими ключами, гейзерами и золотистыми минералами.",
        lightTile = Color(0xFFEDE2AE),
        darkTile = Color(0xFFD6C47E),
        accentColor = Color(0xFF1EB8B0),
        particleColor = Color(0xFFE6FA9B),
        glowColor = Color(0xFFB8FFF6),
        isDarkBiome = false
    );

    companion object {
        fun fromId(id: String): BiomeType = entries.firstOrNull { it.id == id } ?: GREEN_PLAINS
    }
}

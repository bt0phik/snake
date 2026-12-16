package com.example.model

import androidx.compose.ui.graphics.Color

enum class SnakeRenderStyle(
    val id: String,
    val titleRu: String,
    val subtitleRu: String
) {
    SEGMENTED(
        id = "segmented",
        titleRu = "1. Сегменты",
        subtitleRu = "Классические объёмные звенья"
    ),
    SMOOTH_GOOGLE(
        id = "smooth_google",
        titleRu = "2. Плавная",
        subtitleRu = "Сплошная гладкая, как на видео"
    );

    companion object {
        fun fromId(id: String): SnakeRenderStyle =
            entries.firstOrNull { it.id == id } ?: SEGMENTED
    }
}

enum class SnakeSkin(
    val id: String,
    val titleRu: String,
    val unlockHintRu: String,
    val headColor: Color,
    val bodyStartColor: Color,
    val bodyEndColor: Color,
    val glowColor: Color,
    val eyeColor: Color = Color(0xFF1A241E),
    val isRainbow: Boolean = false,
    val bandColors: List<Color> = emptyList()
) {
    CLASSIC_BLUE(
        id = "classic_blue",
        titleRu = "Синий кобальт",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFF4E7CF6),
        bodyStartColor = Color(0xFF4774EC),
        bodyEndColor = Color(0xFF3961D1),
        glowColor = Color(0x554E7CF6),
        eyeColor = Color(0xFF101930)
    ),
    MINT(
        id = "mint",
        titleRu = "Мятный росток",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFF47B581),
        bodyStartColor = Color(0xFF67D29A),
        bodyEndColor = Color(0xFFA2ECC2),
        glowColor = Color(0x5567D29A)
    ),
    CRIMSON_POP(
        id = "crimson_pop",
        titleRu = "Яркий рубин",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFFEA4545),
        bodyStartColor = Color(0xFFE03939),
        bodyEndColor = Color(0xFFC22828),
        glowColor = Color(0x55EA4545),
        eyeColor = Color(0xFF280B0B)
    ),
    SUNNY_ORANGE(
        id = "sunny_orange",
        titleRu = "Сочный апельсин",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFFF58B27),
        bodyStartColor = Color(0xFFED7A1C),
        bodyEndColor = Color(0xFFD66010),
        glowColor = Color(0x55F58B27),
        eyeColor = Color(0xFF2B1504)
    ),
    ROYAL_VIOLET(
        id = "royal_violet",
        titleRu = "Королевский фиолет",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFF9C54F0),
        bodyStartColor = Color(0xFF8A43DF),
        bodyEndColor = Color(0xFF6B2CB8),
        glowColor = Color(0x559C54F0),
        eyeColor = Color(0xFF1B0C30)
    ),
    TURQUOISE_SKY(
        id = "turquoise_sky",
        titleRu = "Бирюзовая волна",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFF1EC4D4),
        bodyStartColor = Color(0xFF14B2C2),
        bodyEndColor = Color(0xFF0E8F9C),
        glowColor = Color(0x551EC4D4),
        eyeColor = Color(0xFF092328)
    ),
    PINK_CANDY(
        id = "pink_candy",
        titleRu = "Неоновый розовый",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFFF2559F),
        bodyStartColor = Color(0xFFE6438F),
        bodyEndColor = Color(0xFFC72B75),
        glowColor = Color(0x55F2559F),
        eyeColor = Color(0xFF2B0B1B)
    ),
    GOLD_BRIGHT(
        id = "gold_bright",
        titleRu = "Солнечное золото",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFFF5C428),
        bodyStartColor = Color(0xFFEBB319),
        bodyEndColor = Color(0xFFCF960E),
        glowColor = Color(0x55F5C428),
        eyeColor = Color(0xFF2B2003)
    ),
    RAINBOW_FLOW(
        id = "rainbow_flow",
        titleRu = "Радужный поток",
        unlockHintRu = "Доступен с начала",
        headColor = Color(0xFFFF5C8A),
        bodyStartColor = Color(0xFF47C8FF),
        bodyEndColor = Color(0xFF68E87B),
        glowColor = Color(0x66FF7EB8),
        eyeColor = Color(0xFF161C24),
        isRainbow = true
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
        glowColor = Color(0x77FF8FD8),
        isRainbow = true
    ),
    GOLEM_FORGE(
        id = "golem_forge",
        titleRu = "Кованый голем",
        unlockHintRu = "Победите босса Заброшенной шахты",
        headColor = Color(0xFF636B78),
        bodyStartColor = Color(0xFFE0A958),
        bodyEndColor = Color(0xFF454B54),
        glowColor = Color(0x66FF9B42),
        eyeColor = Color(0xFFFFD166),
        bandColors = listOf(Color(0xFF636B78), Color(0xFFE0A958), Color(0xFF454B54), Color(0xFFFF9B42))
    ),
    SHROOM_MYCELIUM(
        id = "shroom_mycelium",
        titleRu = "Мицелий",
        unlockHintRu = "Победите босса Грибного подземелья",
        headColor = Color(0xFFD94FA4),
        bodyStartColor = Color(0xFFFFB5E2),
        bodyEndColor = Color(0xFF7D2E68),
        glowColor = Color(0x66F279C8),
        eyeColor = Color(0xFF2B0A22),
        bandColors = listOf(Color(0xFFD94FA4), Color(0xFFFFD6F4), Color(0xFF9C468B))
    ),
    CRYSTAL_WYRM(
        id = "crystal_wyrm",
        titleRu = "Кристальный змей",
        unlockHintRu = "Победите Кристального дракона",
        headColor = Color(0xFF2DC7D6),
        bodyStartColor = Color(0xFF9EFFF9),
        bodyEndColor = Color(0xFF196E96),
        glowColor = Color(0x774BE6DC),
        eyeColor = Color(0xFF072230),
        bandColors = listOf(Color(0xFF2DC7D6), Color(0xFFBAF9F5), Color(0xFF6C9BFF))
    ),
    RUNIC_SENTINEL(
        id = "runic_sentinel",
        titleRu = "Рунный страж",
        unlockHintRu = "Победите Древнего хранителя руин",
        headColor = Color(0xFF3E4757),
        bodyStartColor = Color(0xFFF5C84C),
        bodyEndColor = Color(0xFF262D38),
        glowColor = Color(0x66F5C84C),
        eyeColor = Color(0xFFFFF3A1),
        bandColors = listOf(Color(0xFF3E4757), Color(0xFFF5C84C), Color(0xFF2B323E))
    ),
    INFERNO_WYVERN(
        id = "inferno_wyvern",
        titleRu = "Инферно",
        unlockHintRu = "Победите Титана Огненных катакомб",
        headColor = Color(0xFFE03E26),
        bodyStartColor = Color(0xFFFFB240),
        bodyEndColor = Color(0xFF3A1614),
        glowColor = Color(0x77FF6D3B),
        eyeColor = Color(0xFFFFF0A1),
        bandColors = listOf(Color(0xFFE03E26), Color(0xFFFFB240), Color(0xFF521B18), Color(0xFFFF6D3B))
    ),
    ARCHITECT_GOLD(
        id = "architect_gold",
        titleRu = "Зодчий",
        unlockHintRu = "Постройте уютную базу в Выживании",
        headColor = Color(0xFFD9943B),
        bodyStartColor = Color(0xFFF7D58B),
        bodyEndColor = Color(0xFF7D532B),
        glowColor = Color(0x66F7D58B),
        bandColors = listOf(Color(0xFFD9943B), Color(0xFFF7D58B), Color(0xFF8C5D32))
    ),
    PUZZLE_MASTER(
        id = "puzzle_master",
        titleRu = "Мастер тайн",
        unlockHintRu = "Решите головоломку в любом подземелье",
        headColor = Color(0xFF6754D6),
        bodyStartColor = Color(0xFF4BE6DC),
        bodyEndColor = Color(0xFFFFD54F),
        glowColor = Color(0x774BE6DC),
        bandColors = listOf(Color(0xFF6754D6), Color(0xFF4BE6DC), Color(0xFFFFD54F))
    ),
    TRAILBLAZER(
        id = "trailblazer",
        titleRu = "Первопроходец",
        unlockHintRu = "Задание: Откройте 3 биома в Классике",
        headColor = Color(0xFF3DA66C),
        bodyStartColor = Color(0xFF7AD98A),
        bodyEndColor = Color(0xFFE0B85A),
        glowColor = Color(0x557AD98A),
        bandColors = listOf(Color(0xFF3DA66C), Color(0xFF7AD98A), Color(0xFFE0B85A))
    ),
    CONTINENT_VOYAGER(
        id = "continent_voyager",
        titleRu = "Странник земель",
        unlockHintRu = "Задание: Откройте 6 биомов в Классике",
        headColor = Color(0xFF2D8EC4),
        bodyStartColor = Color(0xFF6BC9F2),
        bodyEndColor = Color(0xFF3FB87B),
        glowColor = Color(0x556BC9F2),
        bandColors = listOf(Color(0xFF2D8EC4), Color(0xFF6BC9F2), Color(0xFF3FB87B))
    ),
    WORLD_WALKER(
        id = "world_walker",
        titleRu = "Звезда горизонтов",
        unlockHintRu = "Задание: Откройте 12 биомов в Классике",
        headColor = Color(0xFF624CE0),
        bodyStartColor = Color(0xFF53C9F0),
        bodyEndColor = Color(0xFFF2B84B),
        glowColor = Color(0x6653C9F0),
        bandColors = listOf(Color(0xFF624CE0), Color(0xFF53C9F0), Color(0xFFF2B84B))
    ),
    CROWN_ATLAS(
        id = "crown_atlas",
        titleRu = "Владыка земель",
        unlockHintRu = "Задание: Откройте все 15 биомов",
        headColor = Color(0xFFCC8B1F),
        bodyStartColor = Color(0xFF4AE3B5),
        bodyEndColor = Color(0xFF4A6CF7),
        glowColor = Color(0x77FFE066),
        bandColors = listOf(Color(0xFFFFD54F), Color(0xFF4AE3B5), Color(0xFF4A6CF7), Color(0xFFB77CFF))
    ),
    RELIC_HUNTER(
        id = "relic_hunter",
        titleRu = "Искатель реликвий",
        unlockHintRu = "Задание: Найдите 3 редкие находки",
        headColor = Color(0xFF4F877D),
        bodyStartColor = Color(0xFF83C9BA),
        bodyEndColor = Color(0xFFE3C076),
        glowColor = Color(0x5583C9BA),
        bandColors = listOf(Color(0xFF4F877D), Color(0xFF83C9BA), Color(0xFFE3C076))
    ),
    RUIN_CHRONICLER(
        id = "ruin_chronicler",
        titleRu = "Летописец руин",
        unlockHintRu = "Задание: Найдите 8 редких находок",
        headColor = Color(0xFF596A85),
        bodyStartColor = Color(0xFF7BE8D8),
        bodyEndColor = Color(0xFF323C4D),
        glowColor = Color(0x667BE8D8),
        bandColors = listOf(Color(0xFF596A85), Color(0xFF7BE8D8), Color(0xFF323C4D))
    ),
    LEGEND_MASTER(
        id = "legend_master",
        titleRu = "Мастер легенд",
        unlockHintRu = "Задание: Найдите 12 редких находок",
        headColor = Color(0xFF8C4DE6),
        bodyStartColor = Color(0xFFFFCF5C),
        bodyEndColor = Color(0xFF40D9D0),
        glowColor = Color(0x77FFCF5C),
        bandColors = listOf(Color(0xFF8C4DE6), Color(0xFFFFCF5C), Color(0xFF40D9D0))
    ),
    SERPENT_TITAN(
        id = "serpent_titan",
        titleRu = "Длинный след",
        unlockHintRu = "Задание: Достигните длины 25 в Классике",
        headColor = Color(0xFF1F9E77),
        bodyStartColor = Color(0xFF4CE39C),
        bodyEndColor = Color(0xFF135C45),
        glowColor = Color(0x664CE39C),
        bandColors = listOf(Color(0xFF1F9E77), Color(0xFF4CE39C), Color(0xFF135C45))
    ),
    ORCHARD_GUARD(
        id = "orchard_guard",
        titleRu = "Садовник мира",
        unlockHintRu = "Задание: Соберите 50 яблок",
        headColor = Color(0xFFD94A38),
        bodyStartColor = Color(0xFF66C957),
        bodyEndColor = Color(0xFFF2B63D),
        glowColor = Color(0x5566C957),
        bandColors = listOf(Color(0xFFD94A38), Color(0xFF66C957), Color(0xFFF2B63D))
    ),
    HARVEST_PHOENIX(
        id = "harvest_phoenix",
        titleRu = "Феникс урожая",
        unlockHintRu = "Задание: Соберите 100 яблок",
        headColor = Color(0xFFE63E2E),
        bodyStartColor = Color(0xFFFFAE38),
        bodyEndColor = Color(0xFFFFEB7A),
        glowColor = Color(0x77FFAE38),
        bandColors = listOf(Color(0xFFE63E2E), Color(0xFFFFAE38), Color(0xFFFFEB7A))
    ),
    FOREST_RANGER(
        id = "forest_ranger",
        titleRu = "Лесничий",
        unlockHintRu = "Выживание: Квест «Лесоруб»",
        headColor = Color(0xFF3E8C49),
        bodyStartColor = Color(0xFF8CC95B),
        bodyEndColor = Color(0xFF735133),
        glowColor = Color(0x558CC95B),
        bandColors = listOf(Color(0xFF3E8C49), Color(0xFF8CC95B), Color(0xFF735133))
    ),
    SPORE_GUARD(
        id = "spore_guard",
        titleRu = "Хранитель спор",
        unlockHintRu = "Выживание: Квест «Грибник»",
        headColor = Color(0xFFC94B8B),
        bodyStartColor = Color(0xFFF5A3D0),
        bodyEndColor = Color(0xFF56D4A6),
        glowColor = Color(0x66F5A3D0),
        bandColors = listOf(Color(0xFFC94B8B), Color(0xFFF5A3D0), Color(0xFF56D4A6))
    ),
    HORIZON_SCOUT(
        id = "horizon_scout",
        titleRu = "Разведчик",
        unlockHintRu = "Выживание: Квест «Первооткрыватель»",
        headColor = Color(0xFF28A4BA),
        bodyStartColor = Color(0xFF7AE5D8),
        bodyEndColor = Color(0xFFE6C86E),
        glowColor = Color(0x557AE5D8),
        bandColors = listOf(Color(0xFF28A4BA), Color(0xFF7AE5D8), Color(0xFFE6C86E))
    ),
    FORGE_ARTISAN(
        id = "forge_artisan",
        titleRu = "Кузнец-мастер",
        unlockHintRu = "Выживание: Квест «Мастерская»",
        headColor = Color(0xFF5C6673),
        bodyStartColor = Color(0xFFF28B38),
        bodyEndColor = Color(0xFF363D47),
        glowColor = Color(0x66F28B38),
        bandColors = listOf(Color(0xFF5C6673), Color(0xFFF28B38), Color(0xFF363D47))
    ),
    CAVE_DELVER(
        id = "cave_delver",
        titleRu = "Тень глубин",
        unlockHintRu = "Выживание: Квест «Исследователь глубин»",
        headColor = Color(0xFF2C3E66),
        bodyStartColor = Color(0xFF4BE0DE),
        bodyEndColor = Color(0xFF1A233A),
        glowColor = Color(0x664BE0DE),
        bandColors = listOf(Color(0xFF2C3E66), Color(0xFF4BE0DE), Color(0xFF1A233A))
    ),
    BEAST_TAMER(
        id = "beast_tamer",
        titleRu = "Друг зверей",
        unlockHintRu = "Выживание: Квест «Друг зверей»",
        headColor = Color(0xFFD68836),
        bodyStartColor = Color(0xFFFFD178),
        bodyEndColor = Color(0xFF56B87A),
        glowColor = Color(0x55FFD178),
        bandColors = listOf(Color(0xFFD68836), Color(0xFFFFD178), Color(0xFF56B87A))
    ),
    TREASURE_BARON(
        id = "treasure_baron",
        titleRu = "Кладоискатель",
        unlockHintRu = "Выживание: Квест «Искатель кладов»",
        headColor = Color(0xFFE0A419),
        bodyStartColor = Color(0xFFFFE566),
        bodyEndColor = Color(0xFFBD2E59),
        glowColor = Color(0x77FFE566),
        bandColors = listOf(Color(0xFFE0A419), Color(0xFFFFE566), Color(0xFFBD2E59))
    );

    companion object {
        fun fromId(id: String): SnakeSkin = entries.firstOrNull { it.id == id } ?: MINT
    }
}

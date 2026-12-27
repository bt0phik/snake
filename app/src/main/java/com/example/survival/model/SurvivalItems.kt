package com.example.survival.model

import androidx.compose.ui.graphics.Color

enum class ItemRarity(
    val id: String,
    val titleRu: String,
    val color: Color
) {
    COMMON("common", "Обычный", Color(0xFFDCE4EC)),
    UNCOMMON("uncommon", "Необычный", Color(0xFF66D98A)),
    RARE("rare", "Редкий", Color(0xFF5EB8FF)),
    EPIC("epic", "Эпический", Color(0xFFC47BFF)),
    LEGENDARY("legendary", "Легендарный", Color(0xFFFFC145))
}

enum class ItemCategory(val titleRu: String) {
    RESOURCES("Ресурсы"),
    FOOD("Еда"),
    MATERIALS("Материалы"),
    TOOLS("Инструменты"),
    WEAPONS("Оружие"),
    ARMOR("Броня"),
    ACCESSORIES("Аксессуары"),
    AMULETS("Амулеты"),
    RARE("Редкие"),
    SEEDS("Семена"),
    DECOR("Строительство")
}

enum class WorkstationType(val titleRu: String) {
    HAND("Вручную"),
    WORKBENCH("Верстак"),
    CAMPFIRE("Костёр"),
    FURNACE("Печь"),
    ANVIL("Наковальня")
}

enum class FoodEffectType {
    NONE,
    HASTE_MINING,
    SPEED_BOOST,
    COLD_SHIELD
}

enum class EquipmentGroup(val titleRu: String) {
    ARMOR("Броня"),
    ACCESSORIES("Аксессуары"),
    TOOLS("Инструменты")
}

enum class EquipmentSlot(
    val id: String,
    val titleRu: String,
    val group: EquipmentGroup
) {
    HELMET("helmet", "Шлем", EquipmentGroup.ARMOR),
    CHESTPLATE("chestplate", "Нагрудник", EquipmentGroup.ARMOR),
    BODY_GUARD("body_guard", "Защита тела", EquipmentGroup.ARMOR),
    TAIL_GUARD("tail_guard", "Защита хвоста", EquipmentGroup.ARMOR),

    AMULET_1("amulet_1", "Амулет 1", EquipmentGroup.ACCESSORIES),
    AMULET_2("amulet_2", "Амулет 2", EquipmentGroup.ACCESSORIES),
    RING("ring", "Кольцо", EquipmentGroup.ACCESSORIES),

    MAIN_TOOL("main_tool", "Основной инструмент", EquipmentGroup.TOOLS),
    OFF_TOOL("off_tool", "Доп. инструмент", EquipmentGroup.TOOLS),
    WEAPON("weapon", "Оружие", EquipmentGroup.TOOLS),
    QUICK_ITEM("quick_item", "Быстрый предмет", EquipmentGroup.TOOLS);

    companion object {
        fun fromId(id: String): EquipmentSlot? = entries.firstOrNull { it.id == id }
    }
}

enum class ArmorMaterialTier(val titleRu: String, val trimColor: Color) {
    WOOD("Дерево", Color(0xFF9C6D44)),
    STONE("Камень", Color(0xFF838C96)),
    IRON("Железо", Color(0xFFBCCAD9)),
    CRYSTAL("Кристалл", Color(0xFF4BE6DC)),
    MAGIC("Магия", Color(0xFFC07EFF))
}

data class ItemEquipStats(
    val primarySlot: EquipmentSlot,
    val alternateSlot: EquipmentSlot? = null,
    val armorTier: ArmorMaterialTier? = null,
    val physicalDefense: Float = 0f,     // e.g., 0.08f = 8% physical damage reduction
    val magicDefense: Float = 0f,        // e.g., 0.12f = 12% magic/elemental reduction
    val speedBonus: Float = 0f,          // e.g., -0.04f for stone, +0.04f for magic
    val attackBonus: Float = 0f,         // extra melee damage
    val magicDamageBonus: Float = 0f,    // extra magic damage
    val critBonus: Float = 0f,           // e.g., 0.06f = +6% crit chance
    val miningSpeedBonus: Float = 0f,    // e.g., 0.35f = +35% faster harvest
    val maxHpBonus: Float = 0f,          // extra max HP
    val hpRegenPerSec: Float = 0f,       // passive HP regen per second
    val bonusStatSummaryRu: String = ""
) {
    fun acceptsSlot(slot: EquipmentSlot): Boolean = slot == primarySlot || slot == alternateSlot
}

data class ComputedEquipmentBonuses(
    val physicalDefense: Float = 0f,
    val magicDefense: Float = 0f,
    val speedMultiplier: Float = 1f,
    val attackDamage: Float = 14f,
    val magicDamage: Float = 0f,
    val critChance: Float = 0.12f,
    val miningMultiplier: Float = 1f,
    val maxHpBonus: Float = 0f,
    val hpRegenPerSec: Float = 0f,
    val dominantArmorTier: ArmorMaterialTier? = null,
    val hasLightSource: Boolean = false,
    val hasCompass: Boolean = false,
    val hasColdShield: Boolean = false,
    val hasHeatShield: Boolean = false,
    val hasSporeShield: Boolean = false,
    val hasOreRadar: Boolean = false,
    val discoveryRadiusBonus: Int = 0,
    val rareDropBonus: Float = 0f
)

enum class SurvivalItemType(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val category: ItemCategory,
    val primaryColor: Color,
    val accentColor: Color,
    val maxStack: Int = 64,
    val hungerRestore: Float = 0f,
    val energyRestore: Float = 0f,
    val hpRestore: Float = 0f,
    val growthSegments: Int = 0,
    val foodEffect: FoodEffectType = FoodEffectType.NONE,
    val effectDurationSec: Float = 0f,
    val isPlaceable: Boolean = false,
    val blocksMovement: Boolean = false,
    val isFloorTile: Boolean = false,
    val isWallTile: Boolean = false,
    val isDoorTile: Boolean = false,
    val rarity: ItemRarity = ItemRarity.COMMON,
    val obtainHintRu: String = "Встречается в диком мире или крафтится на базе",
    val coinValue: Int = 4,
    val equipStats: ItemEquipStats? = null
) {
    // --- Resources (Ресурсы) ---
    WOOD("wood", "Древесина", "Крепкое бревно. Основа строительства и крафта.", ItemCategory.RESOURCES, Color(0xFF9C6D44), Color(0xFFC99A6B), coinValue = 3),
    STONE("stone", "Камень", "Прочный дикий камень для блоков, стен и костров.", ItemCategory.RESOURCES, Color(0xFF838C96), Color(0xFFB5BFC9), coinValue = 3),
    COAL("coal", "Уголь", "Горючий минерал для факелов и плавки руды.", ItemCategory.RESOURCES, Color(0xFF2D3138), Color(0xFF5D6573), coinValue = 5),
    IRON_ORE("iron_ore", "Железная руда", "Добывается из богатых жил. Используется для слитков и инструментов.", ItemCategory.RESOURCES, Color(0xFFB57C5A), Color(0xFFE0B499), coinValue = 8),
    CRYSTAL("crystal", "Кристалл", "Светящийся самоцвет из кристальных пещер.", ItemCategory.RESOURCES, Color(0xFF39E6DC), Color(0xFFB5FFF9), coinValue = 12),
    SAND("sand", "Песок", "Тёплый барханный песок из пустыни.", ItemCategory.RESOURCES, Color(0xFFF0C96E), Color(0xFFFFEBA6), coinValue = 2),
    ICE("ice", "Лёд", "Чистый кристальный лёд из северных земель.", ItemCategory.RESOURCES, Color(0xFF7FD5FA), Color(0xFFD6F4FF), coinValue = 4),
    CACTUS_WOOD("cactus_wood", "Кактусовая древесина", "Плотная пустынная древесина.", ItemCategory.RESOURCES, Color(0xFF58A666), Color(0xFF8CD498), coinValue = 5),
    MAGIC_WOOD("magic_wood", "Магическая древесина", "Сияющее дерево из Зачарованного леса.", ItemCategory.RESOURCES, Color(0xFF8A54D6), Color(0xFFCDA8FF), coinValue = 9),
    MUSHROOM_WOOD("mushroom_wood", "Грибная древесина", "Губчатая лёгкая древесина гигантских грибов.", ItemCategory.RESOURCES, Color(0xFFDF68AB), Color(0xFFFFB8E2), coinValue = 6),
    SWAMP_WOOD("swamp_wood", "Болотная древесина", "Вязкое тёмно-зелёное дерево с болот.", ItemCategory.RESOURCES, Color(0xFF4C7350), Color(0xFF84AD77), coinValue = 5),
    DARK_WOOD("dark_wood", "Тёмная древесина", "Сумрачная твёрдая древесина тёмных пустошей.", ItemCategory.RESOURCES, Color(0xFF423E3B), Color(0xFF827C78), coinValue = 8),
    DARK_STONE("dark_stone", "Тёмный сланец", "Холодный мрачный камень с тёмных пустошей.", ItemCategory.RESOURCES, Color(0xFF2E333B), Color(0xFF5D6675), coinValue = 6),
    PALE_ROOT("pale_root", "Бледный корень", "Крепкий сухой корень мрачных пустошей. Хорошее топливо и зелье.", ItemCategory.MATERIALS, Color(0xFF7D7872), Color(0xFFC4BDB5), coinValue = 6),
    LAVENDER_WOOD("lavender_wood", "Лавандовая древесина", "Ароматная сиреневая древесина лавандовых полей.", ItemCategory.RESOURCES, Color(0xFF8D68B8), Color(0xFFD6BFFF), coinValue = 6),
    SAKURA_WOOD("sakura_wood", "Древесина сакуры", "Нежная розовая древесина цветущей вишни.", ItemCategory.RESOURCES, Color(0xFFD9789E), Color(0xFFFFC7DF), coinValue = 7),
    HONEY_WOOD("honey_wood", "Медовая древесина", "Золотистая смолистая древесина из медовых рощ.", ItemCategory.RESOURCES, Color(0xFFE09F34), Color(0xFFFFDE7D), coinValue = 7),
    CORAL_WOOD("coral_wood", "Коралловое дерево", "Закалённый морской коралл для ярких построек.", ItemCategory.RESOURCES, Color(0xFFE86684), Color(0xFF8AEFFF), coinValue = 8),
    FROST_WOOD("frost_wood", "Морозная древесина", "Крепкая хвойная древесина ледяных равнин.", ItemCategory.RESOURCES, Color(0xFF5C899C), Color(0xFFC4EEFF), coinValue = 6),
    ASH_WOOD("ash_wood", "Пепельная древесина", "Обугленная, но огнеупорная древесина вулканов.", ItemCategory.RESOURCES, Color(0xFF524448), Color(0xFFFF8F52), coinValue = 8),
    AUTUMN_WOOD("autumn_wood", "Осенняя древесина", "Тёплая багряно-золотая древесина клёна.", ItemCategory.RESOURCES, Color(0xFFC25C36), Color(0xFFF2AA5E), coinValue = 5),
    OBSIDIAN("obsidian", "Вулканический базальт", "Чёрный закалённый камень с искрами жара.", ItemCategory.RESOURCES, Color(0xFF28201E), Color(0xFFFF7A3B), coinValue = 14),
    FIRE_CRYSTAL("fire_crystal", "Огненный кристалл", "Пылающий кристалл из Огненных земель и катакомб.", ItemCategory.RESOURCES, Color(0xFFFF6833), Color(0xFFFFBE78), coinValue = 14),
    SOLAR_CRYSTAL("solar_crystal", "Солнечный кристалл", "Тёплый светящийся минерал пустынь и сот.", ItemCategory.RESOURCES, Color(0xFFF7B928), Color(0xFFFFF0A1), coinValue = 13),
    FROST_CRYSTAL("frost_crystal", "Снежный кристалл", "Морозный кристалл ледяных земель.", ItemCategory.RESOURCES, Color(0xFF4EB4F0), Color(0xFFC4EEFF), coinValue = 12),
    GLOW_SPORE("glow_spore", "Светящиеся споры", "Мягко светящиеся споры грибных пустошей и подземелий.", ItemCategory.RESOURCES, Color(0xFFF285D0), Color(0xFFFFD6F4), coinValue = 8),
    MUSHROOM_FIBER("mushroom_fiber", "Грибные волокна", "Гибкие волокна для тёплых блюд и тканей.", ItemCategory.RESOURCES, Color(0xFFC98FD6), Color(0xFFF0D4F7), coinValue = 6),
    ANIMAL_WOOL("animal_wool", "Пушистая шерсть", "Мягкий ресурс от приручённых зверьков базы.", ItemCategory.RESOURCES, Color(0xFFF7F2E8), Color(0xFFFFFFFF), coinValue = 10),
    HONEYCOMB("honeycomb", "Медовые соты", "Золотистые соты, собранные в медовых полях (+14 голод, +12 HP).", ItemCategory.FOOD, Color(0xFFF2AE2E), Color(0xFFFFF099), hungerRestore = 14f, energyRestore = 16f, hpRestore = 12f, obtainHintRu = "Медовые поля (ульи и соты)", coinValue = 11),
    BEESWAX("beeswax", "Пчелиный воск", "Плотный золотистый воск для свечей, янтарных полов и ремесла.", ItemCategory.MATERIALS, Color(0xFFE8A42A), Color(0xFFFFE58F), obtainHintRu = "Медовые поля", coinValue = 9),
    ROYAL_NECTAR("royal_nectar", "Маточный нектар", "Драгоценный эликсир цветов (+28 HP, +35 эн., ускорение).", ItemCategory.FOOD, Color(0xFFFFC145), Color(0xFFFF8AA8), hungerRestore = 22f, energyRestore = 35f, hpRestore = 28f, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 20f, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Нектарные цветы Медовых полей", coinValue = 18),

    // --- Materials (Материалы) ---
    IRON_INGOT("iron_ingot", "Железный слиток", "Выплавленное железо для прочных сундуков, кирок и брони.", ItemCategory.MATERIALS, Color(0xFF9EB0C4), Color(0xFFDDE7F2), coinValue = 14),
    IRON_PLATES("iron_plates", "Кованые пластины", "Прочные металлические пластины, откованные на наковальне.", ItemCategory.MATERIALS, Color(0xFF7D90A8), Color(0xFFD4E2F0), coinValue = 20),
    MAGIC_ESSENCE("magic_essence", "Эссенция магии", "Концентрированная магия леса и подземелий.", ItemCategory.MATERIALS, Color(0xFFB36BFF), Color(0xFFEBD4FF), coinValue = 16),
    ENERGY_SHARD("energy_shard", "Энергетический осколок", "Искрящийся осколок из глубин подземелий.", ItemCategory.MATERIALS, Color(0xFF36F2D6), Color(0xFFC2FFF5), coinValue = 18),
    HEAT_MATERIAL("heat_material", "Жаростойкий сплав", "Редкий термостойкий материал катакомб.", ItemCategory.MATERIALS, Color(0xFFE05936), Color(0xFFFFA87D), coinValue = 15),
    FLOWER_DYE("flower_dye", "Цветочный краситель", "Яркий пигмент из лепестков для декора и украшений.", ItemCategory.MATERIALS, Color(0xFFFF7AA8), Color(0xFFFFD66B), coinValue = 6),

    // --- Food & Apples (Еда и быстрые предметы) ---
    RED_APPLE("surv_red_apple", "Красное яблоко", "Обычное яблоко: +3 к длине змейки, +18 голод, +12 HP.", ItemCategory.FOOD, Color(0xFFEB5E5E), Color(0xFFFFA6A6), hungerRestore = 18f, energyRestore = 10f, hpRestore = 12f, growthSegments = 3, coinValue = 5, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +12 HP, +3 длины")),
    GOLDEN_APPLE("surv_golden_apple", "Золотое яблоко", "Золотое яблоко: +6 к длине змейки, +35 голод, +30 HP и ускорение.", ItemCategory.FOOD, Color(0xFFF5BE3B), Color(0xFFFFF0A1), hungerRestore = 35f, energyRestore = 30f, hpRestore = 30f, growthSegments = 6, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 18f, coinValue = 18, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +30 HP, ускорение")),
    MAGIC_APPLE("surv_magic_apple", "Магическое яблоко", "Магическое яблоко: +8 к длине змейки, +35 энергии и быстрая добыча.", ItemCategory.FOOD, Color(0xFFB16BFF), Color(0xFFF0D4FF), hungerRestore = 30f, energyRestore = 35f, hpRestore = 25f, growthSegments = 8, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 22f, coinValue = 24, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +8 длины, быстрая добыча")),
    RAINBOW_APPLE("surv_rainbow_apple", "Радужное яблоко", "Редкое радужное яблоко: +12 к длине змейки, полное восстановление!", ItemCategory.FOOD, Color(0xFFFF66B8), Color(0xFF70F5FF), hungerRestore = 60f, energyRestore = 60f, hpRestore = 50f, growthSegments = 12, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 28f, coinValue = 40, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +50 HP, +12 длины")),
    MUSHROOM("surv_mushroom", "Лесной гриб", "Сырой гриб (+12 голод, +6 энергия).", ItemCategory.FOOD, Color(0xFFD47B4A), Color(0xFFF5D8BA), hungerRestore = 12f, energyRestore = 6f, coinValue = 4),
    GLOW_MUSHROOM("surv_glow_mushroom", "Светящийся гриб", "Волшебный гриб (+16 голод, +14 энергия, ускорение добычи).", ItemCategory.FOOD, Color(0xFFE074D8), Color(0xFFFFCCF8), hungerRestore = 16f, energyRestore = 14f, hpRestore = 8f, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 15f, coinValue = 9),
    BERRY("surv_berry", "Лесные ягоды", "Спелые ягоды с кустов (+14 голод, +10 энергия, +6 HP).", ItemCategory.FOOD, Color(0xFFE34F73), Color(0xFFFFA3BA), hungerRestore = 14f, energyRestore = 10f, hpRestore = 6f, coinValue = 3, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +14 голод, +6 HP")),
    CARROT("surv_carrot", "Морковь", "Хрустящая морковь — любят кролики! (+16 голод, +10 энергия).", ItemCategory.FOOD, Color(0xFFF58831), Color(0xFF66BA7E), hungerRestore = 16f, energyRestore = 10f, coinValue = 4),
    BLUEBERRY("surv_blueberry", "Черника", "Ароматная черника (+15 голод, +15 энергия, +6 HP).", ItemCategory.FOOD, Color(0xFF4F7CE6), Color(0xFF9EC0FF), hungerRestore = 15f, energyRestore = 15f, hpRestore = 6f, coinValue = 5),
    FOREST_FRUIT("surv_forest_fruit", "Лесной плод", "Питательный лесной фрукт (+22 голод, +14 энергия, +10 HP).", ItemCategory.FOOD, Color(0xFF6BC47D), Color(0xFFC2F5CC), hungerRestore = 22f, energyRestore = 14f, hpRestore = 10f, coinValue = 6),
    MAGIC_FRUIT("surv_magic_fruit", "Магический фрукт", "Редкий плод: +4 к длине змейки, +25 голод и ускорение.", ItemCategory.FOOD, Color(0xFFB16BFF), Color(0xFFF0D4FF), hungerRestore = 25f, energyRestore = 25f, hpRestore = 15f, growthSegments = 4, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 20f, coinValue = 14),
    DRIED_MUSHROOMS("dried_mushrooms", "Сушёные грибы", "Приготовлены на костре (+32 голод, +22 энергия, быстрая добыча).", ItemCategory.FOOD, Color(0xFFB56E45), Color(0xFFEAD2B5), hungerRestore = 32f, energyRestore = 22f, hpRestore = 15f, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 25f, coinValue = 12, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +32 голод, добыча")),
    BERRY_PIE("berry_pie", "Ягодный пирог", "Тёплый сладкий пирог с костра (+45 голод, +35 энергия, ускорение).", ItemCategory.FOOD, Color(0xFFD96452), Color(0xFFFFD580), hungerRestore = 45f, energyRestore = 35f, hpRestore = 25f, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 30f, coinValue = 18, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +45 голод, +25 HP")),
    MUSHROOM_SOUP("mushroom_soup", "Грибной суп", "Согревающий суп (+40 голод, +40 энергия, защита от холода).", ItemCategory.FOOD, Color(0xFFE09F4B), Color(0xFFFFE7AD), hungerRestore = 40f, energyRestore = 40f, hpRestore = 25f, foodEffect = FoodEffectType.COLD_SHIELD, effectDurationSec = 45f, coinValue = 18),
    FRUIT_SALAD("fruit_salad", "Фруктовый салат", "Витаминное блюдо (+36 голод, +45 энергия, быстрая добыча).", ItemCategory.FOOD, Color(0xFF5CE092), Color(0xFFFF8AA8), hungerRestore = 36f, energyRestore = 45f, hpRestore = 22f, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 35f, coinValue = 16),
    HONEY_TREAT("honey_treat", "Медовый пирожок", "Ароматное угощение из сот и ягод (+42 HP, +48 голод, +8% урон/скорость).", ItemCategory.FOOD, Color(0xFFF5B82E), Color(0xFFFFF3B0), hungerRestore = 48f, energyRestore = 42f, hpRestore = 42f, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 36f, rarity = ItemRarity.UNCOMMON, coinValue = 22, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +42 HP, рывок")),
    HEALING_POTION("healing_potion", "Зелье восстановления", "Мгновенно лечит +60 здоровья и +35 энергии в бою и подземельях.", ItemCategory.FOOD, Color(0xFFE84F74), Color(0xFFFFCFE0), maxStack = 16, energyRestore = 35f, hpRestore = 60f, coinValue = 22, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +60 HP, +35 эн.")),
    VOID_APPLE("void_apple", "Яблоко пустоты", "Мрачный плод Тёмных пустошей: +5 к длине, +30 голод, +28 HP.", ItemCategory.FOOD, Color(0xFF6B7F9E), Color(0xFFD6E3FA), hungerRestore = 30f, energyRestore = 24f, hpRestore = 28f, growthSegments = 5, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Тёмные пустоши", coinValue = 22),
    FROST_APPLE("frost_apple", "Ледяное яблоко", "Хрустящий северный плод: +4 к длине, +22 HP и защита от холода.", ItemCategory.FOOD, Color(0xFF53BCEB), Color(0xFFC4EEFF), hungerRestore = 24f, energyRestore = 20f, hpRestore = 22f, growthSegments = 4, foodEffect = FoodEffectType.COLD_SHIELD, effectDurationSec = 20f, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Ледяные земли", coinValue = 18),
    CRYSTAL_APPLE("crystal_apple", "Кристальное яблоко", "Самоцветный плод пещер: +6 к длине, +28 HP и ускорение добычи.", ItemCategory.FOOD, Color(0xFF39E6DC), Color(0xFFC2FFF9), hungerRestore = 26f, energyRestore = 30f, hpRestore = 28f, growthSegments = 6, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 22f, rarity = ItemRarity.RARE, obtainHintRu = "Кристальные пещеры", coinValue = 24),
    SWAMP_FRUIT("swamp_fruit", "Болотный плод", "Редкий плод топей: +4 к длине, +24 голод и +18 HP.", ItemCategory.FOOD, Color(0xFF8FD93F), Color(0xFFD9FF9E), hungerRestore = 24f, energyRestore = 18f, hpRestore = 18f, growthSegments = 4, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Токсичные болота", coinValue = 16),
    FIRE_APPLE("fire_apple", "Огненное яблоко", "Пылающий плод вулканов: +5 к длине, +26 HP и рывок скорости.", ItemCategory.FOOD, Color(0xFFFF6833), Color(0xFFFFCA7A), hungerRestore = 28f, energyRestore = 26f, hpRestore = 26f, growthSegments = 5, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 18f, rarity = ItemRarity.RARE, obtainHintRu = "Огненные земли", coinValue = 24),
    SKY_FRUIT("sky_fruit", "Небесный плод", "Воздушный плод облачных островов: +6 к длине, +34 HP и лёгкий рывок.", ItemCategory.FOOD, Color(0xFF6BF2E3), Color(0xFFFFFFFF), hungerRestore = 30f, energyRestore = 35f, hpRestore = 34f, growthSegments = 6, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 22f, rarity = ItemRarity.RARE, obtainHintRu = "Небесные острова", coinValue = 28),

    // --- Tools (Инструменты) ---
    WOOD_PICK("wood_pick", "Кирка", "Ускоряет добычу руд и камней (+35%), даёт +4 к удару.", ItemCategory.TOOLS, Color(0xFF9C7248), Color(0xFFB8C4D0), maxStack = 1, coinValue = 15, equipStats = ItemEquipStats(EquipmentSlot.MAIN_TOOL, EquipmentSlot.OFF_TOOL, attackBonus = 4f, miningSpeedBonus = 0.35f, bonusStatSummaryRu = "+35% скорость добычи, +4 урон")),
    ADVANCED_PICKAXE("advanced_pickaxe", "Улучшенная кирка", "Мощная кристалльная кирка: ускоряет всю добычу (+90%) и +10 урона.", ItemCategory.TOOLS, Color(0xFF39E6DC), Color(0xFFE6FFF9), maxStack = 1, coinValue = 42, equipStats = ItemEquipStats(EquipmentSlot.MAIN_TOOL, EquipmentSlot.OFF_TOOL, attackBonus = 10f, miningSpeedBonus = 0.90f, bonusStatSummaryRu = "+90% скорость добычи, +10 урон")),

    // --- Weapons (Оружие) ---
    WOOD_SPEAR("wood_spear", "Деревянное копьё", "Лёгкое копьё: +12 к урону и +4% крита.", ItemCategory.WEAPONS, Color(0xFFA6784E), Color(0xFFE8C9A0), maxStack = 1, coinValue = 10, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 12f, critBonus = 0.04f, bonusStatSummaryRu = "+12 урон, +4% крит")),
    IRON_SPEAR("iron_spear", "Охранное копьё", "Надёжное железное оружие: +24 к урону и +8% шанса крита.", ItemCategory.WEAPONS, Color(0xFF7D90A8), Color(0xFFE2ECF7), maxStack = 1, coinValue = 24, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 24f, critBonus = 0.08f, bonusStatSummaryRu = "+24 урон, +8% крит")),
    CRYSTAL_BLADE("crystal_blade", "Кристальный клинок", "Редкое оружие из пещер: +28 физ. и +16 маг. урона, +12% крита.", ItemCategory.WEAPONS, Color(0xFF39E6DC), Color(0xFFE6FFF9), maxStack = 1, coinValue = 46, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 28f, magicDamageBonus = 16f, critBonus = 0.12f, bonusStatSummaryRu = "+28 физ., +16 маг. урон, +12% крит")),

    // --- Wooden Armor Set (Деревянная броня) ---
    WOOD_HELMET("wood_helmet", "Деревянный шлем", "Лёгкий шлем из древесины (+5% защита, +5 HP).", ItemCategory.ARMOR, Color(0xFF9E6E43), Color(0xFFD6AE82), maxStack = 1, coinValue = 10, equipStats = ItemEquipStats(EquipmentSlot.HELMET, armorTier = ArmorMaterialTier.WOOD, physicalDefense = 0.05f, maxHpBonus = 5f, bonusStatSummaryRu = "+5% защ., +5 HP")),
    WOOD_CHESTPLATE("wood_chestplate", "Деревянный нагрудник", "Деревянная кираса (+7% защита, +10 HP).", ItemCategory.ARMOR, Color(0xFF8C5F37), Color(0xFFC99D70), maxStack = 1, coinValue = 14, equipStats = ItemEquipStats(EquipmentSlot.CHESTPLATE, armorTier = ArmorMaterialTier.WOOD, physicalDefense = 0.07f, maxHpBonus = 10f, bonusStatSummaryRu = "+7% защ., +10 HP")),
    WOOD_BODY_GUARD("wood_body_guard", "Деревянные щитки", "Защита корпуса из дощечек (+5% защита, +5 HP).", ItemCategory.ARMOR, Color(0xFFA8774A), Color(0xFFE0BA90), maxStack = 1, coinValue = 12, equipStats = ItemEquipStats(EquipmentSlot.BODY_GUARD, armorTier = ArmorMaterialTier.WOOD, physicalDefense = 0.05f, maxHpBonus = 5f, bonusStatSummaryRu = "+5% защ., +5 HP")),
    WOOD_TAIL_GUARD("wood_tail_guard", "Деревянный нахвостник", "Лёгкий щиток для хвоста (+4% защита, +2% скор.).", ItemCategory.ARMOR, Color(0xFFB38354), Color(0xFFE8C8A0), maxStack = 1, coinValue = 10, equipStats = ItemEquipStats(EquipmentSlot.TAIL_GUARD, armorTier = ArmorMaterialTier.WOOD, physicalDefense = 0.04f, speedBonus = 0.02f, bonusStatSummaryRu = "+4% защ., +2% скорость")),

    // --- Stone Armor Set (Каменная броня — прочнее, чуть замедляет) ---
    STONE_HELMET("stone_helmet", "Каменный шлем", "Тяжёлый шлем из камня (+9% защита, -3% скор.).", ItemCategory.ARMOR, Color(0xFF7B8591), Color(0xFFB5BFC9), maxStack = 1, coinValue = 15, equipStats = ItemEquipStats(EquipmentSlot.HELMET, armorTier = ArmorMaterialTier.STONE, physicalDefense = 0.09f, speedBonus = -0.03f, maxHpBonus = 10f, bonusStatSummaryRu = "+9% защ., +10 HP, -3% скор.")),
    STONE_CHESTPLATE("stone_chestplate", "Каменный нагрудник", "Массивная каменная броня (+12% защита, +15 HP, -4% скор.).", ItemCategory.ARMOR, Color(0xFF6B7480), Color(0xFFA5B0BC), maxStack = 1, coinValue = 20, equipStats = ItemEquipStats(EquipmentSlot.CHESTPLATE, armorTier = ArmorMaterialTier.STONE, physicalDefense = 0.12f, speedBonus = -0.04f, maxHpBonus = 15f, bonusStatSummaryRu = "+12% защ., +15 HP, -4% скор.")),
    STONE_BODY_GUARD("stone_body_guard", "Каменная защита тела", "Каменные пластины для тела (+9% защита, -3% скор.).", ItemCategory.ARMOR, Color(0xFF838C96), Color(0xFFC2CCD6), maxStack = 1, coinValue = 16, equipStats = ItemEquipStats(EquipmentSlot.BODY_GUARD, armorTier = ArmorMaterialTier.STONE, physicalDefense = 0.09f, speedBonus = -0.03f, maxHpBonus = 10f, bonusStatSummaryRu = "+9% защ., +10 HP, -3% скор.")),
    STONE_TAIL_GUARD("stone_tail_guard", "Каменная защита хвоста", "Тяжёлый щиток хвоста (+7% защита, -2% скор.).", ItemCategory.ARMOR, Color(0xFF727B87), Color(0xFFB5BFC9), maxStack = 1, coinValue = 14, equipStats = ItemEquipStats(EquipmentSlot.TAIL_GUARD, armorTier = ArmorMaterialTier.STONE, physicalDefense = 0.07f, speedBonus = -0.02f, maxHpBonus = 5f, bonusStatSummaryRu = "+7% защ., +5 HP, -2% скор.")),

    // --- Iron Armor Set (Железная броня — высокая защита от обычных атак) ---
    IRON_HELMET("iron_helmet", "Железный шлем", "Кованый шлем: +13% физ. защита, +15 HP.", ItemCategory.ARMOR, Color(0xFF8B9EB3), Color(0xFFE2ECF7), maxStack = 1, coinValue = 26, equipStats = ItemEquipStats(EquipmentSlot.HELMET, armorTier = ArmorMaterialTier.IRON, physicalDefense = 0.13f, magicDefense = 0.04f, maxHpBonus = 15f, bonusStatSummaryRu = "+13% физ., +4% маг., +15 HP")),
    IRON_CHESTPLATE("iron_chestplate", "Железный нагрудник", "Крепкая железная кираса: +16% физ. защита, +25 HP.", ItemCategory.ARMOR, Color(0xFF76889E), Color(0xFFD6E3F0), maxStack = 1, coinValue = 34, equipStats = ItemEquipStats(EquipmentSlot.CHESTPLATE, armorTier = ArmorMaterialTier.IRON, physicalDefense = 0.16f, magicDefense = 0.05f, maxHpBonus = 25f, bonusStatSummaryRu = "+16% физ., +5% маг., +25 HP")),
    IRON_BODY_GUARD("iron_body_guard", "Железная защита тела", "Стальные сегментные щитки: +12% физ. защита, +15 HP.", ItemCategory.ARMOR, Color(0xFF96A9BF), Color(0xFFEAF2FA), maxStack = 1, coinValue = 28, equipStats = ItemEquipStats(EquipmentSlot.BODY_GUARD, armorTier = ArmorMaterialTier.IRON, physicalDefense = 0.12f, magicDefense = 0.04f, maxHpBonus = 15f, bonusStatSummaryRu = "+12% физ., +15 HP")),
    IRON_TAIL_GUARD("iron_tail_guard", "Железная защита хвоста", "Боевой щиток хвоста: +10% физ. защита, +4 урон.", ItemCategory.ARMOR, Color(0xFF8093A8), Color(0xFFD6E3F0), maxStack = 1, coinValue = 24, equipStats = ItemEquipStats(EquipmentSlot.TAIL_GUARD, armorTier = ArmorMaterialTier.IRON, physicalDefense = 0.10f, attackBonus = 4f, maxHpBonus = 10f, bonusStatSummaryRu = "+10% физ., +4 урон, +10 HP")),

    // --- Crystal Armor Set (Кристальная броня — мощная защита от магии) ---
    CRYSTAL_HELMET("crystal_helmet", "Кристальный шлем", "Сияющий шлем: +16% маг. защита, +10% физ., +15 HP.", ItemCategory.ARMOR, Color(0xFF28B8B0), Color(0xFFBAF9F5), maxStack = 1, coinValue = 40, equipStats = ItemEquipStats(EquipmentSlot.HELMET, armorTier = ArmorMaterialTier.CRYSTAL, physicalDefense = 0.10f, magicDefense = 0.16f, maxHpBonus = 15f, bonusStatSummaryRu = "+16% маг., +10% физ., +15 HP")),
    CRYSTAL_CHESTPLATE("crystal_chestplate", "Кристальный нагрудник", "Непробиваемый панцирь: +20% маг. защита, +13% физ., +25 HP.", ItemCategory.ARMOR, Color(0xFF1F9E98), Color(0xFFA8F7F2), maxStack = 1, coinValue = 48, equipStats = ItemEquipStats(EquipmentSlot.CHESTPLATE, armorTier = ArmorMaterialTier.CRYSTAL, physicalDefense = 0.13f, magicDefense = 0.20f, maxHpBonus = 25f, bonusStatSummaryRu = "+20% маг., +13% физ., +25 HP")),
    CRYSTAL_BODY_GUARD("crystal_body_guard", "Кристальная защита тела", "Переливчатые щитки: +15% маг. защита, +10% физ.", ItemCategory.ARMOR, Color(0xFF39E6DC), Color(0xFFD8FFFC), maxStack = 1, coinValue = 42, equipStats = ItemEquipStats(EquipmentSlot.BODY_GUARD, armorTier = ArmorMaterialTier.CRYSTAL, physicalDefense = 0.10f, magicDefense = 0.15f, maxHpBonus = 15f, bonusStatSummaryRu = "+15% маг., +10% физ., +15 HP")),
    CRYSTAL_TAIL_GUARD("crystal_tail_guard", "Кристальная защита хвоста", "Резонансный хвост: +13% маг. защита, +6 маг. урон.", ItemCategory.ARMOR, Color(0xFF2DC7C0), Color(0xFFC2FFF9), maxStack = 1, coinValue = 36, equipStats = ItemEquipStats(EquipmentSlot.TAIL_GUARD, armorTier = ArmorMaterialTier.CRYSTAL, physicalDefense = 0.08f, magicDefense = 0.13f, magicDamageBonus = 6f, bonusStatSummaryRu = "+13% маг., +6 маг. урон")),

    // --- Magic Armor Set (Магическая броня — особые бонусы скорости, магии и крита) ---
    MAGIC_HELMET("magic_helmet", "Магический венец", "Чародейская защита: +12% защ., +14% маг., +5% крит.", ItemCategory.ARMOR, Color(0xFF8C4DE0), Color(0xFFF0D4FF), maxStack = 1, coinValue = 48, equipStats = ItemEquipStats(EquipmentSlot.HELMET, armorTier = ArmorMaterialTier.MAGIC, physicalDefense = 0.12f, magicDefense = 0.14f, critBonus = 0.05f, maxHpBonus = 20f, bonusStatSummaryRu = "+12% физ., +14% маг., +5% крит")),
    MAGIC_CHESTPLATE("magic_chestplate", "Магическая мантия", "Древний покров: +15% защ., +16% маг., +8 маг. урона, +30 HP.", ItemCategory.ARMOR, Color(0xFF753BC4), Color(0xFFE3B8FF), maxStack = 1, coinValue = 58, equipStats = ItemEquipStats(EquipmentSlot.CHESTPLATE, armorTier = ArmorMaterialTier.MAGIC, physicalDefense = 0.15f, magicDefense = 0.16f, magicDamageBonus = 8f, maxHpBonus = 30f, bonusStatSummaryRu = "+15% защ., +16% маг., +8 маг. урон")),
    MAGIC_BODY_GUARD("magic_body_guard", "Магическая защита тела", "Чары леса: +11% защ., +12% маг., +6% скорость, +15% добыча.", ItemCategory.ARMOR, Color(0xFFA066F2), Color(0xFFF5E3FF), maxStack = 1, coinValue = 50, equipStats = ItemEquipStats(EquipmentSlot.BODY_GUARD, armorTier = ArmorMaterialTier.MAGIC, physicalDefense = 0.11f, magicDefense = 0.12f, speedBonus = 0.06f, miningSpeedBonus = 0.15f, maxHpBonus = 15f, bonusStatSummaryRu = "+11% защ., +6% скор., +15% доб.")),
    MAGIC_TAIL_GUARD("magic_tail_guard", "Магический нахвостник", "Ускоряет движение (+8% скор.), +6% крит, +10% маг. защ.", ItemCategory.ARMOR, Color(0xFFB37FFF), Color(0xFFFFFFFF), maxStack = 1, coinValue = 44, equipStats = ItemEquipStats(EquipmentSlot.TAIL_GUARD, armorTier = ArmorMaterialTier.MAGIC, physicalDefense = 0.09f, magicDefense = 0.10f, speedBonus = 0.08f, critBonus = 0.06f, bonusStatSummaryRu = "+8% скорость, +6% крит, +10% маг.")),

    // --- Dungeon-Exclusive Materials & Biome Resources ---
    MINERS_BRASS("miners_brass", "Шахтёрская латунь", "Прочный сплав, добываемый только в Заброшенных шахтах.", ItemCategory.MATERIALS, Color(0xFFD4A039), Color(0xFFFFEAA1), rarity = ItemRarity.UNCOMMON, obtainHintRu = "Заброшенная шахта (сундуки и босс)", coinValue = 22),
    ABYSS_SPORE("abyss_spore", "Глубинная спора", "Биолюминесцентная спора из глубин Грибного подземелья.", ItemCategory.MATERIALS, Color(0xFFE84FB8), Color(0xFFFFCCF8), rarity = ItemRarity.RARE, obtainHintRu = "Грибное подземелье", coinValue = 26),
    PRISM_SHARD("prism_shard", "Призматический осколок", "Идеально чистый кристалл, преломляющий лучи.", ItemCategory.MATERIALS, Color(0xFF4BE6DC), Color(0xFFFFFFFF), rarity = ItemRarity.RARE, obtainHintRu = "Кристальный лабиринт", coinValue = 30),
    RUNE_TABLET("rune_tablet", "Рунная скрижаль", "Древняя плита с высеченными символами силы.", ItemCategory.MATERIALS, Color(0xFF566378), Color(0xFFFFD54F), rarity = ItemRarity.EPIC, obtainHintRu = "Древние руины (головоломки и босс)", coinValue = 34),
    EMBER_CORE("ember_core", "Пылающее ядро", "Раскалённый артефакт из Огненных катакомб.", ItemCategory.MATERIALS, Color(0xFFE84626), Color(0xFFFFD15C), rarity = ItemRarity.EPIC, obtainHintRu = "Огненные катакомбы", coinValue = 36),

    // --- Weapons (Dungeon & Tiered) ---
    MINER_HAMMER("miner_hammer", "Молот рудокопа", "Дробит камень на +65% быстрее и наносит +26 урона.", ItemCategory.WEAPONS, Color(0xFFD4A039), Color(0xFF8C6239), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Крафт из Шахтёрской латуни или награда шахты", coinValue = 42, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 26f, miningSpeedBonus = 0.65f, critBonus = 0.08f, bonusStatSummaryRu = "+26 урон, +65% добыча")),
    SPORE_STAFF("spore_staff", "Посох мицелия", "Выпускает волны спор: +20 физ., +24 маг. урона и +10% крит.", ItemCategory.WEAPONS, Color(0xFF9C468B), Color(0xFFFFA8E4), maxStack = 1, rarity = ItemRarity.EPIC, obtainHintRu = "Грибное подземелье / крафт", coinValue = 54, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 20f, magicDamageBonus = 24f, critBonus = 0.10f, bonusStatSummaryRu = "+20 физ., +24 маг. урон, +10% крит")),
    INFERNO_BLADE("inferno_blade", "Клинок инферно", "Легендарный огненный меч: +38 физ., +22 маг. урона, +14% крита.", ItemCategory.WEAPONS, Color(0xFFE03E26), Color(0xFFFFE57F), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Огненные катакомбы / Пылающее ядро", coinValue = 75, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 38f, magicDamageBonus = 22f, critBonus = 0.14f, bonusStatSummaryRu = "+38 физ., +22 маг. урон, +14% крит")),

    // --- Terraria-Style Accessories & Amulets ---
    EXPLORER_AMULET("explorer_amulet", "Амулет исследователя", "Расширяет обзор карты (+6 тайлов) и +4% к скорости.", ItemCategory.AMULETS, Color(0xFF39C9B8), Color(0xFFB8FFF6), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Сундуки, торговец и крафт", coinValue = 45, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, speedBonus = 0.04f, bonusStatSummaryRu = "+6 обзор карты, +4% скорость")),
    PROTECTIVE_AMULET("protective_amulet", "Защитный амулет", "Снижает получаемый физ. и маг. урон на 18%, даёт +15 HP.", ItemCategory.AMULETS, Color(0xFFE8A838), Color(0xFFFFF0C2), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Сундуки, торговец и крафт", coinValue = 48, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, physicalDefense = 0.18f, magicDefense = 0.18f, maxHpBonus = 15f, bonusStatSummaryRu = "+18% защ., +18% маг., +15 HP")),
    FOREST_TALISMAN("forest_talisman", "Лесной талисман", "Увеличивает шанс найти редкие семена (+30%) и +20% скорость добычи.", ItemCategory.AMULETS, Color(0xFF52B870), Color(0xFFC2FFD4), maxStack = 1, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Лесные сундуки и структуры", coinValue = 45, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, miningSpeedBonus = 0.20f, bonusStatSummaryRu = "+30% редкие находки, +20% доб.")),
    ICE_STONE("ice_stone", "Ледяной камень", "Защита от холода бурь и +14% защиты от огня/магии.", ItemCategory.AMULETS, Color(0xFF5DC4F5), Color(0xFFE3F7FF), maxStack = 1, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Ледяные земли и сундуки", coinValue = 40, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, magicDefense = 0.14f, bonusStatSummaryRu = "Защита от холода, +14% маг. защ.")),
    IRON_RING("iron_ring", "Кольцо бойца", "Увеличивает силу удара (+8 урон) и шанс крита (+6%).", ItemCategory.ACCESSORIES, Color(0xFF9EB0C4), Color(0xFFFFD54F), maxStack = 1, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Крафт на верстаке", coinValue = 30, equipStats = ItemEquipStats(EquipmentSlot.RING, attackBonus = 8f, critBonus = 0.06f, bonusStatSummaryRu = "+8 урон, +6% крит")),
    MAGIC_RING("magic_ring", "Магическое кольцо", "Даёт +10 маг. урона, +8% крит и +5% скорости.", ItemCategory.ACCESSORIES, Color(0xFFB36BFF), Color(0xFF70F5FF), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Крафт на верстаке", coinValue = 46, equipStats = ItemEquipStats(EquipmentSlot.RING, magicDamageBonus = 10f, critBonus = 0.08f, speedBonus = 0.05f, bonusStatSummaryRu = "+10 маг. урон, +8% крит, +5% скор.")),
    SWIFTNESS_BOOTS("swiftness_boots", "Сапоги Гермеса", "Ускоряют ползание змейки на +16% в любом биоме.", ItemCategory.ACCESSORIES, Color(0xFF47C8FF), Color(0xFFFFE57F), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Суперструктуры на поверхности / крафт", coinValue = 44, equipStats = ItemEquipStats(EquipmentSlot.RING, EquipmentSlot.AMULET_1, speedBonus = 0.16f, bonusStatSummaryRu = "+16% скорость движения")),
    REGEN_RING("regen_ring", "Кольцо регенерации", "Медленно восстанавливает здоровье (+1.6 HP/сек) даже в бою.", ItemCategory.ACCESSORIES, Color(0xFFE84F74), Color(0xFFFFD5E0), maxStack = 1, rarity = ItemRarity.EPIC, obtainHintRu = "Сундуки данжей и крафт", coinValue = 56, equipStats = ItemEquipStats(EquipmentSlot.RING, EquipmentSlot.AMULET_2, hpRegenPerSec = 1.6f, maxHpBonus = 15f, bonusStatSummaryRu = "+1.6 HP/сек реген, +15 HP")),
    WARRIOR_EMBLEM("warrior_emblem", "Эмблема воина", "Значительно усиливает ближний бой: +16 физ. урона и +10% крит.", ItemCategory.ACCESSORIES, Color(0xFFE0523C), Color(0xFFFFC145), maxStack = 1, rarity = ItemRarity.EPIC, obtainHintRu = "Победа над боссом или крафт", coinValue = 62, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, attackBonus = 16f, critBonus = 0.10f, bonusStatSummaryRu = "+16 урон, +10% крит")),
    MINER_CHARM("miner_charm", "Талисман рудокопа", "Освещает тьму подземелий, +45% к добыче и отмечает руды/сундуки.", ItemCategory.ACCESSORIES, Color(0xFFD4A039), Color(0xFF4BE6DC), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Заброшенная шахта / крафт из латуни", coinValue = 50, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.OFF_TOOL, miningSpeedBonus = 0.45f, bonusStatSummaryRu = "Радар руд, свет и +45% добыча")),
    LAVA_CHARM("lava_charm", "Амулет базальта", "Полная защита от горячих плит лавы в Огненных катакомбах и +20 HP.", ItemCategory.AMULETS, Color(0xFFFF6D3B), Color(0xFF332622), maxStack = 1, rarity = ItemRarity.EPIC, obtainHintRu = "Огненные катакомбы / Пылающее ядро", coinValue = 58, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, magicDefense = 0.22f, maxHpBonus = 20f, bonusStatSummaryRu = "Иммунитет к лаве, +22% маг. защ.")),
    SPORE_CHARM("spore_charm", "Сердце споры", "Ускоряет регенерацию (+1.2 HP/сек), защищает в болотах и ускоряет добычу.", ItemCategory.ACCESSORIES, Color(0xFFF279C8), Color(0xFF9BE34B), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Грибное подземелье / глубинная спора", coinValue = 52, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, hpRegenPerSec = 1.2f, miningSpeedBonus = 0.25f, magicDefense = 0.12f, bonusStatSummaryRu = "+1.2 HP/сек, защита от токсинов")),
    CRYSTAL_CORE("crystal_core", "Сердце кристалла", "Увеличивает макс. здоровье (+35 HP), +14 магии и обзор (+4).", ItemCategory.AMULETS, Color(0xFF39E6DC), Color(0xFFE6FFF9), maxStack = 1, rarity = ItemRarity.EPIC, obtainHintRu = "Кристальный лабиринт / призмат. осколок", coinValue = 68, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, magicDamageBonus = 14f, maxHpBonus = 35f, magicDefense = 0.14f, bonusStatSummaryRu = "+35 HP, +14 маг., +4 обзор")),
    ANKH_SHIELD("ankh_shield", "Щит Анкх", "Легендарная защита от холода, лавы и токсинов: +24% броня, +40 HP.", ItemCategory.AMULETS, Color(0xFFFFC145), Color(0xFF4BE6DC), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Древние руины (босс и скрижали)", coinValue = 95, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, physicalDefense = 0.24f, magicDefense = 0.26f, maxHpBonus = 40f, hpRegenPerSec = 1.0f, bonusStatSummaryRu = "Иммунитет ко всем стихиям, +24% защ.")),
    AMBER_RING("amber_ring", "Янтарное кольцо", "Дарит тёплую регенерацию (+1.1 HP/сек), +6% скорость и +25% редкие находки.", ItemCategory.ACCESSORIES, Color(0xFFF5B82E), Color(0xFFFFE57F), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Медовые поля / дома / крафт", coinValue = 54, equipStats = ItemEquipStats(EquipmentSlot.RING, EquipmentSlot.AMULET_1, hpRegenPerSec = 1.1f, speedBonus = 0.06f, bonusStatSummaryRu = "+1.1 HP/с, +6% скор., редкие находки")),
    SWAMP_TALISMAN("swamp_talisman", "Болотный оберег", "Защита от токсинов болот, +14% маг. защиты и +15 HP.", ItemCategory.AMULETS, Color(0xFF5EB870), Color(0xFF9DF24B), maxStack = 1, rarity = ItemRarity.RARE, obtainHintRu = "Дома на болотах / Грибное подземелье", coinValue = 48, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, magicDefense = 0.14f, maxHpBonus = 15f, hpRegenPerSec = 0.6f, bonusStatSummaryRu = "Защита от болот, +14% маг. защ.")),
    SHADOW_CLOAK_CHARM("shadow_cloak_charm", "Талисман сумрака", "Усиливает крит (+11%), +12 урона и +10% уклонения/защиты в руинах.", ItemCategory.AMULETS, Color(0xFF506078), Color(0xFFC4D6ED), maxStack = 1, rarity = ItemRarity.EPIC, obtainHintRu = "Сундуки тёмных пустошей и данжей", coinValue = 64, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, attackBonus = 12f, critBonus = 0.11f, physicalDefense = 0.10f, bonusStatSummaryRu = "+12 урон, +11% крит, +10% защ.")),

    // --- Unique Surface Dungeon Boss Drops & Vault Treasures ---
    GOLEM_HEART_SHIELD("golem_heart_shield", "Щит Сердца Голема", "Трофей Каменного голема: мощная броня (+22% физ. защ., +45 HP, +0.8 HP/с).", ItemCategory.AMULETS, Color(0xFF6B7482), Color(0xFFFFB247), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Босс Заброшенной шахты", coinValue = 115, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, physicalDefense = 0.22f, magicDefense = 0.12f, maxHpBonus = 45f, hpRegenPerSec = 0.8f, bonusStatSummaryRu = "+22% физ. защ., +45 HP, реген")),
    MYCELIUM_CROWN("mycelium_crown", "Корона Мицелия", "Реликвия Грибного стража: живое сияние (+22% маг. защ., +14% физ., +2.0 HP/с).", ItemCategory.ARMOR, Color(0xFFD644A0), Color(0xFFFFE5F7), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Босс Грибного подземелья", coinValue = 120, equipStats = ItemEquipStats(EquipmentSlot.HELMET, armorTier = ArmorMaterialTier.MAGIC, physicalDefense = 0.14f, magicDefense = 0.22f, maxHpBonus = 30f, hpRegenPerSec = 2.0f, bonusStatSummaryRu = "+22% маг., +14% физ., +2.0 HP/с")),
    PRISM_SCYTHE("prism_scythe", "Призматическая коса", "Оружие Кристального дракона: +32 физ., +30 маг. урона и +16% крита.", ItemCategory.WEAPONS, Color(0xFF28D6E8), Color(0xFFE3FFFF), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Босс Кристального лабиринта", coinValue = 135, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 32f, magicDamageBonus = 30f, critBonus = 0.16f, bonusStatSummaryRu = "+32 физ., +30 маг., +16% крит")),
    PHARAOH_SCEPTER("pharaoh_scepter", "Скипетр Хранителя", "Дар Древнего хранителя: +28 физ., +32 маг. урона, +10% скор. и +12% крит.", ItemCategory.WEAPONS, Color(0xFFF0C654), Color(0xFF4BE6DC), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Босс Древних руин", coinValue = 140, equipStats = ItemEquipStats(EquipmentSlot.WEAPON, attackBonus = 28f, magicDamageBonus = 32f, speedBonus = 0.10f, critBonus = 0.12f, bonusStatSummaryRu = "+28 физ., +32 маг., +10% скор.")),
    TITAN_CORE_RING("titan_core_ring", "Кольцо Титана", "Пылающее кольцо Титана Инферно: +20 физ., +16 маг., +12% крит, +10% скор.", ItemCategory.ACCESSORIES, Color(0xFFE84122), Color(0xFFFFE57F), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Босс Огненных катакомб", coinValue = 145, equipStats = ItemEquipStats(EquipmentSlot.RING, attackBonus = 20f, magicDamageBonus = 16f, critBonus = 0.12f, speedBonus = 0.10f, bonusStatSummaryRu = "+20 физ., +16 маг., +12% крит")),
    SOUL_ELIXIR("soul_elixir", "Эликсир Древних", "Священный эликсир сокровищниц: +100 HP, +80 эн., +60 голода и рывок 30с.", ItemCategory.FOOD, Color(0xFF8A4FFF), Color(0xFFFFE885), maxStack = 8, hungerRestore = 60f, energyRestore = 80f, hpRestore = 100f, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 30f, rarity = ItemRarity.EPIC, obtainHintRu = "Сокровищницы и боссы данжей", coinValue = 60, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: +100 HP, +80 эн.")),
    TREASURE_GOBLET("treasure_goblet", "Золотой кубок", "Роскошная реликвия с самоцветами из глубокой сокровищницы. Ценный трофей для продажи.", ItemCategory.RARE, Color(0xFFFFC940), Color(0xFFFF527A), maxStack = 8, rarity = ItemRarity.RARE, obtainHintRu = "Сокровищницы данжей", coinValue = 120),
    WARDEN_AMULET("warden_amulet", "Амулет Покорителя", "Редчайшая награда за покорение данжа: +14 урон, +14% защ., +14% маг., +12% крит, +8% скор., +30 HP.", ItemCategory.AMULETS, Color(0xFFFFB732), Color(0xFFAE70FF), maxStack = 1, rarity = ItemRarity.LEGENDARY, obtainHintRu = "Сундуки сокровищниц данжей", coinValue = 160, equipStats = ItemEquipStats(EquipmentSlot.AMULET_1, EquipmentSlot.AMULET_2, attackBonus = 14f, physicalDefense = 0.14f, magicDefense = 0.14f, critBonus = 0.12f, speedBonus = 0.08f, maxHpBonus = 30f, hpRegenPerSec = 0.9f, bonusStatSummaryRu = "+14 ур., +14% защ., +12% крит, +30 HP")),

    SPEED_CRYSTAL("speed_crystal", "Кристалл скорости", "Нажмите «Применить» для рывка скорости на 25с.", ItemCategory.RARE, Color(0xFF6B9EFF), Color(0xFFD6E6FF), maxStack = 16, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 25f, rarity = ItemRarity.UNCOMMON, coinValue = 25, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: рывок 25с")),
    TELEPORT_CRYSTAL("teleport_crystal", "Кристалл телепортации", "Мгновенно возвращает на поверхность в безопасный лагерь (0, 0).", ItemCategory.RARE, Color(0xFFB36BFF), Color(0xFF70F5FF), maxStack = 8, rarity = ItemRarity.RARE, coinValue = 32, equipStats = ItemEquipStats(EquipmentSlot.QUICK_ITEM, bonusStatSummaryRu = "Быстрый слот: телепорт в лагерь")),
    PLAYER_TELEPORT_POTION("player_teleport_potion", "Зелье телепортации", "Переносит к выбранному игроку команды: нажмите на его метку на карте.", ItemCategory.RARE, Color(0xFF39E6DC), Color(0xFFFFD54F), maxStack = 8, rarity = ItemRarity.RARE, obtainHintRu = "Верстак (кристаллы) или торговец", coinValue = 28),
    MAGIC_COMPASS("magic_compass", "Магический компас", "Показывает на мини-карте направление к ближайшим сундукам и подземельям.", ItemCategory.TOOLS, Color(0xFFE8A838), Color(0xFFFFF2A6), maxStack = 1, rarity = ItemRarity.RARE, coinValue = 50, equipStats = ItemEquipStats(EquipmentSlot.OFF_TOOL, EquipmentSlot.MAIN_TOOL, bonusStatSummaryRu = "Компас сундуков и подземелий")),
    COLLECTOR_BAG("collector_bag", "Рюкзак", "Расширяет вместимость инвентаря на +8 слотов.", ItemCategory.ACCESSORIES, Color(0xFFBA784E), Color(0xFFF5CBA7), maxStack = 1, rarity = ItemRarity.UNCOMMON, coinValue = 45),
    ANCIENT_KEY("ancient_key", "Древний ключ", "Открывает запертые древние двери и старинные сундуки с артефактами.", ItemCategory.RARE, Color(0xFFFFD54F), Color(0xFFFFF7CC), maxStack = 16, rarity = ItemRarity.RARE, obtainHintRu = "Сундуки данжей и торговец", coinValue = 30),
    MINE_KEY("mine_key", "Ключ Заброшенной шахты", "Открывает вход в Заброшенную шахту.", ItemCategory.RARE, Color(0xFFD4A039), Color(0xFFFFEAA1), maxStack = 16, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Сундуки на поверхности, руины и торговец", coinValue = 22),
    MUSHROOM_KEY("mushroom_key", "Ключ Грибного подземелья", "Открывает вход в Грибное подземелье.", ItemCategory.RARE, Color(0xFFE84FB8), Color(0xFFFFCCF8), maxStack = 16, rarity = ItemRarity.RARE, obtainHintRu = "Сундуки грибных рощ, болот и торговец", coinValue = 26),
    CRYSTAL_KEY("crystal_key", "Ключ Кристального лабиринта", "Открывает вход в Кристальный лабиринт.", ItemCategory.RARE, Color(0xFF39E6DC), Color(0xFFC2FFF9), maxStack = 16, rarity = ItemRarity.RARE, obtainHintRu = "Кристальные пещеры, сундуки и торговец", coinValue = 30),
    RUINS_KEY("ruins_key", "Ключ Древних руин", "Открывает вход в Древние руины.", ItemCategory.RARE, Color(0xFFF0C654), Color(0xFFFFF7CC), maxStack = 16, rarity = ItemRarity.EPIC, obtainHintRu = "Древние постройки, сундуки и торговец", coinValue = 34),
    FIRE_KEY("fire_key", "Ключ Огненных катакомб", "Открывает вход в Огненные катакомбы.", ItemCategory.RARE, Color(0xFFFF6D3B), Color(0xFFFFD15C), maxStack = 16, rarity = ItemRarity.EPIC, obtainHintRu = "Огненные земли, сундуки и торговец", coinValue = 36),
    ALTAR_POINTER("altar_pointer", "Указатель алтаря", "Одноразовый артефакт: указывает точное направление и расстояние до ближайшего доступного алтаря эволюции.", ItemCategory.RARE, Color(0xFFA66BFF), Color(0xFFFFE082), maxStack = 8, rarity = ItemRarity.RARE, obtainHintRu = "Сундуки данжей и торговец", coinValue = 35),

    // --- Seeds (Семена) ---
    BERRY_SEEDS("berry_seeds", "Семена ягод", "Можно посадить на свободной земле, чтобы вырастить куст ягод.", ItemCategory.SEEDS, Color(0xFF67BA59), Color(0xFFE85C7A), coinValue = 4),
    FLOWER_SEEDS("flower_seeds", "Семена цветов", "Выращивают яркие цветы для красителей и декора.", ItemCategory.SEEDS, Color(0xFFE89AC8), Color(0xFFFFF0A1), coinValue = 4),
    GLOW_SEEDS("glow_seeds", "Споровые семена", "Выращивают редкие светящиеся грибы.", ItemCategory.SEEDS, Color(0xFFA974FF), Color(0xFFEAD4FF), rarity = ItemRarity.UNCOMMON, coinValue = 7),

    // --- Base Structures, Floors, Walls, Doors & Biome Blocks ---
    WOOD_WALL("wood_wall", "Деревянная стена", "Цельная стена — автоматически соединяется с соседними стенами.", ItemCategory.DECOR, Color(0xFF9C6D44), Color(0xFFC28E5F), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 6),
    STONE_WALL("stone_wall", "Каменная стена", "Массивный каменный блок крепости — соединяется бесшовно.", ItemCategory.DECOR, Color(0xFF7B8591), Color(0xFFAAB5C2), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 7),
    DARK_STONE_WALL("dark_stone_wall", "Стена пустошей", "Тёмно-сланцевая стена пустошей — соединяется бесшовно.", ItemCategory.DECOR, Color(0xFF2B3038), Color(0xFF7B8FA8), isPlaceable = true, blocksMovement = true, isWallTile = true, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Тёмные пустоши", coinValue = 9),
    WOOD_FLOOR("wood_floor", "Деревянный пол", "Заполняет всю клетку — поверх можно ставить мебель, сундуки и двери.", ItemCategory.DECOR, Color(0xFFC29263), Color(0xFFE0B88D), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 4),
    FENCE("fence", "Деревянный забор", "Аккуратная ограда для огорода и загона.", ItemCategory.DECOR, Color(0xFFA6794E), Color(0xFFD6AC82), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 4),
    WOOD_DOOR("wood_door", "Деревянная дверь", "Плавная дверь — автоматически открывается при приближении змейки!", ItemCategory.DECOR, Color(0xFF8C5D32), Color(0xFFE6BE8A), isPlaceable = true, blocksMovement = true, isDoorTile = true, rarity = ItemRarity.UNCOMMON, coinValue = 9),
    GATE("gate", "Ворота", "Широкие ворота в стене — плавно распахиваются для змейки.", ItemCategory.DECOR, Color(0xFF8C6239), Color(0xFFF2C97D), isPlaceable = true, blocksMovement = true, isDoorTile = true, coinValue = 7),
    CACTUS_BLOCK("cactus_block", "Кактусовая стена", "Плотный блок из пустынного кактуса.", ItemCategory.DECOR, Color(0xFF4CA862), Color(0xFF83D496), isPlaceable = true, blocksMovement = true, isWallTile = true, obtainHintRu = "Пустыня", coinValue = 6),
    MUSHROOM_PLANK("mushroom_plank", "Грибной настил", "Уютный розовый пол из грибной древесины (можно ставить мебель сверху).", ItemCategory.DECOR, Color(0xFFD964A6), Color(0xFFFFCEF0), isPlaceable = true, blocksMovement = false, isFloorTile = true, obtainHintRu = "Грибные пустоши", coinValue = 7),
    CRYSTAL_BRICK("crystal_brick", "Кристальная кладка", "Светящаяся стена из пещерных кристаллов.", ItemCategory.DECOR, Color(0xFF28A8A0), Color(0xFF9EFFF9), isPlaceable = true, blocksMovement = true, isWallTile = true, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Кристальные пещеры", coinValue = 12),
    OBSIDIAN_WALL("obsidian_wall", "Базальтовая стена", "Несокрушимая тёмная стена вулканической крепости.", ItemCategory.DECOR, Color(0xFF28201E), Color(0xFFFF7A3B), isPlaceable = true, blocksMovement = true, isWallTile = true, rarity = ItemRarity.RARE, obtainHintRu = "Огненные земли и катакомбы", coinValue = 16),
    ICE_BRICK("ice_brick", "Ледяной кирпич", "Прозрачная северная стена из вечного льда.", ItemCategory.DECOR, Color(0xFF69C6F5), Color(0xFFE3F7FF), isPlaceable = true, blocksMovement = true, isWallTile = true, obtainHintRu = "Ледяные земли", coinValue = 8),
    GOLD_HIVE_BLOCK("gold_hive_block", "Янтарный пол", "Золотистый пол из медовых сот — подходит для уютных комнат.", ItemCategory.DECOR, Color(0xFFF2BA3F), Color(0xFFFFF0A8), isPlaceable = true, blocksMovement = false, isFloorTile = true, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Медовые соты", coinValue = 10),
    SAKURA_PLANK("sakura_plank", "Розовый настил сакуры", "Нежный паркет из лепестковой древесины.", ItemCategory.DECOR, Color(0xFFE87EA8), Color(0xFFFFDDF0), isPlaceable = true, blocksMovement = false, isFloorTile = true, rarity = ItemRarity.UNCOMMON, obtainHintRu = "Сакуровая роща", coinValue = 9),
    CHEST("chest", "Деревянный сундук", "Общий склад базы для хранения и обмена ресурсов.", ItemCategory.DECOR, Color(0xFFAD743B), Color(0xFFE8B954), isPlaceable = true, blocksMovement = false, coinValue = 12),
    IMPROVED_CHEST("improved_chest", "Улучшенный сундук", "Вместительный железный сундук, расширяет склад базы.", ItemCategory.DECOR, Color(0xFF5E7187), Color(0xFFF2C75C), isPlaceable = true, blocksMovement = false, rarity = ItemRarity.UNCOMMON, coinValue = 28),
    CAMPFIRE("campfire", "Костёр", "Согревает ночью и позволяет готовить сытные блюда.", ItemCategory.DECOR, Color(0xFFE86A2C), Color(0xFFFFD15C), isPlaceable = true, blocksMovement = false, coinValue = 10),
    WORKBENCH("workbench", "Верстак", "Открывает доступ к продвинутому крафту, броне и оружию.", ItemCategory.DECOR, Color(0xFF8F5F38), Color(0xFF5FA673), isPlaceable = true, blocksMovement = false, coinValue = 16),
    TORCH("torch", "Факел", "Можно поставить на землю или взять в доп. руку для света в пещерах.", ItemCategory.DECOR, Color(0xFFE68D2E), Color(0xFFFFEE88), isPlaceable = true, blocksMovement = false, coinValue = 5, equipStats = ItemEquipStats(EquipmentSlot.OFF_TOOL, bonusStatSummaryRu = "Освещает пещеры в руке")),
    WOOD_BRIDGE("wood_bridge", "Деревянный мост", "Удобный настил через лужи, пруды, лаву и озёра.", ItemCategory.DECOR, Color(0xFFB38252), Color(0xFFE3BA8B), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 10),
    RESOURCE_TRAP("resource_trap", "Ловушка для ресурсов", "Собирает древесину, камни и ягоды поблизости со временем.", ItemCategory.DECOR, Color(0xFF7D6B52), Color(0xFF4F9D7A), isPlaceable = true, blocksMovement = false, coinValue = 14),
    DECOR_PLANT("decor_plant", "Декоративный куст", "Уютное цветущее растение для украшения базы.", ItemCategory.DECOR, Color(0xFF56B373), Color(0xFFFFA8CC), isPlaceable = true, blocksMovement = false, coinValue = 6),
    FURNITURE_TABLE("furniture_table", "Уютный стол", "Деревянная мебель для обустройства домика.", ItemCategory.DECOR, Color(0xFFA16F47), Color(0xFFE6C59E), isPlaceable = true, blocksMovement = false, coinValue = 9),
    BED("bed", "Кровать", "Позволяет поспать ночью, восстановить здоровье, энергию и встретить утро.", ItemCategory.DECOR, Color(0xFFD95B66), Color(0xFFFFF5EB), isPlaceable = true, blocksMovement = false, coinValue = 18),
    FURNACE("furnace", "Печь", "Плавка руды в слитки, песка в кристаллы и угля из дерева.", ItemCategory.DECOR, Color(0xFF5C6470), Color(0xFFFF8C38), isPlaceable = true, blocksMovement = false, coinValue = 20),
    ANVIL("anvil", "Наковальня", "Ковка оружия, брони, пластин и редкого снаряжения из слитков.", ItemCategory.DECOR, Color(0xFF45505E), Color(0xFFD0DCE8), isPlaceable = true, blocksMovement = false, rarity = ItemRarity.UNCOMMON, coinValue = 28),
    LANTERN("lantern", "Фонарь", "Яркий свет для базы или в слоте доп. инструмента.", ItemCategory.DECOR, Color(0xFF455466), Color(0xFFFFE57F), isPlaceable = true, blocksMovement = false, coinValue = 12, equipStats = ItemEquipStats(EquipmentSlot.OFF_TOOL, EquipmentSlot.MAIN_TOOL, bonusStatSummaryRu = "Яркий свет в темноте")),
    ANIMAL_PEN("animal_pen", "Уголок питомца", "Привлекает приручённых зверьков и приносит пушистые ресурсы.", ItemCategory.DECOR, Color(0xFF9C7A54), Color(0xFFFFD873), isPlaceable = true, blocksMovement = false, coinValue = 14),

    // --- Biome Wood Building Sets & Furniture ---
    SWAMP_WOOD_WALL("swamp_wood_wall", "Болотная стена", "Вязкие брёвна болот для прочных стен.", ItemCategory.DECOR, Color(0xFF466B4A), Color(0xFF81AA74), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 6),
    SWAMP_WOOD_FLOOR("swamp_wood_floor", "Болотный пол", "Прочный тёмно-зелёный настил.", ItemCategory.DECOR, Color(0xFF3E5E42), Color(0xFF6E9468), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 5),
    SWAMP_WOOD_DOOR("swamp_wood_door", "Болотная дверь", "Автоматически распахивается перед змейкой.", ItemCategory.DECOR, Color(0xFF426646), Color(0xFF9ED48E), isPlaceable = true, blocksMovement = true, isDoorTile = true, coinValue = 10),
    SWAMP_WOOD_TABLE("swamp_wood_table", "Болотный стол", "Уютный стол из болотного дерева.", ItemCategory.DECOR, Color(0xFF4A704E), Color(0xFF98C988), isPlaceable = true, blocksMovement = false, coinValue = 9),

    DARK_WOOD_WALL("dark_wood_wall", "Тёмная стена", "Монументальная стена из сумрачного дерева.", ItemCategory.DECOR, Color(0xFF362A4A), Color(0xFF7B6799), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 8),
    DARK_WOOD_FLOOR("dark_wood_floor", "Тёмный пол", "Полированный пол из тёмной древесины.", ItemCategory.DECOR, Color(0xFF2D233D), Color(0xFF635280), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 6),
    DARK_WOOD_DOOR("dark_wood_door", "Тёмная дверь", "Изящная сумрачная дверь.", ItemCategory.DECOR, Color(0xFF3A2D4F), Color(0xFF9D85C4), isPlaceable = true, blocksMovement = true, isDoorTile = true, coinValue = 12),
    DARK_WOOD_TABLE("dark_wood_table", "Тёмный стол", "Резной стол из тёмной древесины.", ItemCategory.DECOR, Color(0xFF3F3157), Color(0xFF8D76B5), isPlaceable = true, blocksMovement = false, coinValue = 10),
    DARK_WOOD_BED("dark_wood_bed", "Тёмная кровать", "Сон до рассвета с бархатным покрывалом.", ItemCategory.DECOR, Color(0xFF5D4288), Color(0xFFD6B8FF), isPlaceable = true, blocksMovement = false, coinValue = 20),
    DARK_WOOD_CHEST("dark_wood_chest", "Тёмный сундук", "Стильный склад для базы в стиле пустошей.", ItemCategory.DECOR, Color(0xFF3E3152), Color(0xFFB399DB), isPlaceable = true, blocksMovement = false, coinValue = 14),

    SAKURA_WALL("sakura_wall", "Стена из сакуры", "Нежные светло-розовые брёвна цветущей вишни.", ItemCategory.DECOR, Color(0xFFC9688D), Color(0xFFFFC7DF), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 8),
    SAKURA_DOOR("sakura_door", "Дверь из сакуры", "Лёгкая декоративная дверь сакуры.", ItemCategory.DECOR, Color(0xFFD47498), Color(0xFFFFE0EE), isPlaceable = true, blocksMovement = true, isDoorTile = true, coinValue = 11),
    SAKURA_TABLE("sakura_table", "Стол сакуры", "Чайный столик из древесины сакуры.", ItemCategory.DECOR, Color(0xFFD9789E), Color(0xFFFFD4E8), isPlaceable = true, blocksMovement = false, coinValue = 10),
    SAKURA_BED("sakura_bed", "Кровать сакуры", "Нежная кровать с розовым балдахином.", ItemCategory.DECOR, Color(0xFFE87EA8), Color(0xFFFFEFF7), isPlaceable = true, blocksMovement = false, coinValue = 20),
    SAKURA_CHEST("sakura_chest", "Сундук сакуры", "Склад базы с узорами лепестков.", ItemCategory.DECOR, Color(0xFFD16D93), Color(0xFFFFD9EA), isPlaceable = true, blocksMovement = false, coinValue = 14),

    HONEY_WALL("honey_wall", "Медовая стена", "Тёплая золотистая стена из медовых рощ.", ItemCategory.DECOR, Color(0xFFD49226), Color(0xFFFFE082), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 8),
    HONEY_DOOR("honey_door", "Медовая дверь", "Янтарная дверь с золотой ручкой.", ItemCategory.DECOR, Color(0xFFDE9B2B), Color(0xFFFFEEAA), isPlaceable = true, blocksMovement = true, isDoorTile = true, coinValue = 11),
    HONEY_TABLE("honey_table", "Медовый стол", "Тёплый золотистый стол.", ItemCategory.DECOR, Color(0xFFE09F34), Color(0xFFFFE799), isPlaceable = true, blocksMovement = false, coinValue = 10),
    HONEY_BED("honey_bed", "Медовая кровать", "Согревающая кровать для отдыха ночью.", ItemCategory.DECOR, Color(0xFFE6A12E), Color(0xFFFFF5CC), isPlaceable = true, blocksMovement = false, coinValue = 20),
    HONEY_CHEST("honey_chest", "Медовый сундук", "Сундук из золотистой древесины.", ItemCategory.DECOR, Color(0xFFCF8C20), Color(0xFFFFE57F), isPlaceable = true, blocksMovement = false, coinValue = 14),

    FROST_WALL("frost_wall", "Северная стена", "Плотная стена из морозной хвои.", ItemCategory.DECOR, Color(0xFF527D8F), Color(0xFFC4EEFF), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 7),
    FROST_FLOOR("frost_floor", "Северный пол", "Утеплённый северный настил.", ItemCategory.DECOR, Color(0xFF476D7D), Color(0xFFADDCEB), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 5),
    FROST_DOOR("frost_door", "Северная дверь", "Крепкая дверь из северной ели.", ItemCategory.DECOR, Color(0xFF5C899C), Color(0xFFDDF5FF), isPlaceable = true, blocksMovement = true, isDoorTile = true, coinValue = 10),
    FROST_TABLE("frost_table", "Северный стол", "Резной северный стол.", ItemCategory.DECOR, Color(0xFF568396), Color(0xFFCDEEFF), isPlaceable = true, blocksMovement = false, coinValue = 9),

    MAGIC_WALL("magic_wall", "Магическая стена", "Светящаяся стена из зачарованного леса.", ItemCategory.DECOR, Color(0xFF7D48C7), Color(0xFFD5B5FF), isPlaceable = true, blocksMovement = true, isWallTile = true, rarity = ItemRarity.UNCOMMON, coinValue = 10),
    MAGIC_FLOOR("magic_floor", "Магический пол", "Паркет из сияющей древесины.", ItemCategory.DECOR, Color(0xFF6A3BAB), Color(0xFFC7A1FF), isPlaceable = true, blocksMovement = false, isFloorTile = true, rarity = ItemRarity.UNCOMMON, coinValue = 8),
    MAGIC_DOOR("magic_door", "Магическая дверь", "Дверь с чародейской печатью.", ItemCategory.DECOR, Color(0xFF8A54D6), Color(0xFFEBDCFF), isPlaceable = true, blocksMovement = true, isDoorTile = true, rarity = ItemRarity.UNCOMMON, coinValue = 14),
    MAGIC_TABLE("magic_table", "Магический стол", "Стол алхимика из зачарованного дерева.", ItemCategory.DECOR, Color(0xFF814EC9), Color(0xFFE0C7FF), isPlaceable = true, blocksMovement = false, rarity = ItemRarity.UNCOMMON, coinValue = 12),
    MAGIC_BED("magic_bed", "Магическая кровать", "Волшебная кровать, возвращающая силы к утру.", ItemCategory.DECOR, Color(0xFF9159DE), Color(0xFFF3E6FF), isPlaceable = true, blocksMovement = false, rarity = ItemRarity.UNCOMMON, coinValue = 24),
    MAGIC_CHEST("magic_chest", "Магический сундук", "Хранилище базы с чародейской отделкой.", ItemCategory.DECOR, Color(0xFF7743BF), Color(0xFFE6CFFF), isPlaceable = true, blocksMovement = false, rarity = ItemRarity.UNCOMMON, coinValue = 16),

    MUSHROOM_WALL("mushroom_wall", "Грибная стена", "Яркая стена из гигантских грибов.", ItemCategory.DECOR, Color(0xFFCE589B), Color(0xFFFFB8E2), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 7),
    MUSHROOM_DOOR("mushroom_door", "Грибная дверь", "Лёгкая дверь для грибного домика.", ItemCategory.DECOR, Color(0xFFD964A6), Color(0xFFFFDDF2), isPlaceable = true, blocksMovement = true, isDoorTile = true, coinValue = 10),
    MUSHROOM_TABLE("mushroom_table", "Грибной стол", "Стол в форме шляпки гриба.", ItemCategory.DECOR, Color(0xFFDF68AB), Color(0xFFFFE6F5), isPlaceable = true, blocksMovement = false, coinValue = 9),

    AUTUMN_WALL("autumn_wall", "Кленовая стена", "Тёплая стена из осеннего клёна.", ItemCategory.DECOR, Color(0xFFB85430), Color(0xFFF2AA5E), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 6),
    AUTUMN_FLOOR("autumn_floor", "Кленовый пол", "Багряно-золотистый паркет.", ItemCategory.DECOR, Color(0xFFA34929), Color(0xFFE89B54), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 5),

    CORAL_WALL("coral_wall", "Коралловая стена", "Яркая стена из морского коралла.", ItemCategory.DECOR, Color(0xFFD95A78), Color(0xFF8AEFFF), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 8),
    CORAL_FLOOR("coral_floor", "Коралловый пол", "Гладкий перламутровый настил.", ItemCategory.DECOR, Color(0xFF3E8C9E), Color(0xFFFF9BB2), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 6),

    ASH_WALL("ash_wall", "Пепельная стена", "Огнеупорная стена из пепельных рощ.", ItemCategory.DECOR, Color(0xFF4D3E42), Color(0xFFFF8F52), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 8),
    ASH_FLOOR("ash_floor", "Пепельный пол", "Тёмный жаростойкий настил.", ItemCategory.DECOR, Color(0xFF3B3033), Color(0xFFCC7245), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 6),

    LAVENDER_WALL("lavender_wall", "Лавандовая стена", "Ароматная сиреневая стена.", ItemCategory.DECOR, Color(0xFF835FAD), Color(0xFFD6BFFF), isPlaceable = true, blocksMovement = true, isWallTile = true, coinValue = 7),
    LAVENDER_FLOOR("lavender_floor", "Лавандовый пол", "Нежный сиреневый пол.", ItemCategory.DECOR, Color(0xFF704E99), Color(0xFFC4A8F0), isPlaceable = true, blocksMovement = false, isFloorTile = true, coinValue = 5);

    val effectiveRarity: ItemRarity
        get() = when {
            rarity != ItemRarity.COMMON -> rarity
            this in listOf(RAINBOW_APPLE, MAGIC_SPEAR_CHECK_PLACEHOLDER) -> ItemRarity.EPIC
            this in listOf(
                GOLDEN_APPLE, DRIED_MUSHROOMS, BERRY_PIE, MUSHROOM_SOUP, FRUIT_SALAD,
                GLOW_MUSHROOM, MAGIC_FRUIT, CRYSTAL, OBSIDIAN, FIRE_CRYSTAL, SOLAR_CRYSTAL,
                FROST_CRYSTAL, IRON_INGOT, HEAT_MATERIAL, IRON_SPEAR, WOOD_PICK,
                IRON_HELMET, IRON_CHESTPLATE, IRON_BODY_GUARD, IRON_TAIL_GUARD
            ) -> ItemRarity.UNCOMMON
            this in listOf(
                MAGIC_APPLE, HEALING_POTION, ADVANCED_PICKAXE, CRYSTAL_BLADE, MAGIC_ESSENCE,
                ENERGY_SHARD, CRYSTAL_HELMET, CRYSTAL_CHESTPLATE, CRYSTAL_BODY_GUARD, CRYSTAL_TAIL_GUARD
            ) -> ItemRarity.RARE
            this in listOf(
                MAGIC_HELMET, MAGIC_CHESTPLATE, MAGIC_BODY_GUARD, MAGIC_TAIL_GUARD
            ) -> ItemRarity.EPIC
            else -> ItemRarity.COMMON
        }

    val isWoodMaterial: Boolean
        get() = this == WOOD || this == CACTUS_WOOD || this == MAGIC_WOOD || this == MUSHROOM_WOOD ||
            this == SWAMP_WOOD || this == DARK_WOOD || this == LAVENDER_WOOD || this == SAKURA_WOOD ||
            this == HONEY_WOOD || this == CORAL_WOOD || this == FROST_WOOD || this == ASH_WOOD ||
            this == AUTUMN_WOOD

    val isBedTile: Boolean
        get() = this == BED || id.endsWith("_bed")

    val isChestTile: Boolean
        get() = this == CHEST || this == IMPROVED_CHEST || id.endsWith("_chest")

    val isTableTile: Boolean
        get() = this == FURNITURE_TABLE || id.endsWith("_table")

    companion object {
        private val MAGIC_SPEAR_CHECK_PLACEHOLDER: SurvivalItemType? = null
        fun fromId(id: String): SurvivalItemType? = entries.firstOrNull { it.id == id }
    }
}

data class InventorySlot(
    val item: SurvivalItemType? = null,
    val count: Int = 0
) {
    val isEmpty: Boolean get() = item == null || count <= 0
}

data class CraftRecipe(
    val id: String,
    val output: SurvivalItemType,
    val outputCount: Int,
    val ingredients: List<Pair<SurvivalItemType, Int>>,
    val requiresWorkbench: Boolean = false,
    val requiresCampfire: Boolean = false,
    val unlockLevel: Int = 1,
    val builderDiscountEligible: Boolean = true,
    val isCooking: Boolean = false,
    val workstation: WorkstationType = when {
        requiresCampfire -> WorkstationType.CAMPFIRE
        requiresWorkbench -> WorkstationType.WORKBENCH
        else -> WorkstationType.HAND
    }
)

object SurvivalRecipes {
    val all: List<CraftRecipe> = listOf(
        // --- 1. HAND CRAFTING (Вручную — только базовые постройки и старт) ---
        CraftRecipe("wood_wall", SurvivalItemType.WOOD_WALL, 2, listOf(SurvivalItemType.WOOD to 4), workstation = WorkstationType.HAND),
        CraftRecipe("wood_floor", SurvivalItemType.WOOD_FLOOR, 2, listOf(SurvivalItemType.WOOD to 3), workstation = WorkstationType.HAND),
        CraftRecipe("fence", SurvivalItemType.FENCE, 2, listOf(SurvivalItemType.WOOD to 4), workstation = WorkstationType.HAND),
        CraftRecipe("gate", SurvivalItemType.GATE, 1, listOf(SurvivalItemType.WOOD to 5), workstation = WorkstationType.HAND),
        CraftRecipe("chest", SurvivalItemType.CHEST, 1, listOf(SurvivalItemType.WOOD to 8), workstation = WorkstationType.HAND),
        CraftRecipe("stone_wall", SurvivalItemType.STONE_WALL, 2, listOf(SurvivalItemType.STONE to 4), workstation = WorkstationType.HAND),
        CraftRecipe("campfire", SurvivalItemType.CAMPFIRE, 1, listOf(SurvivalItemType.WOOD to 6, SurvivalItemType.STONE to 3), workstation = WorkstationType.HAND),
        CraftRecipe("workbench", SurvivalItemType.WORKBENCH, 1, listOf(SurvivalItemType.WOOD to 10), workstation = WorkstationType.HAND),
        CraftRecipe("torch", SurvivalItemType.TORCH, 2, listOf(SurvivalItemType.WOOD to 2, SurvivalItemType.COAL to 1), workstation = WorkstationType.HAND),
        CraftRecipe("wood_spear", SurvivalItemType.WOOD_SPEAR, 1, listOf(SurvivalItemType.WOOD to 5), workstation = WorkstationType.HAND),
        CraftRecipe("wood_helmet", SurvivalItemType.WOOD_HELMET, 1, listOf(SurvivalItemType.WOOD to 6), workstation = WorkstationType.HAND),
        CraftRecipe("wood_chestplate", SurvivalItemType.WOOD_CHESTPLATE, 1, listOf(SurvivalItemType.WOOD to 9), workstation = WorkstationType.HAND),
        CraftRecipe("wood_body_guard", SurvivalItemType.WOOD_BODY_GUARD, 1, listOf(SurvivalItemType.WOOD to 7), workstation = WorkstationType.HAND),
        CraftRecipe("wood_tail_guard", SurvivalItemType.WOOD_TAIL_GUARD, 1, listOf(SurvivalItemType.WOOD to 5), workstation = WorkstationType.HAND),
        CraftRecipe("stone_helmet", SurvivalItemType.STONE_HELMET, 1, listOf(SurvivalItemType.STONE to 7, SurvivalItemType.WOOD to 2), workstation = WorkstationType.HAND),
        CraftRecipe("stone_chestplate", SurvivalItemType.STONE_CHESTPLATE, 1, listOf(SurvivalItemType.STONE to 10, SurvivalItemType.WOOD to 3), workstation = WorkstationType.HAND),
        CraftRecipe("stone_body_guard", SurvivalItemType.STONE_BODY_GUARD, 1, listOf(SurvivalItemType.STONE to 8), workstation = WorkstationType.HAND),
        CraftRecipe("stone_tail_guard", SurvivalItemType.STONE_TAIL_GUARD, 1, listOf(SurvivalItemType.STONE to 6), workstation = WorkstationType.HAND),
        CraftRecipe("cactus_block", SurvivalItemType.CACTUS_BLOCK, 2, listOf(SurvivalItemType.CACTUS_WOOD to 3), workstation = WorkstationType.HAND),
        CraftRecipe("mushroom_plank", SurvivalItemType.MUSHROOM_PLANK, 2, listOf(SurvivalItemType.MUSHROOM_WOOD to 3), workstation = WorkstationType.HAND),
        CraftRecipe("ice_brick", SurvivalItemType.ICE_BRICK, 2, listOf(SurvivalItemType.ICE to 4), workstation = WorkstationType.HAND),

        // --- 2. WORKBENCH (Верстак — станции, дерево, мебель, магия, амулеты) ---
        CraftRecipe("furnace", SurvivalItemType.FURNACE, 1, listOf(SurvivalItemType.STONE to 8, SurvivalItemType.COAL to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("anvil", SurvivalItemType.ANVIL, 1, listOf(SurvivalItemType.IRON_INGOT to 4, SurvivalItemType.STONE to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("wood_pick", SurvivalItemType.WOOD_PICK, 1, listOf(SurvivalItemType.WOOD to 6, SurvivalItemType.STONE to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("wood_bridge", SurvivalItemType.WOOD_BRIDGE, 2, listOf(SurvivalItemType.WOOD to 8), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("wood_door", SurvivalItemType.WOOD_DOOR, 1, listOf(SurvivalItemType.WOOD to 4, SurvivalItemType.IRON_INGOT to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("resource_trap", SurvivalItemType.RESOURCE_TRAP, 1, listOf(SurvivalItemType.WOOD to 6, SurvivalItemType.STONE to 3), requiresWorkbench = true, unlockLevel = 2, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("bed", SurvivalItemType.BED, 1, listOf(SurvivalItemType.WOOD to 8, SurvivalItemType.ANIMAL_WOOL to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("furniture_table", SurvivalItemType.FURNITURE_TABLE, 1, listOf(SurvivalItemType.WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("decor_plant", SurvivalItemType.DECOR_PLANT, 1, listOf(SurvivalItemType.WOOD to 2, SurvivalItemType.FLOWER_DYE to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("animal_pen", SurvivalItemType.ANIMAL_PEN, 1, listOf(SurvivalItemType.WOOD to 8, SurvivalItemType.BERRY to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("crystal_brick", SurvivalItemType.CRYSTAL_BRICK, 2, listOf(SurvivalItemType.CRYSTAL to 2, SurvivalItemType.STONE to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("obsidian_wall", SurvivalItemType.OBSIDIAN_WALL, 2, listOf(SurvivalItemType.OBSIDIAN to 3, SurvivalItemType.FIRE_CRYSTAL to 1), requiresWorkbench = true, unlockLevel = 2, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("gold_hive_block", SurvivalItemType.GOLD_HIVE_BLOCK, 2, listOf(SurvivalItemType.HONEY_WOOD to 2, SurvivalItemType.BEESWAX to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("sakura_plank", SurvivalItemType.SAKURA_PLANK, 2, listOf(SurvivalItemType.SAKURA_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        // Biome Wood Sets (Workbench)
        CraftRecipe("swamp_wood_wall", SurvivalItemType.SWAMP_WOOD_WALL, 2, listOf(SurvivalItemType.SWAMP_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("swamp_wood_floor", SurvivalItemType.SWAMP_WOOD_FLOOR, 2, listOf(SurvivalItemType.SWAMP_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("swamp_wood_door", SurvivalItemType.SWAMP_WOOD_DOOR, 1, listOf(SurvivalItemType.SWAMP_WOOD to 4, SurvivalItemType.STONE to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("swamp_wood_table", SurvivalItemType.SWAMP_WOOD_TABLE, 1, listOf(SurvivalItemType.SWAMP_WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        CraftRecipe("dark_wood_wall", SurvivalItemType.DARK_WOOD_WALL, 2, listOf(SurvivalItemType.DARK_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("dark_stone_wall", SurvivalItemType.DARK_STONE_WALL, 2, listOf(SurvivalItemType.DARK_STONE to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("dark_wood_floor", SurvivalItemType.DARK_WOOD_FLOOR, 2, listOf(SurvivalItemType.DARK_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("dark_wood_door", SurvivalItemType.DARK_WOOD_DOOR, 1, listOf(SurvivalItemType.DARK_WOOD to 4, SurvivalItemType.IRON_INGOT to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("dark_wood_table", SurvivalItemType.DARK_WOOD_TABLE, 1, listOf(SurvivalItemType.DARK_WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("dark_wood_bed", SurvivalItemType.DARK_WOOD_BED, 1, listOf(SurvivalItemType.DARK_WOOD to 7, SurvivalItemType.PALE_ROOT to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("dark_wood_chest", SurvivalItemType.DARK_WOOD_CHEST, 1, listOf(SurvivalItemType.DARK_WOOD to 7), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        CraftRecipe("sakura_wall", SurvivalItemType.SAKURA_WALL, 2, listOf(SurvivalItemType.SAKURA_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("sakura_door", SurvivalItemType.SAKURA_DOOR, 1, listOf(SurvivalItemType.SAKURA_WOOD to 4, SurvivalItemType.FLOWER_DYE to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("sakura_table", SurvivalItemType.SAKURA_TABLE, 1, listOf(SurvivalItemType.SAKURA_WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("sakura_bed", SurvivalItemType.SAKURA_BED, 1, listOf(SurvivalItemType.SAKURA_WOOD to 7, SurvivalItemType.ANIMAL_WOOL to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("sakura_chest", SurvivalItemType.SAKURA_CHEST, 1, listOf(SurvivalItemType.SAKURA_WOOD to 7), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        CraftRecipe("honey_wall", SurvivalItemType.HONEY_WALL, 2, listOf(SurvivalItemType.HONEY_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("honey_door", SurvivalItemType.HONEY_DOOR, 1, listOf(SurvivalItemType.HONEY_WOOD to 4, SurvivalItemType.BEESWAX to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("honey_table", SurvivalItemType.HONEY_TABLE, 1, listOf(SurvivalItemType.HONEY_WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("honey_bed", SurvivalItemType.HONEY_BED, 1, listOf(SurvivalItemType.HONEY_WOOD to 7, SurvivalItemType.ANIMAL_WOOL to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("honey_chest", SurvivalItemType.HONEY_CHEST, 1, listOf(SurvivalItemType.HONEY_WOOD to 7, SurvivalItemType.BEESWAX to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        CraftRecipe("frost_wall", SurvivalItemType.FROST_WALL, 2, listOf(SurvivalItemType.FROST_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("frost_floor", SurvivalItemType.FROST_FLOOR, 2, listOf(SurvivalItemType.FROST_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("frost_door", SurvivalItemType.FROST_DOOR, 1, listOf(SurvivalItemType.FROST_WOOD to 4, SurvivalItemType.ICE to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("frost_table", SurvivalItemType.FROST_TABLE, 1, listOf(SurvivalItemType.FROST_WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        CraftRecipe("magic_wall", SurvivalItemType.MAGIC_WALL, 2, listOf(SurvivalItemType.MAGIC_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_floor", SurvivalItemType.MAGIC_FLOOR, 2, listOf(SurvivalItemType.MAGIC_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_door", SurvivalItemType.MAGIC_DOOR, 1, listOf(SurvivalItemType.MAGIC_WOOD to 4, SurvivalItemType.MAGIC_ESSENCE to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_table", SurvivalItemType.MAGIC_TABLE, 1, listOf(SurvivalItemType.MAGIC_WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_bed", SurvivalItemType.MAGIC_BED, 1, listOf(SurvivalItemType.MAGIC_WOOD to 7, SurvivalItemType.GLOW_SPORE to 2), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_chest", SurvivalItemType.MAGIC_CHEST, 1, listOf(SurvivalItemType.MAGIC_WOOD to 7, SurvivalItemType.MAGIC_ESSENCE to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        CraftRecipe("mushroom_wall", SurvivalItemType.MUSHROOM_WALL, 2, listOf(SurvivalItemType.MUSHROOM_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("mushroom_door", SurvivalItemType.MUSHROOM_DOOR, 1, listOf(SurvivalItemType.MUSHROOM_WOOD to 4, SurvivalItemType.GLOW_SPORE to 1), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("mushroom_table", SurvivalItemType.MUSHROOM_TABLE, 1, listOf(SurvivalItemType.MUSHROOM_WOOD to 5), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        CraftRecipe("autumn_wall", SurvivalItemType.AUTUMN_WALL, 2, listOf(SurvivalItemType.AUTUMN_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("autumn_floor", SurvivalItemType.AUTUMN_FLOOR, 2, listOf(SurvivalItemType.AUTUMN_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("coral_wall", SurvivalItemType.CORAL_WALL, 2, listOf(SurvivalItemType.CORAL_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("coral_floor", SurvivalItemType.CORAL_FLOOR, 2, listOf(SurvivalItemType.CORAL_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("ash_wall", SurvivalItemType.ASH_WALL, 2, listOf(SurvivalItemType.ASH_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("ash_floor", SurvivalItemType.ASH_FLOOR, 2, listOf(SurvivalItemType.ASH_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("lavender_wall", SurvivalItemType.LAVENDER_WALL, 2, listOf(SurvivalItemType.LAVENDER_WOOD to 4), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("lavender_floor", SurvivalItemType.LAVENDER_FLOOR, 2, listOf(SurvivalItemType.LAVENDER_WOOD to 3), requiresWorkbench = true, workstation = WorkstationType.WORKBENCH),

        // Magic Armor & Amulets (Workbench)
        CraftRecipe("magic_helmet", SurvivalItemType.MAGIC_HELMET, 1, listOf(SurvivalItemType.MAGIC_WOOD to 4, SurvivalItemType.MAGIC_ESSENCE to 2), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_chestplate", SurvivalItemType.MAGIC_CHESTPLATE, 1, listOf(SurvivalItemType.MAGIC_WOOD to 6, SurvivalItemType.MAGIC_ESSENCE to 3, SurvivalItemType.GLOW_SPORE to 2), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_body_guard", SurvivalItemType.MAGIC_BODY_GUARD, 1, listOf(SurvivalItemType.MAGIC_WOOD to 5, SurvivalItemType.MAGIC_ESSENCE to 2), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_tail_guard", SurvivalItemType.MAGIC_TAIL_GUARD, 1, listOf(SurvivalItemType.MAGIC_WOOD to 4, SurvivalItemType.MAGIC_ESSENCE to 1, SurvivalItemType.GLOW_SPORE to 1), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("magic_ring", SurvivalItemType.MAGIC_RING, 1, listOf(SurvivalItemType.CRYSTAL to 2, SurvivalItemType.MAGIC_ESSENCE to 2), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_speed_crystal", SurvivalItemType.SPEED_CRYSTAL, 1, listOf(SurvivalItemType.CRYSTAL to 2, SurvivalItemType.MAGIC_ESSENCE to 1), requiresWorkbench = true, unlockLevel = 2, builderDiscountEligible = false, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_teleport_crystal", SurvivalItemType.TELEPORT_CRYSTAL, 1, listOf(SurvivalItemType.CRYSTAL to 2, SurvivalItemType.ENERGY_SHARD to 1), requiresWorkbench = true, unlockLevel = 2, builderDiscountEligible = false, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_player_teleport_potion", SurvivalItemType.PLAYER_TELEPORT_POTION, 1, listOf(SurvivalItemType.CRYSTAL to 2, SurvivalItemType.SOLAR_CRYSTAL to 1), requiresWorkbench = true, unlockLevel = 1, builderDiscountEligible = false, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_protective_amulet", SurvivalItemType.PROTECTIVE_AMULET, 1, listOf(SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.CRYSTAL to 2), requiresWorkbench = true, unlockLevel = 2, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_explorer_amulet", SurvivalItemType.EXPLORER_AMULET, 1, listOf(SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.SOLAR_CRYSTAL to 2), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_collector_bag", SurvivalItemType.COLLECTOR_BAG, 1, listOf(SurvivalItemType.MUSHROOM_FIBER to 4, SurvivalItemType.ANIMAL_WOOL to 2), requiresWorkbench = true, unlockLevel = 2, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_magic_compass", SurvivalItemType.MAGIC_COMPASS, 1, listOf(SurvivalItemType.IRON_INGOT to 2, SurvivalItemType.CRYSTAL to 2, SurvivalItemType.MAGIC_ESSENCE to 1), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_spore_staff", SurvivalItemType.SPORE_STAFF, 1, listOf(SurvivalItemType.ABYSS_SPORE to 3, SurvivalItemType.MAGIC_WOOD to 3), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_spore_charm", SurvivalItemType.SPORE_CHARM, 1, listOf(SurvivalItemType.ABYSS_SPORE to 2, SurvivalItemType.GLOW_MUSHROOM to 2), requiresWorkbench = true, unlockLevel = 2, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_crystal_core", SurvivalItemType.CRYSTAL_CORE, 1, listOf(SurvivalItemType.PRISM_SHARD to 2, SurvivalItemType.CRYSTAL to 3, SurvivalItemType.ENERGY_SHARD to 1), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_amber_ring", SurvivalItemType.AMBER_RING, 1, listOf(SurvivalItemType.BEESWAX to 2, SurvivalItemType.HONEYCOMB to 2, SurvivalItemType.SOLAR_CRYSTAL to 1), requiresWorkbench = true, unlockLevel = 2, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_swamp_talisman", SurvivalItemType.SWAMP_TALISMAN, 1, listOf(SurvivalItemType.SWAMP_WOOD to 3, SurvivalItemType.GLOW_SPORE to 2), requiresWorkbench = true, unlockLevel = 2, workstation = WorkstationType.WORKBENCH),
        CraftRecipe("craft_shadow_cloak_charm", SurvivalItemType.SHADOW_CLOAK_CHARM, 1, listOf(SurvivalItemType.DARK_WOOD to 4, SurvivalItemType.DARK_STONE to 3, SurvivalItemType.PALE_ROOT to 2), requiresWorkbench = true, unlockLevel = 3, workstation = WorkstationType.WORKBENCH),

        // --- 3. ANVIL (Наковальня — ковка пластин, брони, инструментов и клинков) ---
        CraftRecipe("iron_plates", SurvivalItemType.IRON_PLATES, 2, listOf(SurvivalItemType.IRON_INGOT to 3), unlockLevel = 1, builderDiscountEligible = false, workstation = WorkstationType.ANVIL),
        CraftRecipe("improved_chest", SurvivalItemType.IMPROVED_CHEST, 1, listOf(SurvivalItemType.WOOD to 8, SurvivalItemType.IRON_PLATES to 2), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("lantern", SurvivalItemType.LANTERN, 1, listOf(SurvivalItemType.IRON_INGOT to 2, SurvivalItemType.CRYSTAL to 1), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("advanced_pickaxe", SurvivalItemType.ADVANCED_PICKAXE, 1, listOf(SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.CRYSTAL to 2), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("iron_spear", SurvivalItemType.IRON_SPEAR, 1, listOf(SurvivalItemType.WOOD to 4, SurvivalItemType.IRON_INGOT to 3), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("crystal_blade", SurvivalItemType.CRYSTAL_BLADE, 1, listOf(SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.CRYSTAL to 3, SurvivalItemType.MAGIC_ESSENCE to 1), unlockLevel = 3, workstation = WorkstationType.ANVIL),
        CraftRecipe("iron_helmet", SurvivalItemType.IRON_HELMET, 1, listOf(SurvivalItemType.IRON_INGOT to 4), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("iron_chestplate", SurvivalItemType.IRON_CHESTPLATE, 1, listOf(SurvivalItemType.IRON_INGOT to 6), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("iron_body_guard", SurvivalItemType.IRON_BODY_GUARD, 1, listOf(SurvivalItemType.IRON_INGOT to 5), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("iron_tail_guard", SurvivalItemType.IRON_TAIL_GUARD, 1, listOf(SurvivalItemType.IRON_INGOT to 3), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("crystal_helmet", SurvivalItemType.CRYSTAL_HELMET, 1, listOf(SurvivalItemType.CRYSTAL to 3, SurvivalItemType.IRON_INGOT to 2), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("crystal_chestplate", SurvivalItemType.CRYSTAL_CHESTPLATE, 1, listOf(SurvivalItemType.CRYSTAL to 5, SurvivalItemType.IRON_INGOT to 3), unlockLevel = 3, workstation = WorkstationType.ANVIL),
        CraftRecipe("crystal_body_guard", SurvivalItemType.CRYSTAL_BODY_GUARD, 1, listOf(SurvivalItemType.CRYSTAL to 4, SurvivalItemType.IRON_INGOT to 2), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("crystal_tail_guard", SurvivalItemType.CRYSTAL_TAIL_GUARD, 1, listOf(SurvivalItemType.CRYSTAL to 3, SurvivalItemType.IRON_INGOT to 1), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("iron_ring", SurvivalItemType.IRON_RING, 1, listOf(SurvivalItemType.IRON_INGOT to 2, SurvivalItemType.SOLAR_CRYSTAL to 1), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_miner_hammer", SurvivalItemType.MINER_HAMMER, 1, listOf(SurvivalItemType.MINERS_BRASS to 3, SurvivalItemType.IRON_INGOT to 2), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_inferno_blade", SurvivalItemType.INFERNO_BLADE, 1, listOf(SurvivalItemType.EMBER_CORE to 2, SurvivalItemType.OBSIDIAN to 4, SurvivalItemType.FIRE_CRYSTAL to 2), unlockLevel = 4, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_swiftness_boots", SurvivalItemType.SWIFTNESS_BOOTS, 1, listOf(SurvivalItemType.ANIMAL_WOOL to 2, SurvivalItemType.SOLAR_CRYSTAL to 2, SurvivalItemType.IRON_INGOT to 1), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_regen_ring", SurvivalItemType.REGEN_RING, 1, listOf(SurvivalItemType.IRON_INGOT to 2, SurvivalItemType.HEALING_POTION to 2, SurvivalItemType.GLOW_SPORE to 2), unlockLevel = 3, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_warrior_emblem", SurvivalItemType.WARRIOR_EMBLEM, 1, listOf(SurvivalItemType.MINERS_BRASS to 2, SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.FIRE_CRYSTAL to 1), unlockLevel = 3, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_miner_charm", SurvivalItemType.MINER_CHARM, 1, listOf(SurvivalItemType.MINERS_BRASS to 2, SurvivalItemType.COAL to 3, SurvivalItemType.TORCH to 2), unlockLevel = 2, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_lava_charm", SurvivalItemType.LAVA_CHARM, 1, listOf(SurvivalItemType.EMBER_CORE to 1, SurvivalItemType.OBSIDIAN to 3, SurvivalItemType.HEAT_MATERIAL to 2), unlockLevel = 3, workstation = WorkstationType.ANVIL),
        CraftRecipe("craft_ankh_shield", SurvivalItemType.ANKH_SHIELD, 1, listOf(SurvivalItemType.RUNE_TABLET to 2, SurvivalItemType.PROTECTIVE_AMULET to 1, SurvivalItemType.ICE_STONE to 1), unlockLevel = 4, workstation = WorkstationType.ANVIL),

        // --- 4. CAMPFIRE (Костёр — готовка и зелья) ---
        CraftRecipe("cook_dried_mushrooms", SurvivalItemType.DRIED_MUSHROOMS, 2, listOf(SurvivalItemType.MUSHROOM to 2), requiresCampfire = true, builderDiscountEligible = false, isCooking = true, workstation = WorkstationType.CAMPFIRE),
        CraftRecipe("cook_berry_pie", SurvivalItemType.BERRY_PIE, 1, listOf(SurvivalItemType.BERRY to 3, SurvivalItemType.BLUEBERRY to 1), requiresCampfire = true, builderDiscountEligible = false, isCooking = true, workstation = WorkstationType.CAMPFIRE),
        CraftRecipe("cook_mushroom_soup", SurvivalItemType.MUSHROOM_SOUP, 1, listOf(SurvivalItemType.MUSHROOM to 2, SurvivalItemType.GLOW_MUSHROOM to 1, SurvivalItemType.CARROT to 1), requiresCampfire = true, builderDiscountEligible = false, isCooking = true, workstation = WorkstationType.CAMPFIRE),
        CraftRecipe("cook_fruit_salad", SurvivalItemType.FRUIT_SALAD, 1, listOf(SurvivalItemType.RED_APPLE to 2, SurvivalItemType.FOREST_FRUIT to 1, SurvivalItemType.BERRY to 2), requiresCampfire = true, builderDiscountEligible = false, isCooking = true, workstation = WorkstationType.CAMPFIRE),
        CraftRecipe("cook_honey_treat", SurvivalItemType.HONEY_TREAT, 1, listOf(SurvivalItemType.HONEYCOMB to 2, SurvivalItemType.BERRY to 2, SurvivalItemType.ROYAL_NECTAR to 1), requiresCampfire = true, builderDiscountEligible = false, isCooking = true, workstation = WorkstationType.CAMPFIRE),
        CraftRecipe("craft_healing_potion", SurvivalItemType.HEALING_POTION, 1, listOf(SurvivalItemType.BERRY to 3, SurvivalItemType.GLOW_MUSHROOM to 1), requiresCampfire = true, builderDiscountEligible = false, isCooking = true, workstation = WorkstationType.CAMPFIRE)
    )
}

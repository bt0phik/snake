package com.example.survival.model

import androidx.compose.ui.graphics.Color

enum class ItemCategory(val titleRu: String) {
    RESOURCES("Ресурсы"),
    FOOD("Еда"),
    MATERIALS("Материалы"),
    TOOLS("Инструменты"),
    WEAPONS("Оружие"),
    RARE("Редкие"),
    SEEDS("Семена"),
    DECOR("Декорации")
}

enum class FoodEffectType {
    NONE,
    HASTE_MINING,
    SPEED_BOOST,
    COLD_SHIELD
}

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
    val coinValue: Int = 4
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
    OBSIDIAN("obsidian", "Обсидиан", "Чёрный вулканический камень исключительной прочности.", ItemCategory.RESOURCES, Color(0xFF33293F), Color(0xFF6B5685), coinValue = 14),
    FIRE_CRYSTAL("fire_crystal", "Огненный кристалл", "Пылающий кристалл из Огненных земель и катакомб.", ItemCategory.RESOURCES, Color(0xFFFF6833), Color(0xFFFFBE78), coinValue = 14),
    SOLAR_CRYSTAL("solar_crystal", "Солнечный кристалл", "Тёплый светящийся минерал пустынь и сот.", ItemCategory.RESOURCES, Color(0xFFF7B928), Color(0xFFFFF0A1), coinValue = 13),
    FROST_CRYSTAL("frost_crystal", "Снежный кристалл", "Морозный кристалл ледяных земель.", ItemCategory.RESOURCES, Color(0xFF4EB4F0), Color(0xFFC4EEFF), coinValue = 12),
    GLOW_SPORE("glow_spore", "Светящиеся споры", "Мягко светящиеся споры грибных пустошей и подземелий.", ItemCategory.RESOURCES, Color(0xFFF285D0), Color(0xFFFFD6F4), coinValue = 8),
    MUSHROOM_FIBER("mushroom_fiber", "Грибные волокна", "Гибкие волокна для тёплых блюд и тканей.", ItemCategory.RESOURCES, Color(0xFFC98FD6), Color(0xFFF0D4F7), coinValue = 6),
    ANIMAL_WOOL("animal_wool", "Пушистая шерсть", "Мягкий ресурс от приручённых зверьков базы.", ItemCategory.RESOURCES, Color(0xFFF7F2E8), Color(0xFFFFFFFF), coinValue = 10),

    // --- Materials (Материалы) ---
    IRON_INGOT("iron_ingot", "Железный слиток", "Выплавленное железо для прочных сундуков, кирок и оружия.", ItemCategory.MATERIALS, Color(0xFF9EB0C4), Color(0xFFDDE7F2), coinValue = 14),
    MAGIC_ESSENCE("magic_essence", "Эссенция магии", "Концентрированная магия леса и подземелий.", ItemCategory.MATERIALS, Color(0xFFB36BFF), Color(0xFFEBD4FF), coinValue = 16),
    ENERGY_SHARD("energy_shard", "Энергетический осколок", "Искрящийся осколок из глубин подземелий.", ItemCategory.MATERIALS, Color(0xFF36F2D6), Color(0xFFC2FFF5), coinValue = 18),
    HEAT_MATERIAL("heat_material", "Жаростойкий сплав", "Редкий термостойкий материал катакомб.", ItemCategory.MATERIALS, Color(0xFFE05936), Color(0xFFFFA87D), coinValue = 15),
    FLOWER_DYE("flower_dye", "Цветочный краситель", "Яркий пигмент из лепестков для декора и украшений.", ItemCategory.MATERIALS, Color(0xFFFF7AA8), Color(0xFFFFD66B), coinValue = 6),

    // --- Food & Apples (Еда и яблоки роста) ---
    RED_APPLE("surv_red_apple", "Красное яблоко", "Обычное яблоко: +3 к длине змейки, +18 голод, +12 HP.", ItemCategory.FOOD, Color(0xFFEB5E5E), Color(0xFFFFA6A6), hungerRestore = 18f, energyRestore = 10f, hpRestore = 12f, growthSegments = 3, coinValue = 5),
    GOLDEN_APPLE("surv_golden_apple", "Золотое яблоко", "Золотое яблоко: +6 к длине змейки, +35 голод, +30 HP и ускорение.", ItemCategory.FOOD, Color(0xFFF5BE3B), Color(0xFFFFF0A1), hungerRestore = 35f, energyRestore = 30f, hpRestore = 30f, growthSegments = 6, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 18f, coinValue = 18),
    MAGIC_APPLE("surv_magic_apple", "Магическое яблоко", "Магическое яблоко: +8 к длине змейки, +35 энергии и быстрая добыча.", ItemCategory.FOOD, Color(0xFFB16BFF), Color(0xFFF0D4FF), hungerRestore = 30f, energyRestore = 35f, hpRestore = 25f, growthSegments = 8, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 22f, coinValue = 24),
    RAINBOW_APPLE("surv_rainbow_apple", "Радужное яблоко", "Редкое радужное яблоко: +12 к длине змейки, полное восстановление!", ItemCategory.FOOD, Color(0xFFFF66B8), Color(0xFF70F5FF), hungerRestore = 60f, energyRestore = 60f, hpRestore = 50f, growthSegments = 12, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 28f, coinValue = 40),
    MUSHROOM("surv_mushroom", "Лесной гриб", "Сырой гриб (+12 голод, +6 энергия).", ItemCategory.FOOD, Color(0xFFD47B4A), Color(0xFFF5D8BA), hungerRestore = 12f, energyRestore = 6f, coinValue = 4),
    GLOW_MUSHROOM("surv_glow_mushroom", "Светящийся гриб", "Волшебный гриб (+16 голод, +14 энергия, ускорение добычи).", ItemCategory.FOOD, Color(0xFFE074D8), Color(0xFFFFCCF8), hungerRestore = 16f, energyRestore = 14f, hpRestore = 8f, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 15f, coinValue = 9),
    BERRY("surv_berry", "Лесные ягоды", "Спелые ягоды с кустов (+14 голод, +10 энергия, +6 HP).", ItemCategory.FOOD, Color(0xFFE34F73), Color(0xFFFFA3BA), hungerRestore = 14f, energyRestore = 10f, hpRestore = 6f, coinValue = 3),
    CARROT("surv_carrot", "Морковь", "Хрустящая морковь — любят кролики! (+16 голод, +10 энергия).", ItemCategory.FOOD, Color(0xFFF58831), Color(0xFF66BA7E), hungerRestore = 16f, energyRestore = 10f, coinValue = 4),
    BLUEBERRY("surv_blueberry", "Черника", "Ароматная черника (+15 голод, +15 энергия, +6 HP).", ItemCategory.FOOD, Color(0xFF4F7CE6), Color(0xFF9EC0FF), hungerRestore = 15f, energyRestore = 15f, hpRestore = 6f, coinValue = 5),
    FOREST_FRUIT("surv_forest_fruit", "Лесной плод", "Питательный лесной фрукт (+22 голод, +14 энергия, +10 HP).", ItemCategory.FOOD, Color(0xFF6BC47D), Color(0xFFC2F5CC), hungerRestore = 22f, energyRestore = 14f, hpRestore = 10f, coinValue = 6),
    MAGIC_FRUIT("surv_magic_fruit", "Магический фрукт", "Редкий плод: +4 к длине змейки, +25 голод и ускорение.", ItemCategory.FOOD, Color(0xFFB16BFF), Color(0xFFF0D4FF), hungerRestore = 25f, energyRestore = 25f, hpRestore = 15f, growthSegments = 4, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 20f, coinValue = 14),
    DRIED_MUSHROOMS("dried_mushrooms", "Сушёные грибы", "Приготовлены на костре (+32 голод, +22 энергия, быстрая добыча).", ItemCategory.FOOD, Color(0xFFB56E45), Color(0xFFEAD2B5), hungerRestore = 32f, energyRestore = 22f, hpRestore = 15f, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 25f, coinValue = 12),
    BERRY_PIE("berry_pie", "Ягодный пирог", "Тёплый сладкий пирог с костра (+45 голод, +35 энергия, ускорение).", ItemCategory.FOOD, Color(0xFFD96452), Color(0xFFFFD580), hungerRestore = 45f, energyRestore = 35f, hpRestore = 25f, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 30f, coinValue = 18),
    MUSHROOM_SOUP("mushroom_soup", "Грибной суп", "Согревающий суп (+40 голод, +40 энергия, защита от холода).", ItemCategory.FOOD, Color(0xFFE09F4B), Color(0xFFFFE7AD), hungerRestore = 40f, energyRestore = 40f, hpRestore = 25f, foodEffect = FoodEffectType.COLD_SHIELD, effectDurationSec = 45f, coinValue = 18),
    FRUIT_SALAD("fruit_salad", "Фруктовый салат", "Витаминное блюдо (+36 голод, +45 энергия, быстрая добыча).", ItemCategory.FOOD, Color(0xFF5CE092), Color(0xFFFF8AA8), hungerRestore = 36f, energyRestore = 45f, hpRestore = 22f, foodEffect = FoodEffectType.HASTE_MINING, effectDurationSec = 35f, coinValue = 16),
    HEALING_POTION("healing_potion", "Зелье восстановления", "Мгновенно лечит +60 здоровья и +35 энергии в бою и подземельях.", ItemCategory.FOOD, Color(0xFFE84F74), Color(0xFFFFCFE0), maxStack = 16, energyRestore = 35f, hpRestore = 60f, coinValue = 22),

    // --- Tools (Инструменты) ---
    WOOD_PICK("wood_pick", "Кирка", "Ускоряет добычу руд и камней (x1.35), пока лежит в инвентаре.", ItemCategory.TOOLS, Color(0xFF9C7248), Color(0xFFB8C4D0), maxStack = 1, coinValue = 15),
    ADVANCED_PICKAXE("advanced_pickaxe", "Улучшенная кирка", "Мощная кристалльная кирка: ускоряет всю добычу (x1.9).", ItemCategory.TOOLS, Color(0xFF39E6DC), Color(0xFFE6FFF9), maxStack = 1, coinValue = 42),

    // --- Weapons (Оружие) ---
    IRON_SPEAR("iron_spear", "Охранное копьё", "Надёжное оружие: удваивает урон по врагам и боссам подземелий.", ItemCategory.WEAPONS, Color(0xFF7D90A8), Color(0xFFE2ECF7), maxStack = 1, coinValue = 24),

    // --- Rare Exploration Items (Редкие предметы) ---
    EXPLORER_AMULET("explorer_amulet", "Амулет исследователя", "Увеличивает радиус открытия карты и обнаружения объектов.", ItemCategory.RARE, Color(0xFF39C9B8), Color(0xFFB8FFF6), maxStack = 1, coinValue = 45),
    PROTECTIVE_AMULET("protective_amulet", "Защитный амулет", "Снижает получаемый от врагов и ловушек урон на 40%.", ItemCategory.RARE, Color(0xFFE8A838), Color(0xFFFFF0C2), maxStack = 1, coinValue = 48),
    SPEED_CRYSTAL("speed_crystal", "Кристалл скорости", "Нажмите «Применить» для рывка скорости на 25с.", ItemCategory.RARE, Color(0xFF6B9EFF), Color(0xFFD6E6FF), maxStack = 16, foodEffect = FoodEffectType.SPEED_BOOST, effectDurationSec = 25f, coinValue = 25),
    TELEPORT_CRYSTAL("teleport_crystal", "Кристалл телепортации", "Мгновенно возвращает на поверхность в безопасный лагерь (0, 0).", ItemCategory.RARE, Color(0xFFB36BFF), Color(0xFF70F5FF), maxStack = 8, coinValue = 32),
    FOREST_TALISMAN("forest_talisman", "Лесной талисман", "Увеличивает шанс найти редкие растения и семена при добыче.", ItemCategory.RARE, Color(0xFF52B870), Color(0xFFC2FFD4), maxStack = 1, coinValue = 45),
    ICE_STONE("ice_stone", "Ледяной камень", "Защищает от холода снежных бурь, пока находится у вас.", ItemCategory.RARE, Color(0xFF5DC4F5), Color(0xFFE3F7FF), maxStack = 1, coinValue = 40),
    MAGIC_COMPASS("magic_compass", "Магический компас", "Показывает на мини-карте направление к ближайшим сундукам и подземельям.", ItemCategory.RARE, Color(0xFFE8A838), Color(0xFFFFF2A6), maxStack = 1, coinValue = 50),
    COLLECTOR_BAG("collector_bag", "Рюкзак", "Расширяет вместимость инвентаря на +8 слотов.", ItemCategory.RARE, Color(0xFFBA784E), Color(0xFFF5CBA7), maxStack = 1, coinValue = 45),
    ANCIENT_KEY("ancient_key", "Древний ключ", "Открывает запертые древние двери и старинные сундуки с артефактами.", ItemCategory.RARE, Color(0xFFFFD54F), Color(0xFFFFF7CC), maxStack = 16, coinValue = 30),

    // --- Seeds (Семена) ---
    BERRY_SEEDS("berry_seeds", "Семена ягод", "Можно посадить на свободной земле, чтобы вырастить куст ягод.", ItemCategory.SEEDS, Color(0xFF67BA59), Color(0xFFE85C7A), coinValue = 4),
    FLOWER_SEEDS("flower_seeds", "Семена цветов", "Выращивают яркие цветы для красителей и декора.", ItemCategory.SEEDS, Color(0xFFE89AC8), Color(0xFFFFF0A1), coinValue = 4),
    GLOW_SEEDS("glow_seeds", "Споровые семена", "Выращивают редкие светящиеся грибы.", ItemCategory.SEEDS, Color(0xFFA974FF), Color(0xFFEAD4FF), coinValue = 7),

    // --- Base Structures & Decor (Декорации и постройки) ---
    WOOD_WALL("wood_wall", "Деревянная стена", "Прочная стена для защиты и уюта вашей базы.", ItemCategory.DECOR, Color(0xFF9C6D44), Color(0xFFC28E5F), isPlaceable = true, blocksMovement = true, coinValue = 6),
    STONE_WALL("stone_wall", "Каменный блок", "Массивный каменный блок для крепости.", ItemCategory.DECOR, Color(0xFF7B8591), Color(0xFFAAB5C2), isPlaceable = true, blocksMovement = true, coinValue = 7),
    WOOD_FLOOR("wood_floor", "Деревянный пол", "Тёплый настил под ногами — змейка свободно ползает сверху.", ItemCategory.DECOR, Color(0xFFC29263), Color(0xFFE0B88D), isPlaceable = true, blocksMovement = false, coinValue = 4),
    FENCE("fence", "Деревянный забор", "Аккуратная ограда для огорода и загона.", ItemCategory.DECOR, Color(0xFFA6794E), Color(0xFFD6AC82), isPlaceable = true, blocksMovement = true, coinValue = 4),
    GATE("gate", "Ворота", "Ворота в стене — свободно пропускают вашу змейку.", ItemCategory.DECOR, Color(0xFF8C6239), Color(0xFFF2C97D), isPlaceable = true, blocksMovement = false, coinValue = 7),
    CHEST("chest", "Деревянный сундук", "Хранилище базы для переноса накопленных ресурсов.", ItemCategory.DECOR, Color(0xFFAD743B), Color(0xFFE8B954), isPlaceable = true, blocksMovement = false, coinValue = 12),
    IMPROVED_CHEST("improved_chest", "Улучшенный сундук", "Вместительный железный сундук, расширяет склад базы.", ItemCategory.DECOR, Color(0xFF5E7187), Color(0xFFF2C75C), isPlaceable = true, blocksMovement = false, coinValue = 28),
    CAMPFIRE("campfire", "Костёр", "Согревает ночью и позволяет готовить сытные блюда.", ItemCategory.DECOR, Color(0xFFE86A2C), Color(0xFFFFD15C), isPlaceable = true, blocksMovement = false, coinValue = 10),
    WORKBENCH("workbench", "Верстак", "Открывает доступ к продвинутому крафту, инструментам и постройкам.", ItemCategory.DECOR, Color(0xFF8F5F38), Color(0xFF5FA673), isPlaceable = true, blocksMovement = false, coinValue = 16),
    TORCH("torch", "Факел", "Ярко освещает базу ночью и тёмные подземелья.", ItemCategory.DECOR, Color(0xFFE68D2E), Color(0xFFFFEE88), isPlaceable = true, blocksMovement = false, coinValue = 5),
    WOOD_BRIDGE("wood_bridge", "Деревянный мост", "Удобный настил через лужи, пруды и озёра.", ItemCategory.DECOR, Color(0xFFB38252), Color(0xFFE3BA8B), isPlaceable = true, blocksMovement = false, coinValue = 10),
    RESOURCE_TRAP("resource_trap", "Ловушка для ресурсов", "Собирает древесину, камни и ягоды поблизости со временем.", ItemCategory.DECOR, Color(0xFF7D6B52), Color(0xFF4F9D7A), isPlaceable = true, blocksMovement = false, coinValue = 14),
    DECOR_PLANT("decor_plant", "Декоративный куст", "Уютное цветущее растение для украшения базы.", ItemCategory.DECOR, Color(0xFF56B373), Color(0xFFFFA8CC), isPlaceable = true, blocksMovement = false, coinValue = 6),
    FURNITURE_TABLE("furniture_table", "Уютный стол", "Деревянная мебель для обустройства домика.", ItemCategory.DECOR, Color(0xFFA16F47), Color(0xFFE6C59E), isPlaceable = true, blocksMovement = false, coinValue = 9),
    BED("bed", "Кровать", "Позволяет поспать ночью, восстановить здоровье, энергию и встретить утро.", ItemCategory.DECOR, Color(0xFFD95B66), Color(0xFFFFF5EB), isPlaceable = true, blocksMovement = false, coinValue = 18),
    LANTERN("lantern", "Фонарь", "Яркий мягкий свет для базы и глубоких подземелий.", ItemCategory.DECOR, Color(0xFF455466), Color(0xFFFFE57F), isPlaceable = true, blocksMovement = false, coinValue = 12),
    ANIMAL_PEN("animal_pen", "Уголок питомца", "Привлекает приручённых зверьков и приносит пушистые ресурсы.", ItemCategory.DECOR, Color(0xFF9C7A54), Color(0xFFFFD873), isPlaceable = true, blocksMovement = false, coinValue = 14);

    companion object {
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
    val isCooking: Boolean = false
)

object SurvivalRecipes {
    val all: List<CraftRecipe> = listOf(
        // Base Crafting
        CraftRecipe("wood_wall", SurvivalItemType.WOOD_WALL, 1, listOf(SurvivalItemType.WOOD to 5)),
        CraftRecipe("wood_floor", SurvivalItemType.WOOD_FLOOR, 2, listOf(SurvivalItemType.WOOD to 3)),
        CraftRecipe("fence", SurvivalItemType.FENCE, 2, listOf(SurvivalItemType.WOOD to 4)),
        CraftRecipe("gate", SurvivalItemType.GATE, 1, listOf(SurvivalItemType.WOOD to 5)),
        CraftRecipe("chest", SurvivalItemType.CHEST, 1, listOf(SurvivalItemType.WOOD to 8)),
        CraftRecipe("stone_wall", SurvivalItemType.STONE_WALL, 1, listOf(SurvivalItemType.STONE to 4)),
        CraftRecipe("campfire", SurvivalItemType.CAMPFIRE, 1, listOf(SurvivalItemType.WOOD to 6, SurvivalItemType.STONE to 3)),
        CraftRecipe("wood_bridge", SurvivalItemType.WOOD_BRIDGE, 2, listOf(SurvivalItemType.WOOD to 10)),
        CraftRecipe("workbench", SurvivalItemType.WORKBENCH, 1, listOf(SurvivalItemType.WOOD to 12)),
        CraftRecipe("torch", SurvivalItemType.TORCH, 2, listOf(SurvivalItemType.WOOD to 2, SurvivalItemType.COAL to 1)),
        CraftRecipe("resource_trap", SurvivalItemType.RESOURCE_TRAP, 1, listOf(SurvivalItemType.WOOD to 6, SurvivalItemType.STONE to 3), unlockLevel = 2),

        // Workbench Recipes
        CraftRecipe("iron_ingot", SurvivalItemType.IRON_INGOT, 1, listOf(SurvivalItemType.IRON_ORE to 2, SurvivalItemType.COAL to 1), requiresWorkbench = true, builderDiscountEligible = false),
        CraftRecipe("improved_chest", SurvivalItemType.IMPROVED_CHEST, 1, listOf(SurvivalItemType.WOOD to 10, SurvivalItemType.IRON_INGOT to 5), requiresWorkbench = true, unlockLevel = 2),
        CraftRecipe("wood_pick", SurvivalItemType.WOOD_PICK, 1, listOf(SurvivalItemType.WOOD to 6, SurvivalItemType.STONE to 4), requiresWorkbench = true),
        CraftRecipe("advanced_pickaxe", SurvivalItemType.ADVANCED_PICKAXE, 1, listOf(SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.CRYSTAL to 2), requiresWorkbench = true, unlockLevel = 2),
        CraftRecipe("iron_spear", SurvivalItemType.IRON_SPEAR, 1, listOf(SurvivalItemType.WOOD to 4, SurvivalItemType.IRON_INGOT to 3), requiresWorkbench = true, unlockLevel = 2),
        CraftRecipe("bed", SurvivalItemType.BED, 1, listOf(SurvivalItemType.WOOD to 8, SurvivalItemType.MUSHROOM_FIBER to 2), requiresWorkbench = true),
        CraftRecipe("bed_wool", SurvivalItemType.BED, 1, listOf(SurvivalItemType.WOOD to 8, SurvivalItemType.ANIMAL_WOOL to 2), requiresWorkbench = true),
        CraftRecipe("furniture_table", SurvivalItemType.FURNITURE_TABLE, 1, listOf(SurvivalItemType.WOOD to 6), requiresWorkbench = true),
        CraftRecipe("decor_plant", SurvivalItemType.DECOR_PLANT, 1, listOf(SurvivalItemType.WOOD to 2, SurvivalItemType.FLOWER_DYE to 2), requiresWorkbench = true),
        CraftRecipe("lantern", SurvivalItemType.LANTERN, 1, listOf(SurvivalItemType.IRON_INGOT to 2, SurvivalItemType.CRYSTAL to 1), requiresWorkbench = true, unlockLevel = 2),
        CraftRecipe("animal_pen", SurvivalItemType.ANIMAL_PEN, 1, listOf(SurvivalItemType.WOOD to 8, SurvivalItemType.BERRY to 4), requiresWorkbench = true),

        // Campfire Cooking & Potions
        CraftRecipe("cook_dried_mushrooms", SurvivalItemType.DRIED_MUSHROOMS, 2, listOf(SurvivalItemType.MUSHROOM to 2), requiresCampfire = true, builderDiscountEligible = false, isCooking = true),
        CraftRecipe("cook_berry_pie", SurvivalItemType.BERRY_PIE, 1, listOf(SurvivalItemType.BERRY to 3, SurvivalItemType.BLUEBERRY to 1), requiresCampfire = true, builderDiscountEligible = false, isCooking = true),
        CraftRecipe("cook_mushroom_soup", SurvivalItemType.MUSHROOM_SOUP, 1, listOf(SurvivalItemType.MUSHROOM to 2, SurvivalItemType.GLOW_MUSHROOM to 1, SurvivalItemType.CARROT to 1), requiresCampfire = true, builderDiscountEligible = false, isCooking = true),
        CraftRecipe("cook_fruit_salad", SurvivalItemType.FRUIT_SALAD, 1, listOf(SurvivalItemType.RED_APPLE to 2, SurvivalItemType.FOREST_FRUIT to 1, SurvivalItemType.BERRY to 2), requiresCampfire = true, builderDiscountEligible = false, isCooking = true),
        CraftRecipe("craft_healing_potion", SurvivalItemType.HEALING_POTION, 1, listOf(SurvivalItemType.BERRY to 3, SurvivalItemType.GLOW_MUSHROOM to 1), requiresCampfire = true, builderDiscountEligible = false, isCooking = true),

        // Magic & Exploration Gear
        CraftRecipe("craft_speed_crystal", SurvivalItemType.SPEED_CRYSTAL, 1, listOf(SurvivalItemType.CRYSTAL to 2, SurvivalItemType.MAGIC_ESSENCE to 1), requiresWorkbench = true, unlockLevel = 2, builderDiscountEligible = false),
        CraftRecipe("craft_teleport_crystal", SurvivalItemType.TELEPORT_CRYSTAL, 1, listOf(SurvivalItemType.CRYSTAL to 2, SurvivalItemType.ENERGY_SHARD to 1), requiresWorkbench = true, unlockLevel = 2, builderDiscountEligible = false),
        CraftRecipe("craft_protective_amulet", SurvivalItemType.PROTECTIVE_AMULET, 1, listOf(SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.CRYSTAL to 2), requiresWorkbench = true, unlockLevel = 2),
        CraftRecipe("craft_explorer_amulet", SurvivalItemType.EXPLORER_AMULET, 1, listOf(SurvivalItemType.IRON_INGOT to 3, SurvivalItemType.SOLAR_CRYSTAL to 2), requiresWorkbench = true, unlockLevel = 3),
        CraftRecipe("craft_collector_bag", SurvivalItemType.COLLECTOR_BAG, 1, listOf(SurvivalItemType.MUSHROOM_FIBER to 4, SurvivalItemType.ANIMAL_WOOL to 2), requiresWorkbench = true, unlockLevel = 2),
        CraftRecipe("craft_magic_compass", SurvivalItemType.MAGIC_COMPASS, 1, listOf(SurvivalItemType.IRON_INGOT to 2, SurvivalItemType.CRYSTAL to 2, SurvivalItemType.MAGIC_ESSENCE to 1), requiresWorkbench = true, unlockLevel = 3)
    )
}

package com.example.ui.survival

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BiomeType
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.model.ChestLootReveal
import com.example.survival.model.CraftRecipe
import com.example.survival.model.FoodEffectType
import com.example.survival.model.InventorySlot
import com.example.survival.model.ItemCategory
import com.example.survival.model.MerchantOffer
import com.example.survival.model.SkillBranch
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalPanel
import com.example.survival.model.SurvivalRecipes
import com.example.survival.model.SurvivalRenderState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SurvivalPauseDialog(
    state: SurvivalRenderState,
    onResume: () -> Unit,
    onNewWorld: () -> Unit,
    onExitMenu: () -> Unit
) {
    Dialog(onDismissRequest = onResume) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Пауза • Выживание", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "Уровень ${state.level} • Построек: ${state.structures.size} • Биомы: ${state.unlockedBiomes.size}/${BiomeType.entries.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("survival_resume_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Продолжить")
                }
                OutlinedButton(
                    onClick = onNewWorld,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("survival_new_world_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Новый мир выживания")
                }
                TextButton(
                    onClick = onExitMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("survival_exit_menu_button")
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Сохранить и в главное меню")
                }
            }
        }
    }
}

@Composable
fun SurvivalMapDialog(
    state: SurvivalRenderState,
    onClose: () -> Unit
) {
    val head = state.snakeSegments.firstOrNull()
    val tamedCount = state.creatures.count { it.tamed }
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Карта и разведка", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF141B24))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        val scale = size.minDimension / 62f
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f

                        for (pt in state.minimapPoints) {
                            val px = cx + pt.dx * scale
                            val py = cy + pt.dy * scale
                            val s = if (pt.kind == 1) scale * 2.8f else scale * 2.2f
                            drawRect(Color(pt.colorArgb), Offset(px - s * 0.5f, py - s * 0.5f), Size(s, s))
                        }
                        state.compassBearing?.let { (bx, by) ->
                            val ang = atan2(by, bx)
                            val r = size.minDimension * 0.44f
                            drawCircle(Color(0xFFFFD54F), 6.dp.toPx(), Offset(cx + cos(ang) * r, cy + sin(ang) * r))
                        }
                        drawCircle(Color.White, 5.dp.toPx(), Offset(cx, cy))
                    }
                }

                val layerText = if (state.isUnderground) {
                    state.currentDungeonType?.titleRu ?: "Подземелье"
                } else {
                    "Поверхность"
                }
                Text(
                    text = "Слой: $layerText • Координаты: (${head?.x ?: 0}, ${head?.y ?: 0})",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Длина змейки: ${state.snakeLength}/${state.maxSnakeLength} • Здоровье: ${state.hp.toInt()}/${state.maxHp.toInt()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Биом: ${state.currentBiome.titleRu} • Открыто биомов: ${state.unlockedBiomes.size}/${BiomeType.entries.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Погода: ${state.weather.titleRu} • Время: ${state.dayPhase.titleRu} • Питомцев рядом: $tamedCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SurvivalInventoryDialog(
    state: SurvivalRenderState,
    initialCategory: ItemCategory?,
    onClose: () -> Unit,
    onUseSlot: (Int) -> Unit,
    onDropSlot: (Int) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onSort: () -> Unit,
    onTransferToStorage: (Int) -> Unit,
    onWithdrawFromStorage: (Int) -> Unit
) {
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var selectedSlotIdx by remember { mutableStateOf<Int?>(null) }
    var swapSourceIdx by remember { mutableStateOf<Int?>(null) }
    var showStorageTab by remember { mutableStateOf(false) }

    val indexedSlots = state.inventory.mapIndexed { idx, slot -> idx to slot }
    val filteredSlots = if (selectedCategory == null) {
        indexedSlots
    } else {
        indexedSlots.filter { it.second.item?.category == selectedCategory || it.second.isEmpty }
    }
    val occupiedCount = state.inventory.count { !it.isEmpty }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
                .widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Инвентарь", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "Слоты: $occupiedCount / ${state.inventoryCapacity}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onSort, modifier = Modifier.size(48.dp).testTag("inventory_sort_button")) {
                            Icon(Icons.Rounded.Sort, contentDescription = "Сортировать")
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                        }
                    }
                }

                if (state.nearChest) {
                    TabRow(selectedTabIndex = if (showStorageTab) 1 else 0) {
                        Tab(selected = !showStorageTab, onClick = { showStorageTab = false }, text = { Text("Рюкзак") })
                        Tab(selected = showStorageTab, onClick = { showStorageTab = true }, text = {
                            Text("Склад базы (${state.baseStorage.count { !it.isEmpty }}/${state.baseStorageCapacity})")
                        })
                    }
                }

                if (showStorageTab && state.nearChest) {
                    Text(
                        text = "Нажмите на предмет склада, чтобы перенести его в инвентарь.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 68.dp),
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.baseStorage.mapIndexed { i, s -> i to s }) { (idx, slot) ->
                            InventorySlotTile(
                                slot = slot,
                                selected = false,
                                isSwapTarget = false,
                                onClick = { if (!slot.isEmpty) onWithdrawFromStorage(idx) }
                            )
                        }
                    }
                } else {
                    // 8 Category Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null; selectedSlotIdx = null },
                            label = { Text("Все") }
                        )
                        ItemCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat; selectedSlotIdx = null },
                                label = { Text(cat.titleRu) }
                            )
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 68.dp),
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSlots, key = { it.first }) { (idx, slot) ->
                            InventorySlotTile(
                                slot = slot,
                                selected = selectedSlotIdx == idx,
                                isSwapTarget = swapSourceIdx != null && swapSourceIdx != idx,
                                onClick = {
                                    val src = swapSourceIdx
                                    if (src != null) {
                                        onSwapSlots(src, idx)
                                        swapSourceIdx = null
                                        selectedSlotIdx = idx
                                    } else {
                                        selectedSlotIdx = if (slot.isEmpty) null else idx
                                    }
                                }
                            )
                        }
                    }

                    // Inspector & Action Buttons for Selected Slot
                    val activeIdx = selectedSlotIdx
                    val activeItem = activeIdx?.let { state.inventory.getOrNull(it)?.item }
                    if (activeIdx != null && activeItem != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ItemSwatchIcon(activeItem, sizeDp = 28)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(activeItem.titleRu, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(activeItem.descriptionRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val actionLabel = when {
                                        activeItem.isPlaceable -> "Поставить"
                                        activeItem.category == ItemCategory.SEEDS -> "Посадить"
                                        activeItem == SurvivalItemType.TELEPORT_CRYSTAL -> "Телепорт"
                                        activeItem == SurvivalItemType.HEALING_POTION -> "Выпить"
                                        activeItem == SurvivalItemType.SPEED_CRYSTAL -> "Применить"
                                        activeItem.hungerRestore > 0f || activeItem.growthSegments > 0 || activeItem.hpRestore > 0f || activeItem.foodEffect != FoodEffectType.NONE -> "Съесть"
                                        else -> null
                                    }
                                    if (actionLabel != null) {
                                        Button(
                                            onClick = { onUseSlot(activeIdx) },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.weight(1f).height(44.dp).testTag("inventory_use_button")
                                        ) {
                                            Text(actionLabel, maxLines = 1)
                                        }
                                    }
                                    if (state.nearChest) {
                                        OutlinedButton(
                                            onClick = { onTransferToStorage(activeIdx); selectedSlotIdx = null },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier.height(44.dp)
                                        ) {
                                            Icon(Icons.Rounded.Inventory2, contentDescription = "В сундук", modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("В склад", maxLines = 1)
                                        }
                                    }
                                    IconButton(
                                        onClick = { swapSourceIdx = if (swapSourceIdx == activeIdx) null else activeIdx },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Переместить в другой слот")
                                    }
                                    IconButton(
                                        onClick = { onDropSlot(activeIdx); selectedSlotIdx = null },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Выбросить")
                                    }
                                }
                                if (swapSourceIdx != null) {
                                    Text(
                                        text = "Нажмите на любой слот выше, чтобы переместить или объединить стопку.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventorySlotTile(
    slot: InventorySlot,
    selected: Boolean,
    isSwapTarget: Boolean,
    onClick: () -> Unit
) {
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        isSwapTarget -> Color(0xFFE8A838)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (slot.isEmpty) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        modifier = Modifier
            .height(74.dp)
            .border(if (selected || isSwapTarget) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        if (!slot.isEmpty && slot.item != null) {
            Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ItemSwatchIcon(slot.item, sizeDp = 24)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = slot.item.titleRu,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (slot.count > 1) {
                    Text(
                        text = "x${slot.count}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
            }
        }
    }
}

@Composable
fun ItemSwatchIcon(item: SurvivalItemType, sizeDp: Int = 26) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp / 3).dp))
            .background(item.primaryColor),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size((sizeDp * 0.42f).dp)
                .clip(CircleShape)
                .background(item.accentColor)
        )
    }
}

@Composable
fun SurvivalCraftingDialog(
    state: SurvivalRenderState,
    onClose: () -> Unit,
    onCraft: (CraftRecipe) -> Unit
) {
    var filterTab by remember { mutableIntStateOf(0) } // 0 All, 1 Basic, 2 Workbench, 3 Campfire Cooking
    val builderLvl = state.skillLevels[SkillBranch.BUILDER] ?: 0
    val filtered = SurvivalRecipes.all.filter { r ->
        when (filterTab) {
            1 -> !r.requiresWorkbench && !r.requiresCampfire
            2 -> r.requiresWorkbench
            3 -> r.requiresCampfire
            else -> true
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
                .widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Крафт и кухня", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = buildString {
                                append(if (state.nearWorkbench) "Верстак рядом • " else "Без верстака • ")
                                append(if (state.nearCampfire) "Костёр рядом" else "Без костра")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Все", "Базовые", "Верстак", "Костёр (Еда)").forEachIndexed { i, title ->
                        FilterChip(selected = filterTab == i, onClick = { filterTab = i }, label = { Text(title) })
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { recipe ->
                        val canCraft = SurvivalInventoryHelper.canCraft(
                            recipe = recipe,
                            inventory = state.inventory,
                            nearWorkbench = state.nearWorkbench,
                            nearCampfire = state.nearCampfire,
                            playerLevel = state.level,
                            unlockedRecipes = state.unlockedRecipes,
                            skillLevels = state.skillLevels
                        )
                        val levelLocked = state.level < recipe.unlockLevel && recipe.id !in state.unlockedRecipes
                        val stationMissing = (recipe.requiresWorkbench && !state.nearWorkbench) || (recipe.requiresCampfire && !state.nearCampfire)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ItemSwatchIcon(recipe.output, sizeDp = 34)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = if (recipe.outputCount > 1) "${recipe.output.titleRu} x${recipe.outputCount}" else recipe.output.titleRu,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = recipe.ingredients.joinToString(", ") { (item, qty) ->
                                            val eff = SurvivalInventoryHelper.effectiveIngredientCount(recipe, qty, builderLvl)
                                            val owned = SurvivalInventoryHelper.countItem(state.inventory, item)
                                            "${item.titleRu}: $owned/$eff"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (levelLocked) {
                                        Text("Откроется на уровне ${recipe.unlockLevel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                    } else if (stationMissing) {
                                        val stName = if (recipe.requiresWorkbench) "Подойдите к верстаку" else "Подойдите к костру"
                                        Text(stName, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE09132))
                                    }
                                }
                                Button(
                                    onClick = { onCraft(recipe) },
                                    enabled = canCraft,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.height(44.dp).testTag("craft_${recipe.id}_button")
                                ) {
                                    Text(if (recipe.isCooking) "Готовить" else "Создать")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SurvivalSkillsAndQuestsDialog(
    state: SurvivalRenderState,
    onClose: () -> Unit,
    onUpgradeSkill: (SkillBranch) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp)
                .widthIn(max = 540.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Развитие и задания", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "Ур. ${state.level} (${state.xp}/${state.xpForNextLevel}) • Длина ${state.snakeLength}/${state.maxSnakeLength} • Очки: ${state.skillPoints}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }

                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Навыки (${state.skillPoints})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Задания") })
                }

                if (tab == 0) {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SkillBranch.entries) { branch ->
                            val curLvl = state.skillLevels[branch] ?: 0
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(branch.color)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${branch.titleRu} • $curLvl/5", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(branch.summaryRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Button(
                                        onClick = { onUpgradeSkill(branch) },
                                        enabled = state.skillPoints > 0 && curLvl < 5,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(44.dp).testTag("skill_upgrade_${branch.id}")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Улучшить")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.quests, key = { it.id }) { q ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(q.titleRu, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        if (q.completed) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Выполнено", tint = Color(0xFF4F9D7A))
                                        } else {
                                            Text("+${q.rewardCoins} монет", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE8A838))
                                        }
                                    }
                                    Text(q.descriptionRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LinearProgressIndicator(
                                        progress = { q.progress.toFloat() / q.target.coerceAtLeast(1) },
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier.fillMaxWidth().height(6.dp)
                                    )
                                    Text("${q.progress} / ${q.target}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SurvivalMerchantDialog(
    state: SurvivalRenderState,
    onClose: () -> Unit,
    onTrade: (MerchantOffer) -> Unit
) {
    val npc = state.nearMerchant ?: return
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 600.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(npc.nameRu, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFE8A838), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ваши монеты: ${state.coins}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }

                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(npc.offers, key = { it.id }) { offer ->
                        val isSell = offer.sellSourceItem != null
                        val canExecute = if (isSell) {
                            SurvivalInventoryHelper.countItem(state.inventory, offer.sellSourceItem!!) >= offer.sellSourceCount
                        } else {
                            state.coins >= offer.costCoins
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ItemSwatchIcon(offer.rewardItem, sizeDp = 32)
                                Column(modifier = Modifier.weight(1f)) {
                                    if (isSell) {
                                        Text("Продать: ${offer.sellSourceItem!!.titleRu} x${offer.sellSourceCount}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text("Получите: +${offer.sellCoinsReward} монет", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE8A838))
                                    } else {
                                        Text("${offer.rewardItem.titleRu} x${offer.rewardCount}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(offer.rewardItem.descriptionRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                }
                                Button(
                                    onClick = { onTrade(offer) },
                                    enabled = canExecute,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSell) Color(0xFF2B6E57) else MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text(if (isSell) "+${offer.sellCoinsReward} м." else "${offer.costCoins} м.")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChestLootRevealDialog(
    reveal: ChestLootReveal,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .border(2.dp, reveal.tier.accentColor.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = reveal.tier.primaryColor.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = reveal.tier.titleRu,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = reveal.tier.accentColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                if (reveal.coinsGained > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFE8A838), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("+${reveal.coinsGained} монет", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    reveal.itemsGained.forEach { (item, count) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ItemSwatchIcon(item, sizeDp = 28)
                                Text(item.titleRu, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("x$count", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                reveal.unlockedRecipeTitle?.let { recipeTitle ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF4F9D7A).copy(alpha = 0.18f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Открыт редкий рецепт: $recipeTitle!",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF4F9D7A),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("chest_reveal_collect_button")
                ) {
                    Text("Забрать сокровища")
                }
            }
        }
    }
}

@Composable
fun SurvivalMenuOverlayHost(
    state: SurvivalRenderState,
    initialInventoryCategory: ItemCategory?,
    showMapDialog: Boolean,
    onDismissMapDialog: () -> Unit,
    onDismissChestReveal: () -> Unit,
    onClosePanel: () -> Unit,
    onResumeFromPause: () -> Unit,
    onNewSurvivalWorld: () -> Unit,
    onExitSurvivalToMenu: () -> Unit,
    onUseSlot: (Int) -> Unit,
    onDropSlot: (Int) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onSortInventory: () -> Unit,
    onTransferToStorage: (Int) -> Unit,
    onWithdrawFromStorage: (Int) -> Unit,
    onCraftRecipe: (CraftRecipe) -> Unit,
    onUpgradeSkill: (SkillBranch) -> Unit,
    onExecuteTrade: (MerchantOffer) -> Unit
) {
    if (state.isPaused) {
        SurvivalPauseDialog(
            state = state,
            onResume = onResumeFromPause,
            onNewWorld = onNewSurvivalWorld,
            onExitMenu = onExitSurvivalToMenu
        )
    } else if (state.chestReveal != null) {
        ChestLootRevealDialog(
            reveal = state.chestReveal,
            onDismiss = onDismissChestReveal
        )
    } else if (showMapDialog) {
        SurvivalMapDialog(state = state, onClose = onDismissMapDialog)
    } else {
        when (state.openPanel) {
            SurvivalPanel.INVENTORY -> SurvivalInventoryDialog(
                state = state,
                initialCategory = initialInventoryCategory,
                onClose = onClosePanel,
                onUseSlot = onUseSlot,
                onDropSlot = onDropSlot,
                onSwapSlots = onSwapSlots,
                onSort = onSortInventory,
                onTransferToStorage = onTransferToStorage,
                onWithdrawFromStorage = onWithdrawFromStorage
            )
            SurvivalPanel.CRAFTING -> SurvivalCraftingDialog(
                state = state,
                onClose = onClosePanel,
                onCraft = onCraftRecipe
            )
            SurvivalPanel.SKILLS_QUESTS -> SurvivalSkillsAndQuestsDialog(
                state = state,
                onClose = onClosePanel,
                onUpgradeSkill = onUpgradeSkill
            )
            SurvivalPanel.MERCHANT -> SurvivalMerchantDialog(
                state = state,
                onClose = onClosePanel,
                onTrade = onExecuteTrade
            )
            SurvivalPanel.NONE -> Unit
        }
    }
}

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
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
import com.example.survival.model.EquipmentGroup
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.FoodEffectType
import com.example.survival.model.IncomingTradeInvite
import com.example.survival.model.InventorySlot
import com.example.survival.model.ItemCategory
import com.example.survival.model.MerchantOffer
import com.example.survival.model.SkillBranch
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.SurvivalPanel
import com.example.survival.model.SurvivalRecipes
import com.example.survival.model.SurvivalRenderState
import com.example.survival.model.TradeSessionState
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
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copiedFeedback by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onResume) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Пауза • ${state.activeSlotName}",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Уровень ${state.level} • Построек: ${state.structures.size} • Биомы: ${state.unlockedBiomes.size}/${BiomeType.entries.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Сид мира: ${state.activeWorldSeed}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.activeWorldSeed.toString()))
                                    copiedFeedback = "Сид скопирован"
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать сид", modifier = Modifier.size(18.dp))
                            }
                        }
                        state.onlineRoomCode?.let { code ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Код сервера: $code",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF2B6E57),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(code))
                                        copiedFeedback = "Код $code скопирован"
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать код сервера", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        copiedFeedback?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = Color(0xFF2B6E57))
                        }
                    }
                }
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("survival_resume_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Продолжить")
                }
                if (state.multiplayerRoomLabel == null) {
                    OutlinedButton(
                        onClick = onNewWorld,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("survival_new_world_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Новый мир выживания")
                    }
                }
                TextButton(
                    onClick = onExitMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("survival_exit_menu_button")
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.multiplayerRoomLabel != null) "Выйти из сетевой игры" else "Сохранить и в главное меню")
                }
            }
        }
    }
}

@Composable
fun SurvivalMapDialog(
    state: SurvivalRenderState,
    onRefreshMap: () -> Unit = {},
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        InteractiveMapOverlay(
            state = state,
            onRefreshMap = onRefreshMap,
            onClose = onClose
        )
    }
}

@Composable
fun SurvivalInventoryDialog(
    state: SurvivalRenderState,
    initialCategory: ItemCategory?,
    startOnEquipmentTab: Boolean = false,
    onClose: () -> Unit,
    onUseSlot: (Int) -> Unit,
    onEquipSlot: (Int, EquipmentSlot?) -> Unit,
    onUnequipSlot: (EquipmentSlot) -> Unit,
    onDropSlot: (Int) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onSort: () -> Unit,
    onTransferToStorage: (Int) -> Unit,
    onWithdrawFromStorage: (Int) -> Unit
) {
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var selectedSlotIdx by remember { mutableStateOf<Int?>(null) }
    var selectedEquipSlot by remember { mutableStateOf<EquipmentSlot?>(null) }
    var swapSourceIdx by remember { mutableStateOf<Int?>(null) }
    // Tabs: 0 = Backpack, 1 = Equipment, 2 = Storage (if nearChest)
    var activeTab by remember(startOnEquipmentTab) { mutableIntStateOf(if (startOnEquipmentTab) 1 else 0) }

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
                .fillMaxWidth(0.95f)
                .heightIn(max = 660.dp)
                .widthIn(max = 580.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (activeTab == 1) "Экипировка" else "Инвентарь",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Слоты: $occupiedCount / ${state.inventoryCapacity} • Надето: ${state.equipment.values.count { it != null }}/11",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeTab == 0) {
                            IconButton(onClick = onSort, modifier = Modifier.size(48.dp).testTag("inventory_sort_button")) {
                                Icon(Icons.Rounded.Sort, contentDescription = "Сортировать")
                            }
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                        }
                    }
                }

                TabRow(selectedTabIndex = activeTab) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Рюкзак") },
                        modifier = Modifier.testTag("tab_backpack")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Экипировка") },
                        modifier = Modifier.testTag("tab_equipment")
                    )
                    if (state.nearChest) {
                        Tab(
                            selected = activeTab == 2,
                            onClick = { activeTab = 2 },
                            text = { Text("Склад (${state.baseStorage.count { !it.isEmpty }})") },
                            modifier = Modifier.testTag("tab_storage")
                        )
                    }
                }

                when (activeTab) {
                    1 -> {
                        // DEDICATED EQUIPMENT TAB
                        EquipmentTabContent(
                            state = state,
                            selectedSlot = selectedEquipSlot,
                            onSelectSlot = { selectedEquipSlot = if (selectedEquipSlot == it) null else it },
                            onUnequipSlot = { slot ->
                                onUnequipSlot(slot)
                                selectedEquipSlot = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    2 -> {
                        if (!state.nearChest) {
                            activeTab = 0
                        } else {
                            Text(
                                text = "Нажмите на предмет склада, чтобы перенести его в рюкзак.",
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
                        }
                    }

                    else -> {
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

                        val activeIdx = selectedSlotIdx
                        val activeItem = activeIdx?.let { state.inventory.getOrNull(it)?.item }
                        if (activeIdx != null && activeItem != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ItemVectorIcon(activeItem, sizeDp = 34.dp, showRarityFrame = true)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = activeItem.titleRu,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = activeItem.effectiveRarity.color
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = activeItem.effectiveRarity.color.copy(alpha = 0.16f)
                                                ) {
                                                    Text(
                                                        text = activeItem.effectiveRarity.titleRu,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = activeItem.effectiveRarity.color,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(activeItem.descriptionRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = "Где найти: ${activeItem.obtainHintRu}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    // Comparison Card if item is Equippable
                                    activeItem.equipStats?.let { eqStats ->
                                        val targetSlot = SurvivalInventoryHelper.resolveTargetSlotForItem(activeItem, state.equipment)
                                        val currentInSlot = targetSlot?.let { state.equipment[it] }
                                        val cmpText = buildEquipComparisonText(activeItem, currentInSlot)
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Слот: ${targetSlot?.titleRu ?: eqStats.primarySlot.titleRu} • ${if (currentInSlot == null) "Пусто" else "Надето: ${currentInSlot.titleRu}"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = cmpText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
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
                                        if (activeItem.equipStats != null) {
                                            Button(
                                                onClick = { onEquipSlot(activeIdx, null); selectedSlotIdx = null },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp),
                                                modifier = Modifier.weight(1f).height(44.dp).testTag("inventory_equip_button")
                                            ) {
                                                Text(
                                                    if (activeItem.equipStats.primarySlot == EquipmentSlot.QUICK_ITEM) "В быстрый слот" else "Надеть",
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (state.nearChest) {
                                            OutlinedButton(
                                                onClick = { onTransferToStorage(activeIdx); selectedSlotIdx = null },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                                modifier = Modifier.height(44.dp)
                                            ) {
                                                Icon(Icons.Rounded.Inventory2, contentDescription = "В склад", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        IconButton(
                                            onClick = { swapSourceIdx = if (swapSourceIdx == activeIdx) null else activeIdx },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Переместить")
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
}

@Composable
private fun EquipmentTabContent(
    state: SurvivalRenderState,
    selectedSlot: EquipmentSlot?,
    onSelectSlot: (EquipmentSlot) -> Unit,
    onUnequipSlot: (EquipmentSlot) -> Unit,
    modifier: Modifier = Modifier
) {
    val bonuses = state.equipmentBonuses
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Summary Stats Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Суммарные характеристики", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Физ. защита: ${(bonuses.physicalDefense * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Text("Маг. защита: ${(bonuses.magicDefense * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Атака: ${bonuses.attackDamage.toInt()} (+${bonuses.magicDamage.toInt()} маг.)", style = MaterialTheme.typography.labelMedium)
                    Text("Крит: ${(bonuses.critChance * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Скорость: ${(bonuses.speedMultiplier * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Text("Добыча: ${(bonuses.miningMultiplier * 100).toInt()}% • +HP: ${bonuses.maxHpBonus.toInt()}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Grouped Slots with Contours & Empty Slot Titles
        EquipmentGroup.entries.forEach { group ->
            val groupIcon: ImageVector = when (group) {
                EquipmentGroup.ARMOR -> Icons.Rounded.Checkroom
                EquipmentGroup.ACCESSORIES -> Icons.Rounded.AutoAwesome
                EquipmentGroup.TOOLS -> Icons.Rounded.Build
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(groupIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(group.titleRu, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                val groupSlots = EquipmentSlot.entries.filter { it.group == group }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupSlots.forEach { slot ->
                        val equipped = state.equipment[slot]
                        val isSel = selectedSlot == slot
                        Surface(
                            onClick = { onSelectSlot(slot) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (equipped != null) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 84.dp)
                                .border(
                                    width = if (isSel) 2.dp else 1.dp,
                                    color = when {
                                        isSel -> MaterialTheme.colorScheme.primary
                                        equipped != null -> equipped.primaryColor.copy(alpha = 0.7f)
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .testTag("equip_slot_${slot.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (equipped != null) {
                                    ItemSwatchIcon(equipped, sizeDp = 24)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = equipped.titleRu,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = slot.titleRu,
                                        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = slot.titleRu,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected Equipment Slot Inspector + Unequip Button
        selectedSlot?.let { slot ->
            val equipped = state.equipment[slot]
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (equipped != null) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ItemSwatchIcon(equipped, sizeDp = 30)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${slot.titleRu}: ${equipped.titleRu}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(equipped.descriptionRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { onUnequipSlot(slot) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(44.dp).testTag("unequip_slot_button")
                        ) {
                            Text("Снять")
                        }
                    }
                } else {
                    Text(
                        text = "${slot.titleRu}: слот пуст. Выберите предмет во вкладке «Рюкзак», чтобы надеть.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

private fun buildEquipComparisonText(candidate: SurvivalItemType, current: SurvivalItemType?): String {
    val c = candidate.equipStats ?: return ""
    val cur = current?.equipStats
    val parts = ArrayList<String>()
    fun fmt(label: String, newV: Float, oldV: Float, pct: Boolean = false) {
        val diff = newV - oldV
        if (kotlin.math.abs(diff) < 0.005f && kotlin.math.abs(newV) < 0.005f) return
        val vStr = if (pct) "${(newV * 100).toInt()}%" else "${newV.toInt()}"
        val dStr = if (diff > 0.005f) {
            if (pct) " (+${(diff * 100).toInt()}%)" else " (+${diff.toInt()})"
        } else if (diff < -0.005f) {
            if (pct) " (${(diff * 100).toInt()}%)" else " (${diff.toInt()})"
        } else ""
        parts.add("$label $vStr$dStr")
    }
    fmt("Физ.защ", c.physicalDefense, cur?.physicalDefense ?: 0f, pct = true)
    fmt("Маг.защ", c.magicDefense, cur?.magicDefense ?: 0f, pct = true)
    fmt("Урон", c.attackBonus, cur?.attackBonus ?: 0f)
    fmt("Магия", c.magicDamageBonus, cur?.magicDamageBonus ?: 0f)
    fmt("Крит", c.critBonus, cur?.critBonus ?: 0f, pct = true)
    fmt("Скорость", c.speedBonus, cur?.speedBonus ?: 0f, pct = true)
    fmt("Добыча", c.miningSpeedBonus, cur?.miningSpeedBonus ?: 0f, pct = true)
    return if (parts.isEmpty()) "Эффект слота активен" else parts.joinToString(" • ")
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
        slot.item != null && slot.item.effectiveRarity != com.example.survival.model.ItemRarity.COMMON ->
            slot.item.effectiveRarity.color.copy(alpha = 0.65f)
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
                    ItemSwatchIcon(slot.item, sizeDp = 26)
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
    ItemVectorIcon(item = item, sizeDp = sizeDp.dp, showRarityFrame = false)
}

@Composable
fun SurvivalCraftingDialog(
    state: SurvivalRenderState,
    onClose: () -> Unit,
    onCraft: (CraftRecipe) -> Unit,
    onClaimHoldingSlot: () -> Unit
) {
    var filterTab by remember { mutableIntStateOf(0) } // 0 All, 1 Basic, 2 Workbench, 3 Armor & Gear, 4 Kitchen
    val builderLvl = state.skillLevels[SkillBranch.BUILDER] ?: 0
    val filtered = SurvivalRecipes.all.filter { r ->
        when (filterTab) {
            1 -> !r.requiresWorkbench && !r.requiresCampfire && r.output.equipStats == null
            2 -> r.requiresWorkbench && r.output.equipStats == null
            3 -> r.output.equipStats != null
            4 -> r.requiresCampfire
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
                .fillMaxWidth(0.95f)
                .heightIn(max = 660.dp)
                .widthIn(max = 580.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Крафт и кузня", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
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

                // Temporary Craft Holding Cell ("Ячейка получения")
                state.craftHoldingSlot?.let { hold ->
                    val holdItem = hold.item
                    if (holdItem != null && hold.count > 0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFFD54F).copy(alpha = 0.22f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFE8A838), RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ItemSwatchIcon(holdItem, sizeDp = 28)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ячейка получения", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE09132))
                                    Text("${holdItem.titleRu} x${hold.count}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                }
                                Button(
                                    onClick = onClaimHoldingSlot,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(44.dp).testTag("claim_holding_slot_button")
                                ) {
                                    Text("Забрать")
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Все", "Базовые", "Верстак", "Броня и оружие", "Костёр (Еда)").forEachIndexed { i, title ->
                        FilterChip(selected = filterTab == i, onClick = { filterTab = i }, label = { Text(title) })
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { recipe ->
                        val canCraftIngredients = SurvivalInventoryHelper.canCraft(
                            recipe = recipe,
                            inventory = state.inventory,
                            nearWorkbench = state.nearWorkbench,
                            nearCampfire = state.nearCampfire,
                            playerLevel = state.level,
                            unlockedRecipes = state.unlockedRecipes,
                            skillLevels = state.skillLevels
                        )
                        val fitCount = if (canCraftIngredients) {
                            SurvivalInventoryHelper.simulateCraftOutputFit(
                                recipe = recipe,
                                inventory = state.inventory,
                                capacity = state.inventoryCapacity,
                                builderLevel = builderLvl
                            )
                        } else 1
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
                                    } else if (canCraftIngredients && fitCount == 0) {
                                        Text("Недостаточно места в инвентаре", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Button(
                                    onClick = { onCraft(recipe) },
                                    enabled = canCraftIngredients,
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
fun IncomingTradePromptDialog(
    invite: IncomingTradeInvite,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Dialog(onDismissRequest = onDecline) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Text("Предложение обмена", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "Игрок ${invite.fromPlayerName} предлагает обменяться предметами и монетами.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Отклонить")
                    }
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Открыть обмен")
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerTradeDialog(
    state: SurvivalRenderState,
    trade: TradeSessionState,
    onAdjustItem: (SurvivalItemType, Int) -> Unit,
    onAdjustCoins: (Int) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val distinctOwned = remember(state.inventory) {
        state.inventory.mapNotNull { it.item }.distinct()
    }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 650.dp)
                .widthIn(max = 580.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Обмен с ${trade.partnerName}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Отменить обмен")
                    }
                }

                // 2-Column Side-by-Side Offer Comparison
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // YOUR OFFER
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                1.5.dp,
                                if (trade.myConfirmed) Color(0xFF4F9D7A) else Color.Transparent,
                                RoundedCornerShape(16.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (trade.myConfirmed) "Вы (Подтверждено)" else "Вы отдаёте",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (trade.myConfirmed) Color(0xFF4F9D7A) else MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFE8A838), modifier = Modifier.size(16.dp))
                                Text("${trade.myCoins}", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { onAdjustCoins(-5) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "-5 монет", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onAdjustCoins(5) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Add, contentDescription = "+5 монет", modifier = Modifier.size(16.dp))
                                }
                            }
                            if (trade.myOffer.isEmpty()) {
                                Text("Пусто", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                trade.myOffer.forEach { entry ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ItemSwatchIcon(entry.item, 18)
                                        Text("${entry.item.titleRu} x${entry.count}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        IconButton(onClick = { onAdjustItem(entry.item, -1) }, modifier = Modifier.size(26.dp)) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Убрать", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // PARTNER OFFER
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                1.5.dp,
                                if (trade.partnerConfirmed) Color(0xFF4F9D7A) else Color.Transparent,
                                RoundedCornerShape(16.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (trade.partnerConfirmed) "${trade.partnerName} (Готов)" else "Вы получите",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (trade.partnerConfirmed) Color(0xFF4F9D7A) else MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = Color(0xFFE8A838), modifier = Modifier.size(16.dp))
                                Text("${trade.partnerCoins}", style = MaterialTheme.typography.labelLarge)
                            }
                            if (trade.partnerOffer.isEmpty()) {
                                Text("Пусто", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                trade.partnerOffer.forEach { entry ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ItemSwatchIcon(entry.item, 18)
                                        Text("${entry.item.titleRu} x${entry.count}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                // Add items from your backpack
                Text("Добавить из рюкзака:", style = MaterialTheme.typography.labelMedium)
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(distinctOwned) { item ->
                        val owned = SurvivalInventoryHelper.countItem(state.inventory, item)
                        val offered = trade.myOffer.firstOrNull { it.item == item }?.count ?: 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ItemSwatchIcon(item, 24)
                                Text("${item.titleRu} ($offered/$owned)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                FilledTonalAddButton(enabled = offered < owned, onClick = { onAdjustItem(item, 1) })
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Отмена")
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = !trade.myConfirmed,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("trade_confirm_button")
                    ) {
                        Text(if (trade.myConfirmed) "Ожидаем партнёра..." else "Подтвердить")
                    }
                }
            }
        }
    }
}

@Composable
private fun FilledTonalAddButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 10.dp),
        modifier = Modifier.height(38.dp)
    ) {
        Text("+1")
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
fun ActiveChestDialog(
    state: SurvivalRenderState,
    onTakeFromChest: (Int) -> Unit,
    onTakeAll: () -> Unit,
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 520.dp)
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Содержимое сундука", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "Нажмите на предмет, чтобы забрать его в рюкзак",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть сундук")
                    }
                }

                if (state.activeChestSlots.isEmpty()) {
                    Text(
                        text = "Сундук пуст.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 72.dp),
                        modifier = Modifier.weight(1f, fill = false).heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.activeChestSlots.mapIndexed { idx, s -> idx to s }) { (idx, slot) ->
                            InventorySlotTile(
                                slot = slot,
                                selected = false,
                                isSwapTarget = false,
                                onClick = { if (!slot.isEmpty) onTakeFromChest(idx) }
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onClose,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Закрыть")
                    }
                    Button(
                        onClick = onTakeAll,
                        enabled = state.activeChestSlots.any { !it.isEmpty },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("chest_take_all_button")
                    ) {
                        Text("Забрать всё")
                    }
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
    onEquipSlot: (Int, EquipmentSlot?) -> Unit,
    onUnequipSlot: (EquipmentSlot) -> Unit,
    onDropSlot: (Int) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onSortInventory: () -> Unit,
    onTransferToStorage: (Int) -> Unit,
    onWithdrawFromStorage: (Int) -> Unit,
    onCraftRecipe: (CraftRecipe) -> Unit,
    onClaimHoldingSlot: () -> Unit,
    onUpgradeSkill: (SkillBranch) -> Unit,
    onExecuteTrade: (MerchantOffer) -> Unit,
    onRespondTradeInvite: (Boolean) -> Unit,
    onAdjustTradeItem: (SurvivalItemType, Int) -> Unit,
    onAdjustTradeCoins: (Int) -> Unit,
    onConfirmTrade: () -> Unit,
    onCancelTrade: () -> Unit,
    onRefreshMap: () -> Unit = {},
    onTakeFromChest: (Int) -> Unit = {},
    onTakeAllFromChest: () -> Unit = {},
    onCloseChest: () -> Unit = {}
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
    } else if (state.activeChestNodeId != null) {
        ActiveChestDialog(
            state = state,
            onTakeFromChest = onTakeFromChest,
            onTakeAll = onTakeAllFromChest,
            onClose = onCloseChest
        )
    } else if (state.incomingTrade != null) {
        IncomingTradePromptDialog(
            invite = state.incomingTrade,
            onAccept = { onRespondTradeInvite(true) },
            onDecline = { onRespondTradeInvite(false) }
        )
    } else if (showMapDialog) {
        SurvivalMapDialog(
            state = state,
            onRefreshMap = onRefreshMap,
            onClose = onDismissMapDialog
        )
    } else {
        when (state.openPanel) {
            SurvivalPanel.INVENTORY, SurvivalPanel.EQUIPMENT -> SurvivalInventoryDialog(
                state = state,
                initialCategory = initialInventoryCategory,
                startOnEquipmentTab = state.openPanel == SurvivalPanel.EQUIPMENT,
                onClose = onClosePanel,
                onUseSlot = onUseSlot,
                onEquipSlot = onEquipSlot,
                onUnequipSlot = onUnequipSlot,
                onDropSlot = onDropSlot,
                onSwapSlots = onSwapSlots,
                onSort = onSortInventory,
                onTransferToStorage = onTransferToStorage,
                onWithdrawFromStorage = onWithdrawFromStorage
            )
            SurvivalPanel.CRAFTING -> SurvivalCraftingDialog(
                state = state,
                onClose = onClosePanel,
                onCraft = onCraftRecipe,
                onClaimHoldingSlot = onClaimHoldingSlot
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
            SurvivalPanel.TRADE -> state.activeTrade?.let { trade ->
                PlayerTradeDialog(
                    state = state,
                    trade = trade,
                    onAdjustItem = onAdjustTradeItem,
                    onAdjustCoins = onAdjustTradeCoins,
                    onConfirm = onConfirmTrade,
                    onCancel = onCancelTrade
                )
            }
            SurvivalPanel.NONE -> Unit
        }
    }
}

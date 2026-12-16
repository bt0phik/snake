package com.example.ui.survival

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Place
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
import com.example.model.SnakeSkin
import com.example.survival.engine.SurvivalInventoryHelper
import com.example.survival.model.ChestLootReveal
import com.example.survival.model.CraftRecipe
import com.example.survival.model.EquipmentGroup
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.EvolutionBranch
import com.example.survival.model.EvolutionTreeCatalog
import com.example.survival.model.FoodEffectType
import com.example.survival.model.FurnaceSmeltCatalog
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
import com.example.survival.model.WorkstationType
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
    onAddMapPin: (Int, Int, String) -> Unit = { _, _, _ -> },
    onRemoveMapPin: (String) -> Unit = {},
    onTeleportToPlayer: (String) -> Unit = {},
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        InteractiveMapOverlay(
            state = state,
            onRefreshMap = onRefreshMap,
            onAddMapPin = onAddMapPin,
            onRemoveMapPin = onRemoveMapPin,
            onTeleportToPlayer = onTeleportToPlayer,
            onClose = onClose
        )
    }
}

@Composable
fun SurvivalInventoryDialog(
    state: SurvivalRenderState,
    @Suppress("UNUSED_PARAMETER") initialCategory: ItemCategory?,
    startOnEquipmentTab: Boolean = false,
    onClose: () -> Unit,
    onUseSlot: (Int) -> Unit,
    onEquipSlot: (Int, EquipmentSlot?) -> Unit,
    onUnequipSlot: (EquipmentSlot) -> Unit,
    onDropSlot: (Int) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    onSplitSlot: (Int) -> Unit = {},
    onSort: () -> Unit,
    onTransferToStorage: (Int) -> Unit,
    onWithdrawFromStorage: (Int) -> Unit
) {
    var selectedSlotIdx by remember { mutableStateOf<Int?>(null) }
    var selectedEquipSlot by remember { mutableStateOf<EquipmentSlot?>(null) }
    var swapSourceIdx by remember { mutableStateOf<Int?>(null) }
    // Tabs: 0 = Backpack, 1 = Equipment, 2 = Storage (if nearChest)
    var activeTab by remember(startOnEquipmentTab) { mutableIntStateOf(if (startOnEquipmentTab) 1 else 0) }

    val indexedSlots = state.inventory.mapIndexed { idx, slot -> idx to slot }
    val occupiedCount = state.inventory.count { !it.isEmpty }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.96f else 0.95f)
                    .heightIn(max = minOf(660.dp, (maxHeight * 0.95f).coerceAtLeast(240.dp)))
                    .widthIn(max = if (isLandscape) 740.dp else 580.dp)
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
                        // DEDICATED EQUIPMENT TAB WITH SLOT-SPECIFIC PICKER
                        EquipmentTabContent(
                            state = state,
                            selectedSlot = selectedEquipSlot,
                            onSelectSlot = { selectedEquipSlot = if (selectedEquipSlot == it) null else it },
                            onEquipSlot = { invIdx, eqSlot ->
                                onEquipSlot(invIdx, eqSlot)
                            },
                            onUnequipSlot = { slot ->
                                onUnequipSlot(slot)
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
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 68.dp),
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(indexedSlots, key = { it.first }) { (idx, slot) ->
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
                                            activeItem == SurvivalItemType.PLAYER_TELEPORT_POTION -> "К игроку"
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
                                        val activeSlotObj = state.inventory.getOrNull(activeIdx)
                                        if (activeSlotObj != null && activeSlotObj.count > 1) {
                                            IconButton(
                                                onClick = { onSplitSlot(activeIdx) },
                                                modifier = Modifier.size(44.dp).testTag("inventory_split_button")
                                            ) {
                                                Icon(Icons.Rounded.CallSplit, contentDescription = "Разделить стопку")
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
}

@Composable
private fun EquipmentTabContent(
    state: SurvivalRenderState,
    selectedSlot: EquipmentSlot?,
    onSelectSlot: (EquipmentSlot) -> Unit,
    onEquipSlot: (Int, EquipmentSlot) -> Unit,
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
                        val compatibleCount = state.inventory.count {
                            val st = it.item?.equipStats
                            st != null && st.acceptsSlot(slot)
                        }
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
                                        compatibleCount > 0 -> Color(0xFF4F9D7A).copy(alpha = 0.65f)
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
                                        tint = if (compatibleCount > 0) Color(0xFF4F9D7A) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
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
                                    if (compatibleCount > 0) {
                                        Text(
                                            text = "Доступно: $compatibleCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF4F9D7A)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected Equipment Slot Inspector + Compatible Inventory Picker
        selectedSlot?.let { slot ->
            val equipped = state.equipment[slot]
            val compatibleInBag = state.inventory.mapIndexedNotNull { idx, invSlot ->
                val it = invSlot.item
                if (it != null && invSlot.count > 0 && it.equipStats?.acceptsSlot(slot) == true) {
                    idx to invSlot
                } else null
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.80f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (equipped != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                            text = "Слот «${slot.titleRu}» пуст",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Text(
                        text = if (compatibleInBag.isEmpty()) {
                            "В рюкзаке пока нет подходящих предметов для этого слота."
                        } else {
                            "Доступные предметы в рюкзаке:"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    compatibleInBag.forEach { (invIdx, invSlot) ->
                        val item = invSlot.item ?: return@forEach
                        val deltaText = buildEquipComparisonText(item, equipped)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ItemVectorIcon(item, sizeDp = 28.dp, showRarityFrame = true)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = if (invSlot.count > 1) "${item.titleRu} x${invSlot.count}" else item.titleRu,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = item.effectiveRarity.color
                                        )
                                    }
                                    Text(
                                        text = deltaText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onEquipSlot(invIdx, slot) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.height(40.dp).testTag("pick_equip_${slot.id}_$invIdx")
                                ) {
                                    Text(if (equipped == null) "Надеть" else "Заменить")
                                }
                            }
                        }
                    }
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
    initialStationTab: WorkstationType? = null,
    onOpenFurnace: () -> Unit = {},
    onClose: () -> Unit,
    onCraft: (CraftRecipe) -> Unit,
    onClaimHoldingSlot: () -> Unit
) {
    // 0 Все, 1 Вручную, 2 Верстак, 3 Наковальня, 4 Печь, 5 Костёр
    var filterTab by remember(initialStationTab) {
        mutableIntStateOf(
            when (initialStationTab) {
                WorkstationType.HAND -> 1
                WorkstationType.WORKBENCH -> 2
                WorkstationType.ANVIL -> 3
                WorkstationType.FURNACE -> 4
                WorkstationType.CAMPFIRE -> 5
                null -> 0
            }
        )
    }
    val builderLvl = state.skillLevels[SkillBranch.BUILDER] ?: 0
    val filtered = SurvivalRecipes.all.filter { r ->
        when (filterTab) {
            1 -> r.workstation == WorkstationType.HAND
            2 -> r.workstation == WorkstationType.WORKBENCH
            3 -> r.workstation == WorkstationType.ANVIL
            4 -> false
            5 -> r.workstation == WorkstationType.CAMPFIRE
            else -> true
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.96f else 0.95f)
                    .heightIn(max = minOf(660.dp, (maxHeight * 0.95f).coerceAtLeast(240.dp)))
                    .widthIn(max = if (isLandscape) 740.dp else 580.dp)
            ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (filterTab == 3) "Кузня (Наковальня)" else "Крафт и станции",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        val activeStations = buildList {
                            if (state.nearWorkbench) add("Верстак")
                            if (state.nearAnvil) add("Наковальня")
                            if (state.nearFurnace) add("Печь")
                            if (state.nearCampfire) add("Костёр")
                        }
                        Text(
                            text = if (activeStations.isEmpty()) {
                                "Доступно: только ручной крафт"
                            } else {
                                "Рядом: ${activeStations.joinToString(" • ")}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeStations.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF66D98A)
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
                                    modifier = Modifier.height(48.dp).testTag("claim_holding_slot_button")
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
                    listOf("Все", "Вручную", "Верстак", "Наковальня", "Печь", "Костёр").forEachIndexed { i, title ->
                        FilterChip(
                            selected = filterTab == i,
                            onClick = { filterTab = i },
                            label = { Text(title) },
                            modifier = Modifier.testTag("craft_tab_$i")
                        )
                    }
                }

                if (filterTab == 4) {
                    // Furnace Smelting Guide + shortcut to placed Furnace
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFFF8C38).copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFFF8C38).copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ItemSwatchIcon(SurvivalItemType.FURNACE, sizeDp = 34)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Плавка в реальном времени", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            text = if (state.nearFurnace) {
                                                "Печь рядом! Откройте её, чтобы загрузить руду и топливо."
                                            } else {
                                                "Скрафтите Печь на Верстаке, установите на земле и подойдите к ней."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (state.nearFurnace) {
                                        Button(
                                            onClick = onOpenFurnace,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp).testTag("open_nearby_furnace_button")
                                        ) {
                                            Text("Открыть")
                                        }
                                    }
                                }
                            }
                        }
                        items(FurnaceSmeltCatalog.displayRecipes, key = { it.input.id }) { smelt ->
                            val ownedIn = SurvivalInventoryHelper.countItem(state.inventory, smelt.input)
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
                                    ItemSwatchIcon(smelt.output, sizeDp = 34)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${smelt.output.titleRu} x${smelt.outputCount}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Сырьё: ${smelt.input.titleRu} x${smelt.inputCount} (у вас: $ownedIn) • Топливо: уголь / дерево / воск",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${smelt.smeltDurationSec}с",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFFFA84D)
                                    )
                                }
                            }
                        }
                    }
                } else {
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
                                skillLevels = state.skillLevels,
                                nearFurnace = state.nearFurnace,
                                nearAnvil = state.nearAnvil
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
                            val stationMissing = when (recipe.workstation) {
                                WorkstationType.HAND -> false
                                WorkstationType.WORKBENCH -> !state.nearWorkbench
                                WorkstationType.CAMPFIRE -> !state.nearCampfire
                                WorkstationType.ANVIL -> !state.nearAnvil
                                WorkstationType.FURNACE -> !state.nearFurnace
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
                                    ItemSwatchIcon(recipe.output, sizeDp = 34)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = if (recipe.outputCount > 1) "${recipe.output.titleRu} x${recipe.outputCount}" else recipe.output.titleRu,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                            ) {
                                                Text(
                                                    text = recipe.workstation.titleRu,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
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
                                            val stName = when (recipe.workstation) {
                                                WorkstationType.WORKBENCH -> "Подойдите к верстаку"
                                                WorkstationType.CAMPFIRE -> "Подойдите к костру"
                                                WorkstationType.ANVIL -> "Подойдите к наковальне"
                                                WorkstationType.FURNACE -> "Подойдите к печи"
                                                WorkstationType.HAND -> ""
                                            }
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
                                        modifier = Modifier.height(48.dp).testTag("craft_${recipe.id}_button")
                                    ) {
                                        Text(
                                            when (recipe.workstation) {
                                                WorkstationType.CAMPFIRE -> "Готовить"
                                                WorkstationType.ANVIL -> "Ковать"
                                                else -> "Создать"
                                            }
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
}

@Composable
fun SurvivalFurnaceDialog(
    state: SurvivalRenderState,
    onClose: () -> Unit,
    onDepositInput: (slotIdx: Int, count: Int) -> Unit,
    onDepositFuel: (slotIdx: Int, count: Int) -> Unit,
    onWithdrawInput: () -> Unit,
    onWithdrawFuel: () -> Unit,
    onTakeOutput: () -> Unit
) {
    val furnace = state.activeFurnaceState
    val smeltRatio = if (furnace != null && furnace.smeltDurationSec > 0.05f) {
        (furnace.smeltProgress / furnace.smeltDurationSec).coerceIn(0f, 1f)
    } else 0f
    val fuelRatio = if (furnace != null && furnace.burnTotalSec > 0.05f) {
        (furnace.burnRemainingSec / furnace.burnTotalSec).coerceIn(0f, 1f)
    } else 0f

    val inputCandidates = remember(state.inventory) {
        state.inventory.mapIndexedNotNull { idx, slot ->
            val it = slot.item ?: return@mapIndexedNotNull null
            if (slot.count > 0 && FurnaceSmeltCatalog.findSmeltRecipe(it) != null) idx to slot else null
        }
    }
    val fuelCandidates = remember(state.inventory) {
        state.inventory.mapIndexedNotNull { idx, slot ->
            val it = slot.item ?: return@mapIndexedNotNull null
            if (slot.count > 0 && FurnaceSmeltCatalog.fuelBurnDurationSec(it) > 0f) idx to slot else null
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.96f else 0.95f)
                    .heightIn(max = minOf(680.dp, (maxHeight * 0.95f).coerceAtLeast(240.dp)))
                    .widthIn(max = if (isLandscape) 720.dp else 560.dp)
            ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ItemSwatchIcon(SurvivalItemType.FURNACE, sizeDp = 34)
                        Column {
                            Text("Печь для плавки", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = if (furnace?.isBurning == true) {
                                    "Горит: ${furnace.burnRemainingSec.toInt()}с • Плавка ${(smeltRatio * 100).toInt()}%"
                                } else {
                                    "Загрузите сырьё и топливо"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (furnace?.isBurning == true) Color(0xFFFFA23A) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp).testTag("furnace_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть печь")
                    }
                }

                // Active Furnace Chamber (Input + Fuel -> Fire -> Output)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Input & Fuel column
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FurnaceChamberSlotCard(
                                    label = "Сырьё",
                                    item = furnace?.inputItem,
                                    count = furnace?.inputCount ?: 0,
                                    emptyHint = "Руда / песок / дрова",
                                    accent = Color(0xFF5EB8FF),
                                    testTag = "furnace_input_slot",
                                    onClick = onWithdrawInput
                                )
                                FurnaceChamberSlotCard(
                                    label = "Топливо",
                                    item = furnace?.fuelItem,
                                    count = furnace?.fuelCount ?: 0,
                                    emptyHint = "Уголь / дерево / воск",
                                    accent = Color(0xFFFF8C38),
                                    testTag = "furnace_fuel_slot",
                                    onClick = onWithdrawFuel
                                )
                            }

                            // Center Flame + Progress indicator
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.width(84.dp)
                            ) {
                                Canvas(modifier = Modifier.size(44.dp)) {
                                    val w = size.width
                                    val h = size.height
                                    val isLit = furnace?.isBurning == true
                                    drawCircle(
                                        color = if (isLit) Color(0xFFFF682B).copy(alpha = 0.25f) else Color(0xFF343B46),
                                        radius = w * 0.45f
                                    )
                                    if (isLit) {
                                        drawCircle(Color(0xFFFF7A26), radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.56f))
                                        drawCircle(Color(0xFFFFE57F), radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.58f))
                                    } else {
                                        drawCircle(Color(0xFF6B7380), radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.56f))
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { smeltRatio },
                                    color = Color(0xFF66D98A),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth().height(7.dp)
                                )
                                LinearProgressIndicator(
                                    progress = { fuelRatio },
                                    color = Color(0xFFFF8C38),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth().height(5.dp)
                                )
                            }

                            // Output column
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FurnaceChamberSlotCard(
                                    label = "Готово",
                                    item = furnace?.outputItem,
                                    count = furnace?.outputCount ?: 0,
                                    emptyHint = "Пусто",
                                    accent = Color(0xFF66D98A),
                                    testTag = "furnace_output_slot",
                                    onClick = onTakeOutput
                                )
                                Button(
                                    onClick = onTakeOutput,
                                    enabled = (furnace?.outputItem != null && furnace.outputCount > 0),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("furnace_take_output_button")
                                ) {
                                    Text("Забрать")
                                }
                            }
                        }
                    }
                }

                // Backpack candidates for Input & Fuel
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "Загрузить сырьё для плавки",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (inputCandidates.isEmpty()) {
                        item {
                            Text(
                                text = "В рюкзаке нет руды, песка, обсидиана, сот или древесины.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(inputCandidates, key = { "in_${it.first}" }) { (slotIdx, slot) ->
                            val item = slot.item ?: return@items
                            val recipe = FurnaceSmeltCatalog.findSmeltRecipe(item)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ItemSwatchIcon(item, sizeDp = 28)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${item.titleRu} x${slot.count}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                        if (recipe != null) {
                                            Text(
                                                text = "-> ${recipe.output.titleRu} x${recipe.outputCount} (за ${recipe.inputCount} шт.)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF66D98A)
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onDepositInput(slotIdx, 1) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(48.dp).testTag("furnace_add_in_1_${item.id}")
                                    ) {
                                        Text("+1")
                                    }
                                    Button(
                                        onClick = { onDepositInput(slotIdx, slot.count) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(48.dp).testTag("furnace_add_in_all_${item.id}")
                                    ) {
                                        Text("Всё")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Добавить топливо",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (fuelCandidates.isEmpty()) {
                        item {
                            Text(
                                text = "В рюкзаке нет угля, древесины или воска для растопки.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(fuelCandidates, key = { "fu_${it.first}" }) { (slotIdx, slot) ->
                            val item = slot.item ?: return@items
                            val sec = FurnaceSmeltCatalog.fuelBurnDurationSec(item).toInt()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ItemSwatchIcon(item, sizeDp = 28)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${item.titleRu} x${slot.count}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                        Text("Горение: +${sec}с на 1 шт.", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFA84D))
                                    }
                                    OutlinedButton(
                                        onClick = { onDepositFuel(slotIdx, 1) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(48.dp).testTag("furnace_add_fuel_1_${item.id}")
                                    ) {
                                        Text("+1")
                                    }
                                    Button(
                                        onClick = { onDepositFuel(slotIdx, slot.count) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(48.dp).testTag("furnace_add_fuel_all_${item.id}")
                                    ) {
                                        Text("Всё")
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
}

@Composable
private fun FurnaceChamberSlotCard(
    label: String,
    item: SurvivalItemType?,
    count: Int,
    emptyHint: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .border(1.5.dp, if (item != null && count > 0) accent.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = item != null && count > 0, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (item != null && count > 0) {
                ItemSwatchIcon(item, sizeDp = 28)
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
                    Text("${item.titleRu} x$count", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
                    Text(emptyHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun SurvivalSkillsAndQuestsDialog(
    state: SurvivalRenderState,
    onClose: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val totalUnlockedEvo = state.evolutionLevels.values.sum()
    val maxEvoPoints = EvolutionTreeCatalog.all.sumOf { it.maxLevel }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.96f else 0.95f)
                    .heightIn(max = minOf(660.dp, (maxHeight * 0.95f).coerceAtLeast(240.dp)))
                    .widthIn(max = if (isLandscape) 740.dp else 580.dp)
            ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Эволюция и задания", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "Ур. ${state.level} (${state.xp}/${state.xpForNextLevel}) • Длина ${state.snakeLength}/${state.maxSnakeLength} • Эволюция $totalUnlockedEvo/$maxEvoPoints",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }

                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Дерево эволюции") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Задания") })
                }

                if (tab == 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Способности открываются только в мире: находите Бастионы, Алтари змея, Источники и Обсерватории и проходите их испытания.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(EvolutionBranch.entries) { branch ->
                            val abilities = EvolutionTreeCatalog.byBranch(branch)
                            val branchLevel = abilities.sumOf { state.evolutionLevels[it.id] ?: 0 }
                            val branchMax = abilities.sumOf { it.maxLevel }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, branch.color.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(branch.color)
                                            )
                                            Text(
                                                text = branch.titleRu,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                        Text(
                                            text = "$branchLevel/$branchMax",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = branch.color
                                        )
                                    }
                                    Text(
                                        text = branch.locationHintRu,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    abilities.forEach { ab ->
                                        val curLvl = (state.evolutionLevels[ab.id] ?: 0).coerceIn(0, ab.maxLevel)
                                        val unlocked = curLvl > 0
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (unlocked) branch.color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(
                                                    1.dp,
                                                    if (unlocked) branch.color.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .testTag("evo_node_${ab.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                                    contentDescription = if (unlocked) "Открыто" else "Требуется испытание",
                                                    tint = if (unlocked) branch.color else MaterialTheme.colorScheme.outline,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "${ab.tier}. ${ab.titleRu}",
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = "$curLvl/${ab.maxLevel}",
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                            color = if (unlocked) branch.color else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Text(
                                                        text = ab.descriptionRu,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = ab.unlockSourceRu,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = branch.color.copy(alpha = 0.85f)
                                                    )
                                                }
                                            }
                                        }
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${q.progress} / ${q.target}", style = MaterialTheme.typography.labelSmall)
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            q.rewardItem?.let { item ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    ItemSwatchIcon(item = item, sizeDp = 16)
                                                    Text(
                                                        "x${q.rewardItemCount.coerceAtLeast(1)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            q.rewardSkinId?.let { skinId ->
                                                val skin = SnakeSkin.fromId(skinId)
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = skin.headColor.copy(alpha = 0.2f),
                                                    border = androidx.compose.foundation.BorderStroke(1.dp, skin.headColor.copy(alpha = 0.5f))
                                                ) {
                                                    Text(
                                                        text = "Скин: ${skin.titleRu}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = skin.headColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.94f else 0.94f)
                    .heightIn(max = minOf(600.dp, (maxHeight * 0.95f).coerceAtLeast(240.dp)))
                    .widthIn(max = if (isLandscape) 700.dp else 520.dp)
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
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.96f else 0.95f)
                    .heightIn(max = minOf(650.dp, (maxHeight * 0.95f).coerceAtLeast(240.dp)))
                    .widthIn(max = if (isLandscape) 740.dp else 580.dp)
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
    onTakeChestItem: (Int, Int?) -> Unit,
    onStoreToChest: (Int, Int?) -> Unit,
    onSwapChestSlots: (Int, Int) -> Unit,
    onSplitChestSlot: (Int) -> Unit,
    onSwapInventorySlots: (Int, Int) -> Unit,
    onSplitInventorySlot: (Int) -> Unit,
    onTakeAll: () -> Unit,
    onClose: () -> Unit
) {
    // Pair<pane, index> where pane is "chest" or "inv"
    var selectedRef by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var swapSourceRef by remember { mutableStateOf<Pair<String, Int>?>(null) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.96f else 0.95f)
                    .heightIn(max = minOf(720.dp, (maxHeight * 0.95f).coerceAtLeast(240.dp)))
                    .widthIn(max = if (isLandscape) 740.dp else 580.dp)
            ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeChestTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Сверху — сундук • Снизу — ваш рюкзак",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(
                            onClick = onTakeAll,
                            enabled = state.activeChestSlots.any { !it.isEmpty },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(40.dp).testTag("chest_take_all_button")
                        ) {
                            Text("Забрать всё")
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть сундук")
                        }
                    }
                }

                // CHEST PANE (top)
                Text(
                    text = "Сундук (${state.activeChestSlots.count { !it.isEmpty }}/${state.activeChestSlots.size})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFE8A838)
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 64.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 185.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(state.activeChestSlots.mapIndexed { idx, s -> idx to s }, key = { "ch_${it.first}" }) { (idx, slot) ->
                        val ref = "chest" to idx
                        InventorySlotTile(
                            slot = slot,
                            selected = selectedRef == ref,
                            isSwapTarget = swapSourceRef != null && swapSourceRef != ref,
                            onClick = {
                                val src = swapSourceRef
                                if (src != null) {
                                    if (src.first == "chest") {
                                        onSwapChestSlots(src.second, idx)
                                    } else {
                                        onStoreToChest(src.second, null)
                                    }
                                    swapSourceRef = null
                                    selectedRef = if (state.activeChestSlots.getOrNull(idx)?.isEmpty == false) ref else null
                                } else {
                                    selectedRef = if (slot.isEmpty) null else ref
                                }
                            }
                        )
                    }
                }

                // CONTEXT INSPECTOR / ACTION BAR FOR SELECTED ITEM
                val curSel = selectedRef
                val selSlot = when (curSel?.first) {
                    "chest" -> state.activeChestSlots.getOrNull(curSel.second)
                    "inv" -> state.inventory.getOrNull(curSel.second)
                    else -> null
                }
                val selItem = selSlot?.item
                if (curSel != null && selSlot != null && selItem != null && selSlot.count > 0) {
                    val isFromChest = curSel.first == "chest"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ItemVectorIcon(selItem, sizeDp = 28.dp, showRarityFrame = true)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${selItem.titleRu} x${selSlot.count}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = selItem.effectiveRarity.color
                                    )
                                    Text(
                                        text = selItem.descriptionRu,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isFromChest) onTakeChestItem(curSel.second, 1)
                                        else onStoreToChest(curSel.second, 1)
                                        selectedRef = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text(if (isFromChest) "Взять 1" else "Положить 1", maxLines = 1)
                                }
                                Button(
                                    onClick = {
                                        if (isFromChest) onTakeChestItem(curSel.second, null)
                                        else onStoreToChest(curSel.second, null)
                                        selectedRef = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text(if (isFromChest) "Забрать всё" else "Сложить", maxLines = 1)
                                }
                                if (selSlot.count > 1) {
                                    IconButton(
                                        onClick = {
                                            if (isFromChest) onSplitChestSlot(curSel.second)
                                            else onSplitInventorySlot(curSel.second)
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Rounded.CallSplit, contentDescription = "Разделить")
                                    }
                                }
                                IconButton(
                                    onClick = { swapSourceRef = if (swapSourceRef == curSel) null else curSel },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Переместить")
                                }
                            }
                        }
                    }
                }

                // BACKPACK PANE (bottom)
                Text(
                    text = "Рюкзак (${state.inventory.count { !it.isEmpty }}/${state.inventoryCapacity})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 64.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(state.inventory.mapIndexed { idx, s -> idx to s }, key = { "inv_${it.first}" }) { (idx, slot) ->
                        val ref = "inv" to idx
                        InventorySlotTile(
                            slot = slot,
                            selected = selectedRef == ref,
                            isSwapTarget = swapSourceRef != null && swapSourceRef != ref,
                            onClick = {
                                val src = swapSourceRef
                                if (src != null) {
                                    if (src.first == "inv") {
                                        onSwapInventorySlots(src.second, idx)
                                    } else {
                                        onTakeChestItem(src.second, null)
                                    }
                                    swapSourceRef = null
                                    selectedRef = if (state.inventory.getOrNull(idx)?.isEmpty == false) ref else null
                                } else {
                                    selectedRef = if (slot.isEmpty) null else ref
                                }
                            }
                        )
                    }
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
    onSplitInventorySlot: (Int) -> Unit = {},
    onSortInventory: () -> Unit,
    onTransferToStorage: (Int) -> Unit,
    onWithdrawFromStorage: (Int) -> Unit,
    onCraftRecipe: (CraftRecipe) -> Unit,
    onClaimHoldingSlot: () -> Unit,
    onExecuteTrade: (MerchantOffer) -> Unit,
    onRespondTradeInvite: (Boolean) -> Unit,
    onAdjustTradeItem: (SurvivalItemType, Int) -> Unit,
    onAdjustTradeCoins: (Int) -> Unit,
    onConfirmTrade: () -> Unit,
    onCancelTrade: () -> Unit,
    onRefreshMap: () -> Unit = {},
    onAddMapPin: (Int, Int, String) -> Unit = { _, _, _ -> },
    onRemoveMapPin: (String) -> Unit = {},
    onTeleportToPlayer: (String) -> Unit = {},
    onTakeChestItem: (Int, Int?) -> Unit = { _, _ -> },
    onStoreToChest: (Int, Int?) -> Unit = { _, _ -> },
    onSwapChestSlots: (Int, Int) -> Unit = { _, _ -> },
    onSplitChestSlot: (Int) -> Unit = {},
    onTakeAllFromChest: () -> Unit = {},
    onCloseChest: () -> Unit = {},
    onOpenNearestFurnace: () -> Unit = {},
    onDepositFurnaceInput: (Int, Int) -> Unit = { _, _ -> },
    onDepositFurnaceFuel: (Int, Int) -> Unit = { _, _ -> },
    onWithdrawFurnaceInput: () -> Unit = {},
    onWithdrawFurnaceFuel: () -> Unit = {},
    onTakeFurnaceOutput: () -> Unit = {}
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
            onTakeChestItem = onTakeChestItem,
            onStoreToChest = onStoreToChest,
            onSwapChestSlots = onSwapChestSlots,
            onSplitChestSlot = onSplitChestSlot,
            onSwapInventorySlots = onSwapSlots,
            onSplitInventorySlot = onSplitInventorySlot,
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
            onAddMapPin = onAddMapPin,
            onRemoveMapPin = onRemoveMapPin,
            onTeleportToPlayer = onTeleportToPlayer,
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
                onSplitSlot = onSplitInventorySlot,
                onSort = onSortInventory,
                onTransferToStorage = onTransferToStorage,
                onWithdrawFromStorage = onWithdrawFromStorage
            )
            SurvivalPanel.CRAFTING, SurvivalPanel.ANVIL -> SurvivalCraftingDialog(
                state = state,
                initialStationTab = if (state.openPanel == SurvivalPanel.ANVIL) WorkstationType.ANVIL else null,
                onOpenFurnace = onOpenNearestFurnace,
                onClose = onClosePanel,
                onCraft = onCraftRecipe,
                onClaimHoldingSlot = onClaimHoldingSlot
            )
            SurvivalPanel.FURNACE -> SurvivalFurnaceDialog(
                state = state,
                onClose = onClosePanel,
                onDepositInput = onDepositFurnaceInput,
                onDepositFuel = onDepositFurnaceFuel,
                onWithdrawInput = onWithdrawFurnaceInput,
                onWithdrawFuel = onWithdrawFurnaceFuel,
                onTakeOutput = onTakeFurnaceOutput
            )
            SurvivalPanel.SKILLS_QUESTS -> SurvivalSkillsAndQuestsDialog(
                state = state,
                onClose = onClosePanel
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

package com.example.survival.engine

import com.example.survival.model.ArmorMaterialTier
import com.example.survival.model.ComputedEquipmentBonuses
import com.example.survival.model.CraftRecipe
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.InventorySlot
import com.example.survival.model.SkillBranch
import com.example.survival.model.SurvivalItemType
import com.example.survival.model.WorkstationType
import kotlin.math.max

object SurvivalInventoryHelper {

    fun effectiveCapacity(
        slots: List<InventorySlot>,
        gathererLevel: Int,
        baseCapacity: Int = 20
    ): Int {
        val bagBonus = if (slots.any { it.item == SurvivalItemType.COLLECTOR_BAG }) 8 else 0
        return baseCapacity + bagBonus + gathererLevel * 2
    }

    fun normalizeSlots(slots: MutableList<InventorySlot>, capacity: Int) {
        while (slots.size < capacity) slots.add(InventorySlot())
        if (slots.size > capacity) {
            while (slots.size > capacity && slots.last().isEmpty) {
                slots.removeAt(slots.lastIndex)
            }
        }
    }

    fun countItem(slots: List<InventorySlot>, item: SurvivalItemType): Int =
        slots.sumOf { if (it.item == item) it.count else 0 }

    /**
     * Checks how many units of [item] (up to [amount]) can actually fit in [slots] within [capacity],
     * trying existing partial stacks first, then empty slots.
     */
    fun calculateFitCount(
        slots: List<InventorySlot>,
        capacity: Int,
        item: SurvivalItemType,
        amount: Int
    ): Int {
        if (amount <= 0) return 0
        var space = 0
        val limit = minOf(capacity, slots.size)
        for (i in 0 until limit) {
            val sl = slots[i]
            if (sl.item == item && sl.count < item.maxStack) {
                space += (item.maxStack - sl.count)
            }
        }
        val extraEmptySlots = max(0, capacity - slots.size)
        val existingEmptySlots = (0 until limit).count { slots[it].isEmpty }
        space += (existingEmptySlots + extraEmptySlots) * item.maxStack
        return minOf(amount, space)
    }

    /**
     * Simulates deducting recipe ingredients first (in case consuming a stack frees a slot!)
     * and returns how many units of [recipe.output] can fit into the resulting inventory.
     */
    fun simulateCraftOutputFit(
        recipe: CraftRecipe,
        inventory: List<InventorySlot>,
        capacity: Int,
        builderLevel: Int
    ): Int {
        val sim = inventory.map { it.copy() }.toMutableList()
        normalizeSlots(sim, capacity)
        for ((item, qty) in recipe.ingredients) {
            val eff = effectiveIngredientCount(recipe, qty, builderLevel)
            if (!removeItem(sim, item, eff)) return 0
        }
        return calculateFitCount(sim, capacity, recipe.output, recipe.outputCount)
    }

    fun addItem(
        slots: MutableList<InventorySlot>,
        capacity: Int,
        item: SurvivalItemType,
        amount: Int
    ): Int {
        normalizeSlots(slots, capacity)
        var remaining = amount
        for (i in slots.indices) {
            if (remaining <= 0) break
            val cur = slots[i]
            if (cur.item == item && cur.count < item.maxStack) {
                val add = minOf(remaining, item.maxStack - cur.count)
                slots[i] = InventorySlot(item, cur.count + add)
                remaining -= add
            }
        }
        for (i in slots.indices) {
            if (remaining <= 0) break
            if (slots[i].isEmpty) {
                val add = minOf(remaining, item.maxStack)
                slots[i] = InventorySlot(item, add)
                remaining -= add
            }
        }
        return amount - remaining
    }

    fun removeItem(slots: MutableList<InventorySlot>, item: SurvivalItemType, amount: Int): Boolean {
        if (countItem(slots, item) < amount) return false
        var remaining = amount
        for (i in slots.lastIndex downTo 0) {
            if (remaining <= 0) break
            val cur = slots[i]
            if (cur.item == item) {
                if (cur.count <= remaining) {
                    remaining -= cur.count
                    slots[i] = InventorySlot()
                } else {
                    slots[i] = InventorySlot(item, cur.count - remaining)
                    remaining = 0
                }
            }
        }
        return true
    }

    fun swapOrMergeSlots(slots: MutableList<InventorySlot>, fromIdx: Int, toIdx: Int) {
        if (fromIdx !in slots.indices || toIdx !in slots.indices || fromIdx == toIdx) return
        val a = slots[fromIdx]
        val b = slots[toIdx]
        if (a.isEmpty) return
        if (!b.isEmpty && a.item == b.item && a.item != null) {
            val space = a.item.maxStack - b.count
            if (space > 0) {
                val move = minOf(a.count, space)
                slots[toIdx] = InventorySlot(a.item, b.count + move)
                val left = a.count - move
                slots[fromIdx] = if (left > 0) InventorySlot(a.item, left) else InventorySlot()
                return
            }
        }
        slots[fromIdx] = b
        slots[toIdx] = a
    }

    fun splitSlot(
        slots: MutableList<InventorySlot>,
        capacity: Int,
        slotIdx: Int,
        amountToSplit: Int? = null
    ): Boolean {
        normalizeSlots(slots, capacity)
        if (slotIdx !in slots.indices) return false
        val sl = slots[slotIdx]
        val item = sl.item ?: return false
        if (sl.count <= 1) return false
        val emptyIdx = (0 until minOf(capacity, slots.size)).firstOrNull { slots[it].isEmpty } ?: return false
        val move = (amountToSplit ?: (sl.count / 2)).coerceIn(1, sl.count - 1)
        slots[slotIdx] = InventorySlot(item, sl.count - move)
        slots[emptyIdx] = InventorySlot(item, move)
        return true
    }

    fun transferBetweenContainers(
        src: MutableList<InventorySlot>,
        srcIdx: Int,
        dst: MutableList<InventorySlot>,
        dstCapacity: Int,
        requestedCount: Int? = null
    ): Int {
        if (srcIdx !in src.indices) return 0
        val sl = src[srcIdx]
        val item = sl.item ?: return 0
        if (sl.count <= 0) return 0
        val want = (requestedCount ?: sl.count).coerceIn(1, sl.count)
        val moved = addItem(dst, dstCapacity, item, want)
        if (moved <= 0) return 0
        val left = sl.count - moved
        src[srcIdx] = if (left > 0) InventorySlot(item, left) else InventorySlot()
        return moved
    }

    fun sortSlots(slots: MutableList<InventorySlot>, capacity: Int) {
        val totals = LinkedHashMap<SurvivalItemType, Int>()
        for (sl in slots) {
            val it = sl.item ?: continue
            if (sl.count > 0) totals[it] = (totals[it] ?: 0) + sl.count
        }
        slots.clear()
        totals.entries
            .sortedWith(compareBy({ it.key.category.ordinal }, { it.key.titleRu }))
            .forEach { (item, total) ->
                var rem = total
                while (rem > 0 && slots.size < capacity) {
                    val put = minOf(rem, item.maxStack)
                    slots.add(InventorySlot(item, put))
                    rem -= put
                }
            }
        normalizeSlots(slots, capacity)
    }

    fun effectiveIngredientCount(
        recipe: CraftRecipe,
        baseQty: Int,
        builderLevel: Int
    ): Int {
        if (!recipe.builderDiscountEligible || builderLevel <= 0 || baseQty <= 1) return baseQty
        val reduction = minOf(builderLevel, baseQty / 2)
        return max(1, baseQty - reduction)
    }

    fun canCraft(
        recipe: CraftRecipe,
        inventory: List<InventorySlot>,
        nearWorkbench: Boolean,
        nearCampfire: Boolean,
        playerLevel: Int,
        unlockedRecipes: Set<String>,
        skillLevels: Map<SkillBranch, Int>,
        nearFurnace: Boolean = false,
        nearAnvil: Boolean = false
    ): Boolean {
        if (playerLevel < recipe.unlockLevel && recipe.id !in unlockedRecipes) return false
        when (recipe.workstation) {
            WorkstationType.HAND -> Unit
            WorkstationType.WORKBENCH -> if (!nearWorkbench) return false
            WorkstationType.CAMPFIRE -> if (!nearCampfire) return false
            WorkstationType.ANVIL -> if (!nearAnvil) return false
            WorkstationType.FURNACE -> return false
        }
        val builderLvl = skillLevels[SkillBranch.BUILDER] ?: 0
        return recipe.ingredients.all { (item, qty) ->
            countItem(inventory, item) >= effectiveIngredientCount(recipe, qty, builderLvl)
        }
    }

    fun resolveTargetSlotForItem(
        item: SurvivalItemType,
        equipment: Map<EquipmentSlot, SurvivalItemType?>
    ): EquipmentSlot? {
        val stats = item.equipStats ?: return null
        val p = stats.primarySlot
        val alt = stats.alternateSlot
        if (equipment[p] == null || alt == null) return p
        if (equipment[alt] == null) return alt
        return p
    }

    /**
     * Moves one unit of item from inventory[slotIndex] into [targetSlot],
     * returning any previously equipped item back to inventory if space allows.
     */
    fun equipItemFromInventory(
        inventory: MutableList<InventorySlot>,
        capacity: Int,
        equipment: MutableMap<EquipmentSlot, SurvivalItemType?>,
        slotIndex: Int,
        explicitSlot: EquipmentSlot? = null
    ): Boolean {
        if (slotIndex !in inventory.indices) return false
        val invSlot = inventory[slotIndex]
        val item = invSlot.item ?: return false
        val stats = item.equipStats ?: return false
        val targetSlot = explicitSlot ?: resolveTargetSlotForItem(item, equipment) ?: return false
        if (!stats.acceptsSlot(targetSlot)) return false

        val previous = equipment[targetSlot]
        // Remove 1 unit of new item first so its vacated slot (if count==1) can accept previous item
        if (invSlot.count > 1) {
            inventory[slotIndex] = invSlot.copy(count = invSlot.count - 1)
        } else {
            inventory[slotIndex] = InventorySlot()
        }

        if (previous != null) {
            val fit = calculateFitCount(inventory, capacity, previous, 1)
            if (fit < 1) {
                // Rollback if inventory cannot hold previous equipped item
                inventory[slotIndex] = invSlot
                return false
            }
            addItem(inventory, capacity, previous, 1)
        }
        equipment[targetSlot] = item
        return true
    }

    fun unequipSlotToInventory(
        inventory: MutableList<InventorySlot>,
        capacity: Int,
        equipment: MutableMap<EquipmentSlot, SurvivalItemType?>,
        slot: EquipmentSlot
    ): Boolean {
        val equipped = equipment[slot] ?: return false
        if (calculateFitCount(inventory, capacity, equipped, 1) < 1) {
            return false
        }
        addItem(inventory, capacity, equipped, 1)
        equipment.remove(slot)
        return true
    }

    fun computeEquipmentBonuses(
        equipment: Map<EquipmentSlot, SurvivalItemType?>,
        inventory: List<InventorySlot>,
        mageLevel: Int
    ): ComputedEquipmentBonuses {
        var physDef = 0f
        var magDef = 0f
        var speedBonus = 0f
        var atkBonus = 0f
        var magDmgBonus = 0f
        var critBonus = 0f
        var miningBonus = 0f
        var maxHpBonus = 0f
        var hpRegen = 0f
        var hasLight = false
        var hasCompass = false
        var hasCold = false
        var hasHeat = false
        var hasSpore = false
        var hasRadar = false
        var radiusBonus = 0
        var rareBonus = 0f

        val tierCounts = HashMap<ArmorMaterialTier, Int>()

        for ((slot, item) in equipment) {
            if (item == null) continue
            val st = item.equipStats ?: continue
            // Quick item slot provides active use, not passive armor stats
            if (slot != EquipmentSlot.QUICK_ITEM) {
                physDef += st.physicalDefense
                magDef += st.magicDefense
                speedBonus += st.speedBonus
                atkBonus += st.attackBonus
                magDmgBonus += st.magicDamageBonus
                critBonus += st.critBonus
                miningBonus += st.miningSpeedBonus
                maxHpBonus += st.maxHpBonus
                hpRegen += st.hpRegenPerSec
                st.armorTier?.let { tier -> tierCounts[tier] = (tierCounts[tier] ?: 0) + 1 }
            }
            when (item) {
                SurvivalItemType.TORCH, SurvivalItemType.LANTERN -> hasLight = true
                SurvivalItemType.MAGIC_COMPASS -> hasCompass = true
                SurvivalItemType.ICE_STONE -> hasCold = true
                SurvivalItemType.EXPLORER_AMULET -> radiusBonus += 6
                SurvivalItemType.FOREST_TALISMAN -> rareBonus += 0.30f
                SurvivalItemType.MINER_CHARM -> {
                    hasLight = true
                    hasRadar = true
                }
                SurvivalItemType.LAVA_CHARM -> hasHeat = true
                SurvivalItemType.SPORE_CHARM -> {
                    hasSpore = true
                    rareBonus += 0.15f
                }
                SurvivalItemType.CRYSTAL_CORE -> radiusBonus += 4
                SurvivalItemType.ANKH_SHIELD -> {
                    hasCold = true
                    hasHeat = true
                    hasSpore = true
                }
                SurvivalItemType.WARDEN_AMULET -> {
                    hasLight = true
                    hasRadar = true
                    radiusBonus += 5
                    rareBonus += 0.22f
                }
                SurvivalItemType.GOLEM_HEART_SHIELD -> {
                    hasHeat = true
                }
                else -> Unit
            }
        }

        // Preserve passive utility if player keeps tools/lantern/compass in backpack without equipping
        if (!hasLight && (countItem(inventory, SurvivalItemType.TORCH) > 0 || countItem(inventory, SurvivalItemType.LANTERN) > 0)) {
            hasLight = true
        }
        if (!hasCompass && countItem(inventory, SurvivalItemType.MAGIC_COMPASS) > 0) {
            hasCompass = true
        }
        if (!hasCold && countItem(inventory, SurvivalItemType.ICE_STONE) > 0) {
            hasCold = true
        }
        if (radiusBonus == 0 && countItem(inventory, SurvivalItemType.EXPLORER_AMULET) > 0) {
            radiusBonus = 4
        }
        if (rareBonus == 0f && countItem(inventory, SurvivalItemType.FOREST_TALISMAN) > 0) {
            rareBonus = 0.20f
        }
        // If no weapon/tool equipped in slots, fallback partial tool bonus from inventory for smooth UX
        if (equipment[EquipmentSlot.MAIN_TOOL] == null && equipment[EquipmentSlot.OFF_TOOL] == null) {
            if (countItem(inventory, SurvivalItemType.ADVANCED_PICKAXE) > 0) miningBonus += 0.70f
            else if (countItem(inventory, SurvivalItemType.WOOD_PICK) > 0) miningBonus += 0.30f
        }
        if (equipment[EquipmentSlot.WEAPON] == null) {
            when {
                countItem(inventory, SurvivalItemType.PRISM_SCYTHE) > 0 -> {
                    atkBonus += 22f; magDmgBonus += 20f
                }
                countItem(inventory, SurvivalItemType.PHARAOH_SCEPTER) > 0 -> {
                    atkBonus += 18f; magDmgBonus += 22f
                }
                countItem(inventory, SurvivalItemType.INFERNO_BLADE) > 0 -> {
                    atkBonus += 24f; magDmgBonus += 14f
                }
                countItem(inventory, SurvivalItemType.SPORE_STAFF) > 0 -> {
                    atkBonus += 14f; magDmgBonus += 16f
                }
                countItem(inventory, SurvivalItemType.CRYSTAL_BLADE) > 0 -> {
                    atkBonus += 18f; magDmgBonus += 10f
                }
                countItem(inventory, SurvivalItemType.MINER_HAMMER) > 0 -> {
                    atkBonus += 17f; miningBonus += 0.35f
                }
                countItem(inventory, SurvivalItemType.IRON_SPEAR) > 0 -> atkBonus += 16f
                countItem(inventory, SurvivalItemType.WOOD_SPEAR) > 0 -> atkBonus += 8f
            }
        }

        val dominantTier = tierCounts.maxByOrNull { it.value }?.key
        return ComputedEquipmentBonuses(
            physicalDefense = physDef.coerceIn(0f, 0.76f),
            magicDefense = magDef.coerceIn(0f, 0.78f),
            speedMultiplier = (1f + speedBonus).coerceIn(0.75f, 1.45f),
            attackDamage = 14f + atkBonus + mageLevel * 3f,
            magicDamage = magDmgBonus + mageLevel * 4f,
            critChance = (0.12f + critBonus + mageLevel * 0.02f).coerceIn(0f, 0.70f),
            miningMultiplier = (1f + miningBonus).coerceIn(1f, 2.8f),
            maxHpBonus = maxHpBonus,
            hpRegenPerSec = hpRegen,
            dominantArmorTier = dominantTier,
            hasLightSource = hasLight,
            hasCompass = hasCompass,
            hasColdShield = hasCold,
            hasHeatShield = hasHeat,
            hasSporeShield = hasSpore,
            hasOreRadar = hasRadar,
            discoveryRadiusBonus = radiusBonus,
            rareDropBonus = rareBonus
        )
    }
}

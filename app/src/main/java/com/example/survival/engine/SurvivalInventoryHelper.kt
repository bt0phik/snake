package com.example.survival.engine

import com.example.survival.model.CraftRecipe
import com.example.survival.model.InventorySlot
import com.example.survival.model.SkillBranch
import com.example.survival.model.SurvivalItemType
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
            // Keep non-empty slots if possible before trimming tail
            while (slots.size > capacity && slots.last().isEmpty) {
                slots.removeAt(slots.lastIndex)
            }
        }
    }

    fun countItem(slots: List<InventorySlot>, item: SurvivalItemType): Int =
        slots.sumOf { if (it.item == item) it.count else 0 }

    fun addItem(
        slots: MutableList<InventorySlot>,
        capacity: Int,
        item: SurvivalItemType,
        amount: Int
    ): Int {
        normalizeSlots(slots, capacity)
        var remaining = amount
        // First fill existing partial stacks
        for (i in slots.indices) {
            if (remaining <= 0) break
            val cur = slots[i]
            if (cur.item == item && cur.count < item.maxStack) {
                val add = minOf(remaining, item.maxStack - cur.count)
                slots[i] = InventorySlot(item, cur.count + add)
                remaining -= add
            }
        }
        // Then fill empty slots
        for (i in slots.indices) {
            if (remaining <= 0) break
            if (slots[i].isEmpty) {
                val add = minOf(remaining, item.maxStack)
                slots[i] = InventorySlot(item, add)
                remaining -= add
            }
        }
        return amount - remaining // actual added count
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
        skillLevels: Map<SkillBranch, Int>
    ): Boolean {
        if (playerLevel < recipe.unlockLevel && recipe.id !in unlockedRecipes) return false
        if (recipe.requiresWorkbench && !nearWorkbench) return false
        if (recipe.requiresCampfire && !nearCampfire) return false
        val builderLvl = skillLevels[SkillBranch.BUILDER] ?: 0
        return recipe.ingredients.all { (item, qty) ->
            countItem(inventory, item) >= effectiveIngredientCount(recipe, qty, builderLvl)
        }
    }
}

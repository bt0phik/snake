package com.example.survival.engine

import com.example.survival.model.ComputedEquipmentBonuses
import com.example.survival.model.EnemyKind
import kotlin.math.hypot
import kotlin.random.Random

data class EnemyHitCalculation(
    val finalDamage: Float,
    val isCrit: Boolean,
    val knockbackVx: Float,
    val knockbackVy: Float,
    val damageLabel: String
)

object SurvivalCombatHelper {

    fun calculateEnemyHit(
        attackerX: Float,
        attackerY: Float,
        enemyX: Float,
        enemyY: Float,
        enemyKind: EnemyKind,
        bonuses: ComputedEquipmentBonuses,
        random: Random = Random.Default
    ): EnemyHitCalculation {
        val isCrit = random.nextFloat() < bonuses.critChance
        val critMult = if (isCrit) 1.65f else 1f

        val rawPhys = bonuses.attackDamage * critMult
        val rawMag = bonuses.magicDamage * critMult

        val physAfterDef = (rawPhys - enemyKind.defense * 0.45f).coerceAtLeast(rawPhys * 0.25f)
        val physNet = physAfterDef * (1f - enemyKind.physicalResist).coerceIn(0.15f, 1f)
        val magNet = rawMag * (1f - enemyKind.magicResist).coerceIn(0.15f, 1f)

        val uncapped = (physNet + magNet).coerceAtLeast(4f)
        val total = uncapped.coerceAtMost(enemyKind.maxHp * 0.58f).coerceAtLeast(4f)

        val dx = enemyX - attackerX
        val dy = enemyY - attackerY
        val dist = hypot(dx, dy)
        val dirX = if (dist > 0.01f) dx / dist else 1f
        val dirY = if (dist > 0.01f) dy / dist else 0f
        val kbSpeed = if (enemyKind.isBoss) 3.4f else 5.8f

        val rounded = total.toInt().coerceAtLeast(1)
        return EnemyHitCalculation(
            finalDamage = total,
            isCrit = isCrit,
            knockbackVx = dirX * kbSpeed,
            knockbackVy = dirY * kbSpeed,
            damageLabel = if (isCrit) "КРИТ -$rounded" else "-$rounded"
        )
    }

    fun calculatePlayerIncomingDamage(
        rawDamage: Float,
        isMagicAttack: Boolean,
        bonuses: ComputedEquipmentBonuses,
        hasBackpackAmulet: Boolean
    ): Float {
        val defReduction = if (isMagicAttack) bonuses.magicDefense else bonuses.physicalDefense
        var afterArmor = rawDamage * (1f - defReduction).coerceIn(0.22f, 1f)
        if (hasBackpackAmulet && bonuses.magicDefense <= 0.01f && bonuses.physicalDefense <= 0.01f) {
            // Legacy unequipped amulet fallback in inventory still provides mild protection
            afterArmor *= 0.80f
        }
        return afterArmor.coerceAtLeast(1f)
    }
}

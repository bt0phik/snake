package com.example.ui.survival

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.ItemCategory
import com.example.survival.model.ItemRarity
import com.example.survival.model.SurvivalItemType
import com.example.ui.components.drawPrismRainbowApple
import com.example.ui.components.drawRoyalGoldenApple

@Composable
fun ItemVectorIcon(
    item: SurvivalItemType,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 32.dp,
    showRarityFrame: Boolean = true
) {
    val rarity = item.effectiveRarity
    val shape = RoundedCornerShape((sizeDp.value * 0.28f).dp)
    val frameAlpha = when (rarity) {
        ItemRarity.COMMON -> 0.22f
        ItemRarity.UNCOMMON -> 0.55f
        ItemRarity.RARE -> 0.78f
        ItemRarity.EPIC -> 0.88f
        ItemRarity.LEGENDARY -> 0.96f
    }
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(shape)
            .background(
                if (showRarityFrame) {
                    Brush.radialGradient(
                        listOf(
                            rarity.color.copy(alpha = if (rarity == ItemRarity.COMMON) 0.14f else 0.28f),
                            Color(0xFF1A222D).copy(alpha = 0.72f)
                        )
                    )
                } else {
                    Brush.radialGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .then(
                if (showRarityFrame) {
                    Modifier.border(
                        width = if (rarity == ItemRarity.COMMON) 1.dp else 1.5.dp,
                        color = rarity.color.copy(alpha = frameAlpha),
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .padding(if (showRarityFrame) 3.dp else 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawProceduralItemVector(item)
        }
    }
}

fun DrawScope.drawProceduralItemVector(
    item: SurvivalItemType,
    boxWidth: Float = size.width,
    boxHeight: Float = size.height,
    offsetX: Float = 0f,
    offsetY: Float = 0f
) {
    translate(left = offsetX, top = offsetY) {
    val w = boxWidth
    val h = boxHeight
    val cx = w * 0.5f
    val cy = h * 0.5f
    val m = minOf(w, h)
    val p = item.primaryColor
    val a = item.accentColor

    when (item) {
        // Pickaxes & Hammers
        SurvivalItemType.WOOD_PICK, SurvivalItemType.ADVANCED_PICKAXE -> {
            drawLine(Color(0xFF7D5432), Offset(w * 0.22f, h * 0.82f), Offset(w * 0.76f, h * 0.24f), strokeWidth = m * 0.14f, cap = StrokeCap.Round)
            val head = Path().apply {
                moveTo(w * 0.28f, h * 0.18f)
                quadraticTo(w * 0.65f, h * 0.12f, w * 0.86f, h * 0.52f)
                quadraticTo(w * 0.64f, h * 0.36f, w * 0.28f, h * 0.18f)
                close()
            }
            drawPath(head, p)
            drawPath(head, a, style = Stroke(width = m * 0.06f))
        }
        SurvivalItemType.MINER_HAMMER -> {
            drawLine(Color(0xFF7D5432), Offset(w * 0.22f, h * 0.82f), Offset(w * 0.66f, h * 0.36f), strokeWidth = m * 0.15f, cap = StrokeCap.Round)
            rotate(-42f, Offset(w * 0.65f, h * 0.35f)) {
                drawRoundRect(p, Offset(w * 0.42f, h * 0.18f), Size(w * 0.46f, h * 0.30f), CornerRadius(m * 0.08f))
                drawRoundRect(a, Offset(w * 0.44f, h * 0.20f), Size(w * 0.42f, h * 0.10f), CornerRadius(m * 0.04f))
            }
        }
        SurvivalItemType.SPORE_STAFF -> {
            drawLine(p, Offset(w * 0.24f, h * 0.84f), Offset(w * 0.68f, h * 0.34f), strokeWidth = m * 0.12f, cap = StrokeCap.Round)
            drawCircle(a.copy(alpha = 0.40f), m * 0.24f, Offset(w * 0.72f, h * 0.28f))
            drawCircle(a, m * 0.15f, Offset(w * 0.72f, h * 0.28f))
            drawCircle(Color.White, m * 0.06f, Offset(w * 0.69f, h * 0.24f))
        }

        // Spears & Blades
        SurvivalItemType.WOOD_SPEAR, SurvivalItemType.IRON_SPEAR -> {
            drawLine(Color(0xFF8C6239), Offset(w * 0.16f, h * 0.84f), Offset(w * 0.64f, h * 0.36f), strokeWidth = m * 0.11f, cap = StrokeCap.Round)
            val tip = Path().apply {
                moveTo(w * 0.88f, h * 0.12f)
                lineTo(w * 0.72f, h * 0.44f)
                lineTo(w * 0.56f, h * 0.28f)
                close()
            }
            drawPath(tip, p)
            drawPath(tip, a, style = Stroke(width = m * 0.05f))
        }
        SurvivalItemType.CRYSTAL_BLADE, SurvivalItemType.INFERNO_BLADE -> {
            drawLine(Color(0xFF3E2D24), Offset(w * 0.18f, h * 0.82f), Offset(w * 0.34f, h * 0.66f), strokeWidth = m * 0.12f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFFD54F), Offset(w * 0.26f, h * 0.56f), Offset(w * 0.44f, h * 0.74f), strokeWidth = m * 0.10f, cap = StrokeCap.Round)
            val blade = Path().apply {
                moveTo(w * 0.88f, h * 0.12f)
                lineTo(w * 0.42f, h * 0.68f)
                lineTo(w * 0.32f, h * 0.58f)
                close()
            }
            drawPath(blade, p)
            drawLine(a, Offset(w * 0.38f, h * 0.62f), Offset(w * 0.84f, h * 0.16f), strokeWidth = m * 0.06f, cap = StrokeCap.Round)
        }
        SurvivalItemType.PRISM_SCYTHE -> {
            drawLine(Color(0xFF1D4E5E), Offset(w * 0.20f, h * 0.86f), Offset(w * 0.70f, h * 0.22f), strokeWidth = m * 0.10f, cap = StrokeCap.Round)
            val scythe = Path().apply {
                moveTo(w * 0.70f, h * 0.20f)
                quadraticTo(w * 0.26f, h * 0.08f, w * 0.14f, h * 0.48f)
                quadraticTo(w * 0.34f, h * 0.28f, w * 0.68f, h * 0.32f)
                close()
            }
            drawPath(scythe, p)
            drawPath(scythe, a, style = Stroke(width = m * 0.05f, join = StrokeJoin.Round))
            drawCircle(Color.White.copy(alpha = 0.85f), m * 0.06f, Offset(w * 0.68f, h * 0.22f))
        }
        SurvivalItemType.PHARAOH_SCEPTER -> {
            drawLine(p, Offset(w * 0.22f, h * 0.84f), Offset(w * 0.68f, h * 0.30f), strokeWidth = m * 0.11f, cap = StrokeCap.Round)
            drawCircle(a.copy(alpha = 0.42f), m * 0.22f, Offset(w * 0.72f, h * 0.26f))
            drawCircle(p, m * 0.18f, Offset(w * 0.72f, h * 0.26f), style = Stroke(width = m * 0.07f))
            drawCircle(a, m * 0.10f, Offset(w * 0.72f, h * 0.26f))
            drawLine(p, Offset(w * 0.56f, h * 0.44f), Offset(w * 0.84f, h * 0.44f), strokeWidth = m * 0.06f, cap = StrokeCap.Round)
        }
        SurvivalItemType.MYCELIUM_CROWN -> {
            val crown = Path().apply {
                moveTo(w * 0.14f, h * 0.72f)
                lineTo(w * 0.18f, h * 0.28f)
                lineTo(w * 0.36f, h * 0.50f)
                lineTo(cx, h * 0.16f)
                lineTo(w * 0.64f, h * 0.50f)
                lineTo(w * 0.82f, h * 0.28f)
                lineTo(w * 0.86f, h * 0.72f)
                close()
            }
            drawPath(crown, p)
            drawPath(crown, a, style = Stroke(width = m * 0.06f, join = StrokeJoin.Round))
            drawCircle(a, m * 0.075f, Offset(cx, h * 0.56f))
            drawCircle(Color.White, m * 0.05f, Offset(w * 0.28f, h * 0.58f))
            drawCircle(Color.White, m * 0.05f, Offset(w * 0.72f, h * 0.58f))
        }
        SurvivalItemType.GOLEM_HEART_SHIELD -> {
            val shield = Path().apply {
                moveTo(cx, h * 0.12f)
                lineTo(w * 0.84f, h * 0.28f)
                lineTo(w * 0.76f, h * 0.68f)
                lineTo(cx, h * 0.88f)
                lineTo(w * 0.24f, h * 0.68f)
                lineTo(w * 0.16f, h * 0.28f)
                close()
            }
            drawPath(shield, p)
            drawPath(shield, Color(0xFF282E38), style = Stroke(width = m * 0.07f, join = StrokeJoin.Round))
            drawCircle(a.copy(alpha = 0.55f), m * 0.19f, Offset(cx, h * 0.50f))
            drawCircle(a, m * 0.11f, Offset(cx, h * 0.50f))
        }
        SurvivalItemType.SOUL_ELIXIR -> {
            drawRoundRect(Color(0xFFE0C28A), Offset(cx - m * 0.11f, h * 0.12f), Size(m * 0.22f, h * 0.14f), CornerRadius(m * 0.04f))
            drawRoundRect(p, Offset(w * 0.24f, h * 0.28f), Size(w * 0.52f, h * 0.56f), CornerRadius(m * 0.26f))
            drawCircle(a.copy(alpha = 0.65f), m * 0.14f, Offset(cx, h * 0.56f))
            drawCircle(Color.White.copy(alpha = 0.85f), m * 0.06f, Offset(w * 0.38f, h * 0.44f))
        }
        SurvivalItemType.TREASURE_GOBLET -> {
            drawRoundRect(p, Offset(w * 0.28f, h * 0.74f), Size(w * 0.44f, h * 0.12f), CornerRadius(m * 0.05f))
            drawRect(p, Offset(cx - m * 0.06f, h * 0.54f), Size(m * 0.12f, h * 0.22f))
            val cup = Path().apply {
                moveTo(w * 0.20f, h * 0.18f)
                lineTo(w * 0.80f, h * 0.18f)
                quadraticTo(w * 0.76f, h * 0.56f, cx, h * 0.58f)
                quadraticTo(w * 0.24f, h * 0.56f, w * 0.20f, h * 0.18f)
                close()
            }
            drawPath(cup, p)
            drawCircle(a, m * 0.085f, Offset(cx, h * 0.36f))
            drawCircle(Color.White.copy(alpha = 0.8f), m * 0.04f, Offset(w * 0.34f, h * 0.28f))
        }

        // Armor Helmets
        SurvivalItemType.WOOD_HELMET, SurvivalItemType.STONE_HELMET,
        SurvivalItemType.IRON_HELMET, SurvivalItemType.CRYSTAL_HELMET,
        SurvivalItemType.MAGIC_HELMET -> {
            drawRoundRect(p, Offset(w * 0.18f, h * 0.20f), Size(w * 0.64f, h * 0.58f), CornerRadius(m * 0.26f))
            drawRoundRect(a, Offset(w * 0.28f, h * 0.42f), Size(w * 0.44f, h * 0.16f), CornerRadius(m * 0.06f))
            drawRoundRect(Color(0xFF171D26), Offset(w * 0.30f, h * 0.56f), Size(w * 0.40f, h * 0.16f), CornerRadius(m * 0.04f))
        }

        // Armor Chestplates
        SurvivalItemType.WOOD_CHESTPLATE, SurvivalItemType.STONE_CHESTPLATE,
        SurvivalItemType.IRON_CHESTPLATE, SurvivalItemType.CRYSTAL_CHESTPLATE,
        SurvivalItemType.MAGIC_CHESTPLATE -> {
            drawRoundRect(p, Offset(w * 0.14f, h * 0.20f), Size(w * 0.72f, h * 0.24f), CornerRadius(m * 0.10f))
            drawRoundRect(p, Offset(w * 0.26f, h * 0.24f), Size(w * 0.48f, h * 0.58f), CornerRadius(m * 0.10f))
            drawCircle(a, m * 0.12f, Offset(cx, h * 0.48f))
        }

        // Armor Body Guards
        SurvivalItemType.WOOD_BODY_GUARD, SurvivalItemType.STONE_BODY_GUARD,
        SurvivalItemType.IRON_BODY_GUARD, SurvivalItemType.CRYSTAL_BODY_GUARD,
        SurvivalItemType.MAGIC_BODY_GUARD -> {
            val shield = Path().apply {
                moveTo(cx, h * 0.14f)
                lineTo(w * 0.82f, h * 0.28f)
                lineTo(w * 0.72f, h * 0.68f)
                lineTo(cx, h * 0.86f)
                lineTo(w * 0.28f, h * 0.68f)
                lineTo(w * 0.18f, h * 0.28f)
                close()
            }
            drawPath(shield, p)
            drawPath(shield, a, style = Stroke(width = m * 0.07f))
        }

        // Armor Tail Guards
        SurvivalItemType.WOOD_TAIL_GUARD, SurvivalItemType.STONE_TAIL_GUARD,
        SurvivalItemType.IRON_TAIL_GUARD, SurvivalItemType.CRYSTAL_TAIL_GUARD,
        SurvivalItemType.MAGIC_TAIL_GUARD -> {
            val tail = Path().apply {
                moveTo(w * 0.22f, h * 0.76f)
                quadraticTo(w * 0.34f, h * 0.24f, w * 0.82f, h * 0.22f)
                lineTo(w * 0.64f, h * 0.66f)
                close()
            }
            drawPath(tail, p)
            drawPath(tail, a, style = Stroke(width = m * 0.06f))
        }

        // Rings
        SurvivalItemType.IRON_RING, SurvivalItemType.MAGIC_RING,
        SurvivalItemType.REGEN_RING, SurvivalItemType.AMBER_RING,
        SurvivalItemType.TITAN_CORE_RING -> {
            drawCircle(p, m * 0.28f, Offset(cx, cy + m * 0.05f), style = Stroke(width = m * 0.11f))
            drawCircle(a, m * 0.12f, Offset(cx, cy - m * 0.23f))
            drawCircle(Color.White.copy(alpha = 0.8f), m * 0.045f, Offset(cx - m * 0.03f, cy - m * 0.25f))
        }

        // Boots
        SurvivalItemType.SWIFTNESS_BOOTS -> {
            drawRoundRect(p, Offset(w * 0.28f, h * 0.20f), Size(w * 0.28f, h * 0.56f), CornerRadius(m * 0.08f))
            drawRoundRect(p, Offset(w * 0.28f, h * 0.54f), Size(w * 0.52f, h * 0.24f), CornerRadius(m * 0.10f))
            drawLine(a, Offset(w * 0.16f, h * 0.32f), Offset(w * 0.32f, h * 0.24f), strokeWidth = m * 0.07f, cap = StrokeCap.Round)
            drawLine(a, Offset(w * 0.14f, h * 0.44f), Offset(w * 0.28f, h * 0.38f), strokeWidth = m * 0.07f, cap = StrokeCap.Round)
        }

        // Amulets, Talismans, Emblems & Relics
        SurvivalItemType.EXPLORER_AMULET, SurvivalItemType.PROTECTIVE_AMULET,
        SurvivalItemType.FOREST_TALISMAN, SurvivalItemType.ICE_STONE,
        SurvivalItemType.WARRIOR_EMBLEM, SurvivalItemType.MINER_CHARM,
        SurvivalItemType.LAVA_CHARM, SurvivalItemType.SPORE_CHARM,
        SurvivalItemType.CRYSTAL_CORE, SurvivalItemType.ANKH_SHIELD,
        SurvivalItemType.SWAMP_TALISMAN, SurvivalItemType.SHADOW_CLOAK_CHARM,
        SurvivalItemType.WARDEN_AMULET -> {
            drawCircle(Color(0xFFD9C788), m * 0.24f, Offset(cx, h * 0.34f), style = Stroke(width = m * 0.055f))
            val gem = Path().apply {
                moveTo(cx, h * 0.32f)
                lineTo(w * 0.78f, h * 0.58f)
                lineTo(cx, h * 0.86f)
                lineTo(w * 0.22f, h * 0.58f)
                close()
            }
            drawPath(gem, p)
            drawPath(gem, a, style = Stroke(width = m * 0.06f))
            drawCircle(a, m * 0.10f, Offset(cx, h * 0.58f))
        }

        // Distinct Keys per Dungeon
        SurvivalItemType.ANCIENT_KEY,
        SurvivalItemType.MINE_KEY,
        SurvivalItemType.MUSHROOM_KEY,
        SurvivalItemType.CRYSTAL_KEY,
        SurvivalItemType.RUINS_KEY,
        SurvivalItemType.FIRE_KEY -> {
            // Key shaft & bitting teeth
            drawLine(p, Offset(w * 0.42f, cy), Offset(w * 0.86f, cy), strokeWidth = m * 0.09f, cap = StrokeCap.Round)
            drawLine(a, Offset(w * 0.68f, cy), Offset(w * 0.68f, h * 0.69f), strokeWidth = m * 0.08f, cap = StrokeCap.Round)
            drawLine(a, Offset(w * 0.82f, cy), Offset(w * 0.82f, h * 0.67f), strokeWidth = m * 0.08f, cap = StrokeCap.Round)
            when (item) {
                SurvivalItemType.MINE_KEY -> {
                    // Pickaxe/gear bow silhouette
                    drawRoundRect(p, Offset(w * 0.14f, h * 0.30f), Size(w * 0.32f, h * 0.40f), CornerRadius(m * 0.08f), style = Stroke(width = m * 0.085f))
                    drawCircle(a, m * 0.07f, Offset(w * 0.30f, cy))
                }
                SurvivalItemType.MUSHROOM_KEY -> {
                    // Spotted mushroom cap bow
                    drawRoundRect(p, Offset(w * 0.12f, h * 0.28f), Size(w * 0.34f, h * 0.44f), CornerRadius(m * 0.18f))
                    drawCircle(a, m * 0.055f, Offset(w * 0.24f, h * 0.42f))
                    drawCircle(a, m * 0.05f, Offset(w * 0.36f, h * 0.56f))
                }
                SurvivalItemType.CRYSTAL_KEY -> {
                    // Faceted diamond crystal bow
                    val bow = Path().apply {
                        moveTo(w * 0.29f, h * 0.24f)
                        lineTo(w * 0.45f, cy)
                        lineTo(w * 0.29f, h * 0.76f)
                        lineTo(w * 0.13f, cy)
                        close()
                    }
                    drawPath(bow, p)
                    drawPath(bow, a, style = Stroke(width = m * 0.055f))
                }
                SurvivalItemType.FIRE_KEY -> {
                    // Flame/trident bow
                    drawCircle(p, m * 0.17f, Offset(w * 0.29f, cy))
                    drawCircle(a, m * 0.09f, Offset(w * 0.29f, cy))
                    drawLine(a, Offset(w * 0.82f, cy), Offset(w * 0.82f, h * 0.34f), strokeWidth = m * 0.07f, cap = StrokeCap.Round)
                }
                else -> {
                    // Ruins / Ancient octagonal key bow
                    drawCircle(p, m * 0.17f, Offset(w * 0.30f, cy), style = Stroke(width = m * 0.09f))
                    drawCircle(a, m * 0.07f, Offset(w * 0.30f, cy))
                }
            }
        }

        // Altar Pointer (distinct arcane violet-gold astrolabe needle)
        SurvivalItemType.ALTAR_POINTER -> {
            drawCircle(p.copy(alpha = 0.26f), m * 0.40f, Offset(cx, cy))
            drawCircle(p, m * 0.34f, Offset(cx, cy), style = Stroke(width = m * 0.07f))
            val shrineDiamond = Path().apply {
                moveTo(cx, h * 0.14f)
                lineTo(w * 0.74f, cy)
                lineTo(cx, h * 0.86f)
                lineTo(w * 0.26f, cy)
                close()
            }
            drawPath(shrineDiamond, Color(0xFF281D40))
            drawPath(shrineDiamond, a, style = Stroke(width = m * 0.06f))
            // Glowing pointer spire upward
            val needle = Path().apply {
                moveTo(cx, h * 0.20f)
                lineTo(w * 0.62f, h * 0.60f)
                lineTo(cx, h * 0.50f)
                lineTo(w * 0.38f, h * 0.60f)
                close()
            }
            drawPath(needle, a)
            drawCircle(Color.White, m * 0.07f, Offset(cx, h * 0.46f))
        }

        // Compass
        SurvivalItemType.MAGIC_COMPASS -> {
            drawCircle(p, m * 0.36f, Offset(cx, cy))
            drawCircle(Color(0xFF1A222D), m * 0.26f, Offset(cx, cy))
            val n1 = Path().apply {
                moveTo(w * 0.68f, h * 0.30f)
                lineTo(cx + m * 0.05f, cy + m * 0.05f)
                lineTo(cx - m * 0.05f, cy - m * 0.05f)
                close()
            }
            drawPath(n1, Color(0xFFFF5E6C))
            val n2 = Path().apply {
                moveTo(w * 0.32f, h * 0.70f)
                lineTo(cx + m * 0.05f, cy + m * 0.05f)
                lineTo(cx - m * 0.05f, cy - m * 0.05f)
                close()
            }
            drawPath(n2, a)
        }

        // Collector Bag
        SurvivalItemType.COLLECTOR_BAG -> {
            drawRoundRect(p, Offset(w * 0.20f, h * 0.28f), Size(w * 0.60f, h * 0.56f), CornerRadius(m * 0.18f))
            drawRoundRect(a, Offset(w * 0.26f, h * 0.16f), Size(w * 0.48f, h * 0.22f), CornerRadius(m * 0.10f))
            drawCircle(Color(0xFFFFD54F), m * 0.07f, Offset(cx, h * 0.46f))
        }

        // Potions, Nectar & Soups
        SurvivalItemType.HEALING_POTION, SurvivalItemType.ROYAL_NECTAR,
        SurvivalItemType.PLAYER_TELEPORT_POTION -> {
            drawRoundRect(Color(0xFFD4A054), Offset(w * 0.40f, h * 0.14f), Size(w * 0.20f, h * 0.14f), CornerRadius(m * 0.04f))
            drawRoundRect(Color(0xFFD6E6F2), Offset(w * 0.36f, h * 0.26f), Size(w * 0.28f, h * 0.16f), CornerRadius(m * 0.04f))
            drawCircle(p, m * 0.28f, Offset(cx, h * 0.62f))
            drawCircle(a.copy(alpha = 0.85f), m * 0.11f, Offset(cx - m * 0.08f, h * 0.55f))
            if (item == SurvivalItemType.PLAYER_TELEPORT_POTION) {
                drawCircle(a, m * 0.09f, Offset(cx + m * 0.05f, h * 0.64f))
                drawLine(Color.White, Offset(cx - m * 0.08f, h * 0.62f), Offset(cx + m * 0.10f, h * 0.62f), strokeWidth = m * 0.04f)
            }
        }
        SurvivalItemType.MUSHROOM_SOUP, SurvivalItemType.FRUIT_SALAD -> {
            drawArc(p, 0f, 180f, true, Offset(w * 0.16f, h * 0.36f), Size(w * 0.68f, h * 0.48f))
            drawOval(a, Offset(w * 0.18f, h * 0.42f), Size(w * 0.64f, h * 0.18f))
        }
        SurvivalItemType.BERRY_PIE, SurvivalItemType.HONEY_TREAT -> {
            drawCircle(Color(0xFFE0A958), m * 0.36f, Offset(cx, cy))
            drawCircle(p, m * 0.26f, Offset(cx, cy))
            drawCircle(a, m * 0.08f, Offset(cx - m * 0.08f, cy - m * 0.04f))
        }
        SurvivalItemType.HONEYCOMB, SurvivalItemType.BEESWAX -> {
            drawRoundRect(p, Offset(w * 0.16f, h * 0.20f), Size(w * 0.68f, h * 0.60f), CornerRadius(m * 0.18f))
            drawCircle(a, m * 0.11f, Offset(w * 0.36f, h * 0.40f))
            drawCircle(a, m * 0.11f, Offset(w * 0.62f, h * 0.40f))
            drawCircle(a, m * 0.11f, Offset(cx, h * 0.62f))
        }

        // Apples & Fruits
        SurvivalItemType.GOLDEN_APPLE -> {
            drawRoyalGoldenApple(
                cx = cx,
                cy = h * 0.54f,
                radius = m * 0.34f,
                time = 0.4f,
                showHalo = false,
                showSparkles = true
            )
        }
        SurvivalItemType.RAINBOW_APPLE -> {
            drawPrismRainbowApple(
                cx = cx,
                cy = h * 0.54f,
                radius = m * 0.34f,
                time = 0.4f,
                showHalo = false,
                showSparkles = true
            )
        }
        SurvivalItemType.RED_APPLE,
        SurvivalItemType.MAGIC_APPLE,
        SurvivalItemType.FOREST_FRUIT, SurvivalItemType.MAGIC_FRUIT,
        SurvivalItemType.VOID_APPLE, SurvivalItemType.FROST_APPLE,
        SurvivalItemType.CRYSTAL_APPLE, SurvivalItemType.SWAMP_FRUIT,
        SurvivalItemType.FIRE_APPLE, SurvivalItemType.SKY_FRUIT -> {
            drawCircle(p, m * 0.32f, Offset(cx, h * 0.56f))
            drawRoundRect(Color(0xFF66BA7E), Offset(cx + m * 0.02f, h * 0.14f), Size(w * 0.22f, h * 0.14f), CornerRadius(m * 0.07f))
            drawCircle(a.copy(alpha = 0.8f), m * 0.09f, Offset(cx - m * 0.11f, h * 0.46f))
        }
        SurvivalItemType.BERRY, SurvivalItemType.BLUEBERRY -> {
            drawCircle(p, m * 0.18f, Offset(w * 0.38f, h * 0.56f))
            drawCircle(p, m * 0.18f, Offset(w * 0.62f, h * 0.58f))
            drawCircle(a, m * 0.15f, Offset(w * 0.50f, h * 0.40f))
        }
        SurvivalItemType.CARROT -> {
            drawRoundRect(a, Offset(w * 0.42f, h * 0.14f), Size(w * 0.16f, h * 0.20f), CornerRadius(m * 0.06f))
            val body = Path().apply {
                moveTo(w * 0.32f, h * 0.32f)
                lineTo(w * 0.68f, h * 0.32f)
                lineTo(cx, h * 0.86f)
                close()
            }
            drawPath(body, p)
        }
        SurvivalItemType.MUSHROOM, SurvivalItemType.GLOW_MUSHROOM, SurvivalItemType.DRIED_MUSHROOMS -> {
            drawRoundRect(Color(0xFFF6E7D7), Offset(w * 0.38f, h * 0.48f), Size(w * 0.24f, h * 0.34f), CornerRadius(m * 0.08f))
            drawRoundRect(p, Offset(w * 0.16f, h * 0.20f), Size(w * 0.68f, h * 0.36f), CornerRadius(m * 0.18f))
            drawCircle(a, m * 0.07f, Offset(w * 0.36f, h * 0.34f))
            drawCircle(a, m * 0.06f, Offset(w * 0.60f, h * 0.38f))
        }

        // Raw Iron Ore (dark beveled slate rock studded with warm copper-rust metallic veins, distinct from Stone)
        SurvivalItemType.IRON_ORE -> {
            val ore = Path().apply {
                moveTo(w * 0.26f, h * 0.18f)
                lineTo(w * 0.72f, h * 0.20f)
                lineTo(w * 0.86f, h * 0.54f)
                lineTo(w * 0.68f, h * 0.82f)
                lineTo(w * 0.24f, h * 0.78f)
                lineTo(w * 0.14f, h * 0.44f)
                close()
            }
            drawPath(ore, Color(0xFF39424F))
            drawPath(ore, Color(0xFF202630), style = Stroke(width = m * 0.06f))
            drawLine(Color(0xFFD98752), Offset(w * 0.26f, h * 0.42f), Offset(w * 0.70f, h * 0.60f), strokeWidth = m * 0.11f, cap = StrokeCap.Round)
            drawRoundRect(Color(0xFFFFC58F), Offset(w * 0.34f, h * 0.30f), Size(w * 0.22f, h * 0.18f), CornerRadius(m * 0.05f))
            drawRoundRect(Color(0xFFFFC58F), Offset(w * 0.56f, h * 0.54f), Size(w * 0.18f, h * 0.16f), CornerRadius(m * 0.05f))
        }

        // Ingots & Forged Plates
        SurvivalItemType.IRON_INGOT, SurvivalItemType.MINERS_BRASS, SurvivalItemType.HEAT_MATERIAL -> {
            val ingot = Path().apply {
                moveTo(w * 0.24f, h * 0.30f)
                lineTo(w * 0.78f, h * 0.30f)
                lineTo(w * 0.88f, h * 0.70f)
                lineTo(w * 0.12f, h * 0.70f)
                close()
            }
            drawPath(ingot, p)
            drawRoundRect(a, Offset(w * 0.28f, h * 0.36f), Size(w * 0.44f, h * 0.14f), CornerRadius(m * 0.04f))
        }
        SurvivalItemType.IRON_PLATES -> {
            drawRoundRect(p, Offset(w * 0.16f, h * 0.22f), Size(w * 0.62f, h * 0.46f), CornerRadius(m * 0.08f))
            drawRoundRect(a.copy(alpha = 0.85f), Offset(w * 0.26f, h * 0.34f), Size(w * 0.60f, h * 0.44f), CornerRadius(m * 0.08f))
            drawRoundRect(p, Offset(w * 0.30f, h * 0.38f), Size(w * 0.52f, h * 0.36f), CornerRadius(m * 0.06f))
        }

        // Crystals & Shards & Cores
        SurvivalItemType.CRYSTAL, SurvivalItemType.FIRE_CRYSTAL,
        SurvivalItemType.SOLAR_CRYSTAL, SurvivalItemType.FROST_CRYSTAL,
        SurvivalItemType.ENERGY_SHARD, SurvivalItemType.PRISM_SHARD,
        SurvivalItemType.SPEED_CRYSTAL, SurvivalItemType.TELEPORT_CRYSTAL -> {
            val crystal = Path().apply {
                moveTo(cx, h * 0.12f)
                lineTo(w * 0.78f, cy)
                lineTo(cx, h * 0.88f)
                lineTo(w * 0.22f, cy)
                close()
            }
            drawPath(crystal, p)
            drawPath(crystal, a, style = Stroke(width = m * 0.06f))
            drawCircle(a, m * 0.09f, Offset(cx - m * 0.06f, cy - m * 0.12f))
        }
        SurvivalItemType.EMBER_CORE, SurvivalItemType.ABYSS_SPORE, SurvivalItemType.GLOW_SPORE, SurvivalItemType.MAGIC_ESSENCE -> {
            drawCircle(p.copy(alpha = 0.35f), m * 0.38f, Offset(cx, cy))
            drawCircle(p, m * 0.25f, Offset(cx, cy))
            drawCircle(a, m * 0.12f, Offset(cx - m * 0.05f, cy - m * 0.05f))
        }
        SurvivalItemType.PALE_ROOT -> {
            drawLine(p, Offset(w * 0.22f, h * 0.78f), Offset(w * 0.72f, h * 0.24f), strokeWidth = m * 0.12f, cap = StrokeCap.Round)
            drawLine(a, Offset(w * 0.46f, h * 0.52f), Offset(w * 0.78f, h * 0.58f), strokeWidth = m * 0.09f, cap = StrokeCap.Round)
            drawLine(a, Offset(w * 0.40f, h * 0.58f), Offset(w * 0.32f, h * 0.26f), strokeWidth = m * 0.08f, cap = StrokeCap.Round)
        }
        SurvivalItemType.RUNE_TABLET -> {
            drawRoundRect(p, Offset(w * 0.20f, h * 0.16f), Size(w * 0.60f, h * 0.68f), CornerRadius(m * 0.12f))
            drawCircle(a, m * 0.14f, Offset(cx, cy), style = Stroke(width = m * 0.07f))
            drawLine(a, Offset(cx, h * 0.28f), Offset(cx, h * 0.72f), strokeWidth = m * 0.06f, cap = StrokeCap.Round)
        }
        SurvivalItemType.MUSHROOM_FIBER -> {
            drawLine(p, Offset(w * 0.24f, h * 0.80f), Offset(w * 0.68f, h * 0.22f), strokeWidth = m * 0.10f, cap = StrokeCap.Round)
            drawLine(a, Offset(w * 0.34f, h * 0.82f), Offset(w * 0.80f, h * 0.34f), strokeWidth = m * 0.09f, cap = StrokeCap.Round)
            drawLine(p.copy(alpha = 0.85f), Offset(w * 0.18f, h * 0.62f), Offset(w * 0.56f, h * 0.18f), strokeWidth = m * 0.08f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFFFD6F4), m * 0.09f, Offset(w * 0.68f, h * 0.24f))
            drawCircle(Color(0xFFFFD6F4), m * 0.07f, Offset(w * 0.78f, h * 0.38f))
        }
        SurvivalItemType.FLOWER_DYE -> {
            val r = m * 0.14f
            for (k in 0 until 5) {
                val ang = k * (2f * kotlin.math.PI.toFloat() / 5f)
                drawCircle(p, r, Offset(cx + kotlin.math.cos(ang) * r * 1.15f, cy - m * 0.04f + kotlin.math.sin(ang) * r * 1.15f))
            }
            drawCircle(Color(0xFFFFE57F), r * 0.82f, Offset(cx, cy - m * 0.04f))
            drawLine(Color(0xFF5FB878), Offset(cx, cy + m * 0.10f), Offset(cx, h * 0.86f), strokeWidth = m * 0.09f, cap = StrokeCap.Round)
        }
        SurvivalItemType.SAND -> {
            val dune = Path().apply {
                moveTo(w * 0.12f, h * 0.76f)
                quadraticTo(w * 0.42f, h * 0.26f, w * 0.88f, h * 0.76f)
                close()
            }
            drawPath(dune, p)
            drawCircle(a, m * 0.07f, Offset(w * 0.38f, h * 0.60f))
            drawCircle(a, m * 0.06f, Offset(w * 0.60f, h * 0.66f))
        }
        SurvivalItemType.ICE -> {
            drawRoundRect(p, Offset(w * 0.18f, h * 0.20f), Size(w * 0.64f, h * 0.60f), CornerRadius(m * 0.14f))
            drawLine(Color.White.copy(alpha = 0.85f), Offset(w * 0.28f, h * 0.34f), Offset(w * 0.66f, h * 0.68f), strokeWidth = m * 0.08f, cap = StrokeCap.Round)
            drawLine(a, Offset(w * 0.32f, h * 0.62f), Offset(w * 0.56f, h * 0.32f), strokeWidth = m * 0.06f, cap = StrokeCap.Round)
        }
        SurvivalItemType.DARK_STONE -> {
            val rock = Path().apply {
                moveTo(w * 0.22f, h * 0.22f)
                lineTo(w * 0.74f, h * 0.18f)
                lineTo(w * 0.86f, h * 0.56f)
                lineTo(w * 0.64f, h * 0.82f)
                lineTo(w * 0.20f, h * 0.74f)
                close()
            }
            drawPath(rock, p)
            drawLine(a, Offset(w * 0.30f, h * 0.36f), Offset(w * 0.66f, h * 0.54f), strokeWidth = m * 0.06f, cap = StrokeCap.Round)
        }
        SurvivalItemType.COAL -> {
            val lump = Path().apply {
                moveTo(w * 0.28f, h * 0.20f)
                lineTo(w * 0.72f, h * 0.26f)
                lineTo(w * 0.82f, h * 0.62f)
                lineTo(w * 0.54f, h * 0.82f)
                lineTo(w * 0.18f, h * 0.68f)
                close()
            }
            drawPath(lump, p)
            drawCircle(a.copy(alpha = 0.85f), m * 0.09f, Offset(w * 0.42f, h * 0.42f))
        }

        // Building & Stations
        SurvivalItemType.FENCE -> {
            drawRoundRect(p, Offset(w * 0.22f, h * 0.20f), Size(w * 0.16f, h * 0.62f), CornerRadius(m * 0.05f))
            drawRoundRect(p, Offset(w * 0.62f, h * 0.20f), Size(w * 0.16f, h * 0.62f), CornerRadius(m * 0.05f))
            drawRoundRect(a, Offset(w * 0.14f, h * 0.42f), Size(w * 0.72f, h * 0.16f), CornerRadius(m * 0.04f))
        }
        SurvivalItemType.CAMPFIRE -> {
            drawLine(Color(0xFF7D5333), Offset(w * 0.22f, h * 0.74f), Offset(w * 0.78f, h * 0.64f), strokeWidth = m * 0.12f, cap = StrokeCap.Round)
            drawLine(Color(0xFF7D5333), Offset(w * 0.22f, h * 0.64f), Offset(w * 0.78f, h * 0.74f), strokeWidth = m * 0.12f, cap = StrokeCap.Round)
            drawCircle(p, m * 0.24f, Offset(cx, h * 0.46f))
            drawCircle(a, m * 0.12f, Offset(cx, h * 0.48f))
        }
        SurvivalItemType.WORKBENCH -> {
            drawRoundRect(p, Offset(w * 0.16f, h * 0.28f), Size(w * 0.68f, h * 0.46f), CornerRadius(m * 0.10f))
            drawRoundRect(a, Offset(w * 0.24f, h * 0.36f), Size(w * 0.32f, h * 0.16f), CornerRadius(m * 0.04f))
        }
        SurvivalItemType.FURNACE -> {
            drawRoundRect(p, Offset(w * 0.16f, h * 0.18f), Size(w * 0.68f, h * 0.66f), CornerRadius(m * 0.14f))
            drawRoundRect(Color(0xFF232730), Offset(w * 0.30f, h * 0.46f), Size(w * 0.40f, h * 0.34f), CornerRadius(m * 0.10f))
            drawCircle(a, m * 0.12f, Offset(cx, h * 0.64f))
            drawRoundRect(Color(0xFF3E4550), Offset(w * 0.24f, h * 0.24f), Size(w * 0.52f, h * 0.12f), CornerRadius(m * 0.04f))
        }
        SurvivalItemType.ANVIL -> {
            drawRoundRect(p, Offset(w * 0.14f, h * 0.26f), Size(w * 0.72f, h * 0.22f), CornerRadius(m * 0.08f))
            drawRoundRect(a, Offset(w * 0.20f, h * 0.28f), Size(w * 0.60f, h * 0.08f), CornerRadius(m * 0.04f))
            drawRoundRect(p, Offset(w * 0.34f, h * 0.46f), Size(w * 0.32f, h * 0.22f), CornerRadius(m * 0.04f))
            drawRoundRect(p, Offset(w * 0.22f, h * 0.66f), Size(w * 0.56f, h * 0.16f), CornerRadius(m * 0.06f))
        }
        SurvivalItemType.TORCH, SurvivalItemType.LANTERN -> {
            drawLine(Color(0xFF7D5432), Offset(cx, h * 0.84f), Offset(cx, h * 0.44f), strokeWidth = m * 0.12f, cap = StrokeCap.Round)
            drawCircle(a.copy(alpha = 0.45f), m * 0.28f, Offset(cx, h * 0.32f))
            drawCircle(p, m * 0.17f, Offset(cx, h * 0.32f))
        }

        // Seeds
        SurvivalItemType.BERRY_SEEDS, SurvivalItemType.FLOWER_SEEDS, SurvivalItemType.GLOW_SEEDS -> {
            drawCircle(p, m * 0.13f, Offset(w * 0.38f, h * 0.56f))
            drawCircle(a, m * 0.13f, Offset(w * 0.62f, h * 0.58f))
            drawCircle(p, m * 0.12f, Offset(w * 0.50f, h * 0.36f))
        }
        else -> when {
            item.isWoodMaterial -> {
                rotate(-25f, Offset(cx, cy)) {
                    drawRoundRect(p, Offset(w * 0.14f, h * 0.34f), Size(w * 0.72f, h * 0.32f), CornerRadius(m * 0.12f))
                    drawCircle(a, m * 0.12f, Offset(w * 0.76f, cy))
                }
            }
            item.isDoorTile -> {
                drawRoundRect(p, Offset(w * 0.24f, h * 0.14f), Size(w * 0.52f, h * 0.72f), CornerRadius(m * 0.10f))
                drawRoundRect(a, Offset(w * 0.32f, h * 0.22f), Size(w * 0.36f, h * 0.22f), CornerRadius(m * 0.05f))
                drawCircle(Color(0xFFFFD54F), m * 0.065f, Offset(w * 0.64f, h * 0.54f))
            }
            item.isFloorTile -> {
                drawRoundRect(p, Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.64f), CornerRadius(m * 0.10f))
                drawLine(a, Offset(w * 0.16f, h * 0.40f), Offset(w * 0.84f, h * 0.40f), strokeWidth = m * 0.06f)
                drawLine(a, Offset(w * 0.16f, h * 0.62f), Offset(w * 0.84f, h * 0.62f), strokeWidth = m * 0.06f)
            }
            item.isWallTile -> {
                drawRoundRect(p, Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.64f), CornerRadius(m * 0.12f))
                drawRoundRect(a.copy(alpha = 0.7f), Offset(w * 0.20f, h * 0.24f), Size(w * 0.28f, h * 0.20f), CornerRadius(m * 0.04f))
                drawRoundRect(a.copy(alpha = 0.7f), Offset(w * 0.52f, h * 0.50f), Size(w * 0.28f, h * 0.20f), CornerRadius(m * 0.04f))
            }
            item.isChestTile -> {
                drawRoundRect(p, Offset(w * 0.16f, h * 0.26f), Size(w * 0.68f, h * 0.50f), CornerRadius(m * 0.12f))
                drawRoundRect(a, Offset(w * 0.16f, h * 0.44f), Size(w * 0.68f, h * 0.11f), CornerRadius(m * 0.03f))
                drawCircle(Color.White, m * 0.07f, Offset(cx, h * 0.50f))
            }
            item.isBedTile -> {
                drawRoundRect(p, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), CornerRadius(m * 0.10f))
                drawRoundRect(a, Offset(w * 0.26f, h * 0.24f), Size(w * 0.48f, h * 0.16f), CornerRadius(m * 0.06f))
                drawRoundRect(Color(0xFFFFF5EB), Offset(w * 0.24f, h * 0.42f), Size(w * 0.52f, h * 0.22f), CornerRadius(m * 0.06f))
            }
            item.isTableTile -> {
                drawRoundRect(p, Offset(w * 0.16f, h * 0.26f), Size(w * 0.68f, h * 0.46f), CornerRadius(m * 0.10f))
                drawCircle(a, m * 0.12f, Offset(cx, cy))
            }
            item.category == ItemCategory.RESOURCES || item.category == ItemCategory.MATERIALS -> {
                drawRoundRect(p, Offset(w * 0.18f, h * 0.22f), Size(w * 0.64f, h * 0.56f), CornerRadius(m * 0.20f))
                drawCircle(a, m * 0.12f, Offset(w * 0.38f, h * 0.42f))
                drawCircle(a, m * 0.08f, Offset(w * 0.60f, h * 0.58f))
            }
            else -> {
                drawRoundRect(p, Offset(w * 0.20f, h * 0.20f), Size(w * 0.60f, h * 0.60f), CornerRadius(m * 0.16f))
                drawCircle(a, m * 0.14f, Offset(cx, cy))
            }
        }
    }
    }
}

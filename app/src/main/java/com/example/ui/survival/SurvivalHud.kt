package com.example.ui.survival

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Direction
import com.example.survival.model.SurvivalPanel
import com.example.survival.model.SurvivalRenderState
import com.example.survival.model.WeatherType
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SurvivalHud(
    state: SurvivalRenderState,
    onToggleHideHud: () -> Unit,
    onPauseClick: () -> Unit,
    onToggleStop: () -> Unit,
    onToggleReverse: () -> Unit,
    onToggleCreep: () -> Unit,
    onDirectionClick: (Direction) -> Unit,
    onContextAction: () -> Unit,
    onOpenPanel: (SurvivalPanel) -> Unit,
    onOpenBuildTab: () -> Unit,
    onOpenMapModal: () -> Unit,
    onRotateBuild: () -> Unit,
    onPlaceBuild: () -> Unit,
    onDismantleBuild: () -> Unit,
    onExitBuild: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.hideHud) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                tonalElevation = 4.dp,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                IconButton(
                    onClick = onToggleHideHud,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("survival_show_hud_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = "Показать интерфейс",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        // TOP STATUS BAR
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Hunger, Energy, Level, Coins Capsule
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    tonalElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiniGauge(
                            icon = Icons.Rounded.Restaurant,
                            value = state.hunger / 100f,
                            label = "${state.hunger.toInt()}%",
                            color = Color(0xFFE86F52)
                        )
                        MiniGauge(
                            icon = Icons.Rounded.Bolt,
                            value = state.energy / 100f,
                            label = "${state.energy.toInt()}%",
                            color = Color(0xFF4FB3E8)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = "Уровень", tint = Color(0xFF4F9D7A), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Ур.${state.level}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = "Монеты", tint = Color(0xFFE8A838), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = state.coins.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        tonalElevation = 4.dp
                    ) {
                        IconButton(
                            onClick = onToggleHideHud,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("survival_hide_hud_button")
                        ) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = "Скрыть интерфейс", modifier = Modifier.size(20.dp))
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        tonalElevation = 4.dp
                    ) {
                        IconButton(
                            onClick = onPauseClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("survival_pause_button")
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Пауза")
                        }
                    }
                }
            }

            // Biome + Time of Day + Weather Strip
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                    tonalElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(state.currentBiome.accentColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isUnderground) "Подземные пещеры" else state.currentBiome.titleRu,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = " • ${if (state.isUnderground) "Темно" else state.dayPhase.titleRu}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!state.isUnderground && state.weather != WeatherType.CLEAR) {
                            Text(
                                text = " • ${state.weather.titleRu}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Active Buffs
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.buffs.hasteRemainingSec > 0f) {
                        SmallBuffBadge(Icons.Rounded.Handyman, "${ceil(state.buffs.hasteRemainingSec).toInt()}с", Color(0xFF4F9D7A))
                    }
                    if (state.buffs.speedRemainingSec > 0f) {
                        SmallBuffBadge(Icons.Rounded.Bolt, "${ceil(state.buffs.speedRemainingSec).toInt()}с", Color(0xFF8E5CD9))
                    }
                    if (state.buffs.coldShieldRemainingSec > 0f) {
                        SmallBuffBadge(Icons.Rounded.AcUnit, "${ceil(state.buffs.coldShieldRemainingSec).toInt()}с", Color(0xFF4EB4F0))
                    }
                }
            }

            // Toast Notice Banner
            AnimatedVisibility(
                visible = state.activeNotice != null,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier.padding(top = 8.dp)
            ) {
                state.activeNotice?.let { notice ->
                    val accent = Color(notice.accentHex.toInt())
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        tonalElevation = 6.dp,
                        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = notice.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(text = notice.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // BOTTOM AREA: Minimap + Movement / Building / Action Bars
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Building Mode Floating Bar OR Context Action Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Minimap + Tap to open Full Map
                SurvivalMinimapCard(
                    state = state,
                    onClick = onOpenMapModal,
                    modifier = Modifier.testTag("survival_minimap")
                )

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.contextActionLabel != null && state.buildModeItem == null) {
                        Button(
                            onClick = onContextAction,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57), contentColor = Color.White),
                            modifier = Modifier.testTag("survival_context_action_button")
                        ) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = state.contextActionLabel, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (state.buildModeItem != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            tonalElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onRotateBuild, modifier = Modifier.size(48.dp).testTag("build_rotate_button")) {
                                    Icon(Icons.Rounded.RotateRight, contentDescription = "Повернуть")
                                }
                                IconButton(
                                    onClick = onPlaceBuild,
                                    enabled = state.buildPreviewValid,
                                    modifier = Modifier.size(48.dp).testTag("build_place_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Поставить",
                                        tint = if (state.buildPreviewValid) Color(0xFF3E9C67) else MaterialTheme.colorScheme.outline
                                    )
                                }
                                IconButton(onClick = onDismantleBuild, modifier = Modifier.size(48.dp).testTag("build_dismantle_button")) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Разобрать постройку спереди")
                                }
                                IconButton(onClick = onExitBuild, modifier = Modifier.size(48.dp).testTag("build_exit_button")) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Выйти из строительства")
                                }
                            }
                        }
                    }

                    // Movement Precision Cluster (Stop, Reverse, Creep + Compact D-Pad)
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
                            GearTogglePill(
                                label = if (state.isStopped) "Идти" else "Стоп",
                                icon = if (state.isStopped) Icons.Rounded.PlayArrow else Icons.Rounded.Stop,
                                active = state.isStopped,
                                activeColor = Color(0xFFE86F52),
                                onClick = onToggleStop,
                                testTag = "survival_stop_button"
                            )
                            GearTogglePill(
                                label = "Назад",
                                icon = Icons.Rounded.Undo,
                                active = state.isReversing,
                                activeColor = Color(0xFFE8A838),
                                onClick = onToggleReverse,
                                testTag = "survival_reverse_button"
                            )
                            GearTogglePill(
                                label = "Медл.",
                                icon = Icons.Rounded.SlowMotionVideo,
                                active = state.isCreepSlow,
                                activeColor = Color(0xFF4FB3E8),
                                onClick = onToggleCreep,
                                testTag = "survival_creep_button"
                            )
                        }

                        // Compact 4-way directional pad for fine coiling
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            SmallDirBtn(Icons.Rounded.KeyboardArrowUp, "Вверх", "surv_dpad_up") { onDirectionClick(Direction.UP) }
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                SmallDirBtn(Icons.Rounded.KeyboardArrowLeft, "Влево", "surv_dpad_left") { onDirectionClick(Direction.LEFT) }
                                SmallDirBtn(Icons.Rounded.KeyboardArrowDown, "Вниз", "surv_dpad_down") { onDirectionClick(Direction.DOWN) }
                                SmallDirBtn(Icons.Rounded.KeyboardArrowRight, "Вправо", "surv_dpad_right") { onDirectionClick(Direction.RIGHT) }
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar: Inventory, Craft, Build, Map/Skills
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HudTabButton(
                        icon = Icons.Rounded.Backpack,
                        label = "Инвентарь",
                        selected = state.openPanel == SurvivalPanel.INVENTORY,
                        onClick = { onOpenPanel(SurvivalPanel.INVENTORY) },
                        testTag = "survival_inventory_button"
                    )
                    HudTabButton(
                        icon = Icons.Rounded.Handyman,
                        label = "Крафт",
                        selected = state.openPanel == SurvivalPanel.CRAFTING,
                        onClick = { onOpenPanel(SurvivalPanel.CRAFTING) },
                        testTag = "survival_craft_button"
                    )
                    HudTabButton(
                        icon = Icons.Rounded.Build,
                        label = "Стройка",
                        selected = state.buildModeItem != null,
                        onClick = onOpenBuildTab,
                        testTag = "survival_build_button"
                    )
                    HudTabButton(
                        icon = Icons.Rounded.Map,
                        label = "Карта",
                        selected = false,
                        onClick = onOpenMapModal,
                        testTag = "survival_map_button"
                    )
                    HudTabButton(
                        icon = Icons.Rounded.Star,
                        label = if (state.skillPoints > 0) "Навыки (${state.skillPoints})" else "Навыки",
                        selected = state.openPanel == SurvivalPanel.SKILLS_QUESTS,
                        onClick = { onOpenPanel(SurvivalPanel.SKILLS_QUESTS) },
                        testTag = "survival_skills_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniGauge(
    icon: ImageVector,
    value: Float,
    label: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.Start, modifier = Modifier.width(56.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        }
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            color = color,
            trackColor = color.copy(alpha = 0.2f),
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
        )
    }
}

@Composable
private fun SmallBuffBadge(icon: ImageVector, text: String, color: Color) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)) {
        Row(modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun GearTogglePill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) activeColor else MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        tonalElevation = 3.dp,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SmallDirBtn(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.80f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDesc, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun HudTabButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun SurvivalMinimapCard(
    state: SurvivalRenderState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF161D26).copy(alpha = 0.86f),
        tonalElevation = 4.dp,
        modifier = modifier
            .size(86.dp)
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val scale = size.minDimension / 62f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            for (pt in state.minimapPoints) {
                val px = cx + pt.dx * scale
                val py = cy + pt.dy * scale
                val dotSize = if (pt.kind == 1) scale * 2.6f else scale * 2.1f
                drawRect(
                    color = Color(pt.colorArgb),
                    topLeft = Offset(px - dotSize * 0.5f, py - dotSize * 0.5f),
                    size = Size(dotSize, dotSize)
                )
            }

            // Magic Compass bearing arrow around minimap edge
            state.compassBearing?.let { (bx, by) ->
                val ang = atan2(by, bx)
                val r = size.minDimension * 0.42f
                drawCircle(
                    color = Color(0xFFFFD54F),
                    radius = 4.dp.toPx(),
                    center = Offset(cx + cos(ang) * r, cy + sin(ang) * r)
                )
            }

            // Player dot
            drawCircle(Color.White, 3.2.dp.toPx(), Offset(cx, cy))
        }
    }
}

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.survival.model.EquipmentSlot
import com.example.survival.model.MultiplayerRole
import com.example.survival.model.SurvivalPanel
import com.example.survival.model.SurvivalRenderState
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SurvivalHud(
    state: SurvivalRenderState,
    onPauseClick: () -> Unit,
    onContextAction: () -> Unit,
    onQuickUseItem: () -> Unit,
    onOpenPanel: (SurvivalPanel) -> Unit,
    onOpenBuildTab: () -> Unit,
    onOpenMapModal: () -> Unit,
    onRotateBuild: () -> Unit,
    onPlaceBuild: () -> Unit,
    onDismantleBuild: () -> Unit,
    onExitBuild: () -> Unit,
    onRequestTradeWithPlayer: (String) -> Unit,
    onDismissClueNote: () -> Unit = {},
    onDismissTrialPrompt: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compactLandscape = maxHeight < 480.dp
        val minimapSizeDp = if (compactLandscape) 64.dp else 80.dp

        // TOP STATUS BAR & MINIMAP
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = if (compactLandscape) 4.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MiniGauge(
                                    icon = Icons.Rounded.Favorite,
                                    value = state.hp / state.maxHp.coerceAtLeast(1f),
                                    label = "${state.hp.toInt()}/${state.maxHp.toInt()}",
                                    color = Color(0xFFE84F6B),
                                    widthDp = 62
                                )
                                MiniGauge(
                                    icon = Icons.Rounded.Restaurant,
                                    value = state.hunger / 100f,
                                    label = "${state.hunger.toInt()}%",
                                    color = Color(0xFFE87A48),
                                    widthDp = 48
                                )
                                MiniGauge(
                                    icon = Icons.Rounded.Bolt,
                                    value = state.energy / 100f,
                                    label = "${state.energy.toInt()}%",
                                    color = Color(0xFF4FB3E8),
                                    widthDp = 48
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Timeline, contentDescription = "Длина", tint = Color(0xFF56D47A), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "${state.snakeLength}/${state.maxSnakeLength}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Star, contentDescription = "Уровень", tint = Color(0xFF4F9D7A), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "Ур.${state.level}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.MonetizationOn, contentDescription = "Монеты", tint = Color(0xFFE8A838), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = state.coins.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                val totalDefPct = ((state.equipmentBonuses.physicalDefense + state.equipmentBonuses.magicDefense) * 50f).toInt()
                                if (totalDefPct > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Shield, contentDescription = "Защита", tint = Color(0xFF7FD5FA), modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "${totalDefPct}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Clean Location Chip (no day/evening or truncated weather clutter)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ) {
                        val areaTitle = if (state.isUnderground) {
                            "${state.currentDungeonType?.titleRu ?: "Подземелье"} • Глубины"
                        } else {
                            state.currentBiome.titleRu
                        }
                        val areaAccent = if (state.isUnderground) {
                            state.currentDungeonType?.accentColor ?: Color(0xFF4BE6DC)
                        } else {
                            state.currentBiome.accentColor
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(areaAccent)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = areaTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Altar Pointer active HUD arrow indicator
                    state.altarPointerBearing?.let { (abx, aby) ->
                        val distTiles = kotlin.math.hypot(abx, aby).toInt().coerceAtLeast(1)
                        val bearingRad = atan2(aby, abx)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF28183D).copy(alpha = 0.92f),
                            tonalElevation = 4.dp,
                            modifier = Modifier
                                .border(1.dp, Color(0xFFD08CFF).copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                                .testTag("altar_pointer_indicator")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Canvas(modifier = Modifier.size(18.dp)) {
                                    val c = Offset(size.width * 0.5f, size.height * 0.5f)
                                    val dx = cos(bearingRad)
                                    val dy = sin(bearingRad)
                                    val px = -dy
                                    val py = dx
                                    val r = size.minDimension * 0.44f
                                    val tip = Offset(c.x + dx * r, c.y + dy * r)
                                    val left = Offset(c.x - dx * r * 0.65f + px * r * 0.58f, c.y - dy * r * 0.65f + py * r * 0.58f)
                                    val notch = Offset(c.x - dx * r * 0.28f, c.y - dy * r * 0.28f)
                                    val right = Offset(c.x - dx * r * 0.65f - px * r * 0.58f, c.y - dy * r * 0.65f - py * r * 0.58f)
                                    val arrowPath = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(tip.x, tip.y)
                                        lineTo(left.x, left.y)
                                        lineTo(notch.x, notch.y)
                                        lineTo(right.x, right.y)
                                        close()
                                    }
                                    drawPath(arrowPath, Color(0xFFE0B4FF))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Алтарь • ${distTiles}м",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFF3DCFF),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Multiplayer Room & Teammates Bar (tap player chip to trade!)
                    if (state.multiplayerRole != MultiplayerRole.SOLO) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.multiplayerRoomLabel?.let { lbl ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF1F3647).copy(alpha = 0.90f),
                                    tonalElevation = 2.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color(0xFF56F29A), modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = lbl,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (state.remotePlayers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.remotePlayers.forEach { rp ->
                                        Surface(
                                            onClick = { onRequestTradeWithPlayer(rp.playerId) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                                            tonalElevation = 3.dp,
                                            modifier = Modifier.testTag("hud_player_${rp.playerId}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(rp.colorArgb))
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = "${rp.name} (${rp.hp.toInt()})",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 1
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    Icons.Rounded.SwapHoriz,
                                                    contentDescription = "Предложить обмен",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active Buffs
                    if (state.buffs.hasteRemainingSec > 0f ||
                        state.buffs.speedRemainingSec > 0f ||
                        state.buffs.coldShieldRemainingSec > 0f
                    ) {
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
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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

                    SurvivalMinimapCard(
                        state = state,
                        sizeDp = minimapSizeDp,
                        onClick = onOpenMapModal,
                        modifier = Modifier.testTag("survival_minimap")
                    )
                }
            }

            // Connection Warning Banner in LAN Multiplayer
            state.connectionWarning?.let { warn ->
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF4D1E24).copy(alpha = 0.92f),
                    tonalElevation = 5.dp,
                    modifier = Modifier.widthIn(max = 380.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(warn, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }

            // Boss Health Bar strictly gated inside dungeon boss encounter (surface walk-in & underground)
            val boss = state.activeBoss
            if (boss != null && boss.hp > 0f) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF21141C).copy(alpha = 0.92f),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .border(1.dp, boss.kind.accentColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = boss.kind.accentColor, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (boss.phase >= 2) "${boss.kind.titleRu} • ФАЗА II" else boss.kind.titleRu,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (boss.phase >= 2) Color(0xFFFFD54F) else Color.White
                                )
                            }
                            Text(
                                text = "${boss.hp.toInt()} / ${boss.maxHp.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFD6DF)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (boss.hp / boss.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                            color = when {
                                boss.stunRemainingSec > 0f -> Color(0xFFFFE066)
                                boss.shieldActive -> Color(0xFF6ECBFF)
                                boss.phase >= 2 -> Color(0xFFFF3864)
                                else -> boss.kind.accentColor
                            },
                            trackColor = Color.White.copy(alpha = 0.16f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                        )
                        if (boss.stunRemainingSec > 0f) {
                            Text(
                                text = "ОГЛУШЁН ${String.format("%.1f", boss.stunRemainingSec)}с • Урон ×2.5!",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFFE066)
                            )
                        } else if (boss.shieldActive) {
                            val hint = when (boss.kind) {
                                com.example.survival.model.EnemyKind.BOSS_STONE_GOLEM -> "ЩИТ • Разбейте светящиеся колонны!"
                                com.example.survival.model.EnemyKind.BOSS_MUSHROOM_WARDEN -> "ЩИТ • Активируйте взрывные споры!"
                                com.example.survival.model.EnemyKind.BOSS_CRYSTAL_DRAGON -> "ЩИТ • Активируйте зеркала призмы!"
                                com.example.survival.model.EnemyKind.BOSS_ANCIENT_KEEPER -> "ЩИТ • Печати суда по порядку 1→2→3!"
                                else -> "ЩИТ • Соберите сферы холода!"
                            }
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF9BE8FF)
                            )
                        }
                    }
                }
            }

            // Dungeon Clue / Lore Note Overlay
            state.activeClueNote?.let { clue ->
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF2B2218).copy(alpha = 0.96f),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, Color(0xFFE6C88A).copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = clue.titleRu,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFFE57F)
                            )
                            IconButton(
                                onClick = onDismissClueNote,
                                modifier = Modifier.size(36.dp).testTag("clue_note_close")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Закрыть записку", tint = Color(0xFFFFE57F))
                            }
                        }
                        Text(
                            text = clue.textRu,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF6EAD4)
                        )
                    }
                }
            }

            // Active Evolution Trial Tracker
            state.activeTrialPrompt?.let { trial ->
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF17202B).copy(alpha = 0.92f),
                    tonalElevation = 5.dp,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .border(1.dp, trial.branch.color.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = trial.branch.color, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${trial.shrineTitleRu} • ${trial.currentProgress}/${trial.requiredProgress}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onDismissTrialPrompt,
                                modifier = Modifier.size(28.dp).testTag("trial_tracker_close")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Скрыть испытание", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = "${trial.trialDescriptionRu} -> ${trial.candidateAbility.titleRu}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD6E2F0)
                        )
                        LinearProgressIndicator(
                            progress = { (trial.currentProgress.toFloat() / trial.requiredProgress.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            color = trial.branch.color,
                            trackColor = Color.White.copy(alpha = 0.16f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.fillMaxWidth().height(5.dp)
                        )
                    }
                }
            }

            // Toast Notice Banner
            AnimatedVisibility(
                visible = state.activeNotice != null,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier.padding(top = 6.dp)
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

        // BOTTOM AREA: Touch Hint + Quick Item + Context/Build + Menu Bar (NO Virtual Joystick)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = if (compactLandscape) 5.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 4.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Equipped Quick-Use Item button (Left/Bottom if assigned)
                val quickItem = state.equipment[EquipmentSlot.QUICK_ITEM]
                if (quickItem != null) {
                    FilledTonalButton(
                        onClick = onQuickUseItem,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("survival_quick_item_button")
                    ) {
                        ItemVectorIcon(item = quickItem, sizeDp = 20.dp, showRarityFrame = false)
                        Spacer(Modifier.width(6.dp))
                        Text(quickItem.titleRu, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                // Right floating actions: Quick Dismantle, Context Action OR Build Toolbar
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.nearbyDismantleId != null && state.buildModeItem == null) {
                        FilledTonalButton(
                            onClick = onDismantleBuild,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("survival_quick_dismantle_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Разобрать", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (state.contextActionLabel != null && state.buildModeItem == null) {
                        val onCd = state.attackCooldownRatio > 0.05f && state.contextActionLabel.startsWith("Ударить")
                        Button(
                            onClick = onContextAction,
                            enabled = !onCd,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.contextActionLabel.startsWith("Ударить")) Color(0xFFB83A4E) else Color(0xFF2B6E57),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("survival_context_action_button")
                        ) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = state.contextActionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                }
            }

            // Bottom Action Bar: Inventory(+Equipment), Craft, Build, Skills (Map is accessed via top-right Minimap tap)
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
                        selected = state.openPanel == SurvivalPanel.INVENTORY || state.openPanel == SurvivalPanel.EQUIPMENT,
                        onClick = { onOpenPanel(SurvivalPanel.INVENTORY) },
                        testTag = "survival_inventory_button"
                    )
                    HudTabButton(
                        icon = Icons.Rounded.Handyman,
                        label = if (state.craftHoldingSlot != null) "Крафт (!)" else "Крафт",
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
                        icon = Icons.Rounded.Star,
                        label = "Эволюция",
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
    color: Color,
    widthDp: Int = 54
) {
    Column(horizontalAlignment = Alignment.Start, modifier = Modifier.width(widthDp.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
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
    modifier: Modifier = Modifier,
    sizeDp: androidx.compose.ui.unit.Dp = 80.dp
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF161D26).copy(alpha = 0.86f),
        tonalElevation = 4.dp,
        modifier = modifier
            .size(sizeDp)
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val scale = size.minDimension / 62f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f

            for (pt in state.minimapPoints) {
                val px = cx + pt.dx * scale
                val py = cy + pt.dy * scale
                when (pt.kind) {
                    5 -> {
                        val r = maxOf(3.dp.toPx(), scale * 1.4f)
                        drawCircle(Color.Black.copy(alpha = 0.6f), r + 1.4f, Offset(px, py))
                        drawCircle(Color(pt.colorArgb), r, Offset(px, py))
                    }
                    6 -> {
                        val r = maxOf(3.2.dp.toPx(), scale * 1.5f)
                        drawCircle(Color(0xFF141820), r + 1.5f, Offset(px, py))
                        drawCircle(Color(pt.colorArgb), r, Offset(px, py))
                    }
                    else -> {
                        val dotSize = if (pt.kind == 1 || pt.kind == 2 || pt.kind == 4) scale * 2.9f else scale * 2.15f
                        drawRect(
                            color = Color(pt.colorArgb),
                            topLeft = Offset(px - dotSize * 0.5f, py - dotSize * 0.5f),
                            size = Size(dotSize, dotSize)
                        )
                    }
                }
            }

            state.compassBearing?.let { (bx, by) ->
                val ang = atan2(by, bx)
                val r = size.minDimension * 0.42f
                drawCircle(
                    color = Color(0xFFFFD54F),
                    radius = 4.dp.toPx(),
                    center = Offset(cx + cos(ang) * r, cy + sin(ang) * r)
                )
            }

            drawCircle(Color.White, 3.dp.toPx(), Offset(cx, cy))
        }
    }
}

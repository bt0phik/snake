package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import com.example.R
import com.example.game.GameRenderState
import com.example.model.SpeedEffectType
import kotlin.math.ceil

@Composable
fun HudOverlay(
    renderState: GameRenderState,
    onPauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Top Minimalist HUD bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Score & Length capsule
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier.animatedEntrance(index = 0, slideOffsetDp = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatPillItem(label = "СЧЁТ", value = renderState.score.toString(), numericKey = renderState.score)
                        Spacer(modifier = Modifier.width(14.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = 22.dp)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        StatPillItem(label = "ДЛИНА", value = renderState.length.toString(), numericKey = renderState.length)
                    }
                }

                // Current Biome Pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier.animatedEntrance(index = 1, slideOffsetDp = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .animateContentSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(renderState.currentBiome.accentColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = renderState.currentBiome.titleRu,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Pause Button
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier.animatedEntrance(index = 2, slideOffsetDp = 10.dp)
                ) {
                    IconButton(
                        onClick = onPauseClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Subtle Barrier readiness pill + Active Buff Chips with smooth sliding layout
            val effects = renderState.activeEffects
            var lastSpeedKind by remember { mutableStateOf(SpeedEffectType.SPEED_BOOST) }
            var lastSpeedText by remember { mutableStateOf("") }
            if (effects.speedEffect != SpeedEffectType.NONE) {
                lastSpeedKind = effects.speedEffect
                val label = if (effects.speedEffect == SpeedEffectType.SPEED_BOOST) "Ускорение" else "Замедление"
                lastSpeedText = "$label ${ceil(effects.speedRemainingSec).toInt()}с"
            }
            var lastRainbowText by remember { mutableStateOf("") }
            if (effects.rainbowRemainingSec > 0f) {
                lastRainbowText = "Сияние ${ceil(effects.rainbowRemainingSec).toInt()}с"
            }

            val sizeSpring = spring<androidx.compose.ui.unit.IntSize>(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = Spring.DampingRatioNoBouncy
            )

            Row(
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.Center
            ) {
                AnimatedVisibility(
                    visible = effects.speedEffect != SpeedEffectType.NONE,
                    enter = expandHorizontally(expandFrom = Alignment.CenterHorizontally, clip = false, animationSpec = sizeSpring) +
                        scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) +
                        fadeIn(animationSpec = tween(180)),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.CenterHorizontally, clip = false, animationSpec = sizeSpring) +
                        scaleOut(targetScale = 0.78f, animationSpec = tween(160)) +
                        fadeOut(animationSpec = tween(150))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val isBoost = lastSpeedKind == SpeedEffectType.SPEED_BOOST
                        EffectChip(
                            icon = if (isBoost) Icons.Rounded.Bolt else Icons.Rounded.AcUnit,
                            text = lastSpeedText,
                            tint = if (isBoost) Color(0xFFA26BFF) else Color(0xFF53BCEB)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }

                AnimatedVisibility(
                    visible = effects.rainbowRemainingSec > 0f,
                    enter = expandHorizontally(expandFrom = Alignment.CenterHorizontally, clip = false, animationSpec = sizeSpring) +
                        scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) +
                        fadeIn(animationSpec = tween(180)),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.CenterHorizontally, clip = false, animationSpec = sizeSpring) +
                        scaleOut(targetScale = 0.78f, animationSpec = tween(160)) +
                        fadeOut(animationSpec = tween(150))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EffectChip(
                            icon = Icons.Rounded.AutoAwesome,
                            text = lastRainbowText,
                            tint = Color(0xFFFF74C6)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }

                BarrierStatusPill(renderState = renderState)
            }

            // Discovery / Biome Toast Banner
            AnimatedVisibility(
                visible = renderState.banner != null,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier.padding(top = 10.dp)
            ) {
                renderState.banner?.let { banner ->
                    val accent = Color(banner.accentHex.toInt())
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        modifier = Modifier.border(
                            width = 1.dp,
                            color = accent.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(18.dp)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = banner.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = banner.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPillItem(label: String, value: String, numericKey: Int = 0) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AnimatedCounterText(valueKey = numericKey) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun BarrierStatusPill(renderState: GameRenderState) {
    val active = renderState.barrierActiveRemainingSec
    val cooldown = renderState.barrierCooldownRemainingSec
    val isActive = active > 0f
    val isReady = !isActive && cooldown <= 0f
    val accent = when {
        isActive -> Color(0xFF3BF5FF)
        isReady -> Color(0xFF2ED9C3)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }
    val label = when {
        isActive -> "Барьер • ${ceil(active).toInt()}с"
        isReady -> "Барьер • 2× тап"
        else -> "Барьер ${ceil(cooldown).toInt()}с"
    }
    val fraction = when {
        isActive -> (active / renderState.barrierMaxDurationSec).coerceIn(0f, 1f)
        isReady -> 1f
        else -> 1f - (cooldown / renderState.barrierMaxCooldownSec).coerceIn(0f, 1f)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (isActive || isReady) 0.92f else 0.84f),
            modifier = Modifier
                .testTag("classic_barrier_hud")
                .border(
                    width = if (isActive || isReady) 1.dp else 0.5.dp,
                    color = accent.copy(alpha = if (isActive) 0.85f else if (isReady) 0.55f else 0.25f),
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isActive || isReady) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isReady) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .width(72.dp)
                                .size(width = 72.dp, height = 3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .width((72f * fraction).dp)
                                    .size(width = (72f * fraction).dp, height = 3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent)
                            )
                        }
                    }
                }
            }
        }

        // Golden "-5 с" notice directly beneath the barrier cooldown timer
        var lastNoticeText by remember { mutableStateOf("") }
        if (renderState.barrierReduceNoticeText != null) {
            lastNoticeText = renderState.barrierReduceNoticeText
        }
        AnimatedVisibility(
            visible = renderState.barrierReduceNoticeText != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .testTag("barrier_cooldown_reduce_badge")
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFFE57F), Color(0xFFFFB732))
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color(0xFFFFF8D6).copy(alpha = 0.90f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = lastNoticeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF4F2B00)
                )
            }
        }
    }
}

@Composable
private fun EffectChip(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

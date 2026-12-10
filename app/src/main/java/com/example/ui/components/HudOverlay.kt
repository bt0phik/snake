package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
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
import com.example.R
import com.example.game.GameRenderState
import com.example.model.Direction
import com.example.model.SpeedEffectType
import kotlin.math.ceil

@Composable
fun HudOverlay(
    renderState: GameRenderState,
    showTouchDpad: Boolean,
    onPauseClick: () -> Unit,
    onDirectionClick: (Direction) -> Unit,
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
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 4.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatPillItem(label = "СЧЁТ", value = renderState.score.toString())
                        Spacer(modifier = Modifier.width(14.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = 22.dp)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        StatPillItem(label = "ДЛИНА", value = renderState.length.toString())
                    }
                }

                // Current Biome Pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 4.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 4.dp,
                    shadowElevation = 2.dp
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

            // Active Buff Chips (Speed / Slow / Rainbow)
            val effects = renderState.activeEffects
            if (effects.speedEffect != SpeedEffectType.NONE || effects.rainbowRemainingSec > 0f) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (effects.speedEffect == SpeedEffectType.SPEED_BOOST) {
                        EffectChip(
                            icon = Icons.Rounded.Bolt,
                            text = "Ускорение ${ceil(effects.speedRemainingSec).toInt()}с",
                            tint = Color(0xFFA26BFF)
                        )
                    } else if (effects.speedEffect == SpeedEffectType.SLOW_DOWN) {
                        EffectChip(
                            icon = Icons.Rounded.AcUnit,
                            text = "Замедление ${ceil(effects.speedRemainingSec).toInt()}с",
                            tint = Color(0xFF53BCEB)
                        )
                    }
                    if (effects.rainbowRemainingSec > 0f) {
                        EffectChip(
                            icon = Icons.Rounded.AutoAwesome,
                            text = "Сияние ${ceil(effects.rainbowRemainingSec).toInt()}с",
                            tint = Color(0xFFFF74C6)
                        )
                    }
                }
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
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        tonalElevation = 6.dp,
                        shadowElevation = 4.dp,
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

        // Bottom Area: Minimap (Bottom-Left) + Optional Minimalist D-Pad (Bottom-Right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Minimap(
                snapshot = renderState.minimap,
                modifier = Modifier.testTag("world_minimap")
            )

            if (showTouchDpad) {
                MinimalTouchDpad(onDirectionClick = onDirectionClick)
            }
        }
    }
}

@Composable
private fun StatPillItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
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
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        tonalElevation = 3.dp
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

@Composable
private fun MinimalTouchDpad(
    onDirectionClick: (Direction) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DpadArrowButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            contentDesc = stringResource(R.string.cd_dpad_up),
            testTag = "dpad_up",
            onClick = { onDirectionClick(Direction.UP) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DpadArrowButton(
                icon = Icons.Rounded.KeyboardArrowLeft,
                contentDesc = stringResource(R.string.cd_dpad_left),
                testTag = "dpad_left",
                onClick = { onDirectionClick(Direction.LEFT) }
            )
            DpadArrowButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDesc = stringResource(R.string.cd_dpad_down),
                testTag = "dpad_down",
                onClick = { onDirectionClick(Direction.DOWN) }
            )
            DpadArrowButton(
                icon = Icons.Rounded.KeyboardArrowRight,
                contentDesc = stringResource(R.string.cd_dpad_right),
                testTag = "dpad_right",
                onClick = { onDirectionClick(Direction.RIGHT) }
            )
        }
    }
}

@Composable
private fun DpadArrowButton(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp)
        )
    }
}

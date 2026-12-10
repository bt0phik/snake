package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PlayerProgress
import com.example.model.SnakeSkin
import kotlinx.coroutines.delay
import kotlin.math.sin

@Composable
fun SkinsScreen(
    progress: PlayerProgress,
    onSelectSkin: (SnakeSkin) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    val selectedSkin = SnakeSkin.fromId(progress.selectedSkinId)
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            animTime += 0.05f
            delay(32L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("skins_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Внешний вид змейки",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Live animated Snake Preview card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(126.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val segCount = 9
                    val cell = 34.dp.toPx()
                    val startX = size.width * 0.72f
                    val centerY = size.height * 0.5f

                    for (i in segCount - 1 downTo 0) {
                        val t = i.toFloat() / (segCount - 1).toFloat()
                        val segSize = cell * (0.95f - t * 0.28f)
                        val x = startX - i * (cell * 0.88f)
                        val y = centerY + sin(animTime * 2.2f - i * 0.65f) * 11.dp.toPx()
                        val col = if (i == 0) {
                            selectedSkin.headColor
                        } else {
                            Color(
                                red = selectedSkin.bodyStartColor.red + (selectedSkin.bodyEndColor.red - selectedSkin.bodyStartColor.red) * t,
                                green = selectedSkin.bodyStartColor.green + (selectedSkin.bodyEndColor.green - selectedSkin.bodyStartColor.green) * t,
                                blue = selectedSkin.bodyStartColor.blue + (selectedSkin.bodyEndColor.blue - selectedSkin.bodyStartColor.blue) * t
                            )
                        }
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(x - segSize * 0.5f, y - segSize * 0.5f),
                            size = Size(segSize, segSize),
                            cornerRadius = CornerRadius(segSize * 0.3f)
                        )
                        if (i == 0) {
                            val eyeR = segSize * 0.11f
                            drawCircle(Color.White, eyeR * 1.25f, Offset(x + segSize * 0.16f, y - segSize * 0.2f))
                            drawCircle(Color.White, eyeR * 1.25f, Offset(x + segSize * 0.16f, y + segSize * 0.2f))
                            drawCircle(selectedSkin.eyeColor, eyeR * 0.8f, Offset(x + segSize * 0.19f, y - segSize * 0.2f))
                            drawCircle(selectedSkin.eyeColor, eyeR * 0.8f, Offset(x + segSize * 0.19f, y + segSize * 0.2f))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(SnakeSkin.entries) { skin ->
                val unlocked = progress.isSkinUnlocked(skin)
                val isSelected = skin == selectedSkin
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = if (isSelected) 4.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) skin.headColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable(enabled = unlocked) { onSelectSkin(skin) }
                        .testTag("skin_card_${skin.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Swatches
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(skin.headColor)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(skin.bodyStartColor)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(skin.bodyEndColor)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = skin.titleRu,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (unlocked) "Открыто" else skin.unlockHintRu,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!unlocked) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Закрыто",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Выбрано",
                                tint = skin.headColor
                            )
                        }
                    }
                }
            }
        }
    }
}

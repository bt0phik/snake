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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PlayerProgress
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.ui.components.drawSmoothPreviewSnake
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sin

@Composable
fun SkinsScreen(
    progress: PlayerProgress,
    onSelectSkin: (SnakeSkin) -> Unit,
    onSelectSkinStyle: (SnakeRenderStyle) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    val selectedSkin = SnakeSkin.fromId(progress.selectedSkinId)
    val selectedStyle = SnakeRenderStyle.fromId(progress.selectedSkinStyle)
    val unlockedSkins = remember(progress) {
        SnakeSkin.entries.filter { progress.isSkinUnlocked(it) }
    }
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            animTime += 0.045f
            delay(28L)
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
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

        // Live animated Snake Preview card on crisp checkerboard lawn + apple
        Surface(
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(142.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tile = 26.dp.toPx()
                    val cols = ceil(size.width / tile).toInt() + 1
                    val rows = ceil(size.height / tile).toInt() + 1
                    val lightTile = Color(0xFFAAD751)
                    val darkTile = Color(0xFFA2D149)
                    for (r in 0..rows) {
                        for (c in 0..cols) {
                            drawRect(
                                color = if (((r + c) and 1) == 0) lightTile else darkTile,
                                topLeft = Offset(c * tile, r * tile),
                                size = Size(tile + 0.5f, tile + 0.5f)
                            )
                        }
                    }

                    // Cute red apple in front of the snake
                    val applePos = Offset(size.width * 0.84f, size.height * 0.50f)
                    val appleR = tile * 0.42f
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.16f),
                        radius = appleR,
                        center = applePos + Offset(tile * 0.04f, tile * 0.08f)
                    )
                    drawCircle(
                        color = Color(0xFFE7471D),
                        radius = appleR,
                        center = applePos
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f),
                        radius = appleR * 0.30f,
                        center = applePos - Offset(appleR * 0.32f, appleR * 0.32f)
                    )
                    drawRoundRect(
                        color = Color(0xFF47B53E),
                        topLeft = Offset(applePos.x + appleR * 0.05f, applePos.y - appleR * 1.18f),
                        size = Size(appleR * 0.55f, appleR * 0.34f),
                        cornerRadius = CornerRadius(appleR * 0.18f)
                    )

                    val cell = 31.dp.toPx()
                    val headX = size.width * 0.67f
                    val centerY = size.height * 0.52f

                    if (selectedStyle == SnakeRenderStyle.SMOOTH_GOOGLE) {
                        // Graceful S-bend spline spine moving from tail -> head
                        val spineCount = 13
                        val stepX = cell * 0.44f
                        val pts = List(spineCount) { idx ->
                            val px = headX - idx * stepX
                            val waveAmp = 14.dp.toPx()
                            val turnCurve = sin(animTime * 2.1f - idx * 0.42f) * waveAmp
                            Offset(px, centerY + turnCurve)
                        }
                        val dx = pts[0].x - pts[1].x
                        val dy = pts[0].y - pts[1].y
                        val headAngleDeg = atan2(dy, dx) * 180f / PI.toFloat()
                        val pulseMouth = ((sin(animTime * 2.1f) + 1f) * 0.5f)
                        val mouthOpenAmt = ((pulseMouth - 0.52f) / 0.48f).coerceIn(0f, 0.92f)

                        drawSmoothPreviewSnake(
                            points = pts,
                            headAngleDeg = headAngleDeg,
                            cell = cell,
                            skin = selectedSkin,
                            elapsedTime = animTime,
                            lookTarget = applePos,
                            mouthOpenAmt = mouthOpenAmt
                        )
                    } else {
                        val segCount = 9
                        for (i in segCount - 1 downTo 0) {
                            val t = i.toFloat() / (segCount - 1).toFloat()
                            val segSize = cell * (0.94f - t * 0.28f)
                            val x = headX - i * (cell * 0.86f)
                            val y = centerY + sin(animTime * 2.2f - i * 0.65f) * 10.dp.toPx()
                            val col = when {
                                selectedSkin.isRainbow -> Color.hsv((animTime * 145f + i * 28f) % 360f, 0.72f, 0.96f)
                                i == 0 -> selectedSkin.headColor
                                else -> Color(
                                    red = selectedSkin.bodyStartColor.red + (selectedSkin.bodyEndColor.red - selectedSkin.bodyStartColor.red) * t,
                                    green = selectedSkin.bodyStartColor.green + (selectedSkin.bodyEndColor.green - selectedSkin.bodyStartColor.green) * t,
                                    blue = selectedSkin.bodyStartColor.blue + (selectedSkin.bodyEndColor.blue - selectedSkin.bodyStartColor.blue) * t
                                )
                            }
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.14f),
                                topLeft = Offset(x - segSize * 0.5f + 2.dp.toPx(), y - segSize * 0.5f + 3.dp.toPx()),
                                size = Size(segSize, segSize),
                                cornerRadius = CornerRadius(segSize * 0.3f)
                            )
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
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Style Switcher: 1. Segmented vs 2. Smooth Google Style
        Text(
            text = "Вид змейки",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SnakeRenderStyle.entries.forEach { style ->
                val isStyleSelected = style == selectedStyle
                val borderColor = if (isStyleSelected) {
                    selectedSkin.headColor
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                }
                val bgColor = if (isStyleSelected) {
                    selectedSkin.headColor.copy(alpha = 0.13f)
                } else {
                    MaterialTheme.colorScheme.surface
                }
                val tag = if (style == SnakeRenderStyle.SMOOTH_GOOGLE) "skin_style_smooth" else "skin_style_segmented"

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = bgColor,
                    tonalElevation = if (isStyleSelected) 3.dp else 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            width = if (isStyleSelected) 2.dp else 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelectSkinStyle(style) }
                        .testTag(tag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Mini visual diagram icon
                        Canvas(modifier = Modifier.size(30.dp)) {
                            val col = selectedSkin.headColor
                            if (style == SnakeRenderStyle.SMOOTH_GOOGLE) {
                                val path = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(size.width * 0.15f, size.height * 0.72f)
                                    cubicTo(
                                        size.width * 0.40f, size.height * 0.72f,
                                        size.width * 0.45f, size.height * 0.28f,
                                        size.width * 0.78f, size.height * 0.34f
                                    )
                                }
                                drawPath(
                                    path = path,
                                    color = col,
                                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawCircle(Color.White, 2.5.dp.toPx(), Offset(size.width * 0.76f, size.height * 0.24f))
                                drawCircle(Color.White, 2.5.dp.toPx(), Offset(size.width * 0.76f, size.height * 0.44f))
                            } else {
                                val r = CornerRadius(3.dp.toPx())
                                drawRoundRect(col, Offset(2.dp.toPx(), 13.dp.toPx()), Size(8.dp.toPx(), 8.dp.toPx()), r)
                                drawRoundRect(col, Offset(11.dp.toPx(), 11.dp.toPx()), Size(8.dp.toPx(), 8.dp.toPx()), r)
                                drawRoundRect(col, Offset(20.dp.toPx(), 9.dp.toPx()), Size(9.dp.toPx(), 9.dp.toPx()), r)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.titleRu,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = style.subtitleRu,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Quick Vibrant Color Swatch Picker
        Text(
            text = "Цвет змейки",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(unlockedSkins, key = { it.id }) { skin ->
                val isSelected = skin == selectedSkin
                val swatchBrush = if (skin.isRainbow) {
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF5C8A),
                            Color(0xFFFFB84D),
                            Color(0xFF68E87B),
                            Color(0xFF47C8FF),
                            Color(0xFFB36BFF),
                            Color(0xFFFF5C8A)
                        )
                    )
                } else {
                    Brush.linearGradient(listOf(skin.headColor, skin.bodyEndColor))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(swatchBrush)
                        .clickable { onSelectSkin(skin) }
                        .testTag("skin_swatch_${skin.id}")
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = skin.titleRu,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Full Catalog List (all starter colors + biome skins)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(SnakeSkin.entries, key = { it.id }) { skin ->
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
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (skin.isRainbow) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color(0xFFFF5C8A),
                                                    Color(0xFFFFC145),
                                                    Color(0xFF56E39F),
                                                    Color(0xFF47C8FF),
                                                    Color(0xFFAC6BFF),
                                                    Color(0xFFFF5C8A)
                                                )
                                            )
                                        )
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(skin.headColor)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(skin.bodyStartColor)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(skin.bodyEndColor)
                                    )
                                }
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
                                    style = MaterialTheme.typography.bodySmall,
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


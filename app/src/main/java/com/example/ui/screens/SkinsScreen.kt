package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.Path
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
import com.example.model.SwallowedFoodPulse
import com.example.ui.components.animatedEntrance
import com.example.ui.components.drawSegmentedCrashShockwave
import com.example.ui.components.drawSmoothPreviewSnake
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sin

private enum class SkinCategoryTab(val id: String, val titleRu: String) {
    ALL("all", "Все"),
    STARTER("starter", "Базовые"),
    BIOMES("biomes", "Биомы"),
    BOSSES("bosses", "Боссы и подвиги")
}

private val StarterPaletteSkins = listOf(
    SnakeSkin.CLASSIC_BLUE,
    SnakeSkin.MINT,
    SnakeSkin.CRIMSON_POP,
    SnakeSkin.SUNNY_ORANGE,
    SnakeSkin.ROYAL_VIOLET,
    SnakeSkin.TURQUOISE_SKY,
    SnakeSkin.PINK_CANDY,
    SnakeSkin.GOLD_BRIGHT,
    SnakeSkin.RAINBOW_FLOW
)

private val BossAchievementSkins = listOf(
    SnakeSkin.GOLEM_FORGE,
    SnakeSkin.SHROOM_MYCELIUM,
    SnakeSkin.CRYSTAL_WYRM,
    SnakeSkin.RUNIC_SENTINEL,
    SnakeSkin.INFERNO_WYVERN,
    SnakeSkin.ARCHITECT_GOLD,
    SnakeSkin.PUZZLE_MASTER,
    SnakeSkin.TRAILBLAZER,
    SnakeSkin.CONTINENT_VOYAGER,
    SnakeSkin.WORLD_WALKER,
    SnakeSkin.CROWN_ATLAS,
    SnakeSkin.RELIC_HUNTER,
    SnakeSkin.RUIN_CHRONICLER,
    SnakeSkin.LEGEND_MASTER,
    SnakeSkin.SERPENT_TITAN,
    SnakeSkin.ORCHARD_GUARD,
    SnakeSkin.HARVEST_PHOENIX,
    SnakeSkin.FOREST_RANGER,
    SnakeSkin.SPORE_GUARD,
    SnakeSkin.HORIZON_SCOUT,
    SnakeSkin.FORGE_ARTISAN,
    SnakeSkin.CAVE_DELVER,
    SnakeSkin.BEAST_TAMER,
    SnakeSkin.TREASURE_BARON
)

private val BiomeAchievementSkins = SnakeSkin.entries.filterNot {
    it in StarterPaletteSkins || it in BossAchievementSkins
}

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
    val unlockedCount = remember(progress) {
        SnakeSkin.entries.count { progress.isSkinUnlocked(it) }
    }
    var activeTab by remember { mutableStateOf(SkinCategoryTab.ALL) }

    var animTime by remember { mutableFloatStateOf(0f) }
    var previewCrashTimer by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNs = System.nanoTime()
        while (true) {
            delay(16L)
            val now = System.nanoTime()
            val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNs = now
            animTime += dt
            if (previewCrashTimer > 0f) {
                previewCrashTimer = (previewCrashTimer - dt).coerceAtLeast(0f)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .animatedEntrance(index = 0, slideOffsetDp = 10.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Облик змейки",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = selectedSkin.headColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "$unlockedCount / ${SnakeSkin.entries.size}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = selectedSkin.headColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Scrollable Content
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 620.dp
            val isLandscape = maxWidth > maxHeight && isWide
            val starterCols = if (isWide) 5 else 3
            val featCols = if (isWide) 3 else 2
            val starterRows = remember(starterCols) { StarterPaletteSkins.chunked(starterCols) }
            val biomeRows = remember(featCols) { BiomeAchievementSkins.chunked(featCols) }
            val bossRows = remember(featCols) { BossAchievementSkins.chunked(featCols) }

        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .animatedEntrance(index = 1, slideOffsetDp = 14.dp)
        ) {
            if (isLandscape) {
                item(key = "hero_and_style_landscape") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1.15f)) {
                            HeroSnakePreviewCard(
                                skin = selectedSkin,
                                style = selectedStyle,
                                animTime = animTime,
                                crashTimer = previewCrashTimer,
                                onTriggerCrashTest = { previewCrashTimer = 0.85f }
                            )
                        }
                        Column(
                            modifier = Modifier.weight(0.85f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Стиль движения",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            SnakeRenderStyle.entries.forEach { style ->
                                StyleOptionCard(
                                    style = style,
                                    skin = selectedSkin,
                                    isSelected = style == selectedStyle,
                                    onClick = { onSelectSkinStyle(style) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            } else {
                // 1. Hero Animated Live Showcase Card
                item(key = "hero_preview") {
                    HeroSnakePreviewCard(
                        skin = selectedSkin,
                        style = selectedStyle,
                        animTime = animTime,
                        crashTimer = previewCrashTimer,
                        onTriggerCrashTest = { previewCrashTimer = 0.85f }
                    )
                }

                // 2. Clear 2-Card Style Selector
                item(key = "style_selector") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Стиль движения",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SnakeRenderStyle.entries.forEach { style ->
                                StyleOptionCard(
                                    style = style,
                                    skin = selectedSkin,
                                    isSelected = style == selectedStyle,
                                    onClick = { onSelectSkinStyle(style) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Category Filter Tabs
            item(key = "skin_category_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkinCategoryTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.titleRu) },
                            modifier = Modifier.testTag("skin_tab_${tab.id}")
                        )
                    }
                }
            }

            // 3. Starter Vibrant Color Grid (3 per row)
            if (activeTab == SkinCategoryTab.ALL || activeTab == SkinCategoryTab.STARTER) {
                item(key = "colors_header") {
                    Text(
                        text = "Цвета змейки",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(starterRows, key = { row -> "c_${row.first().id}" }) { rowSkins ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSkins.forEach { skin ->
                            ColorTileCard(
                                skin = skin,
                                isSelected = skin == selectedSkin,
                                onClick = { onSelectSkin(skin) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(starterCols - rowSkins.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 4. Boss & Feat Banded Skins (2 per row)
            if (activeTab == SkinCategoryTab.ALL || activeTab == SkinCategoryTab.BOSSES) {
                item(key = "bosses_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Скины боссов и подвигов",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Редкие двухцветные и многоцветные облики из данжей и выживания",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(bossRows, key = { row -> "boss_${row.first().id}" }) { rowSkins ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSkins.forEach { skin ->
                            BiomeSkinCard(
                                skin = skin,
                                unlocked = progress.isSkinUnlocked(skin),
                                isSelected = skin == selectedSkin,
                                onClick = { onSelectSkin(skin) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(featCols - rowSkins.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 5. Biome Skins (2 per row)
            if (activeTab == SkinCategoryTab.ALL || activeTab == SkinCategoryTab.BIOMES) {
                item(key = "biomes_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Скины биомов мира",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Открываются по мере исследования 15 биомов",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(biomeRows, key = { row -> "b_${row.first().id}" }) { rowSkins ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSkins.forEach { skin ->
                            BiomeSkinCard(
                                skin = skin,
                                unlocked = progress.isSkinUnlocked(skin),
                                isSelected = skin == selectedSkin,
                                onClick = { onSelectSkin(skin) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(featCols - rowSkins.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun HeroSnakePreviewCard(
    skin: SnakeSkin,
    style: SnakeRenderStyle,
    animTime: Float,
    crashTimer: Float,
    onTriggerCrashTest: () -> Unit
) {
    val crashProgress = if (crashTimer > 0f) ((0.85f - crashTimer) / 0.85f).coerceIn(0f, 1f) else 0f

    Surface(
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .border(
                width = 2.dp,
                color = skin.headColor.copy(alpha = 0.45f),
                shape = RoundedCornerShape(26.dp)
            )
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onTriggerCrashTest)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Crisp Google Snake checkerboard lawn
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

                // Loop cycle (every 2.4s snake opens mouth, swallows apple, and food bulge glides down body)
                val eatCycle = animTime % 2.4f
                val eatAtCycleStart = animTime - eatCycle
                val mouthOpenAmt = when {
                    crashProgress > 0f -> 0f
                    eatCycle < 0.35f -> (eatCycle / 0.35f).coerceIn(0f, 0.95f)
                    eatCycle < 0.55f -> (1f - (eatCycle - 0.35f) / 0.20f).coerceIn(0f, 0.95f)
                    else -> 0f
                }
                val previewPulses = if (eatCycle >= 0.35f) {
                    listOf(
                        SwallowedFoodPulse(
                            eatenAtTime = eatAtCycleStart + 0.35f,
                            durationSec = 1.65f,
                            foodColor = Color(0xFFE7471D)
                        )
                    )
                } else emptyList()

                // Animated apple ahead (reappears smoothly after being eaten)
                val appleAppear = if (eatCycle in 0.35f..0.75f) 0f else if (eatCycle > 0.75f) {
                    ((eatCycle - 0.75f) / 0.35f).coerceIn(0f, 1f)
                } else 1f
                val applePos = Offset(size.width * 0.83f, size.height * 0.50f)
                val appleR = tile * 0.44f * appleAppear
                if (appleR > 1f) {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.14f),
                        radius = appleR,
                        center = applePos + Offset(tile * 0.04f, tile * 0.08f)
                    )
                    drawCircle(color = Color(0xFFE7471D), radius = appleR, center = applePos)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.30f),
                        radius = appleR * 0.28f,
                        center = applePos - Offset(appleR * 0.32f, appleR * 0.32f)
                    )
                    drawRoundRect(
                        color = Color(0xFF47B53E),
                        topLeft = Offset(applePos.x + appleR * 0.05f, applePos.y - appleR * 1.18f),
                        size = Size(appleR * 0.56f, appleR * 0.34f),
                        cornerRadius = CornerRadius(appleR * 0.18f)
                    )
                }

                val cell = 31.dp.toPx()
                val lunge = if (eatCycle < 0.35f) sin((eatCycle / 0.35f) * PI.toFloat()) * cell * 0.28f else 0f
                val headX = size.width * 0.67f + lunge
                val centerY = size.height * 0.50f

                if (style == SnakeRenderStyle.SMOOTH_GOOGLE) {
                    val spineCount = 14
                    val stepX = cell * 0.42f
                    val pts = List(spineCount) { idx ->
                        val px = headX - idx * stepX
                        val waveAmp = 14.dp.toPx()
                        val turnCurve = sin(animTime * 2.2f - idx * 0.42f) * waveAmp
                        Offset(px, centerY + turnCurve)
                    }
                    val dx = pts[0].x - pts[1].x
                    val dy = pts[0].y - pts[1].y
                    val headAngleDeg = atan2(dy, dx) * 180f / PI.toFloat()

                    drawSmoothPreviewSnake(
                        points = pts,
                        headAngleDeg = headAngleDeg,
                        cell = cell,
                        skin = skin,
                        elapsedTime = animTime,
                        lookTarget = applePos,
                        mouthOpenAmt = mouthOpenAmt,
                        swallowedPulses = previewPulses,
                        crashProgress = crashProgress
                    )
                } else {
                    val segCount = 9
                    var headPos = Offset.Zero
                    for (i in segCount - 1 downTo 0) {
                        val t = i.toFloat() / (segCount - 1).toFloat()
                        var bulge = 0f
                        for (p in previewPulses) {
                            val pt = (animTime - p.eatenAtTime) / p.durationSec
                            if (pt in 0f..1f) {
                                val dist = abs(i - pt * (segCount - 1))
                                if (dist < 1.35f) {
                                    val f = 1f - dist / 1.35f
                                    bulge = maxOf(bulge, 0.26f * f * f)
                                }
                            }
                        }
                        val segSize = cell * (0.94f - t * 0.32f + bulge)
                        val x = headX - i * (cell * 0.86f)
                        val y = centerY + sin(animTime * 2.2f - i * 0.65f) * 10.dp.toPx()
                        if (i == 0) headPos = Offset(x, y)

                        val col = when {
                            skin.isRainbow -> Color.hsv((animTime * 145f + i * 28f) % 360f, 0.72f, 0.96f)
                            i == 0 -> skin.headColor
                            skin.bandColors.isNotEmpty() -> skin.bandColors[i % skin.bandColors.size]
                            else -> Color(
                                red = skin.bodyStartColor.red + (skin.bodyEndColor.red - skin.bodyStartColor.red) * t,
                                green = skin.bodyStartColor.green + (skin.bodyEndColor.green - skin.bodyStartColor.green) * t,
                                blue = skin.bodyStartColor.blue + (skin.bodyEndColor.blue - skin.bodyStartColor.blue) * t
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
                            val e1 = Offset(x + segSize * 0.16f, y - segSize * 0.2f)
                            val e2 = Offset(x + segSize * 0.16f, y + segSize * 0.2f)
                            drawCircle(Color.White, eyeR * 1.25f, e1)
                            drawCircle(Color.White, eyeR * 1.25f, e2)
                            if (crashProgress > 0f) {
                                val xr = eyeR * 0.65f
                                val sw = eyeR * 0.35f
                                drawLine(skin.eyeColor, Offset(e1.x - xr, e1.y - xr), Offset(e1.x + xr, e1.y + xr), sw, StrokeCap.Round)
                                drawLine(skin.eyeColor, Offset(e1.x - xr, e1.y + xr), Offset(e1.x + xr, e1.y - xr), sw, StrokeCap.Round)
                                drawLine(skin.eyeColor, Offset(e2.x - xr, e2.y - xr), Offset(e2.x + xr, e2.y + xr), sw, StrokeCap.Round)
                                drawLine(skin.eyeColor, Offset(e2.x - xr, e2.y + xr), Offset(e2.x + xr, e2.y - xr), sw, StrokeCap.Round)
                            } else {
                                drawCircle(skin.eyeColor, eyeR * 0.8f, e1 + Offset(eyeR * 0.2f, 0f))
                                drawCircle(skin.eyeColor, eyeR * 0.8f, e2 + Offset(eyeR * 0.2f, 0f))
                            }
                        }
                    }
                    if (crashProgress > 0f) {
                        drawSegmentedCrashShockwave(
                            center = headPos,
                            cell = cell,
                            primaryColor = skin.headColor,
                            accentColor = skin.bodyEndColor,
                            progress = crashProgress
                        )
                    }
                }
            }

            // Bottom-left active combo label
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "${if (style == SnakeRenderStyle.SMOOTH_GOOGLE) "Плавная" else "Классика"} · ${skin.titleRu}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            // Top-right interactive crash-animation test button
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.42f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onTriggerCrashTest)
                    .testTag("preview_crash_test_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Показать анимацию столкновения",
                        tint = Color(0xFFFFE066),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Удар",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleOptionCard(
    style: SnakeRenderStyle,
    skin: SnakeSkin,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) skin.headColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.24f),
        animationSpec = tween(180),
        label = "style_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) skin.headColor.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(180),
        label = "style_bg"
    )
    val tag = if (style == SnakeRenderStyle.SMOOTH_GOOGLE) "skin_style_smooth" else "skin_style_segmented"

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bgColor,
        tonalElevation = if (isSelected) 3.dp else 1.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 88.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Выбрано",
                    tint = skin.headColor,
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.TopEnd)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(modifier = Modifier.size(width = 64.dp, height = 28.dp)) {
                    val col = skin.headColor
                    if (style == SnakeRenderStyle.SMOOTH_GOOGLE) {
                        val path = Path().apply {
                            moveTo(6.dp.toPx(), 20.dp.toPx())
                            cubicTo(
                                20.dp.toPx(), 20.dp.toPx(),
                                26.dp.toPx(), 10.dp.toPx(),
                                46.dp.toPx(), 12.dp.toPx()
                            )
                        }
                        val strokeBrush = if (skin.bandColors.size >= 2) {
                            Brush.horizontalGradient(skin.bandColors)
                        } else {
                            Brush.horizontalGradient(listOf(skin.bodyEndColor, col))
                        }
                        drawPath(path, strokeBrush, style = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round))
                        // Forked tongue
                        drawLine(
                            color = Color(0xFFEA4858),
                            start = Offset(51.dp.toPx(), 12.dp.toPx()),
                            end = Offset(59.dp.toPx(), 12.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // Google eyes
                        drawCircle(Color.White, 3.8.dp.toPx(), Offset(45.dp.toPx(), 7.5.dp.toPx()))
                        drawCircle(Color.White, 3.8.dp.toPx(), Offset(45.dp.toPx(), 16.5.dp.toPx()))
                        drawCircle(skin.eyeColor, 1.9.dp.toPx(), Offset(46.2.dp.toPx(), 7.5.dp.toPx()))
                        drawCircle(skin.eyeColor, 1.9.dp.toPx(), Offset(46.2.dp.toPx(), 16.5.dp.toPx()))
                    } else {
                        val r = CornerRadius(4.dp.toPx())
                        val c1 = skin.bandColors.getOrElse(2) { skin.bodyEndColor }
                        val c2 = skin.bandColors.getOrElse(1) { skin.bodyStartColor }
                        drawRoundRect(c1, Offset(4.dp.toPx(), 11.dp.toPx()), Size(10.dp.toPx(), 10.dp.toPx()), r)
                        drawRoundRect(c2, Offset(17.dp.toPx(), 10.dp.toPx()), Size(11.dp.toPx(), 11.dp.toPx()), r)
                        drawRoundRect(col, Offset(31.dp.toPx(), 8.dp.toPx()), Size(13.dp.toPx(), 13.dp.toPx()), r)
                        drawCircle(Color.White, 2.2.dp.toPx(), Offset(40.dp.toPx(), 11.5.dp.toPx()))
                        drawCircle(Color.White, 2.2.dp.toPx(), Offset(40.dp.toPx(), 17.5.dp.toPx()))
                        drawCircle(skin.eyeColor, 1.1.dp.toPx(), Offset(40.8.dp.toPx(), 11.5.dp.toPx()))
                        drawCircle(skin.eyeColor, 1.1.dp.toPx(), Offset(40.8.dp.toPx(), 17.5.dp.toPx()))
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (style == SnakeRenderStyle.SMOOTH_GOOGLE) "Плавная" else "Классика",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (style == SnakeRenderStyle.SMOOTH_GOOGLE) "Гладкая, как на видео" else "Объёмные звенья",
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

@Composable
private fun ColorTileCard(
    skin: SnakeSkin,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val swatchBrush = remember(skin) {
        if (skin.isRainbow) {
            Brush.sweepGradient(
                listOf(
                    Color(0xFFFF5C8A),
                    Color(0xFFFFC145),
                    Color(0xFF68E87B),
                    Color(0xFF47C8FF),
                    Color(0xFFAC6BFF),
                    Color(0xFFFF5C8A)
                )
            )
        } else {
            Brush.linearGradient(listOf(skin.headColor, skin.bodyEndColor))
        }
    }

    val shortTitle = when (skin) {
        SnakeSkin.CLASSIC_BLUE -> "Синий"
        SnakeSkin.MINT -> "Мятный"
        SnakeSkin.CRIMSON_POP -> "Рубин"
        SnakeSkin.SUNNY_ORANGE -> "Оранжевый"
        SnakeSkin.ROYAL_VIOLET -> "Фиолет"
        SnakeSkin.TURQUOISE_SKY -> "Бирюза"
        SnakeSkin.PINK_CANDY -> "Розовый"
        SnakeSkin.GOLD_BRIGHT -> "Золото"
        SnakeSkin.RAINBOW_FLOW -> "Радуга"
        else -> skin.titleRu
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) skin.headColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        tonalElevation = if (isSelected) 3.dp else 1.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) skin.headColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag("skin_card_${skin.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(swatchBrush)
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }
            Text(
                text = shortTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BiomeSkinCard(
    skin: SnakeSkin,
    unlocked: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val capsuleBrush = remember(skin) {
        when {
            skin.isRainbow -> Brush.horizontalGradient(
                listOf(
                    Color(0xFFFF5C8A),
                    Color(0xFFFFC145),
                    Color(0xFF56E39F),
                    Color(0xFF47C8FF),
                    Color(0xFFAC6BFF)
                )
            )
            skin.bandColors.size >= 2 -> Brush.horizontalGradient(skin.bandColors)
            else -> Brush.horizontalGradient(listOf(skin.headColor, skin.bodyStartColor, skin.bodyEndColor))
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) skin.headColor.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surface,
        tonalElevation = if (isSelected) 4.dp else 1.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 96.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) skin.headColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(enabled = unlocked, onClick = onClick)
            .testTag("skin_card_${skin.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .height(16.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(capsuleBrush)
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (!unlocked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Закрыто",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Выбрано",
                        tint = skin.headColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = skin.titleRu,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (unlocked) "Открыто" else skin.unlockHintRu,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unlocked) skin.headColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

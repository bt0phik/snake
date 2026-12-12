package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BiomeType
import com.example.model.GameStatus
import com.example.model.PlayerProgress
import com.example.model.SnakeSkin
import com.example.ui.components.drawSmoothPreviewSnake
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainMenuScreen(
    progress: PlayerProgress,
    currentGameStatus: GameStatus,
    survivalLevel: Int,
    survivalHasSave: Boolean,
    onPlayClick: () -> Unit,
    onResumeClick: () -> Unit,
    onSurvivalClick: () -> Unit,
    onMultiplayerClick: () -> Unit,
    onSkinsClick: () -> Unit,
    onCodexClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSkin = SnakeSkin.fromId(progress.selectedSkinId)
    var showModeModal by remember { mutableStateOf(false) }

    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNs = System.nanoTime()
        while (true) {
            delay(16L)
            val now = System.nanoTime()
            val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNs = now
            animTime += dt
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Full-screen subtle live animated biome + AI snakes backdrop
        LiveMenuWorldCanvas(
            animTime = animTime,
            activeSkin = activeSkin,
            backgroundMode = true,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 540.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Live World Card with Autonomous Snakes & Biome Transitions
            Surface(
                shape = RoundedCornerShape(28.dp),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LiveMenuWorldCanvas(
                        animTime = animTime,
                        activeSkin = activeSkin,
                        backgroundMode = false,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.52f)
                                    )
                                )
                            )
                    )
                    // Corner Settings Button
                    Surface(
                        onClick = onSettingsClick,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.42f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .size(44.dp)
                            .testTag("settings_menu_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Настройки",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "Snake World",
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Биомы, подземелья, боссы и строительство",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            // Minimalist stats bar
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MenuStatItem(
                        label = "РЕКОРД",
                        value = progress.highScore.toString()
                    )
                    MenuStatItem(
                        label = "БИОМЫ",
                        value = "${progress.unlockedBiomes.size}/${BiomeType.entries.size}"
                    )
                    MenuStatItem(
                        label = "ЯБЛОКИ",
                        value = progress.totalApplesCollected.toString()
                    )
                    MenuStatItem(
                        label = "ДЛИНА",
                        value = progress.bestLength.toString()
                    )
                }
            }

            // Primary PLAY button -> Clean Mode Selection Modal
            Button(
                onClick = { showModeModal = true },
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeSkin.headColor,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .testTag("main_play_modal_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ИГРАТЬ",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
            }

            // Quick Survival Resume / Launch card
            Surface(
                onClick = onSurvivalClick,
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF2B6E57),
                tonalElevation = 4.dp,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("survival_mode_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forest,
                            contentDescription = null,
                            tint = Color(0xFFFFE082),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (survivalHasSave) "Выживание • Уровень $survivalLevel" else "Режим Выживания",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Слоты миров, сиды, крафт, база и данжи",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            // Secondary navigation cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MenuActionCard(
                    title = "Облик",
                    subtitle = activeSkin.titleRu,
                    icon = Icons.Rounded.Palette,
                    accent = activeSkin.headColor,
                    onClick = onSkinsClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("skins_menu_button")
                )
                MenuActionCard(
                    title = "Мир",
                    subtitle = "15 биомов и секреты",
                    icon = Icons.Rounded.Explore,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onCodexClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codex_menu_button")
                )
            }

            // Multiplayer direct entry
            FilledTonalButton(
                onClick = onMultiplayerClick,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("multiplayer_menu_button")
            ) {
                Icon(Icons.Rounded.Wifi, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Онлайн и Wi-Fi мультиплеер",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }

    if (showModeModal) {
        Dialog(
            onDismissRequest = { showModeModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 460.dp)
                    .testTag("mode_selection_modal")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Выберите режим",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Куда отправится змейка сегодня?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showModeModal = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                        }
                    }

                    if (currentGameStatus == GameStatus.PAUSED) {
                        Button(
                            onClick = {
                                showModeModal = false
                                onResumeClick()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = activeSkin.headColor),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("resume_run_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Классика: продолжить", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                showModeModal = false
                                onPlayClick()
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("new_game_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Классика: новая игра")
                        }
                    } else {
                        Button(
                            onClick = {
                                showModeModal = false
                                onPlayClick()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = activeSkin.headColor),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("play_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Классический режим", fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            showModeModal = false
                            onSurvivalClick()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("modal_survival_button")
                    ) {
                        Icon(Icons.Rounded.Forest, contentDescription = null, tint = Color(0xFFFFE082))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (survivalHasSave) "Выживание • Уровень $survivalLevel" else "Режим Выживания",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            showModeModal = false
                            onMultiplayerClick()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F3E5A)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("modal_multiplayer_button")
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color(0xFF70F5A0))
                        Spacer(Modifier.width(8.dp))
                        Text("Онлайн и Wi-Fi мультиплеер", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMenuWorldCanvas(
    animTime: Float,
    activeSkin: SnakeSkin,
    backgroundMode: Boolean,
    modifier: Modifier = Modifier
) {
    val menuBiomes = remember {
        listOf(
            BiomeType.GREEN_PLAINS,
            BiomeType.CHERRY_BLOSSOM,
            BiomeType.CRYSTAL_CAVES,
            BiomeType.AUTUMN_FOREST,
            BiomeType.CORAL_REEF
        )
    }

    Canvas(modifier = modifier) {
        val biomeCycle = (animTime * 0.14f) % menuBiomes.size
        val idxA = biomeCycle.toInt() % menuBiomes.size
        val idxB = (idxA + 1) % menuBiomes.size
        val blend = biomeCycle - biomeCycle.toInt()
        val bA = menuBiomes[idxA]
        val bB = menuBiomes[idxB]
        val light = lerp(bA.lightTile, bB.lightTile, blend)
        val dark = lerp(bA.darkTile, bB.darkTile, blend)

        val tile = if (backgroundMode) 36.dp.toPx() else 26.dp.toPx()
        val scrollX = (animTime * 18f) % (tile * 2f)
        val cols = ceil(size.width / tile).toInt() + 3
        val rows = ceil(size.height / tile).toInt() + 2
        for (r in 0..rows) {
            for (c in -2..cols) {
                drawRect(
                    color = if (((r + c) and 1) == 0) light else dark,
                    topLeft = Offset(c * tile + scrollX, r * tile),
                    size = Size(tile + 0.5f, tile + 0.5f)
                )
            }
        }

        if (!backgroundMode) {
            val cell = 24.dp.toPx()
            val appleCenter = Offset(
                size.width * (0.76f + 0.06f * sin(animTime * 0.9f)),
                size.height * (0.34f + 0.08f * cos(animTime * 1.1f))
            )
            drawCircle(Color.Black.copy(alpha = 0.14f), 9.dp.toPx(), appleCenter + Offset(1.5f, 3f))
            drawCircle(Color(0xFFE7471D), 8.5.dp.toPx(), appleCenter)
            drawCircle(Color.White.copy(alpha = 0.35f), 2.5.dp.toPx(), appleCenter - Offset(2.5f, 2.5f))

            // Primary autonomous hero snake gliding smoothly
            val heroPts = List(14) { i ->
                val t = animTime - i * 0.065f
                val px = size.width * (0.50f + 0.28f * sin(t * 0.72f))
                val py = size.height * (0.42f + 0.22f * cos(t * 1.18f))
                Offset(px, py)
            }
            val heroAngle = atan2(heroPts[0].y - heroPts[1].y, heroPts[0].x - heroPts[1].x) * 180f / PI.toFloat()
            drawSmoothPreviewSnake(
                points = heroPts,
                headAngleDeg = heroAngle,
                cell = cell,
                skin = activeSkin,
                elapsedTime = animTime,
                lookTarget = appleCenter,
                mouthOpenAmt = ((sin(animTime * 3.1f) + 1f) * 0.22f).coerceIn(0f, 0.5f),
                swallowedPulses = emptyList(),
                crashProgress = 0f
            )

            // Secondary companion AI snake gliding gently in background corner
            val rivalSkin = if (activeSkin == SnakeSkin.CRYSTAL_WYRM) SnakeSkin.GOLDEN_NECTAR else SnakeSkin.CRYSTAL_WYRM
            val rivalPts = List(11) { i ->
                val t = animTime * 0.85f + 2.4f - i * 0.07f
                val px = size.width * (0.28f + 0.22f * cos(t * 0.68f))
                val py = size.height * (0.28f + 0.16f * sin(t * 1.05f))
                Offset(px, py)
            }
            val rivalAngle = atan2(rivalPts[0].y - rivalPts[1].y, rivalPts[0].x - rivalPts[1].x) * 180f / PI.toFloat()
            drawSmoothPreviewSnake(
                points = rivalPts,
                headAngleDeg = rivalAngle,
                cell = cell * 0.82f,
                skin = rivalSkin,
                elapsedTime = animTime,
                lookTarget = appleCenter,
                mouthOpenAmt = 0f,
                swallowedPulses = emptyList(),
                crashProgress = 0f
            )
        }
    }
}

@Composable
private fun MenuStatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MenuActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        tonalElevation = 2.dp,
        modifier = modifier.heightIn(min = 104.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

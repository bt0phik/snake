package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.GameRenderState
import com.example.model.AudioSettings
import com.example.model.BiomeType
import com.example.model.DecorType
import com.example.model.Direction
import com.example.model.GameStatus
import com.example.model.GridPos
import com.example.model.ObstacleType
import com.example.model.PlayerProgress
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.model.packPos
import com.example.ui.components.AnimatedPopDialogCard
import com.example.ui.components.animatedEntrance
import com.example.ui.components.drawClassicApple
import com.example.ui.components.drawClassicObstacle
import com.example.ui.components.drawClassicSegmentedSnake
import com.example.ui.components.drawClassicTileDecor
import com.example.ui.components.drawSmoothGridSnake
import com.example.ui.components.subtleBreath
import com.example.world.WorldRepository
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class MenuAiSnake(
    val segments: MutableList<GridPos>,
    var prevSegments: MutableList<GridPos>,
    var dir: Direction,
    var moveProgress: Float,
    val cellsPerSec: Float,
    val skin: SnakeSkin,
    val style: SnakeRenderStyle,
    var preferredAxisBias: Direction,
    var turnCooldownSteps: Int,
    var pendingGrowth: Int,
    var ageSec: Float,
    var stepsCount: Int,
    var isCrashing: Boolean = false,
    var crashElapsedSec: Float = 0f
)

private val MENU_SINGLE_COLOR_SKINS: List<SnakeSkin> = SnakeSkin.entries.filter {
    !it.isRainbow && it.bandColors.isEmpty()
}

private class MenuWorldSimulation {
    val worldRepo = WorldRepository(seed = 84217L, smallBiomes = true)
    val rng = Random(918273L)
    val snakes = ArrayList<MenuAiSnake>(10)
    var camX = 0f
    var camY = 0f
    var elapsedTime = 0f
    private var lastAppleMaintainX = Int.MIN_VALUE

    init {
        worldRepo.ensureChunksAround(0, 0, 2)
        worldRepo.maintainApplesAround(GridPos(0, 0), emptySet(), rng, targetCount = 26)
    }

    fun step(
        dt: Float,
        maxSnakes: Int,
        visMinGx: Int,
        visMaxGx: Int,
        visMinGy: Int,
        visMaxGy: Int
    ) {
        elapsedTime += dt
        camX += dt * 1.45f
        camY = 2.5f * sin(elapsedTime * 0.14f)

        val centerGx = camX.toInt()
        val centerGy = camY.toInt()
        worldRepo.ensureChunksAround(centerGx, centerGy, 2, elapsedTime)

        if (abs(centerGx - lastAppleMaintainX) >= 4) {
            lastAppleMaintainX = centerGx
            val occupied = HashSet<Long>(64)
            for (s in snakes) {
                for (seg in s.segments) occupied.add(packPos(seg.x, seg.y))
            }
            worldRepo.maintainApplesAround(GridPos(centerGx, centerGy), occupied, rng, targetCount = 30, elapsedTimeSec = elapsedTime)
        }

        // Respect maxSnakes limit immediately if lowered in settings
        while (snakes.size > maxSnakes) {
            snakes.removeAt(snakes.lastIndex)
        }

        // Spawn snakes smoothly off-screen if under target count
        if (snakes.size < maxSnakes && rng.nextFloat() < dt * 2.2f + (if (snakes.isEmpty()) 1f else 0f)) {
            spawnOffscreenSnake(visMinGx, visMaxGx, visMinGy, visMaxGy)
        }

        // Tick each autonomous human-like AI snake
        val applesSnapshot = worldRepo.getApplesSnapshot()
        for (i in snakes.lastIndex downTo 0) {
            val s = snakes[i]
            if (s.isCrashing) {
                s.crashElapsedSec += dt
                if (s.crashElapsedSec >= 0.85f) {
                    snakes.removeAt(i)
                }
                continue
            }

            s.ageSec += dt
            s.moveProgress += s.cellsPerSec * dt
            while (s.moveProgress >= 1f) {
                s.moveProgress -= 1f
                val crashed = stepSingleAiSnake(s, applesSnapshot.map { it.pos }, visMinGx, visMaxGx, visMinGy, visMaxGy)
                if (crashed) break
            }

            // Remove once it has exited off-screen cleanly
            if (!s.isCrashing) {
                val minScreenMargin = 4
                val allOut = s.segments.all { seg ->
                    seg.x < visMinGx - minScreenMargin ||
                        seg.x > visMaxGx + minScreenMargin ||
                        seg.y < visMinGy - minScreenMargin ||
                        seg.y > visMaxGy + minScreenMargin
                }
                if ((allOut && s.ageSec > 2.5f) || s.ageSec > 32f) {
                    snakes.removeAt(i)
                }
            }
        }
    }

    private fun spawnOffscreenSnake(minGx: Int, maxGx: Int, minGy: Int, maxGy: Int) {
        val edge = rng.nextInt(4)
        val length = 6 + rng.nextInt(8)
        val startPos: GridPos
        val dir: Direction
        when (edge) {
            0 -> { // From left off-screen moving right
                dir = Direction.RIGHT
                startPos = GridPos(minGx - 2, rng.nextInt(minGy + 2, (maxGy - 1).coerceAtLeast(minGy + 3)))
            }
            1 -> { // From right off-screen moving left
                dir = Direction.LEFT
                startPos = GridPos(maxGx + 3, rng.nextInt(minGy + 2, (maxGy - 1).coerceAtLeast(minGy + 3)))
            }
            2 -> { // From top off-screen moving down
                dir = Direction.DOWN
                startPos = GridPos(rng.nextInt(minGx + 2, (maxGx - 1).coerceAtLeast(minGx + 3)), minGy - 2)
            }
            else -> { // From bottom off-screen moving up
                dir = Direction.UP
                startPos = GridPos(rng.nextInt(minGx + 2, (maxGx - 1).coerceAtLeast(minGx + 3)), maxGy + 2)
            }
        }

        val segs = ArrayList<GridPos>(length)
        var cur = startPos
        for (k in 0 until length) {
            if (worldRepo.isObstacleAt(cur.x, cur.y)) return
            if (snakes.any { existing -> cur in existing.segments }) return
            segs.add(cur)
            cur = GridPos(cur.x - dir.dx, cur.y - dir.dy)
        }
        val skinPool = MENU_SINGLE_COLOR_SKINS.ifEmpty { SnakeSkin.entries }
        val skin = skinPool[rng.nextInt(skinPool.size)]
        val style = if (rng.nextBoolean()) SnakeRenderStyle.SMOOTH_GOOGLE else SnakeRenderStyle.SEGMENTED
        snakes.add(
            MenuAiSnake(
                segments = segs,
                prevSegments = segs.toMutableList(),
                dir = dir,
                moveProgress = rng.nextFloat(),
                cellsPerSec = 5.2f + rng.nextFloat() * 2.2f,
                skin = skin,
                style = style,
                preferredAxisBias = dir,
                turnCooldownSteps = 2 + rng.nextInt(4),
                pendingGrowth = 0,
                ageSec = 0f,
                stepsCount = 0
            )
        )
    }

    private fun stepSingleAiSnake(
        snake: MenuAiSnake,
        applePositions: List<GridPos>,
        minGx: Int,
        maxGx: Int,
        minGy: Int,
        maxGy: Int
    ): Boolean {
        snake.stepsCount++
        if (snake.turnCooldownSteps > 0) snake.turnCooldownSteps--

        val head = snake.segments.first()
        val bodySet = HashSet<Long>(snake.segments.size)
        val bodyCheckEnd = if (snake.pendingGrowth > 0) snake.segments.size else snake.segments.size - 1
        for (idx in 0 until bodyCheckEnd) {
            val seg = snake.segments[idx]
            bodySet.add(packPos(seg.x, seg.y))
        }

        val candidates = Direction.entries.filter { cand ->
            !cand.isOpposite(snake.dir) && run {
                val n = head.move(cand)
                packPos(n.x, n.y) !in bodySet && !worldRepo.isObstacleAt(n.x, n.y)
            }
        }

        val chosenDir = if (candidates.isEmpty()) {
            snake.dir
        } else {
            val isExitingPhase = snake.ageSec > 13.5f
            val straightValid = snake.dir in candidates

            if (isExitingPhase) {
                // Steer smoothly toward exit side
                candidates.maxByOrNull { d ->
                    val np = head.move(d)
                    val scoreForward = if (d == snake.preferredAxisBias) 1.5f else 0f
                    val outBias = if (np.x < minGx || np.x > maxGx || np.y < minGy || np.y > maxGy) 4f else 0f
                    scoreForward + outBias + abs(np.x - camX) * 0.08f
                } ?: snake.dir
            } else {
                // Human-like navigation: look for nearest on-screen apple, make occasional crisp turns
                val nearestApple = if (head.x in minGx..maxGx && head.y in minGy..maxGy) {
                    applePositions.minByOrNull { abs(it.x - head.x) + abs(it.y - head.y) }
                } else null

                if (!straightValid) {
                    candidates[rng.nextInt(candidates.size)]
                } else if (nearestApple != null && abs(nearestApple.x - head.x) + abs(nearestApple.y - head.y) <= 8) {
                    candidates.minByOrNull { d ->
                        val np = head.move(d)
                        abs(nearestApple.x - np.x) + abs(nearestApple.y - np.y) + if (d == snake.dir) 0 else 1
                    } ?: snake.dir
                } else if (snake.turnCooldownSteps <= 0 && rng.nextFloat() < 0.24f) {
                    val turns = candidates.filter { it != snake.dir }
                    if (turns.isNotEmpty()) {
                        snake.turnCooldownSteps = 3 + rng.nextInt(5)
                        turns[rng.nextInt(turns.size)]
                    } else snake.dir
                } else {
                    snake.dir
                }
            }
        }

        snake.dir = chosenDir
        val nextHead = head.move(chosenDir)

        var collidedOther: MenuAiSnake? = null
        for (other in snakes) {
            if (other === snake || other.isCrashing) continue
            if (other.segments.any { seg -> seg == nextHead }) {
                collidedOther = other
                break
            }
        }

        val hitSelf = packPos(nextHead.x, nextHead.y) in bodySet
        val hitObstacle = worldRepo.isObstacleAt(nextHead.x, nextHead.y)
        if (collidedOther != null || hitSelf || hitObstacle) {
            snake.isCrashing = true
            snake.crashElapsedSec = 0f
            snake.moveProgress = 1f
            snake.prevSegments = snake.segments.toMutableList()
            if (collidedOther != null && collidedOther.segments.firstOrNull() == nextHead) {
                collidedOther.isCrashing = true
                collidedOther.crashElapsedSec = 0f
                collidedOther.moveProgress = 1f
                collidedOther.prevSegments = collidedOther.segments.toMutableList()
            }
            return true
        }

        snake.prevSegments = snake.segments.toMutableList()
        snake.segments.add(0, nextHead)
        if (snake.pendingGrowth > 0) {
            snake.pendingGrowth--
            snake.prevSegments.add(snake.prevSegments.last())
        } else {
            snake.segments.removeAt(snake.segments.lastIndex)
        }

        val eaten = worldRepo.consumeAppleAt(nextHead)
        if (eaten != null) {
            snake.pendingGrowth = (snake.pendingGrowth + 1).coerceAtMost(3)
        }
        return false
    }
}

@Composable
fun MainMenuScreen(
    progress: PlayerProgress,
    currentGameStatus: GameStatus,
    survivalLevel: Int,
    survivalHasSave: Boolean,
    audioSettings: AudioSettings = AudioSettings(),
    onToggleClassicNoWalls: (Boolean) -> Unit = {},
    onPlayClick: () -> Unit,
    onResumeClick: () -> Unit,
    onSurvivalClick: () -> Unit,
    onLeaderboardClick: () -> Unit = {},
    onSkinsClick: () -> Unit,
    onCodexClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSkin = SnakeSkin.fromId(progress.selectedSkinId)
    var showModeModal by remember { mutableStateOf(false) }

    val sim = remember { MenuWorldSimulation() }
    var frameTick by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(audioSettings.menuSnakeCount) {
        var lastNs = System.nanoTime()
        while (true) {
            delay(16L)
            val now = System.nanoTime()
            val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNs = now
            // Compute approximate visible grid span around camera for spawn/despawn logic
            val spanX = 12
            val spanY = 12
            val cx = sim.camX.toInt()
            val cy = sim.camY.toInt()
            sim.step(
                dt = dt,
                maxSnakes = audioSettings.menuSnakeCount.coerceIn(0, 10),
                visMinGx = cx - spanX,
                visMaxGx = cx + spanX,
                visMinGy = cy - spanY,
                visMaxGy = cy + spanY
            )
            frameTick = sim.elapsedTime
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Full-screen live scrolling Classic world with small biomes and autonomous AI snakes
        LiveMenuWorldCanvas(
            sim = sim,
            animTime = frameTick,
            modifier = Modifier.fillMaxSize()
        )

        // Floating UI layer cleanly positioned inside safe insets (no opaque background veil)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 580.dp

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuFloatingHeaderCard(onSettingsClick = onSettingsClick)
                        MenuStatsGlassBar(progress = progress)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MenuActionButtonsColumn(
                            activeSkin = activeSkin,
                            survivalHasSave = survivalHasSave,
                            survivalLevel = survivalLevel,
                            onPlayModalClick = { showModeModal = true },
                            onSurvivalClick = onSurvivalClick,
                            onLeaderboardClick = onLeaderboardClick,
                            onSkinsClick = onSkinsClick,
                            onCodexClick = onCodexClick
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 18.dp)
                        .widthIn(max = 520.dp)
                        .align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        MenuFloatingHeaderCard(onSettingsClick = onSettingsClick)
                        MenuStatsGlassBar(progress = progress)
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    MenuActionButtonsColumn(
                        activeSkin = activeSkin,
                        survivalHasSave = survivalHasSave,
                        survivalLevel = survivalLevel,
                        onPlayModalClick = { showModeModal = true },
                        onSurvivalClick = onSurvivalClick,
                        onLeaderboardClick = onLeaderboardClick,
                        onSkinsClick = onSkinsClick,
                        onCodexClick = onCodexClick
                    )
                }
            }
        }
    }

    if (showModeModal) {
        Dialog(
            onDismissRequest = { showModeModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AnimatedPopDialogCard(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 460.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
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
                        Column(modifier = Modifier.weight(1f)) {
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

                    // Classic No-Walls mode quick toggle
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Режим без стен",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Без препятствий на карте классики",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = audioSettings.classicNoWalls,
                                onCheckedChange = onToggleClassicNoWalls,
                                modifier = Modifier.testTag("modal_no_walls_switch")
                            )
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
                }
            }
            }
        }
    }
}

@Composable
private fun MenuFloatingHeaderCard(
    onSettingsClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xDC121A17),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier
            .fillMaxWidth()
            .animatedEntrance(index = 0, slideOffsetDp = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Snake World",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
                Text(
                    text = "Биомы, подземелья, боссы и строительство",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onSettingsClick,
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_menu_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Настройки",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuStatsGlassBar(progress: PlayerProgress) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .animatedEntrance(index = 1, slideOffsetDp = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            MenuStatItem(label = "РЕКОРД", value = progress.highScore.toString())
            MenuStatItem(label = "БИОМЫ", value = "${progress.unlockedBiomes.size}/${BiomeType.entries.size}")
            MenuStatItem(label = "ЯБЛОКИ", value = progress.totalApplesCollected.toString())
            MenuStatItem(label = "ДЛИНА", value = progress.bestLength.toString())
        }
    }
}

@Composable
private fun MenuActionButtonsColumn(
    activeSkin: SnakeSkin,
    survivalHasSave: Boolean,
    survivalLevel: Int,
    onPlayModalClick: () -> Unit,
    onSurvivalClick: () -> Unit,
    onLeaderboardClick: () -> Unit,
    onSkinsClick: () -> Unit,
    onCodexClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onPlayModalClick,
            shape = RoundedCornerShape(22.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = activeSkin.headColor,
                contentColor = Color.White
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .animatedEntrance(index = 2, slideOffsetDp = 16.dp)
                .subtleBreath(minScale = 0.992f, maxScale = 1.014f, durationMs = 2400)
                .testTag("main_play_modal_button")
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(30.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ИГРАТЬ",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
        }

        Surface(
            onClick = onSurvivalClick,
            shape = RoundedCornerShape(22.dp),
            color = Color(0xF0245E4A),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier
                .fillMaxWidth()
                .animatedEntrance(index = 3, slideOffsetDp = 16.dp)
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .animatedEntrance(index = 4, slideOffsetDp = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                title = "Лидеры",
                subtitle = "Рейтинг и облако",
                icon = Icons.Rounded.EmojiEvents,
                accent = Color(0xFFE5A93B),
                onClick = onLeaderboardClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("leaderboard_menu_button")
            )
            MenuActionCard(
                title = "Мир",
                subtitle = "15 биомов",
                icon = Icons.Rounded.Explore,
                accent = MaterialTheme.colorScheme.primary,
                onClick = onCodexClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("codex_menu_button")
            )
        }
    }
}

@Composable
private fun LiveMenuWorldCanvas(
    sim: MenuWorldSimulation,
    animTime: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = animTime
        val cellSize = (min(size.width, size.height) / 14.5f).coerceAtLeast(18f)
        val halfW = size.width * 0.5f
        val halfH = size.height * 0.5f
        val camX = sim.camX
        val camY = sim.camY

        val minGx = floor(camX - halfW / cellSize).toInt() - 1
        val maxGx = ceil(camX + halfW / cellSize).toInt() + 1
        val minGy = floor(camY - halfH / cellSize).toInt() - 1
        val maxGy = ceil(camY + halfH / cellSize).toInt() + 1

        // 1. Classic checkerboard tiles + decor across small biomes
        for (gy in minGy..maxGy) {
            val screenY = halfH + (gy - camY) * cellSize - cellSize * 0.5f
            for (gx in minGx..maxGx) {
                val screenX = halfW + (gx - camX) * cellSize - cellSize * 0.5f
                val tile = sim.worldRepo.getTile(gx, gy)
                drawRect(
                    color = Color(tile.tileArgb()),
                    topLeft = Offset(screenX, screenY),
                    size = Size(cellSize + 0.8f, cellSize + 0.8f)
                )
                if (tile.decor != DecorType.NONE) {
                    drawClassicTileDecor(tile, screenX, screenY, cellSize, animTime)
                }
            }
        }

        // 2. Classic obstacles
        for (gy in minGy..maxGy) {
            val cy = halfH + (gy - camY) * cellSize
            for (gx in minGx..maxGx) {
                val tile = sim.worldRepo.getTile(gx, gy)
                if (tile.obstacle != ObstacleType.NONE) {
                    val cx = halfW + (gx - camX) * cellSize
                    drawClassicObstacle(tile.obstacle, cx, cy, cellSize, animTime, tile.decorVariant)
                }
            }
        }

        // 3. Classic apples
        val apples = sim.worldRepo.getApplesSnapshot()
        for (apple in apples) {
            if (apple.pos.x in minGx..maxGx && apple.pos.y in minGy..maxGy) {
                val ax = halfW + (apple.pos.x - camX) * cellSize
                val ay = halfH + (apple.pos.y - camY) * cellSize
                drawClassicApple(apple, ax, ay, cellSize, animTime)
            }
        }

        // 4. Autonomous single-color AI snakes crawling across biomes (with crash animations on collision)
        val orderedSnakes = sim.snakes.sortedBy { it.isCrashing }
        for (s in orderedSnakes) {
            val renderState = GameRenderState(
                status = if (s.isCrashing) GameStatus.CRASHING else GameStatus.PLAYING,
                snakeSegments = s.segments,
                prevSnakeSegments = s.prevSegments,
                direction = s.dir,
                moveProgress = if (s.isCrashing) 1f else s.moveProgress,
                cameraX = camX,
                cameraY = camY,
                elapsedTime = animTime,
                apples = apples,
                crashElapsedSec = s.crashElapsedSec
            )
            if (s.style == SnakeRenderStyle.SMOOTH_GOOGLE) {
                drawSmoothGridSnake(
                    state = renderState,
                    skin = s.skin,
                    halfW = halfW,
                    halfH = halfH,
                    cell = cellSize
                )
            } else {
                drawClassicSegmentedSnake(
                    state = renderState,
                    skin = s.skin,
                    halfW = halfW,
                    halfH = halfH,
                    cell = cellSize
                )
            }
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
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier.heightIn(min = 96.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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

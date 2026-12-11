package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LocalProgressRepository
import com.example.data.SnakeDatabase
import com.example.game.SnakeGameViewModel
import com.example.model.Direction
import com.example.model.GameStatus
import com.example.model.ScreenRoute
import com.example.model.SnakeSkin
import com.example.survival.SurvivalViewModel
import com.example.survival.data.SurvivalRepository
import com.example.survival.model.ItemCategory
import com.example.survival.model.SurvivalPanel
import com.example.ui.components.HudOverlay
import com.example.ui.components.WorldCanvas
import com.example.ui.screens.CodexScreen
import com.example.ui.screens.GameOverOverlay
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.PauseOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkinsScreen
import com.example.ui.survival.SurvivalCanvas
import com.example.ui.survival.SurvivalHud
import com.example.ui.survival.SurvivalMenuOverlayHost
import com.example.ui.theme.SnakeWorldTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SnakeWorldTheme {
                val viewModel: SnakeGameViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val db = SnakeDatabase.getInstance(app)
                            val repository = LocalProgressRepository(db.progressDao())
                            SnakeGameViewModel(progressRepo = repository)
                        }
                    }
                )
                val survivalViewModel: SurvivalViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val db = SnakeDatabase.getInstance(app)
                            SurvivalViewModel(survivalRepo = SurvivalRepository(db.survivalDao()))
                        }
                    }
                )
                SnakeWorldApp(
                    viewModel = viewModel,
                    survivalViewModel = survivalViewModel
                )
            }
        }
    }
}

@Composable
fun SnakeWorldApp(
    viewModel: SnakeGameViewModel,
    survivalViewModel: SurvivalViewModel
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val renderState by viewModel.renderState.collectAsStateWithLifecycle()
    val progress by viewModel.playerProgress.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()

    val survivalState by survivalViewModel.renderState.collectAsStateWithLifecycle()
    val survivalParticles by survivalViewModel.particles.collectAsStateWithLifecycle()
    val survivalHasSave by survivalViewModel.hasSave.collectAsStateWithLifecycle()
    val survivalLevel by survivalViewModel.savedLevel.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentScreen) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onAppForegroundChanged(false)
                    if (currentScreen == ScreenRoute.SURVIVAL && survivalState.isActive && !survivalState.isPaused) {
                        survivalViewModel.setPaused(true)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Crossfade(
        targetState = currentScreen,
        label = "screen_crossfade",
        modifier = Modifier.fillMaxSize()
    ) { screen ->
        when (screen) {
            ScreenRoute.MAIN_MENU -> {
                MainMenuScreen(
                    progress = progress,
                    currentGameStatus = renderState.status,
                    survivalLevel = survivalLevel,
                    survivalHasSave = survivalHasSave,
                    onPlayClick = { viewModel.startNewGame() },
                    onResumeClick = {
                        viewModel.navigateTo(ScreenRoute.GAME)
                        viewModel.resumeGame()
                    },
                    onSurvivalClick = {
                        survivalViewModel.startOrContinueSurvival(forceNewWorld = false)
                        viewModel.navigateTo(ScreenRoute.SURVIVAL)
                    },
                    onSkinsClick = { viewModel.navigateTo(ScreenRoute.SKINS) },
                    onCodexClick = { viewModel.navigateTo(ScreenRoute.CODEX) },
                    onSettingsClick = { viewModel.navigateTo(ScreenRoute.SETTINGS) }
                )
            }

            ScreenRoute.GAME -> {
                val activeSkin = SnakeSkin.fromId(progress.selectedSkinId)
                val focusRequester = remember { FocusRequester() }

                LaunchedEffect(Unit) {
                    runCatching { focusRequester.requestFocus() }
                }

                BackHandler {
                    when (renderState.status) {
                        GameStatus.PLAYING -> viewModel.pauseGame()
                        GameStatus.PAUSED -> viewModel.resumeGame()
                        else -> viewModel.navigateTo(ScreenRoute.MAIN_MENU)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown) {
                                when (keyEvent.key) {
                                    Key.DirectionUp, Key.W -> {
                                        viewModel.queueDirection(Direction.UP)
                                        true
                                    }
                                    Key.DirectionDown, Key.S -> {
                                        viewModel.queueDirection(Direction.DOWN)
                                        true
                                    }
                                    Key.DirectionLeft, Key.A -> {
                                        viewModel.queueDirection(Direction.LEFT)
                                        true
                                    }
                                    Key.DirectionRight, Key.D -> {
                                        viewModel.queueDirection(Direction.RIGHT)
                                        true
                                    }
                                    Key.Escape, Key.Spacebar -> {
                                        if (renderState.status == GameStatus.PLAYING) {
                                            viewModel.pauseGame()
                                        } else if (renderState.status == GameStatus.PAUSED) {
                                            viewModel.resumeGame()
                                        }
                                        true
                                    }
                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                ) {
                    WorldCanvas(
                        renderState = renderState,
                        skin = activeSkin,
                        getTile = viewModel::getTileForRender,
                        getVisibleSecrets = viewModel::getVisibleSecretsForRender,
                        onDirectionSwipe = viewModel::queueDirection
                    )

                    HudOverlay(
                        renderState = renderState,
                        showTouchDpad = audioSettings.showTouchDpad,
                        onPauseClick = { viewModel.pauseGame() },
                        onDirectionClick = viewModel::queueDirection
                    )

                    if (renderState.status == GameStatus.PAUSED) {
                        PauseOverlay(
                            score = renderState.score,
                            currentBiome = renderState.currentBiome,
                            audioSettings = audioSettings,
                            onToggleMusic = { enabled ->
                                viewModel.updateAudioSettings { it.copy(musicEnabled = enabled) }
                            },
                            onToggleSfx = { enabled ->
                                viewModel.updateAudioSettings { it.copy(sfxEnabled = enabled) }
                            },
                            onToggleDpad = { enabled ->
                                viewModel.updateAudioSettings { it.copy(showTouchDpad = enabled) }
                            },
                            onResumeClick = { viewModel.resumeGame() },
                            onRestartClick = { viewModel.startNewGame() },
                            onMenuClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                        )
                    } else if (renderState.status == GameStatus.GAME_OVER) {
                        GameOverOverlay(
                            summary = renderState.runSummary,
                            highScore = progress.highScore,
                            onRestartClick = { viewModel.startNewGame() },
                            onMenuClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                        )
                    }
                }
            }

            ScreenRoute.SURVIVAL -> {
                val activeSkin = SnakeSkin.fromId(progress.selectedSkinId)
                val focusRequester = remember { FocusRequester() }
                var initialInventoryCat by remember { mutableStateOf<ItemCategory?>(null) }
                var showMapModal by remember { mutableStateOf(false) }
                val heldKeys = remember { mutableSetOf<Key>() }

                fun syncKeyboardJoystick() {
                    var dx = 0f
                    var dy = 0f
                    if (Key.DirectionLeft in heldKeys || Key.A in heldKeys) dx -= 1f
                    if (Key.DirectionRight in heldKeys || Key.D in heldKeys) dx += 1f
                    if (Key.DirectionUp in heldKeys || Key.W in heldKeys) dy -= 1f
                    if (Key.DirectionDown in heldKeys || Key.S in heldKeys) dy += 1f
                    val len = kotlin.math.hypot(dx, dy)
                    if (len > 1f) {
                        dx /= len
                        dy /= len
                    }
                    survivalViewModel.onJoystickInput(dx, dy)
                }

                LaunchedEffect(Unit) {
                    runCatching { focusRequester.requestFocus() }
                }

                BackHandler {
                    when {
                        survivalState.chestReveal != null -> survivalViewModel.dismissChestReveal()
                        showMapModal -> showMapModal = false
                        survivalState.openPanel != SurvivalPanel.NONE -> survivalViewModel.openPanel(SurvivalPanel.NONE)
                        survivalState.buildModeItem != null -> survivalViewModel.exitBuildMode()
                        survivalState.isPaused -> survivalViewModel.setPaused(false)
                        else -> survivalViewModel.setPaused(true)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            val k = keyEvent.key
                            val isMoveKey = k == Key.DirectionUp || k == Key.W ||
                                k == Key.DirectionDown || k == Key.S ||
                                k == Key.DirectionLeft || k == Key.A ||
                                k == Key.DirectionRight || k == Key.D
                            if (isMoveKey) {
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    if (heldKeys.add(k)) syncKeyboardJoystick()
                                } else if (keyEvent.type == KeyEventType.KeyUp) {
                                    if (heldKeys.remove(k)) syncKeyboardJoystick()
                                }
                                return@onPreviewKeyEvent true
                            }
                            if (keyEvent.type == KeyEventType.KeyDown) {
                                when (k) {
                                    Key.E, Key.Spacebar -> {
                                        survivalViewModel.performContextAction()
                                        true
                                    }
                                    Key.Escape -> {
                                        survivalViewModel.setPaused(!survivalState.isPaused)
                                        true
                                    }
                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                ) {
                    SurvivalCanvas(
                        renderState = survivalState,
                        particles = survivalParticles,
                        skin = activeSkin,
                        getSurfaceTileArgb = survivalViewModel::getSurfaceTileArgb
                    )

                    SurvivalHud(
                        state = survivalState,
                        onToggleHideHud = survivalViewModel::toggleHideHud,
                        onPauseClick = { survivalViewModel.setPaused(true) },
                        onJoystickChange = survivalViewModel::onJoystickInput,
                        onContextAction = survivalViewModel::performContextAction,
                        onOpenPanel = { panel ->
                            initialInventoryCat = null
                            survivalViewModel.openPanel(panel)
                        },
                        onOpenBuildTab = {
                            if (survivalState.buildModeItem != null) {
                                survivalViewModel.exitBuildMode()
                            } else {
                                initialInventoryCat = ItemCategory.DECOR
                                survivalViewModel.openPanel(SurvivalPanel.INVENTORY)
                            }
                        },
                        onOpenMapModal = { showMapModal = true },
                        onRotateBuild = survivalViewModel::rotateBuild,
                        onPlaceBuild = survivalViewModel::placeBuilding,
                        onDismantleBuild = survivalViewModel::dismantleStructureInFront,
                        onExitBuild = survivalViewModel::exitBuildMode
                    )

                    SurvivalMenuOverlayHost(
                        state = survivalState,
                        initialInventoryCategory = initialInventoryCat,
                        showMapDialog = showMapModal,
                        onDismissMapDialog = { showMapModal = false },
                        onDismissChestReveal = survivalViewModel::dismissChestReveal,
                        onClosePanel = { survivalViewModel.openPanel(SurvivalPanel.NONE) },
                        onResumeFromPause = { survivalViewModel.setPaused(false) },
                        onNewSurvivalWorld = { survivalViewModel.startOrContinueSurvival(forceNewWorld = true) },
                        onExitSurvivalToMenu = {
                            survivalViewModel.pauseAndExit()
                            viewModel.navigateTo(ScreenRoute.MAIN_MENU)
                        },
                        onUseSlot = survivalViewModel::useOrEquipSlot,
                        onDropSlot = survivalViewModel::dropSlot,
                        onSwapSlots = survivalViewModel::swapSlots,
                        onSortInventory = survivalViewModel::sortInventory,
                        onTransferToStorage = survivalViewModel::transferToStorage,
                        onWithdrawFromStorage = survivalViewModel::withdrawFromStorage,
                        onCraftRecipe = survivalViewModel::craftRecipe,
                        onUpgradeSkill = survivalViewModel::upgradeSkill,
                        onExecuteTrade = survivalViewModel::executeTrade
                    )
                }
            }

            ScreenRoute.SKINS -> {
                SkinsScreen(
                    progress = progress,
                    onSelectSkin = viewModel::selectSkin,
                    onBackClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                )
            }

            ScreenRoute.CODEX -> {
                CodexScreen(
                    progress = progress,
                    onBackClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                )
            }

            ScreenRoute.SETTINGS -> {
                SettingsScreen(
                    settings = audioSettings,
                    onUpdateSettings = viewModel::updateAudioSettings,
                    onBackClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                )
            }
        }
    }
}

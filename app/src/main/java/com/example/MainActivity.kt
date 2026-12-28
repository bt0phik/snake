package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.BackgroundMusicPlayer
import com.example.audio.MusicTrackOption
import com.example.data.CloudProgressRepository
import com.example.data.LocalProgressRepository
import com.example.data.SnakeDatabase
import com.example.game.SnakeGameViewModel
import com.example.model.Direction
import com.example.model.GameStatus
import com.example.model.ScreenRoute
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.survival.SurvivalViewModel
import com.example.survival.data.SurvivalRepository
import com.example.survival.model.ItemCategory
import com.example.survival.model.SurvivalPanel
import com.example.survival.multiplayer.FirestoreMultiplayerTransport
import com.example.survival.multiplayer.attemptSilentGoogleSignIn
import com.example.survival.multiplayer.authStateFlow
import com.example.survival.multiplayer.isFirebaseConfigured
import com.example.ui.components.AnimatedPopDialogCard
import com.example.ui.components.HudOverlay
import com.example.ui.components.WorldCanvas
import com.example.ui.components.snakeScreenTransition
import com.example.ui.screens.CodexScreen
import com.example.ui.screens.GameOverOverlay
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.PauseOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkinsScreen
import com.example.ui.survival.SurvivalCanvas
import com.example.ui.survival.SurvivalHud
import com.example.ui.survival.SurvivalMenuOverlayHost
import com.example.ui.survival.SurvivalSaveSlotsDialog
import com.example.ui.theme.SnakeWorldTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val audioPrefs = getSharedPreferences("snake_audio_prefs", MODE_PRIVATE)
        val savedTrackId = audioPrefs.getString("music_track_id", MusicTrackOption.AUTO.id) ?: MusicTrackOption.AUTO.id
        BackgroundMusicPlayer.selectTrack(MusicTrackOption.fromId(savedTrackId))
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
                            val survivalRepo = SurvivalRepository(db.survivalDao())
                            val cloudRepo = if (isFirebaseConfigured(app)) {
                                runCatching {
                                    val firestoreDb = FirebaseFirestore.getInstance(
                                        app.getString(R.string.firestore_database_id)
                                    )
                                    CloudProgressRepository(firestoreDb)
                                }.getOrNull()
                            } else {
                                null
                            }
                            SnakeGameViewModel(
                                progressRepo = repository,
                                survivalRepo = survivalRepo,
                                cloudRepo = cloudRepo
                            )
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
                            val transport = if (isFirebaseConfigured(app)) {
                                runCatching {
                                    val firestoreDb = FirebaseFirestore.getInstance(
                                        app.getString(R.string.firestore_database_id)
                                    )
                                    FirestoreMultiplayerTransport(firestoreDb)
                                }.getOrNull()
                            } else {
                                null
                            }
                            SurvivalViewModel(
                                survivalRepo = SurvivalRepository(db.survivalDao()),
                                firestoreTransport = transport
                            )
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
    val saveSlots by survivalViewModel.saveSlots.collectAsStateWithLifecycle()
    val lobbyState by survivalViewModel.lobbyState.collectAsStateWithLifecycle()
    val cloudAccountState by viewModel.cloudAccountState.collectAsStateWithLifecycle()
    val leaderboardUiState by viewModel.leaderboardUiState.collectAsStateWithLifecycle()
    val activityContext = LocalContext.current
    val appContext = activityContext.applicationContext

    LaunchedEffect(survivalViewModel) {
        survivalViewModel.onSpecialSkinUnlocked = { skinId ->
            viewModel.unlockSpecialSkin(skinId)
        }
        survivalViewModel.onBiomeUnlocked = { biomeId ->
            viewModel.unlockBiome(biomeId)
        }
    }

    LaunchedEffect(Unit) {
        if (isFirebaseConfigured(appContext)) {
            attemptSilentGoogleSignIn(activityContext, this) { user ->
                if (user != null) {
                    survivalViewModel.syncFirebaseAuthUser(user)
                    viewModel.syncCloudForAuthUser(user)
                }
            }
            runCatching { Firebase.auth.authStateFlow() }
                .getOrNull()
                ?.collect { user ->
                    survivalViewModel.syncFirebaseAuthUser(user)
                    viewModel.syncCloudForAuthUser(user)
                }
        }
    }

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

    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            val forward = targetState != ScreenRoute.MAIN_MENU
            snakeScreenTransition(forward = forward)
        },
        label = "screen_transition",
        modifier = Modifier.fillMaxSize()
    ) { screen ->
        when (screen) {
            ScreenRoute.MAIN_MENU -> {
                var showSurvivalChooserDialog by remember { mutableStateOf(false) }
                var showSaveSlotsDialog by remember { mutableStateOf(false) }

                MainMenuScreen(
                    progress = progress,
                    currentGameStatus = renderState.status,
                    survivalLevel = survivalLevel,
                    survivalHasSave = survivalHasSave,
                    audioSettings = audioSettings,
                    onToggleClassicNoWalls = { enabled ->
                        viewModel.updateAudioSettings { it.copy(classicNoWalls = enabled) }
                    },
                    onPlayClick = { viewModel.startNewGame() },
                    onResumeClick = {
                        viewModel.navigateTo(ScreenRoute.GAME)
                        viewModel.resumeGame()
                    },
                    onSurvivalClick = {
                        showSurvivalChooserDialog = true
                    },
                    onLeaderboardClick = { viewModel.navigateTo(ScreenRoute.LEADERBOARD) },
                    onSkinsClick = { viewModel.navigateTo(ScreenRoute.SKINS) },
                    onCodexClick = { viewModel.navigateTo(ScreenRoute.CODEX) },
                    onSettingsClick = { viewModel.navigateTo(ScreenRoute.SETTINGS) }
                )

                if (showSurvivalChooserDialog) {
                    Dialog(
                        onDismissRequest = { showSurvivalChooserDialog = false },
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
                                    .testTag("survival_mode_chooser_dialog")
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
                                            text = "Режим Выживания",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Выберите формат игры",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { showSurvivalChooserDialog = false },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                                    }
                                }

                                Button(
                                    onClick = {
                                        showSurvivalChooserDialog = false
                                        showSaveSlotsDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .testTag("survival_solo_choice_button")
                                ) {
                                    Icon(Icons.Rounded.Forest, contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Одиночная игра", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            "Миры, сиды, базы и подземелья",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        showSurvivalChooserDialog = false
                                        viewModel.navigateTo(ScreenRoute.MULTIPLAYER)
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .testTag("survival_multiplayer_choice_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Wifi,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Сетевая игра", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            "Локальная сеть (Wi-Fi) и онлайн-комнаты",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                }

                if (showSaveSlotsDialog) {
                    SurvivalSaveSlotsDialog(
                        slots = saveSlots,
                        onDismiss = { showSaveSlotsDialog = false },
                        onPlaySlot = { slotId ->
                            showSaveSlotsDialog = false
                            survivalViewModel.startSurvivalSlot(slotId)
                            viewModel.navigateTo(ScreenRoute.SURVIVAL)
                        },
                        onCreateSlot = { slotName, seedInput, charName, difficulty ->
                            showSaveSlotsDialog = false
                            survivalViewModel.createAndStartSurvivalSlot(slotName, seedInput, charName, difficulty)
                            viewModel.navigateTo(ScreenRoute.SURVIVAL)
                        },
                        onEditSlotMetadata = survivalViewModel::updateSlotMetadata,
                        onDeleteSlot = survivalViewModel::deleteSurvivalSlot
                    )
                }
            }

            ScreenRoute.GAME -> {
                val activeSkin = SnakeSkin.fromId(progress.selectedSkinId)
                val activeStyle = SnakeRenderStyle.fromId(progress.selectedSkinStyle)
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
                                    Key.B, Key.E -> {
                                        viewModel.activateBarrier()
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
                        skinStyle = activeStyle,
                        getTile = viewModel::getTileForRender,
                        getVisibleSecrets = viewModel::getVisibleSecretsForRender,
                        onDirectionSwipe = viewModel::queueDirection,
                        onDoubleTapBarrier = viewModel::activateBarrier,
                        getVisibleStructures = viewModel::getVisibleStructuresForRender
                    )

                    HudOverlay(
                        renderState = renderState,
                        onPauseClick = { viewModel.pauseGame() }
                    )

                    AnimatedVisibility(
                        visible = renderState.status == GameStatus.PAUSED,
                        enter = fadeIn(animationSpec = tween(180)),
                        exit = fadeOut(animationSpec = tween(150))
                    ) {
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
                            onResumeClick = { viewModel.resumeGame() },
                            onRestartClick = { viewModel.startNewGame() },
                            onMenuClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                        )
                    }

                    AnimatedVisibility(
                        visible = renderState.status == GameStatus.GAME_OVER,
                        enter = fadeIn(animationSpec = tween(220)),
                        exit = fadeOut(animationSpec = tween(160))
                    ) {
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
                val activeStyle = SnakeRenderStyle.fromId(progress.selectedSkinStyle)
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
                        survivalState.activeChestNodeId != null -> survivalViewModel.closeActiveChest()
                        survivalState.activeClueNote != null -> survivalViewModel.dismissClueNote()
                        survivalState.chestReveal != null -> survivalViewModel.dismissChestReveal()
                        survivalState.incomingTrade != null -> survivalViewModel.respondTradeInvite(false)
                        survivalState.activeTrade != null -> survivalViewModel.cancelTradeSession()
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
                        skinStyle = activeStyle,
                        getSurfaceTileArgb = survivalViewModel::getSurfaceTileArgb,
                        getSurfaceStructureInfoAt = survivalViewModel::getSurfaceStructureInfoAt,
                        getSurfaceBiomeAt = survivalViewModel::getSurfaceBiomeAt,
                        controlMode = audioSettings.controlMode,
                        onTouchMoveInput = survivalViewModel::onTouchMoveInput,
                        onWorldTap = survivalViewModel::interactAtWorldPos
                    )

                    SurvivalHud(
                        state = survivalState,
                        onPauseClick = { survivalViewModel.setPaused(true) },
                        onContextAction = survivalViewModel::performContextAction,
                        onQuickUseItem = survivalViewModel::useQuickEquippedItem,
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
                        onOpenMapModal = {
                            survivalViewModel.refreshInteractiveMapSnapshotNow()
                            showMapModal = true
                        },
                        onRotateBuild = survivalViewModel::rotateBuild,
                        onPlaceBuild = survivalViewModel::placeBuilding,
                        onDismantleBuild = survivalViewModel::dismantleStructureInFront,
                        onExitBuild = survivalViewModel::exitBuildMode,
                        onRequestTradeWithPlayer = survivalViewModel::requestTradeWithPlayer,
                        onDismissClueNote = survivalViewModel::dismissClueNote,
                        onDismissTrialPrompt = survivalViewModel::dismissTrialPrompt
                    )

                    SurvivalMenuOverlayHost(
                        state = survivalState,
                        initialInventoryCategory = initialInventoryCat,
                        showMapDialog = showMapModal,
                        onDismissMapDialog = { showMapModal = false },
                        onRefreshMap = survivalViewModel::refreshInteractiveMapSnapshotNow,
                        onAddMapPin = survivalViewModel::addMapPin,
                        onRemoveMapPin = survivalViewModel::removeMapPin,
                        onTeleportToPlayer = survivalViewModel::teleportToPlayer,
                        onDismissChestReveal = survivalViewModel::dismissChestReveal,
                        onClosePanel = { survivalViewModel.openPanel(SurvivalPanel.NONE) },
                        onResumeFromPause = { survivalViewModel.setPaused(false) },
                        onNewSurvivalWorld = { survivalViewModel.startOrContinueSurvival(forceNewWorld = true) },
                        onExitSurvivalToMenu = {
                            survivalViewModel.pauseAndExit()
                            viewModel.navigateTo(ScreenRoute.MAIN_MENU)
                        },
                        onUseSlot = survivalViewModel::useOrEquipSlot,
                        onEquipSlot = survivalViewModel::equipInventorySlot,
                        onUnequipSlot = survivalViewModel::unequipEquipmentSlot,
                        onDropSlot = survivalViewModel::dropSlot,
                        onSwapSlots = survivalViewModel::swapSlots,
                        onSplitInventorySlot = survivalViewModel::splitInventorySlot,
                        onSortInventory = survivalViewModel::sortInventory,
                        onTransferToStorage = survivalViewModel::transferToStorage,
                        onWithdrawFromStorage = survivalViewModel::withdrawFromStorage,
                        onCraftRecipe = survivalViewModel::craftRecipe,
                        onClaimHoldingSlot = survivalViewModel::claimCraftHoldingSlot,
                        onExecuteTrade = survivalViewModel::executeTrade,
                        onRespondTradeInvite = survivalViewModel::respondTradeInvite,
                        onAdjustTradeItem = survivalViewModel::adjustTradeOfferItem,
                        onAdjustTradeCoins = survivalViewModel::adjustTradeCoins,
                        onConfirmTrade = survivalViewModel::confirmTradeSession,
                        onCancelTrade = survivalViewModel::cancelTradeSession,
                        onTakeChestItem = survivalViewModel::takeChestItem,
                        onStoreToChest = survivalViewModel::storeBackpackItemToChest,
                        onSwapChestSlots = survivalViewModel::swapOrMergeChestSlots,
                        onSplitChestSlot = survivalViewModel::splitChestSlot,
                        onTakeAllFromChest = survivalViewModel::takeAllFromActiveChest,
                        onCloseChest = survivalViewModel::closeActiveChest,
                        onOpenNearestFurnace = survivalViewModel::openNearestFurnace,
                        onDepositFurnaceInput = survivalViewModel::depositFurnaceInput,
                        onDepositFurnaceFuel = survivalViewModel::depositFurnaceFuel,
                        onWithdrawFurnaceInput = survivalViewModel::withdrawFurnaceInput,
                        onWithdrawFurnaceFuel = survivalViewModel::withdrawFurnaceFuel,
                        onTakeFurnaceOutput = survivalViewModel::takeFurnaceOutput
                    )
                }
            }

            ScreenRoute.MULTIPLAYER -> {
                BackHandler {
                    survivalViewModel.leaveMultiplayerLobby()
                    viewModel.navigateTo(ScreenRoute.MAIN_MENU)
                }
                MultiplayerScreen(
                    lobbyState = lobbyState,
                    saveSlots = saveSlots,
                    onSelectMode = survivalViewModel::setMultiplayerMode,
                    onAuthUserChanged = survivalViewModel::syncFirebaseAuthUser,
                    onStartDiscovery = survivalViewModel::startLanDiscovery,
                    onStopDiscovery = survivalViewModel::stopLanDiscovery,
                    onUpdateProfile = survivalViewModel::updateMultiplayerProfile,
                    onCreateLanRoom = { useExistingSave, slotId, customSlotName, seedInput ->
                        survivalViewModel.createHostRoom(
                            useExistingSave = useExistingSave,
                            slotId = slotId,
                            customSlotName = customSlotName,
                            customSeedInput = seedInput
                        )
                    },
                    onCreateOnlineServer = survivalViewModel::createOnlineHostServer,
                    onEnterHostedWorld = {
                        survivalViewModel.enterHostedWorld()
                        viewModel.navigateTo(ScreenRoute.SURVIVAL)
                    },
                    onJoinLanRoom = { ip, port ->
                        survivalViewModel.joinLanRoom(ip, port) {
                            viewModel.navigateTo(ScreenRoute.SURVIVAL)
                        }
                    },
                    onJoinOnlineByCode = { roomCode ->
                        survivalViewModel.joinOnlineServerByCode(roomCode) {
                            viewModel.navigateTo(ScreenRoute.SURVIVAL)
                        }
                    },
                    onLeaveLobby = survivalViewModel::leaveMultiplayerLobby,
                    onBackClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                )
            }

            ScreenRoute.LEADERBOARD -> {
                LeaderboardScreen(
                    progress = progress,
                    survivalMaxLevel = saveSlots.maxOfOrNull { it.level } ?: survivalLevel,
                    accountState = cloudAccountState,
                    leaderboardState = leaderboardUiState,
                    onAuthUserChanged = { user ->
                        survivalViewModel.syncFirebaseAuthUser(user)
                        viewModel.syncCloudForAuthUser(user)
                    },
                    onRefreshClick = viewModel::refreshLeaderboard,
                    onSyncNowClick = viewModel::syncCloudProgressNow,
                    onBackClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                )
            }

            ScreenRoute.SKINS -> {
                SkinsScreen(
                    progress = progress,
                    onSelectSkin = viewModel::selectSkin,
                    onSelectSkinStyle = viewModel::selectSkinStyle,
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
                    accountState = cloudAccountState,
                    onAuthUserChanged = { user ->
                        survivalViewModel.syncFirebaseAuthUser(user)
                        viewModel.syncCloudForAuthUser(user)
                    },
                    onSyncNowClick = viewModel::syncCloudProgressNow,
                    onUpdateSettings = viewModel::updateAudioSettings,
                    onBackClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                )
            }
        }
    }
}

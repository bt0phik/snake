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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirestoreProgressRepository
import com.example.game.SnakeGameViewModel
import com.example.model.Direction
import com.example.model.GameStatus
import com.example.model.ScreenRoute
import com.example.model.SnakeSkin
import com.example.ui.components.HudOverlay
import com.example.ui.components.WorldCanvas
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CodexScreen
import com.example.ui.screens.GameOverOverlay
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.PauseOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkinsScreen
import com.example.ui.screens.signOut
import com.example.ui.theme.SnakeWorldTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SnakeWorldTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth? = null) {
    val context = LocalContext.current
    val resolvedAuth = remember(auth, context) {
        auth ?: if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
    }
    if (resolvedAuth == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }
    val currentUser by resolvedAuth.authStateFlow().collectAsStateWithLifecycle(initialValue = resolvedAuth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: SnakeGameViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val repository = FirestoreProgressRepository(db)
                        val displayName = user.displayName ?: user.email ?: "Игрок"
                        SnakeGameViewModel(
                            progressRepo = repository,
                            currentUserId = user.uid,
                            currentUserDisplayName = displayName
                        )
                    }
                }
            )
            SnakeWorldApp(
                viewModel = viewModel,
                userDisplayName = user.displayName ?: "Игрок",
                userEmail = user.email
            )
        }
    }
}

@Composable
fun SnakeWorldApp(
    viewModel: SnakeGameViewModel,
    userDisplayName: String,
    userEmail: String?
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val renderState by viewModel.renderState.collectAsStateWithLifecycle()
    val progress by viewModel.playerProgress.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppForegroundChanged(false)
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
                    onPlayClick = { viewModel.startNewGame() },
                    onResumeClick = {
                        viewModel.navigateTo(ScreenRoute.GAME)
                        viewModel.resumeGame()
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
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    onUpdateSettings = viewModel::updateAudioSettings,
                    onSignOutClick = {
                        viewModel.onAppForegroundChanged(false)
                        signOut(credentialManager, scope)
                    },
                    onBackClick = { viewModel.navigateTo(ScreenRoute.MAIN_MENU) }
                )
            }
        }
    }
}

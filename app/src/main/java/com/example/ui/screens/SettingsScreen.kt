package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.BackgroundMusicPlayer
import com.example.audio.MusicTrackOption
import com.example.game.CloudAccountUiState
import com.example.model.AudioSettings
import com.example.survival.multiplayer.launchInteractiveGoogleSignIn
import com.example.survival.multiplayer.signOutGoogleAccount
import com.example.ui.components.animatedEntrance
import com.google.firebase.auth.FirebaseUser
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AudioSettings,
    accountState: CloudAccountUiState = CloudAccountUiState(),
    onAuthUserChanged: (FirebaseUser?) -> Unit = {},
    onSyncNowClick: () -> Unit = {},
    onUpdateSettings: ((AudioSettings) -> AudioSettings) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .animatedEntrance(index = 0, slideOffsetDp = 10.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Настройки",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .animatedEntrance(index = 1, slideOffsetDp = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        MusicSettingsCard(settings, onUpdateSettings)
                        SfxSettingsCard(settings, onUpdateSettings)
                        ControlsSettingsCard(settings, onUpdateSettings)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .animatedEntrance(index = 2, slideOffsetDp = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CloudSaveAccountCard(
                            accountState = accountState,
                            onAuthUserChanged = onAuthUserChanged,
                            onSyncNowClick = onSyncNowClick
                        )
                        GameplayAndMenuSettingsCard(settings, onUpdateSettings)
                        GraphicsSettingsCard(settings, onUpdateSettings)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .widthIn(max = 560.dp)
                        .align(Alignment.TopCenter)
                        .animatedEntrance(index = 1, slideOffsetDp = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CloudSaveAccountCard(
                        accountState = accountState,
                        onAuthUserChanged = onAuthUserChanged,
                        onSyncNowClick = onSyncNowClick
                    )
                    MusicSettingsCard(settings, onUpdateSettings)
                    SfxSettingsCard(settings, onUpdateSettings)
                    GameplayAndMenuSettingsCard(settings, onUpdateSettings)
                    ControlsSettingsCard(settings, onUpdateSettings)
                    GraphicsSettingsCard(settings, onUpdateSettings)
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun CloudSaveAccountCard(
    accountState: CloudAccountUiState,
    onAuthUserChanged: (FirebaseUser?) -> Unit,
    onSyncNowClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_cloud_save_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (accountState.isSyncing) Icons.Rounded.CloudSync else Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = if (accountState.isSignedIn) Color(0xFF47B581) else MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Облачные сохранения и аккаунт",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (accountState.isSignedIn) {
                            "Аккаунт: ${accountState.displayName} • Автосохранение между версиями включено"
                        } else {
                            "Локальное резервирование + Google Cloud Save для переноса рекордов, обликов и миров при обновлении APK"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (accountState.isSignedIn) {
                accountState.lastSyncMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF47B581)
                    )
                }
                accountState.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onSyncNowClick,
                        enabled = !accountState.isSyncing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_cloud_sync_button")
                    ) {
                        Text(if (accountState.isSyncing) "Синхр..." else "Синхронизировать")
                    }
                    OutlinedButton(
                        onClick = {
                            signOutGoogleAccount(context, scope) {
                                onAuthUserChanged(null)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_google_signout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Выйти")
                    }
                }
            } else {
                Button(
                    onClick = {
                        authBusy = true
                        authError = null
                        launchInteractiveGoogleSignIn(
                            context = context,
                            scope = scope,
                            onAuthSuccess = { user ->
                                authBusy = false
                                onAuthUserChanged(user)
                            },
                            onAuthError = { msg ->
                                authBusy = false
                                authError = msg
                            },
                            onAuthCancelled = {
                                authBusy = false
                            }
                        )
                    },
                    enabled = !authBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_google_signin_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (authBusy) "Вход через Google..." else "Войти через Google")
                }
                authError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicSettingsCard(
    settings: AudioSettings,
    onUpdateSettings: ((AudioSettings) -> AudioSettings) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("snake_audio_prefs", Context.MODE_PRIVATE) }
    var selectedTrack by remember {
        mutableStateOf(
            MusicTrackOption.fromId(prefs.getString("music_track_id", MusicTrackOption.AUTO.id) ?: MusicTrackOption.AUTO.id)
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Фоновая музыка", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Приятные мелодии без авторских прав",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = settings.musicEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(musicEnabled = enabled) }
                    },
                    modifier = Modifier.testTag("music_switch")
                )
            }

            if (settings.musicEnabled) {
                Text(
                    text = "Громкость музыки: ${(settings.musicVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.musicVolume,
                    onValueChange = { v -> onUpdateSettings { it.copy(musicVolume = v) } }
                )

                Text(
                    text = "Трек",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MusicTrackOption.entries.forEach { option ->
                        FilterChip(
                            selected = selectedTrack == option,
                            onClick = {
                                selectedTrack = option
                                prefs.edit().putString("music_track_id", option.id).apply()
                                BackgroundMusicPlayer.selectTrack(option)
                            },
                            label = { Text(option.titleRu) },
                            modifier = Modifier.testTag("music_track_${option.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SfxSettingsCard(
    settings: AudioSettings,
    onUpdateSettings: ((AudioSettings) -> AudioSettings) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Звуковые эффекты", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Сбор яблок, головоломки, двери и боссы",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = settings.sfxEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(sfxEnabled = enabled) }
                    },
                    modifier = Modifier.testTag("sfx_switch")
                )
            }

            if (settings.sfxEnabled) {
                Text(
                    text = "Громкость эффектов: ${(settings.sfxVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.sfxVolume,
                    onValueChange = { v -> onUpdateSettings { it.copy(sfxVolume = v) } }
                )
            }
        }
    }
}

@Composable
private fun GameplayAndMenuSettingsCard(
    settings: AudioSettings,
    onUpdateSettings: ((AudioSettings) -> AudioSettings) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            "Классика: без стен",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "Отключает препятствия и столкновения со стенами в классическом режиме",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = settings.classicNoWalls,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(classicNoWalls = enabled) }
                    },
                    modifier = Modifier.testTag("classic_no_walls_switch")
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Pets, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        "Змейки в главном меню: ${settings.menuSnakeCount}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "Одновременно на живом фоне (0 — отключить)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Slider(
                value = settings.menuSnakeCount.coerceIn(0, 10).toFloat(),
                onValueChange = { v ->
                    val clamped = v.roundToInt().coerceIn(0, 10)
                    onUpdateSettings { it.copy(menuSnakeCount = clamped) }
                },
                valueRange = 0f..10f,
                steps = 9,
                modifier = Modifier.testTag("menu_snake_count_slider")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 3, 5, 10).forEach { preset ->
                    FilterChip(
                        selected = settings.menuSnakeCount == preset,
                        onClick = { onUpdateSettings { it.copy(menuSnakeCount = preset) } },
                        label = { Text(if (preset == 0) "Выкл" else "$preset") },
                        modifier = Modifier.testTag("menu_snake_preset_$preset")
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlsSettingsCard(
    settings: AudioSettings,
    onUpdateSettings: ((AudioSettings) -> AudioSettings) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.TouchApp, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Управление змейкой", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Классика: свайп по экрану или WASD/стрелки. Выживание: касание в нужную сторону или клавиатура.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Подсказки на экране", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.showHudHints,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(showHudHints = enabled) }
                    },
                    modifier = Modifier.testTag("hud_hints_switch")
                )
            }
        }
    }
}

@Composable
private fun GraphicsSettingsCard(
    settings: AudioSettings,
    onUpdateSettings: ((AudioSettings) -> AudioSettings) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Графика и эффекты", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.graphicsQuality == "high",
                    onClick = { onUpdateSettings { it.copy(graphicsQuality = "high") } },
                    label = { Text("Высокая (с освещением)") },
                    modifier = Modifier.testTag("gfx_high_chip")
                )
                FilterChip(
                    selected = settings.graphicsQuality == "low",
                    onClick = { onUpdateSettings { it.copy(graphicsQuality = "low") } },
                    label = { Text("Экономная") },
                    modifier = Modifier.testTag("gfx_low_chip")
                )
            }
        }
    }
}

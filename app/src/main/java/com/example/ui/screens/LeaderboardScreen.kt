package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LeaderboardEntry
import com.example.game.CloudAccountUiState
import com.example.game.LeaderboardUiState
import com.example.model.BiomeType
import com.example.model.PlayerProgress
import com.example.model.SnakeSkin
import com.example.survival.multiplayer.launchInteractiveGoogleSignIn
import com.example.ui.components.animatedEntrance
import com.google.firebase.auth.FirebaseUser

@Composable
fun LeaderboardScreen(
    progress: PlayerProgress,
    survivalMaxLevel: Int,
    accountState: CloudAccountUiState,
    leaderboardState: LeaderboardUiState,
    onAuthUserChanged: (FirebaseUser?) -> Unit,
    onRefreshClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val startGoogleSignIn: () -> Unit = {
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
    }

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
                    .testTag("leaderboard_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Таблица лидеров",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Рекорды, открытия биомов и облачный прогресс",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (accountState.isSignedIn) {
                IconButton(
                    onClick = {
                        onSyncNowClick()
                        onRefreshClick()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("leaderboard_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Обновить таблицу лидеров"
                    )
                }
            }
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
                            .weight(0.9f)
                            .fillMaxHeight()
                            .animatedEntrance(index = 1, slideOffsetDp = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LeaderboardPlayerSummaryCard(
                            progress = progress,
                            survivalMaxLevel = survivalMaxLevel,
                            accountState = accountState,
                            leaderboardState = leaderboardState,
                            authBusy = authBusy,
                            authError = authError,
                            onSignInClick = startGoogleSignIn,
                            onSyncNowClick = onSyncNowClick
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.35f)
                            .fillMaxHeight()
                            .animatedEntrance(index = 2, slideOffsetDp = 16.dp)
                    ) {
                        LeaderboardContentArea(
                            accountState = accountState,
                            leaderboardState = leaderboardState,
                            authBusy = authBusy,
                            authError = authError,
                            onSignInClick = startGoogleSignIn,
                            onRetryClick = onRefreshClick
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .widthIn(max = 580.dp)
                        .align(Alignment.TopCenter)
                        .animatedEntrance(index = 1, slideOffsetDp = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LeaderboardPlayerSummaryCard(
                        progress = progress,
                        survivalMaxLevel = survivalMaxLevel,
                        accountState = accountState,
                        leaderboardState = leaderboardState,
                        authBusy = authBusy,
                        authError = authError,
                        onSignInClick = startGoogleSignIn,
                        onSyncNowClick = onSyncNowClick
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LeaderboardContentArea(
                            accountState = accountState,
                            leaderboardState = leaderboardState,
                            authBusy = authBusy,
                            authError = authError,
                            onSignInClick = startGoogleSignIn,
                            onRetryClick = onRefreshClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardPlayerSummaryCard(
    progress: PlayerProgress,
    survivalMaxLevel: Int,
    accountState: CloudAccountUiState,
    leaderboardState: LeaderboardUiState,
    authBusy: Boolean,
    authError: String?,
    onSignInClick: () -> Unit,
    onSyncNowClick: () -> Unit
) {
    val activeSkin = SnakeSkin.fromId(progress.selectedSkinId)
    val unlockedSkinsCount = SnakeSkin.entries.count { progress.isSkinUnlocked(it) }
    val myRank = (leaderboardState as? LeaderboardUiState.Success)
        ?.entries
        ?.indexOfFirst { it.uid == accountState.uid }
        ?.takeIf { it >= 0 }
        ?.plus(1)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_player_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(activeSkin.headColor)
                            .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    )
                    Column {
                        Text(
                            text = if (accountState.isSignedIn) accountState.displayName else "Локальный профиль",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                myRank != null -> "Место в рейтинге: #$myRank"
                                accountState.isSignedIn -> "Облачное сохранение активно"
                                else -> "Войдите через Google для глобального рейтинга"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (accountState.isSignedIn) {
                    Icon(
                        imageVector = if (accountState.isSyncing) Icons.Rounded.CloudSync else Icons.Rounded.CloudDone,
                        contentDescription = "Статус облачной синхронизации",
                        tint = Color(0xFF47B581)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryStatChip("Рекорд", progress.highScore.toString())
                SummaryStatChip("Длина", progress.bestLength.toString())
                SummaryStatChip("Биомы", "${progress.unlockedBiomes.size}/${BiomeType.entries.size}")
                SummaryStatChip("Выж.", "Ур.$survivalMaxLevel")
                SummaryStatChip("Облики", "$unlockedSkinsCount")
            }

            if (accountState.isSignedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = accountState.errorMessage ?: accountState.lastSyncMessage ?: "Прогресс сохраняется автоматически",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (accountState.errorMessage != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onSyncNowClick,
                        enabled = !accountState.isSyncing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("leaderboard_sync_button")
                    ) {
                        Text(if (accountState.isSyncing) "Синхр..." else "Синхронизировать")
                    }
                }
            } else {
                Button(
                    onClick = onSignInClick,
                    enabled = !authBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("leaderboard_signin_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (authBusy) "Выполняется вход..." else "Войти через Google и сохранить прогресс")
                }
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

@Composable
private fun SummaryStatChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LeaderboardContentArea(
    accountState: CloudAccountUiState,
    leaderboardState: LeaderboardUiState,
    authBusy: Boolean,
    authError: String?,
    onSignInClick: () -> Unit,
    onRetryClick: () -> Unit
) {
    when (leaderboardState) {
        LeaderboardUiState.SignedOut -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFFFCA28),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Глобальный рейтинг игроков",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Подключите Google-аккаунт, чтобы участвовать в таблице лидеров и переносить весь прогресс, облики и миры выживания при установке новой версии игры.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onSignInClick,
                        enabled = !authBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("leaderboard_empty_signin_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (authBusy) "Подключение..." else "Войти через Google")
                    }
                    authError?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        LeaderboardUiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(10.dp))
                    Text("Загружаем рейтинг игроков...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is LeaderboardUiState.Error -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Не удалось загрузить таблицу лидеров",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = leaderboardState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onRetryClick,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Повторить")
                    }
                }
            }
        }

        is LeaderboardUiState.Success -> {
            if (leaderboardState.entries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = Color(0xFFFFCA28),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Рейтинг пока пуст", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "Сыграйте забег или нажмите синхронизацию — ваш рекорд появится здесь первым!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("leaderboard_list"),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = leaderboardState.entries,
                        key = { _, item -> item.uid }
                    ) { index, entry ->
                        LeaderboardRowCard(
                            rank = index + 1,
                            entry = entry,
                            isCurrentUser = entry.uid == accountState.uid
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntry,
    isCurrentUser: Boolean
) {
    val skin = SnakeSkin.fromId(entry.selectedSkinId)
    val badgeColor = when (rank) {
        1 -> Color(0xFFFFCA28)
        2 -> Color(0xFFCFD8DC)
        3 -> Color(0xFFFFA726)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val containerColor = if (isCurrentUser) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        tonalElevation = if (isCurrentUser) 4.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrentUser) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                } else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (rank <= 3) Color(0xFF1A1E24) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(skin.headColor)
                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCurrentUser) "${entry.displayName} (Вы)" else entry.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Длина ${entry.bestLength}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "${entry.unlockedBiomesCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "${entry.unlockedSkinsCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Выж.Ур.${entry.survivalMaxLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.highScore}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "очков",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

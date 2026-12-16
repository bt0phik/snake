package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.survival.data.SurvivalSlotSummary
import com.example.survival.model.MultiplayerRole
import com.example.survival.multiplayer.LanProtocol
import com.example.survival.multiplayer.MultiplayerLobbyState
import com.example.survival.multiplayer.attemptSilentGoogleSignIn
import com.example.survival.multiplayer.isFirebaseConfigured
import com.example.survival.multiplayer.launchInteractiveGoogleSignIn
import com.example.survival.multiplayer.signOutGoogleAccount
import com.google.firebase.auth.FirebaseUser

@Composable
fun MultiplayerOnlineSection(
    lobbyState: MultiplayerLobbyState,
    saveSlots: List<SurvivalSlotSummary>,
    onAuthUserChanged: (FirebaseUser?) -> Unit,
    onCreateOnlineServer: (slotId: Int?, newSlotName: String, seedInput: String, roomName: String, publicRoom: Boolean) -> Unit,
    onEnterHostedWorld: () -> Unit,
    onJoinOnlineByCode: (String) -> Unit,
    onLeaveLobby: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var authError by remember { mutableStateOf<String?>(null) }
    var isSigningIn by remember { mutableStateOf(false) }
    var silentTried by remember { mutableStateOf(false) }

    var selectedSlotId by remember(saveSlots) {
        mutableStateOf<Int?>(saveSlots.firstOrNull()?.slotId)
    }
    var newWorldName by remember { mutableStateOf("") }
    var newWorldSeed by remember { mutableStateOf("") }
    var serverName by remember(lobbyState.playerName) {
        mutableStateOf(
            if (lobbyState.playerName.isBlank() || lobbyState.playerName == "Игрок") "" else "Сервер ${lobbyState.playerName}"
        )
    }
    var isPublicServer by remember { mutableStateOf(true) }
    var joinCodeInput by remember { mutableStateOf("") }
    var copiedCodeBanner by remember { mutableStateOf(false) }

    val firebaseReady = remember(context) { isFirebaseConfigured(context) }

    LaunchedEffect(lobbyState.isSignedIn, firebaseReady) {
        if (firebaseReady && !lobbyState.isSignedIn && !silentTried) {
            silentTried = true
            attemptSilentGoogleSignIn(context, scope) { user ->
                if (user != null) onAuthUserChanged(user)
            }
        }
    }

    if (!firebaseReady) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = Color(0xFF2B6E57), modifier = Modifier.size(26.dp))
                    Text(
                        text = "Онлайн-серверы не подключены к этой сборке",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "При сборке APK на GitHub не был передан файл конфигурации Firebase (google-services.json). Добавьте его содержимое в GitHub Secret GOOGLE_SERVICES_JSON (или GOOGLE_SERVICES_JSON_BASE64) и перезапустите сборку, либо используйте вкладку «Локальный Wi-Fi».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (!lobbyState.isSignedIn) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = Color(0xFF2B6E57), modifier = Modifier.size(26.dp))
                    Text(
                        text = "Играйте вместе из разных домов",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "Создавайте собственный онлайн-сервер или подключайтесь к друзьям по коду комнаты через интернет. Для входа требуется аккаунт Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                authError?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Button(
                    onClick = {
                        authError = null
                        isSigningIn = true
                        launchInteractiveGoogleSignIn(
                            context = context,
                            scope = scope,
                            onAuthSuccess = { user ->
                                isSigningIn = false
                                onAuthUserChanged(user)
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                authError = msg
                            },
                            onAuthCancelled = {
                                isSigningIn = false
                            }
                        )
                    },
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("mp_google_signin_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isSigningIn) "Выполняется вход..." else "Войти через Google")
                }
            }
        }
        return
    }

    // Signed-in account status bar
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Аккаунт для онлайн-игры", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = lobbyState.signedInEmail ?: "Вход выполнен",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = {
                    onLeaveLobby()
                    signOutGoogleAccount(context, scope) {
                        onAuthUserChanged(null)
                    }
                },
                modifier = Modifier.height(44.dp).testTag("mp_google_signout_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Выйти")
            }
        }
    }

    if (lobbyState.role == MultiplayerRole.HOST && lobbyState.isRoomOpen && lobbyState.isOnlineSession) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF1F4D3F),
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = Color(0xFF70F5A0))
                    Text(
                        text = "${lobbyState.onlineRoomName} (${lobbyState.roster.size}/${LanProtocol.MAX_PLAYERS})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.24f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Код комнаты для друзей:", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB7F2D2))
                            Text(
                                text = lobbyState.onlineRoomCode,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFF70F5A0)
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(lobbyState.onlineRoomCode))
                                copiedCodeBanner = true
                            },
                            modifier = Modifier.size(48.dp).testTag("mp_copy_room_code_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать код комнаты", tint = Color.White)
                        }
                    }
                }

                if (copiedCodeBanner) {
                    Text(
                        text = "Код ${lobbyState.onlineRoomCode} скопирован!",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF70F5A0)
                    )
                }

                lobbyState.roster.forEach { member ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(member.colorArgb)))
                        Text(
                            text = if (member.isHost) "${member.name} (Хост)" else member.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                }

                Button(
                    onClick = onEnterHostedWorld,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF56E39F), contentColor = Color(0xFF0F261D)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("mp_enter_world_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Войти на сервер", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = onLeaveLobby,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_close_online_server_button")
                ) {
                    Text("Закрыть сервер", color = Color.White)
                }
            }
        }
        return
    }

    // Create Online Server card
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFF2B6E57))
                Text("Создать свой онлайн-сервер", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }

            OutlinedTextField(
                value = serverName,
                onValueChange = { serverName = it.take(36) },
                label = { Text("Название сервера") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("mp_online_server_name_field")
            )

            Text(
                text = "Мир для сервера:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedSlotId == null,
                    onClick = { selectedSlotId = null },
                    label = { Text("Новый мир") }
                )
                saveSlots.forEach { slot ->
                    FilterChip(
                        selected = selectedSlotId == slot.slotId,
                        onClick = { selectedSlotId = slot.slotId },
                        label = { Text("${slot.slotName} (Ур.${slot.level})") }
                    )
                }
            }

            if (selectedSlotId == null) {
                OutlinedTextField(
                    value = newWorldName,
                    onValueChange = { newWorldName = it.take(24) },
                    label = { Text("Название нового слота") },
                    placeholder = { Text("Например: Сервер друзей") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mp_online_new_world_name_field")
                )
                OutlinedTextField(
                    value = newWorldSeed,
                    onValueChange = { newWorldSeed = it.take(32) },
                    label = { Text("Сид мира (число, слово или пусто)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mp_online_new_world_seed_field")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Публичный сервер", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                    Text(
                        text = if (isPublicServer) "Виден в списке серверов + вход по коду" else "Закрытый сервер: вход только по коду",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isPublicServer,
                    onCheckedChange = { isPublicServer = it },
                    modifier = Modifier.testTag("mp_online_public_switch")
                )
            }

            Button(
                onClick = {
                    onCreateOnlineServer(selectedSlotId, newWorldName, newWorldSeed, serverName, isPublicServer)
                },
                enabled = !lobbyState.isConnecting,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mp_create_online_server_button")
            ) {
                Text(if (lobbyState.isConnecting) "Создание..." else "Создать онлайн-сервер")
            }
        }
    }

    // Join by Room Code card
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Подключиться по коду комнаты", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            OutlinedTextField(
                value = joinCodeInput,
                onValueChange = { joinCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(8) },
                label = { Text("Код сервера (6 символов)") },
                placeholder = { Text("Например: K9M4PX") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("mp_online_code_field")
            )
            Button(
                onClick = { onJoinOnlineByCode(joinCodeInput) },
                enabled = !lobbyState.isConnecting && joinCodeInput.length >= 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_join_online_code_button")
            ) {
                Text(if (lobbyState.isConnecting) "Подключение..." else "Войти по коду")
            }
        }
    }

    // Public Online Servers List card
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Открытые онлайн-серверы", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            if (lobbyState.onlineServers.isEmpty()) {
                Text(
                    text = "Сейчас нет активных публичных серверов. Создайте свой или введите код комнаты друга выше.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                lobbyState.onlineServers.forEach { server ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = server.roomName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Хост: ${server.hostName} • Игроков ${server.playerCount}/${server.maxPlayers}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Код: ${server.roomCode} • Сид: ${server.seed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Button(
                                onClick = { onJoinOnlineByCode(server.roomCode) },
                                enabled = server.playerCount < server.maxPlayers && !lobbyState.isConnecting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("mp_join_public_${server.roomCode}")
                            ) {
                                Text("Войти")
                            }
                        }
                    }
                }
            }
        }
    }
}

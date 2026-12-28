package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.survival.data.SurvivalSlotSummary
import com.example.survival.model.MultiplayerRole
import com.example.survival.multiplayer.LanProtocol
import com.example.survival.multiplayer.MultiplayerLobbyState
import com.example.survival.multiplayer.MultiplayerMode
import com.example.ui.components.animatedEntrance
import com.google.firebase.auth.FirebaseUser

@Composable
fun MultiplayerScreen(
    lobbyState: MultiplayerLobbyState,
    saveSlots: List<SurvivalSlotSummary>,
    onSelectMode: (MultiplayerMode) -> Unit,
    onAuthUserChanged: (FirebaseUser?) -> Unit,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onUpdateProfile: (String, Int) -> Unit,
    onCreateLanRoom: (useExistingSave: Boolean, slotId: Int?, customSlotName: String, seedInput: String) -> Unit,
    onCreateOnlineServer: (slotId: Int?, newSlotName: String, seedInput: String, roomName: String, publicRoom: Boolean) -> Unit,
    onEnterHostedWorld: () -> Unit,
    onJoinLanRoom: (String, Int) -> Unit,
    onJoinOnlineByCode: (String) -> Unit,
    onLeaveLobby: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nameInput by remember {
        mutableStateOf(if (lobbyState.playerName == "Игрок") "" else lobbyState.playerName)
    }
    LaunchedEffect(lobbyState.playerName, lobbyState.role) {
        if (lobbyState.role == MultiplayerRole.CLIENT &&
            lobbyState.playerName != "Игрок" &&
            lobbyState.playerName != nameInput
        ) {
            nameInput = lobbyState.playerName
        } else if (nameInput.isEmpty() &&
            lobbyState.playerName.isNotEmpty() &&
            lobbyState.playerName != "Игрок" &&
            lobbyState.isSignedIn
        ) {
            // Adopt Firebase display name if field wasn't manually edited yet
            nameInput = lobbyState.playerName
        }
    }
    var ipInput by remember { mutableStateOf("192.168.1.") }
    var portInput by remember { mutableStateOf(LanProtocol.DEFAULT_TCP_PORT.toString()) }

    var lanSelectedSlotId by remember(saveSlots) {
        mutableStateOf<Int?>(saveSlots.firstOrNull()?.slotId)
    }
    var lanNewWorldName by remember { mutableStateOf("") }
    var lanNewWorldSeed by remember { mutableStateOf("") }

    DisposableEffect(lobbyState.mode) {
        if (lobbyState.mode == MultiplayerMode.LOCAL_WIFI) {
            onStartDiscovery()
        } else {
            onStopDiscovery()
        }
        onDispose { onStopDiscovery() }
    }

    BackHandler {
        onLeaveLobby()
        onBackClick()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 620.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = if (isLandscape) 1080.dp else 560.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animatedEntrance(index = 0, slideOffsetDp = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        onLeaveLobby()
                        onBackClick()
                    },
                    modifier = Modifier.size(48.dp).testTag("mp_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Мультиплеер Выживания",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Онлайн-сервер из разных домов и локальный Wi-Fi (до ${LanProtocol.MAX_PLAYERS} игроков)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val modeTabsBlock: @Composable () -> Unit = {
                val selectedTabIndex = if (lobbyState.mode == MultiplayerMode.ONLINE_CLOUD) 0 else 1
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animatedEntrance(index = 1, slideOffsetDp = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = {
                            if (!lobbyState.isRoomOpen) onSelectMode(MultiplayerMode.ONLINE_CLOUD)
                        },
                        text = { Text("Онлайн-сервер") },
                        modifier = Modifier.testTag("mp_tab_online")
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = {
                            if (!lobbyState.isRoomOpen) onSelectMode(MultiplayerMode.LOCAL_WIFI)
                        },
                        text = { Text("Локальная сеть Wi-Fi") },
                        modifier = Modifier.testTag("mp_tab_lan")
                    )
                }
            }

            val profileCardBlock: @Composable () -> Unit = {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ваш профиль", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it.take(18)
                                onUpdateProfile(nameInput, lobbyState.selectedColorArgb)
                            },
                            label = { Text("Имя персонажа") },
                            placeholder = {
                                Text(
                                    text = "Имя персонажа",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("mp_name_field")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LanProtocol.PRESET_PLAYER_COLORS.forEach { argb ->
                                val selected = lobbyState.selectedColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateProfile(nameInput, argb) }
                                )
                            }
                        }
                    }
                }

                lobbyState.errorText?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            val roomsSectionBlock: @Composable () -> Unit = {
                if (lobbyState.mode == MultiplayerMode.ONLINE_CLOUD) {
                    MultiplayerOnlineSection(
                        lobbyState = lobbyState,
                        saveSlots = saveSlots,
                        onAuthUserChanged = onAuthUserChanged,
                        onCreateOnlineServer = onCreateOnlineServer,
                        onEnterHostedWorld = onEnterHostedWorld,
                        onJoinOnlineByCode = onJoinOnlineByCode,
                        onLeaveLobby = onLeaveLobby
                    )
                } else {
                // LOCAL WIFI SECTION
                if (lobbyState.role == MultiplayerRole.HOST && lobbyState.isRoomOpen && !lobbyState.isOnlineSession) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1F4D3F),
                        tonalElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color(0xFF70F5A0))
                                Text(
                                    text = "Комната Wi-Fi открыта (${lobbyState.roster.size}/${LanProtocol.MAX_PLAYERS})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "IP для друзей: ${lobbyState.hostIpDisplay}  •  Порт: ${lobbyState.hostPort}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE0FFF2)
                            )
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
                                Text("Войти в общий мир", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            OutlinedButton(
                                onClick = onLeaveLobby,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Закрыть комнату", color = Color.White)
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFF2B6E57))
                                Text("Создать мир по Wi-Fi (Хост)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            Text(
                                text = "Выберите сохранённый слот или создайте новый мир для игры в одной Wi-Fi сети.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = lanSelectedSlotId == null,
                                    onClick = { lanSelectedSlotId = null },
                                    label = { Text("Новый мир") }
                                )
                                saveSlots.forEach { slot ->
                                    FilterChip(
                                        selected = lanSelectedSlotId == slot.slotId,
                                        onClick = { lanSelectedSlotId = slot.slotId },
                                        label = { Text("${slot.slotName} (Ур.${slot.level})") }
                                    )
                                }
                            }
                            if (lanSelectedSlotId == null) {
                                OutlinedTextField(
                                    value = lanNewWorldName,
                                    onValueChange = { lanNewWorldName = it.take(24) },
                                    label = { Text("Название слота") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = lanNewWorldSeed,
                                    onValueChange = { lanNewWorldSeed = it.take(32) },
                                    label = { Text("Сид мира (число, слово или пусто)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Button(
                                onClick = {
                                    onCreateLanRoom(
                                        lanSelectedSlotId != null,
                                        lanSelectedSlotId,
                                        lanNewWorldName,
                                        lanNewWorldSeed
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mp_host_saved_button")
                            ) {
                                Text(if (lanSelectedSlotId != null) "Открыть выбранный мир" else "Создать новый общий мир")
                            }
                        }
                    }

                    // LAN Discovery Section
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Комнаты по Wi-Fi", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                }
                                IconButton(onClick = onStartDiscovery, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Обновить список")
                                }
                            }
                            if (lobbyState.discoveredRooms.isEmpty()) {
                                Text(
                                    text = if (lobbyState.isConnecting) "Подключение к серверу..." else "Ищем комнаты в локальной сети... Попросите друга создать мир или введите IP вручную.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                lobbyState.discoveredRooms.forEach { room ->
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
                                                Text("Мир: ${room.hostName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                                Text(
                                                    text = "${room.hostIp}:${room.tcpPort} • Игроков ${room.playerCount}/${room.maxPlayers}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Button(
                                                onClick = { onJoinLanRoom(room.hostIp, room.tcpPort) },
                                                enabled = room.playerCount < room.maxPlayers && !lobbyState.isConnecting,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Войти")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Manual IP:Port Section
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Подключение по IP-адресу", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = ipInput,
                                    onValueChange = { ipInput = it },
                                    label = { Text("IP хоста") },
                                    singleLine = true,
                                    modifier = Modifier.weight(2f).testTag("mp_ip_field")
                                )
                                OutlinedTextField(
                                    value = portInput,
                                    onValueChange = { portInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                    label = { Text("Порт") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("mp_port_field")
                                )
                            }
                            Button(
                                onClick = {
                                    val parsedPort = portInput.toIntOrNull() ?: LanProtocol.DEFAULT_TCP_PORT
                                    onJoinLanRoom(ipInput.trim(), parsedPort)
                                },
                                enabled = !lobbyState.isConnecting && ipInput.isNotBlank(),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_join_ip_button")
                            ) {
                                Text(if (lobbyState.isConnecting) "Подключение..." else "Подключиться по IP")
                            }
                        }
                    }
                }
            }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        modeTabsBlock()
                        profileCardBlock()
                    }
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        roomsSectionBlock()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    modeTabsBlock()
                    profileCardBlock()
                    roomsSectionBlock()
                }
            }
        }
    }
}

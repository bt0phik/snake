package com.example.survival.multiplayer

import com.example.survival.model.MultiplayerRole

object LanProtocol {
    const val DISCOVERY_UDP_PORT = 45678
    const val DEFAULT_TCP_PORT = 45679
    const val MAX_PLAYERS = 4
    const val HEARTBEAT_INTERVAL_MS = 1500L
    const val CLIENT_TIMEOUT_MS = 6500L

    val PRESET_PLAYER_COLORS: List<Int> = listOf(
        0xFF47B581.toInt(), // Mint
        0xFF4FB3E8.toInt(), // Sky Blue
        0xFFE86F52.toInt(), // Coral Orange
        0xFF9F6BFF.toInt(), // Amethyst
        0xFFF5BE3B.toInt(), // Amber Gold
        0xFFE84F8A.toInt(), // Sakura Pink
        0xFF36D9C6.toInt(), // Teal
        0xFF9BE34B.toInt()  // Lime Neon
    )
}

data class DiscoveredLanRoom(
    val roomId: String,
    val hostName: String,
    val hostIp: String,
    val tcpPort: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val seed: Long,
    val lastSeenMs: Long
)

data class LobbyPlayerSummary(
    val playerId: String,
    val name: String,
    val colorArgb: Int,
    val isHost: Boolean
)

enum class MultiplayerMode {
    ONLINE_CLOUD,
    LOCAL_WIFI
}

data class MultiplayerLobbyState(
    val mode: MultiplayerMode = MultiplayerMode.ONLINE_CLOUD,
    val role: MultiplayerRole = MultiplayerRole.SOLO,
    val playerId: String = "",
    val playerName: String = "Игрок",
    val selectedColorArgb: Int = LanProtocol.PRESET_PLAYER_COLORS.first(),
    val isRoomOpen: Boolean = false,
    val isScanning: Boolean = false,
    val isConnecting: Boolean = false,
    val hostIpDisplay: String = "127.0.0.1",
    val hostPort: Int = LanProtocol.DEFAULT_TCP_PORT,
    val discoveredRooms: List<DiscoveredLanRoom> = emptyList(),
    val roster: List<LobbyPlayerSummary> = emptyList(),
    val onlineRoomCode: String = "",
    val onlineRoomName: String = "",
    val onlinePublicRoom: Boolean = true,
    val isOnlineSession: Boolean = false,
    val onlineServers: List<OnlineRoomSummary> = emptyList(),
    val isSignedIn: Boolean = false,
    val signedInEmail: String? = null,
    val signedInUid: String? = null,
    val statusText: String? = null,
    val errorText: String? = null
)

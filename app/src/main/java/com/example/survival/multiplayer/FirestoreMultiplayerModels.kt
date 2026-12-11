package com.example.survival.multiplayer

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OnlineRoomDoc(
    @DocumentId val docId: String = "",
    val roomCode: String = "",
    val roomName: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val seed: Long = 0L,
    val publicRoom: Boolean = true,
    val active: Boolean = true,
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val rosterJson: String = "[]",
    val worldSnapshotJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomPlayerDoc(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val playerId: String = "",
    val name: String = "",
    val colorArgb: Long = 0L,
    val payloadJson: String = "{}",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomEventDoc(
    @DocumentId val docId: String = "",
    val senderUid: String = "",
    val targetUid: String = "",
    val eventType: String = "",
    val payloadJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class OnlineRoomSummary(
    val roomCode: String,
    val roomName: String,
    val hostName: String,
    val hostUid: String,
    val playerCount: Int,
    val maxPlayers: Int,
    val seed: Long,
    val publicRoom: Boolean
)

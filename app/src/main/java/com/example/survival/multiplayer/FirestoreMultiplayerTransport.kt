package com.example.survival.multiplayer

import android.content.Context
import com.example.R
import com.example.survival.model.RemotePlayerState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class FirestoreMultiplayerTransport(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private var roomListener: ListenerRegistration? = null
    private var playersListener: ListenerRegistration? = null
    private var eventsListener: ListenerRegistration? = null
    private val processedEventIds = HashSet<String>(256)

    private fun requireUid(): String =
        auth.currentUser?.uid ?: error("Необходимо войти через Google для онлайн-мультиплеера.")

    fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val r = java.security.SecureRandom()
        return buildString(6) {
            repeat(6) { append(alphabet[r.nextInt(alphabet.length)]) }
        }
    }

    fun observePublicRooms(): Flow<List<OnlineRoomSummary>> =
        db.collection("online_rooms")
            .whereEqualTo("active", true)
            .whereEqualTo("publicRoom", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    OnlineRoomDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { doc ->
                    OnlineRoomSummary(
                        roomCode = doc.roomCode.ifBlank { doc.docId },
                        roomName = doc.roomName.ifBlank { "Сервер ${doc.hostName}" },
                        hostName = doc.hostName.ifBlank { "Хост" },
                        hostUid = doc.hostUid,
                        playerCount = doc.memberUids.size.coerceAtLeast(1),
                        maxPlayers = doc.maxPlayers.toInt().coerceIn(2, 4),
                        seed = doc.seed,
                        publicRoom = doc.publicRoom
                    )
                }.sortedBy { it.roomName }
            }

    suspend fun createOnlineRoom(
        roomCode: String,
        roomName: String,
        hostName: String,
        seed: Long,
        publicRoom: Boolean,
        rosterJson: String,
        worldSnapshotJson: String
    ): Result<String> = try {
        val uid = requireUid()
        val cleanCode = roomCode.trim().uppercase().take(12).ifEmpty { generateRoomCode() }
        val cleanRoomName = roomName.trim().take(36).ifEmpty { "Мир $hostName" }
        val cleanHostName = hostName.trim().take(24).ifEmpty { "Хост" }

        val payload = hashMapOf<String, Any>(
            "roomCode" to cleanCode,
            "roomName" to cleanRoomName,
            "hostUid" to uid,
            "hostName" to cleanHostName,
            "seed" to seed,
            "publicRoom" to publicRoom,
            "active" to true,
            "maxPlayers" to 4L,
            "memberUids" to listOf(uid),
            "rosterJson" to rosterJson,
            "worldSnapshotJson" to worldSnapshotJson,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("online_rooms").document(cleanCode).set(payload).await()
        Result.success(cleanCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "online_rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun updateHostRoomSnapshot(
        roomCode: String,
        rosterJson: String,
        worldSnapshotJson: String? = null,
        active: Boolean = true
    ): Result<Unit> = try {
        requireUid()
        val updates = hashMapOf<String, Any>(
            "rosterJson" to rosterJson,
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (worldSnapshotJson != null) {
            updates["worldSnapshotJson"] = worldSnapshotJson
        }
        db.collection("online_rooms").document(roomCode).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "online_rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun closeHostRoom(roomCode: String): Result<Unit> = try {
        if (auth.currentUser == null || roomCode.isBlank()) return Result.success(Unit)
        db.collection("online_rooms").document(roomCode).update(
            mapOf(
                "active" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "online_rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun joinOnlineRoomByCode(roomCode: String): Result<OnlineRoomDoc> = try {
        val uid = requireUid()
        val cleanCode = roomCode.trim().uppercase()
        require(cleanCode.length >= 4) { "Введите корректный код комнаты" }
        val docRef = db.collection("online_rooms").document(cleanCode)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            return Result.failure(IllegalStateException("Сервер с кодом $cleanCode не найден"))
        }
        val room = snap.toObject(
            OnlineRoomDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: return Result.failure(IllegalStateException("Ошибка чтения данных сервера"))

        if (!room.active) {
            return Result.failure(IllegalStateException("Этот сервер уже закрыт хостом"))
        }
        if (uid !in room.memberUids) {
            if (room.memberUids.size >= room.maxPlayers.toInt()) {
                return Result.failure(IllegalStateException("Сервер заполнен (максимум ${room.maxPlayers} игрока)"))
            }
            val nextMembers = room.memberUids + uid
            docRef.update(
                mapOf(
                    "memberUids" to nextMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(room.copy(memberUids = nextMembers))
        } else {
            Result.success(room)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "online_rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun leaveOnlineRoom(roomCode: String) {
        val uid = auth.currentUser?.uid ?: return
        if (roomCode.isBlank()) return
        try {
            val docRef = db.collection("online_rooms").document(roomCode)
            val snap = docRef.get().await()
            val room = snap.toObject(OnlineRoomDoc::class.java)
            if (room != null) {
                if (room.hostUid == uid) {
                    docRef.update(
                        mapOf(
                            "active" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (uid in room.memberUids) {
                    docRef.update(
                        mapOf(
                            "memberUids" to room.memberUids.filter { it != uid },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    runCatching { docRef.collection("players").document(uid).delete().await() }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "online_rooms/$roomCode")
        }
    }

    suspend fun upsertLocalPlayerState(roomCode: String, state: RemotePlayerState): Result<Unit> = try {
        val uid = requireUid()
        if (roomCode.isBlank()) return Result.success(Unit)
        val encodedJson = MultiplayerCodec.encodePlayerState(state).toString()
        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "playerId" to state.playerId,
            "name" to state.name.take(24).ifBlank { "Игрок" },
            "colorArgb" to state.colorArgb.toLong(),
            "payloadJson" to encodedJson,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("online_rooms").document(roomCode)
            .collection("players").document(uid)
            .set(data)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "online_rooms/$roomCode/players")
        Result.failure(e)
    }

    suspend fun sendRoomEvent(
        roomCode: String,
        targetUid: String = "",
        eventType: String,
        payload: JSONObject
    ): Result<Unit> = try {
        val uid = requireUid()
        if (roomCode.isBlank()) return Result.success(Unit)
        val data = hashMapOf<String, Any>(
            "senderUid" to uid,
            "targetUid" to targetUid,
            "eventType" to eventType.take(32),
            "payloadJson" to payload.toString(),
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("online_rooms").document(roomCode)
            .collection("events")
            .add(data)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "online_rooms/$roomCode/events")
        Result.failure(e)
    }

    fun attachRoomListeners(
        roomCode: String,
        skipInitialEvents: Boolean,
        onRoomUpdated: (OnlineRoomDoc) -> Unit,
        onPlayersUpdated: (List<RoomPlayerDoc>) -> Unit,
        onEventReceived: (RoomEventDoc) -> Unit,
        onError: (String) -> Unit
    ) {
        detachRoomListeners()
        processedEventIds.clear()
        val roomRef = db.collection("online_rooms").document(roomCode)

        roomListener = roomRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, roomRef.path)
                onError(error.localizedMessage ?: "Ошибка синхронизации сервера")
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                snapshot.toObject(
                    OnlineRoomDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let(onRoomUpdated)
            }
        }

        playersListener = roomRef.collection("players").addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "${roomRef.path}/players")
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.toObjects(
                    RoomPlayerDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                onPlayersUpdated(list)
            }
        }

        var isFirstEventSnapshot = skipInitialEvents
        eventsListener = roomRef.collection("events")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "${roomRef.path}/events")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                if (isFirstEventSnapshot) {
                    isFirstEventSnapshot = false
                    snapshot.documents.forEach { processedEventIds.add(it.id) }
                    return@addSnapshotListener
                }
                for (change in snapshot.documentChanges) {
                    if (change.type == DocumentChange.Type.ADDED) {
                        val docId = change.document.id
                        if (processedEventIds.add(docId)) {
                            change.document.toObject(
                                RoomEventDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ).let(onEventReceived)
                        }
                    }
                }
            }
    }

    fun detachRoomListeners() {
        roomListener?.remove()
        roomListener = null
        playersListener?.remove()
        playersListener = null
        eventsListener?.remove()
        eventsListener = null
        processedEventIds.clear()
    }
}

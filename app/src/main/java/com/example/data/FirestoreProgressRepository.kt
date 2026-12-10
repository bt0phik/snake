package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.model.AppleType
import com.example.model.AudioSettings
import com.example.model.BiomeType
import com.example.model.PlayerProgress
import com.example.model.RunSummary
import com.example.model.SnakeSkin
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserProgressDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Игрок",
    val highScore: Long = 0L,
    val totalApplesCollected: Long = 0L,
    val bestLength: Long = 4L,
    val totalRuns: Long = 0L,
    val selectedSkinId: String = SnakeSkin.MINT.id,
    val unlockedBiomes: List<String> = listOf(BiomeType.GREEN_PLAINS.id),
    val redApples: Long = 0L,
    val goldenApples: Long = 0L,
    val purpleApples: Long = 0L,
    val blueApples: Long = 0L,
    val rainbowApples: Long = 0L,
    val discoveredSecrets: List<String> = emptyList(),
    val completedQuests: List<String> = emptyList(),
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicVolume: Double = 0.55,
    val sfxVolume: Double = 0.75,
    val showTouchDpad: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toPlayerProgress(): PlayerProgress {
        val counts = buildMap {
            if (redApples > 0) put(AppleType.RED.id, redApples.toInt())
            if (goldenApples > 0) put(AppleType.GOLDEN.id, goldenApples.toInt())
            if (purpleApples > 0) put(AppleType.PURPLE.id, purpleApples.toInt())
            if (blueApples > 0) put(AppleType.BLUE.id, blueApples.toInt())
            if (rainbowApples > 0) put(AppleType.RAINBOW.id, rainbowApples.toInt())
        }
        return PlayerProgress(
            highScore = highScore.toInt().coerceAtLeast(0),
            totalApplesCollected = totalApplesCollected.toInt().coerceAtLeast(0),
            bestLength = bestLength.toInt().coerceAtLeast(4),
            totalRuns = totalRuns.toInt().coerceAtLeast(0),
            selectedSkinId = selectedSkinId.ifBlank { SnakeSkin.MINT.id },
            unlockedBiomes = (unlockedBiomes.toSet() + BiomeType.GREEN_PLAINS.id),
            appleCollectionCounts = counts,
            discoveredSecrets = discoveredSecrets.toSet(),
            completedQuests = completedQuests.toSet()
        )
    }

    fun toAudioSettings(): AudioSettings = AudioSettings(
        musicEnabled = musicEnabled,
        sfxEnabled = sfxEnabled,
        musicVolume = musicVolume.toFloat().coerceIn(0f, 1f),
        sfxVolume = sfxVolume.toFloat().coerceIn(0f, 1f),
        showTouchDpad = showTouchDpad
    )
}

@Keep
@IgnoreExtraProperties
data class GameRunDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val score: Long = 0L,
    val length: Long = 4L,
    val applesCollected: Long = 0L,
    val biomesVisited: Long = 1L,
    val secretsFound: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

class FirestoreProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProgress(userId: String): Flow<UserProgressDoc?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProgressDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecentRuns(userId: String): Flow<List<GameRunDoc>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/runs"
        emitAll(
            db.collection("users").document(uid).collection("runs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GameRunDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Игрок" }.take(80)
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "highScore" to 0L,
                    "totalApplesCollected" to 0L,
                    "bestLength" to 4L,
                    "totalRuns" to 0L,
                    "selectedSkinId" to SnakeSkin.MINT.id,
                    "unlockedBiomes" to listOf(BiomeType.GREEN_PLAINS.id),
                    "redApples" to 0L,
                    "goldenApples" to 0L,
                    "purpleApples" to 0L,
                    "blueApples" to 0L,
                    "rainbowApples" to 0L,
                    "discoveredSecrets" to emptyList<String>(),
                    "completedQuests" to emptyList<String>(),
                    "musicEnabled" to true,
                    "sfxEnabled" to true,
                    "musicVolume" to 0.55,
                    "sfxVolume" to 0.75,
                    "showTouchDpad" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val existingName = existing.getString("displayName").orEmpty()
                if (safeName != "Игрок" && existingName != safeName) {
                    docRef.update(
                        mapOf(
                            "displayName" to safeName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordAppleCollected(
        userId: String,
        appleType: AppleType,
        highScore: Int,
        bestLength: Int
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val appleField = when (appleType) {
                AppleType.RED -> "redApples"
                AppleType.GOLDEN -> "goldenApples"
                AppleType.PURPLE -> "purpleApples"
                AppleType.BLUE -> "blueApples"
                AppleType.RAINBOW -> "rainbowApples"
            }
            docRef.update(
                mapOf(
                    "totalApplesCollected" to FieldValue.increment(1L),
                    appleField to FieldValue.increment(1L),
                    "highScore" to highScore.coerceIn(0, 100_000_000).toLong(),
                    "bestLength" to bestLength.coerceIn(4, 1_000_000).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordUnlocks(
        userId: String,
        unlockedBiomes: Set<String>,
        discoveredSecrets: Set<String>,
        completedQuests: Set<String>,
        highScore: Int,
        bestLength: Int
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "unlockedBiomes" to unlockedBiomes.take(12),
                    "discoveredSecrets" to discoveredSecrets.take(24),
                    "completedQuests" to completedQuests.take(24),
                    "highScore" to highScore.coerceIn(0, 100_000_000).toLong(),
                    "bestLength" to bestLength.coerceIn(4, 1_000_000).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordRunFinished(
        userId: String,
        summary: RunSummary,
        newHighScore: Int,
        newBestLength: Int
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "highScore" to newHighScore.coerceIn(0, 100_000_000).toLong(),
                    "bestLength" to newBestLength.coerceIn(4, 1_000_000).toLong(),
                    "totalRuns" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val runRef = userRef.collection("runs").document()
            docPath = runRef.path
            val runPayload = mapOf(
                "userId" to uid,
                "score" to summary.score.coerceIn(0, 100_000_000).toLong(),
                "length" to summary.length.coerceIn(4, 1_000_000).toLong(),
                "applesCollected" to summary.applesCollected.coerceIn(0, 1_000_000).toLong(),
                "biomesVisited" to summary.biomesVisitedCount.coerceIn(0, 12).toLong(),
                "secretsFound" to summary.secretsFoundInRun.coerceIn(0, 1000).toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            runRef.set(runPayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun selectSkin(userId: String, skinId: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeSkin = skinId.trim().take(40).ifBlank { SnakeSkin.MINT.id }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "selectedSkinId" to safeSkin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAudioSettings(userId: String, settings: AudioSettings): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "musicEnabled" to settings.musicEnabled,
                    "sfxEnabled" to settings.sfxEnabled,
                    "musicVolume" to settings.musicVolume.toDouble().coerceIn(0.0, 1.0),
                    "sfxVolume" to settings.sfxVolume.toDouble().coerceIn(0.0, 1.0),
                    "showTouchDpad" to settings.showTouchDpad,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}

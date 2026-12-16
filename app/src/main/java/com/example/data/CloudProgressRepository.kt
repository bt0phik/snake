package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.model.AudioSettings
import com.example.model.BiomeType
import com.example.model.GameQuests
import com.example.model.PlayerProgress
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import com.example.survival.data.SurvivalRepository
import com.example.survival.multiplayer.OperationType
import com.example.survival.multiplayer.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val displayName: String = "Игрок",
    val highScore: Int = 0,
    val bestLength: Int = 4,
    val totalApples: Int = 0,
    val unlockedBiomesCount: Int = 1,
    val unlockedSkinsCount: Int = 1,
    val selectedSkinId: String = SnakeSkin.MINT.id,
    val survivalMaxLevel: Int = 1,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSyncSummary(
    val syncedAtMs: Long = 0L,
    val restoredSurvivalWorlds: Int = 0,
    val uploadedSurvivalWorlds: Int = 0,
    val cloudUpdated: Boolean = false
)

fun mergeCloudProgressMonotonic(
    local: PlayerProgress,
    cloud: PlayerProgress
): PlayerProgress {
    val appleUnion = LinkedHashMap<String, Int>(local.appleCollectionCounts.size + cloud.appleCollectionCounts.size)
    local.appleCollectionCounts.forEach { (k, v) ->
        if (v > 0) appleUnion[k] = v
    }
    cloud.appleCollectionCounts.forEach { (k, v) ->
        if (v > 0) appleUnion[k] = maxOf(appleUnion[k] ?: 0, v)
    }

    val mergedQuests = local.completedQuests + cloud.completedQuests
    val questRewardSkins = mergedQuests.mapNotNull { qId ->
        GameQuests.all.firstOrNull { it.id == qId }?.rewardSkin?.id
    }.toSet()

    val isLocalFresh = local.totalRuns == 0 && local.highScore == 0 && local.totalApplesCollected == 0
    val chosenSkinId = if (isLocalFresh && cloud.selectedSkinId.isNotBlank()) {
        cloud.selectedSkinId
    } else {
        local.selectedSkinId.ifBlank { cloud.selectedSkinId.ifBlank { SnakeSkin.MINT.id } }
    }
    val chosenStyle = if (isLocalFresh && cloud.selectedSkinStyle.isNotBlank()) {
        cloud.selectedSkinStyle
    } else {
        local.selectedSkinStyle.ifBlank { cloud.selectedSkinStyle.ifBlank { SnakeRenderStyle.SEGMENTED.id } }
    }

    return PlayerProgress(
        highScore = maxOf(local.highScore, cloud.highScore).coerceAtLeast(0),
        totalApplesCollected = maxOf(local.totalApplesCollected, cloud.totalApplesCollected).coerceAtLeast(0),
        bestLength = maxOf(local.bestLength, cloud.bestLength).coerceAtLeast(4),
        totalRuns = maxOf(local.totalRuns, cloud.totalRuns).coerceAtLeast(0),
        selectedSkinId = chosenSkinId,
        selectedSkinStyle = chosenStyle,
        unlockedBiomes = local.unlockedBiomes + cloud.unlockedBiomes + BiomeType.GREEN_PLAINS.id,
        appleCollectionCounts = appleUnion,
        discoveredSecrets = local.discoveredSecrets + cloud.discoveredSecrets,
        completedQuests = mergedQuests,
        unlockedSpecialSkins = local.unlockedSpecialSkins + cloud.unlockedSpecialSkins + questRewardSkins
    )
}

class CloudProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun currentUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    fun currentDisplayName(fallback: String = "Игрок"): String {
        val user = auth.currentUser
        val name = user?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user?.email?.substringBefore('@')?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallback
        return name.take(32).ifBlank { "Игрок" }
    }

    private fun requireUid(): String =
        currentUid() ?: error("Необходимо войти через Google для облачных сохранений.")

    fun observeLeaderboard(limit: Int = 50): Flow<Result<List<LeaderboardEntry>>> =
        db.collection("leaderboard")
            .whereGreaterThanOrEqualTo("highScore", 0)
            .orderBy("highScore", Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .snapshots()
            .map { snap ->
                val list = snap.documents.mapNotNull { parseLeaderboardDoc(it) }
                Result.success(list)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, "leaderboard")
                emit(Result.failure(e))
            }

    suspend fun fetchLeaderboard(limit: Int = 50): Result<List<LeaderboardEntry>> = try {
        requireUid()
        val snap = db.collection("leaderboard")
            .whereGreaterThanOrEqualTo("highScore", 0)
            .orderBy("highScore", Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .get()
            .await()
        Result.success(snap.documents.mapNotNull { parseLeaderboardDoc(it) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "leaderboard")
        Result.failure(e)
    }

    private fun parseLeaderboardDoc(doc: DocumentSnapshot): LeaderboardEntry? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val uid = (data["uid"] as? String)?.takeIf { it.isNotBlank() } ?: doc.id
        return LeaderboardEntry(
            docId = doc.id,
            uid = uid,
            displayName = ((data["displayName"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: "Игрок").take(32),
            highScore = ((data["highScore"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            bestLength = ((data["bestLength"] as? Number)?.toInt() ?: 4).coerceAtLeast(4),
            totalApples = ((data["totalApples"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            unlockedBiomesCount = ((data["unlockedBiomesCount"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
            unlockedSkinsCount = ((data["unlockedSkinsCount"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
            selectedSkinId = (data["selectedSkinId"] as? String)?.takeIf { it.isNotBlank() } ?: SnakeSkin.MINT.id,
            survivalMaxLevel = ((data["survivalMaxLevel"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
            updatedAt = data["updatedAt"] as? Timestamp
        )
    }

    suspend fun publishLeaderboardEntry(
        progress: PlayerProgress,
        survivalMaxLevel: Int,
        customName: String? = null
    ): Result<Unit> = try {
        val uid = requireUid()
        val unlockedSkins = SnakeSkin.entries.count { progress.isSkinUnlocked(it) }.coerceAtLeast(1)
        val payload = hashMapOf<String, Any>(
            "uid" to uid,
            "displayName" to (customName?.trim()?.takeIf { it.isNotEmpty() } ?: currentDisplayName()).take(32),
            "highScore" to progress.highScore.coerceAtLeast(0).toLong(),
            "bestLength" to progress.bestLength.coerceAtLeast(4).toLong(),
            "totalApples" to progress.totalApplesCollected.coerceAtLeast(0).toLong(),
            "unlockedBiomesCount" to progress.unlockedBiomes.size.coerceAtLeast(1).toLong(),
            "unlockedSkinsCount" to unlockedSkins.toLong(),
            "selectedSkinId" to progress.selectedSkinId.take(40).ifBlank { SnakeSkin.MINT.id },
            "survivalMaxLevel" to survivalMaxLevel.coerceAtLeast(1).toLong(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("leaderboard").document(uid).set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "leaderboard/${currentUid() ?: ""}")
        Result.failure(e)
    }

    suspend fun syncAllProgress(
        localProgressRepo: LocalProgressRepository,
        survivalRepo: SurvivalRepository,
        customDisplayName: String? = null
    ): Result<CloudSyncSummary> = try {
        val uid = requireUid()
        val localSnapshot = localProgressRepo.getSnapshotOnce()
        val classicDocRef = db.collection("users")
            .document(uid)
            .collection("cloud_saves")
            .document("classic_progress")

        val cloudClassicSnap = classicDocRef.get().await()
        val cloudPair = parseCloudClassicDoc(cloudClassicSnap)
        val mergedProgress = if (cloudPair != null) {
            mergeCloudProgressMonotonic(localSnapshot.progress, cloudPair.first)
        } else {
            localSnapshot.progress
        }
        val mergedSettings = if (cloudPair?.second != null && localSnapshot.progress.totalRuns == 0 && localSnapshot.progress.highScore == 0) {
            cloudPair.second!!
        } else {
            localSnapshot.audioSettings
        }

        if (cloudPair != null) {
            localProgressRepo.applyMergedCloudProgress(mergedProgress, mergedSettings)
        }

        val appleJsonObj = JSONObject()
        mergedProgress.appleCollectionCounts.forEach { (k, v) ->
            if (v > 0) appleJsonObj.put(k, v)
        }
        val settingsJsonObj = JSONObject().apply {
            put("musicEnabled", mergedSettings.musicEnabled)
            put("sfxEnabled", mergedSettings.sfxEnabled)
            put("musicVolume", mergedSettings.musicVolume.toDouble())
            put("sfxVolume", mergedSettings.sfxVolume.toDouble())
            put("showTouchDpad", mergedSettings.showTouchDpad)
            put("controlMode", mergedSettings.controlMode)
            put("graphicsQuality", mergedSettings.graphicsQuality)
            put("language", mergedSettings.language)
            put("showHudHints", mergedSettings.showHudHints)
            put("menuSnakeCount", mergedSettings.menuSnakeCount)
            put("classicNoWalls", mergedSettings.classicNoWalls)
        }

        val classicPayload = hashMapOf<String, Any>(
            "uid" to uid,
            "highScore" to mergedProgress.highScore.coerceAtLeast(0).toLong(),
            "totalApplesCollected" to mergedProgress.totalApplesCollected.coerceAtLeast(0).toLong(),
            "bestLength" to mergedProgress.bestLength.coerceAtLeast(4).toLong(),
            "totalRuns" to mergedProgress.totalRuns.coerceAtLeast(0).toLong(),
            "selectedSkinId" to mergedProgress.selectedSkinId.take(40).ifBlank { SnakeSkin.MINT.id },
            "selectedSkinStyle" to mergedProgress.selectedSkinStyle.take(24).ifBlank { SnakeRenderStyle.SEGMENTED.id },
            "unlockedBiomesCsv" to mergedProgress.unlockedBiomes.joinToString(",").take(4096),
            "appleCountsJson" to appleJsonObj.toString().take(8192),
            "discoveredSecretsCsv" to mergedProgress.discoveredSecrets.joinToString(",").take(8192),
            "completedQuestsCsv" to mergedProgress.completedQuests.joinToString(",").take(8192),
            "unlockedSpecialSkinsCsv" to mergedProgress.unlockedSpecialSkins.joinToString(",").take(8192),
            "settingsJson" to settingsJsonObj.toString().take(4096),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        classicDocRef.set(classicPayload).await()

        // Sync Survival world slots both ways (never overwriting higher/newer worlds)
        val worldsCollection = db.collection("users").document(uid).collection("survival_worlds")
        val cloudWorldSnaps = worldsCollection.get().await()
        val localSlots = survivalRepo.getAllSlotsRaw()
        val localByKey = LinkedHashMap<String, SurvivalSlotEntity>()
        localSlots.forEach { slot ->
            val key = survivalWorldKey(slot.seed, slot.slotName)
            localByKey[key] = slot
        }

        var restoredWorlds = 0
        var uploadedWorlds = 0
        val cloudByKey = HashMap<String, Pair<Int, Long>>()

        for (doc in cloudWorldSnaps.documents) {
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: continue
            val worldKey = (data["worldKey"] as? String)?.takeIf { it.isNotBlank() } ?: doc.id
            val slotName = ((data["slotName"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: "Мир").take(32)
            val seed = (data["seed"] as? Number)?.toLong() ?: 0L
            val level = ((data["level"] as? Number)?.toInt() ?: 1).coerceAtLeast(1)
            val updatedAtMs = ((data["updatedAtMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
            val statePayload = (data["statePayload"] as? String) ?: ""
            cloudByKey[worldKey] = level to updatedAtMs

            if (statePayload.isNotBlank()) {
                val restored = survivalRepo.restoreCloudSlotIfNewer(
                    slotName = slotName,
                    seed = seed,
                    level = level,
                    updatedAtMs = updatedAtMs,
                    statePayload = statePayload
                )
                if (restored) restoredWorlds++
            }
        }

        for ((worldKey, localSlot) in localByKey) {
            if (localSlot.stateJson.isBlank() || localSlot.stateJson.length > 850_000) continue
            val cloudMeta = cloudByKey[worldKey]
            val shouldUpload = cloudMeta == null ||
                localSlot.level > cloudMeta.first ||
                (localSlot.level == cloudMeta.first && localSlot.updatedAtMs > cloudMeta.second + 2_000L)
            if (shouldUpload) {
                val worldPayload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "worldKey" to worldKey,
                    "slotName" to localSlot.slotName.trim().take(32).ifBlank { "Мой мир" },
                    "seed" to localSlot.seed,
                    "level" to localSlot.level.coerceAtLeast(1).toLong(),
                    "updatedAtMs" to localSlot.updatedAtMs.coerceAtLeast(0L),
                    "statePayload" to localSlot.stateJson,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                worldsCollection.document(worldKey).set(worldPayload).await()
                uploadedWorlds++
            }
        }

        val maxSurvivalLevel = maxOf(
            survivalRepo.listSlots().maxOfOrNull { it.level } ?: 1,
            cloudByKey.values.maxOfOrNull { it.first } ?: 1
        )
        publishLeaderboardEntry(mergedProgress, maxSurvivalLevel, customDisplayName)

        Result.success(
            CloudSyncSummary(
                syncedAtMs = System.currentTimeMillis(),
                restoredSurvivalWorlds = restoredWorlds,
                uploadedSurvivalWorlds = uploadedWorlds,
                cloudUpdated = true
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${currentUid() ?: ""}/cloud_saves")
        Result.failure(e)
    }

    private fun survivalWorldKey(seed: Long, slotName: String): String {
        return if (seed != 0L) {
            "seed_$seed".take(64)
        } else {
            "legacy_${slotName.hashCode().toUInt().toString(16)}".take(64)
        }
    }

    private fun parseCloudClassicDoc(doc: DocumentSnapshot): Pair<PlayerProgress, AudioSettings?>? {
        if (!doc.exists()) return null
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val biomes = ((data["unlockedBiomesCsv"] as? String) ?: "")
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet() + BiomeType.GREEN_PLAINS.id
        val secrets = ((data["discoveredSecretsCsv"] as? String) ?: "")
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val quests = ((data["completedQuestsCsv"] as? String) ?: "")
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val specialSkins = ((data["unlockedSpecialSkinsCsv"] as? String) ?: "")
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        val appleMap = linkedMapOf<String, Int>()
        val appleJson = (data["appleCountsJson"] as? String).orEmpty()
        if (appleJson.isNotBlank()) {
            runCatching {
                val obj = JSONObject(appleJson)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optInt(k, 0)
                    if (v > 0) appleMap[k] = v
                }
            }
        }

        val settings = (data["settingsJson"] as? String)?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching {
                val obj = JSONObject(raw)
                AudioSettings(
                    musicEnabled = obj.optBoolean("musicEnabled", true),
                    sfxEnabled = obj.optBoolean("sfxEnabled", true),
                    musicVolume = obj.optDouble("musicVolume", 0.55).toFloat().coerceIn(0f, 1f),
                    sfxVolume = obj.optDouble("sfxVolume", 0.75).toFloat().coerceIn(0f, 1f),
                    showTouchDpad = obj.optBoolean("showTouchDpad", true),
                    controlMode = obj.optString("controlMode", "swipe").ifBlank { "swipe" },
                    graphicsQuality = obj.optString("graphicsQuality", "high").ifBlank { "high" },
                    language = obj.optString("language", "ru").ifBlank { "ru" },
                    showHudHints = obj.optBoolean("showHudHints", true),
                    menuSnakeCount = obj.optInt("menuSnakeCount", 5).coerceIn(0, 10),
                    classicNoWalls = obj.optBoolean("classicNoWalls", false)
                )
            }.getOrNull()
        }

        val progress = PlayerProgress(
            highScore = ((data["highScore"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            totalApplesCollected = ((data["totalApplesCollected"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            bestLength = ((data["bestLength"] as? Number)?.toInt() ?: 4).coerceAtLeast(4),
            totalRuns = ((data["totalRuns"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            selectedSkinId = (data["selectedSkinId"] as? String)?.takeIf { it.isNotBlank() } ?: SnakeSkin.MINT.id,
            selectedSkinStyle = (data["selectedSkinStyle"] as? String)?.takeIf { it.isNotBlank() } ?: SnakeRenderStyle.SEGMENTED.id,
            unlockedBiomes = biomes,
            appleCollectionCounts = appleMap,
            discoveredSecrets = secrets,
            completedQuests = quests,
            unlockedSpecialSkins = specialSkins
        )
        return progress to settings
    }
}

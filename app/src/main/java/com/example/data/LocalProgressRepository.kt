package com.example.data

import com.example.model.AppleType
import com.example.model.AudioSettings
import com.example.model.BiomeType
import com.example.model.PlayerProgress
import com.example.model.SnakeRenderStyle
import com.example.model.SnakeSkin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class LocalSaveSnapshot(
    val progress: PlayerProgress = PlayerProgress(),
    val audioSettings: AudioSettings = AudioSettings()
)

class LocalProgressRepository(private val dao: ProgressDao) {
    private val writeMutex = Mutex()

    fun observeProgress(): Flow<LocalSaveSnapshot> {
        return dao.observeProgress().map { entity ->
            if (entity == null) {
                LocalSaveSnapshot()
            } else {
                LocalSaveSnapshot(
                    progress = entity.toPlayerProgress(),
                    audioSettings = entity.toAudioSettings()
                )
            }
        }
    }

    suspend fun ensureInitialized() {
        writeMutex.withLock {
            if (dao.getProgressOnce() == null) {
                dao.upsertProgress(PlayerProgressEntity())
            }
        }
    }

    suspend fun recordAppleCollected(
        appleType: AppleType,
        highScore: Int,
        bestLength: Int
    ) {
        updateEntity { current ->
            val extraMap = parseExtraApples(current.extraApplesCsv)
            val isLegacyColumn = appleType == AppleType.RED ||
                appleType == AppleType.GOLDEN ||
                appleType == AppleType.PURPLE ||
                appleType == AppleType.BLUE ||
                appleType == AppleType.RAINBOW
            if (!isLegacyColumn) {
                extraMap[appleType.id] = (extraMap[appleType.id] ?: 0) + 1
            }

            current.copy(
                totalApplesCollected = current.totalApplesCollected + 1,
                redApples = current.redApples + if (appleType == AppleType.RED) 1 else 0,
                goldenApples = current.goldenApples + if (appleType == AppleType.GOLDEN) 1 else 0,
                purpleApples = current.purpleApples + if (appleType == AppleType.PURPLE) 1 else 0,
                blueApples = current.blueApples + if (appleType == AppleType.BLUE) 1 else 0,
                rainbowApples = current.rainbowApples + if (appleType == AppleType.RAINBOW) 1 else 0,
                extraApplesCsv = serializeExtraApples(extraMap),
                highScore = maxOf(current.highScore, highScore.coerceAtLeast(0)),
                bestLength = maxOf(current.bestLength, bestLength.coerceAtLeast(4))
            )
        }
    }

    suspend fun recordUnlocks(
        unlockedBiomes: Set<String>,
        discoveredSecrets: Set<String>,
        completedQuests: Set<String>,
        highScore: Int,
        bestLength: Int
    ) {
        updateEntity { current ->
            val existingBiomes = current.unlockedBiomesCsv.split(',').filter { it.isNotBlank() }.toSet()
            val existingSecrets = current.discoveredSecretsCsv.split(',').filter { it.isNotBlank() }.toSet()
            val existingQuests = current.completedQuestsCsv.split(',').filter { it.isNotBlank() }.toSet()
            current.copy(
                unlockedBiomesCsv = (existingBiomes + unlockedBiomes + BiomeType.GREEN_PLAINS.id).joinToString(","),
                discoveredSecretsCsv = (existingSecrets + discoveredSecrets).joinToString(","),
                completedQuestsCsv = (existingQuests + completedQuests).joinToString(","),
                highScore = maxOf(current.highScore, highScore.coerceAtLeast(0)),
                bestLength = maxOf(current.bestLength, bestLength.coerceAtLeast(4))
            )
        }
    }

    suspend fun recordRunFinished(
        newHighScore: Int,
        newBestLength: Int
    ) {
        updateEntity { current ->
            current.copy(
                highScore = maxOf(current.highScore, newHighScore.coerceAtLeast(0)),
                bestLength = maxOf(current.bestLength, newBestLength.coerceAtLeast(4)),
                totalRuns = current.totalRuns + 1
            )
        }
    }

    suspend fun selectSkin(skinId: String) {
        val safeSkin = skinId.trim().take(40).ifBlank { SnakeSkin.MINT.id }
        updateEntity { current ->
            current.copy(selectedSkinId = safeSkin)
        }
    }

    suspend fun selectSkinStyle(styleId: String) {
        val safeStyle = SnakeRenderStyle.fromId(styleId).id
        updateEntity { current ->
            current.copy(selectedSkinStyle = safeStyle)
        }
    }

    suspend fun unlockSpecialSkin(skinId: String) {
        val clean = skinId.trim()
        if (clean.isEmpty()) return
        updateEntity { current ->
            val existing = current.unlockedSpecialSkinsCsv
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            if (clean in existing) current
            else current.copy(unlockedSpecialSkinsCsv = (existing + clean).joinToString(","))
        }
    }

    suspend fun updateAudioSettings(settings: AudioSettings) {
        updateEntity { current ->
            current.copy(
                musicEnabled = settings.musicEnabled,
                sfxEnabled = settings.sfxEnabled,
                musicVolume = settings.musicVolume.coerceIn(0f, 1f),
                sfxVolume = settings.sfxVolume.coerceIn(0f, 1f),
                showTouchDpad = settings.showTouchDpad,
                controlMode = settings.controlMode.ifBlank { "swipe" },
                graphicsQuality = settings.graphicsQuality.ifBlank { "high" },
                language = settings.language.ifBlank { "ru" },
                showHudHints = settings.showHudHints,
                menuSnakeCount = settings.menuSnakeCount.coerceIn(0, 10),
                classicNoWalls = settings.classicNoWalls
            )
        }
    }

    suspend fun getSnapshotOnce(): LocalSaveSnapshot {
        val entity = dao.getProgressOnce() ?: return LocalSaveSnapshot()
        return LocalSaveSnapshot(
            progress = entity.toPlayerProgress(),
            audioSettings = entity.toAudioSettings()
        )
    }

    suspend fun applyMergedCloudProgress(
        merged: PlayerProgress,
        cloudSettings: AudioSettings? = null
    ) {
        updateEntity { current ->
            val extraMap = mutableMapOf<String, Int>()
            merged.appleCollectionCounts.forEach { (k, v) ->
                val isLegacy = k == AppleType.RED.id ||
                    k == AppleType.GOLDEN.id ||
                    k == AppleType.PURPLE.id ||
                    k == AppleType.BLUE.id ||
                    k == AppleType.RAINBOW.id
                if (!isLegacy && v > 0) extraMap[k] = v
            }
            val currentMap = current.toPlayerProgress().appleCollectionCounts
            val redCount = maxOf(current.redApples, merged.appleCollectionCounts[AppleType.RED.id] ?: 0)
            val goldCount = maxOf(current.goldenApples, merged.appleCollectionCounts[AppleType.GOLDEN.id] ?: 0)
            val purpleCount = maxOf(current.purpleApples, merged.appleCollectionCounts[AppleType.PURPLE.id] ?: 0)
            val blueCount = maxOf(current.blueApples, merged.appleCollectionCounts[AppleType.BLUE.id] ?: 0)
            val rainbowCount = maxOf(current.rainbowApples, merged.appleCollectionCounts[AppleType.RAINBOW.id] ?: 0)
            currentMap.forEach { (k, v) ->
                val isLegacy = k == AppleType.RED.id ||
                    k == AppleType.GOLDEN.id ||
                    k == AppleType.PURPLE.id ||
                    k == AppleType.BLUE.id ||
                    k == AppleType.RAINBOW.id
                if (!isLegacy && v > 0) {
                    extraMap[k] = maxOf(extraMap[k] ?: 0, v)
                }
            }

            val base = current.copy(
                highScore = maxOf(current.highScore, merged.highScore.coerceAtLeast(0)),
                totalApplesCollected = maxOf(current.totalApplesCollected, merged.totalApplesCollected.coerceAtLeast(0)),
                bestLength = maxOf(current.bestLength, merged.bestLength.coerceAtLeast(4)),
                totalRuns = maxOf(current.totalRuns, merged.totalRuns.coerceAtLeast(0)),
                selectedSkinId = merged.selectedSkinId.ifBlank { current.selectedSkinId },
                selectedSkinStyle = merged.selectedSkinStyle.ifBlank { current.selectedSkinStyle },
                unlockedBiomesCsv = (merged.unlockedBiomes + BiomeType.GREEN_PLAINS.id).joinToString(","),
                redApples = redCount,
                goldenApples = goldCount,
                purpleApples = purpleCount,
                blueApples = blueCount,
                rainbowApples = rainbowCount,
                extraApplesCsv = serializeExtraApples(extraMap),
                discoveredSecretsCsv = merged.discoveredSecrets.joinToString(","),
                completedQuestsCsv = merged.completedQuests.joinToString(","),
                unlockedSpecialSkinsCsv = merged.unlockedSpecialSkins.joinToString(",")
            )
            if (cloudSettings != null && current.totalRuns == 0 && current.highScore == 0) {
                base.copy(
                    musicEnabled = cloudSettings.musicEnabled,
                    sfxEnabled = cloudSettings.sfxEnabled,
                    musicVolume = cloudSettings.musicVolume.coerceIn(0f, 1f),
                    sfxVolume = cloudSettings.sfxVolume.coerceIn(0f, 1f),
                    showTouchDpad = cloudSettings.showTouchDpad,
                    controlMode = cloudSettings.controlMode.ifBlank { "swipe" },
                    graphicsQuality = cloudSettings.graphicsQuality.ifBlank { "high" },
                    language = cloudSettings.language.ifBlank { "ru" },
                    showHudHints = cloudSettings.showHudHints,
                    menuSnakeCount = cloudSettings.menuSnakeCount.coerceIn(0, 10),
                    classicNoWalls = cloudSettings.classicNoWalls
                )
            } else {
                base
            }
        }
    }

    private suspend fun updateEntity(transform: (PlayerProgressEntity) -> PlayerProgressEntity) {
        writeMutex.withLock {
            val current = dao.getProgressOnce() ?: PlayerProgressEntity()
            dao.upsertProgress(transform(current))
        }
    }

    private fun parseExtraApples(csv: String): MutableMap<String, Int> {
        val map = linkedMapOf<String, Int>()
        csv.split(',').forEach { pair ->
            val parts = pair.split(':')
            if (parts.size == 2) {
                val key = parts[0].trim()
                val value = parts[1].trim().toIntOrNull() ?: 0
                if (key.isNotEmpty() && value > 0) {
                    map[key] = value
                }
            }
        }
        return map
    }

    private fun serializeExtraApples(map: Map<String, Int>): String {
        return map.entries
            .filter { it.value > 0 }
            .joinToString(",") { "${it.key}:${it.value}" }
    }
}

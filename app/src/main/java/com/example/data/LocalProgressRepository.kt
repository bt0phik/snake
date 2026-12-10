package com.example.data

import com.example.model.AppleType
import com.example.model.AudioSettings
import com.example.model.BiomeType
import com.example.model.PlayerProgress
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
            current.copy(
                totalApplesCollected = current.totalApplesCollected + 1,
                redApples = current.redApples + if (appleType == AppleType.RED) 1 else 0,
                goldenApples = current.goldenApples + if (appleType == AppleType.GOLDEN) 1 else 0,
                purpleApples = current.purpleApples + if (appleType == AppleType.PURPLE) 1 else 0,
                blueApples = current.blueApples + if (appleType == AppleType.BLUE) 1 else 0,
                rainbowApples = current.rainbowApples + if (appleType == AppleType.RAINBOW) 1 else 0,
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

    suspend fun updateAudioSettings(settings: AudioSettings) {
        updateEntity { current ->
            current.copy(
                musicEnabled = settings.musicEnabled,
                sfxEnabled = settings.sfxEnabled,
                musicVolume = settings.musicVolume.coerceIn(0f, 1f),
                sfxVolume = settings.sfxVolume.coerceIn(0f, 1f),
                showTouchDpad = settings.showTouchDpad
            )
        }
    }

    private suspend fun updateEntity(transform: (PlayerProgressEntity) -> PlayerProgressEntity) {
        writeMutex.withLock {
            val current = dao.getProgressOnce() ?: PlayerProgressEntity()
            dao.upsertProgress(transform(current))
        }
    }
}

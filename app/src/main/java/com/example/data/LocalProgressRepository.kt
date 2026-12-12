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
                showHudHints = settings.showHudHints
            )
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

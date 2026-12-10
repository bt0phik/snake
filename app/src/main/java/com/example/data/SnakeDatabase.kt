package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.AppleType
import com.example.model.AudioSettings
import com.example.model.BiomeType
import com.example.model.PlayerProgress
import com.example.model.SnakeSkin
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_progress")
data class PlayerProgressEntity(
    @PrimaryKey val id: Int = 1,
    val highScore: Int = 0,
    val totalApplesCollected: Int = 0,
    val bestLength: Int = 4,
    val totalRuns: Int = 0,
    val selectedSkinId: String = SnakeSkin.MINT.id,
    val unlockedBiomesCsv: String = BiomeType.GREEN_PLAINS.id,
    val redApples: Int = 0,
    val goldenApples: Int = 0,
    val purpleApples: Int = 0,
    val blueApples: Int = 0,
    val rainbowApples: Int = 0,
    val discoveredSecretsCsv: String = "",
    val completedQuestsCsv: String = "",
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.75f,
    val showTouchDpad: Boolean = true
) {
    fun toPlayerProgress(): PlayerProgress {
        val counts = buildMap {
            if (redApples > 0) put(AppleType.RED.id, redApples)
            if (goldenApples > 0) put(AppleType.GOLDEN.id, goldenApples)
            if (purpleApples > 0) put(AppleType.PURPLE.id, purpleApples)
            if (blueApples > 0) put(AppleType.BLUE.id, blueApples)
            if (rainbowApples > 0) put(AppleType.RAINBOW.id, rainbowApples)
        }
        val biomes = unlockedBiomesCsv
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet() + BiomeType.GREEN_PLAINS.id
        val secrets = discoveredSecretsCsv
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val quests = completedQuestsCsv
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return PlayerProgress(
            highScore = highScore.coerceAtLeast(0),
            totalApplesCollected = totalApplesCollected.coerceAtLeast(0),
            bestLength = bestLength.coerceAtLeast(4),
            totalRuns = totalRuns.coerceAtLeast(0),
            selectedSkinId = selectedSkinId.ifBlank { SnakeSkin.MINT.id },
            unlockedBiomes = biomes,
            appleCollectionCounts = counts,
            discoveredSecrets = secrets,
            completedQuests = quests
        )
    }

    fun toAudioSettings(): AudioSettings = AudioSettings(
        musicEnabled = musicEnabled,
        sfxEnabled = sfxEnabled,
        musicVolume = musicVolume.coerceIn(0f, 1f),
        sfxVolume = sfxVolume.coerceIn(0f, 1f),
        showTouchDpad = showTouchDpad
    )
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM player_progress WHERE id = 1")
    fun observeProgress(): Flow<PlayerProgressEntity?>

    @Query("SELECT * FROM player_progress WHERE id = 1")
    suspend fun getProgressOnce(): PlayerProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: PlayerProgressEntity)
}

@Database(entities = [PlayerProgressEntity::class], version = 1, exportSchema = false)
abstract class SnakeDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao

    companion object {
        @Volatile
        private var INSTANCE: SnakeDatabase? = null

        fun getInstance(context: Context): SnakeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SnakeDatabase::class.java,
                    "snake_world.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

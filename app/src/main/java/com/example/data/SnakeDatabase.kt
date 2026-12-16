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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.AppleType
import com.example.model.AudioSettings
import com.example.model.BiomeType
import com.example.model.PlayerProgress
import com.example.model.SnakeRenderStyle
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
    val selectedSkinStyle: String = SnakeRenderStyle.SEGMENTED.id,
    val unlockedBiomesCsv: String = BiomeType.GREEN_PLAINS.id,
    val redApples: Int = 0,
    val goldenApples: Int = 0,
    val purpleApples: Int = 0,
    val blueApples: Int = 0,
    val rainbowApples: Int = 0,
    val extraApplesCsv: String = "",
    val discoveredSecretsCsv: String = "",
    val completedQuestsCsv: String = "",
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.75f,
    val showTouchDpad: Boolean = true,
    val controlMode: String = "swipe",
    val graphicsQuality: String = "high",
    val language: String = "ru",
    val showHudHints: Boolean = true,
    val unlockedSpecialSkinsCsv: String = "",
    val menuSnakeCount: Int = 5,
    val classicNoWalls: Boolean = false
) {
    fun toPlayerProgress(): PlayerProgress {
        val counts = buildMap {
            if (redApples > 0) put(AppleType.RED.id, redApples)
            if (goldenApples > 0) put(AppleType.GOLDEN.id, goldenApples)
            if (purpleApples > 0) put(AppleType.PURPLE.id, purpleApples)
            if (blueApples > 0) put(AppleType.BLUE.id, blueApples)
            if (rainbowApples > 0) put(AppleType.RAINBOW.id, rainbowApples)
            extraApplesCsv.split(',').forEach { pair ->
                val parts = pair.split(':')
                if (parts.size == 2) {
                    val key = parts[0].trim()
                    val value = parts[1].trim().toIntOrNull() ?: 0
                    if (key.isNotEmpty() && value > 0) {
                        put(key, value)
                    }
                }
            }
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
        val specialSkins = unlockedSpecialSkinsCsv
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
            selectedSkinStyle = selectedSkinStyle.ifBlank { SnakeRenderStyle.SEGMENTED.id },
            unlockedBiomes = biomes,
            appleCollectionCounts = counts,
            discoveredSecrets = secrets,
            completedQuests = quests,
            unlockedSpecialSkins = specialSkins
        )
    }

    fun toAudioSettings(): AudioSettings = AudioSettings(
        musicEnabled = musicEnabled,
        sfxEnabled = sfxEnabled,
        musicVolume = musicVolume.coerceIn(0f, 1f),
        sfxVolume = sfxVolume.coerceIn(0f, 1f),
        showTouchDpad = showTouchDpad,
        controlMode = controlMode.ifBlank { "swipe" },
        graphicsQuality = graphicsQuality.ifBlank { "high" },
        language = language.ifBlank { "ru" },
        showHudHints = showHudHints,
        menuSnakeCount = menuSnakeCount.coerceIn(0, 10),
        classicNoWalls = classicNoWalls
    )
}

@Entity(tableName = "survival_state")
data class SurvivalStateEntity(
    @PrimaryKey val id: Int = 1,
    val level: Int = 1,
    val stateJson: String = ""
)

@Entity(tableName = "survival_slots")
data class SurvivalSlotEntity(
    @PrimaryKey(autoGenerate = true) val slotId: Int = 0,
    val slotName: String = "Мой мир",
    val seed: Long = 0L,
    val level: Int = 1,
    val updatedAtMs: Long = 0L,
    val stateJson: String = ""
)

data class SurvivalSlotHeaderTuple(
    val slotId: Int,
    val slotName: String,
    val seed: Long,
    val level: Int,
    val updatedAtMs: Long,
    val headJson: String
)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM player_progress WHERE id = 1")
    fun observeProgress(): Flow<PlayerProgressEntity?>

    @Query("SELECT * FROM player_progress WHERE id = 1")
    suspend fun getProgressOnce(): PlayerProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: PlayerProgressEntity)
}

@Dao
interface SurvivalDao {
    @Query("SELECT * FROM survival_state WHERE id = 1")
    suspend fun getSurvivalOnce(): SurvivalStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSurvival(entity: SurvivalStateEntity)

    @Query("DELETE FROM survival_state")
    suspend fun clearSurvival()

    @Query("SELECT slotId, slotName, seed, level, updatedAtMs, substr(stateJson, 1, 512) AS headJson FROM survival_slots ORDER BY updatedAtMs DESC, slotId DESC")
    fun observeSlotHeaders(): Flow<List<SurvivalSlotHeaderTuple>>

    @Query("SELECT slotId, slotName, seed, level, updatedAtMs, substr(stateJson, 1, 512) AS headJson FROM survival_slots ORDER BY updatedAtMs DESC, slotId DESC")
    suspend fun getSlotHeadersOnce(): List<SurvivalSlotHeaderTuple>

    @Query("SELECT * FROM survival_slots WHERE slotId = :slotId")
    suspend fun getSlotById(slotId: Int): SurvivalSlotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlot(entity: SurvivalSlotEntity): Long

    @Query("UPDATE survival_slots SET slotName = :newName, updatedAtMs = :updatedAtMs WHERE slotId = :slotId")
    suspend fun renameSlot(slotId: Int, newName: String, updatedAtMs: Long)

    @Query("DELETE FROM survival_slots WHERE slotId = :slotId")
    suspend fun deleteSlotById(slotId: Int)
}

@Database(
    entities = [PlayerProgressEntity::class, SurvivalStateEntity::class, SurvivalSlotEntity::class],
    version = 7,
    exportSchema = false
)
abstract class SnakeDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao
    abstract fun survivalDao(): SurvivalDao

    companion object {
        @Volatile
        private var INSTANCE: SnakeDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_progress ADD COLUMN extraApplesCsv TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS survival_state (id INTEGER NOT NULL PRIMARY KEY, level INTEGER NOT NULL DEFAULT 1, stateJson TEXT NOT NULL DEFAULT '')"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS survival_slots (slotId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, slotName TEXT NOT NULL, seed INTEGER NOT NULL, level INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL, stateJson TEXT NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO survival_slots (slotName, seed, level, updatedAtMs, stateJson) SELECT 'Мой мир', 0, level, CAST(strftime('%s','now') AS INTEGER) * 1000, stateJson FROM survival_state WHERE id = 1 AND length(stateJson) > 0"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE player_progress ADD COLUMN selectedSkinStyle TEXT NOT NULL DEFAULT 'segmented'"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_progress ADD COLUMN controlMode TEXT NOT NULL DEFAULT 'swipe'")
                db.execSQL("ALTER TABLE player_progress ADD COLUMN graphicsQuality TEXT NOT NULL DEFAULT 'high'")
                db.execSQL("ALTER TABLE player_progress ADD COLUMN language TEXT NOT NULL DEFAULT 'ru'")
                db.execSQL("ALTER TABLE player_progress ADD COLUMN showHudHints INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_progress ADD COLUMN unlockedSpecialSkinsCsv TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_progress ADD COLUMN menuSnakeCount INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE player_progress ADD COLUMN classicNoWalls INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): SnakeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SnakeDatabase::class.java,
                    "snake_world.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

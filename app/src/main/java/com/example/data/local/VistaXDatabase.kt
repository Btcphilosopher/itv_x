package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_programmes")
data class CachedProgrammeEntity(
    @PrimaryKey val id: String,
    val jsonPayload: String,
    val cachedAtMs: Long
)

@Entity(tableName = "cached_channels")
data class CachedChannelEntity(
    @PrimaryKey val id: String,
    val jsonPayload: String,
    val cachedAtMs: Long
)

@Entity(tableName = "cached_watchlist", primaryKeys = ["profileId", "programmeId"])
data class CachedWatchlistEntity(
    val profileId: String,
    val programmeId: String,
    val addedAtMs: Long,
    val pendingAction: String? = null // null | "add" | "remove"
)

@Entity(tableName = "stored_progress", primaryKeys = ["profileId", "episodeId"])
data class StoredProgressEntity(
    val profileId: String,
    val episodeId: String,
    val playbackSessionId: String,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val accumulatedWatchSeconds: Double,
    val updateSequence: Int,
    val observedAtEpochMs: Long,
    val completionState: String,
    val isSynced: Boolean
)

@Entity(tableName = "pending_progress_queue")
data class PendingProgressEntity(
    @PrimaryKey(autoGenerate = true) val queueId: Long = 0,
    val profileId: String,
    val episodeId: String,
    val playbackSessionId: String,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val watchDeltaSeconds: Double,
    val updateSequence: Int,
    val observedAtEpochMs: Long,
    val completionState: String,
    val isIntentionalRestart: Boolean
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM cached_programmes ORDER BY cachedAtMs DESC")
    fun observeProgrammes(): Flow<List<CachedProgrammeEntity>>

    @Query("SELECT * FROM cached_programmes ORDER BY cachedAtMs DESC")
    suspend fun getProgrammes(): List<CachedProgrammeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgrammes(items: List<CachedProgrammeEntity>)

    @Query("DELETE FROM cached_programmes WHERE id NOT IN (SELECT id FROM cached_programmes ORDER BY cachedAtMs DESC LIMIT :limit)")
    suspend fun pruneProgrammes(limit: Int = 50)

    @Query("SELECT * FROM cached_channels ORDER BY id ASC")
    suspend fun getChannels(): List<CachedChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannels(items: List<CachedChannelEntity>)

    @Query("SELECT * FROM cached_watchlist WHERE profileId = :profileId AND (pendingAction IS NULL OR pendingAction != 'remove') ORDER BY addedAtMs DESC")
    fun observeWatchlist(profileId: String): Flow<List<CachedWatchlistEntity>>

    @Query("SELECT * FROM cached_watchlist WHERE profileId = :profileId")
    suspend fun getWatchlistRaw(profileId: String): List<CachedWatchlistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlistItem(item: CachedWatchlistEntity)

    @Query("DELETE FROM cached_watchlist WHERE profileId = :profileId AND programmeId = :programmeId")
    suspend fun deleteWatchlistItem(profileId: String, programmeId: String)

    @Query("DELETE FROM cached_watchlist WHERE profileId = :profileId AND pendingAction IS NULL")
    suspend fun clearSyncedWatchlistForProfile(profileId: String)

    @Query("SELECT * FROM stored_progress WHERE profileId = :profileId ORDER BY observedAtEpochMs DESC")
    fun observeProgress(profileId: String): Flow<List<StoredProgressEntity>>

    @Query("SELECT * FROM stored_progress WHERE profileId = :profileId AND episodeId = :episodeId LIMIT 1")
    suspend fun getEpisodeProgress(profileId: String, episodeId: String): StoredProgressEntity?

    @Query("SELECT * FROM stored_progress WHERE profileId = :profileId ORDER BY observedAtEpochMs DESC")
    suspend fun getProgressList(profileId: String): List<StoredProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: StoredProgressEntity)

    @Query("DELETE FROM stored_progress WHERE profileId = :profileId")
    suspend fun clearProgressForProfile(profileId: String)

    @Query("SELECT * FROM pending_progress_queue ORDER BY queueId ASC")
    suspend fun getPendingQueue(): List<PendingProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueProgress(item: PendingProgressEntity)

    @Query("DELETE FROM pending_progress_queue WHERE queueId = :queueId")
    suspend fun deletePendingItem(queueId: Long)

    @Query("DELETE FROM pending_progress_queue WHERE queueId NOT IN (SELECT queueId FROM pending_progress_queue ORDER BY queueId DESC LIMIT :limit)")
    suspend fun prunePendingQueue(limit: Int = 100)
}

@Database(
    entities = [
        CachedProgrammeEntity::class,
        CachedChannelEntity::class,
        CachedWatchlistEntity::class,
        StoredProgressEntity::class,
        PendingProgressEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VistaXDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao

    companion object {
        fun build(context: Context): VistaXDatabase =
            Room.databaseBuilder(context.applicationContext, VistaXDatabase::class.java, "vistax_cache.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}

package com.ustaad.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction

@Entity(tableName = "completed_frames")
data class CompletedFrameEntity(
    @PrimaryKey val frameId: String,
    val matchId: String,
    val frameNumber: Int,
    val completedAtMillis: Long,
    val shoaibScore: Int,
    val naeemScore: Int,
    val winner: String,
    val eventsJson: String,
    val highestBreak: Int,
    val shoaibHighestBreak: Int,
    val naeemHighestBreak: Int,
    val scoringEventsJson: String
)

@Entity(tableName = "completed_matches")
data class CompletedMatchEntity(
    @PrimaryKey val matchId: String,
    val completedAtMillis: Long,
    val shoaibFramesWon: Int,
    val naeemFramesWon: Int,
    val completedFrameCount: Int,
    val unfinishedFrameNumber: Int?,
    val unfinishedShoaibScore: Int,
    val unfinishedNaeemScore: Int
)

@Entity(tableName = "active_match")
data class ActiveMatchEntity(
    @PrimaryKey val id: Int = 1,
    val matchId: String,
    val frameId: String,
    val frameNumber: Int,
    val matchFinished: Boolean,
    val sessionJson: String,
    val updatedAtMillis: Long
)

@Dao
interface UstaadMatchDao {
    @Query("SELECT * FROM completed_frames ORDER BY completedAtMillis DESC")
    suspend fun loadFrames(): List<CompletedFrameEntity>

    @Query("SELECT * FROM completed_matches ORDER BY completedAtMillis DESC")
    suspend fun loadMatches(): List<CompletedMatchEntity>

    @Query("SELECT * FROM active_match WHERE id = 1 LIMIT 1")
    suspend fun loadActiveMatch(): ActiveMatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFrames(frames: List<CompletedFrameEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMatches(matches: List<CompletedMatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveActiveMatch(activeMatch: ActiveMatchEntity)

    @Query("DELETE FROM completed_frames")
    suspend fun clearFrames()

    @Query("DELETE FROM completed_matches")
    suspend fun clearMatches()

    @Transaction
    suspend fun replaceAll(
        frames: List<CompletedFrameEntity>,
        matches: List<CompletedMatchEntity>,
        activeMatch: ActiveMatchEntity
    ) {
        clearFrames()
        clearMatches()
        if (frames.isNotEmpty()) saveFrames(frames)
        if (matches.isNotEmpty()) saveMatches(matches)
        saveActiveMatch(activeMatch)
    }
}

@Database(
    entities = [CompletedFrameEntity::class, CompletedMatchEntity::class, ActiveMatchEntity::class],
    version = 1,
    exportSchema = false
)
abstract class UstaadDatabase : RoomDatabase() {
    abstract fun matchDao(): UstaadMatchDao
}

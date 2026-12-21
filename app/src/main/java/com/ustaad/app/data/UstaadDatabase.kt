package com.ustaad.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val completedAt: Long?,
    val shoaibFrames: Int,
    val naeemFrames: Int,
    val winner: String?,
    val status: String,
    val highestBreak: Int,
    val snapshot: String,
    val shoaibHighestBreak: Int = 0,
    val naeemHighestBreak: Int = 0,
    val undoSnapshot: String = "[]"
)

@Entity(tableName = "match_events")
data class MatchEventEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val frameNumber: Int,
    val frameId: String,
    val sequence: Int,
    val player: String,
    val type: String,
    val value: Int,
    val timestamp: Long
)

@Dao
interface UstaadDao {
    @Query("SELECT * FROM matches ORDER BY startedAt DESC")
    fun observeMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE status = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1")
    suspend fun activeMatch(): MatchEntity?

    @Query("SELECT * FROM matches WHERE status = 'COMPLETE' ORDER BY completedAt DESC")
    suspend fun completedMatches(): List<MatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMatch(match: MatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveEvent(event: MatchEventEntity)

    @Query("SELECT * FROM match_events WHERE matchId = :matchId ORDER BY frameNumber, sequence")
    suspend fun eventsForMatch(matchId: String): List<MatchEventEntity>

    @Query("DELETE FROM match_events WHERE matchId = :matchId")
    suspend fun deleteEventsForMatch(matchId: String)
}

@Database(entities = [MatchEntity::class, MatchEventEntity::class], version = 3, exportSchema = true)
abstract class UstaadDatabase : RoomDatabase() {
    abstract fun ustaadDao(): UstaadDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE matches ADD COLUMN undoSnapshot TEXT NOT NULL DEFAULT '[]'")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE match_events ADD COLUMN frameId TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}

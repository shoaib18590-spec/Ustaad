package com.ustaad.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class UstaadMigrationTest {
    @Test fun migratesVersion1To4AndPreservesMatchAndEvents() = assertMigrationPreservesRows(1)
    @Test fun migratesVersion2To4AndPreservesMatchAndEvents() = assertMigrationPreservesRows(2)
    @Test fun migratesVersion3To4AndPreservesMatchAndEvents() = assertMigrationPreservesRows(3)

    private fun assertMigrationPreservesRows(fromVersion: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "ustaad-migration-$fromVersion.db"
        context.deleteDatabase(name)
        val path = context.getDatabasePath(name)
        path.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(path, null)
        val undoColumn = if (fromVersion >= 2) ", undoSnapshot TEXT NOT NULL DEFAULT '[]'" else ""
        val frameIdColumn = if (fromVersion >= 3) "frameId TEXT NOT NULL DEFAULT ''," else ""
        legacy.execSQL(
            "CREATE TABLE matches (id TEXT NOT NULL PRIMARY KEY, startedAt INTEGER NOT NULL, completedAt INTEGER, shoaibFrames INTEGER NOT NULL, naeemFrames INTEGER NOT NULL, winner TEXT, status TEXT NOT NULL, highestBreak INTEGER NOT NULL, snapshot TEXT NOT NULL, shoaibHighestBreak INTEGER NOT NULL, naeemHighestBreak INTEGER NOT NULL$undoColumn)"
        )
        legacy.execSQL(
            "CREATE TABLE match_events (id TEXT NOT NULL PRIMARY KEY, matchId TEXT NOT NULL, frameNumber INTEGER NOT NULL, $frameIdColumn sequence INTEGER NOT NULL, player TEXT NOT NULL, type TEXT NOT NULL, value INTEGER NOT NULL, timestamp INTEGER NOT NULL)"
        )
        val undoInsertColumn = if (fromVersion >= 2) ", undoSnapshot" else ""
        val undoInsertValue = if (fromVersion >= 2) ", '[]'" else ""
        legacy.execSQL(
            "INSERT INTO matches (id, startedAt, completedAt, shoaibFrames, naeemFrames, winner, status, highestBreak, snapshot, shoaibHighestBreak, naeemHighestBreak$undoInsertColumn) VALUES ('legacy-match', 1000, NULL, 2, 1, NULL, 'ACTIVE', 42, '{}', 42, 0$undoInsertValue)"
        )
        val eventFrameColumn = if (fromVersion >= 3) "frameId, " else ""
        val eventFrameValue = if (fromVersion >= 3) "'frame-one', " else ""
        legacy.execSQL(
            "INSERT INTO match_events (id, matchId, frameNumber, ${eventFrameColumn}sequence, player, type, value, timestamp) VALUES ('legacy-event', 'legacy-match', 1, ${eventFrameValue}1, 'Shoaib', 'POT', 7, 1100)"
        )
        legacy.version = fromVersion
        legacy.close()

        val database = Room.databaseBuilder(context, UstaadDatabase::class.java, name)
            .addMigrations(UstaadDatabase.MIGRATION_1_2, UstaadDatabase.MIGRATION_2_3, UstaadDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        try {
            val match = runBlocking { database.ustaadDao().activeMatch() }
            assertNotNull(match)
            assertEquals("legacy-match", match?.id)
            assertEquals(2, match?.shoaibFrames)
            assertEquals("[]", match?.undoSnapshot)
            val events = runBlocking { database.ustaadDao().eventsForMatch("legacy-match") }
            assertEquals(1, events.size)
            assertEquals("legacy-event", events.single().id)
            assertEquals("Shoaib", events.single().player)
            assertEquals(7, events.single().value)
            assertEquals(if (fromVersion >= 3) "frame-one" else "", events.single().frameId)
            val frames = runBlocking { database.ustaadDao().framesForMatch("legacy-match") }
            assertEquals(0, frames.size)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}

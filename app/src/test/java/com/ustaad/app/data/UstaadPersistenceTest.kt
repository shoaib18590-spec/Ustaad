package com.ustaad.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class UstaadPersistenceTest {
    @Test fun atomicSnapshotWriteReplacesEventsAndFrameTogether() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, UstaadDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.ustaadDao()
            val match = MatchEntity("m1", 1L, null, 0, 0, null, "ACTIVE", 7, "snapshot")
            val event = MatchEventEntity("e1", "m1", 1, "f1", 1, "Shoaib", "POT", 7, 2L)
            val frame = FrameEntity("f1", "m1", 1, 7, 0, "Shoaib", 3L, 7)
            dao.persistMatchState(match, listOf(event), frameToSave = frame)
            assertEquals("snapshot", dao.activeMatch()?.snapshot)
            assertEquals(listOf(event), dao.eventsForMatch("m1"))
            assertEquals(listOf(frame), dao.framesForMatch("m1"))

            val updated = match.copy(snapshot = "updated")
            val replacement = event.copy(id = "e2", sequence = 2, value = 2)
            dao.persistMatchState(updated, listOf(replacement), frameToDeleteId = "f1")
            assertEquals("updated", dao.activeMatch()?.snapshot)
            assertEquals(listOf(replacement), dao.eventsForMatch("m1"))
            assertEquals(emptyList<FrameEntity>(), dao.framesForMatch("m1"))
        } finally {
            database.close()
        }
    }

    @Test fun failedEventWriteRollsBackMatchAndEventReplacement() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, UstaadDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.ustaadDao()
            val original = MatchEntity("m2", 1L, null, 0, 0, null, "ACTIVE", 0, "original")
            val oldEvent = MatchEventEntity("old", "m2", 1, "f2", 1, "Naeem", "POT", 3, 2L)
            dao.persistMatchState(original, listOf(oldEvent))
            database.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fail_event_insert BEFORE INSERT ON match_events BEGIN SELECT RAISE(ABORT, 'forced failure'); END"
            )

            val failed = runCatching {
                dao.persistMatchState(original.copy(snapshot = "must-rollback"), listOf(oldEvent.copy(id = "new")))
            }
            assertEquals(true, failed.isFailure)
            assertEquals("original", dao.activeMatch()?.snapshot)
            assertEquals(listOf(oldEvent), dao.eventsForMatch("m2"))
        } finally {
            database.close()
        }
    }

    @Test fun persistedMatchSurvivesDatabaseCloseAndReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "ustaad-restart-test.db"
        context.deleteDatabase(name)
        val first = Room.databaseBuilder(context, UstaadDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
        val match = MatchEntity("restart-match", 10L, null, 1, 0, null, "ACTIVE", 24, "durable-snapshot")
        val event = MatchEventEntity("restart-event", "restart-match", 1, "restart-frame", 1, "Shoaib", "POT", 7, 11L)
        try {
            first.ustaadDao().persistMatchState(match, listOf(event))
        } finally {
            first.close()
        }

        val reopened = Room.databaseBuilder(context, UstaadDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(match, reopened.ustaadDao().activeMatch())
            assertEquals(listOf(event), reopened.ustaadDao().eventsForMatch("restart-match"))
        } finally {
            reopened.close()
            context.deleteDatabase(name)
        }
    }
}

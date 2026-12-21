package com.ustaad.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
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
}

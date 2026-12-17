package com.ustaad.app.data

import com.ustaad.app.domain.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalMatchStoreTest {
    @Test fun sessionRoundTripPreservesBreakerRespotEventsAndUndoSnapshots() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        context.getSharedPreferences("ustaad_local_match", 0).edit().clear().commit()
        val store = LocalMatchStore(context)

        val before = MatchState(
            players = mapOf(
                PlayerId.ONE to Player(PlayerId.ONE, "Shoaib", score = 24, highestBreak = 24),
                PlayerId.TWO to Player(PlayerId.TWO, "Naeem", score = 24, highestBreak = 18)
            ),
            activePlayer = PlayerId.TWO,
            frameBreaker = PlayerId.TWO,
            frameNumber = 2,
            frameEvents = listOf("Added 24 points to Shoaib", "Added 24 points to Naeem")
        )
        val active = before.copy(
            respottedBlack = true,
            frameEvents = before.frameEvents + "Respotted black: Naeem to play first"
        )
        val expected = MatchSession(
            state = active,
            undo = listOf(MatchEvent("Start respotted black", before))
        )

        store.saveSession(expected)

        assertEquals(expected, store.loadSession())
    }

    @Test fun archiveRoundTripPreservesCompletedFrameDetails() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        context.getSharedPreferences("ustaad_local_match", 0).edit().clear().commit()
        val store = LocalMatchStore(context)
        val archive = MatchArchive(listOf(FrameRecord(
            frameNumber = 7,
            completedAtMillis = 1_765_800_000_000L,
            shoaibScore = 87,
            naeemScore = 64,
            winner = PlayerId.ONE,
            events = listOf("Added 87 points to Shoaib", "Frame finished"),
            highestBreak = 54
        )))

        store.saveArchive(archive)

        assertEquals(archive, store.loadArchive())
    }
    @Test fun archiveRecoversLastKnownGoodBackupWhenPrimaryIsCorrupt() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        val original = MatchArchive(listOf(FrameRecord(
            1, 1000L, 31, 12, PlayerId.ONE, listOf("Frame finished"), 31, 31, 0
        )))
        val newer = MatchArchive(listOf(FrameRecord(
            2, 2000L, 14, 29, PlayerId.TWO, listOf("Frame finished"), 29, 0, 29
        )))
        store.saveArchive(original)
        store.saveArchive(newer)
        prefs.edit().putString("completed_frames_v1", "{corrupt").commit()

        assertEquals(original, store.loadArchive())
    }

    @Test fun activeSessionRecoversLastKnownGoodBackupWhenPrimaryIsCorrupt() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        val original = store.loadSession()
        val newer = MatchEngine.addManualPoints(original, 23)
        store.saveSession(original)
        store.saveSession(newer)
        prefs.edit().putString("active_session_v1", "{corrupt").commit()

        assertEquals(original, store.loadSession())
    }

    @Test fun removesSyntheticDemoFramesFromPrimaryAndBackupButKeepsRealFrames() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        val real = FrameRecord(1, 1000L, 42, 18, PlayerId.ONE, listOf("Frame finished"), 42, 42, 0)
        val demo = FrameRecord(2, 2000L, 90, 38, PlayerId.ONE, listOf("SAMPLE TEST DATA • DEMO FRAME", "Foul: 4 points"), 90, 90, 0)
        store.saveArchive(MatchArchive(listOf(real, demo)))
        // Simulate an older backup that still contains synthetic records.
        prefs.edit().putString("completed_frames_backup_v1", prefs.getString("completed_frames_v1", null)).commit()

        assertEquals(listOf(real), store.loadArchive().frames)
        assertEquals(listOf(real), store.loadArchive().frames)
    }

}

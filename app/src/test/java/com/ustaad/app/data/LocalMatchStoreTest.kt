package com.ustaad.app.data

import com.ustaad.app.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test fun rulesStateAndTypedEventLedgerSurviveSessionRecoveryRoundTrip() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        context.getSharedPreferences("ustaad_local_match", 0).edit().clear().commit()
        val store = LocalMatchStore(context)
        val rules = SnookerRulesSession(matchId = "persist-match", frameId = "persist-match-frame-1")
        val potted = SnookerRulesEngine.pot(rules, setOf(SnookerBall.RED), 123456L, redCount = 2)
        val original = MatchSession(
            MatchState(
                players = mapOf(
                    PlayerId.ONE to Player(PlayerId.ONE, "Shoaib", score = 2, currentBreak = 2, highestBreak = 2),
                    PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
                ),
                snookerRulesState = potted.state,
                snookerRulesEvents = potted.events,
                matchId = "persist-match",
                frameId = "persist-match-frame-1"
            )
        )

        store.saveSession(original)

        val restored = store.loadSession()
        assertEquals(original, restored)
        assertEquals("persist-match", restored.state.snookerRulesEvents.single().matchId)
        assertEquals("persist-match-frame-1", restored.state.snookerRulesEvents.single().frameId)
        assertEquals(2, restored.state.snookerRulesEvents.single().redCount)
    }

    @Test fun archiveRoundTripPreservesCompletedFrameDetails() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        context.getSharedPreferences("ustaad_local_match", 0).edit().clear().commit()
        val store = LocalMatchStore(context)
        val rules = SnookerRulesEngine.pot(
            SnookerRulesSession(matchId = "archive-match", frameId = "archive-match-frame-7"),
            setOf(SnookerBall.RED), 4567L
        )
        val archive = MatchArchive(listOf(FrameRecord(
            frameNumber = 7,
            completedAtMillis = 1_765_800_000_000L,
            shoaibScore = 87,
            naeemScore = 64,
            winner = PlayerId.ONE,
            events = listOf("Added 87 points to Shoaib", "Frame finished"),
            highestBreak = 54,
            matchId = "archive-match",
            frameId = "archive-match-frame-7",
            scoringEvents = rules.events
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
        prefs.edit().putString("completed_frames_v1", "trial archive").commit()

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
        prefs.edit().putString("active_session_v1", "trial session").commit()

        assertEquals(original, store.loadSession())
    }

    @Test fun removesSyntheticDemoFramesFromPrimaryAndBackupButKeepsRealFrames() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        val real = """[{"frame":1,"completedAt":1000,"shoaibScore":42,"naeemScore":18,"winner":"ONE","highestBreak":42,"shoaibHighestBreak":42,"naeemHighestBreak":0,"events":["Frame finished"]}]"""
        val withDemo = """[{"frame":1,"completedAt":1000,"shoaibScore":42,"naeemScore":18,"winner":"ONE","highestBreak":42,"shoaibHighestBreak":42,"naeemHighestBreak":0,"events":["Frame finished"]},{"frame":2,"completedAt":2000,"shoaibScore":90,"naeemScore":38,"winner":"ONE","highestBreak":90,"shoaibHighestBreak":90,"naeemHighestBreak":0,"events":["SAMPLE TEST DATA • DEMO FRAME","Foul: 4 points"]}]"""
        prefs.edit()
            .putString("completed_frames_v1", withDemo)
            .putString("completed_frames_backup_v1", withDemo)
            .commit()

        val expected = FrameRecord(1, 1000L, 42, 18, PlayerId.ONE, listOf("Frame finished"), 42, 42, 0)
        assertEquals(listOf(expected), store.loadArchive().frames)
        assertEquals(listOf(expected), store.loadArchive().frames)
        assertFalse(prefs.getString("completed_frames_v1", null).orEmpty().contains("SAMPLE TEST DATA"))
        assertFalse(prefs.getString("completed_frames_backup_v1", null).orEmpty().contains("SAMPLE TEST DATA"))
    }

    @Test fun oneTimeTrialResetClearsArchiveSessionAndBackupsButDoesNotRepeat() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        prefs.edit()
            .putString("completed_frames_v1", "trial archive")
            .putString("completed_frames_backup_v1", "trial archive backup")
            .putString("active_session_v1", "trial session")
            .putString("active_session_backup_v1", "trial session backup")
            .commit()

        store.resetTrialDataOnce()
        assertEquals(null, prefs.getString("completed_frames_v1", null))
        assertEquals(null, prefs.getString("completed_frames_backup_v1", null))
        assertEquals(null, prefs.getString("active_session_v1", null))
        assertEquals(null, prefs.getString("active_session_backup_v1", null))
        val resetSession = store.loadSession()
        assertEquals(1, resetSession.state.frameNumber)
        assertEquals(0, resetSession.state.player(PlayerId.ONE).score)
        assertEquals(0, resetSession.state.player(PlayerId.TWO).score)
        assertTrue(resetSession.state.snookerRulesEvents.isEmpty())

        val fresh = MatchEngine.addManualPoints(store.loadSession(), 17)
        store.saveSession(fresh)
        store.resetTrialDataOnce()
        assertEquals(fresh, store.loadSession())
    }

    private fun newSessionForTest() = MatchSession(MatchState(mapOf(
        PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
        PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
    )))

    @Test fun backupRoundTripRestoresArchiveAndActiveMatch() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        val active = MatchEngine.addManualPoints(store.loadSession(), 26)
        val archive = MatchArchive(listOf(FrameRecord(
            1, 1_765_800_000_000L, 42, 18, PlayerId.ONE,
            listOf("Frame finished"), 42, 42, 0,
            matchId = "backup-match", frameId = "backup-match-frame-1"
        )))
        store.saveArchive(archive)
        store.saveSession(active)

        val backup = store.exportBackupJson()
        prefs.edit().clear().commit()

        val restoredStore = LocalMatchStore(context)
        assertEquals(BackupRestoreResult.RESTORED, restoredStore.restoreBackupJson(backup))
        assertEquals(archive, restoredStore.loadArchive())
        assertEquals(active, restoredStore.loadSession())
    }

    @Test fun restoreRequiresConfirmationBeforeReplacingNewerLocalRecords() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        store.saveSession(MatchEngine.addManualPoints(store.loadSession(), 12))
        val backup = store.exportBackupJson()
        val createdAt = org.json.JSONObject(backup).getLong("createdAt")
        prefs.edit().putLong("records_last_modified_v1", createdAt + 1000L).commit()

        assertEquals(
            BackupRestoreResult.NEWER_LOCAL_DATA,
            store.restoreBackupJson(backup)
        )
        assertEquals(
            BackupRestoreResult.RESTORED,
            store.restoreBackupJson(backup, allowOverwrite = true)
        )
    }

    @Test fun invalidBackupNeverChangesExistingSession() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        val original = MatchEngine.addManualPoints(store.loadSession(), 19)
        store.saveSession(original)

        assertEquals(BackupRestoreResult.INVALID_BACKUP, store.restoreBackupJson("{not-json"))
        assertEquals(original, store.loadSession())
    }

    @Test fun archiveRoundTripPreservesCompletedMatchAndUnfinishedFrameSummary() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        context.getSharedPreferences("ustaad_local_match", 0).edit().clear().commit()
        val store = LocalMatchStore(context)
        val archive = MatchArchive(
            frames = listOf(FrameRecord(
                1, 1_765_800_000_000L, 48, 23, PlayerId.ONE,
                listOf("Frame finished"), 48, 48, 0,
                matchId = "match-record-1", frameId = "match-record-1-frame-1"
            )),
            matches = listOf(MatchRecord(
                matchId = "match-record-1",
                completedAtMillis = 1_765_800_100_000L,
                shoaibFramesWon = 1,
                naeemFramesWon = 0,
                completedFrameCount = 1,
                unfinishedFrameNumber = 2,
                unfinishedShoaibScore = 17,
                unfinishedNaeemScore = 11
            ))
        )

        store.saveArchive(archive)

        assertEquals(archive, store.loadArchive())
    }

    @Test fun deletingMatchRemovesItsFramesAndResultButKeepsActiveSession() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val store = LocalMatchStore(context)
        val frame = FrameRecord(
            1, 1_765_800_000_000L, 50, 22, PlayerId.ONE,
            listOf("Frame finished"), 50, 50, 0,
            matchId = "delete-me", frameId = "delete-me-frame-1"
        )
        val match = MatchRecord("delete-me", 1_765_800_100_000L, 1, 0, 1)
        val keep = FrameRecord(
            1, 1_765_800_200_000L, 20, 45, PlayerId.TWO,
            listOf("Frame finished"), 45, 0, 45,
            matchId = "keep-me", frameId = "keep-me-frame-1"
        )
        val active = MatchEngine.addManualPoints(store.loadSession(), 14)
        store.saveArchive(MatchArchive(listOf(frame, keep), listOf(match)))
        store.saveSession(active)

        store.deleteMatch("delete-me")

        assertEquals(listOf(keep), store.loadArchive().frames)
        assertEquals(emptyList<MatchRecord>(), store.loadArchive().matches)
        assertEquals(active.state.player(PlayerId.ONE).score, store.loadSession().state.player(PlayerId.ONE).score)
    }

}

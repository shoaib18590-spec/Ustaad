package com.ustaad.app.data

import com.ustaad.app.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomMatchRepositoryTest {
    @Test fun importsLegacyPreferencesAndRecoversThemFromRoom() = runBlocking {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        context.deleteDatabase("ustaad_matches.db")
        val prefs = context.getSharedPreferences("ustaad_local_match", 0)
        prefs.edit().clear().commit()
        val legacy = LocalMatchStore(context)
        val archive = MatchArchive(
            frames = listOf(FrameRecord(
                1, 1_765_800_000_000L, 45, 21, PlayerId.ONE,
                listOf("Frame finished"), 45, 45, 0,
                matchId = "room-match", frameId = "room-match-frame-1"
            )),
            matches = listOf(MatchRecord("room-match", 1_765_800_100_000L, 1, 0, 1))
        )
        val session = MatchEngine.addManualPoints(legacy.loadSession(), 17)
        legacy.saveArchive(archive)
        legacy.saveSession(session)

        val repository = RoomMatchRepository(context)
        repository.reconcile(legacy)

        prefs.edit().clear().commit()
        repository.reconcile(legacy)

        assertEquals(archive, legacy.loadArchive())
        assertEquals(session.state.matchId, legacy.loadSession().state.matchId)
        assertEquals(session.state.player(PlayerId.ONE).score, legacy.loadSession().state.player(PlayerId.ONE).score)
    }
}

package com.ustaad.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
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
        val context = ApplicationProvider.getApplicationContext<Application>()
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
        val context = ApplicationProvider.getApplicationContext<Application>()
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
}

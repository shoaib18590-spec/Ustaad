package com.ustaad.app.data

import com.ustaad.app.domain.ScoringEngine
import com.ustaad.app.domain.ScoringState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScoringSnapshotCodecTest {
    @Test fun activeMatchRoundTripsAllScoringStateAndEvents() {
        var state = ScoringState()
        state = ScoringEngine.pot(state, 1)
        state = ScoringEngine.pot(state, 5)
        state = ScoringEngine.handover(state)
        val decoded = ScoringSnapshotCodec.decode(ScoringSnapshotCodec.encode(state))
        assertEquals(state, decoded)
        val previous = ScoringState()
        assertEquals(listOf(previous, state), ScoringSnapshotCodec.decodeStack(ScoringSnapshotCodec.encodeStack(listOf(previous, state))))
    }
}

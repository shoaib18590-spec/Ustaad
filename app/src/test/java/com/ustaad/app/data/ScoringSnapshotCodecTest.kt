package com.ustaad.app.data

import com.ustaad.app.domain.ScoringEngine
import com.ustaad.app.domain.ScoringState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScoringSnapshotCodecTest {
    @Test(expected = org.json.JSONException::class)
    fun malformedActiveSnapshotIsRejectedInsteadOfSilentlyDefaulted() {
        ScoringSnapshotCodec.decode("{not-valid-json")
    }

    @Test(expected = org.json.JSONException::class)
    fun malformedUndoSnapshotIsRejectedInsteadOfSilentlyDiscarded() {
        ScoringSnapshotCodec.decodeStack("[{broken]")
    }

    @Test(expected = IllegalArgumentException::class)
    fun incompleteButValidJsonSnapshotIsRejected() {
        ScoringSnapshotCodec.decode("{}")
    }

    @Test(expected = org.json.JSONException::class)
    fun eventWithMissingRequiredFieldsIsRejected() {
        val state = ScoringSnapshotCodec.encode(ScoringState())
        val incompleteEvent = state.replace("\"events\":[]", "\"events\":[{\"player\":\"Shoaib\"}]")
        ScoringSnapshotCodec.decode(incompleteEvent)
    }

    @Test fun snapshotWithoutNewOptionalScoringFieldRemainsReadable() {
        val current = ScoringSnapshotCodec.encode(ScoringState())
        val older = current.replace(",\\"finalColourPending\\":false", "")
        assertEquals(ScoringState().copy(frameId = ScoringSnapshotCodec.decode(older).frameId), ScoringSnapshotCodec.decode(older))
    }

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

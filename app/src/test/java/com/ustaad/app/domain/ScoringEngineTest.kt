package com.ustaad.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringEngineTest {
    @Test fun redThenColourSequenceIsEnforced() {
        val red = ScoringEngine.pot(ScoringState(), 1)
        assertEquals(14, red.redsRemaining)
        assertFalse(red.redNext)
        val colour = ScoringEngine.pot(red, 5)
        assertTrue(colour.redNext)
        assertEquals(6, colour.shoaibScore)
    }

    @Test fun cueBallHandoverChangesPlayerAndResetsBreakButKeepsBallOn() {
        val red = ScoringEngine.pot(ScoringState(), 1)
        val passed = ScoringEngine.handover(red)
        assertEquals("Naeem", passed.activePlayer)
        assertEquals(0, passed.currentBreak)
        assertFalse(passed.redNext)
    }

    @Test fun foulAwardsOpponentFourToSevenAndPreservesBallSequence() {
        val red = ScoringEngine.pot(ScoringState(), 1)
        val foul = ScoringEngine.foul(red, 6)
        assertEquals(6, foul.naeemScore)
        assertEquals("Naeem", foul.activePlayer)
        assertFalse(foul.redNext)
    }

    @Test fun rejectsFoulOutsideFourToSeven() {
        listOf(1,2,3,8).forEach { value ->
            try { ScoringEngine.foul(ScoringState(), value); throw AssertionError("Expected rejection") }
            catch (_: IllegalArgumentException) { }
        }
    }

    @Test fun undoCanRestoreExactPreviousState() {
        val initial = ScoringState()
        val changed = ScoringEngine.pot(initial, 1)
        assertEquals(initial, ScoringEngine.undo(changed, initial))
    }

    @Test fun finalColourIsPottedBeforeSixBallClearanceBegins() {
        var state = ScoringState()
        repeat(15) {
            state = ScoringEngine.pot(state, 1)
            state = ScoringEngine.pot(state, 2)
        }
        assertEquals(0, state.redsRemaining)
        assertTrue(state.finalColourPending)
        state = ScoringEngine.pot(state, 6)
        assertFalse(state.finalColourPending)
        assertFalse(state.clearanceStarted)
        state = ScoringEngine.pot(state, 2)
        assertTrue(state.clearanceStarted)
        assertEquals(3, state.nextClearanceValue)
        listOf(3, 4, 5, 6, 7).forEach { state = ScoringEngine.pot(state, it) }
        assertTrue(state.frameComplete)
    }

    @Test fun finalColourPendingSurvivesSnapshotRoundTrip() {
        var state = ScoringState()
        repeat(15) {
            state = ScoringEngine.pot(state, 1)
            state = ScoringEngine.pot(state, 2)
        }
        assertTrue(state.finalColourPending)
        val restored = com.ustaad.app.data.ScoringSnapshotCodec.decode(
            com.ustaad.app.data.ScoringSnapshotCodec.encode(state)
        )
        assertEquals(state, restored)
        assertEquals(false, ScoringEngine.pot(restored, 6).clearanceStarted)
    }

    @Test fun clearanceFollowsYellowGreenBrownBluePinkBlack() {
        var s = ScoringState(redsRemaining = 0, redNext = false)
        s = ScoringEngine.pot(s, 2)
        assertTrue(s.clearanceStarted)
        s = ScoringEngine.pot(s, 3)
        s = ScoringEngine.pot(s, 4)
        s = ScoringEngine.pot(s, 5)
        s = ScoringEngine.pot(s, 6)
        s = ScoringEngine.pot(s, 7)
        assertTrue(s.frameComplete)
    }

    @Test fun nextFrameResetsFrameScoreAndAlternatesBreaker() {
        val completed = ScoringEngine.completeFrame(ScoringState(shoaibScore = 10, naeemScore = 5))
        val next = ScoringEngine.nextFrame(completed)
        assertEquals(2, next.frameNumber)
        assertEquals(0, next.shoaibScore)
        assertEquals("Naeem", next.activePlayer)
        assertEquals(1, next.shoaibFrames)
        assertTrue(next.frameId != completed.frameId)
        assertEquals(0, next.frameShoaibHighestBreak)
        assertEquals(0, next.frameNaeemHighestBreak)
    }
    @Test fun foulCanLetOffenderRetakeWhileAwardingOpponentPenalty() {
        val result = ScoringEngine.foul(ScoringState(), 5, offenderPlaysAgain = true)
        assertEquals(5, result.naeemScore)
        assertEquals("Shoaib", result.activePlayer)
        assertEquals(0, result.currentBreak)
    }

    @Test fun tiedFinalBlackRequiresRespottedBlackAndPotAwardsFrame() {
        val tied = ScoringEngine.pot(
            ScoringState(shoaibScore = 20, naeemScore = 27, redsRemaining = 0,
                redNext = false, clearanceStarted = true, nextClearanceValue = 7),
            7
        )
        assertTrue(tied.respottedBlack)
        assertFalse(tied.frameComplete)
        assertEquals(0, tied.shoaibFrames)
        val won = ScoringEngine.pot(tied, 7)
        assertTrue(won.frameComplete)
        assertFalse(won.respottedBlack)
        assertEquals(1, won.shoaibFrames)
    }

    @Test fun foulOnRespottedBlackAwardsFrameToOpponent() {
        val tied = ScoringEngine.pot(
            ScoringState(shoaibScore = 20, naeemScore = 27, redsRemaining = 0,
                redNext = false, clearanceStarted = true, nextClearanceValue = 7),
            7
        )
        val foul = ScoringEngine.foul(tied, 4)
        assertTrue(foul.frameComplete)
        assertEquals(1, foul.naeemFrames)
        assertEquals("Naeem", foul.activePlayer)
    }

    @Test fun respottedBlackStateSurvivesSnapshotRoundTrip() {
        val tied = ScoringEngine.pot(
            ScoringState(shoaibScore = 20, naeemScore = 27, redsRemaining = 0,
                redNext = false, clearanceStarted = true, nextClearanceValue = 7),
            7
        )
        assertTrue(tied.respottedBlack)
        val restored = com.ustaad.app.data.ScoringSnapshotCodec.decode(
            com.ustaad.app.data.ScoringSnapshotCodec.encode(tied)
        )
        assertEquals(tied, restored)
        assertEquals(true, ScoringEngine.pot(restored, 7).frameComplete)
    }

    @Test fun respottedBlackCannotBePassedOrSkipped() {
        val tied = ScoringEngine.pot(
            ScoringState(shoaibScore = 20, naeemScore = 27, redsRemaining = 0,
                redNext = false, clearanceStarted = true, nextClearanceValue = 7),
            7
        )
        try { ScoringEngine.handover(tied); throw AssertionError("Expected handover rejection") }
        catch (_: IllegalArgumentException) { }
        try { ScoringEngine.pot(tied, 6); throw AssertionError("Expected colour rejection") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun finalBlackAwardsFrameToPlayerWithHigherFinalScore() {
        val result = ScoringEngine.pot(
            ScoringState(shoaibScore = 20, naeemScore = 28, redsRemaining = 0,
                redNext = false, clearanceStarted = true, nextClearanceValue = 7),
            7
        )
        assertTrue(result.frameComplete)
        assertEquals(0, result.shoaibFrames)
        assertEquals(1, result.naeemFrames)
        assertEquals("Naeem", result.events.last { it.kind == "FRAME_WIN" }.player)
    }

}

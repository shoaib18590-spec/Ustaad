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
}

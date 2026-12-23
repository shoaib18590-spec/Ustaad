package com.ustaad.app.domain

import org.junit.Assert.*
import org.junit.Test

class SnookerRulesEngineTest {
    @Test fun everyBallCanBePottedInAnyOrder() {
        var game = SnookerRulesSession()
        val sequence = listOf(
            SnookerBall.BLACK, SnookerBall.RED, SnookerBall.PINK,
            SnookerBall.RED, SnookerBall.YELLOW, SnookerBall.GREEN
        )
        sequence.forEachIndexed { index, ball ->
            assertTrue("Ball $ball should always be selectable", SnookerRulesEngine.canPot(game.state, ball))
            game = SnookerRulesEngine.pot(
                game, setOf(ball), timestampMillis = index.toLong() + 1,
                redCount = if (ball == SnookerBall.RED) 1 else 0
            )
        }
        assertEquals(18, game.state.score(PlayerId.ONE))
        assertEquals(2, game.state.redsRemaining)
        assertEquals(18, game.state.currentBreak)
        assertEquals(sequence.size, game.events.size)
    }

    @Test fun redButtonAddsOnePointPerPressWithoutASelectionDialog() {
        var game = SnookerRulesSession()
        repeat(16) { index ->
            game = SnookerRulesEngine.pot(game, setOf(SnookerBall.RED), timestampMillis = index.toLong())
        }
        assertEquals(16, game.state.score(PlayerId.ONE))
        assertEquals(0, game.state.redsRemaining)
        assertEquals(16, game.events.size)
        assertTrue(SnookerRulesEngine.canPot(game.state, SnookerBall.RED))
    }

    @Test fun undoReversesTheLastBallAndRestoresPreviousScore() {
        val initial = SnookerRulesSession()
        val afterBlack = SnookerRulesEngine.pot(initial, setOf(SnookerBall.BLACK), 1)
        val afterRed = SnookerRulesEngine.pot(afterBlack, setOf(SnookerBall.RED), 2)
        val undone = SnookerRulesEngine.undo(afterRed)
        assertEquals(afterBlack.state, undone.state)
        assertEquals(afterBlack.events, undone.events)
        assertEquals(7, undone.state.score(PlayerId.ONE))
    }

    @Test fun eventsCarryTheirMatchAndFrameIdentity() {
        val game = SnookerRulesEngine.pot(
            SnookerRulesSession(matchId = "match-17", frameId = "match-17-frame-3"),
            setOf(SnookerBall.RED), 77
        )
        val event = game.events.single()
        assertEquals("match-17", event.matchId)
        assertEquals("match-17-frame-3", event.frameId)
        assertTrue(event.eventId.isNotBlank())
    }

    @Test fun foulPenaltyUsesHighestApplicableValueAndPassesVisit() {
        val game = SnookerRulesSession(state = SnookerRulesState(ballOn = BallOn.BLUE))
        val next = SnookerRulesEngine.foul(
            game, FoulType.DOUBLE_HIT, ballConcerned = SnookerBall.BLACK, timestampMillis = 30
        )
        assertEquals(7, next.state.score(PlayerId.TWO))
        assertEquals(PlayerId.TWO, next.state.activePlayer)
        assertEquals(0, next.state.currentBreak)
        assertEquals(7, next.events.single().penalty)
    }

    @Test fun endVisitEndsBreakAndChangesPlayer() {
        var game = SnookerRulesEngine.pot(SnookerRulesSession(), setOf(SnookerBall.RED), 1)
        assertEquals(1, game.state.currentBreak)
        game = SnookerRulesEngine.endVisit(game, 2)
        assertEquals(PlayerId.TWO, game.state.activePlayer)
        assertEquals(0, game.state.currentBreak)
    }

    @Test fun undoRestoresScoresAndEventHistory() {
        val initial = SnookerRulesSession()
        val potted = SnookerRulesEngine.pot(initial, setOf(SnookerBall.RED), 1)
        val undone = SnookerRulesEngine.undo(potted)
        assertEquals(initial.state, undone.state)
        assertEquals(initial.events, undone.events)
    }
}

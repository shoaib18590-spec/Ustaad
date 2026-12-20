package com.ustaad.app.domain

import org.junit.Assert.*
import org.junit.Test

class SnookerRulesEngineTest {
    @Test fun redThenColourThenRedKeepsStrikerAtTableAndRespotsColour() {
        var game = SnookerRulesSession()
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.RED), 1)
        assertEquals(1, game.state.score(PlayerId.ONE))
        assertEquals(BallOn.ANY_COLOUR, game.state.ballOn)
        assertEquals(PlayerId.ONE, game.state.activePlayer)
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.BLACK), 2)
        assertEquals(8, game.state.score(PlayerId.ONE))
        assertTrue(SnookerBall.BLACK in game.state.coloursOnTable)
        assertEquals(BallOn.ANY_COLOUR, game.state.ballOn)
        assertEquals(14, game.state.redsRemaining)
    }

    @Test fun coloursAfterLastRedLeadIntoOrderedClearance() {
        val start = SnookerRulesSession(state = SnookerRulesState(redsRemaining = 0, ballOn = BallOn.YELLOW))
        var game = SnookerRulesEngine.pot(start, setOf(SnookerBall.YELLOW), 10)
        assertEquals(BallOn.GREEN, game.state.ballOn)
        assertFalse(SnookerBall.YELLOW in game.state.coloursOnTable)
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.GREEN), 11)
        assertEquals(BallOn.BROWN, game.state.ballOn)
        assertFalse(SnookerBall.GREEN in game.state.coloursOnTable)
    }

    @Test fun finalBlackCompletesFrameForStriker() {
        val state = SnookerRulesState(
            redsRemaining = 0, ballOn = BallOn.BLACK,
            coloursOnTable = setOf(SnookerBall.BLACK)
        )
        val game = SnookerRulesEngine.pot(SnookerRulesSession(state), setOf(SnookerBall.BLACK), 22)
        assertTrue(game.state.frameFinished)
        assertEquals(PlayerId.ONE, game.state.frameWinner)
        assertEquals(7, game.state.score(PlayerId.ONE))
    }

    @Test fun illegalPotDoesNotChangeStateOrCreateEvent() {
        val game = SnookerRulesSession()
        val attempted = SnookerRulesEngine.pot(game, setOf(SnookerBall.BLACK), 1)
        assertEquals(game, attempted)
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

    @Test fun missCanOfferFreeBallAndOpponentCanNominateIt() {
        var game = SnookerRulesEngine.miss(
            SnookerRulesSession(), opponentSnookered = true, timestampMillis = 1
        )
        assertTrue(game.state.freeBallAvailable)
        game = SnookerRulesEngine.nominateFreeBall(game, SnookerBall.BLACK)
        assertEquals(SnookerBall.BLACK, game.state.freeBallNomination)
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.BLACK), 2)
        assertEquals(5, game.state.score(PlayerId.TWO))
        assertTrue(SnookerBall.BLACK in game.state.coloursOnTable)
        assertEquals(BallOn.ANY_COLOUR, game.state.ballOn)
        assertEquals(PlayerId.TWO, game.state.activePlayer)
    }

    @Test fun colourOnFoulRequiresRefereeToDeclareItsValue() {
        val game = SnookerRulesSession(state = SnookerRulesState(ballOn = BallOn.ANY_COLOUR))
        val unresolved = SnookerRulesEngine.foul(game, FoulType.DOUBLE_HIT, ballConcerned = SnookerBall.BLUE)
        assertEquals(game, unresolved)

        val resolved = SnookerRulesEngine.foul(
            game, FoulType.DOUBLE_HIT, ballConcerned = SnookerBall.BLUE,
            declaredBallOnValue = 7, timestampMillis = 9
        )
        assertEquals(7, resolved.state.score(PlayerId.TWO))
    }

    @Test fun freeBallRedOnColourTurnIsRespottedAndScoresDeclaredColourValue() {
        var game = SnookerRulesSession(
            state = SnookerRulesState(ballOn = BallOn.ANY_COLOUR, declaredColourOn = SnookerBall.PINK)
        )
        game = SnookerRulesEngine.foul(
            game, FoulType.MISS, declaredBallOnValue = 6, opponentSnookered = true, timestampMillis = 1
        )
        game = SnookerRulesEngine.nominateFreeBall(game, SnookerBall.RED)
        game = SnookerRulesEngine.nominateColour(game, SnookerBall.PINK)
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.RED), 2)
        assertEquals(7, game.state.score(PlayerId.TWO))
        assertEquals(15, game.state.redsRemaining)
        assertEquals(BallOn.RED, game.state.ballOn)
    }

    @Test fun freeBallAndActualColourPottedTogetherKeepActualColourOffTable() {
        var game = SnookerRulesSession(state = SnookerRulesState(ballOn = BallOn.ANY_COLOUR))
        game = SnookerRulesEngine.foul(game, FoulType.MISS, declaredBallOnValue = 6, opponentSnookered = true, timestampMillis = 1)
        game = SnookerRulesEngine.nominateFreeBall(game, SnookerBall.RED)
        game = SnookerRulesEngine.nominateColour(game, SnookerBall.PINK)
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.RED, SnookerBall.PINK), 2)
        assertEquals(12, game.state.score(PlayerId.TWO))
        assertEquals(15, game.state.redsRemaining)
        assertFalse(SnookerBall.PINK in game.state.coloursOnTable)
        assertEquals(BallOn.RED, game.state.ballOn)
    }

    @Test fun endVisitEndsBreakAndChangesPlayer() {
        var game = SnookerRulesEngine.pot(SnookerRulesSession(), setOf(SnookerBall.RED), 1)
        assertEquals(1, game.state.currentBreak)
        game = SnookerRulesEngine.endVisit(game, 2)
        assertEquals(PlayerId.TWO, game.state.activePlayer)
        assertEquals(0, game.state.currentBreak)
    }

    @Test fun undoRestoresScoresBallStateAndEventHistory() {
        val initial = SnookerRulesSession()
        val potted = SnookerRulesEngine.pot(initial, setOf(SnookerBall.RED), 1)
        val undone = SnookerRulesEngine.undo(potted)
        assertEquals(initial.state, undone.state)
        assertEquals(initial.events, undone.events)
    }

    @Test fun tiedFinalBlackFoulCreatesRespottedBlackAndPotWinsFrame() {
        val state = SnookerRulesState(
            scores = mapOf(PlayerId.ONE to 7, PlayerId.TWO to 0),
            redsRemaining = 0, ballOn = BallOn.BLACK,
            coloursOnTable = setOf(SnookerBall.BLACK)
        )
        var game = SnookerRulesEngine.foul(
            SnookerRulesSession(state), FoulType.CUE_BALL_POTTED,
            blackPottedOnFoul = true, timestampMillis = 1
        )
        assertTrue(game.state.respottedBlack)
        assertFalse(game.state.frameFinished)
        assertEquals(PlayerId.TWO, game.state.activePlayer)
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.BLACK), 2)
        assertTrue(game.state.frameFinished)
        assertEquals(PlayerId.TWO, game.state.frameWinner)
        assertEquals(14, game.state.score(PlayerId.TWO))
    }

    @Test fun foulOnRespottedBlackAwardsFrameImmediately() {
        val state = SnookerRulesState(
            redsRemaining = 0, ballOn = BallOn.BLACK,
            coloursOnTable = setOf(SnookerBall.BLACK),
            respottedBlack = true
        )
        val game = SnookerRulesEngine.foul(
            SnookerRulesSession(state), FoulType.DOUBLE_HIT, timestampMillis = 3
        )
        assertTrue(game.state.frameFinished)
        assertEquals(PlayerId.TWO, game.state.frameWinner)
        assertEquals(0, game.events.single().penalty)
    }

    @Test fun eventSequenceAndTimestampAreStableAndOrdered() {
        var game = SnookerRulesSession()
        game = SnookerRulesEngine.pot(game, setOf(SnookerBall.RED), 1234)
        game = SnookerRulesEngine.endVisit(game, 5678)
        assertEquals(listOf(1, 2), game.events.map { it.sequence })
        assertEquals(listOf(1234L, 5678L), game.events.map { it.timestampMillis })
        assertEquals(listOf("event-1", "event-2"), game.events.map { it.eventId })
    }
}

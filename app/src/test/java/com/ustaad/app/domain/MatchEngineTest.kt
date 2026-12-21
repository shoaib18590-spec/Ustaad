package com.ustaad.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MatchEngineTest {
    private fun session() = MatchSession(MatchState(mapOf(
        PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
        PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
    )))

    @Test fun manualPointsIncreaseScoreAndBreak() {
        val result = MatchEngine.addManualPoints(session(), 27).state.player(PlayerId.ONE)
        assertEquals(27, result.score)
        assertEquals(27, result.currentBreak)
        assertEquals(27, result.highestBreak)
    }

    @Test fun completedVisitAddsPointsResetsBreakAndAutomaticallyPassesTurn() {
        val result = MatchEngine.addVisitPoints(session(), 24).state
        assertEquals(24, result.player(PlayerId.ONE).score)
        assertEquals(0, result.player(PlayerId.ONE).currentBreak)
        assertEquals(24, result.player(PlayerId.ONE).highestBreak)
        assertEquals(PlayerId.TWO, result.activePlayer)
    }

    @Test fun undoCompletedVisitRestoresScoreAndTurnTogether() {
        val original = session()
        val completedVisit = MatchEngine.addVisitPoints(original, 18)
        val undone = MatchEngine.undo(completedVisit)
        assertEquals(original.state, undone.state)
    }
    @Test fun highestBreakSurvivesTurnSwitch() {
        val afterBreak = MatchEngine.addManualPoints(session(), 42)
        val afterSwitch = MatchEngine.switchTurn(afterBreak)
        val player = afterSwitch.state.player(PlayerId.ONE)
        assertEquals(0, player.currentBreak)
        assertEquals(42, player.highestBreak)
    }

    @Test fun foulAwardsOpponentAndEndsOffendersBreak() {
        val scoring = MatchEngine.addManualPoints(session(), 18)
        val result = MatchEngine.foul(scoring, 6).state
        assertEquals(6, result.player(PlayerId.TWO).score)
        assertEquals(0, result.player(PlayerId.ONE).currentBreak)
    }

    @Test fun foulPassesTurnToOpponentByDefault() {
        val result = MatchEngine.foul(MatchEngine.addManualPoints(session(), 18), 6).state
        assertEquals(PlayerId.TWO, result.activePlayer)
    }

    @Test fun foulerCanBeRequiredToPlayAgain() {
        val result = MatchEngine.foul(MatchEngine.addManualPoints(session(), 14), 4, true).state
        assertEquals(4, result.player(PlayerId.TWO).score)
        assertEquals(PlayerId.ONE, result.activePlayer)
        assertEquals(0, result.player(PlayerId.ONE).currentBreak)
    }

    private fun tiedSession(): MatchSession {
        val first = MatchEngine.addManualPoints(session(), 20)
        return MatchEngine.addManualPoints(MatchEngine.switchTurn(first), 20)
    }

    @Test fun respottedBlackCanBeStartedAndPotted() {
        val respot = MatchEngine.startRespottedBlack(tiedSession(), PlayerId.TWO)
        assertEquals(true, respot.state.respottedBlack)
        assertEquals(PlayerId.TWO, respot.state.activePlayer)
        val finished = MatchEngine.potRespottedBlack(respot).state
        assertEquals(true, finished.frameFinished)
        assertEquals(PlayerId.TWO, finished.frameWinner)
        assertEquals(1, finished.player(PlayerId.TWO).framesWon)
        assertEquals(27, finished.player(PlayerId.TWO).score)
    }

    @Test fun foulOnRespottedBlackImmediatelyAwardsFrameToOpponent() {
        val respot = MatchEngine.startRespottedBlack(tiedSession(), PlayerId.ONE)
        val finished = MatchEngine.foulOnRespottedBlack(respot).state
        assertEquals(true, finished.frameFinished)
        assertEquals(PlayerId.TWO, finished.frameWinner)
        assertEquals(1, finished.player(PlayerId.TWO).framesWon)
    }

    @Test fun frameEventHistoryResetsForEachNewFrame() {
        val firstFrame = MatchEngine.addManualPoints(session(), 18)
        val finished = MatchEngine.finishFrame(firstFrame, PlayerId.ONE)
        val nextFrame = MatchEngine.newFrame(finished)
        assertEquals(emptyList<String>(), nextFrame.state.frameEvents)
        assertEquals(PlayerId.TWO, nextFrame.state.frameBreaker)
        assertEquals(PlayerId.TWO, nextFrame.state.activePlayer)
        val secondFrame = MatchEngine.addManualPoints(nextFrame, 7)
        assertEquals(listOf("Added 7 points to Naeem"), secondFrame.state.frameEvents)
    }

    @Test fun nextFrameBreakerAlternatesEvenWhenPreviousBreakerWinsAfterOpponentTakesTurn() {
        val openingBreak = MatchEngine.addManualPoints(session(), 20)
        val opponentVisit = MatchEngine.addManualPoints(MatchEngine.switchTurn(openingBreak), 10)
        val finished = MatchEngine.finishFrame(opponentVisit, PlayerId.ONE)
        val nextFrame = MatchEngine.newFrame(finished)
        assertEquals(PlayerId.ONE, finished.state.frameWinner)
        assertEquals(PlayerId.TWO, nextFrame.state.frameBreaker)
        assertEquals(PlayerId.TWO, nextFrame.state.activePlayer)
    }

    @Test fun undoRestoresPreviousState() {
        val original = session()
        val changed = MatchEngine.addManualPoints(original, 15)
        val undone = MatchEngine.undo(changed)
        assertEquals(original.state, undone.state)
        assertEquals(0, undone.undo.size)
    }

    @Test fun tiedFrameCannotBeFinished() {
        val tied = MatchEngine.addManualPoints(session(), 10)
        val equal = MatchEngine.addManualPoints(MatchEngine.switchTurn(tied), 10)
        val result = MatchEngine.finishFrame(equal, PlayerId.ONE)
        assertEquals(false, result.state.frameFinished)
        assertEquals(null, result.state.frameWinner)
    }

    @Test fun correctPlayerWinsFrame() {
        val scoring = MatchEngine.addManualPoints(session(), 35)
        val result = MatchEngine.finishFrame(scoring, PlayerId.ONE)
        assertEquals(true, result.state.frameFinished)
        assertEquals(1, result.state.player(PlayerId.ONE).framesWon)
    }

    @Test fun avatarStatesFollowScoreAndTurn() {
        var state = session().state
        assertEquals(AvatarState.ACTIVE, AvatarResolver.resolve(state, PlayerId.ONE))
        state = MatchEngine.addManualPoints(MatchSession(state), 25).state
        assertEquals(AvatarState.GRINNING, AvatarResolver.resolve(state, PlayerId.ONE))
        assertEquals(AvatarState.CRYING, AvatarResolver.resolve(state, PlayerId.TWO))
    }
}

class RivalryStatsTest {
    private val zone = ZoneId.of("Europe/London")
    private val today = LocalDate.of(2026, 12, 16)

    private fun frame(day: Int, winner: PlayerId) = FrameRecord(
        frameNumber = day,
        completedAtMillis = today.withDayOfMonth(day).atStartOfDay(zone).toInstant().toEpochMilli(),
        shoaibScore = 40,
        naeemScore = 20,
        winner = winner,
        events = emptyList(),
        highestBreak = 20
    )

    @Test fun dailyCountsOnlyToday() {
        val result = RivalryStats.calculate(
            listOf(frame(15, PlayerId.ONE), frame(16, PlayerId.TWO)),
            RivalryPeriod.DAILY, today, zone
        )
        assertEquals(0, result.shoaib)
        assertEquals(1, result.naeem)
    }

    @Test fun weeklyStartsOnMonday() {
        val result = RivalryStats.calculate(
            listOf(frame(13, PlayerId.ONE), frame(15, PlayerId.TWO), frame(16, PlayerId.ONE)),
            RivalryPeriod.WEEKLY, today, zone
        )
        assertEquals(1, result.shoaib)
        assertEquals(1, result.naeem)
    }

    @Test fun monthlyAndYearlyPeriodsIncludeCurrentMonthAndYear() {
        val result = RivalryStats.calculate(
            listOf(frame(1, PlayerId.ONE), frame(16, PlayerId.TWO)),
            RivalryPeriod.MONTHLY, today, zone
        )
        assertEquals(1, result.shoaib)
        assertEquals(1, result.naeem)
        val yearly = RivalryStats.calculate(
            listOf(frame(1, PlayerId.ONE), frame(16, PlayerId.TWO)),
            RivalryPeriod.YEARLY, today, zone
        )
        assertEquals(1, yearly.shoaib)
        assertEquals(1, yearly.naeem)
    }

    @Test fun tiedWinsHaveNoLeader() {
        val result = RivalryStats.calculate(
            listOf(frame(16, PlayerId.ONE), frame(16, PlayerId.TWO)),
            RivalryPeriod.DAILY, today, zone
        )
        assertEquals(null, result.leader())
    }
}


class FrameArchiveManagerTest {
    private fun session() = MatchSession(MatchState(mapOf(
        PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
        PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
    )))

    @Test fun completedFrameRemainsArchivedWhenNextFrameStarts() {
        val initial = session()
        val completed = MatchEngine.finishFrame(MatchEngine.addManualPoints(initial, 31), PlayerId.ONE)
        val archived = FrameArchiveManager.applyTransition(MatchArchive(), initial.state, completed.state, 1234L)
        val nextFrame = MatchEngine.newFrame(completed)
        val afterStartingNext = FrameArchiveManager.applyTransition(archived, completed.state, nextFrame.state, 2345L)
        assertEquals(1, afterStartingNext.totalFrames)
        assertEquals(31, afterStartingNext.frames.single().shoaibScore)
        assertEquals(PlayerId.ONE, afterStartingNext.frames.single().winner)
    }

    @Test fun undoingFrameCompletionRemovesItsArchiveRecord() {
        val initial = session()
        val completed = MatchEngine.finishFrame(MatchEngine.addManualPoints(initial, 22), PlayerId.ONE)
        val archived = FrameArchiveManager.applyTransition(MatchArchive(), initial.state, completed.state, 1234L)
        val undone = MatchEngine.undo(completed)
        val afterUndo = FrameArchiveManager.applyTransition(
            archived, completed.state, undone.state, 2345L,
            recordFrameCompletion = false, removeFrameRecordOnUndo = true
        )
        assertEquals(0, afterUndo.totalFrames)
    }

    @Test fun undoingFrameCompletionKeepsSameNumberFramesFromOtherMatches() {
        val initial = session()
        val completed = MatchEngine.finishFrame(MatchEngine.addManualPoints(initial, 19), PlayerId.ONE)
        val otherMatch = FrameRecord(
            frameNumber = 1,
            completedAtMillis = 999L,
            shoaibScore = 10,
            naeemScore = 5,
            winner = PlayerId.ONE,
            events = emptyList(),
            highestBreak = 10,
            matchId = "other-match",
            frameId = "other-match-frame-1"
        )
        val archived = FrameArchiveManager.applyTransition(
            MatchArchive(listOf(otherMatch)), initial.state, completed.state, 1234L
        )
        val undone = MatchEngine.undo(completed)
        val afterUndo = FrameArchiveManager.applyTransition(
            archived, completed.state, undone.state, 2345L,
            recordFrameCompletion = false, removeFrameRecordOnUndo = true
        )
        assertEquals(1, afterUndo.totalFrames)
        assertEquals("other-match-frame-1", afterUndo.frames.single().frameId)
    }

    @Test fun undoingNewFrameDoesNotDuplicateCompletedFrame() {
        val initial = session()
        val completed = MatchEngine.finishFrame(MatchEngine.addManualPoints(initial, 19), PlayerId.ONE)
        val archived = FrameArchiveManager.applyTransition(MatchArchive(), initial.state, completed.state, 1234L)
        val nextFrame = MatchEngine.newFrame(completed)
        val afterStart = FrameArchiveManager.applyTransition(archived, completed.state, nextFrame.state, 2345L)
        val undoNewFrame = MatchEngine.undo(nextFrame)
        val afterUndoNewFrame = FrameArchiveManager.applyTransition(
            afterStart, nextFrame.state, undoNewFrame.state, 3456L, recordFrameCompletion = false
        )
        assertEquals(1, afterUndoNewFrame.totalFrames)
        assertEquals(19, afterUndoNewFrame.frames.single().shoaibScore)
    }
}


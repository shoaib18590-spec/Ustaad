package com.ustaad.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameArchiveManagerTest {
    @Test fun endingMatchCreatesCompletedMatchRecordAndPreservesUnfinishedFrame() {
        val previous = MatchState(
            players = mapOf(
                PlayerId.ONE to Player(PlayerId.ONE, "Shoaib", score = 18, framesWon = 2),
                PlayerId.TWO to Player(PlayerId.TWO, "Naeem", score = 12, framesWon = 1)
            ),
            frameNumber = 4,
            matchId = "match-42",
            frameId = "match-42-frame-4"
        )
        val next = previous.copy(matchFinished = true)
        val archive = MatchArchive(listOf(FrameRecord(
            frameNumber = 1, completedAtMillis = 10, shoaibScore = 80, naeemScore = 42,
            winner = PlayerId.ONE, events = emptyList(), highestBreak = 80,
            matchId = "match-42", frameId = "match-42-frame-1"
        )))
        val result = FrameArchiveManager.applyTransition(archive, previous, next, 99)
        val record = result.matches.single()

        assertEquals("match-42", record.matchId)
        assertEquals(2, record.shoaibFramesWon)
        assertEquals(1, record.naeemFramesWon)
        assertEquals(1, record.completedFrameCount)
        assertEquals(4, record.unfinishedFrameNumber)
        assertEquals(18, record.unfinishedShoaibScore)
        assertEquals(12, record.unfinishedNaeemScore)
        assertEquals(PlayerId.ONE, record.winner)
    }

    @Test fun undoingMatchEndRemovesOnlyTheCompletedMatchRecord() {
        val frame = FrameRecord(
            frameNumber = 1, completedAtMillis = 10, shoaibScore = 80, naeemScore = 42,
            winner = PlayerId.ONE, events = emptyList(), highestBreak = 80,
            matchId = "match-42", frameId = "match-42-frame-1"
        )
        val record = MatchRecord("match-42", 99, 1, 0, 1)
        val players = mapOf(
            PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
            PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
        )
        val previous = MatchState(players = players, matchFinished = true, matchId = "match-42")
        val next = previous.copy(matchFinished = false)
        val result = FrameArchiveManager.applyTransition(
            MatchArchive(listOf(frame), listOf(record)),
            previous, next, 100,
            removeMatchRecordOnUndo = true
        )

        assertEquals(listOf(frame), result.frames)
        assertEquals(emptyList<MatchRecord>(), result.matches)
    }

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

    @Test fun tiedFrameCannotEnterTheCompletedFrameArchive() {
        val players = mapOf(
            PlayerId.ONE to Player(PlayerId.ONE, "Shoaib", score = 42),
            PlayerId.TWO to Player(PlayerId.TWO, "Naeem", score = 42)
        )
        val previous = MatchState(players = players, matchId = "tie-check", frameId = "tie-check-frame-1")
        val invalidCompletion = previous.copy(frameFinished = true, frameWinner = PlayerId.ONE)
        val result = FrameArchiveManager.applyTransition(
            MatchArchive(), previous, invalidCompletion, 1234L
        )
        assertEquals(0, result.totalFrames)
    }

}

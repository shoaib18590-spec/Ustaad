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
}

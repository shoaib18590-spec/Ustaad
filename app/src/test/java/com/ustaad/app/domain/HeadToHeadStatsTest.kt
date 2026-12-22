package com.ustaad.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HeadToHeadStatsTest {
    private fun match(id: Int, date: LocalDate, winner: PlayerId?): MatchRecord =
        MatchRecord(
            matchId = "m$id",
            completedAtMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            shoaibFramesWon = if (winner == PlayerId.ONE) 3 else 1,
            naeemFramesWon = if (winner == PlayerId.TWO) 3 else 1,
            completedFrameCount = 4
        )

    @Test fun allTimeCountsCompletedMatchWinnersAndIgnoresTies() {
        val matches = listOf(
            match(1, LocalDate.of(2026, 1, 1), PlayerId.ONE),
            match(2, LocalDate.of(2026, 1, 2), PlayerId.TWO),
            match(3, LocalDate.of(2026, 1, 3), null)
        )
        val wins = RivalryStats.calculateMatches(matches, HeadToHeadFilter.ALL_TIME)
        assertEquals(1, wins.shoaib)
        assertEquals(1, wins.naeem)
    }

    @Test fun lastFiveAndLastTenSelectMostRecentCompletedMatches() {
        val matches = (1..12).map { index ->
            match(index, LocalDate.of(2026, 1, index), if (index % 2 == 0) PlayerId.TWO else PlayerId.ONE)
        }
        val five = RivalryStats.selectMatches(matches, HeadToHeadFilter.LAST_FIVE)
        val ten = RivalryStats.selectMatches(matches, HeadToHeadFilter.LAST_TEN)
        assertEquals(listOf("m8", "m9", "m10", "m11", "m12"), five.map { it.matchId })
        assertEquals(10, ten.size)
    }

    @Test fun dateRangeIncludesBothBoundaryDates() {
        val matches = listOf(
            match(1, LocalDate.of(2026, 2, 1), PlayerId.ONE),
            match(2, LocalDate.of(2026, 2, 2), PlayerId.TWO),
            match(3, LocalDate.of(2026, 2, 3), PlayerId.ONE)
        )
        val selected = RivalryStats.selectMatches(
            matches,
            HeadToHeadFilter.DATE_RANGE,
            LocalDate.of(2026, 2, 2),
            LocalDate.of(2026, 2, 3),
            ZoneOffset.UTC
        )
        assertEquals(listOf("m2", "m3"), selected.map { it.matchId })
    }
}

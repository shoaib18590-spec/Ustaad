package com.ustaad.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

class HeadToHeadStatsTest {
    private val zone = ZoneOffset.UTC

    private fun match(id: Int, date: LocalDate, winner: PlayerId?): MatchRecord =
        MatchRecord(
            matchId = "m$id",
            completedAtMillis = date.atStartOfDay(zone).toInstant().toEpochMilli(),
            shoaibFramesWon = if (winner == PlayerId.ONE) 3 else 1,
            naeemFramesWon = if (winner == PlayerId.TWO) 3 else 1,
            completedFrameCount = 4
        )

    @Test fun weeklyMonthlyAndYearlyFiltersSelectTheExpectedCompletedMatches() {
        val today = LocalDate.now(zone)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val previousWeek = weekStart.minusDays(1)
        val previousMonth = today.withDayOfMonth(1).minusDays(1)
        val previousYear = today.withDayOfYear(1).minusDays(1)
        val matches = listOf(
            match(1, previousYear, PlayerId.TWO),
            match(2, previousMonth, PlayerId.ONE),
            match(3, previousWeek, PlayerId.TWO),
            match(4, weekStart, PlayerId.ONE),
            match(5, today, PlayerId.TWO)
        )

        val weekly = RivalryStats.selectMatches(matches, HeadToHeadFilter.WEEKLY, zone = zone)
        val monthly = RivalryStats.selectMatches(matches, HeadToHeadFilter.MONTHLY, zone = zone)
        val yearly = RivalryStats.selectMatches(matches, HeadToHeadFilter.YEARLY, zone = zone)

        assertEquals(listOf("m4", "m5"), weekly.map { it.matchId })
        assertEquals(listOf("m3", "m4", "m5"), monthly.map { it.matchId })
        assertEquals(listOf("m2", "m3", "m4", "m5"), yearly.map { it.matchId })
    }

    @Test fun headToHeadFrameWinsUpdateFromCompletedFramesWithoutWaitingForMatchEnd() {
        val today = LocalDate.now(zone)
        val frames = listOf(
            FrameRecord(
                frameNumber = 1, completedAtMillis = today.atStartOfDay(zone).toInstant().toEpochMilli(),
                shoaibScore = 72, naeemScore = 31, winner = PlayerId.ONE,
                events = emptyList(), highestBreak = 45, matchId = "still-open-match",
                frameId = "still-open-match-frame-1"
            ),
            FrameRecord(
                frameNumber = 2, completedAtMillis = today.atStartOfDay(zone).plusSeconds(3600).toInstant().toEpochMilli(),
                shoaibScore = 18, naeemScore = 88, winner = PlayerId.TWO,
                events = emptyList(), highestBreak = 63, matchId = "still-open-match",
                frameId = "still-open-match-frame-2"
            ),
            FrameRecord(
                frameNumber = 3, completedAtMillis = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                shoaibScore = 54, naeemScore = 20, winner = PlayerId.ONE,
                events = emptyList(), highestBreak = 38, matchId = "previous-day-match",
                frameId = "previous-day-match-frame-1"
            )
        )

        val weekly = RivalryStats.calculate(frames, RivalryPeriod.WEEKLY, today, zone)
        val monthly = RivalryStats.calculate(frames, RivalryPeriod.MONTHLY, today, zone)
        val yearly = RivalryStats.calculate(frames, RivalryPeriod.YEARLY, today, zone)

        // The open match has no MatchRecord yet, but both completed frames count immediately.
        assertEquals(1, weekly.shoaib)
        assertEquals(1, weekly.naeem)
        assertEquals(2, monthly.shoaib)
        assertEquals(1, monthly.naeem)
        assertEquals(2, yearly.shoaib)
        assertEquals(1, yearly.naeem)
    }

    @Test fun weeklyMonthlyAndYearlyFiltersCalculateCompletedMatchWinners() {
        val today = LocalDate.now(zone)
        val matches = listOf(
            match(1, today, PlayerId.ONE),
            match(2, today, PlayerId.TWO),
            match(3, today, null)
        )

        val weekly = RivalryStats.calculateMatches(matches, HeadToHeadFilter.WEEKLY, zone = zone)
        val monthly = RivalryStats.calculateMatches(matches, HeadToHeadFilter.MONTHLY, zone = zone)
        val yearly = RivalryStats.calculateMatches(matches, HeadToHeadFilter.YEARLY, zone = zone)

        for (wins in listOf(weekly, monthly, yearly)) {
            assertEquals(1, wins.shoaib)
            assertEquals(1, wins.naeem)
        }
    }
}

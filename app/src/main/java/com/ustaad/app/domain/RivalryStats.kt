package com.ustaad.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

enum class RivalryPeriod { DAILY, WEEKLY, MONTHLY, YEARLY }
enum class HeadToHeadFilter { ALL_TIME, LAST_FIVE, LAST_TEN, DATE_RANGE }

data class RivalryWins(val shoaib: Int, val naeem: Int) {
    fun leader(): PlayerId? = when {
        shoaib > naeem -> PlayerId.ONE
        naeem > shoaib -> PlayerId.TWO
        else -> null
    }
}

object RivalryStats {
    fun selectMatches(
        matches: List<MatchRecord>,
        filter: HeadToHeadFilter,
        rangeStart: LocalDate = LocalDate.now().minusMonths(1),
        rangeEnd: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<MatchRecord> {
        val ordered = matches.sortedBy { it.completedAtMillis }
        return when (filter) {
            HeadToHeadFilter.ALL_TIME -> ordered
            HeadToHeadFilter.LAST_FIVE -> ordered.takeLast(5)
            HeadToHeadFilter.LAST_TEN -> ordered.takeLast(10)
            HeadToHeadFilter.DATE_RANGE -> ordered.filter { match ->
                val date = Instant.ofEpochMilli(match.completedAtMillis).atZone(zone).toLocalDate()
                !date.isBefore(rangeStart) && !date.isAfter(rangeEnd)
            }
        }
    }

    fun calculateMatches(
        matches: List<MatchRecord>,
        filter: HeadToHeadFilter,
        rangeStart: LocalDate = LocalDate.now().minusMonths(1),
        rangeEnd: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): RivalryWins {
        val selected = selectMatches(matches, filter, rangeStart, rangeEnd, zone)
        return RivalryWins(
            selected.count { it.winner == PlayerId.ONE },
            selected.count { it.winner == PlayerId.TWO }
        )
    }

    fun calculate(
        frames: List<FrameRecord>,
        period: RivalryPeriod,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): RivalryWins {
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        fun included(frame: FrameRecord): Boolean {
            val date = Instant.ofEpochMilli(frame.completedAtMillis).atZone(zone).toLocalDate()
            return when (period) {
                RivalryPeriod.DAILY -> date == today
                RivalryPeriod.WEEKLY -> !date.isBefore(weekStart) && !date.isAfter(today)
                RivalryPeriod.MONTHLY -> YearMonth.from(date) == YearMonth.from(today)
                RivalryPeriod.YEARLY -> date.year == today.year
            }
        }
        return RivalryWins(
            frames.count { it.winner == PlayerId.ONE && included(it) },
            frames.count { it.winner == PlayerId.TWO && included(it) }
        )
    }
}

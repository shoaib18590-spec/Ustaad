package com.ustaad.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

enum class RivalryPeriod { DAILY, WEEKLY, MONTHLY, YEARLY }

data class RivalryWins(val shoaib: Int, val naeem: Int) {
    fun leader(): PlayerId? = when {
        shoaib > naeem -> PlayerId.ONE
        naeem > shoaib -> PlayerId.TWO
        else -> null
    }
}

object RivalryStats {
    fun calculateMatches(
        matches: List<MatchRecord>,
        period: RivalryPeriod,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): RivalryWins {
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        fun included(match: MatchRecord): Boolean {
            val date = Instant.ofEpochMilli(match.completedAtMillis).atZone(zone).toLocalDate()
            return when (period) {
                RivalryPeriod.DAILY -> date == today
                RivalryPeriod.WEEKLY -> !date.isBefore(weekStart) && !date.isAfter(today)
                RivalryPeriod.MONTHLY -> YearMonth.from(date) == YearMonth.from(today)
                RivalryPeriod.YEARLY -> date.year == today.year
            }
        }
        return RivalryWins(
            matches.count { it.winner == PlayerId.ONE && included(it) },
            matches.count { it.winner == PlayerId.TWO && included(it) }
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

package com.ustaad.app.domain

data class FrameRecord(
    val frameNumber: Int,
    val completedAtMillis: Long,
    val shoaibScore: Int,
    val naeemScore: Int,
    val winner: PlayerId,
    val events: List<String>,
    val highestBreak: Int,
    val shoaibHighestBreak: Int = 0,
    val naeemHighestBreak: Int = 0,
    val matchId: String = "legacy-match",
    val frameId: String = "legacy-frame-$frameNumber",
    val scoringEvents: List<RulesEvent> = emptyList()
)

data class MatchRecord(
    val matchId: String,
    val completedAtMillis: Long,
    val shoaibFramesWon: Int,
    val naeemFramesWon: Int,
    val completedFrameCount: Int,
    val unfinishedFrameNumber: Int? = null,
    val unfinishedShoaibScore: Int = 0,
    val unfinishedNaeemScore: Int = 0
) {
    val winner: PlayerId? get() = when {
        shoaibFramesWon > naeemFramesWon -> PlayerId.ONE
        naeemFramesWon > shoaibFramesWon -> PlayerId.TWO
        else -> null
    }
}

data class MatchArchive(
    val frames: List<FrameRecord> = emptyList(),
    val matches: List<MatchRecord> = emptyList()
) {
    val totalFrames: Int get() = frames.size
    val totalMatches: Int get() = matches.size
    val shoaibMatchWins: Int get() = matches.count { it.winner == PlayerId.ONE }
    val naeemMatchWins: Int get() = matches.count { it.winner == PlayerId.TWO }
    val shoaibWins: Int get() = frames.count { it.winner == PlayerId.ONE }
    val naeemWins: Int get() = frames.count { it.winner == PlayerId.TWO }
    val shoaibPoints: Int get() = frames.sumOf { it.shoaibScore }
    val naeemPoints: Int get() = frames.sumOf { it.naeemScore }
    val highestBreak: Int get() = frames.maxOfOrNull { it.highestBreak } ?: 0

    /** Filters only records explicitly tagged as generated test data. */
    fun withoutDemoFrames(): MatchArchive = MatchArchive(
        frames.filterNot { frame -> frame.events.any { it.startsWith("SAMPLE TEST DATA") } },
        matches
    )
}

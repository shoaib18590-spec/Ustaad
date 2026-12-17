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
    val naeemHighestBreak: Int = 0
)

data class MatchArchive(
    val frames: List<FrameRecord> = emptyList()
) {
    val totalFrames: Int get() = frames.size
    val shoaibWins: Int get() = frames.count { it.winner == PlayerId.ONE }
    val naeemWins: Int get() = frames.count { it.winner == PlayerId.TWO }
    val shoaibPoints: Int get() = frames.sumOf { it.shoaibScore }
    val naeemPoints: Int get() = frames.sumOf { it.naeemScore }
    val highestBreak: Int get() = frames.maxOfOrNull { it.highestBreak } ?: 0

    /** Removes legacy synthetic demo records without touching genuine match history. */
    fun withoutDemoFrames(): MatchArchive =
        MatchArchive(frames.filterNot { frame ->
            frame.events.any { it.startsWith("SAMPLE TEST DATA") }
        })
}

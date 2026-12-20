package com.ustaad.app.domain

/**
 * Applies a match-state transition to the completed-frame archive.
 * Keeping this pure makes archive retention and undo behavior independently testable.
 */
object FrameArchiveManager {
    fun applyTransition(
        archive: MatchArchive,
        previous: MatchState,
        next: MatchState,
        completedAtMillis: Long,
        recordFrameCompletion: Boolean = true,
        removeFrameRecordOnUndo: Boolean = false
    ): MatchArchive {
        var result = archive
        if (removeFrameRecordOnUndo && previous.frameFinished && !next.frameFinished) {
            result = MatchArchive(result.frames.filterNot { it.frameNumber == previous.frameNumber })
        }
        if (recordFrameCompletion && !previous.frameFinished && next.frameFinished) {
            val winner = next.frameWinner ?: return result
            result = MatchArchive(result.frames + FrameRecord(
                frameNumber = previous.frameNumber,
                completedAtMillis = completedAtMillis,
                shoaibScore = next.player(PlayerId.ONE).score,
                naeemScore = next.player(PlayerId.TWO).score,
                winner = winner,
                events = next.frameEvents,
                highestBreak = maxOf(
                    next.player(PlayerId.ONE).highestBreak,
                    next.player(PlayerId.TWO).highestBreak
                ),
                shoaibHighestBreak = next.player(PlayerId.ONE).highestBreak,
                naeemHighestBreak = next.player(PlayerId.TWO).highestBreak,
                matchId = next.matchId,
                frameId = next.frameId,
                scoringEvents = next.snookerRulesEvents
            ))
        }
        return result
    }
}

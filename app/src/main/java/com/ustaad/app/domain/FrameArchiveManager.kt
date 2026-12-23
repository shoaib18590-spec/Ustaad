package com.ustaad.app.domain

/**
 * Applies match-state transitions to the completed-frame and completed-match archives.
 * Keeping this pure makes archive retention and undo behavior independently testable.
 */
object FrameArchiveManager {
    fun applyTransition(
        archive: MatchArchive,
        previous: MatchState,
        next: MatchState,
        completedAtMillis: Long,
        recordFrameCompletion: Boolean = true,
        removeFrameRecordOnUndo: Boolean = false,
        removeMatchRecordOnUndo: Boolean = false
    ): MatchArchive {
        var result = archive
        if (removeFrameRecordOnUndo && previous.frameFinished && !next.frameFinished) {
            result = MatchArchive(
                result.frames.filterNot { it.frameId == previous.frameId },
                result.matches
            )
        }
        if (removeMatchRecordOnUndo && previous.matchFinished && !next.matchFinished) {
            result = MatchArchive(
                result.frames,
                result.matches.filterNot { it.matchId == previous.matchId }
            )
        }
        if (recordFrameCompletion && !previous.frameFinished && next.frameFinished) {
            val winner = next.frameWinner ?: return result
            if (next.player(winner).score <= next.player(winner.other()).score) return result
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
            ), result.matches)
        }
        if (!previous.matchFinished && next.matchFinished) {
            val matchFrames = result.frames.filter { it.matchId == next.matchId }
            val record = MatchRecord(
                matchId = next.matchId,
                completedAtMillis = completedAtMillis,
                shoaibFramesWon = next.player(PlayerId.ONE).framesWon,
                naeemFramesWon = next.player(PlayerId.TWO).framesWon,
                completedFrameCount = matchFrames.size,
                unfinishedFrameNumber = if (next.frameFinished) null else next.frameNumber,
                unfinishedShoaibScore = if (next.frameFinished) 0 else next.player(PlayerId.ONE).score,
                unfinishedNaeemScore = if (next.frameFinished) 0 else next.player(PlayerId.TWO).score
            )
            result = MatchArchive(
                result.frames,
                result.matches.filterNot { it.matchId == next.matchId } + record
            )
        }
        return result
    }
}

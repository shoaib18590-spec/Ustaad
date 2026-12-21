package com.ustaad.app.domain

data class ScoringState(
    val shoaibScore: Int = 0,
    val naeemScore: Int = 0,
    val activePlayer: String = "Shoaib",
    val currentBreak: Int = 0,
    val shoaibHighestBreak: Int = 0,
    val naeemHighestBreak: Int = 0,
    val frameNumber: Int = 1,
    val shoaibFrames: Int = 0,
    val naeemFrames: Int = 0,
    val redsRemaining: Int = 15,
    val redNext: Boolean = true,
    val frameComplete: Boolean = false,
    val matchComplete: Boolean = false,
    val events: List<ScoringEvent> = emptyList()
)

data class ScoringEvent(
    val player: String,
    val kind: String,
    val value: Int,
    val frame: Int,
    val timestamp: Long = System.currentTimeMillis()
)

object ScoringEngine {
    fun pot(state: ScoringState, value: Int): ScoringState {
        require(value in 1..7)
        require(!state.frameComplete && !state.matchComplete)
        require(if (state.redNext) value == 1 else value in 2..7) {
            "That ball is not valid in the current scoring sequence."
        }
        val isShoaib = state.activePlayer == "Shoaib"
        val score = if (isShoaib) state.shoaibScore + value else state.naeemScore + value
        val current = state.currentBreak + value
        val next = state.copy(
            shoaibScore = if (isShoaib) score else state.shoaibScore,
            naeemScore = if (isShoaib) state.naeemScore else score,
            currentBreak = current,
            shoaibHighestBreak = if (isShoaib) maxOf(state.shoaibHighestBreak, current) else state.shoaibHighestBreak,
            naeemHighestBreak = if (!isShoaib) maxOf(state.naeemHighestBreak, current) else state.naeemHighestBreak,
            redsRemaining = if (value == 1) (state.redsRemaining - 1).coerceAtLeast(0) else state.redsRemaining,
            redNext = if (value == 1) false else state.redsRemaining > 0,
            events = state.events + ScoringEvent(state.activePlayer, "POT", value, state.frameNumber)
        )
        return next
    }

    fun handover(state: ScoringState): ScoringState {
        require(!state.frameComplete && !state.matchComplete)
        return state.copy(
            activePlayer = other(state.activePlayer),
            currentBreak = 0,
            redNext = true,
            events = state.events + ScoringEvent(state.activePlayer, "HANDOVER", 0, state.frameNumber)
        )
    }

    fun foul(state: ScoringState, value: Int): ScoringState {
        require(value in 4..7)
        require(!state.frameComplete && !state.matchComplete)
        val offender = state.activePlayer
        val opponent = other(offender)
        return state.copy(
            shoaibScore = state.shoaibScore + if (opponent == "Shoaib") value else 0,
            naeemScore = state.naeemScore + if (opponent == "Naeem") value else 0,
            activePlayer = opponent,
            currentBreak = 0,
            redNext = true,
            events = state.events + ScoringEvent(offender, "FOUL", value, state.frameNumber)
        )
    }

    fun undo(state: ScoringState, previous: ScoringState?): ScoringState =
        previous ?: state

    fun nextFrame(state: ScoringState): ScoringState {
        require(state.frameComplete && !state.matchComplete)
        return state.copy(
            shoaibScore = 0, naeemScore = 0, currentBreak = 0,
            frameNumber = state.frameNumber + 1, redsRemaining = 15,
            redNext = true, frameComplete = false,
            activePlayer = other(state.activePlayer),
            events = state.events
        )
    }

    fun endMatch(state: ScoringState): ScoringState =
        state.copy(matchComplete = true)

    fun completeFrame(state: ScoringState): ScoringState {
        require(!state.frameComplete && !state.matchComplete)
        require(state.shoaibScore != state.naeemScore) { "A tied frame needs to be resolved before completion." }
        val winner = if (state.shoaibScore > state.naeemScore) "Shoaib" else "Naeem"
        return state.copy(
            frameComplete = true,
            shoaibFrames = state.shoaibFrames + if (winner == "Shoaib") 1 else 0,
            naeemFrames = state.naeemFrames + if (winner == "Naeem") 1 else 0,
            events = state.events + ScoringEvent(winner, "FRAME_WIN", 0, state.frameNumber)
        )
    }

    private fun other(player: String) = if (player == "Shoaib") "Naeem" else "Shoaib"
}

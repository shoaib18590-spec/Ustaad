package com.ustaad.app.domain

import java.util.UUID

data class ScoringState(
    val shoaibScore: Int = 0,
    val naeemScore: Int = 0,
    val activePlayer: String = "Shoaib",
    val currentBreak: Int = 0,
    val shoaibHighestBreak: Int = 0,
    val naeemHighestBreak: Int = 0,
    val frameShoaibHighestBreak: Int = 0,
    val frameNaeemHighestBreak: Int = 0,
    val frameNumber: Int = 1,
    val frameId: String = UUID.randomUUID().toString(),
    val shoaibFrames: Int = 0,
    val naeemFrames: Int = 0,
    val redsRemaining: Int = 15,
    val redNext: Boolean = true,
    val clearanceStarted: Boolean = false,
    val finalColourPending: Boolean = false,
    val respottedBlack: Boolean = false,
    val nextClearanceValue: Int = 2,
    val frameComplete: Boolean = false,
    val matchComplete: Boolean = false,
    val events: List<ScoringEvent> = emptyList()
)

data class ScoringEvent(
    val player: String,
    val kind: String,
    val value: Int,
    val frame: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val frameId: String = ""
)

object ScoringEngine {
    fun pot(state: ScoringState, value: Int): ScoringState {
        require(value in 1..7)
        require(!state.frameComplete && !state.matchComplete)
        require(!state.respottedBlack || value == 7) { "Only the respotted black can be played now." }
        val valid = when {
            state.respottedBlack -> value == 7
            state.redNext -> value == 1
            state.redsRemaining > 0 -> value in 2..7
            !state.clearanceStarted -> value in 2..7
            else -> value == state.nextClearanceValue
        }
        require(valid) { "That ball is not valid in the current scoring sequence." }

        val isShoaib = state.activePlayer == "Shoaib"
        val score = if (isShoaib) state.shoaibScore + value else state.naeemScore + value
        val current = state.currentBreak + value
        val remaining = if (value == 1) (state.redsRemaining - 1).coerceAtLeast(0) else state.redsRemaining
        val finalColourPotted = state.finalColourPending && !state.redNext && value in 2..7
        val startsClearance = !state.redNext && state.redsRemaining == 0 && !state.clearanceStarted && !state.finalColourPending
        val nextClearance = if (startsClearance) 3 else if (state.clearanceStarted) state.nextClearanceValue + 1 else 2
        val respottedBlackWon = state.respottedBlack && value == 7
        val completedOnBlack = (state.clearanceStarted && value == 7) || respottedBlackWon
        val shoaibAfterPot = if (isShoaib) score else state.shoaibScore
        val naeemAfterPot = if (isShoaib) state.naeemScore else score
        val tiedOnFinalBlack = state.clearanceStarted && value == 7 && shoaibAfterPot == naeemAfterPot
        return state.copy(
            shoaibScore = if (isShoaib) score else state.shoaibScore,
            naeemScore = if (isShoaib) state.naeemScore else score,
            currentBreak = current,
            shoaibHighestBreak = if (isShoaib) maxOf(state.shoaibHighestBreak, current) else state.shoaibHighestBreak,
            naeemHighestBreak = if (!isShoaib) maxOf(state.naeemHighestBreak, current) else state.naeemHighestBreak,
            frameShoaibHighestBreak = if (isShoaib) maxOf(state.frameShoaibHighestBreak, current) else state.frameShoaibHighestBreak,
            frameNaeemHighestBreak = if (!isShoaib) maxOf(state.frameNaeemHighestBreak, current) else state.frameNaeemHighestBreak,
            redsRemaining = remaining,
            redNext = if (value == 1) false else remaining > 0,
            clearanceStarted = state.clearanceStarted || startsClearance,
            finalColourPending = if (value == 1 && remaining == 0) true else if (finalColourPotted) false else state.finalColourPending,
            nextClearanceValue = nextClearance,
            frameComplete = completedOnBlack && !tiedOnFinalBlack,
            respottedBlack = tiedOnFinalBlack,
            shoaibFrames = state.shoaibFrames + if (completedOnBlack && !tiedOnFinalBlack && shoaibAfterPot > naeemAfterPot) 1 else 0,
            naeemFrames = state.naeemFrames + if (completedOnBlack && !tiedOnFinalBlack && naeemAfterPot > shoaibAfterPot) 1 else 0,
            events = state.events + ScoringEvent(state.activePlayer, "POT", value, state.frameNumber, frameId = state.frameId) +
                if (completedOnBlack && !tiedOnFinalBlack) listOf(ScoringEvent(if (shoaibAfterPot > naeemAfterPot) "Shoaib" else "Naeem", "FRAME_WIN", 0, state.frameNumber, frameId = state.frameId)) else if (tiedOnFinalBlack) listOf(ScoringEvent("SYSTEM", "RESPOTTED_BLACK", 0, state.frameNumber, frameId = state.frameId)) else emptyList()
        )
    }

    fun handover(state: ScoringState): ScoringState {
        require(!state.frameComplete && !state.matchComplete)
        require(!state.respottedBlack) { "The respotted black must be resolved by a pot or foul." }
        return state.copy(
            activePlayer = other(state.activePlayer),
            currentBreak = 0,
            events = state.events + ScoringEvent(state.activePlayer, "HANDOVER", 0, state.frameNumber, frameId = state.frameId)
        )
    }

    fun foul(state: ScoringState, value: Int, offenderPlaysAgain: Boolean = false): ScoringState {
        require(value in 4..7)
        require(!state.frameComplete && !state.matchComplete)
        val offender = state.activePlayer
        if (state.respottedBlack) {
            val winner = other(offender)
            return state.copy(
                activePlayer = winner,
                frameComplete = true,
                respottedBlack = false,
                shoaibFrames = state.shoaibFrames + if (winner == "Shoaib") 1 else 0,
                naeemFrames = state.naeemFrames + if (winner == "Naeem") 1 else 0,
                events = state.events + ScoringEvent(offender, "FOUL", value, state.frameNumber, frameId = state.frameId) + ScoringEvent(winner, "FRAME_WIN", 0, state.frameNumber, frameId = state.frameId)
            )
        }
        val opponent = other(offender)
        return state.copy(
            shoaibScore = state.shoaibScore + if (opponent == "Shoaib") value else 0,
            naeemScore = state.naeemScore + if (opponent == "Naeem") value else 0,
            activePlayer = if (offenderPlaysAgain) offender else opponent,
            currentBreak = 0,
            events = state.events + ScoringEvent(offender, "FOUL", value, state.frameNumber, frameId = state.frameId) +
                ScoringEvent(if (offenderPlaysAgain) offender else opponent, if (offenderPlaysAgain) "RETAKE" else "FOUL_NEXT_PLAYER", 0, state.frameNumber, frameId = state.frameId)
        )
    }

    fun undo(state: ScoringState, previous: ScoringState?): ScoringState = previous ?: state

    fun nextFrame(state: ScoringState): ScoringState {
        require(state.frameComplete && !state.matchComplete)
        return state.copy(
            shoaibScore = 0, naeemScore = 0, currentBreak = 0,
            frameShoaibHighestBreak = 0, frameNaeemHighestBreak = 0,
            frameNumber = state.frameNumber + 1, frameId = UUID.randomUUID().toString(), redsRemaining = 15,
            redNext = true, clearanceStarted = false, finalColourPending = false, respottedBlack = false, nextClearanceValue = 2,
            frameComplete = false, activePlayer = other(state.activePlayer),
            events = state.events
        )
    }

    fun endMatch(state: ScoringState): ScoringState = state.copy(matchComplete = true)

    fun completeFrame(state: ScoringState): ScoringState {
        require(!state.frameComplete && !state.matchComplete)
        require(!state.respottedBlack) { "The respotted black must be resolved before the frame can finish." }
        require(state.shoaibScore != state.naeemScore) { "A tied frame needs to be resolved before completion." }
        val winner = if (state.shoaibScore > state.naeemScore) "Shoaib" else "Naeem"
        return state.copy(
            frameComplete = true,
            shoaibFrames = state.shoaibFrames + if (winner == "Shoaib") 1 else 0,
            naeemFrames = state.naeemFrames + if (winner == "Naeem") 1 else 0,
            events = state.events + ScoringEvent(winner, "FRAME_WIN", 0, state.frameNumber, frameId = state.frameId)
        )
    }

    private fun other(player: String) = if (player == "Shoaib") "Naeem" else "Shoaib"
}

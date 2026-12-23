package com.ustaad.app.domain

enum class PlayerId { ONE, TWO;
    fun other() = if (this == ONE) TWO else ONE
}
enum class AvatarState { GRINNING, CRYING, ACTIVE, SEATED }

data class Player(
    val id: PlayerId,
    val name: String,
    val score: Int = 0,
    val currentBreak: Int = 0,
    val highestBreak: Int = 0,
    val framesWon: Int = 0
)

data class MatchState(
    val players: Map<PlayerId, Player>,
    val activePlayer: PlayerId = PlayerId.ONE,
    val frameBreaker: PlayerId = PlayerId.ONE,
    val frameNumber: Int = 1,
    val frameFinished: Boolean = false,
    val frameWinner: PlayerId? = null,
    val matchFinished: Boolean = false,
    val respottedBlack: Boolean = false,
    val frameEvents: List<String> = emptyList(),
    val snookerRulesState: SnookerRulesState? = null,
    val snookerRulesEvents: List<RulesEvent> = emptyList(),
    val matchId: String = java.util.UUID.randomUUID().toString(),
    val frameId: String = "${matchId}-frame-${frameNumber}"
) {
    fun player(id: PlayerId) = players.getValue(id)
}

data class MatchEvent(
    val label: String,
    val before: MatchState
)

data class MatchSession(
    val state: MatchState,
    val undo: List<MatchEvent> = emptyList()
)

object AvatarResolver {
    fun resolve(match: MatchState, id: PlayerId): AvatarState {
        if (match.frameFinished) {
            return if (match.frameWinner == id) AvatarState.GRINNING else AvatarState.CRYING
        }
        val difference = match.player(id).score - match.player(id.other()).score
        return when {
            difference > 0 -> AvatarState.GRINNING
            difference <= -20 -> AvatarState.CRYING
            id == match.activePlayer -> AvatarState.ACTIVE
            else -> AvatarState.SEATED
        }
    }
}

package com.ustaad.app.domain

/**
 * Referee-assisted, deterministic scoring rules for a standard 15-red frame.
 *
 * The engine models score and ball-state transitions. Physical judgement (whether a
 * stroke was a push/jump, which ball was hit first, whether a player is snookered,
 * and whether a miss was deliberate) must be entered by the scorer/referee.
 */
enum class SnookerBall(val points: Int, val isColour: Boolean = true) {
    RED(1, false), YELLOW(2), GREEN(3), BROWN(4), BLUE(5), PINK(6), BLACK(7)
}

enum class BallOn(val points: Int?) {
    RED(1), ANY_COLOUR(null), YELLOW(2), GREEN(3), BROWN(4), BLUE(5), PINK(6), BLACK(7)
}

enum class FoulType {
    WRONG_BALL_FIRST, MISS, FOUL_AND_MISS, DOUBLE_HIT, PUSH_SHOT, JUMP_SHOT,
    CUE_BALL_POTTED, TOUCHING_BALL_MOVED, WRONG_BALL_POTTED, OTHER
}

enum class RulesEventType { POT, END_VISIT, MISS, FOUL, COLOUR_NOMINATED, FREE_BALL_NOMINATED /* legacy archive decoding only; never emitted */ }

data class RulesEvent(
    val eventId: String,
    val sequence: Int,
    val timestampMillis: Long,
    val player: PlayerId,
    val type: RulesEventType,
    val balls: List<SnookerBall> = emptyList(),
    val ballOn: BallOn,
    val points: Int = 0,
    val penalty: Int = 0,
    val foul: FoulType? = null,
    val decision: String? = null,
    val matchId: String = "unbound-match",
    val frameId: String = "unbound-frame",
    val redCount: Int = 0
)

data class SnookerRulesState(
    val scores: Map<PlayerId, Int> = mapOf(PlayerId.ONE to 0, PlayerId.TWO to 0),
    val activePlayer: PlayerId = PlayerId.ONE,
    val redsRemaining: Int = 15,
    val coloursOnTable: Set<SnookerBall> = setOf(
        SnookerBall.YELLOW, SnookerBall.GREEN, SnookerBall.BROWN,
        SnookerBall.BLUE, SnookerBall.PINK, SnookerBall.BLACK
    ),
    val ballOn: BallOn = BallOn.RED,
    val declaredColourOn: SnookerBall? = null,
    val respottedBlack: Boolean = false,
    val currentBreak: Int = 0,
    val highestBreak: Map<PlayerId, Int> = mapOf(PlayerId.ONE to 0, PlayerId.TWO to 0),
    val frameFinished: Boolean = false,
    val frameWinner: PlayerId? = null
) {
    fun score(player: PlayerId) = scores[player] ?: 0
    fun breakFor(player: PlayerId) = if (player == activePlayer) currentBreak else 0
}

data class RulesSnapshot(val state: SnookerRulesState, val events: List<RulesEvent>)

data class SnookerRulesSession(
    val state: SnookerRulesState = SnookerRulesState(),
    val events: List<RulesEvent> = emptyList(),
    val undo: List<RulesSnapshot> = emptyList(),
    val matchId: String = "unbound-match",
    val frameId: String = "unbound-frame"
)

/** A pure domain engine. Invalid actions return the original session unchanged. */
object SnookerRulesEngine {
    private val clearance = listOf(
        SnookerBall.YELLOW, SnookerBall.GREEN, SnookerBall.BROWN,
        SnookerBall.BLUE, SnookerBall.PINK, SnookerBall.BLACK
    )

    fun nominateColour(session: SnookerRulesSession, colour: SnookerBall): SnookerRulesSession {
        val s = session.state
        if (s.frameFinished || s.ballOn != BallOn.ANY_COLOUR || !colour.isColour ||
            colour !in s.coloursOnTable) return session
        return record(session, s.copy(declaredColourOn = colour), RulesEventType.COLOUR_NOMINATED,
            balls = listOf(colour), decision = "Colour on declared: $colour")
    }

    /**
     * Records one stroke. Multiple balls may be potted on the same stroke.
     * After a legal pot the striker remains at the table.
     */
    fun pot(
        session: SnookerRulesSession,
        pottedBalls: Set<SnookerBall>,
        timestampMillis: Long = System.currentTimeMillis(),
        redCount: Int = if (SnookerBall.RED in pottedBalls) 1 else 0
    ): SnookerRulesSession {
        val s = session.state
        if (s.frameFinished || pottedBalls.isEmpty()) return session
        if (redCount < 0 || redCount > s.redsRemaining) return session
        if (SnookerBall.RED in pottedBalls) {
            if (redCount == 0) return session
        } else if (redCount != 0) return session
        if (s.respottedBlack) {
            if (pottedBalls != setOf(SnookerBall.BLACK)) return session
            val scorer = s.activePlayer
            val score = s.score(scorer) + 7
            val next = s.copy(
                scores = s.scores + (scorer to score),
                coloursOnTable = s.coloursOnTable - SnookerBall.BLACK,
                currentBreak = 0,
                frameFinished = true,
                frameWinner = scorer,
                respottedBlack = false
            )
            return record(session, next, RulesEventType.POT, timestampMillis,
                pottedBalls.toList(), points = 7, decision = "Respotted black wins frame")
        }
        if (pottedBalls.any { !isLegalBallOn(s, it) }) return session

        val actualBallsPotted = pottedBalls.filter { isActualBallOn(s, it) }
        if (s.ballOn != BallOn.RED && actualBallsPotted.size > 1) return session
        val redsPotted = if (SnookerBall.RED in pottedBalls) redCount else 0
        if (redsPotted > s.redsRemaining) return session
        val actualBallOnPotted = actualBallsPotted.isNotEmpty()
        val points = if (s.ballOn == BallOn.RED) redCount
            else pottedBalls.sumOf { it.points }
        if (points <= 0) return session

        var reds = s.redsRemaining - redsPotted
        val colours = s.coloursOnTable.toMutableSet()
        pottedBalls.forEach { ball ->
            if (ball == SnookerBall.RED) return@forEach
            val respot = s.ballOn == BallOn.ANY_COLOUR && s.redsRemaining > 0
            if (!respot) colours.remove(ball)
        }

        val nextBallOn = when (s.ballOn) {
            BallOn.RED -> BallOn.ANY_COLOUR
            BallOn.ANY_COLOUR -> if (actualBallOnPotted) {
                if (reds > 0) BallOn.RED else BallOn.YELLOW
            } else BallOn.RED
            else -> {
                val current = SnookerBall.valueOf(s.ballOn.name)
                val next = clearance.getOrNull(clearance.indexOf(current) + 1)
                if (next == null) null else BallOn.valueOf(next.name)
            }
        }
        val scorer = s.activePlayer
        val nextScore = s.score(scorer) + points
        val nextBreak = s.currentBreak + points
        val updatedScores = s.scores + (scorer to nextScore)
        val updatedHighest = s.highestBreak + (scorer to maxOf(s.highestBreak[scorer] ?: 0, nextBreak))
        val cleared = s.ballOn == BallOn.BLACK && nextBallOn == null
        val next = s.copy(
            scores = updatedScores,
            redsRemaining = reds,
            coloursOnTable = colours,
            ballOn = nextBallOn ?: BallOn.BLACK,
            declaredColourOn = null,
            currentBreak = nextBreak,
            highestBreak = updatedHighest,
            frameFinished = cleared,
            frameWinner = if (cleared) scorer else null
        )
        return record(session, next, RulesEventType.POT, timestampMillis, pottedBalls.toList(),
            points = points, redCount = redCount)
    }

    fun endVisit(
        session: SnookerRulesSession,
        timestampMillis: Long = System.currentTimeMillis()
    ): SnookerRulesSession {
        val s = session.state
        if (s.frameFinished) return session
        val nextPlayer = s.activePlayer.other()
        val next = s.copy(activePlayer = nextPlayer, currentBreak = 0,
            declaredColourOn = null)
        return record(session, next, RulesEventType.END_VISIT, timestampMillis,
            decision = "${nextPlayer.name} to play")
    }

    /** Records an unsuccessful attempt without penalty. Foul + Miss is recorded through foul(). */
    fun miss(
        session: SnookerRulesSession,
        timestampMillis: Long = System.currentTimeMillis()
    ): SnookerRulesSession {
        val state = session.state
        if (state.frameFinished) return session
        val nextPlayer = state.activePlayer.other()
        val next = state.copy(
            activePlayer = nextPlayer,
            currentBreak = 0,
            declaredColourOn = null
        )
        return record(
            session, next, RulesEventType.MISS, timestampMillis,
            foul = FoulType.MISS,
            decision = "Unsuccessful attempt recorded; no penalty points"
        )
    }

    /**
     * Records the user's selected foul penalty. The live USTAAD workflow intentionally
     * uses only four choices (4, 5, 6 or 7), without foul-type or ball-involved entry.
     */
    fun foulPenalty(
        session: SnookerRulesSession,
        penalty: Int,
        timestampMillis: Long = System.currentTimeMillis()
    ): SnookerRulesSession {
        val s = session.state
        if (s.frameFinished || penalty !in 4..7) return session
        val offender = s.activePlayer
        val opponent = offender.other()
        val scores = s.scores + (opponent to (s.score(opponent) + penalty))
        val onRespottedBlack = s.respottedBlack
        val next = s.copy(
            scores = scores,
            activePlayer = opponent,
            currentBreak = 0,
            declaredColourOn = null,
            respottedBlack = false,
            frameFinished = onRespottedBlack,
            frameWinner = if (onRespottedBlack) opponent else null
        )
        val decision = if (onRespottedBlack) {
            "Foul $penalty; frame to ${opponent.name}"
        } else {
            "Foul $penalty; penalty to ${opponent.name}; opponent to play"
        }
        return record(
            session, next, RulesEventType.FOUL, timestampMillis,
            penalty = penalty, decision = decision
        )
    }

    fun foul(
        session: SnookerRulesSession,
        type: FoulType,
        ballConcerned: SnookerBall? = null,
        declaredBallOnValue: Int? = null,
        offenderPlaysAgain: Boolean = false,
        restoreOriginalPosition: Boolean = false,
        blackPottedOnFoul: Boolean = false,
        timestampMillis: Long = System.currentTimeMillis()
    ): SnookerRulesSession {
        val s = session.state
        if (s.frameFinished || declaredBallOnValue != null && declaredBallOnValue !in 2..7) return session
        if (s.respottedBlack) {
            val winner = s.activePlayer.other()
            val next = s.copy(frameFinished = true, frameWinner = winner, respottedBlack = false,
                currentBreak = 0)
            return record(session, next, RulesEventType.FOUL, timestampMillis,
                penalty = 0, foul = type, decision = "Foul on respotted black; frame to ${winner.name}")
        }
        if (blackPottedOnFoul && s.ballOn != BallOn.BLACK) return session
        // When any colour is on, the scorer supplies its value for foul-penalty calculation.
        val ballOnValue = declaredBallOnValue ?: s.declaredColourOn?.points ?: s.ballOn.points
            ?: if (s.ballOn == BallOn.ANY_COLOUR) return session else 4
        val penalty = maxOf(4, ballOnValue, ballConcerned?.points ?: 0)
        val offender = s.activePlayer
        val opponent = offender.other()
        val scores = s.scores + (opponent to (s.score(opponent) + penalty))
        // This model stores the last confirmed table state, not ball coordinates. Selecting
        // restoreOriginalPosition therefore retains that confirmed state as the replay base.
        val scoreOne = scores[PlayerId.ONE] ?: 0
        val scoreTwo = scores[PlayerId.TWO] ?: 0
        val tiedAfterBlackFoul = blackPottedOnFoul && scoreOne == scoreTwo
        val frameWinner = if (blackPottedOnFoul && !tiedAfterBlackFoul) {
            if (scoreOne > scoreTwo) PlayerId.ONE else PlayerId.TWO
        } else null
        val next = s.copy(
            scores = scores,
            activePlayer = if (blackPottedOnFoul) opponent else if (offenderPlaysAgain) offender else opponent,
            currentBreak = 0,
            declaredColourOn = null,
            respottedBlack = tiedAfterBlackFoul,
            coloursOnTable = if (tiedAfterBlackFoul) s.coloursOnTable + SnookerBall.BLACK else s.coloursOnTable,
            frameFinished = frameWinner != null,
            frameWinner = frameWinner
        )
        val decision = buildString {
            append("Penalty $penalty to ${opponent.name}")
            if (type == FoulType.FOUL_AND_MISS) append("; foul and a miss")
            if (restoreOriginalPosition && type == FoulType.FOUL_AND_MISS) append("; original position restored")
            append(if (offenderPlaysAgain) "; offender plays again" else "; opponent to play")
            if (blackPottedOnFoul && tiedAfterBlackFoul) append("; black respotted")
            if (frameWinner != null) append("; frame to ${frameWinner.name}")
        }
        return record(session, next, RulesEventType.FOUL, timestampMillis,
            penalty = penalty, foul = type, decision = decision)
    }

    fun undo(session: SnookerRulesSession): SnookerRulesSession {
        val previous = session.undo.lastOrNull() ?: return session
        return SnookerRulesSession(previous.state, previous.events, session.undo.dropLast(1), session.matchId, session.frameId)
    }

    private fun isActualBallOn(s: SnookerRulesState, ball: SnookerBall): Boolean = when (s.ballOn) {
        BallOn.RED -> ball == SnookerBall.RED && s.redsRemaining > 0
        BallOn.ANY_COLOUR -> ball.isColour && ball in s.coloursOnTable
        else -> ball.name == s.ballOn.name && ball in s.coloursOnTable
    }

    private fun isLegalBallOn(s: SnookerRulesState, ball: SnookerBall): Boolean {
        if (!isActualBallOn(s, ball)) return false
        if (ball == SnookerBall.RED) return s.redsRemaining > 0
        return ball in s.coloursOnTable
    }

    private fun record(
        session: SnookerRulesSession,
        next: SnookerRulesState,
        type: RulesEventType,
        timestampMillis: Long = System.currentTimeMillis(),
        balls: List<SnookerBall> = emptyList(),
        points: Int = 0,
        penalty: Int = 0,
        foul: FoulType? = null,
        decision: String? = null,
        redCount: Int = 0
    ): SnookerRulesSession {
        val before = RulesSnapshot(session.state, session.events)
        val event = RulesEvent(
            eventId = java.util.UUID.randomUUID().toString(),
            sequence = session.events.size + 1,
            timestampMillis = timestampMillis,
            player = session.state.activePlayer,
            type = type,
            balls = balls,
            ballOn = session.state.ballOn,
            points = points,
            penalty = penalty,
            foul = foul,
            decision = decision,
            matchId = session.matchId,
            frameId = session.frameId,
            redCount = redCount
        )
        return SnookerRulesSession(next, session.events + event, session.undo + before, session.matchId, session.frameId)
    }
}

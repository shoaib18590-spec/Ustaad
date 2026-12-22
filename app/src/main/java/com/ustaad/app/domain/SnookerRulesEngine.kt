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

enum class RulesEventType { POT, END_VISIT, MISS, FOUL, COLOUR_NOMINATED, FREE_BALL_NOMINATED }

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
    val freeBallAvailable: Boolean = false,
    val freeBallNomination: SnookerBall? = null,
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

    fun nominateFreeBall(session: SnookerRulesSession, ball: SnookerBall): SnookerRulesSession {
        val s = session.state
        val ballExists = if (ball == SnookerBall.RED) s.redsRemaining > 0 else ball in s.coloursOnTable
        if (s.frameFinished || !s.freeBallAvailable || s.freeBallNomination != null ||
            !ballExists || isActualBallOn(s, ball)) return session
        return record(session, s.copy(freeBallNomination = ball, freeBallAvailable = false),
            RulesEventType.FREE_BALL_NOMINATED, balls = listOf(ball),
            decision = "Free ball nominated: $ball")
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
            if (s.freeBallNomination == SnookerBall.RED && redCount != 0) return session
            if (s.freeBallNomination != SnookerBall.RED && redCount == 0) return session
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
        val freeBall = s.freeBallNomination
        if (freeBall != null) {
            if (freeBall !in pottedBalls && !containsBallOn(s, pottedBalls)) return session
            if (pottedBalls.any { it != freeBall && !isActualBallOn(s, it) }) return session
        } else if (pottedBalls.any { !isLegalBallOn(s, it) }) {
            return session
        }

        val actualBallsPotted = pottedBalls.filter { it != freeBall && isActualBallOn(s, it) }
        if (s.ballOn != BallOn.RED && actualBallsPotted.size > 1) return session
        val redsPotted = if (SnookerBall.RED in pottedBalls && freeBall != SnookerBall.RED) redCount else 0
        if (redsPotted > s.redsRemaining) return session
        val actualBallOnPotted = actualBallsPotted.isNotEmpty()
        val points = if (freeBall != null) {
            freeBallPoints(s, freeBall, pottedBalls, redCount)
        } else {
            if (s.ballOn == BallOn.RED) redCount
            else pottedBalls.sumOf { it.points }
        }
        if (points <= 0) return session

        var reds = s.redsRemaining - redsPotted
        val colours = s.coloursOnTable.toMutableSet()
        val freeBallWasPotted = freeBall != null && freeBall in pottedBalls
        pottedBalls.forEach { ball ->
            if (ball == SnookerBall.RED) return@forEach
            val isFreeBall = ball == freeBall
            val respot = isFreeBall || freeBall == null && s.ballOn == BallOn.ANY_COLOUR && s.redsRemaining > 0
            if (!respot) colours.remove(ball)
        }

        val nextBallOn = when (s.ballOn) {
            BallOn.RED -> BallOn.ANY_COLOUR
            BallOn.ANY_COLOUR -> if (freeBallWasPotted || actualBallOnPotted) {
                if (reds > 0) BallOn.RED else BallOn.YELLOW
            } else BallOn.RED
            else -> {
                val current = SnookerBall.valueOf(s.ballOn.name)
                if (freeBallWasPotted && !actualBallOnPotted) s.ballOn
                else {
                    val next = clearance.getOrNull(clearance.indexOf(current) + 1)
                    if (next == null) null else BallOn.valueOf(next.name)
                }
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
            freeBallAvailable = false,
            freeBallNomination = null,
            currentBreak = nextBreak,
            highestBreak = updatedHighest,
            frameFinished = cleared,
            frameWinner = if (cleared) scorer else null
        )
        return record(session, next, RulesEventType.POT, timestampMillis, pottedBalls.toList(),
            points = points, decision = if (freeBallWasPotted) "Free ball potted and respotted" else null,
            redCount = redCount)
    }

    fun endVisit(
        session: SnookerRulesSession,
        timestampMillis: Long = System.currentTimeMillis()
    ): SnookerRulesSession {
        val s = session.state
        if (s.frameFinished) return session
        val nextPlayer = s.activePlayer.other()
        val next = s.copy(activePlayer = nextPlayer, currentBreak = 0,
            declaredColourOn = null, freeBallAvailable = false, freeBallNomination = null)
        return record(session, next, RulesEventType.END_VISIT, timestampMillis,
            decision = "${nextPlayer.name} to play")
    }

    /** Records an unsuccessful attempt without penalty unless foul-and-miss is explicitly selected. */
    fun miss(
        session: SnookerRulesSession,
        foulAndMiss: Boolean = false,
        ballConcerned: SnookerBall? = null,
        declaredBallOnValue: Int? = null,
        opponentSnookered: Boolean = false,
        offenderPlaysAgain: Boolean = false,
        restoreOriginalPosition: Boolean = false,
        timestampMillis: Long = System.currentTimeMillis()
    ): SnookerRulesSession {
        if (foulAndMiss) {
            return foul(
                session, FoulType.FOUL_AND_MISS,
                ballConcerned, declaredBallOnValue, opponentSnookered, offenderPlaysAgain,
                restoreOriginalPosition, timestampMillis = timestampMillis
            )
        }
        val state = session.state
        if (state.frameFinished) return session
        val nextPlayer = state.activePlayer.other()
        val next = state.copy(
            activePlayer = nextPlayer,
            currentBreak = 0,
            declaredColourOn = null,
            freeBallAvailable = false,
            freeBallNomination = null
        )
        return record(
            session, next, RulesEventType.MISS, timestampMillis,
            foul = FoulType.MISS,
            decision = "Unsuccessful attempt recorded; no penalty points"
        )
    }

    fun foul(
        session: SnookerRulesSession,
        type: FoulType,
        ballConcerned: SnookerBall? = null,
        declaredBallOnValue: Int? = null,
        opponentSnookered: Boolean = false,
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
                freeBallAvailable = false, freeBallNomination = null, currentBreak = 0)
            return record(session, next, RulesEventType.FOUL, timestampMillis,
                penalty = 0, foul = type, decision = "Foul on respotted black; frame to ${winner.name}")
        }
        if (blackPottedOnFoul && s.ballOn != BallOn.BLACK) return session
        // When any colour is on, the scorer supplies its value for foul/free-ball calculation.
        // This is not a pot nomination: the next potted colour is still selected directly.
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
            freeBallAvailable = opponentSnookered && !offenderPlaysAgain && !blackPottedOnFoul,
            freeBallNomination = null,
            declaredColourOn = if (s.ballOn == BallOn.ANY_COLOUR && opponentSnookered && !offenderPlaysAgain && !blackPottedOnFoul)
                SnookerBall.values().firstOrNull { it.points == ballOnValue } else null,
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
            if (opponentSnookered && !offenderPlaysAgain && !blackPottedOnFoul) append("; free ball available")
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

    private fun containsBallOn(s: SnookerRulesState, balls: Set<SnookerBall>) =
        balls.any { isActualBallOn(s, it) }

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

    private fun freeBallPoints(
        state: SnookerRulesState,
        nominated: SnookerBall,
        potted: Set<SnookerBall>,
        redCount: Int
    ): Int = when (state.ballOn) {
        BallOn.RED -> (if (nominated in potted) 1 else 0) + redCount
        BallOn.ANY_COLOUR -> state.declaredColourOn?.points ?: 0
        else -> state.ballOn.points ?: 0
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

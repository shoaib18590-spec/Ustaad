package com.ustaad.app.domain

object MatchEngine {
    private fun save(session: MatchSession, next: MatchState, label: String) =
        MatchSession(next, session.undo + MatchEvent(label, session.state))

    fun addManualPoints(session: MatchSession, points: Int): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished || points <= 0) return session
        val id = s.activePlayer
        val updated = s.players.toMutableMap()
        val p = updated.getValue(id)
        val nextBreak = p.currentBreak + points
        updated[id] = p.copy(
            score = p.score + points,
            currentBreak = nextBreak,
            highestBreak = maxOf(p.highestBreak, nextBreak)
        )
        return save(session, s.copy(players = updated), "Added $points points to ${p.name}")
    }

    /** A foul ends the offender's visit, awards the penalty to the opponent and passes the turn. */
    fun foul(session: MatchSession, value: Int): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished || value !in 4..7) return session
        val offenderId = s.activePlayer
        val recipientId = offenderId.other()
        val updated = s.players.toMutableMap()
        val recipient = updated.getValue(recipientId)
        updated[recipientId] = recipient.copy(score = recipient.score + value)
        val offender = updated.getValue(offenderId)
        updated[offenderId] = offender.copy(currentBreak = 0)
        return save(
            session,
            s.copy(players = updated, activePlayer = recipientId),
            "Foul: $value points to ${recipient.name}; turn passed"
        )
    }

    fun switchTurn(session: MatchSession): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished) return session
        val updated = s.players.toMutableMap()
        val p = updated.getValue(s.activePlayer)
        updated[s.activePlayer] = p.copy(currentBreak = 0)
        return save(session, s.copy(players = updated, activePlayer = s.activePlayer.other()), "Switched turn")
    }

    fun undo(session: MatchSession): MatchSession {
        val last = session.undo.lastOrNull() ?: return session
        return MatchSession(last.before, session.undo.dropLast(1))
    }

    fun finishFrame(session: MatchSession, winner: PlayerId): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished) return session
        val difference = s.player(PlayerId.ONE).score - s.player(PlayerId.TWO).score
        if (difference == 0 ||
            (difference > 0 && winner != PlayerId.ONE) ||
            (difference < 0 && winner != PlayerId.TWO)) return session
        val updated = s.players.toMutableMap()
        val p = updated.getValue(winner)
        updated[winner] = p.copy(framesWon = p.framesWon + 1, currentBreak = 0)
        return save(session, s.copy(players = updated, frameFinished = true,
            frameWinner = winner), "Frame finished")
    }

    fun newFrame(session: MatchSession): MatchSession {
        val s = session.state
        if (!s.frameFinished) return session
        val updated = s.players.mapValues { (_, p) ->
            p.copy(score = 0, currentBreak = 0, highestBreak = 0)
        }
        return save(session, s.copy(players = updated, activePlayer = s.activePlayer.other(),
            frameNumber = s.frameNumber + 1, frameFinished = false, frameWinner = null,
            matchFinished = false), "New frame")
    }
}

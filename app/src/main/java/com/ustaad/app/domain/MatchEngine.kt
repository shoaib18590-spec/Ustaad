package com.ustaad.app.domain

object MatchEngine {
    private fun save(session: MatchSession, next: MatchState, label: String) =
        MatchSession(next.copy(frameEvents = next.frameEvents + label), session.undo + MatchEvent(label, session.state))

    private fun awardFrame(session: MatchSession, winner: PlayerId, label: String): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished) return session
        val updated = s.players.toMutableMap()
        val p = updated.getValue(winner)
        updated[winner] = p.copy(framesWon = p.framesWon + 1, currentBreak = 0)
        return save(session, s.copy(players = updated, frameFinished = true,
            frameWinner = winner, respottedBlack = false), label)
    }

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

    /** Records a completed visit and automatically passes play to the opponent. */
    fun addVisitPoints(session: MatchSession, points: Int): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished || points <= 0) return session
        val scorerId = s.activePlayer
        val players = s.players.toMutableMap()
        val scorer = players.getValue(scorerId)
        val completedBreak = scorer.currentBreak + points
        players[scorerId] = scorer.copy(score = scorer.score + points, currentBreak = 0, highestBreak = maxOf(scorer.highestBreak, completedBreak))
        val next = s.copy(players = players, activePlayer = scorerId.other())
        return save(session, next, scorer.name + " scored " + points + " points; " + next.player(next.activePlayer).name + " to play")
    }

    /** Opponent may take the visit or require the player who fouled to play again. */
    fun foul(session: MatchSession, value: Int, offenderPlaysAgain: Boolean = false): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished || value !in 4..7) return session
        val offenderId = s.activePlayer
        val recipientId = offenderId.other()
        val updated = s.players.toMutableMap()
        val recipient = updated.getValue(recipientId)
        updated[recipientId] = recipient.copy(score = recipient.score + value)
        val offender = updated.getValue(offenderId)
        updated[offenderId] = offender.copy(currentBreak = 0)
        val nextPlayer = if (offenderPlaysAgain) offenderId else recipientId
        val decision = if (offenderPlaysAgain) "fouler plays again" else "opponent plays"
        return save(
            session,
            s.copy(players = updated, activePlayer = nextPlayer),
            "Foul: $value points to ${recipient.name}; $decision"
        )
    }

    fun switchTurn(session: MatchSession): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished ) return session
        val updated = s.players.toMutableMap()
        val p = updated.getValue(s.activePlayer)
        updated[s.activePlayer] = p.copy(currentBreak = 0)
        return save(session, s.copy(players = updated, activePlayer = s.activePlayer.other()), "Switched turn")
    }

    fun undo(session: MatchSession): MatchSession {
        val last = session.undo.lastOrNull() ?: return session
        return MatchSession(last.before, session.undo.dropLast(1))
    }

    /** A frame can only be completed for the player with the higher recorded score. */
    fun finishFrame(session: MatchSession, winner: PlayerId): MatchSession {
        val s = session.state
        if (s.frameFinished || s.matchFinished) return session
        if (s.player(winner).score <= s.player(winner.other()).score) return session
        return awardFrame(session, winner, "Frame manually finished")
    }

    /** Starts a fresh open-ended match for the two fixed players. */
    fun newMatch(session: MatchSession, startingPlayer: PlayerId = PlayerId.ONE): MatchSession {
        val matchId = java.util.UUID.randomUUID().toString()
        val players = mapOf(
            PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
            PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
        )
        val state = MatchState(
            players = players,
            activePlayer = startingPlayer,
            frameBreaker = startingPlayer,
            frameNumber = 1,
            matchFinished = false,
            matchId = matchId,
            frameId = "$matchId-frame-1"
        )
        return MatchSession(state)
    }

    /** Ends the current match without inventing a winner or altering the unfinished frame. */
    fun endMatch(session: MatchSession): MatchSession {
        val state = session.state
        if (state.matchFinished) return session
        return save(session, state.copy(matchFinished = true), "Match ended")
    }

    fun newFrame(session: MatchSession): MatchSession {
        val s = session.state
        if (!s.frameFinished) return session
        val updated = s.players.mapValues { (_, p) ->
            p.copy(score = 0, currentBreak = 0, highestBreak = 0)
        }
        val nextBreaker = s.frameBreaker.other()
        val next = s.copy(players = updated, activePlayer = nextBreaker, frameBreaker = nextBreaker,
            frameNumber = s.frameNumber + 1, frameFinished = false, frameWinner = null,
            matchFinished = false, respottedBlack = false, frameEvents = emptyList(),
            snookerRulesState = null, snookerRulesEvents = emptyList(),
            frameId = "${s.matchId}-frame-${s.frameNumber + 1}")
        return MatchSession(next, session.undo + MatchEvent("New frame", s))
    }
}

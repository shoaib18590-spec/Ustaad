package com.ustaad.app.data

import com.ustaad.app.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** Versioned JSON adapter for the deterministic snooker rules state and event ledger. */
internal object SnookerRulesJson {
    fun writeState(state: SnookerRulesState): JSONObject = JSONObject().apply {
        put("scores", JSONObject().apply {
            PlayerId.values().forEach { put(it.name, state.score(it)) }
        })
        put("activePlayer", state.activePlayer.name)
        put("redsRemaining", state.redsRemaining)
        put("coloursOnTable", JSONArray(state.coloursOnTable.map { it.name }))
        put("ballOn", state.ballOn.name)
        put("declaredColourOn", state.declaredColourOn?.name ?: JSONObject.NULL)
        put("freeBallAvailable", state.freeBallAvailable)
        put("freeBallNomination", state.freeBallNomination?.name ?: JSONObject.NULL)
        put("respottedBlack", state.respottedBlack)
        put("currentBreak", state.currentBreak)
        put("highestBreak", JSONObject().apply {
            PlayerId.values().forEach { put(it.name, state.highestBreak[it] ?: 0) }
        })
        put("frameFinished", state.frameFinished)
        put("frameWinner", state.frameWinner?.name ?: JSONObject.NULL)
    }

    fun readState(json: JSONObject): SnookerRulesState {
        val scores = json.getJSONObject("scores")
        val highest = json.optJSONObject("highestBreak") ?: JSONObject()
        val colours = json.getJSONArray("coloursOnTable")
        val winner = json.optString("frameWinner").takeUnless { it.isBlank() || it == "null" }
        val declared = json.optString("declaredColourOn").takeUnless { it.isBlank() || it == "null" }
        val freeBall = json.optString("freeBallNomination").takeUnless { it.isBlank() || it == "null" }
        return SnookerRulesState(
            scores = PlayerId.values().associateWith { scores.optInt(it.name, 0) },
            activePlayer = PlayerId.valueOf(json.getString("activePlayer")),
            redsRemaining = json.getInt("redsRemaining"),
            coloursOnTable = (0 until colours.length()).map { SnookerBall.valueOf(colours.getString(it)) }.toSet(),
            ballOn = BallOn.valueOf(json.getString("ballOn")),
            declaredColourOn = declared?.let(SnookerBall::valueOf),
            freeBallAvailable = json.optBoolean("freeBallAvailable", false),
            freeBallNomination = freeBall?.let(SnookerBall::valueOf),
            respottedBlack = json.optBoolean("respottedBlack", false),
            currentBreak = json.optInt("currentBreak", 0),
            highestBreak = PlayerId.values().associateWith { highest.optInt(it.name, 0) },
            frameFinished = json.optBoolean("frameFinished", false),
            frameWinner = winner?.let(PlayerId::valueOf)
        )
    }

    fun writeEvents(events: List<RulesEvent>): JSONArray = JSONArray().apply {
        events.forEach { event ->
            put(JSONObject().apply {
                put("eventId", event.eventId)
                put("matchId", event.matchId)
                put("frameId", event.frameId)
                put("sequence", event.sequence)
                put("timestampMillis", event.timestampMillis)
                put("player", event.player.name)
                put("type", event.type.name)
                put("balls", JSONArray(event.balls.map { it.name }))
                put("ballOn", event.ballOn.name)
                put("points", event.points)
                put("penalty", event.penalty)
                put("foul", event.foul?.name ?: JSONObject.NULL)
                put("decision", event.decision ?: JSONObject.NULL)
            })
        }
    }

    fun readEvents(array: JSONArray): List<RulesEvent> = (0 until array.length()).map { index ->
        val event = array.getJSONObject(index)
        val balls = event.getJSONArray("balls")
        val foul = event.optString("foul").takeUnless { it.isBlank() || it == "null" }
        val decision = event.optString("decision").takeUnless { it.isBlank() || it == "null" }
        RulesEvent(
            eventId = event.getString("eventId"),
            matchId = event.optString("matchId", "unbound-match"),
            frameId = event.optString("frameId", "unbound-frame"),
            matchId = event.optString("matchId", "unbound-match"),
            frameId = event.optString("frameId", "unbound-frame"),
            sequence = event.getInt("sequence"),
            timestampMillis = event.getLong("timestampMillis"),
            player = PlayerId.valueOf(event.getString("player")),
            type = RulesEventType.valueOf(event.getString("type")),
            balls = (0 until balls.length()).map { SnookerBall.valueOf(balls.getString(it)) },
            ballOn = BallOn.valueOf(event.getString("ballOn")),
            points = event.optInt("points", 0),
            penalty = event.optInt("penalty", 0),
            foul = foul?.let(FoulType::valueOf),
            decision = decision
        )
    }
}

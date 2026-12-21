package com.ustaad.app.data

import com.ustaad.app.domain.ScoringEvent
import com.ustaad.app.domain.ScoringState
import org.json.JSONArray
import org.json.JSONObject

object ScoringSnapshotCodec {
    fun encodeStack(states: List<ScoringState>): String = JSONArray().apply {
        states.forEach { put(JSONObject(encode(it))) }
    }.toString()

    fun decodeStack(raw: String): List<ScoringState> {
        val array = JSONArray(raw)
        return (0 until array.length()).map { decode(array.getJSONObject(it).toString()) }
    }

    fun encode(s: ScoringState): String = JSONObject().apply {
        put("shoaibScore", s.shoaibScore); put("naeemScore", s.naeemScore)
        put("activePlayer", s.activePlayer); put("currentBreak", s.currentBreak)
        put("shoaibHighestBreak", s.shoaibHighestBreak); put("naeemHighestBreak", s.naeemHighestBreak)
        put("frameShoaibHighestBreak", s.frameShoaibHighestBreak); put("frameNaeemHighestBreak", s.frameNaeemHighestBreak)
        put("frameNumber", s.frameNumber); put("frameId", s.frameId); put("shoaibFrames", s.shoaibFrames); put("naeemFrames", s.naeemFrames)
        put("redsRemaining", s.redsRemaining); put("redNext", s.redNext)
        put("clearanceStarted", s.clearanceStarted); put("finalColourPending", s.finalColourPending); put("respottedBlack", s.respottedBlack); put("nextClearanceValue", s.nextClearanceValue)
        put("frameComplete", s.frameComplete); put("matchComplete", s.matchComplete)
        put("events", JSONArray().apply { s.events.forEach { e -> put(JSONObject().apply {
            put("player", e.player); put("kind", e.kind); put("value", e.value); put("frame", e.frame); put("timestamp", e.timestamp); put("frameId", e.frameId)
        }) } })
    }.toString()

    fun decode(raw: String): ScoringState {
        val o = JSONObject(raw)
        val required = listOf(
            "shoaibScore", "naeemScore", "activePlayer", "currentBreak",
            "shoaibHighestBreak", "naeemHighestBreak", "frameShoaibHighestBreak",
            "frameNaeemHighestBreak", "frameNumber", "frameId", "shoaibFrames",
            "naeemFrames", "redsRemaining", "redNext", "clearanceStarted",
            "nextClearanceValue", "frameComplete", "matchComplete", "events"
        )
        require(required.all(o::has)) { "Active match snapshot is incomplete." }
        val activePlayer = o.getString("activePlayer")
        require(activePlayer == "Shoaib" || activePlayer == "Naeem") { "Active player is invalid." }
        val frameId = o.getString("frameId")
        require(frameId.isNotBlank()) { "Frame identifier is missing." }
        val events = o.getJSONArray("events")
        return ScoringState(
            shoaibScore = o.getInt("shoaibScore"), naeemScore = o.getInt("naeemScore"),
            activePlayer = activePlayer, currentBreak = o.getInt("currentBreak"),
            shoaibHighestBreak = o.getInt("shoaibHighestBreak"), naeemHighestBreak = o.getInt("naeemHighestBreak"),
            frameShoaibHighestBreak = o.getInt("frameShoaibHighestBreak"), frameNaeemHighestBreak = o.getInt("frameNaeemHighestBreak"),
            frameNumber = o.getInt("frameNumber"), frameId = frameId,
            shoaibFrames = o.getInt("shoaibFrames"), naeemFrames = o.getInt("naeemFrames"),
            redsRemaining = o.getInt("redsRemaining"), redNext = o.getBoolean("redNext"),
            clearanceStarted = o.getBoolean("clearanceStarted"), finalColourPending = o.optBoolean("finalColourPending", false), respottedBlack = o.optBoolean("respottedBlack", false), nextClearanceValue = o.getInt("nextClearanceValue"),
            frameComplete = o.getBoolean("frameComplete"), matchComplete = o.getBoolean("matchComplete"),
            events = (0 until events.length()).map { i ->
                val e = events.getJSONObject(i)
                ScoringEvent(e.getString("player"), e.getString("kind"), e.getInt("value"), e.getInt("frame"), e.getLong("timestamp"), e.getString("frameId"))
            }
        )
    }
}

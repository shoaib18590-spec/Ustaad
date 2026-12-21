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
        put("clearanceStarted", s.clearanceStarted); put("nextClearanceValue", s.nextClearanceValue)
        put("frameComplete", s.frameComplete); put("matchComplete", s.matchComplete)
        put("events", JSONArray().apply { s.events.forEach { e -> put(JSONObject().apply {
            put("player", e.player); put("kind", e.kind); put("value", e.value); put("frame", e.frame); put("timestamp", e.timestamp); put("frameId", e.frameId)
        }) } })
    }.toString()

    fun decode(raw: String): ScoringState {
        val o = JSONObject(raw)
        val events = o.optJSONArray("events") ?: JSONArray()
        return ScoringState(
            shoaibScore = o.optInt("shoaibScore"), naeemScore = o.optInt("naeemScore"),
            activePlayer = o.optString("activePlayer", "Shoaib"), currentBreak = o.optInt("currentBreak"),
            shoaibHighestBreak = o.optInt("shoaibHighestBreak"), naeemHighestBreak = o.optInt("naeemHighestBreak"),
            frameShoaibHighestBreak = o.optInt("frameShoaibHighestBreak"), frameNaeemHighestBreak = o.optInt("frameNaeemHighestBreak"),
            frameNumber = o.optInt("frameNumber", 1), frameId = o.optString("frameId", java.util.UUID.randomUUID().toString()), shoaibFrames = o.optInt("shoaibFrames"), naeemFrames = o.optInt("naeemFrames"),
            redsRemaining = o.optInt("redsRemaining", 15), redNext = o.optBoolean("redNext", true),
            clearanceStarted = o.optBoolean("clearanceStarted"), nextClearanceValue = o.optInt("nextClearanceValue", 2),
            frameComplete = o.optBoolean("frameComplete"), matchComplete = o.optBoolean("matchComplete"),
            events = (0 until events.length()).map { i -> events.getJSONObject(i).let { e ->
                ScoringEvent(e.getString("player"), e.getString("kind"), e.getInt("value"), e.getInt("frame"), e.optLong("timestamp"), e.optString("frameId", ""))
            } }
        )
    }
}

package com.ustaad.app.data

import android.content.Context
import com.ustaad.app.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** Offline persistence for completed frames. No network or account required. */
class LocalMatchStore(context: Context) {
    private val prefs = context.getSharedPreferences("ustaad_local_match", Context.MODE_PRIVATE)

    fun loadArchive(): MatchArchive {
        val raw = prefs.getString(KEY_ARCHIVE, null) ?: return MatchArchive()
        return runCatching {
            val array = JSONArray(raw)
            val records = (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                FrameRecord(
                    frameNumber = item.getInt("frame"),
                    completedAtMillis = item.getLong("completedAt"),
                    shoaibScore = item.getInt("shoaibScore"),
                    naeemScore = item.getInt("naeemScore"),
                    winner = PlayerId.valueOf(item.getString("winner")),
                    events = item.getJSONArray("events").let { a ->
                        (0 until a.length()).map(a::getString)
                    },
                    highestBreak = item.optInt("highestBreak", 0)
                )
            }
            MatchArchive(records)
        }.getOrDefault(MatchArchive())
    }

    fun saveArchive(archive: MatchArchive) {
        val array = JSONArray()
        archive.frames.forEach { frame ->
            array.put(JSONObject().apply {
                put("frame", frame.frameNumber)
                put("completedAt", frame.completedAtMillis)
                put("shoaibScore", frame.shoaibScore)
                put("naeemScore", frame.naeemScore)
                put("winner", frame.winner.name)
                put("highestBreak", frame.highestBreak)
                put("events", JSONArray(frame.events))
            })
        }
        prefs.edit().putString(KEY_ARCHIVE, array.toString()).apply()
    }

    companion object { private const val KEY_ARCHIVE = "completed_frames_v1" }
}

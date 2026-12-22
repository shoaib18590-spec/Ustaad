package com.ustaad.app.data

import android.content.Context
import com.ustaad.app.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** Offline persistence for completed frames and the recoverable live match. */
class LocalMatchStore(context: Context) {
    private val prefs = context.getSharedPreferences("ustaad_local_match", Context.MODE_PRIVATE)

    /**
     * One-time reset for the pre-release trial installation. Every score and frame
     * entered before this clean-data build was test data, including recovery copies.
     */
    fun resetTrialDataOnce() {
        if (prefs.getBoolean(KEY_TRIAL_RESET_COMPLETE, false)) return
        prefs.edit()
            .clear()
            .putBoolean(KEY_TRIAL_RESET_COMPLETE, true)
            .commit()
    }

    fun loadArchive(): MatchArchive {
        val primary = prefs.getString(KEY_ARCHIVE, null)
        val parsedPrimary = primary?.let { runCatching { decodeArchive(it) } }
        val backup = prefs.getString(KEY_ARCHIVE_BACKUP, null)
        val parsedBackup = backup?.let { runCatching { decodeArchive(it) } }

        // Remove only explicitly tagged synthetic frames from both copies so a later
        // recovery cannot bring demo records back. Genuine saved frames are retained.
        val cleanPrimary = parsedPrimary?.getOrNull()?.withoutDemoFrames()
        val cleanBackup = parsedBackup?.getOrNull()?.withoutDemoFrames()

        if (cleanPrimary != null) {
            prefs.edit()
                .putString(KEY_ARCHIVE, encodeArchive(cleanPrimary))
                .also { editor ->
                    if (cleanBackup != null) editor.putString(KEY_ARCHIVE_BACKUP, encodeArchive(cleanBackup))
                    else editor.remove(KEY_ARCHIVE_BACKUP)
                }
                .commit()
            return cleanPrimary
        }
        if (cleanBackup != null) {
            prefs.edit()
                .putString(KEY_ARCHIVE, encodeArchive(cleanBackup))
                .putString(KEY_ARCHIVE_BACKUP, encodeArchive(cleanBackup))
                .commit()
            return cleanBackup
        }
        return MatchArchive()
    }

    private fun decodeArchive(raw: String): MatchArchive {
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
                highestBreak = item.optInt("highestBreak", 0),
                shoaibHighestBreak = item.optInt("shoaibHighestBreak", 0),
                naeemHighestBreak = item.optInt("naeemHighestBreak", 0),
                matchId = item.optString("matchId", "legacy-match"),
                frameId = item.optString("frameId").takeIf { it.isNotBlank() } ?: "legacy-frame-${item.getInt("frame")}",
                scoringEvents = item.optJSONArray("scoringEvents")?.let(SnookerRulesJson::readEvents) ?: emptyList()
            )
        }
        return MatchArchive(records)
    }

    private fun encodeArchive(archive: MatchArchive): String {
        val array = JSONArray()
        archive.frames.forEach { frame ->
            array.put(JSONObject().apply {
                put("frame", frame.frameNumber)
                put("completedAt", frame.completedAtMillis)
                put("shoaibScore", frame.shoaibScore)
                put("naeemScore", frame.naeemScore)
                put("winner", frame.winner.name)
                put("highestBreak", frame.highestBreak)
                put("shoaibHighestBreak", frame.shoaibHighestBreak)
                put("naeemHighestBreak", frame.naeemHighestBreak)
                put("matchId", frame.matchId)
                put("frameId", frame.frameId)
                put("scoringEvents", SnookerRulesJson.writeEvents(frame.scoringEvents))
                put("events", JSONArray(frame.events))
            })
        }
        return array.toString()
    }

    fun saveArchive(archive: MatchArchive) {
        val editor = prefs.edit()
        prefs.getString(KEY_ARCHIVE, null)?.let { old ->
            val cleanOld = runCatching { decodeArchive(old).withoutDemoFrames() }.getOrNull()
            if (cleanOld != null) editor.putString(KEY_ARCHIVE_BACKUP, encodeArchive(cleanOld))
        }
        editor.putString(KEY_ARCHIVE, encodeArchive(archive.withoutDemoFrames())).apply()
    }

    fun loadSession(): MatchSession {
        val primary = prefs.getString(KEY_SESSION, null)
        val parsedPrimary = primary?.let { runCatching { decodeSession(it) } }
        if (parsedPrimary?.isSuccess == true) return parsedPrimary.getOrThrow()

        // Restore the last known-good active match if the newest preference is unreadable.
        val backup = prefs.getString(KEY_SESSION_BACKUP, null)
        val recovered = backup?.let { runCatching { decodeSession(it) } }
        if (recovered?.isSuccess == true) {
            prefs.edit().putString(KEY_SESSION, backup).apply()
            return recovered.getOrThrow()
        }
        return newSession()
    }

    private fun decodeSession(raw: String): MatchSession {
        val root = JSONObject(raw)
        val state = readState(root.getJSONObject("state"))
        val undoJson = root.getJSONArray("undo")
        val undo = (0 until undoJson.length()).map { i ->
            val event = undoJson.getJSONObject(i)
            MatchEvent(event.getString("label"), readState(event.getJSONObject("before")))
        }
        return MatchSession(state, undo)
    }

    fun saveSession(session: MatchSession) {
        val undo = JSONArray()
        session.undo.forEach { event ->
            undo.put(JSONObject().apply {
                put("label", event.label)
                put("before", writeState(event.before))
            })
        }
        val root = JSONObject().apply {
            put("state", writeState(session.state))
            put("undo", undo)
        }
        val editor = prefs.edit()
        prefs.getString(KEY_SESSION, null)?.let { editor.putString(KEY_SESSION_BACKUP, it) }
        editor.putString(KEY_SESSION, root.toString()).apply()
    }

    private fun writeState(state: MatchState) = JSONObject().apply {
        put("activePlayer", state.activePlayer.name)
        put("frameBreaker", state.frameBreaker.name)
        put("frameNumber", state.frameNumber)
        put("matchId", state.matchId)
        put("frameId", state.frameId)
        put("frameFinished", state.frameFinished)
        put("frameWinner", state.frameWinner?.name ?: JSONObject.NULL)
        put("matchFinished", state.matchFinished)
        put("respottedBlack", state.respottedBlack)
        put("frameEvents", JSONArray(state.frameEvents))
        state.snookerRulesState?.let { put("snookerRulesState", SnookerRulesJson.writeState(it)) }
        put("snookerRulesEvents", SnookerRulesJson.writeEvents(state.snookerRulesEvents))
        val players = JSONObject()
        PlayerId.values().forEach { id ->
            val p = state.player(id)
            players.put(id.name, JSONObject().apply {
                put("name", p.name)
                put("score", p.score)
                put("currentBreak", p.currentBreak)
                put("highestBreak", p.highestBreak)
                put("framesWon", p.framesWon)
            })
        }
        put("players", players)
    }

    private fun readState(json: JSONObject): MatchState {
        val playersJson = json.getJSONObject("players")
        val players = PlayerId.values().associateWith { id ->
            val p = playersJson.getJSONObject(id.name)
            Player(
                id = id,
                name = p.getString("name"),
                score = p.getInt("score"),
                currentBreak = p.getInt("currentBreak"),
                highestBreak = p.optInt("highestBreak", 0),
                framesWon = p.getInt("framesWon")
            )
        }
        val winnerName = json.optString("frameWinner").takeUnless { it.isBlank() || it == "null" }
        val matchId = json.optString("matchId").takeIf { it.isNotBlank() } ?: java.util.UUID.randomUUID().toString()
        val frameId = json.optString("frameId").takeIf { it.isNotBlank() } ?: "$matchId-frame-${json.optInt("frameNumber", 1)}"
        return MatchState(
            players = players,
            activePlayer = PlayerId.valueOf(json.getString("activePlayer")),
            frameBreaker = json.optString("frameBreaker").takeIf { it == PlayerId.ONE.name || it == PlayerId.TWO.name }
                ?.let(PlayerId::valueOf)
                ?: if (json.optInt("frameNumber", 1) % 2 == 1) PlayerId.ONE else PlayerId.TWO,
            frameNumber = json.getInt("frameNumber"),
            frameFinished = json.getBoolean("frameFinished"),
            frameWinner = winnerName?.let(PlayerId::valueOf),
            matchFinished = json.getBoolean("matchFinished"),
            respottedBlack = json.optBoolean("respottedBlack", false),
            frameEvents = json.optJSONArray("frameEvents")?.let { a -> (0 until a.length()).map(a::getString) } ?: emptyList(),
            snookerRulesState = json.optJSONObject("snookerRulesState")?.let(SnookerRulesJson::readState),
            snookerRulesEvents = json.optJSONArray("snookerRulesEvents")?.let(SnookerRulesJson::readEvents) ?: emptyList(),
            matchId = matchId,
            frameId = frameId
        )
    }

    private fun newSession() = MatchSession(MatchState(mapOf(
        PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
        PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
    )))



    /** Exports a versioned snapshot without deleting or changing the live store. */
    fun exportBackupJson(): String {
        val archive = prefs.getString(KEY_ARCHIVE, null) ?: "[]"
        val session = prefs.getString(KEY_SESSION, null)
        val archiveBackup = prefs.getString(KEY_ARCHIVE_BACKUP, null)
        val sessionBackup = prefs.getString(KEY_SESSION_BACKUP, null)
        return JSONObject().apply {
            put("format", "USTAAD_BACKUP")
            put("version", 1)
            put("createdAtMillis", System.currentTimeMillis())
            put("archive", archive)
            put("session", session ?: JSONObject.NULL)
            put("archiveBackup", archiveBackup ?: JSONObject.NULL)
            put("sessionBackup", sessionBackup ?: JSONObject.NULL)
        }.toString(2)
    }

    /**
     * Validates the complete incoming archive/session before changing any preference.
     * Current valid snapshots are retained as recovery copies before import.
     */
    fun restoreBackupJson(raw: String): Boolean = runCatching {
        val root = JSONObject(raw)
        require(root.optString("format") == "USTAAD_BACKUP")
        require(root.optInt("version") == 1)
        val archiveRaw = root.getString("archive")
        decodeArchive(archiveRaw)
        val sessionValue = root.opt("session")
        val sessionRaw = if (sessionValue == null || sessionValue == JSONObject.NULL) null else sessionValue as String
        if (sessionRaw != null) decodeSession(sessionRaw)

        val currentArchive = prefs.getString(KEY_ARCHIVE, null)
        val currentSession = prefs.getString(KEY_SESSION, null)
        val editor = prefs.edit()
        if (currentArchive != null && runCatching { decodeArchive(currentArchive) }.isSuccess) {
            editor.putString(KEY_ARCHIVE_BACKUP, currentArchive)
        }
        if (currentSession != null && runCatching { decodeSession(currentSession) }.isSuccess) {
            editor.putString(KEY_SESSION_BACKUP, currentSession)
        }
        editor.putString(KEY_ARCHIVE, archiveRaw)
        if (sessionRaw == null) editor.remove(KEY_SESSION) else editor.putString(KEY_SESSION, sessionRaw)
        editor.commit()
    }.getOrDefault(false)

    fun loadSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)
    fun saveSoundEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply() }
    fun loadHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
    fun saveHapticsEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply() }

    companion object {
        private const val KEY_ARCHIVE = "completed_frames_v1"
        private const val KEY_ARCHIVE_BACKUP = "completed_frames_backup_v1"
        private const val KEY_SESSION = "active_session_v1"
        private const val KEY_SESSION_BACKUP = "active_session_backup_v1"
        private const val KEY_TRIAL_RESET_COMPLETE = "trial_data_reset_v1"
        private const val KEY_SOUND_ENABLED = "sound_enabled_v1"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled_v1"
    }
}

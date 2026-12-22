package com.ustaad.app.data

import android.content.Context
import com.ustaad.app.domain.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class BackupRestoreResult { RESTORED, INVALID_BACKUP, NEWER_LOCAL_DATA }

data class LocalStoreSnapshot(
    val archive: MatchArchive,
    val session: MatchSession,
    val sessionJson: String,
    val lastModifiedAtMillis: Long
)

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

    @Synchronized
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


    /**
     * Adds a deterministic, clearly tagged 12-month history for the pre-release trial.
     * It runs once and only when there are no existing completed records or active match.
     * The records are synthetic and are not presented as genuine match results.
     */
    @Synchronized
    fun seedTrialHistoryIfEmpty(): Boolean {
        if (prefs.getBoolean(KEY_TRIAL_HISTORY_SEEDED, false)) return false
        val current = loadArchive()
        val active = loadSession().state
        val hasActiveMatch = active.frameEvents.isNotEmpty() ||
            active.player(PlayerId.ONE).score > 0 || active.player(PlayerId.TWO).score > 0
        if (current.frames.isNotEmpty() || current.matches.isNotEmpty() || hasActiveMatch) {
            prefs.edit().putBoolean(KEY_TRIAL_HISTORY_SEEDED, true).commit()
            return false
        }

        val random = Random(20261222)
        val now = System.currentTimeMillis()
        val yearMillis = 365L * 24L * 60L * 60L * 1000L
        val frames = mutableListOf<FrameRecord>()
        val matches = mutableListOf<MatchRecord>()

        repeat(90) { matchIndex ->
            val matchId = "trial-match-$matchIndex"
            val matchTime = now - yearMillis + (yearMillis * matchIndex / 89L)
            val frameCount = random.nextInt(2, 6)
            var shoaibFrames = 0
            var naeemFrames = 0

            repeat(frameCount) { frameIndex ->
                val frameId = "$matchId-frame-$frameIndex"
                val winner = if (random.nextBoolean()) PlayerId.ONE else PlayerId.TWO
                if (winner == PlayerId.ONE) shoaibFrames++ else naeemFrames++
                val shoaibBreak = random.nextInt(0, 86)
                val naeemBreak = random.nextInt(0, 86)
                val winnerScore = random.nextInt(58, 148)
                val loserScore = random.nextInt(8, 105)
                val shoaibScore = if (winner == PlayerId.ONE) winnerScore else loserScore
                val naeemScore = if (winner == PlayerId.TWO) winnerScore else loserScore
                val frameTime = matchTime + frameIndex * 42L * 60L * 1000L
                val scoringEvents = mutableListOf<RulesEvent>()
                val eventDescriptions = mutableListOf<String>("TRIAL DATA • Synthetic historical frame")

                repeat(random.nextInt(12, 29)) { eventIndex ->
                    val player = if (random.nextBoolean()) PlayerId.ONE else PlayerId.TWO
                    val timestamp = frameTime + eventIndex * 95_000L
                    val isFoul = eventIndex % 9 == 8
                    val ballOn = if (random.nextBoolean()) BallOn.RED else BallOn.ANY_COLOUR
                    if (isFoul) {
                        val penalty = random.nextInt(4, 8)
                        scoringEvents += RulesEvent(
                            eventId = "$frameId-event-$eventIndex",
                            sequence = eventIndex + 1,
                            timestampMillis = timestamp,
                            player = player,
                            type = RulesEventType.FOUL,
                            ballOn = ballOn,
                            penalty = penalty,
                            foul = FoulType.WRONG_BALL_FIRST,
                            matchId = matchId,
                            frameId = frameId
                        )
                        eventDescriptions += "TRIAL DATA • ${player.name} foul (+$penalty)"
                    } else {
                        val ball = if (ballOn == BallOn.RED) SnookerBall.RED else {
                            listOf(SnookerBall.YELLOW, SnookerBall.GREEN, SnookerBall.BROWN,
                                SnookerBall.BLUE, SnookerBall.PINK, SnookerBall.BLACK).random(random)
                        }
                        scoringEvents += RulesEvent(
                            eventId = "$frameId-event-$eventIndex",
                            sequence = eventIndex + 1,
                            timestampMillis = timestamp,
                            player = player,
                            type = RulesEventType.POT,
                            balls = listOf(ball),
                            ballOn = ballOn,
                            points = ball.points,
                            matchId = matchId,
                            frameId = frameId,
                            redCount = if (ball == SnookerBall.RED) 1 else 0
                        )
                        eventDescriptions += "TRIAL DATA • ${player.name} potted ${ball.name} (+${ball.points})"
                    }
                }

                frames += FrameRecord(
                    frameNumber = frameIndex + 1,
                    completedAtMillis = frameTime,
                    shoaibScore = shoaibScore,
                    naeemScore = naeemScore,
                    winner = winner,
                    events = eventDescriptions,
                    highestBreak = maxOf(shoaibBreak, naeemBreak),
                    shoaibHighestBreak = shoaibBreak,
                    naeemHighestBreak = naeemBreak,
                    matchId = matchId,
                    frameId = frameId,
                    scoringEvents = scoringEvents
                )
            }

            matches += MatchRecord(
                matchId = matchId,
                completedAtMillis = matchTime,
                shoaibFramesWon = shoaibFrames,
                naeemFramesWon = naeemFrames,
                completedFrameCount = frameCount
            )
        }

        saveArchive(MatchArchive(frames = frames, matches = matches))
        prefs.edit().putBoolean(KEY_TRIAL_HISTORY_SEEDED, true).commit()
        return true
    }

    private fun decodeArchive(raw: String): MatchArchive {
        val root = runCatching { JSONObject(raw) }.getOrNull()
        val array = root?.optJSONArray("frames") ?: JSONArray(raw)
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
        return MatchArchive(records, readMatchRecords(raw))
    }

    private fun readMatchRecords(raw: String): List<MatchRecord> {
        val root = runCatching { JSONObject(raw) }.getOrNull()
        val array = root?.optJSONArray("matches") ?: return emptyList()
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            MatchRecord(
                matchId = item.getString("matchId"),
                completedAtMillis = item.getLong("completedAt"),
                shoaibFramesWon = item.getInt("shoaibFramesWon"),
                naeemFramesWon = item.getInt("naeemFramesWon"),
                completedFrameCount = item.getInt("completedFrameCount"),
                unfinishedFrameNumber = if (item.isNull("unfinishedFrameNumber")) null else item.optInt("unfinishedFrameNumber"),
                unfinishedShoaibScore = item.optInt("unfinishedShoaibScore", 0),
                unfinishedNaeemScore = item.optInt("unfinishedNaeemScore", 0)
            )
        }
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
        val root = JSONObject().apply {
            put("frames", array)
            put("matches", JSONArray().apply {
                archive.matches.forEach { match ->
                    put(JSONObject().apply {
                        put("matchId", match.matchId)
                        put("completedAt", match.completedAtMillis)
                        put("shoaibFramesWon", match.shoaibFramesWon)
                        put("naeemFramesWon", match.naeemFramesWon)
                        put("completedFrameCount", match.completedFrameCount)
                        put("unfinishedFrameNumber", match.unfinishedFrameNumber ?: JSONObject.NULL)
                        put("unfinishedShoaibScore", match.unfinishedShoaibScore)
                        put("unfinishedNaeemScore", match.unfinishedNaeemScore)
                    })
                }
            })
        }
        return root.toString()
    }

    /** Atomically persists the active session and derived archive in one preference commit. */
    @Synchronized
    fun saveSnapshot(session: MatchSession, archive: MatchArchive) {
        val editor = prefs.edit()
        prefs.getString(KEY_ARCHIVE, null)?.let { old ->
            val cleanOld = runCatching { decodeArchive(old).withoutDemoFrames() }.getOrNull()
            if (cleanOld != null) editor.putString(KEY_ARCHIVE_BACKUP, encodeArchive(cleanOld))
        }
        prefs.getString(KEY_SESSION, null)?.let { old ->
            if (runCatching { decodeSession(old) }.isSuccess) editor.putString(KEY_SESSION_BACKUP, old)
        }
        editor.putString(KEY_ARCHIVE, encodeArchive(archive.withoutDemoFrames()))
            .putString(KEY_SESSION, encodeSession(session))
            .putLong(KEY_LAST_MODIFIED, System.currentTimeMillis())
            .commit()
    }

    @Synchronized
    fun deleteMatch(matchId: String) {
        val current = loadArchive()
        saveArchive(MatchArchive(
            frames = current.frames.filterNot { it.matchId == matchId },
            matches = current.matches.filterNot { it.matchId == matchId }
        ))
    }

    @Synchronized
    fun saveArchive(archive: MatchArchive) {
        val editor = prefs.edit()
        prefs.getString(KEY_ARCHIVE, null)?.let { old ->
            val cleanOld = runCatching { decodeArchive(old).withoutDemoFrames() }.getOrNull()
            if (cleanOld != null) editor.putString(KEY_ARCHIVE_BACKUP, encodeArchive(cleanOld))
        }
        editor.putString(KEY_ARCHIVE, encodeArchive(archive.withoutDemoFrames()))
            .putLong(KEY_LAST_MODIFIED, System.currentTimeMillis())
            .apply()
    }

    @Synchronized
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

    private fun encodeSession(session: MatchSession): String {
        val undo = JSONArray()
        session.undo.forEach { event ->
            undo.put(JSONObject().apply {
                put("label", event.label)
                put("before", writeState(event.before))
            })
        }
        return JSONObject().apply {
            put("state", writeState(session.state))
            put("undo", undo)
        }.toString()
    }

    @Synchronized
    fun saveSession(session: MatchSession) {
        val editor = prefs.edit()
        prefs.getString(KEY_SESSION, null)?.let { editor.putString(KEY_SESSION_BACKUP, it) }
        editor.putString(KEY_SESSION, encodeSession(session))
            .putLong(KEY_LAST_MODIFIED, System.currentTimeMillis())
            .apply()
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

    @Synchronized
    fun exportRoomSnapshot(): LocalStoreSnapshot {
        val archive = loadArchive()
        val session = loadSession()
        return LocalStoreSnapshot(
            archive = archive,
            session = session,
            sessionJson = encodeSession(session),
            lastModifiedAtMillis = lastModifiedAt()
        )
    }

    @Synchronized
    fun lastModifiedAt(): Long = prefs.getLong(KEY_LAST_MODIFIED, 0L)

    fun exportArchiveJson(): String = encodeArchive(loadArchive())

    fun exportSessionJson(): String = encodeSession(loadSession())

    /** Imports a Room snapshot only after both the archive and live session validate. */
    @Synchronized
    fun importRoomSnapshot(archive: MatchArchive, sessionJson: String): Boolean {
        val parsedSession = runCatching { decodeSession(sessionJson) }.getOrNull() ?: return false
        saveSnapshot(parsedSession, archive)
        return true
    }

    fun loadBooleanSetting(name: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean("setting_$name", defaultValue)

    fun saveBooleanSetting(name: String, value: Boolean) {
        prefs.edit().putBoolean("setting_$name", value).apply()
    }

    /** Produces a versioned, self-contained backup without changing the live records. */
    @Synchronized
    fun exportBackupJson(): String {
        val archive = loadArchive()
        val session = loadSession()
        return JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("version", BACKUP_VERSION)
            put("createdAt", System.currentTimeMillis())
            put("archive", encodeArchive(archive))
            put("session", encodeSession(session))
            put("settings", JSONObject().apply {
                put("sound", loadBooleanSetting("sound", false))
                put("haptics", loadBooleanSetting("haptics", true))
                put("compactLayout", loadBooleanSetting("compactLayout", false))
            })
        }.toString()
    }

    /**
     * Validates both records before writing anything. If local records exist and are
     * newer (or have no trustworthy modification timestamp), the caller must confirm.
     */
    @Synchronized
    fun restoreBackupJson(raw: String, allowOverwrite: Boolean = false): BackupRestoreResult {
        val backup = runCatching { JSONObject(raw) }.getOrNull() ?: return BackupRestoreResult.INVALID_BACKUP
        if (backup.optString("format") != BACKUP_FORMAT || backup.optInt("version") != BACKUP_VERSION) {
            return BackupRestoreResult.INVALID_BACKUP
        }
        val archiveRaw = backup.optString("archive").takeIf { it.isNotBlank() }
            ?: return BackupRestoreResult.INVALID_BACKUP
        val sessionRaw = backup.optString("session").takeIf { it.isNotBlank() }
            ?: return BackupRestoreResult.INVALID_BACKUP
        val restoredArchive = runCatching { decodeArchive(archiveRaw).withoutDemoFrames() }.getOrNull()
            ?: return BackupRestoreResult.INVALID_BACKUP
        val restoredSession = runCatching { decodeSession(sessionRaw) }.getOrNull()
            ?: return BackupRestoreResult.INVALID_BACKUP

        val currentArchiveRaw = prefs.getString(KEY_ARCHIVE, null)
        val currentSessionRaw = prefs.getString(KEY_SESSION, null)
        val hasValidLocalData =
            currentArchiveRaw?.let { runCatching { decodeArchive(it) }.isSuccess } == true ||
            currentSessionRaw?.let { runCatching { decodeSession(it) }.isSuccess } == true
        val localModifiedAt = prefs.getLong(KEY_LAST_MODIFIED, 0L)
        val backupCreatedAt = backup.optLong("createdAt", 0L)
        if (hasValidLocalData && !allowOverwrite &&
            (localModifiedAt == 0L || localModifiedAt > backupCreatedAt)
        ) {
            return BackupRestoreResult.NEWER_LOCAL_DATA
        }

        val editor = prefs.edit()
        currentArchiveRaw?.let { editor.putString(KEY_ARCHIVE_BACKUP, it) }
        currentSessionRaw?.let { editor.putString(KEY_SESSION_BACKUP, it) }
        editor.putString(KEY_ARCHIVE, encodeArchive(restoredArchive))
        editor.putString(KEY_SESSION, encodeSession(restoredSession))
        val settings = backup.optJSONObject("settings")
        if (settings != null) {
            if (settings.has("sound")) editor.putBoolean("setting_sound", settings.optBoolean("sound"))
            if (settings.has("haptics")) editor.putBoolean("setting_haptics", settings.optBoolean("haptics"))
            if (settings.has("compactLayout")) editor.putBoolean("setting_compactLayout", settings.optBoolean("compactLayout"))
        }
        editor.putLong(KEY_LAST_MODIFIED, System.currentTimeMillis())
        return if (editor.commit()) BackupRestoreResult.RESTORED else BackupRestoreResult.INVALID_BACKUP
    }

    companion object {
        private const val KEY_ARCHIVE = "completed_frames_v1"
        private const val KEY_ARCHIVE_BACKUP = "completed_frames_backup_v1"
        private const val KEY_SESSION = "active_session_v1"
        private const val KEY_SESSION_BACKUP = "active_session_backup_v1"
        private const val KEY_TRIAL_RESET_COMPLETE = "trial_data_reset_v1"
        private const val KEY_TRIAL_HISTORY_SEEDED = "trial_history_seeded_v1"
        private const val KEY_LAST_MODIFIED = "records_last_modified_v1"
        private const val BACKUP_FORMAT = "USTAAD_BACKUP"
        private const val BACKUP_VERSION = 1
    }
}

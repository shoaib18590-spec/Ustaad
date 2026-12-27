package com.ustaad.app.data

import android.content.Context
import androidx.room.Room
import com.ustaad.app.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Room-backed structured archive with a safe SharedPreferences import/recovery path.
 * The SharedPreferences store remains a last-known-good compatibility copy.
 */
class RoomMatchRepository(context: Context) {
    private val database = Room.databaseBuilder(
        context.applicationContext,
        UstaadDatabase::class.java,
        "ustaad_matches.db"
    ).build()
    private val dao = database.matchDao()
    private val mutex = Mutex()

    suspend fun reconcile(legacyStore: LocalMatchStore) = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val active = dao.loadActiveMatch()
                val localModified = legacyStore.lastModifiedAt()
                if (active != null && active.updatedAtMillis > localModified) {
                    val frames = dao.loadFrames().map(::toFrameRecord)
                    val matches = dao.loadMatches().map(::toMatchRecord)
                    val restored = legacyStore.importRoomSnapshot(MatchArchive(frames, matches), active.sessionJson)
                    if (!restored) persistLocked(legacyStore)
                } else {
                    persistLocked(legacyStore)
                }
            } catch (_: Exception) {
                // Re-seed Room from the compatibility copy when its rows are damaged.
                runCatching { persistLocked(legacyStore) }
            }
        }
    }

    suspend fun persist(legacyStore: LocalMatchStore) = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching { persistLocked(legacyStore) }
        }
    }

    private suspend fun persistLocked(legacyStore: LocalMatchStore) {
        val snapshot = legacyStore.exportRoomSnapshot()
        val archive = snapshot.archive
        val session = snapshot.session
        val updatedAt = maxOf(System.currentTimeMillis(), snapshot.lastModifiedAtMillis)
        val active = ActiveMatchEntity(
            matchId = session.state.matchId,
            frameId = session.state.frameId,
            frameNumber = session.state.frameNumber,
            matchFinished = session.state.matchFinished,
            sessionJson = snapshot.sessionJson,
            updatedAtMillis = updatedAt
        )
        dao.replaceAll(
            archive.frames.map(::toEntity),
            archive.matches.map(::toEntity),
            active
        )
    }

    private fun toEntity(frame: FrameRecord) = CompletedFrameEntity(
        frameId = frame.frameId,
        matchId = frame.matchId,
        frameNumber = frame.frameNumber,
        completedAtMillis = frame.completedAtMillis,
        shoaibScore = frame.shoaibScore,
        naeemScore = frame.naeemScore,
        winner = frame.winner.name,
        eventsJson = JSONArray(frame.events).toString(),
        highestBreak = frame.highestBreak,
        shoaibHighestBreak = frame.shoaibHighestBreak,
        naeemHighestBreak = frame.naeemHighestBreak,
        scoringEventsJson = SnookerRulesJson.writeEvents(frame.scoringEvents).toString()
    )

    private fun toFrameRecord(entity: CompletedFrameEntity) = FrameRecord(
        frameNumber = entity.frameNumber,
        completedAtMillis = entity.completedAtMillis,
        shoaibScore = entity.shoaibScore,
        naeemScore = entity.naeemScore,
        winner = PlayerId.valueOf(entity.winner),
        events = JSONArray(entity.eventsJson).let { array -> (0 until array.length()).map(array::getString) },
        highestBreak = entity.highestBreak,
        shoaibHighestBreak = entity.shoaibHighestBreak,
        naeemHighestBreak = entity.naeemHighestBreak,
        matchId = entity.matchId,
        frameId = entity.frameId,
        scoringEvents = SnookerRulesJson.readEvents(JSONArray(entity.scoringEventsJson))
    )

    private fun toEntity(match: MatchRecord) = CompletedMatchEntity(
        matchId = match.matchId,
        completedAtMillis = match.completedAtMillis,
        shoaibFramesWon = match.shoaibFramesWon,
        naeemFramesWon = match.naeemFramesWon,
        completedFrameCount = match.completedFrameCount,
        unfinishedFrameNumber = match.unfinishedFrameNumber,
        unfinishedShoaibScore = match.unfinishedShoaibScore,
        unfinishedNaeemScore = match.unfinishedNaeemScore
    )

    private fun toMatchRecord(entity: CompletedMatchEntity) = MatchRecord(
        matchId = entity.matchId,
        completedAtMillis = entity.completedAtMillis,
        shoaibFramesWon = entity.shoaibFramesWon,
        naeemFramesWon = entity.naeemFramesWon,
        completedFrameCount = entity.completedFrameCount,
        unfinishedFrameNumber = entity.unfinishedFrameNumber,
        unfinishedShoaibScore = entity.unfinishedShoaibScore,
        unfinishedNaeemScore = entity.unfinishedNaeemScore
    )
}

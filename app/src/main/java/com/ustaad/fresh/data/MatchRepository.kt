package com.ustaad.fresh.data

import com.google.gson.Gson
import com.ustaad.fresh.domain.MatchState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class SavedMatch(val id:String,val createdAt:Long,val updatedAt:Long,val state:MatchState,val finished:Boolean)
class MatchRepository(private val dao:MatchDao,private val gson:Gson=Gson()) {
 val active:Flow<SavedMatch?> = dao.observeActive().map{it?.toSaved()}
 val history:Flow<List<SavedMatch>> = dao.observeHistory().map{rows->rows.map{it.toSaved()}}
 val all:Flow<List<SavedMatch>> = dao.observeAll().map{rows->rows.map{it.toSaved()}}
 suspend fun create():SavedMatch {
  val now=System.currentTimeMillis()
  val saved=SavedMatch(UUID.randomUUID().toString(),now,now,MatchState(),false)
  persist(saved);return saved
 }
 suspend fun save(match:SavedMatch,state:MatchState,finished:Boolean=state.isComplete):SavedMatch {
  val updated=match.copy(updatedAt=System.currentTimeMillis(),state=state,finished=finished)
  persist(updated);return updated
 }
 suspend fun find(id:String):SavedMatch?=dao.get(id)?.toSaved()
 suspend fun delete(id:String)=dao.delete(id)
 private suspend fun persist(m:SavedMatch) {
  dao.put(MatchEntity(m.id,m.createdAt,m.updatedAt,m.finished,m.state.snapshot.shoaibFrames,
   m.state.snapshot.naeemFrames,gson.toJson(m.state)))
 }
 private fun MatchEntity.toSaved():SavedMatch = SavedMatch(id,createdAt,updatedAt,
  gson.fromJson(stateJson,MatchState::class.java) ?: MatchState(),finished)
}

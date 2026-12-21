package com.ustaad.fresh.data
import com.google.gson.Gson
import com.ustaad.fresh.domain.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
data class SavedMatch(val id:String,val createdAt:Long,val updatedAt:Long,val state:MatchState,val finished:Boolean)
class MatchRepository(private val dao:MatchDao,private val gson:Gson=Gson()){
 val active:Flow<SavedMatch?> = dao.observeActive().map{it?.toSaved()}
 val history:Flow<List<SavedMatch>> = dao.observeHistory().map{rows->rows.map{it.toSaved()}}
 val all:Flow<List<SavedMatch>> = dao.observeAll().map{rows->rows.map{it.toSaved()}}
 suspend fun create():SavedMatch{val now=System.currentTimeMillis();val m=SavedMatch(UUID.randomUUID().toString(),now,now,MatchState(),false);persist(m);return m}
 suspend fun save(match:SavedMatch,state:MatchState,finished:Boolean=state.isComplete):SavedMatch{val m=match.copy(updatedAt=System.currentTimeMillis(),state=state,finished=finished);persist(m);return m}
 suspend fun find(id:String):SavedMatch?=dao.get(id)?.toSaved()
 suspend fun loadDemoYear():Int {
  if(dao.countDemoMatches()>0)return 0
  val calendar=java.util.Calendar.getInstance()
  calendar.set(2026,java.util.Calendar.JANUARY,1,12,0,0)
  calendar.set(java.util.Calendar.MILLISECOND,0)
  val start=calendar.timeInMillis
  val end=java.util.Calendar.getInstance().apply{set(2026,java.util.Calendar.DECEMBER,21,12,0,0);set(java.util.Calendar.MILLISECOND,0)}.timeInMillis
  val total=156
  repeat(total){index->
   val dayOffset=(index.toDouble()*(end-start).toDouble()/(total-1)).toLong()
   val created=start+dayOffset
   val frameCount=3+(index%5)
   val shWins=when(index%4){0->frameCount;1->frameCount-1;2->1;else->frameCount/2}
   val naWins=frameCount-shWins
   val frames=(1..frameCount).map{number->
    val shWon=number<=shWins
    val shPoints=if(shWon)52+(index*11+number*7)%47 else 18+(index*5+number*9)%55
    val naPoints=if(shWon)16+(index*3+number*13)%52 else 50+(index*7+number*5)%49
    FrameRecord(number,shPoints,naPoints,12+(index*3+number*7)%76,10+(index*5+number*11)%72,
     when{shPoints>naPoints->Player.SHOAIB;naPoints>shPoints->Player.NAEEM;else->null},true)
   }
   val shTotal=frames.count{it.winner==Player.SHOAIB}
   val naTotal=frames.count{it.winner==Player.NAEEM}
   val last=frames.last()
   val snapshot=EngineSnapshot(shoaibPoints=last.shoaibPoints,naeemPoints=last.naeemPoints,
    shoaibHighestBreak=frames.maxOf{it.shoaibHighestBreak},naeemHighestBreak=frames.maxOf{it.naeemHighestBreak},
    frameNumber=frameCount,frameComplete=true,matchComplete=true,shoaibFrames=shTotal,naeemFrames=naTotal)
   val actor=if(shTotal>naTotal)Player.SHOAIB else Player.NAEEM
   val state=MatchState(snapshot=snapshot,frames=frames,events=listOf(MatchEvent(1,MatchEventType.MATCH_COMPLETED,actor,before=snapshot)))
   val id="DEMO-2026-${(index+1).toString().padStart(3,'0')}"
   persist(SavedMatch(id,created,created,state,true))
  }
  return total
 }
 suspend fun clearDemoYear(){dao.deleteDemoMatches()}
 private suspend fun persist(m:SavedMatch){dao.put(MatchEntity(m.id,m.createdAt,m.updatedAt,m.finished,m.state.snapshot.shoaibFrames,m.state.snapshot.naeemFrames,gson.toJson(m.state)))}
 private fun MatchEntity.toSaved()=SavedMatch(id,createdAt,updatedAt,gson.fromJson(stateJson,MatchState::class.java)?:MatchState(),finished)
}

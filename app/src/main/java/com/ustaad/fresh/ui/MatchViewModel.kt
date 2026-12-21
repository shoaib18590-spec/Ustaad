package com.ustaad.fresh.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ustaad.fresh.data.*
import com.ustaad.fresh.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UstaadUiState(
 val screen:String="HOME",val current:SavedMatch?=null,
 val history:List<SavedMatch> = emptyList(),val selected:SavedMatch?=null,
 val message:String?=null,val foulPending:Boolean=false
)
class MatchViewModel(app:Application):AndroidViewModel(app) {
 private val repository=MatchRepository(UstaadDatabase.get(app).matchDao())
 private val mutable=MutableStateFlow(UstaadUiState())
 val ui:StateFlow<UstaadUiState> = mutable.asStateFlow()
 init {
  viewModelScope.launch {
   combine(repository.active,repository.history){active,history->active to history}
    .collect{(active,history)->mutable.update{it.copy(current=active,history=history)}}
  }
 }
 fun newMatch(){viewModelScope.launch{val match=repository.create();mutable.update{it.copy(screen="LIVE",current=match,message=null)}}}
 fun resume(){mutable.update{it.copy(screen="LIVE",message=null)}}
 fun home(){mutable.update{it.copy(screen="HOME",selected=null)}}
 fun history(){mutable.update{it.copy(screen="HISTORY")}}
 fun stats(){mutable.update{it.copy(screen="STATS")}}
 fun openMatch(match:SavedMatch){mutable.update{it.copy(screen="DETAILS",selected=match)}}
 fun openFrame(match:SavedMatch,frame:FrameRecord){mutable.update{it.copy(screen="FRAME",selected=match.copy(state=match.state.copy(frames=listOf(frame))))}}
 fun backToDetails(){mutable.update{it.copy(screen="DETAILS")}}
 fun score(ball:Ball)=apply { SnookerEngine.potCurrent(ball) }
 private fun SnookerEngine.potCurrent(ball:Ball){reduce{SnookerEngine.pot(it,ball)}}
 fun handover(type:MatchEventType=MatchEventType.PLAYER_CHANGE)=reduce{SnookerEngine.handOver(it,type)}
 fun foul(points:Int){reduce{SnookerEngine.foul(it,points)};mutable.update{it.copy(foulPending=true)}}
 fun resolveFoul(decision:FoulDecision){reduce{SnookerEngine.resolveFoul(it,decision)};mutable.update{it.copy(foulPending=false)}}
 fun undo()=reduce{SnookerEngine.undo(it)}
 fun nextFrame()=reduce{SnookerEngine.nextFrame(it)}
 fun finishMatch()=reduce{SnookerEngine.finishMatch(it)}
 fun saveFrame()=reduce{SnookerEngine.completeFrame(it)}
 fun dismissMessage(){mutable.update{it.copy(message=null)}}
 private fun reduce(action:(MatchState)->EngineResult){
  viewModelScope.launch{
   val match=mutable.value.current?:return@launch
   when(val result=action(match.state)){
    is EngineResult.Rejected->mutable.update{it.copy(message=result.reason)}
    is EngineResult.Success->{
     val saved=repository.save(match,result.state)
     mutable.update{it.copy(current=saved)}
    }
   }
  }
 }
}

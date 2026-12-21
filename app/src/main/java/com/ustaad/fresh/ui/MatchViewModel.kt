package com.ustaad.fresh.ui
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ustaad.fresh.data.*
import com.ustaad.fresh.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class UstaadUiState(val screen:String="HOME",val current:SavedMatch?=null,val history:List<SavedMatch> = emptyList(),val selected:SavedMatch?=null,val message:String?=null,val foulPending:Boolean=false,val ready:Boolean=false)
class MatchViewModel(app:Application):AndroidViewModel(app){
 private val repo=MatchRepository(UstaadDatabase.get(app).matchDao())
 private val mutex=Mutex()
 private val mutable=MutableStateFlow(UstaadUiState())
 val ui:StateFlow<UstaadUiState> = mutable.asStateFlow()
 init{viewModelScope.launch{combine(repo.active,repo.history){a,h->a to h}.collect{(a,h)->mutable.update{it.copy(current=a,history=h,foulPending=a?.state?.hasPendingFoul==true,ready=true)}}}}
 fun newMatch(){viewModelScope.launch{val m=repo.create();mutable.update{it.copy(screen="LIVE",current=m,message=null)}}}
 fun resume(){mutable.update{it.copy(screen="LIVE",message=null)}}
 fun live(){if(mutable.value.current==null)newMatch()else resume()}
 fun home(){mutable.update{it.copy(screen="HOME",selected=null)}}
 fun history(){mutable.update{it.copy(screen="HISTORY")}}
 fun stats(){mutable.update{it.copy(screen="STATS")}}
 fun openMatch(m:SavedMatch){mutable.update{it.copy(screen="DETAILS",selected=m)}}
 fun openFrame(m:SavedMatch,f:FrameRecord){mutable.update{it.copy(screen="FRAME",selected=m.copy(state=m.state.copy(frames=listOf(f))))}}
 fun backToDetails(){mutable.update{it.copy(screen="DETAILS")}}
 fun score(ball:Ball){reduce{SnookerEngine.pot(it,ball)}}
 fun handover(type:MatchEventType=MatchEventType.PLAYER_CHANGE){reduce{SnookerEngine.handOver(it,type)}}
 fun foul(points:Int){reduce{SnookerEngine.foul(it,points)}}
 fun resolveFoul(decision:FoulDecision){reduce{SnookerEngine.resolveFoul(it,decision)}}
 fun undo(){reduce{SnookerEngine.undo(it)}}
 fun nextFrame(){reduce{SnookerEngine.nextFrame(it)}}
 fun finishMatch(){reduce{SnookerEngine.finishMatch(it)}}
 fun saveFrame(){reduce{SnookerEngine.completeFrame(it)}}
 fun loadDemoData(){viewModelScope.launch{val count=repo.loadDemoYear();mutable.update{it.copy(message=if(count>0)"Loaded $count sample matches across 2026." else "2026 demo data is already loaded. Clear it before loading again.")}}}
 fun clearDemoData(){viewModelScope.launch{repo.clearDemoYear();mutable.update{it.copy(message="2026 demo matches cleared. Your real matches were kept.")}}}
 fun dismissMessage(){mutable.update{it.copy(message=null)}}
 private fun reduce(action:(MatchState)->EngineResult){viewModelScope.launch{mutex.withLock{
  val m=mutable.value.current?:return@withLock
  when(val r=action(m.state)){
   is EngineResult.Rejected->mutable.update{it.copy(message=r.reason)}
   is EngineResult.Success->{val saved=repo.save(m,r.state);mutable.update{it.copy(current=saved,foulPending=saved.state.hasPendingFoul)}}
  }
 }}}
}

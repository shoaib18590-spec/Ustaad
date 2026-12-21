package com.ustaad.fresh.domain

enum class Player { SHOAIB, NAEEM; fun opponent() = if (this == SHOAIB) NAEEM else SHOAIB }
enum class Ball(val points:Int) { RED(1), YELLOW(2), GREEN(3), BROWN(4), BLUE(5), PINK(6), BLACK(7) }
enum class VisitPhase { RED, COLOUR, CLEARANCE }
enum class MatchEventType { BALL_POTTED, FOUL, PLAYER_CHANGE, PASS, MISS, FOUL_DECISION, FRAME_COMPLETED, NEXT_FRAME, MATCH_COMPLETED, UNDO }
enum class FoulDecision { RETAKE, NEXT_PLAYER }
data class FrameRecord(val number:Int,val shoaibPoints:Int,val naeemPoints:Int,val shoaibHighestBreak:Int,val naeemHighestBreak:Int,val winner:Player?,val completed:Boolean=true)
data class EngineSnapshot(
 val shoaibPoints:Int=0,val naeemPoints:Int=0,val activePlayer:Player=Player.SHOAIB,
 val currentBreak:Int=0,val shoaibHighestBreak:Int=0,val naeemHighestBreak:Int=0,
 val redsRemaining:Int=15,val phase:VisitPhase=VisitPhase.RED,val clearanceIndex:Int=0,
 val frameNumber:Int=1,val frameComplete:Boolean=false,val matchComplete:Boolean=false,
 val shoaibFouls:Int=0,val naeemFouls:Int=0,val shoaibFrames:Int=0,val naeemFrames:Int=0
)
data class MatchEvent(val sequence:Long,val type:MatchEventType,val actor:Player,val points:Int=0,
 val ball:Ball?=null,val recipient:Player?=null,val decision:FoulDecision?=null,
 val note:String="",val before:EngineSnapshot)
data class MatchState(val snapshot:EngineSnapshot=EngineSnapshot(),val frames:List<FrameRecord> = emptyList(),
 val events:List<MatchEvent> = emptyList(),val undoneEvents:List<MatchEvent> = emptyList()) {
 val activePlayer get()=snapshot.activePlayer
 val shoaibScore get()=snapshot.shoaibPoints
 val naeemScore get()=snapshot.naeemPoints
 val currentBreak get()=snapshot.currentBreak
 val frameNumber get()=snapshot.frameNumber
 val isComplete get()=snapshot.matchComplete
 /** True when the latest effective scoring event is a foul with no effective decision. */
 val hasPendingFoul get()=events.asReversed().firstOrNull { event -> event.type != MatchEventType.UNDO && undoneEvents.none { it.sequence == event.sequence } }?.type == MatchEventType.FOUL
}
sealed interface EngineResult { data class Success(val state:MatchState):EngineResult; data class Rejected(val reason:String):EngineResult }

/** Pure snooker reducer. UI and persistence cannot bypass its legality checks. */
object SnookerEngine {
 private val clearance=listOf(Ball.YELLOW,Ball.GREEN,Ball.BROWN,Ball.BLUE,Ball.PINK,Ball.BLACK)
 fun pot(state:MatchState,ball:Ball):EngineResult {
  val s=state.snapshot
  if(s.frameComplete||s.matchComplete)return no("Frame is complete.")
  if(state.hasPendingFoul)return no("Resolve the foul decision before continuing.")
  val legal=when(s.phase){
   VisitPhase.RED->ball==Ball.RED
   VisitPhase.COLOUR->ball==Ball.RED || ball!=Ball.RED
   VisitPhase.CLEARANCE->clearance.getOrNull(s.clearanceIndex)==ball
  }
  if(!legal)return no("That ball is not on.")
  if(ball==Ball.RED && s.redsRemaining<=0)return no("No reds remain on the table.")
  var n=s.copy(shoaibPoints=s.shoaibPoints+if(s.activePlayer==Player.SHOAIB)ball.points else 0,
   naeemPoints=s.naeemPoints+if(s.activePlayer==Player.NAEEM)ball.points else 0,currentBreak=s.currentBreak+ball.points)
  n=when(s.phase){
   VisitPhase.RED->n.copy(redsRemaining=s.redsRemaining-1,phase=VisitPhase.COLOUR)
   VisitPhase.COLOUR->when {
    ball==Ball.RED->n.copy(redsRemaining=s.redsRemaining-1,phase=VisitPhase.COLOUR)
    s.redsRemaining>0->n.copy(phase=VisitPhase.RED)
    else->n.copy(phase=VisitPhase.CLEARANCE,clearanceIndex=0)
   }
   VisitPhase.CLEARANCE->n.copy(clearanceIndex=s.clearanceIndex+1,frameComplete=ball==Ball.BLACK)
  }
  n=when(s.activePlayer){Player.SHOAIB->n.copy(shoaibHighestBreak=maxOf(s.shoaibHighestBreak,n.currentBreak));Player.NAEEM->n.copy(naeemHighestBreak=maxOf(s.naeemHighestBreak,n.currentBreak))}
  return ok(state,n,MatchEventType.BALL_POTTED,s,ball.points,ball)
 }
 fun handOver(state:MatchState,type:MatchEventType=MatchEventType.PLAYER_CHANGE):EngineResult {
  val s=state.snapshot
  if(s.frameComplete||s.matchComplete)return no("Frame is complete.")
  if(state.hasPendingFoul)return no("Resolve the foul decision before changing the visit.")
  if(type !in setOf(MatchEventType.PLAYER_CHANGE,MatchEventType.PASS,MatchEventType.MISS))return no("Invalid visit change.")
  return ok(state,s.copy(activePlayer=s.activePlayer.opponent(),currentBreak=0),type,s)
 }
 fun foul(state:MatchState,penalty:Int):EngineResult {
  val s=state.snapshot
  if(s.frameComplete||s.matchComplete)return no("Frame is complete.")
  if(state.hasPendingFoul)return no("Resolve the existing foul decision first.")
  if(penalty !in 4..7)return no("Penalty must be between 4 and 7.")
  val recipient=s.activePlayer.opponent()
  val n=s.copy(shoaibPoints=s.shoaibPoints+if(recipient==Player.SHOAIB)penalty else 0,
   naeemPoints=s.naeemPoints+if(recipient==Player.NAEEM)penalty else 0,
   shoaibFouls=s.shoaibFouls+if(s.activePlayer==Player.SHOAIB)1 else 0,
   naeemFouls=s.naeemFouls+if(s.activePlayer==Player.NAEEM)1 else 0,currentBreak=0)
  val e=MatchEvent(state.events.size.toLong()+1,MatchEventType.FOUL,s.activePlayer,penalty,recipient=recipient,before=s)
  return EngineResult.Success(state.copy(snapshot=n,events=state.events+e))
 }
 fun resolveFoul(state:MatchState,decision:FoulDecision):EngineResult {
  if(!state.hasPendingFoul)return no("No foul is awaiting a decision.")
  val foul=state.events.asReversed().firstOrNull { event -> event.type != MatchEventType.UNDO && state.undoneEvents.none { it.sequence == event.sequence } } ?: return no("No foul is awaiting a decision.")
  val s=state.snapshot
  return ok(state,s.copy(activePlayer=if(decision==FoulDecision.RETAKE)foul.actor else foul.actor.opponent(),currentBreak=0),
   MatchEventType.FOUL_DECISION,s,decision=decision)
 }
 fun completeFrame(state:MatchState):EngineResult {
  val s=state.snapshot
  if(!s.frameComplete)return no("The final black has not been cleared.")
  if(state.frames.any{it.number==s.frameNumber})return no("Frame already saved.")
  val winner=when{ s.shoaibPoints>s.naeemPoints->Player.SHOAIB;s.naeemPoints>s.shoaibPoints->Player.NAEEM;else->null }
  val frame=FrameRecord(s.frameNumber,s.shoaibPoints,s.naeemPoints,s.shoaibHighestBreak,s.naeemHighestBreak,winner)
  val n=s.copy(shoaibFrames=s.shoaibFrames+if(winner==Player.SHOAIB)1 else 0,naeemFrames=s.naeemFrames+if(winner==Player.NAEEM)1 else 0)
  val e=MatchEvent(state.events.size.toLong()+1,MatchEventType.FRAME_COMPLETED,s.activePlayer,before=s)
  return EngineResult.Success(state.copy(snapshot=n,frames=state.frames+frame,events=state.events+e))
 }
 fun nextFrame(state:MatchState):EngineResult {
  val s=state.snapshot
  if(!s.frameComplete||state.frames.none{it.number==s.frameNumber})return no("Save the completed frame first.")
  val n=s.copy(shoaibPoints=0,naeemPoints=0,currentBreak=0,shoaibHighestBreak=0,naeemHighestBreak=0,
   redsRemaining=15,phase=VisitPhase.RED,clearanceIndex=0,frameNumber=s.frameNumber+1,frameComplete=false,activePlayer=Player.SHOAIB)
  return ok(state,n,MatchEventType.NEXT_FRAME,s)
 }
 fun finishMatch(state:MatchState):EngineResult {
  if(state.isComplete)return no("Match is already finished.")
  if(state.hasPendingFoul)return no("Resolve the foul decision before ending the match.")
  if(state.snapshot.frameComplete&&state.frames.none{it.number==state.frameNumber})return no("Save the completed frame first.")
  val s=state.snapshot
  val existing=state.frames.any{it.number==s.frameNumber}
  val winner=when{ s.shoaibPoints>s.naeemPoints->Player.SHOAIB;s.naeemPoints>s.shoaibPoints->Player.NAEEM;else->null }
  val frames=if(existing) state.frames else state.frames+FrameRecord(
   s.frameNumber,s.shoaibPoints,s.naeemPoints,s.shoaibHighestBreak,s.naeemHighestBreak,winner,false)
  val n=if(existing) s.copy(matchComplete=true) else s.copy(matchComplete=true,
   shoaibFrames=s.shoaibFrames+if(winner==Player.SHOAIB)1 else 0,
   naeemFrames=s.naeemFrames+if(winner==Player.NAEEM)1 else 0)
  val e=MatchEvent(state.events.size.toLong()+1,MatchEventType.MATCH_COMPLETED,s.activePlayer,before=s)
  return EngineResult.Success(state.copy(snapshot=n,frames=frames,events=state.events+e))
 }
 fun undo(state:MatchState):EngineResult {
  if(state.isComplete)return no("Completed matches are protected.")
  val e=state.events.asReversed().firstOrNull{it.type!=MatchEventType.UNDO && state.undoneEvents.none{u->u.sequence==it.sequence}}
   ?:return no("Nothing to undo.")
  if(e.type in setOf(MatchEventType.FRAME_COMPLETED,MatchEventType.NEXT_FRAME,MatchEventType.MATCH_COMPLETED))return no("This lifecycle event cannot be undone here.")
  val correction=MatchEvent(state.events.size.toLong()+1,MatchEventType.UNDO,state.activePlayer,note="Undid event #${e.sequence}",before=state.snapshot)
  return EngineResult.Success(state.copy(snapshot=e.before,events=state.events+correction,undoneEvents=state.undoneEvents+e))
 }
 private fun ok(st:MatchState,n:EngineSnapshot,t:MatchEventType,b:EngineSnapshot,p:Int=0,ball:Ball?=null,decision:FoulDecision?=null):EngineResult {
  val e=MatchEvent(st.events.size.toLong()+1,t,b.activePlayer,p,ball,decision=decision,before=b)
  return EngineResult.Success(st.copy(snapshot=n,events=st.events+e))
 }
 private fun no(reason:String)=EngineResult.Rejected(reason)
}

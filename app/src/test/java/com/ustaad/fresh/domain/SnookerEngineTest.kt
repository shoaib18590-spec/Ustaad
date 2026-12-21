package com.ustaad.fresh.domain
import org.junit.Assert.*
import org.junit.Test
class SnookerEngineTest {
 private fun ok(r:EngineResult)= (r as EngineResult.Success).state
 @Test fun redColourAlternationAndBreak(){var s=ok(SnookerEngine.pot(MatchState(),Ball.RED));assertEquals(VisitPhase.COLOUR,s.snapshot.phase);s=ok(SnookerEngine.pot(s,Ball.BLACK));assertEquals(8,s.shoaibScore);assertEquals(VisitPhase.RED,s.snapshot.phase)}
 @Test fun illegalBallRejected(){assertTrue(SnookerEngine.pot(MatchState(),Ball.BLUE) is EngineResult.Rejected)}
 @Test fun foulAwardsOpponentAndRetake(){var s=ok(SnookerEngine.foul(MatchState(),6));assertEquals(6,s.naeemScore);s=ok(SnookerEngine.resolveFoul(s,FoulDecision.RETAKE));assertEquals(Player.SHOAIB,s.activePlayer)}
 @Test fun foulNextPlayer(){var s=ok(SnookerEngine.foul(MatchState(),4));s=ok(SnookerEngine.resolveFoul(s,FoulDecision.NEXT_PLAYER));assertEquals(Player.NAEEM,s.activePlayer);assertEquals(4,s.naeemScore)}
 @Test fun undoRestoresPreviousSnapshot(){var s=ok(SnookerEngine.pot(MatchState(),Ball.RED));s=ok(SnookerEngine.pot(s,Ball.BLUE));s=ok(SnookerEngine.undo(s));assertEquals(1,s.shoaibScore);assertEquals(VisitPhase.COLOUR,s.snapshot.phase);assertEquals(1,s.currentBreak);s=ok(SnookerEngine.undo(s));assertEquals(0,s.shoaibScore)}
 @Test fun passHandsOver(){var s=ok(SnookerEngine.pot(MatchState(),Ball.RED));s=ok(SnookerEngine.handOver(s,MatchEventType.PASS));assertEquals(Player.NAEEM,s.activePlayer);assertEquals(0,s.currentBreak)}
 @Test fun matchCompletionLocksUndo(){val s=ok(SnookerEngine.finishMatch(MatchState()));assertTrue(SnookerEngine.undo(s) is EngineResult.Rejected)}
 @Test fun clearanceOrderIsEnforced(){var s=MatchState(EngineSnapshot(redsRemaining=0,phase=VisitPhase.CLEARANCE));assertTrue(SnookerEngine.pot(s,Ball.GREEN) is EngineResult.Rejected);s=ok(SnookerEngine.pot(s,Ball.YELLOW));assertEquals(1,s.snapshot.clearanceIndex)}
 @Test fun unresolvedFoulBlocksScoringAndVisitChanges(){
  val s=ok(SnookerEngine.foul(MatchState(),5))
  assertTrue(s.hasPendingFoul)
  assertTrue(SnookerEngine.pot(s,Ball.RED) is EngineResult.Rejected)
  assertTrue(SnookerEngine.handOver(s) is EngineResult.Rejected)
  assertTrue(SnookerEngine.foul(s,4) is EngineResult.Rejected)
  assertTrue(SnookerEngine.finishMatch(s) is EngineResult.Rejected)
 }
 @Test fun undoingFoulDecisionRestoresPendingDecision(){
  var s=ok(SnookerEngine.foul(MatchState(),6))
  s=ok(SnookerEngine.resolveFoul(s,FoulDecision.NEXT_PLAYER))
  assertFalse(s.hasPendingFoul)
  s=ok(SnookerEngine.undo(s))
  assertTrue(s.hasPendingFoul)
  assertTrue(SnookerEngine.pot(s,Ball.RED) is EngineResult.Rejected)
  s=ok(SnookerEngine.resolveFoul(s,FoulDecision.RETAKE))
  assertFalse(s.hasPendingFoul)
  assertEquals(Player.SHOAIB,s.activePlayer)
 }
 @Test fun undoingFoulItselfClearsPendingDecision(){
  var s=ok(SnookerEngine.foul(MatchState(),4))
  s=ok(SnookerEngine.undo(s))
  assertFalse(s.hasPendingFoul)
  assertEquals(0,s.naeemScore)
  assertTrue(SnookerEngine.pot(s,Ball.RED) is EngineResult.Success)
 }

}

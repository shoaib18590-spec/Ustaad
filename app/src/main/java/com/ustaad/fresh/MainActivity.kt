package com.ustaad.fresh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ustaad.fresh.data.SavedMatch
import com.ustaad.fresh.domain.*
import com.ustaad.fresh.ui.MatchViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Deep=Color(0xFF061F1A)
private val Baize=Color(0xFF0B493B)
private val Panel=Color(0xFF124F40)
private val Gold=Color(0xFFD6B15C)
private val Cream=Color(0xFFF6F0E2)
private val Muted=Color(0xFFB7C6BD)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{UstaadApp()}}
}

@Composable
private fun UstaadApp(vm:MatchViewModel=viewModel()){
 val ui by vm.ui.collectAsState()
 val current=ui.current
 val selected=ui.selected
 var showFoul by remember{mutableStateOf(false)}
 var showFoulDecision by remember{mutableStateOf(false)}
 var showEnd by remember{mutableStateOf(false)}
 var penalty by remember{mutableIntStateOf(4)}
 val s=current?.state?.snapshot
 LaunchedEffect(s?.frameComplete,s?.frameNumber,current?.state?.frames?.size){
  if(s?.frameComplete==true && current?.state?.frames?.none{it.number==s.frameNumber}==true)vm.saveFrame()
 }
 LaunchedEffect(ui.foulPending){if(ui.foulPending)showFoulDecision=true}
 MaterialTheme(colorScheme=darkColorScheme(primary=Gold,secondary=Gold,background=Deep,surface=Panel,onPrimary=Deep,onBackground=Cream,onSurface=Cream)){
  Box(Modifier.fillMaxSize().background(Deep)){
   Image(painterResource(R.drawable.baize_texture),contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop,alpha=.22f)
   Column(Modifier.fillMaxSize().padding(horizontal=16.dp, vertical=12.dp)){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text("USTAAD",fontSize=25.sp,fontWeight=FontWeight.Black,letterSpacing=4.sp,color=Gold)
    Spacer(Modifier.weight(1f))
    Text(if(s?.matchComplete==true)"SESSION SAVED" else if(ui.screen=="LIVE")"LIVE MATCH" else "SNOOKER CLUB",fontSize=10.sp,letterSpacing=1.5.sp,color=Muted)
   }
   Spacer(Modifier.height(14.dp))
   when(ui.screen){
    "HOME"->HomeContent(current,vm)
    "LIVE"->if(current!=null)LiveContent(current,vm,{showFoul=true},{showEnd=true})
    "HISTORY"->HistoryContent(ui.history,vm)
    "DETAILS"->if(selected!=null)MatchDetails(selected,vm)
    "FRAME"->if(selected!=null)FrameDetails(selected,vm)
    "STATS"->StatisticsContent(ui.history,vm)
    else->HomeContent(current,vm)
   }
   ui.message?.let{msg->
    AlertDialog(onDismissRequest={vm.dismissMessage()},containerColor=Panel,title={Text("USTAAD",color=Gold)},text={Text(msg,color=Cream)},confirmButton={TextButton(onClick={vm.dismissMessage()}){Text("OK",color=Gold)}})
   }
   }
  }
  if(showFoul)AlertDialog(onDismissRequest={showFoul=false},containerColor=Panel,title={Text("FOUL PENALTY",color=Gold,fontWeight=FontWeight.Bold)},text={
   Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
    Text("Select the penalty awarded to the opponent.",color=Cream)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf(4,5,6,7).forEach{v->
      val image=when(v){4->R.drawable.foul_4;5->R.drawable.foul_5;6->R.drawable.foul_6;else->R.drawable.foul_7}
      ArtworkControl(image,"Foul penalty $v",Modifier.weight(1f)){penalty=v;vm.foul(v);showFoul=false}
     }
    }
   }
  },confirmButton={TextButton(onClick={showFoul=false}){Text("CANCEL",color=Cream)}})
  if(showFoulDecision)AlertDialog(onDismissRequest={},containerColor=Panel,title={Text("FOUL RECORDED",color=Gold)},text={Text("Choose who takes the next shot.",color=Cream)},confirmButton={ArtworkControl(R.drawable.retake,"Retake the shot",Modifier.width(112.dp)){vm.resolveFoul(FoulDecision.RETAKE);showFoulDecision=false}},dismissButton={ArtworkControl(R.drawable.next_player,"Next player",Modifier.width(112.dp)){vm.resolveFoul(FoulDecision.NEXT_PLAYER);showFoulDecision=false}})
  if(showEnd)AlertDialog(onDismissRequest={showEnd=false},containerColor=Panel,title={Text("END MATCH?",color=Gold)},text={Text("Save this session and its recorded frames?",color=Cream)},confirmButton={ArtworkControl(R.drawable.confirm,"Confirm finish session",Modifier.width(112.dp)){vm.finishMatch();showEnd=false;vm.home()}},dismissButton={ArtworkControl(R.drawable.cancel,"Cancel ending match",Modifier.width(112.dp)){showEnd=false}})
  if(s?.frameComplete==true && current?.state?.frames?.any{it.number==s.frameNumber}==true && !s.matchComplete){
   AlertDialog(onDismissRequest={},containerColor=Panel,title={Text("FRAME COMPLETE",color=Gold)},text={Text("Frame ${s.frameNumber} has been saved.",color=Cream)},confirmButton={ArtworkControl(R.drawable.next_frame,"Start next frame",Modifier.width(112.dp)){vm.nextFrame()}},dismissButton={ArtworkControl(R.drawable.finish_session,"Finish session",Modifier.width(112.dp)){vm.finishMatch();vm.home()}})
  }
 }
}

@Composable private fun HomeContent(current:SavedMatch?,vm:MatchViewModel){
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(13.dp)){
  Spacer(Modifier.height(12.dp))
  Text("THE TABLE IS YOURS",color=Gold,fontSize=12.sp,letterSpacing=3.sp)
  Text("Shoaib  vs  Naeem",color=Cream,fontSize=29.sp,fontWeight=FontWeight.Bold)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
   PlayerPortraitCard("SHOAIB",R.drawable.shoaib_portrait,R.drawable.shoaib_avatar,Modifier.weight(1f))
   PlayerPortraitCard("NAEEM",R.drawable.naeem_portrait,R.drawable.naeem_avatar,Modifier.weight(1f))
  }
  Text("Two players. One table. Every point recorded.",color=Muted,fontSize=13.sp)
  Spacer(Modifier.height(8.dp))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
   if(current==null)ArtworkAction(R.drawable.new_match,"Start a new match",Modifier.weight(1f)){vm.newMatch()}
   else ArtworkAction(R.drawable.resume_match,"Resume unfinished match",Modifier.weight(1f)){vm.resume()}
   ArtworkAction(R.drawable.match_history,"Open match history",Modifier.weight(1f)){vm.history()}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
   ArtworkAction(R.drawable.statistics,"Open player statistics",Modifier.weight(1f)){vm.stats()}
  }
 }
}
@Composable private fun HomeButton(title:String,sub:String,primary:Boolean,onClick:()->Unit){
 Button(onClick=onClick,modifier=Modifier.fillMaxWidth().height(76.dp),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=if(primary)Gold else Panel,contentColor=if(primary)Deep else Cream),contentPadding=PaddingValues(horizontal=20.dp)){
  Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.Center){Text(title,fontWeight=FontWeight.ExtraBold,letterSpacing=1.2.sp,color=if(primary)Deep else Gold);Text(sub,fontSize=11.sp,color=if(primary)Deep.copy(alpha=.75f)else Muted)}
 }
}

@Composable private fun LiveContent(match:SavedMatch,vm:MatchViewModel,onFoul:()->Unit,onEnd:()->Unit){
 val s=match.state.snapshot
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("FRAME ${s.frameNumber}",color=Gold,fontWeight=FontWeight.Bold,letterSpacing=2.sp);Text("AT THE TABLE: ${s.activePlayer.name}",color=Cream,fontSize=11.sp,fontWeight=FontWeight.Bold)}
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
   ScorePanel("SHOAIB",s.shoaibPoints,s.activePlayer==Player.SHOAIB,R.drawable.shoaib_avatar,Modifier.weight(1f))
   ScorePanel("NAEEM",s.naeemPoints,s.activePlayer==Player.NAEEM,R.drawable.naeem_avatar,Modifier.weight(1f))
  }
  Row(Modifier.fillMaxWidth().background(Baize,RoundedCornerShape(10.dp)).padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween){
   Column{Text("CURRENT BREAK",color=Muted,fontSize=9.sp,letterSpacing=1.sp);Text(s.currentBreak.toString(),color=Gold,fontSize=25.sp,fontWeight=FontWeight.Black)}
   Column(horizontalAlignment=Alignment.End){Text("HIGHEST BREAK",color=Muted,fontSize=9.sp,letterSpacing=1.sp);Text("S ${s.shoaibHighestBreak}   N ${s.naeemHighestBreak}",color=Cream,fontWeight=FontWeight.Bold)}
  }
  val balls=listOf(Ball.RED,Ball.YELLOW,Ball.GREEN,Ball.BROWN,Ball.BLUE,Ball.PINK,Ball.BLACK)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
   balls.take(4).forEach{BallButton(it,Modifier.weight(1f)){vm.score(it)}}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
   balls.drop(4).forEach{BallButton(it,Modifier.weight(1f)){vm.score(it)}}
   Box(Modifier.weight(1f).height(68.dp).clickable{vm.handover()},contentAlignment=Alignment.Center){
   Image(painterResource(R.drawable.white_ball),contentDescription="White ball, end visit",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
  }
  }
  Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
   ArtworkControl(R.drawable.foul,"Record foul",Modifier.weight(1f),onFoul)
   ArtworkControl(R.drawable.pass,"Pass visit",Modifier.weight(1f)){vm.handover(MatchEventType.PASS)}
   ArtworkControl(R.drawable.miss,"Record miss",Modifier.weight(1f)){vm.handover(MatchEventType.MISS)}
   ArtworkControl(R.drawable.undo,"Undo last event",Modifier.weight(1f)){vm.undo()}
  }
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   ArtworkControl(R.drawable.home,"Return home",Modifier.weight(1f)){vm.home()}
   ArtworkControl(R.drawable.end_match,"End match",Modifier.weight(1f),onEnd)
  }
 }
}
@Composable private fun ScorePanel(name:String,score:Int,active:Boolean,avatar:Int,modifier:Modifier){
 Row(modifier.background(if(active)Color(0xFF1B604A)else Panel,RoundedCornerShape(14.dp)).border(if(active)2.dp else 1.dp,if(active)Gold else Color(0xFF2C6858),RoundedCornerShape(14.dp)).padding(9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
  Image(painterResource(avatar),contentDescription="$name player avatar",modifier=Modifier.size(48.dp).border(1.dp,Gold,CircleShape),contentScale=ContentScale.Crop)
  Column(Modifier.weight(1f)){
   Text(if(active)"● $name" else name,color=if(active)Gold else Muted,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=.6.sp)
   Text(score.toString(),color=Cream,fontSize=34.sp,fontWeight=FontWeight.Black)
  }
 }
}
@Composable private fun PlayerPortraitCard(name:String,portrait:Int,avatar:Int,modifier:Modifier){
 Column(modifier.background(Panel,RoundedCornerShape(13.dp)).border(1.dp,Gold.copy(alpha=.65f),RoundedCornerShape(13.dp)).padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
  Image(painterResource(portrait),contentDescription="$name player portrait",modifier=Modifier.fillMaxWidth().height(116.dp),contentScale=ContentScale.Fit)
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
   Image(painterResource(avatar),contentDescription=null,modifier=Modifier.size(25.dp).border(1.dp,Gold,CircleShape),contentScale=ContentScale.Crop)
   Text(name,color=Gold,fontSize=11.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=1.sp)
  }
 }
}
@Composable private fun BallButton(ball:Ball,modifier:Modifier,onClick:()->Unit){
 val id=when(ball){Ball.RED->R.drawable.red_ball;Ball.YELLOW->R.drawable.yellow_ball;Ball.GREEN->R.drawable.green_ball;Ball.BROWN->R.drawable.brown_ball;Ball.BLUE->R.drawable.blue_ball;Ball.PINK->R.drawable.pink_ball;Ball.BLACK->R.drawable.black_ball}
 Box(modifier.height(68.dp).clickable(onClick=onClick),contentAlignment=Alignment.Center){
  Image(painterResource(id),contentDescription="${ball.name.lowercase()} ball, ${ball.points} points",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
 }
}
@Composable private fun ArtworkAction(resId:Int,description:String,modifier:Modifier,onClick:()->Unit){
 Box(modifier.height(112.dp).clickable(onClick=onClick),contentAlignment=Alignment.Center){
  Image(painterResource(resId),contentDescription=description,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
 }
}
@Composable private fun ArtworkControl(resId:Int,description:String,modifier:Modifier,onClick:()->Unit){
 Box(modifier.height(58.dp).clickable(onClick=onClick),contentAlignment=Alignment.Center){
  Image(painterResource(resId),contentDescription=description,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
 }
}
@Composable private fun SmallAction(label:String,modifier:Modifier,onClick:()->Unit){
 Button(onClick=onClick,modifier=modifier.height(48.dp),shape=RoundedCornerShape(9.dp),colors=ButtonDefaults.buttonColors(containerColor=Panel,contentColor=Cream),contentPadding=PaddingValues(2.dp)){Text(label,fontSize=10.sp,fontWeight=FontWeight.Bold,color=Gold)}
}

@Composable private fun HistoryContent(matches:List<SavedMatch>,vm:MatchViewModel){
 Column(Modifier.fillMaxSize()){
  SectionHeading("MATCH HISTORY",R.drawable.match_history){vm.home()}
  if(matches.isEmpty())EmptyState("No completed matches yet.")
  else LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)){items(matches){m->
   val snap=m.state.snapshot
   CardRow("Shoaib  ${snap.shoaibFrames}  :  ${snap.naeemFrames}  Naeem",
    SimpleDateFormat("dd MMM yyyy  •  HH:mm",Locale.UK).format(Date(m.createdAt)),
    "Highest breaks  ${snap.shoaibHighestBreak} / ${snap.naeemHighestBreak}"){vm.openMatch(m)}
  }}
 }
}
@Composable private fun MatchDetails(match:SavedMatch,vm:MatchViewModel){
 Column(Modifier.fillMaxSize()){
  SectionHeading("MATCH DETAILS",R.drawable.match_details){vm.history()}
  val s=match.state.snapshot
  Text("SHOAIB  ${s.shoaibFrames}  :  ${s.naeemFrames}  NAEEM",color=Gold,fontSize=21.sp,fontWeight=FontWeight.Bold)
  Text(SimpleDateFormat("dd MMMM yyyy, HH:mm",Locale.UK).format(Date(match.createdAt)),color=Muted)
  Spacer(Modifier.height(12.dp))
  Text("FRAME RECORD",color=Cream,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
  LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(match.state.frames){f->
   CardRow("FRAME ${f.number}  ${if(f.completed) "COMPLETE" else "SESSION ENDED"}","Shoaib ${f.shoaibPoints}  •  Naeem ${f.naeemPoints}",
    "Winner: ${f.winner?.name?: "DRAW"}  |  Breaks ${f.shoaibHighestBreak} / ${f.naeemHighestBreak}"){vm.openFrame(match,f)}
  }}
 }
}
@Composable private fun FrameDetails(match:SavedMatch,vm:MatchViewModel){
 Column(Modifier.fillMaxSize()){
  SectionHeading("FRAME DETAILS",R.drawable.frame_details){vm.backToDetails()}
  val f=match.state.frames.firstOrNull()
  if(f==null)EmptyState("Frame record unavailable.")
  else{
   Text("FRAME ${f.number}",color=Gold,fontSize=15.sp,letterSpacing=2.sp)
   Spacer(Modifier.height(8.dp))
   Text("SHOAIB",color=Muted,fontWeight=FontWeight.Bold);Text(f.shoaibPoints.toString(),color=Cream,fontSize=42.sp,fontWeight=FontWeight.Black)
   HorizontalDivider(color=Gold.copy(alpha=.4f))
   Text("NAEEM",color=Muted,fontWeight=FontWeight.Bold);Text(f.naeemPoints.toString(),color=Cream,fontSize=42.sp,fontWeight=FontWeight.Black)
   Text("Highest breaks: Shoaib ${f.shoaibHighestBreak}  •  Naeem ${f.naeemHighestBreak}",color=Gold)
   Text("Frame winner: ${f.winner?.name?: "DRAW"}",color=Cream)
  }
 }
}
@Composable private fun StatisticsContent(matches:List<SavedMatch>,vm:MatchViewModel){
 Column(Modifier.fillMaxSize()){
  SectionHeading("PLAYER COMPARISON",R.drawable.match_statistics){vm.home()}
  val shFrames=matches.sumOf{it.state.snapshot.shoaibFrames}
  val naFrames=matches.sumOf{it.state.snapshot.naeemFrames}
  val shPoints=matches.sumOf{m->m.state.frames.sumOf{it.shoaibPoints}}
  val naPoints=matches.sumOf{m->m.state.frames.sumOf{it.naeemPoints}}
  val shBreak=matches.maxOfOrNull{it.state.frames.maxOfOrNull{f->f.shoaibHighestBreak}?:0}?:0
  val naBreak=matches.maxOfOrNull{it.state.frames.maxOfOrNull{f->f.naeemHighestBreak}?:0}?:0
  val shFouls=matches.sumOf{it.state.snapshot.shoaibFouls}
  val naFouls=matches.sumOf{it.state.snapshot.naeemFouls}
  val shWins=matches.count{it.state.snapshot.shoaibFrames>it.state.snapshot.naeemFrames}
  val naWins=matches.count{it.state.snapshot.naeemFrames>it.state.snapshot.shoaibFrames}
  listOf("MATCHES COMPLETED" to matches.size.toString(),"MATCH WINS" to "$shWins  :  $naWins","FRAMES WON" to "$shFrames  :  $naFrames","TOTAL FRAME POINTS" to "$shPoints  :  $naPoints","HIGHEST BREAK" to "$shBreak  :  $naBreak","FOULS" to "$shFouls  :  $naFouls").forEach{(label,value)->
   Row(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(10.dp)).padding(15.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(label,color=Muted,fontSize=11.sp);Text(value,color=Gold,fontWeight=FontWeight.Bold)}
   Spacer(Modifier.height(8.dp))
  }
  Text("SHOAIB                              NAEEM",color=Cream,fontSize=11.sp,fontWeight=FontWeight.Bold)
 }
}
@Composable private fun SectionHeading(title:String,artwork:Int,onBack:()->Unit){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
  Image(painterResource(artwork),contentDescription=null,modifier=Modifier.size(36.dp),contentScale=ContentScale.Fit)
  Text(title,color=Gold,fontWeight=FontWeight.Bold,letterSpacing=1.3.sp,fontSize=13.sp,modifier=Modifier.weight(1f))
  ArtworkControl(R.drawable.back,"Back",Modifier.width(78.dp),onBack)
 }
 Spacer(Modifier.height(10.dp))
}
@Composable private fun CardRow(title:String,sub:String,detail:String,onClick:()->Unit){
 Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(12.dp)).clickable(onClick=onClick).padding(14.dp)){
  Text(title,color=Gold,fontWeight=FontWeight.Bold);Text(sub,color=Cream,fontSize=12.sp);Text(detail,color=Muted,fontSize=10.sp)
 }
}
@Composable private fun EmptyState(text:String){Box(Modifier.fillMaxWidth().padding(30.dp),contentAlignment=Alignment.Center){Text(text,color=Muted,textAlign=TextAlign.Center)}}

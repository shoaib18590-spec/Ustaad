package com.ustaad.fresh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Shape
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

@Composable private fun Modifier.feltPanel(shape:Shape):Modifier = this.clip(shape).paint(painterResource(R.drawable.panel_felt),contentScale=ContentScale.FillBounds)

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
 val s=current?.state?.snapshot
 LaunchedEffect(s?.frameComplete,s?.frameNumber,current?.state?.frames?.size){
  if(s?.frameComplete==true && current?.state?.frames?.none{it.number==s.frameNumber}==true)vm.saveFrame()
 }
 LaunchedEffect(ui.foulPending){if(ui.foulPending)showFoulDecision=true}
 MaterialTheme(colorScheme=darkColorScheme(primary=Gold,secondary=Gold,background=Deep,surface=Panel,onPrimary=Deep,onBackground=Cream,onSurface=Cream)){
  Box(Modifier.fillMaxSize()){
  Image(painterResource(R.drawable.ustaad_background),contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
  Box(Modifier.fillMaxSize().background(Deep.copy(alpha=0.62f)))
  Column(Modifier.fillMaxSize().statusBarsPadding()){
  Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal=16.dp, vertical=10.dp)){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Text("USTAAD",fontSize=25.sp,fontWeight=FontWeight.Black,letterSpacing=4.sp,color=Gold)
    Spacer(Modifier.weight(1f))
    Text(if(s?.matchComplete==true)"SESSION SAVED" else if(ui.screen=="LIVE")"LIVE MATCH" else "SNOOKER CLUB",fontSize=10.sp,letterSpacing=1.5.sp,color=Muted)
   }
   Spacer(Modifier.height(14.dp))
   if(!ui.ready){
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=Gold)}
   } else when(ui.screen){
    "HOME"->HomeContent(current,vm)
    "LIVE"->if(current!=null)LiveContent(current,vm,{showFoul=true},{showEnd=true})
    "HISTORY"->HistoryContent(ui.history,vm)
    "DETAILS"->if(selected!=null)MatchDetails(selected,vm)
    "FRAME"->if(selected!=null)FrameDetails(selected,vm)
    "STATS"->StatisticsContent(ui.history,vm)
    else->HomeContent(current,vm)
   }
   ui.message?.let{msg->
    AlertDialog(onDismissRequest={vm.dismissMessage()},modifier=Modifier.feltPanel(RoundedCornerShape(24.dp)).border(1.5.dp,Gold,RoundedCornerShape(24.dp)),containerColor=Color.Transparent,tonalElevation=0.dp,title={Text("USTAAD",color=Gold)},text={Text(msg,color=Cream)},confirmButton={TextButton(onClick={vm.dismissMessage()}){Text("OK",color=Gold)}})
   }
  }
  BottomNavigationBar(ui.screen,vm)
  }
  if(showFoul)AlertDialog(onDismissRequest={showFoul=false},modifier=Modifier.feltPanel(RoundedCornerShape(24.dp)).border(1.5.dp,Gold,RoundedCornerShape(24.dp)),containerColor=Color.Transparent,tonalElevation=0.dp,title={Text("FOUL PENALTY",color=Gold,fontWeight=FontWeight.Bold)},text={
   Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
    Text("Select the penalty awarded to the opponent.",color=Cream)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf(4,5,6,7).forEach{v->
      val image=when(v){4->R.drawable.foul_4;5->R.drawable.foul_5;6->R.drawable.foul_6;else->R.drawable.foul_7}
      ArtworkControl(image,"Foul penalty $v",Modifier.weight(1f)){vm.foul(v);showFoul=false}
     }
    }
   }
  },confirmButton={ArtworkControl(R.drawable.cancel,"Cancel foul",Modifier.width(116.dp)){showFoul=false}})
  if(showFoulDecision)AlertDialog(onDismissRequest={},modifier=Modifier.feltPanel(RoundedCornerShape(24.dp)).border(1.5.dp,Gold,RoundedCornerShape(24.dp)),containerColor=Color.Transparent,tonalElevation=0.dp,title={Text("FOUL RECORDED",color=Gold)},text={Text("Choose who takes the next shot.",color=Cream)},confirmButton={ArtworkControl(R.drawable.retake,"Retake the shot",Modifier.width(128.dp)){vm.resolveFoul(FoulDecision.RETAKE);showFoulDecision=false}},dismissButton={ArtworkControl(R.drawable.next_player,"Next player",Modifier.width(128.dp)){vm.resolveFoul(FoulDecision.NEXT_PLAYER);showFoulDecision=false}})
  if(showEnd)AlertDialog(onDismissRequest={showEnd=false},modifier=Modifier.feltPanel(RoundedCornerShape(24.dp)).border(1.5.dp,Gold,RoundedCornerShape(24.dp)),containerColor=Color.Transparent,tonalElevation=0.dp,title={Text("END MATCH?",color=Gold)},text={Text("Save this session and its recorded frames?",color=Cream)},confirmButton={ArtworkControl(R.drawable.confirm,"Confirm finish session",Modifier.width(128.dp)){vm.finishMatch();showEnd=false;vm.home()}},dismissButton={ArtworkControl(R.drawable.cancel,"Cancel ending match",Modifier.width(128.dp)){showEnd=false}})
  if(s?.frameComplete==true && current?.state?.frames?.any{it.number==s.frameNumber}==true && !s.matchComplete){
   AlertDialog(onDismissRequest={},modifier=Modifier.feltPanel(RoundedCornerShape(24.dp)).border(1.5.dp,Gold,RoundedCornerShape(24.dp)),containerColor=Color.Transparent,tonalElevation=0.dp,title={Text("FRAME COMPLETE",color=Gold)},text={Text("Frame ${s.frameNumber} has been saved.",color=Cream)},confirmButton={ArtworkControl(R.drawable.next_frame,"Start next frame",Modifier.width(128.dp)){vm.nextFrame()}},dismissButton={ArtworkControl(R.drawable.finish_session,"Finish session",Modifier.width(128.dp)){vm.finishMatch();vm.home()}})
  }
 }
}
}

@Composable private fun HomeContent(current:SavedMatch?,vm:MatchViewModel){
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom=8.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){
  Spacer(Modifier.height(12.dp))
  Text("THE TABLE IS YOURS",color=Gold,fontSize=12.sp,letterSpacing=3.sp)
  Text("Shoaib  vs  Naeem",color=Cream,fontSize=29.sp,fontWeight=FontWeight.Bold)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
   PlayerPortraitCard("SHOAIB",R.drawable.shoaib_portrait,R.drawable.shoaib_avatar,Modifier.weight(1f))
   PlayerPortraitCard("NAEEM",R.drawable.naeem_portrait,R.drawable.naeem_avatar,Modifier.weight(1f))
  }
  Text("Two players. One table. Every point recorded.",color=Muted,fontSize=13.sp)
  Spacer(Modifier.height(8.dp))
  if(current==null){
   ArtworkAction(R.drawable.new_match,"Start a new match",Modifier.fillMaxWidth().height(156.dp)){vm.newMatch()}
  }else{
   Text("MATCH IN PROGRESS",color=Gold,fontSize=12.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
   ArtworkAction(R.drawable.resume_match,"Resume unfinished match",Modifier.fillMaxWidth().height(156.dp)){vm.resume()}
   Row(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(10.dp)).border(1.dp,Gold.copy(alpha=.5f),RoundedCornerShape(10.dp)).padding(12.dp),horizontalArrangement=Arrangement.Center){Text("FRAME ${current.state.snapshot.frameNumber}  •  Shoaib ${current.state.snapshot.shoaibPoints} : ${current.state.snapshot.naeemPoints} Naeem",color=Cream,fontSize=14.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)}
  }
 }
}

@Composable private fun BottomNavigationBar(screen:String,vm:MatchViewModel){
 Row(Modifier.fillMaxWidth().navigationBarsPadding().background(Color(0xF20A211B)).border(1.dp,Gold.copy(alpha=.5f)).padding(horizontal=5.dp,vertical=5.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
  val tabs=listOf(Triple("HOME",R.drawable.home,"HOME"),Triple("LIVE",R.drawable.live,"LIVE"),Triple("HISTORY",R.drawable.match_history,"HISTORY"),Triple("STATS",R.drawable.match_statistics,"STATS"))
  tabs.forEach{(label,art,route)->
   val selected=screen==route
   Column(Modifier.weight(1f).clickable{when(route){"HOME"->vm.home();"LIVE"->vm.live();"HISTORY"->vm.history();"STATS"->vm.stats()}}.then(if(selected)Modifier.feltPanel(RoundedCornerShape(9.dp)) else Modifier.background(Color.Transparent,RoundedCornerShape(9.dp))).padding(vertical=3.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(1.dp)){
    Image(painterResource(art),contentDescription="$label navigation",modifier=Modifier.height(50.dp).fillMaxWidth(),contentScale=ContentScale.FillBounds)
    Text(label,color=if(selected)Gold else Muted,fontSize=9.sp,fontWeight=FontWeight.Bold,letterSpacing=.6.sp)
   }
  }
 }
}

@Composable private fun HomeButton(title:String,sub:String,primary:Boolean,onClick:()->Unit){
 Button(onClick=onClick,modifier=Modifier.fillMaxWidth().height(84.dp),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=if(primary)Gold else Panel,contentColor=if(primary)Deep else Cream),contentPadding=PaddingValues(horizontal=20.dp)){
  Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.Center){Text(title,fontWeight=FontWeight.ExtraBold,letterSpacing=1.2.sp,color=if(primary)Deep else Gold);Text(sub,fontSize=11.sp,color=if(primary)Deep.copy(alpha=.75f)else Muted)}
 }
}

@Composable private fun LiveContent(match:SavedMatch,vm:MatchViewModel,onFoul:()->Unit,onEnd:()->Unit){
 val s=match.state.snapshot
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("FRAME ${s.frameNumber}",color=Gold,fontWeight=FontWeight.Bold,letterSpacing=2.sp);Text("AT THE TABLE: ${s.activePlayer.name}",color=Cream,fontSize=12.sp,fontWeight=FontWeight.Bold,modifier=Modifier.feltPanel(RoundedCornerShape(8.dp)).padding(horizontal=9.dp,vertical=6.dp))}
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
   ScorePanel("SHOAIB",s.shoaibPoints,s.activePlayer==Player.SHOAIB,R.drawable.shoaib_avatar,Modifier.weight(1f))
   ScorePanel("NAEEM",s.naeemPoints,s.activePlayer==Player.NAEEM,R.drawable.naeem_avatar,Modifier.weight(1f))
  }
  Row(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(12.dp)).border(1.dp,Gold.copy(alpha=.55f),RoundedCornerShape(12.dp)).padding(14.dp),horizontalArrangement=Arrangement.SpaceBetween){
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
 Row(modifier.feltPanel(RoundedCornerShape(14.dp)).border(if(active)2.dp else 1.dp,if(active)Gold else Color(0xFF2C6858),RoundedCornerShape(14.dp)).padding(9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
  Image(painterResource(avatar),contentDescription="$name player avatar",modifier=Modifier.size(56.dp).border(1.dp,Gold,CircleShape),contentScale=ContentScale.Crop)
  Column(Modifier.weight(1f)){
   Text(if(active)"● $name" else name,color=if(active)Gold else Muted,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=.6.sp)
   Text(score.toString(),color=Cream,fontSize=34.sp,fontWeight=FontWeight.Black)
  }
 }
}
@Composable private fun PlayerPortraitCard(name:String,portrait:Int,avatar:Int,modifier:Modifier){
 Column(modifier.feltPanel(RoundedCornerShape(13.dp)).border(1.dp,Gold.copy(alpha=.65f),RoundedCornerShape(13.dp)).padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
  Image(painterResource(portrait),contentDescription="$name player portrait",modifier=Modifier.fillMaxWidth().height(176.dp),contentScale=ContentScale.Crop)
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
   Image(painterResource(avatar),contentDescription=null,modifier=Modifier.size(25.dp).border(1.dp,Gold,CircleShape),contentScale=ContentScale.Crop)
   Text(name,color=Gold,fontSize=11.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=1.sp)
  }
 }
}
@Composable private fun BallButton(ball:Ball,modifier:Modifier,onClick:()->Unit){
 val id=when(ball){Ball.RED->R.drawable.red_ball;Ball.YELLOW->R.drawable.yellow_ball;Ball.GREEN->R.drawable.green_ball;Ball.BROWN->R.drawable.brown_ball;Ball.BLUE->R.drawable.blue_ball;Ball.PINK->R.drawable.pink_ball;Ball.BLACK->R.drawable.black_ball}
 Box(modifier.height(80.dp).clickable(onClick=onClick),contentAlignment=Alignment.Center){
  Image(painterResource(id),contentDescription="${ball.name.lowercase()} ball, ${ball.points} points",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
 }
}
@Composable private fun ArtworkAction(resId:Int,description:String,modifier:Modifier,onClick:()->Unit){
 Box(modifier.height(124.dp).clickable(onClick=onClick),contentAlignment=Alignment.Center){
  Image(painterResource(resId),contentDescription=description,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
 }
}
@Composable private fun ArtworkControl(resId:Int,description:String,modifier:Modifier,onClick:()->Unit){
 Box(modifier.height(70.dp).clickable(onClick=onClick),contentAlignment=Alignment.Center){
  Image(painterResource(resId),contentDescription=description,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
 }
}
@Composable private fun SmallAction(label:String,modifier:Modifier,onClick:()->Unit){
 Button(onClick=onClick,modifier=modifier.height(56.dp),shape=RoundedCornerShape(9.dp),colors=ButtonDefaults.buttonColors(containerColor=Panel,contentColor=Cream),contentPadding=PaddingValues(2.dp)){Text(label,fontSize=10.sp,fontWeight=FontWeight.Bold,color=Gold)}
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
  Column(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(12.dp)).border(1.dp,Gold.copy(alpha=.55f),RoundedCornerShape(12.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
   Text("SHOAIB  ${s.shoaibFrames}  :  ${s.naeemFrames}  NAEEM",color=Gold,fontSize=21.sp,fontWeight=FontWeight.Bold)
   Text(SimpleDateFormat("dd MMMM yyyy, HH:mm",Locale.UK).format(Date(match.createdAt)),color=Muted)
  }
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
   Column(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(12.dp)).border(1.dp,Gold.copy(alpha=.55f),RoundedCornerShape(12.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    Text("FRAME ${f.number}",color=Gold,fontSize=15.sp,letterSpacing=2.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text("SHOAIB",color=Muted,fontWeight=FontWeight.Bold);Text(f.shoaibPoints.toString(),color=Cream,fontSize=42.sp,fontWeight=FontWeight.Black)};Column(horizontalAlignment=Alignment.End){Text("NAEEM",color=Muted,fontWeight=FontWeight.Bold);Text(f.naeemPoints.toString(),color=Cream,fontSize=42.sp,fontWeight=FontWeight.Black)}}
    HorizontalDivider(color=Gold.copy(alpha=.4f))
    Text("Highest breaks: Shoaib ${f.shoaibHighestBreak}  •  Naeem ${f.naeemHighestBreak}",color=Gold)
    Text("Frame winner: ${f.winner?.name?: "DRAW"}",color=Cream)
   }
  }
 }
}
@Composable private fun StatisticsContent(matches:List<SavedMatch>,vm:MatchViewModel){
 var period by remember { mutableStateOf("WEEKLY") }
 val now=remember { java.util.Calendar.getInstance() }
 val start=remember(period) {
  (now.clone() as java.util.Calendar).apply {
   when(period){
    "WEEKLY"->{set(java.util.Calendar.DAY_OF_WEEK,java.util.Calendar.MONDAY);set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)}
    "MONTHLY"->{set(java.util.Calendar.DAY_OF_MONTH,1);set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)}
    else->{set(java.util.Calendar.DAY_OF_YEAR,1);set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)}
   }
  }
 }
 val end=remember(period,start.timeInMillis) {
  (start.clone() as java.util.Calendar).apply {
   when(period){"WEEKLY"->add(java.util.Calendar.DAY_OF_YEAR,7);"MONTHLY"->add(java.util.Calendar.MONTH,1);else->add(java.util.Calendar.YEAR,1)}
  }
 }
 val periodMatches=matches.filter{it.state.snapshot.matchComplete && it.createdAt>=start.timeInMillis && it.createdAt<end.timeInMillis}
 val shWins=periodMatches.count{it.state.snapshot.shoaibFrames>it.state.snapshot.naeemFrames}
 val naWins=periodMatches.count{it.state.snapshot.naeemFrames>it.state.snapshot.shoaibFrames}
 val decided=shWins+naWins
 val shPct=if(decided==0)0 else (shWins*100/decided)
 val naPct=if(decided==0)0 else 100-shPct
 val shFrames=periodMatches.sumOf{it.state.snapshot.shoaibFrames}
 val naFrames=periodMatches.sumOf{it.state.snapshot.naeemFrames}
 val shPoints=periodMatches.sumOf{m->m.state.frames.sumOf{it.shoaibPoints}}
 val naPoints=periodMatches.sumOf{m->m.state.frames.sumOf{it.naeemPoints}}
 val shBreak=periodMatches.maxOfOrNull{m->m.state.frames.maxOfOrNull{it.shoaibHighestBreak}?:0}?:0
 val naBreak=periodMatches.maxOfOrNull{m->m.state.frames.maxOfOrNull{it.naeemHighestBreak}?:0}?:0
 val winner=when{shWins>naWins->"SHOAIB";naWins>shWins->"NAEEM";else->if(decided==0)"NO WINNER YET" else "LEVEL"}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  SectionHeading("STATISTICS & WINNERS",R.drawable.match_statistics){vm.home()}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   SmallAction("LOAD 2026 DEMO DATA",Modifier.weight(1f)){vm.loadDemoData()}
   SmallAction("CLEAR DEMO DATA",Modifier.weight(1f)){vm.clearDemoData()}
  }
  Text("Sample records are labelled internally as demo data and can be cleared without deleting real matches.",color=Muted,fontSize=10.sp)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   listOf("WEEKLY" to R.drawable.weekly,"MONTHLY" to R.drawable.monthly,"YEARLY" to R.drawable.yearly).forEach{(label,image)->
    Box(Modifier.weight(1f).height(66.dp).border(if(period==label)2.dp else 1.dp,if(period==label)Gold else Gold.copy(alpha=.45f),RoundedCornerShape(10.dp)).clickable{period=label}.padding(3.dp),contentAlignment=Alignment.Center){
     Image(painterResource(image),contentDescription="$label statistics",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
    }
   }
  }
  Text("$period WINNER",color=Gold,fontWeight=FontWeight.ExtraBold,letterSpacing=1.5.sp,fontSize=15.sp)
  Row(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(12.dp)).border(1.dp,Gold.copy(alpha=.55f),RoundedCornerShape(12.dp)).padding(13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
   Column {Text(winner,color=Gold,fontSize=20.sp,fontWeight=FontWeight.Black);Text("$decided decided matches",color=Muted,fontSize=11.sp)}
   Text("🏆",fontSize=30.sp)
  }
  InteractivePeriodGraph(period,periodMatches)
  Text("WIN PERCENTAGE",color=Cream,fontWeight=FontWeight.Bold,fontSize=12.sp)
  Row(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(12.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
   Column(horizontalAlignment=Alignment.CenterHorizontally){Text("$shPct%",color=Gold,fontSize=22.sp,fontWeight=FontWeight.Black);Text("SHOAIB",color=Cream,fontSize=10.sp)}
   Box(Modifier.size(116.dp),contentAlignment=Alignment.Center){
    Canvas(Modifier.fillMaxSize()){
     val sw=16.dp.toPx()
     drawArc(color=Color(0xFF60766B),startAngle=-90f,sweepAngle=360f,useCenter=false,style=androidx.compose.ui.graphics.drawscope.Stroke(sw))
     if(decided>0)drawArc(color=Gold,startAngle=-90f,sweepAngle=360f*shPct/100f,useCenter=false,style=androidx.compose.ui.graphics.drawscope.Stroke(sw,cap=androidx.compose.ui.graphics.StrokeCap.Round))
    }
    Text(if(decided==0)"--" else "$shPct : $naPct",color=Cream,fontSize=15.sp,fontWeight=FontWeight.ExtraBold)
   }
   Column(horizontalAlignment=Alignment.CenterHorizontally){Text("$naPct%",color=Color(0xFFB7C6BD),fontSize=22.sp,fontWeight=FontWeight.Black);Text("NAEEM",color=Cream,fontSize=10.sp)}
  }
  Text("PERIOD TOTALS",color=Cream,fontWeight=FontWeight.Bold,fontSize=12.sp)
  listOf("Completed matches" to periodMatches.size.toString(),"Frames won" to "$shFrames : $naFrames","Total frame points" to "$shPoints : $naPoints","Highest break" to "$shBreak : $naBreak").forEach{(label,value)->
   Row(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(9.dp)).padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(label,color=Muted,fontSize=11.sp);Text(value,color=Gold,fontWeight=FontWeight.Bold)}
  }
  if(periodMatches.isEmpty())Text("No completed matches recorded for this period yet.",color=Muted,fontSize=11.sp)
 }
}

private data class PeriodBucket(val label:String,val start:Long,val end:Long)
private data class BucketWins(val bucket:PeriodBucket,val shoaib:Int,val naeem:Int)

private fun statsBuckets(period:String):List<PeriodBucket>{
 val cal=java.util.Calendar.getInstance()
 val year=cal.get(java.util.Calendar.YEAR)
 val month=cal.get(java.util.Calendar.MONTH)
 fun millis(c:java.util.Calendar)=c.timeInMillis
 return when(period){
  "WEEKLY"->{
   val monday=(cal.clone() as java.util.Calendar).apply{
    set(java.util.Calendar.DAY_OF_WEEK,java.util.Calendar.MONDAY)
    set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)
   }
   (0..6).map{i->val a=(monday.clone() as java.util.Calendar).apply{add(java.util.Calendar.DAY_OF_YEAR,i)}
    val b=(a.clone() as java.util.Calendar).apply{add(java.util.Calendar.DAY_OF_YEAR,1)}
    PeriodBucket(SimpleDateFormat("EEE",Locale.UK).format(a.time),millis(a),millis(b))}
  }
  "MONTHLY"->{
   val first=java.util.Calendar.getInstance().apply{set(year,month,1,0,0,0);set(java.util.Calendar.MILLISECOND,0)}
   val last=(first.clone() as java.util.Calendar).apply{add(java.util.Calendar.MONTH,1)}
   val buckets=mutableListOf<PeriodBucket>()
   var cursor=(first.clone() as java.util.Calendar)
   var index=1
   while(cursor.before(last)){
    val next=(cursor.clone() as java.util.Calendar).apply{
     val day=get(java.util.Calendar.DAY_OF_WEEK)
     val daysToMonday=(java.util.Calendar.MONDAY-day+7)%7
     add(java.util.Calendar.DAY_OF_YEAR,if(daysToMonday==0)7 else daysToMonday)
    }
    val stop=if(next.before(last))next else last
    buckets+=PeriodBucket("WEEK $index",millis(cursor),millis(stop))
    cursor=(stop.clone() as java.util.Calendar);index++
   }
   buckets
  }
  else->(0..11).map{i->
   val a=java.util.Calendar.getInstance().apply{set(year,i,1,0,0,0);set(java.util.Calendar.MILLISECOND,0)}
   val b=(a.clone() as java.util.Calendar).apply{add(java.util.Calendar.MONTH,1)}
   PeriodBucket(SimpleDateFormat("MMM",Locale.UK).format(a.time),millis(a),millis(b))
  }
 }
}

@Composable private fun InteractivePeriodGraph(period:String,matches:List<SavedMatch>){
 val buckets=remember(period){statsBuckets(period)}
 val values=remember(period,matches){buckets.map{bucket->
  val inBucket=matches.filter{it.createdAt>=bucket.start && it.createdAt<bucket.end}
  BucketWins(bucket,inBucket.count{it.state.snapshot.shoaibFrames>it.state.snapshot.naeemFrames},
   inBucket.count{it.state.snapshot.naeemFrames>it.state.snapshot.shoaibFrames})
 }}
 var selected by remember(period){mutableIntStateOf(values.indexOfLast{it.shoaib+it.naeem>0}.coerceAtLeast(0))}
 val safeIndex=selected.coerceIn(0,values.lastIndex)
 val chosen=values[safeIndex]
 val maxWins=values.maxOfOrNull{maxOf(it.shoaib,it.naeem)}?.coerceAtLeast(1)?:1
 Text(when(period){"MONTHLY"->"WEEKLY MATCH WINS";"YEARLY"->"MONTHLY MATCH WINS";else->"DAILY MATCH WINS"},color=Cream,fontWeight=FontWeight.Bold,fontSize=12.sp)
 Text(when(period){"MONTHLY"->"Select a week in this month";"YEARLY"->"Select a month in this year";else->"Select a day this week"},color=Muted,fontSize=10.sp)
 Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).feltPanel(RoundedCornerShape(10.dp)).padding(horizontal=8.dp,vertical=12.dp),
  horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.Bottom){
  values.forEachIndexed{index,item->
   val active=index==safeIndex
   Column(Modifier.width(if(period=="MONTHLY")76.dp else 58.dp).background(if(active)Panel else Color.Transparent,RoundedCornerShape(8.dp))
    .border(if(active)1.5.dp else 0.dp,if(active)Gold else Color.Transparent,RoundedCornerShape(8.dp))
    .clickable{selected=index}.padding(horizontal=4.dp,vertical=5.dp),
    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom){
    Text("${item.shoaib}:${item.naeem}",color=Cream,fontSize=10.sp,fontWeight=FontWeight.Bold)
    Row(Modifier.height(88.dp),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.Bottom){
     Box(Modifier.width(17.dp).height((72f*item.shoaib/maxWins).dp.coerceAtLeast(3.dp)).background(Gold,RoundedCornerShape(topStart=4.dp,topEnd=4.dp)))
     Box(Modifier.width(17.dp).height((72f*item.naeem/maxWins).dp.coerceAtLeast(3.dp)).background(Color(0xFF8D9C91),RoundedCornerShape(topStart=4.dp,topEnd=4.dp)))
    }
    Text(item.bucket.label,color=if(active)Gold else Muted,fontSize=9.sp,fontWeight=FontWeight.Bold,maxLines=1)
   }
  }
 }
 Row(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(9.dp)).border(1.dp,Gold.copy(alpha=.45f),RoundedCornerShape(9.dp)).padding(11.dp),
  horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
  Column {Text(chosen.bucket.label,color=Gold,fontWeight=FontWeight.Bold);Text("Selected period",color=Muted,fontSize=10.sp)}
  Column(horizontalAlignment=Alignment.End){Text("SHO ${chosen.shoaib}   NAE ${chosen.naeem}",color=Cream,fontWeight=FontWeight.Bold,fontSize=12.sp)
   Text("${chosen.shoaib+chosen.naeem} decided wins",color=Muted,fontSize=10.sp)}
 }
}
@Composable private fun SectionHeading(title:String,artwork:Int,onBack:()->Unit){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
  Image(painterResource(artwork),contentDescription=null,modifier=Modifier.size(36.dp),contentScale=ContentScale.Fit)
  Text(title,color=Gold,fontWeight=FontWeight.Bold,letterSpacing=1.3.sp,fontSize=13.sp,modifier=Modifier.weight(1f))
  ArtworkControl(R.drawable.back,"Back",Modifier.width(94.dp),onBack)
 }
 Spacer(Modifier.height(10.dp))
}
@Composable private fun CardRow(title:String,sub:String,detail:String,onClick:()->Unit){
 Column(Modifier.fillMaxWidth().feltPanel(RoundedCornerShape(12.dp)).clickable(onClick=onClick).padding(14.dp)){
  Text(title,color=Gold,fontWeight=FontWeight.Bold);Text(sub,color=Cream,fontSize=12.sp);Text(detail,color=Muted,fontSize=10.sp)
 }
}
@Composable private fun EmptyState(text:String){Box(Modifier.fillMaxWidth().padding(30.dp),contentAlignment=Alignment.Center){Text(text,color=Muted,textAlign=TextAlign.Center)}}

package com.ustaad.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ustaad.app.domain.*

private val StatsGold = Color(0xFFDDBB70)
private val StatsMuted = Color(0xFFB7C5BA)
private val StatsDeep = Color(0xFF031A13)

@Composable
fun ProductionStatisticsScreen(archive: MatchArchive, onBack: () -> Unit) {
    var player by remember { mutableStateOf(PlayerId.ONE) }
    var period by remember { mutableStateOf(0) }
    var selectedBall by remember { mutableStateOf(SnookerBall.RED) }
    val latestMatchId = archive.frames.maxByOrNull { it.completedAtMillis }?.matchId
    val frames = if (period == 0 && latestMatchId != null) archive.frames.filter { it.matchId == latestMatchId } else archive.frames
    val wins = frames.count { it.winner == player }
    val points = frames.sumOf { if (player == PlayerId.ONE) it.shoaibScore else it.naeemScore }
    val highestBreak = frames.maxOfOrNull { if (player == PlayerId.ONE) it.shoaibHighestBreak else it.naeemHighestBreak } ?: 0
    val pots = SnookerBall.values().associateWith { ball ->
        frames.flatMap { it.scoringEvents }.filter { it.player == player && it.type == RulesEventType.POT }
            .sumOf { event ->
                if (ball == SnookerBall.RED && SnookerBall.RED in event.balls) event.redCount.coerceAtLeast(1)
                else event.balls.count { it == ball }
            }
    }
    val maxPots = pots.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("STATISTICS", color = StatsGold, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
            TextButton(onClick = onBack) { Text("BACK", color = StatsGold) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("LATEST MATCH", "CAREER").forEachIndexed { index, label ->
                Button(
                    onClick = { period = index },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp), elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp), colors = ButtonDefaults.buttonColors(containerColor = if (period == index) StatsGold else StatsDeep, contentColor = if (period == index) StatsDeep else StatsGold)
                ) { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Black) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(PlayerId.ONE to "SHOAIB" to R.drawable.shoaib_player_portrait, PlayerId.TWO to "NAEEM" to R.drawable.naeem_player_portrait).forEach { entry ->
                val id = entry.first.first
                val label = entry.first.second
                val image = entry.second
                Surface(onClick = { player = id }, modifier = Modifier.weight(1f).shadow(if (player == id) 7.dp else 2.dp, RoundedCornerShape(14.dp)).border(if (player == id) 1.8.dp else 1.dp, if (player == id) StatsGold else StatsMuted.copy(alpha = .3f), RoundedCornerShape(14.dp)), color = StatsDeep, shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Image(painterResource(image), contentDescription = label, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, StatsGold.copy(alpha = .8f), RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                        Text(label, color = if (player == id) StatsGold else StatsMuted, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatsMetric("FRAMES", frames.size.toString(), Modifier.weight(1f))
            StatsMetric("WON", wins.toString(), Modifier.weight(1f))
            StatsMetric("POINTS", points.toString(), Modifier.weight(1f))
            StatsMetric("HIGH BREAK", highestBreak.toString(), Modifier.weight(1f))
        }
        Column(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).paint(painterResource(R.drawable.content_panel_background), contentScale = ContentScale.Crop).background(Color(0xCC031A13)).border(1.2.dp, StatsGold.copy(alpha = .72f), RoundedCornerShape(16.dp)).padding(14.dp)) {
            Text("POTS BY COLOUR", color = StatsGold, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
            Text("${selectedBall.name}  •  ${pots[selectedBall] ?: 0} pots", color = StatsMuted, fontSize = 10.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(132.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                SnookerBall.values().forEach { ball ->
                    val count = pots[ball] ?: 0
                    val barHeight = (count.toFloat() / maxPots * 94f).coerceAtLeast(if (count > 0) 5f else 2f)
                    Column(Modifier.weight(1f).fillMaxHeight().clickable { selectedBall = ball }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text(count.toString(), color = if (selectedBall == ball) StatsGold else StatsMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Box(Modifier.width(18.dp).height(barHeight.dp).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(ball.statsColour()))
                        Text(ball.name.take(1), color = if (selectedBall == ball) StatsGold else StatsMuted, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        Text("Figures are calculated from saved frame and scoring events. Legacy frames without ball-by-ball records are excluded from pot counts.", color = StatsMuted, fontSize = 10.sp)
        if (frames.isEmpty()) Text("No completed frames recorded yet.", color = StatsMuted, modifier = Modifier.padding(8.dp))
    }
}

@Composable
private fun StatsMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.shadow(5.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).paint(painterResource(R.drawable.content_panel_background), contentScale = ContentScale.Crop).background(Color(0xCC031A13)).border(1.dp, StatsGold.copy(alpha = .55f), RoundedCornerShape(12.dp)).padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = StatsGold, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = .2.sp)
        Text(label, color = StatsMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .35.sp, maxLines = 1)
    }
}

private fun SnookerBall.statsColour(): Color = when (this) {
    SnookerBall.RED -> Color(0xFFE12624)
    SnookerBall.YELLOW -> Color(0xFFFFD52F)
    SnookerBall.GREEN -> Color(0xFF20B94E)
    SnookerBall.BROWN -> Color(0xFF8A4C25)
    SnookerBall.BLUE -> Color(0xFF1477E8)
    SnookerBall.PINK -> Color(0xFFED6B9A)
    SnookerBall.BLACK -> Color(0xFF171B1A)
}

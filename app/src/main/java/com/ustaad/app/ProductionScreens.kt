package com.ustaad.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ustaad.app.domain.*

private val ProductionGold = Color(0xFFD6B45E)
private val ProductionCream = Color(0xFFFFF5DD)
private val ProductionMuted = Color(0xFFA9B7AD)
private val ProductionGreen = Color(0xFF073B29)
private val ProductionDeep = Color(0xFF041C14)

/** Visual-first Match Centre. All destinations are explicit callbacks owned by the app shell. */
@Composable
fun ProductionDashboardScreen(
    archive: MatchArchive,
    hasActiveMatch: Boolean,
    onNewMatch: () -> Unit,
    onResumeMatch: () -> Unit,
    onStatistics: () -> Unit,
    onHeadToHead: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("USTAAD", color = ProductionGold, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                Text("MATCH CENTRE", color = ProductionMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            IconButton(onClick = onSettings) {
                Icon(painterResource(R.drawable.settings_button), contentDescription = "Settings", tint = Color.Unspecified)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            DashboardPlayer(R.drawable.shoaib_player_portrait, "SHOAIB", Modifier.weight(1f))
            Text("VS", color = ProductionGold, fontSize = 20.sp, fontWeight = FontWeight.Black)
            DashboardPlayer(R.drawable.naeem_player_portrait, "NAEEM", Modifier.weight(1f))
        }
        if (hasActiveMatch) {
            ProductionTile("RESUME MATCH", "Continue your saved frame", R.drawable.resume_match_button, onResumeMatch, Modifier.fillMaxWidth())
        }
        ProductionTile("NEW MATCH", "Open-ended match • choose who breaks", R.drawable.new_match_button, onNewMatch, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            ProductionTile("STATISTICS", "Match & career figures", R.drawable.statistics_button, onStatistics, Modifier.weight(1f))
            ProductionTile("HEAD TO HEAD", "Shoaib vs Naeem", R.drawable.records_button, onHeadToHead, Modifier.weight(1f))
        }
        ProductionTile("MATCH HISTORY", "${archive.totalFrames} completed frames recorded", R.drawable.all_matches, onHistory, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DashboardMetric("FRAMES", archive.totalFrames.toString())
            DashboardMetric("SHOAIB WINS", archive.shoaibWins.toString())
            DashboardMetric("NAEEM WINS", archive.naeemWins.toString())
            DashboardMetric("HIGH BREAK", archive.highestBreak.toString())
        }
    }
}

@Composable
private fun DashboardPlayer(image: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(image), contentDescription = label, Modifier.fillMaxWidth().height(118.dp).clip(RoundedCornerShape(15.dp)), contentScale = ContentScale.Fit)
        Text(label, color = ProductionCream, fontWeight = FontWeight.Black, fontSize = 12.sp)
    }
}

@Composable
private fun DashboardMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = ProductionGold, fontSize = 19.sp, fontWeight = FontWeight.Black)
        Text(label, color = ProductionMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProductionTile(
    title: String,
    subtitle: String,
    image: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 76.dp).paint(painterResource(R.drawable.content_panel_background), contentScale = ContentScale.Crop).border(1.5.dp, ProductionGold.copy(alpha = .8f), RoundedCornerShape(15.dp)),
        shape = RoundedCornerShape(15.dp),
        color = Color.Transparent
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(image), contentDescription = null, Modifier.size(48.dp), contentScale = ContentScale.Fit)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = ProductionGold, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text(subtitle, color = ProductionMuted, fontSize = 9.sp)
            }
            Text("›", color = ProductionGold, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Match setup intentionally contains only the two fixed players and breaker selection. */
@Composable
fun ProductionNewMatchScreen(
    firstBreaker: PlayerId,
    onBreakerChanged: (PlayerId) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("NEW MATCH", color = ProductionGold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DashboardPlayer(R.drawable.shoaib_player_portrait, "SHOAIB", Modifier.weight(1f))
            Text("VS", color = ProductionGold, fontSize = 22.sp, fontWeight = FontWeight.Black)
            DashboardPlayer(R.drawable.naeem_player_portrait, "NAEEM", Modifier.weight(1f))
        }
        Text("WHO BREAKS FIRST?", color = ProductionMuted, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(PlayerId.ONE to "SHOAIB", PlayerId.TWO to "NAEEM").forEach { (id, name) ->
                Button(
                    onClick = { onBreakerChanged(id) },
                    modifier = Modifier.weight(1f).height(58.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (firstBreaker == id) ProductionGold else ProductionDeep,
                        contentColor = if (firstBreaker == id) ProductionDeep else ProductionCream
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(name, fontWeight = FontWeight.Black) }
            }
        }
        Text("OPEN-ENDED MATCH  •  NO FRAME LIMIT", color = ProductionGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Button(onClick = onStart, Modifier.fillMaxWidth().height(62.dp), colors = ButtonDefaults.buttonColors(containerColor = ProductionGold, contentColor = ProductionDeep), shape = RoundedCornerShape(15.dp)) {
            Text("START MATCH", fontWeight = FontWeight.Black, fontSize = 16.sp)
        }
        TextButton(onClick = onCancel) { Text("CANCEL", color = ProductionMuted, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun ProductionFrameCompleteScreen(session: MatchSession, onNextFrame: () -> Unit, onSummary: () -> Unit, onEndMatch: () -> Unit) {
    val state = session.state
    val winner = state.frameWinner ?: state.activePlayer
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Text("FRAME COMPLETE", color = ProductionGold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Text("♛", color = ProductionGold, fontSize = 66.sp)
        Text(if (winner == PlayerId.ONE) "SHOAIB WINS" else "NAEEM WINS", color = ProductionCream, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text("FRAME ${state.frameNumber}", color = ProductionMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text(state.player(PlayerId.ONE).score.toString(), color = ProductionGold, fontSize = 38.sp, fontWeight = FontWeight.Black)
            Text(":", color = ProductionMuted, fontSize = 34.sp)
            Text(state.player(PlayerId.TWO).score.toString(), color = ProductionGold, fontSize = 38.sp, fontWeight = FontWeight.Black)
        }
        if (!state.matchFinished) {
            Button(onClick = onNextFrame, Modifier.fillMaxWidth().height(58.dp), colors = ButtonDefaults.buttonColors(containerColor = ProductionGold, contentColor = ProductionDeep)) { Text("NEXT FRAME", fontWeight = FontWeight.Black) }
            OutlinedButton(onClick = onEndMatch, Modifier.fillMaxWidth().height(54.dp)) { Text("END MATCH", color = ProductionGold) }
        }
        OutlinedButton(onClick = onSummary, Modifier.fillMaxWidth().height(54.dp)) { Text(if (state.matchFinished) "FINAL MATCH SUMMARY" else "MATCH SUMMARY", color = ProductionGold) }
    }
}

@Composable
fun ProductionMatchSummaryScreen(session: MatchSession, archive: MatchArchive, onStatistics: () -> Unit, onDashboard: () -> Unit) {
    val state = session.state
    val winner = when {
        state.player(PlayerId.ONE).framesWon > state.player(PlayerId.TWO).framesWon -> if (state.matchFinished) "SHOAIB WINS" else "SHOAIB LEADS"
        state.player(PlayerId.TWO).framesWon > state.player(PlayerId.ONE).framesWon -> if (state.matchFinished) "NAEEM WINS" else "NAEEM LEADS"
        else -> if (state.matchFinished) "MATCH LEVEL" else "LEVEL MATCH"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("MATCH SUMMARY", color = ProductionGold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Text(winner, color = ProductionCream, fontSize = 19.sp, fontWeight = FontWeight.Black)
        Text("${state.player(PlayerId.ONE).framesWon}  -  ${state.player(PlayerId.TWO).framesWon}", color = ProductionGold, fontSize = 40.sp, fontWeight = FontWeight.Black)
        Text("${archive.frames.count { it.matchId == state.matchId }} completed frames", color = ProductionMuted, fontSize = 11.sp)
        ProductionTile("MATCH STATISTICS", "Breaks, pots and scoring trends", R.drawable.match_statistics, onStatistics, Modifier.fillMaxWidth())
        Button(onClick = onDashboard, Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = ProductionGold, contentColor = ProductionDeep)) { Text("BACK TO MATCH CENTRE", fontWeight = FontWeight.Black) }
    }
}

@Composable
fun ProductionSettingsScreen(
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onSoundChanged: (Boolean) -> Unit,
    onHapticsChanged: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SETTINGS", color = ProductionGold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Text("USTAAD  •  SHOAIB & NAEEM", color = ProductionMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        SettingsPreferenceRow("SOUND", "Scoring and interface sounds", soundEnabled, onSoundChanged)
        SettingsPreferenceRow("HAPTIC", "Vibration feedback for controls", hapticsEnabled, onHapticsChanged)
        Column(Modifier.fillMaxWidth().paint(painterResource(R.drawable.content_panel_background), contentScale = ContentScale.Crop).background(Color(0x66031D14)).border(1.dp, ProductionGold.copy(alpha = .55f), RoundedCornerShape(14.dp)).padding(13.dp)) {
            Text("VISUAL THEME", color = ProductionGold, fontWeight = FontWeight.Black)
            Text("Emerald club background • metallic gold • supplied USTAAD artwork", color = ProductionMuted, fontSize = 10.sp)
        }
        Text("ABOUT USTAAD", color = ProductionGold, fontWeight = FontWeight.Black)
        Text("A private two-player snooker scoring companion for Shoaib and Naeem.", color = ProductionMuted, fontSize = 10.sp)
        Button(onClick = onBack, Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = ProductionGold, contentColor = ProductionDeep)) { Text("BACK", fontWeight = FontWeight.Black) }
    }
}

@Composable
private fun SettingsPreferenceRow(label: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().paint(painterResource(R.drawable.content_panel_background), contentScale = ContentScale.Crop)
            .background(Color(0x66031D14)).border(1.dp, ProductionGold.copy(alpha = .55f), RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = ProductionGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text(description, color = ProductionMuted, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun ProductionBreakDetailsScreen(frame: FrameRecord, onBack: () -> Unit) {
    val events = frame.scoringEvents.sortedBy { it.sequence }
    val breaks = mutableListOf<Pair<PlayerId, MutableList<RulesEvent>>>()
    events.forEach { event ->
        if (event.type == RulesEventType.POT) {
            val current = breaks.lastOrNull()
            if (current == null || current.first != event.player) breaks.add(event.player to mutableListOf(event))
            else current.second.add(event)
        } else if (event.type == RulesEventType.END_VISIT || event.type == RulesEventType.FOUL || event.type == RulesEventType.MISS) {
            if (breaks.isNotEmpty()) breaks.add(event.player.other() to mutableListOf())
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("BREAK DETAILS", color = ProductionGold, fontSize = 21.sp, fontWeight = FontWeight.Black)
            TextButton(onClick = onBack) { Text("BACK", color = ProductionGold) }
        }
        Text("FRAME ${frame.frameNumber}  •  ${frame.shoaibScore} : ${frame.naeemScore}", color = ProductionCream, fontWeight = FontWeight.Bold)
        if (events.isEmpty()) {
            Text("This legacy frame has no ball-by-ball event sequence.", color = ProductionMuted)
        } else {
            events.forEach { event ->
                Row(
                    Modifier.fillMaxWidth().paint(painterResource(R.drawable.content_panel_background), contentScale = ContentScale.Crop)
                        .background(Color(0x66031D14)).border(1.dp, ProductionGold.copy(alpha = .45f), RoundedCornerShape(12.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${event.sequence}.  ${event.player.name}", color = ProductionGold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Text(
                            when (event.type) {
                                RulesEventType.POT -> event.balls.joinToString(" + ") { it.name } + if (event.redCount > 1) " × ${event.redCount}" else ""
                                RulesEventType.FOUL, RulesEventType.MISS -> "${event.foul ?: event.type.name} • ${event.penalty} penalty"
                                else -> event.decision ?: event.type.name
                            },
                            color = ProductionCream, fontSize = 11.sp
                        )
                    }
                    if (event.points > 0) Text("+${event.points}", color = ProductionGold, fontWeight = FontWeight.Black, fontSize = 17.sp)
                    else if (event.penalty > 0) Text("-${event.penalty}", color = Color(0xFFFF7474), fontWeight = FontWeight.Black, fontSize = 17.sp)
                }
            }
        }
    }
}

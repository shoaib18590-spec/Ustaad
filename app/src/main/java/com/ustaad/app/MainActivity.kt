package com.ustaad.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ustaad.app.domain.*

private val Baize = Color(0xFF082D20)
private val CardGreen = Color(0xFF12432F)
private val Gold = Color(0xFFE5BD68)
private val Cream = Color(0xFFFFF5DD)
private val Muted = Color(0xFFB8C8BE)
private enum class AppTab(val label: String) {
    SCOREBOARD("Scoreboard"), RIVALRY("The Rivalry"), HISTORY("History"), RECORDS("Records")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UstaadApp() }
    }
}

@Composable
fun UstaadApp() {
    var session by remember {
        mutableStateOf(MatchSession(MatchState(mapOf(
            PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
            PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
        ))))
    }
    var selectedTab by remember { mutableStateOf(AppTab.SCOREBOARD) }
    var pointsText by remember { mutableStateOf("") }
    var showEndFrame by remember { mutableStateOf(false) }
    val state = session.state

    MaterialTheme(colorScheme = darkColorScheme(
        background = Baize, surface = CardGreen, primary = Gold,
        onPrimary = Baize, onBackground = Cream, onSurface = Cream
    )) {
        Column(Modifier.fillMaxSize().background(Baize)) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.ustaad_logo_original), null,
                    Modifier.fillMaxWidth().height(92.dp))
                when (selectedTab) {
                    AppTab.SCOREBOARD -> ScoreboardScreen(
                        session, pointsText, { pointsText = it },
                        onAdd = { n -> session = MatchEngine.addManualPoints(session, n); pointsText = "" },
                        onFoul = { n -> session = MatchEngine.foul(session, n) },
                        onSwitch = { session = MatchEngine.switchTurn(session) },
                        onUndo = { session = MatchEngine.undo(session) },
                        onEnd = { showEndFrame = true },
                        onNewFrame = { session = MatchEngine.newFrame(session) }
                    )
                    AppTab.RIVALRY -> InfoScreen("THE RIVALRY", "Period statistics require completed, timestamped frame records.")
                    AppTab.HISTORY -> InfoScreen("MATCH HISTORY", "Completed frame scorecards are not yet implemented.")
                    AppTab.RECORDS -> InfoScreen("RECORDS", "Lifetime records are not yet implemented.")
                }
            }
            NavigationBar(containerColor = Color(0xFF041D15), contentColor = Cream) {
                AppTab.values().forEach { tab ->
                    NavigationBarItem(selected = selectedTab == tab, onClick = { selectedTab = tab },
                        icon = {}, label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = Gold, indicatorColor = CardGreen, unselectedTextColor = Muted
                        ))
                }
            }
        }
    }
    if (showEndFrame) {
        AlertDialog(onDismissRequest = { showEndFrame = false },
            title = { Text("Confirm frame winner") },
            text = { Text("The higher score wins. A tied frame must be resolved manually before ending.") },
            confirmButton = {
                TextButton(onClick = {
                    val a = state.player(PlayerId.ONE).score
                    val b = state.player(PlayerId.TWO).score
                    if (a != b) session = MatchEngine.finishFrame(session,
                        if (a > b) PlayerId.ONE else PlayerId.TWO)
                    showEndFrame = false
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { showEndFrame = false }) { Text("Cancel") } })
    }
}

@Composable
private fun ScoreboardScreen(
    session: MatchSession, pointsText: String, onPointsChange: (String) -> Unit,
    onAdd: (Int) -> Unit, onFoul: (Int) -> Unit, onSwitch: () -> Unit,
    onUndo: () -> Unit, onEnd: () -> Unit, onNewFrame: () -> Unit
) {
    val state = session.state
    val active = state.player(state.activePlayer)
    val waiting = state.player(state.activePlayer.other())
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("FRAME ${state.frameNumber}", color = Gold, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = CardGreen)) {
            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("AT THE TABLE", color = Gold, fontWeight = FontWeight.Bold)
                Text(active.name, color = Cream, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(active.score.toString(), color = Gold, fontSize = 48.sp, fontWeight = FontWeight.Black)
                Text("CURRENT BREAK  ${active.currentBreak}", color = Cream)
                Text("FRAMES WON  ${active.framesWon}", color = Muted)
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF0D3828))) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${waiting.name}  •  WAITING", color = Cream, fontWeight = FontWeight.Bold)
                    Text("Score ${waiting.score}  |  Frames ${waiting.framesWon}", color = Gold)
                }
            }
        }
        OutlinedTextField(value = pointsText, onValueChange = { onPointsChange(it.filter(Char::isDigit).take(4)) },
            modifier = Modifier.fillMaxWidth(), label = { Text("Points for ${active.name}") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        Button(onClick = { onAdd(pointsText.toIntOrNull() ?: 0) },
            enabled = !state.frameFinished && (pointsText.toIntOrNull() ?: 0) > 0,
            modifier = Modifier.fillMaxWidth()) { Text("ADD POINTS") }
        Text("FOUL • AWARD POINTS TO OPPONENT", color = Gold, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (4..7).forEach { n -> Button(onClick = { onFoul(n) }, enabled = !state.frameFinished,
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("+$n") } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSwitch, enabled = !state.frameFinished, modifier = Modifier.weight(1f)) { Text("SWITCH") }
            OutlinedButton(onClick = onUndo, enabled = session.undo.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("UNDO") }
        }
        if (state.frameFinished) Button(onClick = onNewFrame, modifier = Modifier.fillMaxWidth()) { Text("NEW FRAME") }
        else OutlinedButton(onClick = onEnd, modifier = Modifier.fillMaxWidth()) { Text("END FRAME") }
    }
}

@Composable
private fun InfoScreen(title: String, message: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(message, color = Cream)
    }
}

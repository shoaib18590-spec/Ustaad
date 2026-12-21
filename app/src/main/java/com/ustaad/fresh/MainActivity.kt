package com.ustaad.fresh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Baize = Color(0xFF073D32)
private val DeepBaize = Color(0xFF052A24)
private val Gold = Color(0xFFD7B15A)
private val Panel = Color(0xFF104B3F)
private val Cream = Color(0xFFF6F0E1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UstaadApp() }
    }
}

@Composable
private fun UstaadApp() {
    var screen by remember { mutableStateOf("Home") }
    var activePlayer by remember { mutableStateOf("Shoaib") }
    var shoaibScore by remember { mutableIntStateOf(0) }
    var naeemScore by remember { mutableIntStateOf(0) }
    var breakScore by remember { mutableIntStateOf(0) }
    var matchActive by remember { mutableStateOf(false) }
    var showFoul by remember { mutableStateOf(false) }
    var showEndMatch by remember { mutableStateOf(false) }
    var lastPoints by remember { mutableIntStateOf(0) }

    fun addPoints(points: Int) {
        if (activePlayer == "Shoaib") shoaibScore += points else naeemScore += points
        breakScore += points
        lastPoints = points
    }
    fun handOver() {
        activePlayer = if (activePlayer == "Shoaib") "Naeem" else "Shoaib"
        breakScore = 0
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Gold, secondary = Gold, background = DeepBaize,
        surface = Panel, onPrimary = DeepBaize, onBackground = Cream, onSurface = Cream
    )) {
        Box(Modifier.fillMaxSize().background(DeepBaize)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("USTAAD", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Spacer(Modifier.weight(1f))
                    Text(if (matchActive) "MATCH LIVE" else "SNOOKER", color = Cream, fontSize = 11.sp, letterSpacing = 2.sp)
                }
                Spacer(Modifier.height(18.dp))
                when (screen) {
                    "Home" -> HomeScreen(
                        matchActive = matchActive,
                        onNew = {
                            shoaibScore = 0; naeemScore = 0; breakScore = 0
                            activePlayer = "Shoaib"; lastPoints = 0
                            matchActive = true; screen = "Live Scoreboard"
                        },
                        onResume = { screen = "Live Scoreboard" },
                        onNavigate = { screen = it }
                    )
                    "Live Scoreboard" -> LiveScoreboard(
                        activePlayer, shoaibScore, naeemScore, breakScore,
                        onBall = { addPoints(it) },
                        onWhite = { handOver() },
                        onFoul = { showFoul = true },
                        onPass = { handOver() },
                        onMiss = { handOver() },
                        onUndo = {
                            if (lastPoints > 0) {
                                if (activePlayer == "Shoaib") shoaibScore = (shoaibScore - lastPoints).coerceAtLeast(0)
                                else naeemScore = (naeemScore - lastPoints).coerceAtLeast(0)
                                breakScore = (breakScore - lastPoints).coerceAtLeast(0)
                                lastPoints = 0
                            }
                        },
                        onHome = { screen = "Home" },
                        onEnd = { showEndMatch = true }
                    )
                    else -> SimpleSection(screen, onHome = { screen = "Home" })
                }
            }
            if (showFoul) {
                AlertDialog(
                    onDismissRequest = { showFoul = false },
                    containerColor = Panel,
                    title = { Text("FOUL", color = Gold, fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Select penalty points", color = Cream)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(4, 5, 6, 7).forEach { value ->
                                    Button(onClick = {
                                        if (activePlayer == "Shoaib") naeemScore += value else shoaibScore += value
                                        showFoul = false
                                        handOver()
                                    }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DeepBaize)) {
                                        Text(value.toString(), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showFoul = false }) { Text("CANCEL", color = Gold) } }
                )
            }
            if (showEndMatch) {
                AlertDialog(
                    onDismissRequest = { showEndMatch = false },
                    containerColor = Panel,
                    title = { Text("END MATCH?", color = Gold) },
                    text = { Text("Finish this session and return to the home screen?", color = Cream) },
                    confirmButton = {
                        TextButton(onClick = { matchActive = false; showEndMatch = false; screen = "Home" }) {
                            Text("FINISH SESSION", color = Gold)
                        }
                    },
                    dismissButton = { TextButton(onClick = { showEndMatch = false }) { Text("CANCEL", color = Cream) } }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    matchActive: Boolean,
    onNew: () -> Unit,
    onResume: () -> Unit,
    onNavigate: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MATCH CENTRE", color = Gold, fontSize = 13.sp, letterSpacing = 3.sp)
        Text("Shoaib  vs  Naeem", color = Cream, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        HomeAction("NEW MATCH", "Start a fresh match", onNew)
        if (matchActive) HomeAction("RESUME MATCH", "Continue your unfinished match", onResume)
        HomeAction("MATCH HISTORY", "Previous sessions", { onNavigate("Match History") })
        HomeAction("STATISTICS", "Player performance", { onNavigate("Statistics") })
        HomeAction("RECORDS", "Personal bests and milestones", { onNavigate("Records") })
        HomeAction("SETTINGS", "App preferences", { onNavigate("Settings") })
    }
}

@Composable
private fun HomeAction(title: String, subtitle: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(68.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Cream),
        contentPadding = PaddingValues(horizontal = 18.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(title, color = Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(subtitle, color = Cream.copy(alpha = 0.78f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun LiveScoreboard(
    activePlayer: String,
    shoaibScore: Int,
    naeemScore: Int,
    breakScore: Int,
    onBall: (Int) -> Unit,
    onWhite: () -> Unit,
    onFoul: () -> Unit,
    onPass: () -> Unit,
    onMiss: () -> Unit,
    onUndo: () -> Unit,
    onHome: () -> Unit,
    onEnd: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("LIVE SCOREBOARD", color = Gold, fontSize = 13.sp, letterSpacing = 3.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScoreCard("SHOAIB", shoaibScore, activePlayer == "Shoaib", Modifier.weight(1f))
            ScoreCard("NAEEM", naeemScore, activePlayer == "Naeem", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("AT THE TABLE: $activePlayer", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("BREAK  $breakScore", color = Cream, fontWeight = FontWeight.Bold)
        }
        val balls = listOf("RED" to 1, "YELLOW" to 2, "GREEN" to 3, "BROWN" to 4, "BLUE" to 5, "PINK" to 6, "BLACK" to 7)
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.heightIn(max = 190.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(balls.size) { index ->
                val (name, points) = balls[index]
                val color = when (points) {
                    1 -> Color(0xFFB51F2A); 2 -> Color(0xFFE7C94B); 3 -> Color(0xFF16834A)
                    4 -> Color(0xFF8A4B2C); 5 -> Color(0xFF2866B2); 6 -> Color(0xFFE58BB7)
                    else -> Color.Black
                }
                Button(
                    onClick = { onBall(points) },
                    modifier = Modifier.height(58.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
                    contentPadding = PaddingValues(2.dp)
                ) { Text("$name\n+$points", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("WHITE", "END VISIT", Modifier.weight(1f), onWhite)
            ActionButton("FOUL", "4–7 POINTS", Modifier.weight(1f), onFoul)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("PASS", "HAND OVER", Modifier.weight(1f), onPass)
            ActionButton("MISS", "HAND OVER", Modifier.weight(1f), onMiss)
            ActionButton("UNDO", "REVERSE", Modifier.weight(1f), onUndo)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton("HOME", "DASHBOARD", Modifier.weight(1f), onHome)
            ActionButton("END MATCH", "FINISH", Modifier.weight(1f), onEnd)
        }
    }
}

@Composable
private fun ScoreCard(name: String, score: Int, active: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.background(if (active) Color(0xFF1B5A49) else Panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(if (active) "● $name" else name, color = if (active) Gold else Cream, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text(score.toString(), color = Cream, fontSize = 38.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun ActionButton(title: String, detail: String, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Cream),
        contentPadding = PaddingValues(4.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text(detail, fontSize = 8.sp, color = Cream.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun SimpleSection(title: String, onHome: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title.uppercase(), color = Gold, fontSize = 16.sp, letterSpacing = 2.sp)
        Text("This section is being built as part of the fresh USTAAD project.", color = Cream)
        Button(onClick = onHome, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = DeepBaize)) {
            Text("HOME")
        }
    }
}

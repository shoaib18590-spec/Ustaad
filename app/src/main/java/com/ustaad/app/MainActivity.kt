package com.ustaad.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ustaad.app.data.LocalMatchStore
import com.ustaad.app.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
        setContent { UstaadApp(LocalMatchStore(applicationContext)) }
    }
}

@Composable
fun UstaadApp(store: LocalMatchStore) {
    var archive by remember { mutableStateOf(store.loadArchive()) }
    var selectedTab by remember { mutableStateOf(AppTab.SCOREBOARD) }
    var session by remember { mutableStateOf(store.loadSession()) }
    var pointsText by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(RivalryPeriod.DAILY) }
    var showEndFrame by remember { mutableStateOf(false) }
    var showFoulDecision by remember { mutableStateOf(false) }
    var showRespottedBlackDialog by remember { mutableStateOf(false) }
    var pendingFoul by remember { mutableIntStateOf(4) }
    val state = session.state

    fun update(
        next: MatchSession,
        recordFrameCompletion: Boolean = true,
        removeFrameRecordOnUndo: Boolean = false
    ) {
        val previous = session
        session = next
        store.saveSession(next)
        val updatedArchive = FrameArchiveManager.applyTransition(
            archive = archive,
            previous = previous.state,
            next = next.state,
            completedAtMillis = System.currentTimeMillis(),
            recordFrameCompletion = recordFrameCompletion,
            removeFrameRecordOnUndo = removeFrameRecordOnUndo
        )
        if (updatedArchive != archive) {
            archive = updatedArchive
            store.saveArchive(archive)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Baize, surface = CardGreen, primary = Gold,
        onPrimary = Baize, onBackground = Cream, onSurface = Cream
    )) {
        Column(Modifier.fillMaxSize().background(Baize).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Image(painterResource(R.drawable.ustaad_logo_original), null,
                    Modifier.fillMaxWidth().height(76.dp))
                when (selectedTab) {
                    AppTab.SCOREBOARD -> ScoreboardScreen(
                        session, pointsText, { pointsText = it },
                        onAdd = { n -> update(MatchEngine.addVisitPoints(session, n)); pointsText = "" },
                        onFoul = { n ->
                            if (session.state.respottedBlack) update(MatchEngine.foulOnRespottedBlack(session))
                            else { pendingFoul = n; showFoulDecision = true }
                        },
                        onPotBlack = { update(MatchEngine.potRespottedBlack(session)) },
                        onSwitch = { update(MatchEngine.switchTurn(session)) },
                        onUndo = {
                            update(
                                MatchEngine.undo(session),
                                recordFrameCompletion = false,
                                removeFrameRecordOnUndo = true
                            )
                        },
                        onEnd = { showEndFrame = true },
                        onNewFrame = { update(MatchEngine.newFrame(session)) }
                    )
                    AppTab.RIVALRY -> RivalryScreen(archive, period, { period = it })
                    AppTab.HISTORY -> HistoryScreen(archive)
                    AppTab.RECORDS -> RecordsScreen(archive)
                }
            }
            NavigationBar(containerColor = Color(0xFF041D15), contentColor = Cream) {
                AppTab.values().forEach { tab ->
                    NavigationBarItem(selected = selectedTab == tab, onClick = { selectedTab = tab },
                        icon = {}, label = { Text(tab.label, fontSize = 10.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = Gold, indicatorColor = CardGreen, unselectedTextColor = Muted
                        ))
                }
            }
        }
    }

    if (showEndFrame) {
        val tied = state.player(PlayerId.ONE).score == state.player(PlayerId.TWO).score
        AlertDialog(onDismissRequest = { showEndFrame = false },
            title = { Text(if (tied) "Scores level" else "End frame?") },
            text = { Text(if (tied) "The frame is tied. Start a respotted black to decide the winner." else "The player with the higher score will be recorded as the winner.") },
            confirmButton = {
                TextButton(onClick = {
                    showEndFrame = false
                    if (tied) showRespottedBlackDialog = true
                    else {
                        val winner = if (state.player(PlayerId.ONE).score > state.player(PlayerId.TWO).score) PlayerId.ONE else PlayerId.TWO
                        update(MatchEngine.finishFrame(session, winner))
                    }
                }) { Text(if (tied) "RESPOT BLACK" else "CONFIRM") }
            },
            dismissButton = { TextButton(onClick = { showEndFrame = false }) { Text("Cancel") } })
    }

    if (showRespottedBlackDialog) {
        AlertDialog(onDismissRequest = { showRespottedBlackDialog = false },
            title = { Text("Who plays the respotted black first?") },
            text = { Text("Scores remain level. A successful black wins the frame. A foul loses the frame.") },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        update(MatchEngine.startRespottedBlack(session, PlayerId.ONE))
                        showRespottedBlackDialog = false
                    }) { Text("Shoaib to play first") }
                    TextButton(onClick = {
                        update(MatchEngine.startRespottedBlack(session, PlayerId.TWO))
                        showRespottedBlackDialog = false
                    }) { Text("Naeem to play first") }
                }
            },
            dismissButton = { TextButton(onClick = { showRespottedBlackDialog = false }) { Text("Cancel") } })
    }

    if (showFoulDecision) {
        val offender = session.state.player(session.state.activePlayer).name
        val opponent = session.state.player(session.state.activePlayer.other()).name
        AlertDialog(onDismissRequest = { showFoulDecision = false },
            title = { Text("Foul: $pendingFoul points") },
            text = { Text("$opponent receives $pendingFoul points. Who takes the next turn?") },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        update(MatchEngine.foul(session, pendingFoul, offenderPlaysAgain = false))
                        showFoulDecision = false
                    }) { Text("$opponent plays next") }
                    TextButton(onClick = {
                        update(MatchEngine.foul(session, pendingFoul, offenderPlaysAgain = true))
                        showFoulDecision = false
                    }) { Text("$offender plays again") }
                }
            },
            dismissButton = { TextButton(onClick = { showFoulDecision = false }) { Text("Cancel") } })
    }
}

@Composable
private fun ScoreboardScreen(
    session: MatchSession, pointsText: String, onPointsChange: (String) -> Unit,
    onAdd: (Int) -> Unit, onFoul: (Int) -> Unit, onPotBlack: () -> Unit,
    onSwitch: () -> Unit, onUndo: () -> Unit, onEnd: () -> Unit, onNewFrame: () -> Unit
) {
    val state = session.state
    val leftId = state.frameBreaker
    val rightId = leftId.other()
    val leftPlayer = state.player(leftId)
    val rightPlayer = state.player(rightId)
    val leftAvatar = avatarResource(leftId, AvatarResolver.resolve(state, leftId))
    val rightAvatar = avatarResource(rightId, AvatarResolver.resolve(state, rightId))
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("FRAME ${state.frameNumber}", color = Gold, fontWeight = FontWeight.Bold)
        if (state.respottedBlack) {
            Text("RESPOTTED BLACK • ${state.player(state.activePlayer).name} TO PLAY", color = Gold, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayerScorePanel(
                player = leftPlayer,
                avatar = leftAvatar,
                isActive = state.activePlayer == leftId,
                isBreaker = true,
                respottedBlack = state.respottedBlack,
                modifier = Modifier.weight(1f)
            )
            PlayerScorePanel(
                player = rightPlayer,
                avatar = rightAvatar,
                isActive = state.activePlayer == rightId,
                isBreaker = false,
                respottedBlack = state.respottedBlack,
                modifier = Modifier.weight(1f)
            )
        }
        if (state.respottedBlack) {
            Button(onClick = onPotBlack, enabled = !state.frameFinished, modifier = Modifier.fillMaxWidth()) {
                Text("POT BLACK • WIN FRAME")
            }
            Button(onClick = { onFoul(4) }, enabled = !state.frameFinished,
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B2929))) {
                Text("FOUL • LOSE FRAME")
            }
        } else {
            OutlinedTextField(value = pointsText, onValueChange = { onPointsChange(it.filter(Char::isDigit).take(4)) },
                modifier = Modifier.fillMaxWidth(), label = { Text("Points for ${state.player(state.activePlayer).name}") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            Button(onClick = { onAdd(pointsText.toIntOrNull() ?: 0) },
                enabled = !state.frameFinished && (pointsText.toIntOrNull() ?: 0) > 0,
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087D3C), contentColor = Cream)) { Text("DONE • END VISIT", fontWeight = FontWeight.Bold) }
            Text("FOUL • AWARD POINTS TO OPPONENT", color = Gold, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (4..7).forEach { n -> Button(onClick = { onFoul(n) }, enabled = !state.frameFinished,
                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("+$n") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSwitch, enabled = !state.frameFinished && !state.respottedBlack,
                modifier = Modifier.weight(1f)) { Text("SWITCH") }
            OutlinedButton(onClick = onUndo, enabled = session.undo.isNotEmpty(),
                modifier = Modifier.weight(1f)) { Text("UNDO") }
        }
        if (state.frameFinished) Button(onClick = onNewFrame, modifier = Modifier.fillMaxWidth()) { Text("NEW FRAME") }
        else if (!state.respottedBlack) OutlinedButton(onClick = onEnd, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)) { Text("END FRAME") }
    }
}

@Composable
private fun PlayerScorePanel(
    player: Player,
    avatar: Int,
    isActive: Boolean,
    isBreaker: Boolean,
    respottedBlack: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) Color(0xFF104A32) else Color(0xFF0A3325)
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, if (isActive) Gold.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.06f)
        )
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                when {
                    isActive && respottedBlack -> "AT BLACK"
                    isActive -> "AT TABLE"
                    isBreaker -> "BREAK"
                    else -> "WAITING"
                },
                color = Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Image(
                painterResource(avatar),
                null,
                Modifier.size(if (isActive) 112.dp else 78.dp).clip(CircleShape)
            )
            Text(
                player.name,
                color = Cream,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                player.score.toString(),
                color = Gold,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black
            )
            Text("Break ${player.currentBreak}", color = Cream, fontSize = 11.sp)
            Text("Frames ${player.framesWon}", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RivalryScreen(archive: MatchArchive, period: RivalryPeriod, onPeriod: (RivalryPeriod) -> Unit) {
    val wins = RivalryStats.calculate(archive.frames, period)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("THE RIVALRY", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            RivalryPeriod.values().forEachIndexed { i, p ->
                SegmentedButton(selected = period == p, onClick = { onPeriod(p) },
                    shape = SegmentedButtonDefaults.itemShape(i, RivalryPeriod.values().size)) {
                    Text(p.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 9.sp, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            RivalryPlayer(PlayerId.ONE, wins.shoaib, wins.leader() == PlayerId.ONE)
            RivalryPlayer(PlayerId.TWO, wins.naeem, wins.leader() == PlayerId.TWO)
        }
    }
}

@Composable
private fun RivalryPlayer(player: PlayerId, wins: Int, leader: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (leader) "👑" else " ", fontSize = 30.sp)
        Image(
            painterResource(avatarResource(player, if (leader) AvatarState.GRINNING else AvatarState.SEATED)),
            contentDescription = null,
            modifier = Modifier.size(128.dp).clip(CircleShape)
        )
        Text(wins.toString(), color = Gold, fontSize = 42.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun HistoryScreen(archive: MatchArchive) {
    Column(Modifier.fillMaxSize()) {
        Text("HISTORY", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (archive.frames.isEmpty()) {
            Text("Completed frames will appear here.", color = Muted, modifier = Modifier.padding(top = 12.dp))
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(archive.frames.reversed()) { frame ->
                val date = Instant.ofEpochMilli(frame.completedAtMillis).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd MMM yyyy • HH:mm"))
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = CardGreen)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Frame ${frame.frameNumber} • $date", color = Gold, fontWeight = FontWeight.Bold)
                        Text("Shoaib ${frame.shoaibScore}  -  ${frame.naeemScore} Naeem", color = Cream)
                        Text("Winner: ${if (frame.winner == PlayerId.ONE) "Shoaib" else "Naeem"}", color = Muted)
                        Text("Highest break: ${frame.highestBreak}", color = Muted)
                        if (frame.events.isNotEmpty()) {
                            Text(frame.events.joinToString(separator = "\n"), color = Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordsScreen(archive: MatchArchive) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("RECORDS", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        RecordRow("Frames played", archive.totalFrames.toString())
        RecordRow("Shoaib frames won", archive.shoaibWins.toString())
        RecordRow("Naeem frames won", archive.naeemWins.toString())
        RecordRow("Shoaib points", archive.shoaibPoints.toString())
        RecordRow("Naeem points", archive.naeemPoints.toString())
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF0A3828))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("HIGHEST BREAK", color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(archive.highestBreak.toString(), color = Gold, fontSize = 38.sp, fontWeight = FontWeight.Black)
                HorizontalDivider(color = Gold.copy(alpha = 0.35f))
                RecordRow("Shoaib's highest", archive.frames.maxOfOrNull { it.shoaibHighestBreak }?.toString() ?: "0")
                RecordRow("Naeem's highest", archive.frames.maxOfOrNull { it.naeemHighestBreak }?.toString() ?: "0")
            }
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = CardGreen)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Cream); Text(value, color = Gold, fontWeight = FontWeight.Bold)
        }
    }
}

private fun avatarResource(player: PlayerId, state: AvatarState): Int = when (player) {
    PlayerId.ONE -> when (state) {
        AvatarState.ACTIVE -> R.drawable.shoaib_active_blend
        AvatarState.SEATED -> R.drawable.shoaib_seated_blend
        AvatarState.CRYING -> R.drawable.shoaib_crying_blend
        AvatarState.GRINNING -> R.drawable.shoaib_grinning_blend
    }
    PlayerId.TWO -> when (state) {
        AvatarState.ACTIVE -> R.drawable.naeem_active_blend
        AvatarState.SEATED -> R.drawable.naeem_seated_blend
        AvatarState.CRYING -> R.drawable.naeem_crying_blend
        AvatarState.GRINNING -> R.drawable.naeem_grinning_blend
    }
}

package com.ustaad.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ustaad.app.data.LocalMatchStore
import com.ustaad.app.domain.*
import java.time.LocalDate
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
        val store = LocalMatchStore(applicationContext)
        store.resetTrialDataOnce()
        setContent { UstaadApp(store) }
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
    var showNewMatch by remember { mutableStateOf(false) }
    var showEndMatch by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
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
        Column(
            Modifier.fillMaxSize()
                .drawBehind {
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0B3B2B), Color(0xFF06291E), Color(0xFF031C15))))
                    // Fine woven baize grain: staggered horizontal and cross-grain fibres.
                    val fibreLight = Color(0xFF8BB39A)
                    val fibreDark = Color(0xFF00170F)
                    val rowStep = 3.2.dp.toPx()
                    val colStep = 4.1.dp.toPx()
                    var row = 0
                    var y = 0f
                    while (y < size.height) {
                        var x = if (row % 2 == 0) 0f else colStep * .5f
                        while (x < size.width) {
                            val grain = if ((row * 17 + x.toInt() * 7) % 5 < 2) fibreLight else fibreDark
                            drawLine(grain.copy(alpha = if (grain == fibreLight) .055f else .075f),
                                Offset(x, y), Offset(x + colStep * .72f, y + rowStep * .22f), .55f)
                            if ((row + x.toInt()) % 3 == 0) {
                                drawLine(fibreLight.copy(alpha = .025f), Offset(x + 1f, y - .7f),
                                    Offset(x + 1f, y + rowStep * .65f), .45f)
                            }
                            x += colStep
                        }
                        row++
                        y += rowStep
                    }
                    val seed = kotlin.random.Random(8173)
                    repeat(420) {
                        val x = seed.nextFloat() * size.width
                        val y = seed.nextFloat() * size.height
                        val shade = if (seed.nextBoolean()) fibreLight else fibreDark
                        drawLine(shade.copy(alpha = .035f), Offset(x, y), Offset(x + 3.dp.toPx(), y + .4f), .6f)
                    }
                }
                .shadow(12.dp, RoundedCornerShape(18.dp))
                .border(3.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFE7A0), Color(0xFFB9822E), Color(0xFFFFF0B5), Color(0xFF9B6A24))), RoundedCornerShape(18.dp))
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                when (selectedTab) {
                    AppTab.SCOREBOARD -> ScoreboardScreen(
                        session, pointsText, { pointsText = it },
                        onNewMatch = { showNewMatch = true },
                        onResume = { selectedTab = AppTab.SCOREBOARD },
                        onEndMatch = { showEndMatch = true },
                        onMenu = { showMenu = true },
                        onSettings = { showSettings = true },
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
            Row(
                Modifier.fillMaxWidth()
                    .shadow(14.dp, RoundedCornerShape(17.dp))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF8A642D), Color(0xFF352719), Color(0xFF171A14))), RoundedCornerShape(17.dp))
                    .border(2.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFB47B2B), Color(0xFFFFF0B9), Color(0xFF81551E))), RoundedCornerShape(17.dp))
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AppTab.values().forEach { tab ->
                    val active = selectedTab == tab
                    val glow = when(tab) { AppTab.SCOREBOARD -> Color(0xFF38F477); AppTab.RIVALRY -> Color(0xFF43D8FF); AppTab.HISTORY -> Gold; AppTab.RECORDS -> Color(0xFFD6A5FF) }
                    Surface(
                        onClick = { selectedTab = tab },
                        modifier = Modifier.weight(1f)
                            .shadow(if(active) 12.dp else 3.dp, RoundedCornerShape(11.dp))
                            .border(if(active) 2.dp else 1.dp, if(active) glow else Color(0xFFC49A55).copy(alpha=.55f), RoundedCornerShape(11.dp)),
                        shape = RoundedCornerShape(11.dp),
                        color = Color.Transparent
                    ) {
                        val selectedFace = when(tab) {
                            AppTab.SCOREBOARD -> listOf(Color(0xFF0B512E), Color(0xFF073B25), Color(0xFF042719))
                            AppTab.RIVALRY -> listOf(Color(0xFF0B4563), Color(0xFF082F4B), Color(0xFF051F33))
                            AppTab.HISTORY -> listOf(Color(0xFF624A19), Color(0xFF493512), Color(0xFF2E210B))
                            AppTab.RECORDS -> listOf(Color(0xFF503365), Color(0xFF352044), Color(0xFF24142F))
                        }
                        Column(
                            Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(
                                if(active) selectedFace
                                else listOf(Color(0xFFB18A4C).copy(alpha=.30f), Color(0xFF403322), Color(0xFF171A14))
                            )).padding(vertical=8.dp),
                            horizontalAlignment=Alignment.CenterHorizontally
                        ) {
                            val tabArtwork = when (tab) {
                                AppTab.SCOREBOARD -> R.drawable.home
                                AppTab.RIVALRY -> R.drawable.match_statistics
                                AppTab.HISTORY -> R.drawable.match_history
                                AppTab.RECORDS -> R.drawable.records
                            }
                            Image(painterResource(tabArtwork), contentDescription = tab.label,
                                modifier = Modifier.size(width = 58.dp, height = 34.dp), contentScale = ContentScale.Fit,
                                alpha = if (active) 1f else .78f)
                            Text(tab.label, color=if(active) Cream else Color(0xFFE0C995), fontSize=9.sp, maxLines=1, fontWeight=if(active) FontWeight.Black else FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    if (showMenu) {
        AlertDialog(onDismissRequest = { showMenu = false },
            title = { Text("USTAAD MENU") },
            text = { Text("Choose where you want to go.") },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ImageActionButton(R.drawable.resume_match, "Resume saved match", { selectedTab = AppTab.SCOREBOARD; showMenu = false },
                        Modifier.fillMaxWidth().height(44.dp), enabled = !state.matchFinished)
                    listOf(AppTab.SCOREBOARD, AppTab.RIVALRY, AppTab.HISTORY, AppTab.RECORDS).forEach { tab ->
                        val art = when (tab) {
                            AppTab.SCOREBOARD -> R.drawable.home
                            AppTab.RIVALRY -> R.drawable.statistics
                            AppTab.HISTORY -> R.drawable.match_history
                            AppTab.RECORDS -> R.drawable.records
                        }
                        ImageActionButton(art, "Open ${tab.label}", { selectedTab = tab; showMenu = false },
                            Modifier.fillMaxWidth().height(44.dp))
                    }
                }
            },
            dismissButton = {
                ImageActionButton(R.drawable.back, "Close menu", { showMenu = false }, Modifier.size(100.dp, 44.dp))
            })
    }
    if (showSettings) {
        AlertDialog(onDismissRequest = { showSettings = false },
            title = { Text("USTAAD SETTINGS") },
            text = { Text("Your matches and completed frames are saved locally on this device. The player profiles are fixed to Shoaib and Naeem.") },
            confirmButton = {
                ImageActionButton(R.drawable.confirm, "Close settings", { showSettings = false }, Modifier.size(110.dp, 46.dp))
            },
            dismissButton = {
                ImageActionButton(R.drawable.back, "Back from settings", { showSettings = false }, Modifier.size(100.dp, 44.dp))
            })
    }

    if (showNewMatch) {
        AlertDialog(onDismissRequest = { showNewMatch = false },
            title = { Text("Start a new match?") },
            text = { Text("The current match will be ended. Completed frames remain in match history.") },
            confirmButton = {
                ImageActionButton(R.drawable.new_match, "Confirm new match", {
                    val freshPlayers = mapOf(
                        PlayerId.ONE to Player(PlayerId.ONE, "Shoaib"),
                        PlayerId.TWO to Player(PlayerId.TWO, "Naeem")
                    )
                    update(MatchSession(MatchState(freshPlayers)))
                    pointsText = ""
                    showNewMatch = false
                }, Modifier.size(width = 130.dp, height = 52.dp))
            },
            dismissButton = {
                ImageActionButton(R.drawable.cancel, "Cancel new match", { showNewMatch = false },
                    Modifier.size(width = 110.dp, height = 48.dp))
            })
    }
    if (showEndMatch) {
        AlertDialog(onDismissRequest = { showEndMatch = false },
            title = { Text("Finish this match?") },
            text = { Text("The match will be closed now. Only completed frames will be kept in match history.") },
            confirmButton = {
                ImageActionButton(R.drawable.finish_session, "Finish match session", {
                    update(session.copy(state = session.state.copy(matchFinished = true)))
                    showEndMatch = false
                }, Modifier.size(width = 132.dp, height = 52.dp))
            },
            dismissButton = {
                ImageActionButton(R.drawable.cancel, "Cancel finishing match", { showEndMatch = false },
                    Modifier.size(width = 110.dp, height = 48.dp))
            })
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
    onSwitch: () -> Unit, onUndo: () -> Unit, onEnd: () -> Unit, onNewFrame: () -> Unit,
    onNewMatch: () -> Unit, onResume: () -> Unit, onEndMatch: () -> Unit,
    onMenu: () -> Unit, onSettings: () -> Unit
) {
    val state = session.state
    val leftId = state.frameBreaker
    val rightId = leftId.other()
    val leftPlayer = state.player(leftId)
    val rightPlayer = state.player(rightId)
    val leftAvatar = avatarResource(leftId, AvatarResolver.resolve(state, leftId))
    val rightAvatar = avatarResource(rightId, AvatarResolver.resolve(state, rightId))
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ImageActionButton(R.drawable.menu, "Open app menu", onMenu, Modifier.weight(.75f).height(44.dp))
            ImageActionButton(R.drawable.settings, "Open app settings", onSettings, Modifier.weight(.75f).height(44.dp))
            ImageActionButton(R.drawable.new_match, "Start new match", onNewMatch,
                Modifier.weight(1f).height(48.dp))
            ImageActionButton(R.drawable.resume, "Resume saved match", onResume,
                Modifier.weight(1f).height(48.dp), enabled = !state.matchFinished)
            ImageActionButton(R.drawable.end_match, "Finish match session", onEndMatch,
                Modifier.weight(1f).height(48.dp), enabled = !state.matchFinished)
        }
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
            ImageActionButton(R.drawable.black_ball, "Pot black and win frame", onPotBlack, Modifier.fillMaxWidth().height(58.dp), enabled = !state.frameFinished)
            ImageActionButton(R.drawable.foul, "Foul and lose frame", { onFoul(4) }, Modifier.fillMaxWidth().height(54.dp), enabled = !state.frameFinished)
        } else {
            OutlinedTextField(value = pointsText, onValueChange = { onPointsChange(it.filter(Char::isDigit).take(4)) },
                modifier = Modifier.fillMaxWidth(), label = { Text("Points for ${state.player(state.activePlayer).name}") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            ImageActionButton(R.drawable.confirm, "Confirm visit and pass turn", { onAdd(pointsText.toIntOrNull() ?: 0) },
                Modifier.fillMaxWidth().height(56.dp),
                enabled = !state.frameFinished && !state.matchFinished && (pointsText.toIntOrNull() ?: 0) > 0)
            Text("ADD BALLS TO VISIT", color = Gold, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(R.drawable.red_ball to 1, R.drawable.yellow_ball to 2, R.drawable.green_ball to 3, R.drawable.brown_ball to 4).forEach { (image, value) ->
                    ImageActionButton(image, "Add $value point ball", { onPointsChange(((pointsText.toIntOrNull() ?: 0) + value).toString()) },
                        Modifier.weight(1f).height(48.dp), enabled = !state.frameFinished && !state.matchFinished)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(R.drawable.blue_ball to 5, R.drawable.pink_ball to 6, R.drawable.black_ball to 7).forEach { (image, value) ->
                    ImageActionButton(image, "Add $value point ball", { onPointsChange(((pointsText.toIntOrNull() ?: 0) + value).toString()) },
                        Modifier.weight(1f).height(48.dp), enabled = !state.frameFinished && !state.matchFinished)
                }
                ImageActionButton(R.drawable.white_ball, "Cue ball, no points", {}, Modifier.weight(1f).height(48.dp), enabled = false)
            }
            Text("FOUL • AWARD POINTS TO OPPONENT", color = Gold, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (4..7).forEach { n ->
                    ImageActionButton(when (n) { 4 -> R.drawable.foul_4; 5 -> R.drawable.foul_5; 6 -> R.drawable.foul_6; else -> R.drawable.foul_7 },
                        "Foul $n points", { onFoul(n) }, Modifier.weight(1f).height(54.dp),
                        enabled = !state.frameFinished && !state.matchFinished)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ImageActionButton(R.drawable.next_player, "Switch player", onSwitch, Modifier.weight(1f).height(54.dp),
                enabled = !state.frameFinished && !state.matchFinished && !state.respottedBlack)
            ImageActionButton(R.drawable.pass, "Pass play to opponent", onSwitch, Modifier.weight(1f).height(54.dp),
                enabled = !state.frameFinished && !state.respottedBlack)
            ImageActionButton(R.drawable.miss, "Miss, end visit without scoring", onSwitch, Modifier.weight(1f).height(54.dp),
                enabled = !state.frameFinished && !state.respottedBlack)
            ImageActionButton(R.drawable.undo, "Undo last action", onUndo, Modifier.weight(1f).height(54.dp),
                enabled = session.undo.isNotEmpty() && !state.matchFinished)
            ImageActionButton(R.drawable.retake, "Retake last action", onUndo, Modifier.weight(1f).height(54.dp),
                enabled = session.undo.isNotEmpty())
        }
        if (state.frameFinished && !state.matchFinished) ImageActionButton(R.drawable.next_frame, "Start next frame", onNewFrame, Modifier.fillMaxWidth().height(58.dp))
        else if (!state.respottedBlack && !state.matchFinished) NeonActionButton("🏁  END FRAME", onEnd, Modifier.fillMaxWidth(), Color(0xFFFF555D), outlined = true)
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
    val edge = if (isActive) Color(0xFF39F36A) else Color(0xFFB54A4A)
    Card(
        modifier.shadow(if (isActive) 14.dp else 5.dp, RoundedCornerShape(20.dp))
            .border(if (isActive) 1.8.dp else 1.dp, edge.copy(alpha = if (isActive) .9f else .35f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF092D20)),
        border = androidx.compose.foundation.BorderStroke(1.dp, edge.copy(alpha = if (isActive) 0.9f else 0.3f))
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(if (isActive) Color(0xFF17633D) else Color(0xFF10382B), Color(0xFF062319))
                )).padding(horizontal = 5.dp, vertical = 9.dp),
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
            Text("Highest break ${player.highestBreak}", color = Cream, fontSize = 11.sp)
            Text("Frames ${player.framesWon}", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RivalryScreen(archive: MatchArchive, period: RivalryPeriod, onPeriod: (RivalryPeriod) -> Unit) {
    val wins = RivalryStats.calculate(archive.frames, period)
    val chart = archiveChart(archive.frames, period)
    val yearly = archiveChart(archive.frames, RivalryPeriod.YEARLY)
    var selectedBucket by remember(period) { mutableIntStateOf(-1) }
    var selectedMonth by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE RIVALRY", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            RivalryPeriod.values().forEach { p ->
                ImageActionButton(
                    imageRes = if (p == period) R.drawable.statistics else R.drawable.match_statistics,
                    description = "Show ${p.name.lowercase()} rivalry statistics",
                    onClick = { onPeriod(p) },
                    modifier = Modifier.weight(1f).height(48.dp)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RivalryPlayer(PlayerId.ONE, wins.shoaib, wins.leader() == PlayerId.ONE)
            Text("VS", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
            RivalryPlayer(PlayerId.TWO, wins.naeem, wins.leader() == PlayerId.TWO)
        }
        val ratioTotal = (wins.shoaib + wins.naeem).coerceAtLeast(1)
        val shPercent = wins.shoaib * 100 / ratioTotal
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("SHO  $shPercent%", color = Color(0xFF42F477), fontSize = 10.sp, fontWeight = FontWeight.Black)
            Text("WIN RATIO", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
            Text("NAE  ${100-shPercent}%", color = Color(0xFFFF6268), fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
        Row(Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF7B343A))) {
            Box(Modifier.weight(wins.shoaib.toFloat().coerceAtLeast(.001f)).fillMaxHeight().background(Color(0xFF35E96C)))
            Box(Modifier.weight(wins.naeem.toFloat().coerceAtLeast(.001f)).fillMaxHeight().background(Color(0xFFFF555D)))
        }
        NeonPanel("FRAMES WON • " + period.name) {
            Text("FROM SAVED MATCH HISTORY", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            RivalryBarChart(chart.first, chart.second, chart.third) { selectedBucket = it }
            if (selectedBucket in chart.third.indices) {
                Text("${chart.third[selectedBucket]}  •  Shoaib ${chart.first[selectedBucket]} frames  |  Naeem ${chart.second[selectedBucket]} frames", color = Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            } else {
                Text("Tap any bar to see both players’ frame wins for that period.", color = Muted, fontSize = 10.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(Color(0xFF28E45D), "Shoaib")
                LegendDot(Color(0xFFFF4A50), "Naeem")
                Spacer(Modifier.weight(1f))
                Text((wins.shoaib + wins.naeem).toString() + " frames", color = Muted, fontSize = 10.sp)
            }
        }
        NeonPanel("YEARLY FORM • MONTH BY MONTH") {
            RivalryLineChart(yearly.first, yearly.second) { selectedMonth = it }
            if (selectedMonth in yearly.third.indices) {
                Text("${yearly.third[selectedMonth]}  •  Shoaib ${yearly.first[selectedMonth]} frames  |  Naeem ${yearly.second[selectedMonth]} frames", color = Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            } else {
                Text("Tap a monthly point to compare frame wins.", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

private fun archiveChart(frames: List<FrameRecord>, period: RivalryPeriod): Triple<List<Int>, List<Int>, List<String>> {
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val labels = when (period) {
        RivalryPeriod.DAILY -> listOf("12a", "4a", "8a", "12p", "4p", "8p")
        RivalryPeriod.WEEKLY -> {
            val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            (0..6).map { monday.plusDays(it.toLong()).dayOfWeek.name.take(3) }
        }
        RivalryPeriod.MONTHLY -> listOf("W1", "W2", "W3", "W4", "W5")
        RivalryPeriod.YEARLY -> listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
    }
    val one = MutableList(labels.size) { 0 }
    val two = MutableList(labels.size) { 0 }
    frames.forEach { frame ->
        val date = Instant.ofEpochMilli(frame.completedAtMillis).atZone(zone).toLocalDate()
        val index = when (period) {
            RivalryPeriod.DAILY -> if (date == today) (Instant.ofEpochMilli(frame.completedAtMillis).atZone(zone).hour / 4).coerceIn(0, 5) else -1
            RivalryPeriod.WEEKLY -> {
                val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                if (!date.isBefore(monday) && !date.isAfter(monday.plusDays(6))) java.time.temporal.ChronoUnit.DAYS.between(monday, date).toInt() else -1
            }
            RivalryPeriod.MONTHLY -> if (date.year == today.year && date.month == today.month) ((date.dayOfMonth - 1) / 7).coerceIn(0, 4) else -1
            RivalryPeriod.YEARLY -> if (date.year == today.year) date.monthValue - 1 else -1
        }
        if (index >= 0) { if (frame.winner == PlayerId.ONE) one[index]++ else two[index]++ }
    }
    return Triple(one, two, labels)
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
    var expandedDate by remember { mutableStateOf<String?>(null) }
    var showAllMatches by remember { mutableStateOf(false) }
    var showFrameEvents by remember { mutableStateOf(false) }
    val grouped = archive.frames.sortedByDescending { it.completedAtMillis }.groupBy {
        Instant.ofEpochMilli(it.completedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    Column(Modifier.fillMaxSize()) {
        Text("HISTORY", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ImageActionButton(R.drawable.by_date, "Group completed frames by date", { showAllMatches = false; expandedDate = null },
                Modifier.weight(1f).height(48.dp), enabled = showAllMatches)
            ImageActionButton(R.drawable.all_matches, "Expand all completed match dates", { showAllMatches = true; expandedDate = null },
                Modifier.weight(1f).height(48.dp), enabled = !showAllMatches)
        }
        if (grouped.isEmpty()) {
            Text("Completed frames will appear here.", color = Muted, modifier = Modifier.padding(top = 12.dp))
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            grouped.forEach { (date, frames) ->
                val dateKey = date.toString()
                val expanded = showAllMatches || expandedDate == dateKey
                val sh = frames.count { it.winner == PlayerId.ONE }
                val na = frames.count { it.winner == PlayerId.TWO }
                item(key = dateKey) {
                    Card(
                        onClick = { expandedDate = if (expanded) null else dateKey },
                        modifier = Modifier.fillMaxWidth().border(1.dp, Gold.copy(alpha=.55f), RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF104832))
                    ) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("▦", color = Gold, fontSize = 22.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(date.format(DateTimeFormatter.ofPattern("dd MMM yyyy")), color = Cream, fontWeight = FontWeight.Bold)
                                Text("${frames.size} frame(s)", color = Muted, fontSize = 11.sp)
                            }
                            Text("$sh  -  $na", color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
                            Image(painterResource(R.drawable.frame_details), contentDescription = if (expanded) "Frame details expanded" else "Open frame details",
                                modifier = Modifier.size(52.dp, 32.dp), contentScale = ContentScale.Fit)
                        }
                    }
                }
                if (expanded) {
                    items(frames.sortedBy { it.frameNumber }, key = { "frame-${dateKey}-${it.completedAtMillis}-${it.frameNumber}" }) { frame ->
                        val shoaibFouls = frame.events.count {
                            (it.startsWith("Foul:") && it.contains("points to Naeem")) ||
                                (it.startsWith("Foul on respotted black:") && it.contains("frame to Naeem"))
                        }
                        val naeemFouls = frame.events.count {
                            (it.startsWith("Foul:") && it.contains("points to Shoaib")) ||
                                (it.startsWith("Foul on respotted black:") && it.contains("frame to Shoaib"))
                        }
                        Card(
                            Modifier.fillMaxWidth().padding(start=12.dp).border(1.dp, Color(0xFF277A50), RoundedCornerShape(14.dp)),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF082D20))
                        ) {
                            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("FRAME ${frame.frameNumber}", color = Gold, fontWeight = FontWeight.Bold)
                                    Text("${frame.shoaibScore}  -  ${frame.naeemScore}", color = Cream, fontWeight = FontWeight.Bold)
                                }
                                val completedAt = Instant.ofEpochMilli(frame.completedAtMillis).atZone(ZoneId.systemDefault())
                                Text(
                                    "${completedAt.format(DateTimeFormatter.ofPattern("HH:mm"))}  •  ${if (frame.winner == PlayerId.ONE) "Shoaib" else "Naeem"} won",
                                    color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                                )
                                HorizontalDivider(color = Gold.copy(alpha=.25f))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Shoaib break", color = Muted, fontSize = 12.sp)
                                    Text(frame.shoaibHighestBreak.toString(), color = Color(0xFF40E76D), fontWeight = FontWeight.Bold)
                                    Text("Naeem break", color = Muted, fontSize = 12.sp)
                                    Text(frame.naeemHighestBreak.toString(), color = Color(0xFFFF666B), fontWeight = FontWeight.Bold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Shoaib fouls: $shoaibFouls", color = Cream, fontSize = 12.sp)
                                    Text("Naeem fouls: $naeemFouls", color = Cream, fontSize = 12.sp)
                                }
                                HorizontalDivider(color = Gold.copy(alpha=.25f))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ImageActionButton(R.drawable.match_details, "Collapse match details", {
                                        showAllMatches = false
                                        expandedDate = if (expandedDate == dateKey) null else dateKey
                                    }, Modifier.weight(1f).height(40.dp))
                                    ImageActionButton(R.drawable.frame_details, "Toggle frame event breakdown", {
                                        showFrameEvents = !showFrameEvents
                                    }, Modifier.weight(1f).height(40.dp))
                                }
                                if (showFrameEvents) {
                                    Text("FRAME BREAKDOWN", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    frame.events.forEach { event ->
                                        Text("•  " + event, color = Muted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordsScreen(archive: MatchArchive) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Text("RECORDS", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        RecordDisplay("♛", "FRAMES PLAYED", archive.totalFrames.toString(), Gold, "All completed frames")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordDisplayCompact("SHOAIB", "FRAMES WON", archive.shoaibWins.toString(), Color(0xFF35E45D), Modifier.weight(1f))
            RecordDisplayCompact("NAEEM", "FRAMES WON", archive.naeemWins.toString(), Color(0xFFFF555D), Modifier.weight(1f))
        }
        RecordDisplay("●", "HIGHEST BREAK", archive.highestBreak.toString(), Gold, "Best break across all frames")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordDisplayCompact("SHOAIB", "HIGHEST BREAK", (archive.frames.maxOfOrNull { it.shoaibHighestBreak } ?: 0).toString(), Color(0xFF35E45D), Modifier.weight(1f))
            RecordDisplayCompact("NAEEM", "HIGHEST BREAK", (archive.frames.maxOfOrNull { it.naeemHighestBreak } ?: 0).toString(), Color(0xFFFF555D), Modifier.weight(1f))
        }
    }
}

@Composable
private fun RecordDisplay(icon: String, label: String, value: String, accent: Color, subtitle: String) {
    Card(
        Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(22.dp)).border(1.5.dp, accent, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF073322))
    ) {
        Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF19563A), Color(0xFF052519)))).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (label == "FRAMES PLAYED") {
                Box(Modifier.fillMaxWidth().height(252.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val gold = Color(0xFFE7C16F)
                        val lightGold = Color(0xFFFFE9AD)
                        val shadowGold = Color(0xFF9A6827)
                        val w = size.width
                        val h = size.height
                        val stemWidth = 2.1.dp.toPx()
                        val leafLength = 12.dp.toPx()
                        val leafWidth = 6.2.dp.toPx()
                        for (side in 0..1) {
                            // Two open branches sweep around the complete text block,
                            // leaving a small, deliberate gap at the bottom.
                            val p0 = Offset(w*(if(side==0) .43f else .57f),h*.94f)
                            val p1 = Offset(w*(if(side==0) .07f else .93f),h*.88f)
                            val p2 = Offset(w*(if(side==0) .04f else .96f),h*.20f)
                            val p3 = Offset(w*(if(side==0) .50f else .50f),h*.055f)
                            val branch = androidx.compose.ui.graphics.Path().apply {
                                moveTo(p0.x,p0.y)
                                cubicTo(p1.x,p1.y,p2.x,p2.y,p3.x,p3.y)
                            }
                            drawPath(branch,shadowGold,style=androidx.compose.ui.graphics.drawscope.Stroke(stemWidth,cap=StrokeCap.Round))
                            for (n in 0..23) {
                                val t = .025f + n*.041f
                                val u = 1f-t
                                val x = u*u*u*p0.x + 3*u*u*t*p1.x + 3*u*t*t*p2.x + t*t*t*p3.x
                                val y = u*u*u*p0.y + 3*u*u*t*p1.y + 3*u*t*t*p2.y + t*t*t*p3.y
                                val dx = 3*u*u*(p1.x-p0.x)+6*u*t*(p2.x-p1.x)+3*t*t*(p3.x-p2.x)
                                val dy = 3*u*u*(p1.y-p0.y)+6*u*t*(p2.y-p1.y)+3*t*t*(p3.y-p2.y)
                                val tangent = Math.toDegrees(kotlin.math.atan2(dy.toDouble(),dx.toDouble())).toFloat()
                                val outward = tangent + if(side==0) -90f else 90f
                                val sizeScale = 1.35f + (1f - n/23f)*.75f
                                val currentLeafLength = leafLength * sizeScale
                                val currentLeafWidth = leafWidth * sizeScale
                                val center = Offset(x,y)
                                val leafAngle = outward + if(n%2==0) -25f else 25f
                                rotate(leafAngle,pivot=center) {
                                    val leaf = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(x-currentLeafLength/2,y)
                                        quadraticTo(x,y-currentLeafWidth,x+currentLeafLength/2,y)
                                        quadraticTo(x,y+currentLeafWidth,x-currentLeafLength/2,y)
                                        close()
                                    }
                                    drawPath(leaf,if(n%3==0) lightGold else gold)
                                    drawLine(shadowGold,Offset(x-currentLeafLength*.28f,y),Offset(x+currentLeafLength*.28f,y),.7.dp.toPx())
                                }
                            }
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("♛", color = Color(0xFFFFE2A0), fontSize = 29.sp)
                        Text(label, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(value, color = accent, fontSize = 42.sp, fontWeight = FontWeight.Black)
                        Text(subtitle, color = Muted, fontSize = 10.sp)
                    }
                }
            } else {
                Text(icon, color = accent, fontSize = 26.sp)
                Text(label, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(value, color = accent, fontSize = 42.sp, fontWeight = FontWeight.Black)
                Text(subtitle, color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun RecordDisplayCompact(player: String, label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier.shadow(12.dp, RoundedCornerShape(18.dp)).border(1.dp, accent.copy(alpha=.9f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF092D20))
    ) {
        Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(accent.copy(alpha=.2f), Color(0xFF062317)))).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(player, color = Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Muted, fontSize = 9.sp)
            Text(value, color = accent, fontSize = 30.sp, fontWeight = FontWeight.Black)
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


@Composable
private fun NeonPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(18.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xCC176044), Color(0xD9083022), Color(0xE6031D14))), RoundedCornerShape(18.dp))
            .border(2.dp, Gold.copy(alpha = .72f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Black)
        content()
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
        Text(label, color = Cream, fontSize = 10.sp)
    }
}

@Composable
private fun RivalryBarChart(shoaib: List<Int>, naeem: List<Int>, labels: List<String>, onBucketSelected: (Int) -> Unit) {
    val maxValue = (shoaib + naeem).maxOrNull()?.coerceAtLeast(1) ?: 1
    Canvas(Modifier.fillMaxWidth().height(160.dp).pointerInput(labels) {
        detectTapGestures { tap ->
            val index = (tap.x / (size.width / labels.size.coerceAtLeast(1))).toInt().coerceIn(labels.indices)
            onBucketSelected(index)
        }
    }) {
        val groupWidth = size.width / labels.size.coerceAtLeast(1)
        val barWidth = (groupWidth * .25f).coerceAtMost(18.dp.toPx())
        val baseline = size.height - 22.dp.toPx()
        drawLine(Color.White.copy(alpha = .18f), Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())
        labels.forEachIndexed { i, _ ->
            val center = groupWidth * (i + .5f)
            val h1 = (shoaib.getOrElse(i) { 0 }.toFloat() / maxValue) * (baseline - 8.dp.toPx())
            val h2 = (naeem.getOrElse(i) { 0 }.toFloat() / maxValue) * (baseline - 8.dp.toPx())
            drawRoundRect(Color(0xFF28E45D), Offset(center - barWidth - 2.dp.toPx(), baseline - h1), androidx.compose.ui.geometry.Size(barWidth, h1), androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
            drawRoundRect(Color(0xFFFF4A50), Offset(center + 2.dp.toPx(), baseline - h2), androidx.compose.ui.geometry.Size(barWidth, h2), androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEach { Text(it, color = Muted, fontSize = 8.sp, maxLines = 1) }
    }
}

@Composable
private fun RivalryLineChart(shoaib: List<Int>, naeem: List<Int>, onMonthSelected: (Int) -> Unit) {
    val maxValue = (shoaib + naeem).maxOrNull()?.coerceAtLeast(1) ?: 1
    Canvas(Modifier.fillMaxWidth().height(130.dp).pointerInput(shoaib, naeem) {
        detectTapGestures { tap ->
            val index = ((tap.x / size.width) * 12).toInt().coerceIn(0, 11)
            onMonthSelected(index)
        }
    }) {
        val left = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = size.height - 8.dp.toPx()
        fun point(index: Int, value: Int, count: Int): Offset {
            val x = if (count <= 1) (left + right) / 2 else left + (right - left) * index / (count - 1)
            val y = bottom - (value.toFloat() / maxValue) * (bottom - top)
            return Offset(x, y)
        }
        fun drawSeries(values: List<Int>, color: Color) {
            val pts = values.mapIndexed { i, v -> point(i, v, values.size) }
            pts.zipWithNext().forEach { (a, b) -> drawLine(color, a, b, 3.dp.toPx()) }
            pts.forEach { drawCircle(color, 4.dp.toPx(), it) }
        }
        drawSeries(shoaib, Color(0xFF28E45D))
        drawSeries(naeem, Color(0xFFFF4A50))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D").forEach { Text(it, color = Muted, fontSize = 9.sp) }
    }
}



@Composable
private fun ImageActionButton(
    imageRes: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .shadow(if (enabled) 10.dp else 0.dp, RoundedCornerShape(12.dp))
            .border(1.dp, Gold.copy(alpha = if (enabled) .75f else .22f), RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF06251A)
    ) {
        Box(Modifier.fillMaxSize().padding(3.dp), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                alpha = if (enabled) 1f else .32f
            )
        }
    }
}

@Composable
private fun NeonActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF39F477),
    enabled: Boolean = true,
    compact: Boolean = false,
    selected: Boolean = false,
    outlined: Boolean = false
) {
    val shape = RoundedCornerShape(if (compact) 13.dp else 17.dp)
    fun shade(factor: Float) = Color(
        red = (accent.red * factor).coerceIn(0f, 1f),
        green = (accent.green * factor).coerceIn(0f, 1f),
        blue = (accent.blue * factor).coerceIn(0f, 1f),
        alpha = 1f
    )
    val face = if (!enabled) Color(0xFF171C1A) else shade(if (outlined) .17f else .22f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .shadow(if (enabled) 17.dp else 0.dp, shape)
            .border(if (selected) 3.5.dp else 3.dp, accent.copy(alpha = if (enabled) .98f else .22f), shape),
        shape = shape,
        color = face,
        shadowElevation = if (enabled) 13.dp else 0.dp
    ) {
        Box(
            Modifier
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        if (!enabled) listOf(Color(0xFF252B28), Color(0xFF171C1A))
                        else if (outlined) listOf(shade(.42f), shade(.27f), shade(.16f), shade(.11f))
                        else listOf(Color.White.copy(alpha = .22f), shade(.42f), shade(.25f), shade(.15f), shade(.11f))
                    )
                )
                .then(if (enabled) Modifier.border(1.5.dp, Color.White.copy(alpha = .22f), shape) else Modifier)
                .padding(horizontal = if (compact) 7.dp else 14.dp, vertical = if (compact) 11.dp else 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text,
                color = if (enabled) if (outlined) accent else Cream else Muted.copy(alpha = .55f),
                fontSize = if (compact) 10.sp else 13.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

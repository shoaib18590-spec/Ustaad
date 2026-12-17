package com.ustaad.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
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
        setContent { UstaadApp(LocalMatchStore(applicationContext)) }
    }
}

private fun demoArchive(): MatchArchive {
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val records = mutableListOf<FrameRecord>()
    var n = 1
    fun add(date: LocalDate, shoaibWins: Boolean, hour: Int) {
        val sh = if (shoaibWins) 90 + (n * 7 % 45) else 45 + (n * 5 % 35)
        val na = if (shoaibWins) 38 + (n * 3 % 34) else sh + 10 + (n * 2 % 20)
        val sb = 28 + (n * 13 % 72)
        val nb = 20 + (n * 11 % 65)
        records += FrameRecord(n, date.atTime(hour, 30).atZone(zone).toInstant().toEpochMilli(), sh, na, if (shoaibWins) PlayerId.ONE else PlayerId.TWO, listOf("SAMPLE TEST DATA • DEMO FRAME", "Foul: 4 points"), maxOf(sb, nb), sb, nb)
        n++
    }
    add(today, true, 9)
    add(today, false, 13)
    add(today, true, 20)
    for (d in 1L..6L) {
        val date = today.minusDays(d)
        add(date, d % 2L == 0L, 18)
        if (d % 2L == 1L) add(date, true, 20)
    }
    for (m in 1..12) {
        val date = LocalDate.of(today.year, m, 12)
        if (!date.isAfter(today)) { add(date, m % 2 == 0, 17); add(date, m % 3 != 0, 20) }
    }
    return MatchArchive(records.sortedBy { it.completedAtMillis })
}

@Composable
fun UstaadApp(store: LocalMatchStore) {
    var archive by remember { mutableStateOf(store.loadArchive().let { loaded -> if (loaded.frames.isEmpty()) demoArchive().also(store::saveArchive) else loaded }) }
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
                        icon = { Text(when(tab) {
                            AppTab.SCOREBOARD -> "♟"
                            AppTab.RIVALRY -> "▥"
                            AppTab.HISTORY -> "▤"
                            AppTab.RECORDS -> "♛"
                        }, fontSize = 18.sp) }, label = { Text(tab.label, fontSize = 10.sp, maxLines = 1) },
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
            Text("Break ${player.currentBreak}", color = Cream, fontSize = 11.sp)
            Text("Frames ${player.framesWon}", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RivalryScreen(archive: MatchArchive, period: RivalryPeriod, onPeriod: (RivalryPeriod) -> Unit) {
    val wins = RivalryStats.calculate(archive.frames, period)
    val sample = when (period) {
        RivalryPeriod.DAILY -> listOf(2,1,3,0,2,1,2) to listOf(1,2,0,2,1,1,0)
        RivalryPeriod.WEEKLY -> listOf(5,4,6,7) to listOf(3,5,4,6)
        RivalryPeriod.MONTHLY -> listOf(3,5,4,7,6,8,5,9,7,6,10,8) to listOf(2,4,5,3,6,5,7,4,6,8,5,7)
        RivalryPeriod.YEARLY -> listOf(3,5,4,7,6,8,5,9,7,6,10,8) to listOf(2,4,5,3,6,5,7,4,6,8,5,7)
    }
    val labels = when(period) {
        RivalryPeriod.DAILY -> listOf("M","T","W","T","F","S","S")
        RivalryPeriod.WEEKLY -> listOf("W1","W2","W3","W4")
        RivalryPeriod.MONTHLY, RivalryPeriod.YEARLY -> listOf("J","F","M","A","M","J","J","A","S","O","N","D")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE RIVALRY", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            RivalryPeriod.values().forEachIndexed { i, p ->
                SegmentedButton(selected = period == p, onClick = { onPeriod(p) },
                    shape = SegmentedButtonDefaults.itemShape(i, RivalryPeriod.values().size)) {
                    Text(p.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RivalryPlayer(PlayerId.ONE, wins.shoaib, wins.leader() == PlayerId.ONE)
            Text("VS", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
            RivalryPlayer(PlayerId.TWO, wins.naeem, wins.leader() == PlayerId.TWO)
        }
        NeonPanel("FRAMES WON • ${period.name}") {
            Text("ILLUSTRATIVE TEST DATA", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            RivalryBarChart(sample.first, sample.second, labels)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(Color(0xFF28E45D), "Shoaib")
                LegendDot(Color(0xFFFF4A50), "Naeem")
                Spacer(Modifier.weight(1f))
                Text("Sample only", color = Muted, fontSize = 10.sp)
            }
        }
        NeonPanel("YEARLY FORM • TEST PREVIEW") {
            RivalryLineChart(
                listOf(18,24,28,31,33,48,37,40,42,39,45,52),
                listOf(12,18,17,21,22,26,24,29,27,30,33,38)
            )
            Text("Demo trend data is separate from your saved match history.", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun RivalryBarChart(one: List<Int>, two: List<Int>, labels: List<String>) {
    Canvas(Modifier.fillMaxWidth().height(154.dp)) {
        val bottom = size.height - 22f
        val top = 8f
        val max = (one + two).maxOrNull()?.coerceAtLeast(1) ?: 1
        val group = size.width / labels.size
        val barW = (group * 0.23f).coerceAtLeast(4f)
        drawLine(Color(0xFF557365), Offset(0f,bottom), Offset(size.width,bottom), 1f)
        labels.indices.forEach { i ->
            val x = group * (i + 0.5f)
            val h1 = (bottom-top) * one[i].toFloat()/max
            val h2 = (bottom-top) * two[i].toFloat()/max
            drawRoundRect(Color(0xFF28E45D), Offset(x-barW-2,bottom-h1), androidx.compose.ui.geometry.Size(barW,h1), androidx.compose.ui.geometry.CornerRadius(5f))
            drawRoundRect(Color(0xFFFF4A50), Offset(x+2,bottom-h2), androidx.compose.ui.geometry.Size(barW,h2), androidx.compose.ui.geometry.CornerRadius(5f))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEach { Text(it, color = Muted, fontSize = 9.sp) }
    }
}

@Composable
private fun RivalryLineChart(one: List<Int>, two: List<Int>) {
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val max = (one + two).maxOrNull()?.toFloat()?.coerceAtLeast(1f) ?: 1f
        fun point(i:Int,v:Int)=Offset(size.width*i/(one.size-1), size.height-8f-(size.height-18f)*v/max)
        for(i in 0 until one.lastIndex) {
            drawLine(Color(0xFF28E45D),point(i,one[i]),point(i+1,one[i+1]),4f,cap=StrokeCap.Round)
            drawLine(Color(0xFFFF4A50),point(i,two[i]),point(i+1,two[i+1]),4f,cap=StrokeCap.Round)
        }
        one.forEachIndexed { i,v -> drawCircle(Color(0xFF28E45D),5f,point(i,v)) }
        two.forEachIndexed { i,v -> drawCircle(Color(0xFFFF4A50),5f,point(i,v)) }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(label, color = Cream, fontSize = 11.sp)
    }
}

@Composable
private fun NeonPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().shadow(12.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF06271C)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.55f))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = {
            Text(title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            content()
        })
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
    var expandedDate by remember { mutableStateOf<String?>(null) }
    val grouped = archive.frames.sortedByDescending { it.completedAtMillis }.groupBy {
        Instant.ofEpochMilli(it.completedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    Column(Modifier.fillMaxSize()) {
        Text("HISTORY", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        if (grouped.isEmpty()) {
            Text("Completed frames will appear here.", color = Muted, modifier = Modifier.padding(top = 12.dp))
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            grouped.forEach { (date, frames) ->
                val dateKey = date.toString()
                val expanded = expandedDate == dateKey
                val sh = frames.count { it.winner == PlayerId.ONE }
                val na = frames.count { it.winner == PlayerId.TWO }
                item(key = dateKey) {
                    Card(
                        Modifier.fillMaxWidth().border(1.dp, Gold.copy(alpha=.55f), RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF104832)),
                        onClick = { expandedDate = if (expanded) null else dateKey }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("▦", color = Gold, fontSize = 22.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(date.format(DateTimeFormatter.ofPattern("dd MMM yyyy")), color = Cream, fontWeight = FontWeight.Bold)
                                Text("${frames.size} frame(s)", color = Muted, fontSize = 11.sp)
                            }
                            Text("$sh  -  $na", color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
                            Text(if(expanded) "⌃" else "⌄", color = Gold, fontSize = 22.sp)
                        }
                    }
                }
                if (expanded) {
                    items(frames.sortedBy { it.frameNumber }, key = { "frame-${dateKey}-${it.frameNumber}" }) { frame ->
                        val shoaibFouls = frame.events.count { it.startsWith("Foul:") && it.contains("points to Naeem") }
                        val naeemFouls = frame.events.count { it.startsWith("Foul:") && it.contains("points to Shoaib") }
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
            Text(icon, color = accent, fontSize = 26.sp)
            Text(label, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(value, color = accent, fontSize = 42.sp, fontWeight = FontWeight.Black)
            Text(subtitle, color = Muted, fontSize = 10.sp)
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

package com.ustaad.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.Room
import com.ustaad.app.data.*
import com.ustaad.app.domain.*
import com.ustaad.app.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

private enum class Destination(val label: String, val glyph: String) {
    SCOREBOARD("Scoreboard", "♟"), RIVALRY("The Rivalry", "⚔"), HISTORY("History", "▤"), RECORDS("Records", "♛")
}
private enum class Screen { SPLASH, DASHBOARD, RECOVERY, SCOREBOARD, FOUL, FRAME_COMPLETE, SUMMARY, STATISTICS, RIVALRY, HISTORY, BREAK_DETAILS, ANALYTICS, SETTINGS, ACTIONS }
private data class SavedResult(val id: String, val winner: String, val score: String, val date: String, val highestBreak: Int = 0, val shoaibFrames: Int = 0, val naeemFrames: Int = 0, val shoaibHighestBreak: Int = 0, val naeemHighestBreak: Int = 0, val shoaibAverageBreak: Double = 0.0, val naeemAverageBreak: Double = 0.0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = Room.databaseBuilder(applicationContext, UstaadDatabase::class.java, "ustaad-v2.db").addMigrations(UstaadDatabase.MIGRATION_1_2, UstaadDatabase.MIGRATION_2_3, UstaadDatabase.MIGRATION_3_4).build()
        setContent { UstaadTheme { UstaadApp(database) } }
    }
}

@Composable
private fun UstaadApp(database: UstaadDatabase) {
    var screen by remember { mutableStateOf(Screen.SPLASH) }
    var destination by remember { mutableStateOf(Destination.SCOREBOARD) }
    var state by remember { mutableStateOf(ScoringState()) }
    var undoStack by remember { mutableStateOf(listOf<ScoringState>()) }
    var foulValue by remember { mutableIntStateOf(4) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(listOf<SavedResult>()) }
    var selectedEvents by remember { mutableStateOf(listOf<MatchEventEntity>()) }
    var selectedFrames by remember { mutableStateOf(listOf<FrameEntity>()) }
    var matchId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var matchStartedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var hasActiveMatch by remember { mutableStateOf(false) }
    var recoveryRequired by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val persistenceMutex = remember { Mutex() }

    LaunchedEffect(Unit) {
        val saved = database.ustaadDao().activeMatch()
        if (saved != null) {
            matchId = saved.id
            matchStartedAt = saved.startedAt
            hasActiveMatch = true
            val restored = runCatching {
                ScoringSnapshotCodec.decode(saved.snapshot) to ScoringSnapshotCodec.decodeStack(saved.undoSnapshot)
            }
            restored.onSuccess { (restoredState, restoredUndo) ->
                state = restoredState
                undoStack = restoredUndo
                recoveryRequired = false
                screen = Screen.SCOREBOARD
            }.onFailure {
                // Preserve the original Room row. Never replace an unreadable active match with blank state.
                recoveryRequired = true
                screen = Screen.RECOVERY
            }
        } else screen = Screen.DASHBOARD
        history = database.ustaadDao().completedMatches().map { match ->
            val events = database.ustaadDao().eventsForMatch(match.id).map { ScoringEvent(it.player, it.type, it.value, it.frameNumber, it.timestamp, it.frameId) }
            SavedResult(match.id, match.winner ?: "Unknown", "${match.shoaibFrames} – ${match.naeemFrames}", java.time.Instant.ofEpochMilli(match.completedAt ?: match.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString(), match.highestBreak, match.shoaibFrames, match.naeemFrames, match.shoaibHighestBreak, match.naeemHighestBreak, averageBreak(events, "Shoaib"), averageBreak(events, "Naeem"))
        }
    }

    fun startNewMatch() {
        val initialState = ScoringState()
        val newMatchId = UUID.randomUUID().toString()
        val newStartedAt = System.currentTimeMillis()
        state = initialState
        undoStack = emptyList()
        matchId = newMatchId
        matchStartedAt = newStartedAt
        hasActiveMatch = true
        scope.launch {
            persistenceMutex.withLock {
                val initialMatch = MatchEntity(newMatchId, newStartedAt, null, 0, 0, null, "ACTIVE", 0, ScoringSnapshotCodec.encode(initialState))
                database.ustaadDao().persistMatchState(initialMatch, emptyList())
            }
        }
        screen = Screen.SCOREBOARD
    }

    fun commit(next: ScoringState) {
        val previousState = state
        undoStack = undoStack + state
        state = next
        if (next.frameComplete) screen = Screen.FRAME_COMPLETE
        val match = MatchEntity(matchId, matchStartedAt, null, next.shoaibFrames, next.naeemFrames, null, "ACTIVE", maxOf(next.shoaibHighestBreak, next.naeemHighestBreak), ScoringSnapshotCodec.encode(next), next.shoaibHighestBreak, next.naeemHighestBreak, ScoringSnapshotCodec.encodeStack(undoStack))
        val events = next.events.mapIndexed { index, event ->
            MatchEventEntity("${matchId}-${index}", matchId, event.frame, event.frameId, index + 1, event.player, event.kind, event.value, event.timestamp)
        }
        val frame = if (!previousState.frameComplete && next.frameComplete) {
            FrameEntity(next.frameId, matchId, next.frameNumber, next.shoaibScore, next.naeemScore, if (next.shoaibScore > next.naeemScore) "Shoaib" else "Naeem", System.currentTimeMillis(), maxOf(next.frameShoaibHighestBreak, next.frameNaeemHighestBreak))
        } else null
        scope.launch { persistenceMutex.withLock { database.ustaadDao().persistMatchState(match, events, frameToSave = frame) } }
    }
    fun undo() {
        val previous = undoStack.lastOrNull() ?: return
        val undoneState = state
        undoStack = undoStack.dropLast(1)
        state = previous
        val match = MatchEntity(matchId, matchStartedAt, null, previous.shoaibFrames, previous.naeemFrames, null, "ACTIVE", maxOf(previous.shoaibHighestBreak, previous.naeemHighestBreak), ScoringSnapshotCodec.encode(previous), previous.shoaibHighestBreak, previous.naeemHighestBreak, ScoringSnapshotCodec.encodeStack(undoStack))
        val events = previous.events.mapIndexed { index, event ->
            MatchEventEntity("${matchId}-${index}", matchId, event.frame, event.frameId, index + 1, event.player, event.kind, event.value, event.timestamp)
        }
        val deleteFrameId = if (undoneState.frameComplete && !previous.frameComplete) undoneState.frameId else null
        scope.launch { persistenceMutex.withLock { database.ustaadDao().persistMatchState(match, events, frameToDeleteId = deleteFrameId) } }
    }

    Surface(Modifier.fillMaxSize(), color = Baize) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B3427), Baize, Color(0xFF03150F))))) {
            if (screen != Screen.DASHBOARD && screen != Screen.SPLASH) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("USTAAD", color = Champagne, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Spacer(Modifier.weight(1f))
                    Text("♛", color = Gold, fontSize = 25.sp)
                    TextButton(onClick = { screen = Screen.ACTIONS }) { Text("⋮", color = Gold, fontSize = 24.sp) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.SPLASH -> Splash(onEnter = { screen = Screen.DASHBOARD })
                    Screen.DASHBOARD -> Dashboard(history, hasActiveMatch, onStart = { if (recoveryRequired) screen = Screen.RECOVERY else if (hasActiveMatch) screen = Screen.SCOREBOARD else startNewMatch() }, onHistory = { screen = Screen.HISTORY }, onNav = { destination = it; screen = when(it){Destination.SCOREBOARD->if (recoveryRequired) Screen.RECOVERY else Screen.SCOREBOARD;Destination.RIVALRY->Screen.RIVALRY;Destination.HISTORY->Screen.HISTORY;Destination.RECORDS->Screen.STATISTICS} }, onSettings = { screen = Screen.SETTINGS })
                    Screen.RECOVERY -> RecoveryScreen(onBack = { screen = Screen.DASHBOARD })
                    Screen.SCOREBOARD -> Scoreboard(state, onPot = { value -> runCatching { commit(ScoringEngine.pot(state, value)) }.onFailure { dialog = it.message } }, onHandover = { runCatching { commit(ScoringEngine.handover(state)) }.onFailure { dialog = it.message } }, onFoul = { screen = Screen.FOUL }, onUndo = { dialog = "UNDO_CONFIRM" }, onActions = { screen = Screen.ACTIONS })
                    Screen.FOUL -> FoulScreen(foulValue, { foulValue = it }, { screen = Screen.SCOREBOARD }, { commit(ScoringEngine.foul(state, foulValue)); screen = Screen.SCOREBOARD })
                    Screen.FRAME_COMPLETE -> FrameComplete(state, onNext = { commit(ScoringEngine.nextFrame(state)); screen = Screen.SCOREBOARD }, onFinish = { screen = Screen.SUMMARY })
                    Screen.SUMMARY -> Summary(state, onSave = { val winner = when { state.shoaibFrames > state.naeemFrames -> "Shoaib"; state.naeemFrames > state.shoaibFrames -> "Naeem"; else -> "Draw" }; val score = "${state.shoaibFrames} – ${state.naeemFrames}"; history = listOf(SavedResult(matchId, winner, score, java.time.LocalDate.now().toString(), maxOf(state.shoaibHighestBreak,state.naeemHighestBreak), state.shoaibFrames, state.naeemFrames, state.shoaibHighestBreak, state.naeemHighestBreak, averageBreak(state.events, "Shoaib"), averageBreak(state.events, "Naeem"))) + history; val finalState = state; val finalUndoStack = undoStack; val finalMatchId = matchId; val finalStartedAt = matchStartedAt; scope.launch { persistenceMutex.withLock { val completed = MatchEntity(finalMatchId, finalStartedAt, System.currentTimeMillis(), finalState.shoaibFrames, finalState.naeemFrames, winner, "COMPLETE", maxOf(finalState.shoaibHighestBreak,finalState.naeemHighestBreak), ScoringSnapshotCodec.encode(finalState), finalState.shoaibHighestBreak, finalState.naeemHighestBreak, ScoringSnapshotCodec.encodeStack(finalUndoStack)); val completedEvents = finalState.events.mapIndexed { index, event -> MatchEventEntity("${finalMatchId}-${index}", finalMatchId, event.frame, event.frameId, index + 1, event.player, event.kind, event.value, event.timestamp) }; database.ustaadDao().persistMatchState(completed, completedEvents) } }; hasActiveMatch = false; screen = Screen.DASHBOARD }, onBack = { screen = Screen.DASHBOARD })
                    Screen.STATISTICS -> Statistics(state, history, onRivalry = { screen = Screen.RIVALRY }, onAnalytics = { screen = Screen.ANALYTICS })
                    Screen.RIVALRY -> Rivalry(state, history, onBack = { screen = Screen.DASHBOARD })
                    Screen.HISTORY -> History(history, onOpen = { result -> scope.launch { selectedEvents = database.ustaadDao().eventsForMatch(result.id); selectedFrames = database.ustaadDao().framesForMatch(result.id); screen = Screen.BREAK_DETAILS } }, onBack = { screen = Screen.DASHBOARD })
                    Screen.BREAK_DETAILS -> EventDetails(selectedEvents, selectedFrames, onBack = { screen = Screen.HISTORY })
                    Screen.ANALYTICS -> Analytics(state, history, onBack = { screen = Screen.DASHBOARD })
                    Screen.SETTINGS -> Settings(onBack = { screen = Screen.DASHBOARD })
                    Screen.ACTIONS -> Actions(onResume = { screen = Screen.SCOREBOARD }, onPause = { dialog = "PAUSE_MENU" }, onSave = { dialog = "SAVE_EXIT_CONFIRM" }, onEnd = { dialog = "END_MATCH_CONFIRM" }, onUndo = { dialog = "UNDO_CONFIRM" }, onSettings = { screen = Screen.SETTINGS }, onStats = { dialog = "MATCH_STATS_QUICK" }, onBreakDetails = { dialog = "BREAK_DETAILS_QUICK" })
                }
            }
            if (screen !in listOf(Screen.SPLASH, Screen.DASHBOARD, Screen.RECOVERY, Screen.FOUL, Screen.FRAME_COMPLETE, Screen.SUMMARY, Screen.ACTIONS, Screen.BREAK_DETAILS)) {
                BottomNavigation(destination) { destination = it; screen = when(it){Destination.SCOREBOARD->Screen.SCOREBOARD;Destination.RIVALRY->Screen.RIVALRY;Destination.HISTORY->Screen.HISTORY;Destination.RECORDS->Screen.STATISTICS} }
            }
        }
    }
    if (dialog == "MATCH_STATS_QUICK") AlertDialog(
        onDismissRequest = { dialog = null }, containerColor = DeepGreen,
        title = { Text("MATCH STATISTICS", color = Champagne) },
        text = { Text("Frames won: Shoaib ${state.shoaibFrames} • Naeem ${state.naeemFrames}\nHighest break: Shoaib ${state.shoaibHighestBreak} • Naeem ${state.naeemHighestBreak}", color = Ivory) },
        confirmButton = { TextButton(onClick = { dialog = null }) { Text("CLOSE", color = Gold) } }
    ) else if (dialog == "BREAK_DETAILS_QUICK") AlertDialog(
        onDismissRequest = { dialog = null }, containerColor = DeepGreen,
        title = { Text("BREAK DETAILS", color = Champagne) },
        text = { Text("Current break: ${state.currentBreak}\nScoring events recorded: ${state.events.count { it.kind == "POT" }}", color = Ivory) },
        confirmButton = { TextButton(onClick = { dialog = null }) { Text("CLOSE", color = Gold) } }
    ) else if (dialog == "UNDO_CONFIRM") AlertDialog(
        onDismissRequest = { dialog = null }, containerColor = DeepGreen,
        title = { Text("UNDO LAST ACTION?", color = Champagne) },
        text = { Text("This will reverse the most recent scoring action.", color = Ivory) },
        confirmButton = { TextButton(onClick = { undo(); dialog = null }) { Text("UNDO", color = Gold) } },
        dismissButton = { TextButton(onClick = { dialog = null }) { Text("CANCEL", color = Muted) } }
    ) else if (dialog == "SAVE_EXIT_CONFIRM") AlertDialog(
        onDismissRequest = { dialog = null }, containerColor = DeepGreen,
        title = { Text("SAVE AND EXIT?", color = Champagne) },
        text = { Text("Your current match will be saved so you can resume it later.", color = Ivory) },
        confirmButton = { TextButton(onClick = {
            val savedState = state; val savedUndo = undoStack; val savedId = matchId; val savedStartedAt = matchStartedAt; scope.launch { persistenceMutex.withLock { val savedMatch = MatchEntity(savedId, savedStartedAt, null, savedState.shoaibFrames, savedState.naeemFrames, null, "ACTIVE", maxOf(savedState.shoaibHighestBreak,savedState.naeemHighestBreak), ScoringSnapshotCodec.encode(savedState), savedState.shoaibHighestBreak, savedState.naeemHighestBreak, ScoringSnapshotCodec.encodeStack(savedUndo)); val savedEvents = savedState.events.mapIndexed { index, event -> MatchEventEntity("${savedId}-${index}", savedId, event.frame, event.frameId, index + 1, event.player, event.kind, event.value, event.timestamp) }; database.ustaadDao().persistMatchState(savedMatch, savedEvents) } }
            dialog = null; screen = Screen.DASHBOARD
        }) { Text("SAVE & EXIT", color = Gold) } },
        dismissButton = { TextButton(onClick = { dialog = null }) { Text("CANCEL", color = Muted) } }
    ) else if (dialog == "END_MATCH_CONFIRM") AlertDialog(
        onDismissRequest = { dialog = null },
        containerColor = DeepGreen,
        title = { Text("END MATCH?", color = Champagne) },
        text = { Text("Finish and save this match?", color = Ivory) },
        confirmButton = { TextButton(onClick = {
            val endedState = ScoringEngine.endMatch(state)
            state = endedState
            val finalUndo = undoStack; val finalId = matchId; val finalStarted = matchStartedAt
            val winner = when { endedState.shoaibFrames > endedState.naeemFrames -> "Shoaib"; endedState.naeemFrames > endedState.shoaibFrames -> "Naeem"; else -> "Draw" }
            scope.launch { persistenceMutex.withLock { val completed = MatchEntity(finalId, finalStarted, System.currentTimeMillis(), endedState.shoaibFrames, endedState.naeemFrames, winner, "COMPLETE", maxOf(endedState.shoaibHighestBreak, endedState.naeemHighestBreak), ScoringSnapshotCodec.encode(endedState), endedState.shoaibHighestBreak, endedState.naeemHighestBreak, ScoringSnapshotCodec.encodeStack(finalUndo)); val completedEvents = endedState.events.mapIndexed { index, event -> MatchEventEntity("${finalId}-${index}", finalId, event.frame, event.frameId, index + 1, event.player, event.kind, event.value, event.timestamp) }; database.ustaadDao().persistMatchState(completed, completedEvents) } }
            dialog = null
            hasActiveMatch = false
            screen = Screen.SUMMARY
        }) { Text("END MATCH", color = Gold) } },
        dismissButton = { TextButton(onClick = { dialog = null }) { Text("CANCEL", color = Muted) } }
    ) else if (dialog == "PAUSE_MENU") AlertDialog(
        onDismissRequest = { dialog = null }, containerColor = DeepGreen,
        title = { Text("PAUSE MENU", color = Champagne) },
        text = { Text("Your match is paused. Resume or save and exit.", color = Ivory) },
        confirmButton = { TextButton(onClick = { dialog = null; screen = Screen.SCOREBOARD }) { Text("RESUME", color = Gold) } },
        dismissButton = { TextButton(onClick = { dialog = "SAVE_EXIT_CONFIRM" }) { Text("SAVE & EXIT", color = Gold) } }
    ) else if (dialog != null) AlertDialog(
        onDismissRequest = { dialog = null },
        containerColor = DeepGreen,
        title = { Text("USTAAD", color = Champagne) },
        text = { Text(dialog.orEmpty(), color = Ivory) },
        confirmButton = { TextButton(onClick = { dialog = null }) { Text("CLOSE", color = Gold) } }
    )
}

private fun averageBreak(events: List<ScoringEvent>, player: String): Double {
    var active: String? = null
    var current = 0
    var total = 0
    var visits = 0
    fun finish() {
        if (active == player && current > 0) { total += current; visits += 1 }
        current = 0
        active = null
    }
    events.forEach { event ->
        if (event.kind == "POT") {
            if (active != null && active != event.player) finish()
            active = event.player
            current += event.value
        } else if (event.player == active && event.kind in setOf("HANDOVER", "FOUL", "FRAME_WIN")) finish()
    }
    finish()
    return if (visits == 0) 0.0 else total.toDouble() / visits
}

@Composable
private fun RecoveryScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("MATCH RECOVERY", color = Champagne, fontSize = 25.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(18.dp))
        Text("USTAAD found a saved match but could not read its scoring snapshot. Your saved match has been preserved and has not been reset. Do not start a replacement match until the saved data has been recovered.", color = Ivory, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        GoldButton("BACK TO HOME", Modifier.fillMaxWidth(), onBack)
    }
}

@Composable
private fun Splash(onEnter: () -> Unit) {
    val context = LocalContext.current
    val wreathId = remember { context.resources.getIdentifier("ustaad_wreath", "drawable", context.packageName) }
    val cuesId = remember { context.resources.getIdentifier("snooker_cues", "drawable", context.packageName) }
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.weight(1f))
        BrandTitle("Snooker Scoring")
        if (wreathId != 0) Image(painterResource(wreathId), contentDescription = "Gold feather wreath", contentScale = ContentScale.Fit, modifier = Modifier.width(230.dp).height(112.dp))
        Spacer(Modifier.height(26.dp))
        Text("●  ●  ●", color = Color(0xFFC52A32), fontSize = 34.sp, letterSpacing = 8.sp)
        if (cuesId != 0) Image(painterResource(cuesId), contentDescription = "Snooker cues", contentScale = ContentScale.Fit, modifier = Modifier.width(210.dp).height(70.dp))
        Text("A PREMIUM MATCH SCORING EXPERIENCE", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.weight(1f))
        GoldButton("ENTER USTAAD", Modifier.fillMaxWidth(), onEnter)
    }
}
@Composable
private fun BrandTitle(subtitle: String? = null) {
    val context = LocalContext.current
    val logoId = remember { context.resources.getIdentifier("ustaad_logo", "drawable", context.packageName) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (logoId != 0) {
            Image(painterResource(logoId), contentDescription = "USTAAD logo", contentScale = ContentScale.Fit, modifier = Modifier.width(210.dp).height(78.dp))
        } else {
            Image(painter = painterResource(R.drawable.ustaad_crown), contentDescription = "USTAAD crown", modifier = Modifier.width(52.dp).height(34.dp))
            Text("USTAAD", color = Champagne, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
        }
        if (subtitle != null) Text(subtitle.uppercase(), color = Gold, fontSize = 10.sp, letterSpacing = 2.sp)
    }
}
@Composable
private fun GoldButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.shadow(7.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Brush.verticalGradient(listOf(Color(0xFF80622D), Color(0xFF352817)))).border(1.dp, Gold, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 15.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Champagne, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, textAlign = TextAlign.Center)
    }
}
@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Color(0xFF164633), Color(0xFF09291F)))).border(1.dp, Color(0xFF9C7B40), RoundedCornerShape(20.dp)).padding(14.dp), content = content)
}
@Composable
private fun PlayerCard(name: String, score: Int, highest: Int, active: Boolean, modifier: Modifier = Modifier) {
    Panel(modifier = modifier.border(if(active) 1.5.dp else 0.dp, if(active) Color(0xFF69C98A) else Color.Transparent, RoundedCornerShape(20.dp))) {
        Image(
            painter = painterResource(if (name == "Shoaib") R.drawable.player_shoaib else R.drawable.player_naeem),
            contentDescription = "$name avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(66.dp).clip(CircleShape).border(1.5.dp, Gold, CircleShape)
        )
        Text(name, color = Ivory, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(score.toString(), color = Champagne, fontSize = 38.sp, fontWeight = FontWeight.Bold)
        Text("HIGHEST BREAK  $highest", color = Muted, fontSize = 10.sp)
        if (active) Text("AT THE TABLE", color = Color(0xFF79D89A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}
@Composable
private fun Dashboard(history: List<SavedResult>, hasActiveMatch: Boolean, onStart: () -> Unit, onHistory: () -> Unit, onNav: (Destination) -> Unit, onSettings: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, contentPadding = PaddingValues(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { BrandTitle("Snooker Scoring"); Spacer(Modifier.weight(1f)); TextButton(onClick = onSettings) { Text("⚙", color = Gold, fontSize = 25.sp) } } }
        item { GoldButton(if (hasActiveMatch) "▶   RESUME MATCH" else "▶   START MATCH", Modifier.fillMaxWidth().height(62.dp), onStart) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { GoldButton("▤  MATCH HISTORY", Modifier.weight(1f), { onNav(Destination.HISTORY) }); GoldButton("▥  RECORDS", Modifier.weight(1f), { onNav(Destination.RECORDS) }) } }
        item { GoldButton("⚔   THE RIVALRY", Modifier.fillMaxWidth(), { onNav(Destination.RIVALRY) }) }
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("RECENT MATCHES", color = Gold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); TextButton(onClick = onHistory) { Text("VIEW ALL", color = Champagne) } } }
        if (history.isEmpty()) item { Panel(Modifier.fillMaxWidth()) { Text("Your match history will appear here.", color = Muted) } }
        items(history) { result -> MatchHistoryCard(result) }
    }
}
@Composable
private fun Setup(onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BrandTitle("New Match")
        Spacer(Modifier.height(36.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayerCard("Shoaib", 0, 0, true, Modifier.weight(1f))
            Text("VS", color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
            PlayerCard("Naeem", 0, 0, false, Modifier.weight(1f))
        }
        Spacer(Modifier.height(36.dp))
        GoldButton("▶   START MATCH", Modifier.fillMaxWidth(), onStart)
    }
}
@Composable
private fun Scoreboard(s: ScoringState, onPot: (Int)->Unit, onHandover: ()->Unit, onFoul: ()->Unit, onUndo: ()->Unit, onActions: ()->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("FRAME ${s.frameNumber}", color = Champagne, fontWeight = FontWeight.Bold, fontSize = 18.sp); Spacer(Modifier.weight(1f)); TextButton(onClick = onActions) { Text("ACTIONS  ⋮", color = Gold) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayerCard("Shoaib", s.shoaibScore, s.shoaibHighestBreak, s.activePlayer=="Shoaib", Modifier.weight(1f))
            PlayerCard("Naeem", s.naeemScore, s.naeemHighestBreak, s.activePlayer=="Naeem", Modifier.weight(1f))
        }
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("CURRENT BREAK", color = Muted, fontSize = 10.sp); Text(s.currentBreak.toString(), color = Champagne, fontSize = 32.sp, fontWeight = FontWeight.Bold) }
                Column(horizontalAlignment = Alignment.End) { Text("AT THE TABLE", color = Muted, fontSize = 10.sp); Text(s.activePlayer.uppercase(), color = Color(0xFF8DE0A7), fontWeight = FontWeight.Bold) }
            }
        }
        Text("POT A BALL", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { BallButton(1, Color(0xFFC91E2B), Modifier.weight(1f), onPot); BallButton(2, Color(0xFFF1D32E), Modifier.weight(1f), onPot); BallButton(3, Color(0xFF239A51), Modifier.weight(1f), onPot); BallButton(4, Color(0xFF87502B), Modifier.weight(1f), onPot) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { BallButton(5, Color(0xFF176AC6), Modifier.weight(1f), onPot); BallButton(6, Color(0xFFD76D9B), Modifier.weight(1f), onPot); BallButton(7, Color(0xFF161A19), Modifier.weight(1f), onPot); CueBallButton(Modifier.weight(1f), onHandover) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GoldButton("↶  UNDO", Modifier.weight(1f), onUndo)
            GoldButton("FOUL", Modifier.weight(1f), onFoul)
        }
        Text("Tap the white cue ball to end your visit and pass the table.", color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
@Composable
private fun BallButton(value: Int, colour: Color, modifier: Modifier, onPot: (Int)->Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val settings = remember { context.getSharedPreferences("ustaad_settings", android.content.Context.MODE_PRIVATE) }
    val ballName = when (value) { 1 -> "ball_red"; 2 -> "ball_yellow"; 3 -> "ball_green"; 4 -> "ball_brown"; 5 -> "ball_blue"; 6 -> "ball_pink"; else -> "ball_black" }
    val imageId = remember(value) { context.resources.getIdentifier(ballName, "drawable", context.packageName) }
    Column(modifier.padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(3.dp).shadow(7.dp, CircleShape).clip(CircleShape).border(1.dp, Champagne, CircleShape).clickable { if (settings.getBoolean("vibration_enabled", true)) haptic.performHapticFeedback(HapticFeedbackType.LongPress); onPot(value) }, contentAlignment = Alignment.Center) {
            if (imageId != 0) {
                Image(painterResource(imageId), contentDescription = "Pot ${value}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.White.copy(alpha=.85f), colour.copy(alpha=.9f), colour, colour.copy(alpha=.55f))), CircleShape), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Color.White.copy(alpha=.48f), radius=size.minDimension*.12f, center=Offset(size.width*.32f,size.height*.24f))
                        drawCircle(Color.Black.copy(alpha=.20f), radius=size.minDimension*.48f, style=Stroke(width=size.minDimension*.025f), center=Offset(size.width*.5f,size.height*.5f))
                    }
                    Text(value.toString(), color = if(value==2 || value==6) Color(0xFF172018) else Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
@Composable
private fun CueBallButton(modifier: Modifier, onClick: ()->Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val settings = remember { context.getSharedPreferences("ustaad_settings", android.content.Context.MODE_PRIVATE) }
    val imageId = remember { context.resources.getIdentifier("ball_white", "drawable", context.packageName) }
    Column(modifier.padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(3.dp).shadow(8.dp, CircleShape).clip(CircleShape).border(1.dp, Champagne, CircleShape).clickable { if (settings.getBoolean("vibration_enabled", true)) haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }, contentAlignment = Alignment.Center) {
            if (imageId != 0) Image(painterResource(imageId), contentDescription = "End visit", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            else {
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.White, Color(0xFFF2EEDC), Color(0xFFB7B7AD)), radius = 400f), CircleShape))
                Canvas(Modifier.fillMaxSize()) { drawCircle(Color.White.copy(alpha=.8f), radius=size.minDimension*.13f, center=Offset(size.width*.32f,size.height*.24f)) }
            }
            Text("↪", color = Color(0xFF344238), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("PASS", color = Muted, fontSize = 9.sp)
    }
}
@Composable
private fun FoulScreen(value: Int, onSelect: (Int)->Unit, onCancel: ()->Unit, onConfirm: ()->Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("FOUL", color = Champagne, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("SELECT PENALTY", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(25.dp))
        listOf(4,5,6,7).chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { row.forEach { v -> FilterChip(selected = value==v, onClick = { onSelect(v) }, label = { Text(v.toString(), fontSize = 24.sp, modifier = Modifier.padding(12.dp)) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Gold, selectedLabelColor = Baize) ) } } }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { GoldButton("CANCEL", Modifier.weight(1f), onCancel); GoldButton("CONFIRM", Modifier.weight(1f), onConfirm) }
    }
}
@Composable
private fun FrameComplete(s: ScoringState, onNext: ()->Unit, onFinish: ()->Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("🏆", fontSize = 64.sp); Text("FRAME COMPLETE", color = Champagne, fontSize = 25.sp, fontWeight = FontWeight.Black)
        Text(when { s.shoaibScore > s.naeemScore -> "SHOAIB WINS THE FRAME"; s.naeemScore > s.shoaibScore -> "NAEEM WINS THE FRAME"; else -> "FRAME TIED" }, color = Gold, fontWeight = FontWeight.Bold)
        Text("${s.shoaibScore}  –  ${s.naeemScore}", color = Ivory, fontSize = 42.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp)); GoldButton("NEXT FRAME", Modifier.fillMaxWidth(), onNext); TextButton(onClick = onFinish) { Text("FINISH MATCH", color = Gold) }
    }
}
@Composable
private fun Summary(s: ScoringState, onSave: ()->Unit, onBack: ()->Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("MATCH SUMMARY", color = Champagne, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(when { s.shoaibFrames > s.naeemFrames -> "SHOAIB WINS"; s.naeemFrames > s.shoaibFrames -> "NAEEM WINS"; else -> "MATCH DRAWN" }, color = Gold, fontSize = 24.sp)
        Text("${s.shoaibFrames}  –  ${s.naeemFrames}", color = Ivory, fontSize = 44.sp, fontWeight = FontWeight.Bold)
        Text("HIGHEST BREAK  ${maxOf(s.shoaibHighestBreak,s.naeemHighestBreak)}", color = Muted)
        Text("AVERAGE BREAK  SHOAIB ${String.format("%.1f", averageBreak(s.events, "Shoaib"))}  •  NAEEM ${String.format("%.1f", averageBreak(s.events, "Naeem"))}", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(24.dp)); GoldButton("SAVE MATCH", Modifier.fillMaxWidth(), onSave); TextButton(onClick = onBack) { Text("BACK", color = Gold) }
    }
}
@Composable
private fun MatchHistoryCard(result: SavedResult, onClick: ()->Unit = {}) {
    Panel(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🏆", fontSize = 24.sp); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text("${result.winner} WON", color = Champagne, fontWeight = FontWeight.Bold); Text(result.date, color = Muted, fontSize = 11.sp) }
            Text(result.score, color = Ivory, fontSize = 24.sp, fontWeight = FontWeight.Bold); Text("  ›", color = Gold, fontSize = 25.sp)
        }
    }
}
@Composable
private fun History(history: List<SavedResult>, onOpen: (SavedResult)->Unit, onBack: ()->Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) { Text("MATCH HISTORY", color = Champagne, fontSize = 24.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(12.dp)); if(history.isEmpty()) Text("Completed matches will appear here.", color = Muted) else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) { items(history) { result -> MatchHistoryCard(result) { onOpen(result) } } } }
}
@Composable
private fun Statistics(s: ScoringState, history: List<SavedResult>, onRivalry: ()->Unit, onAnalytics: ()->Unit) {
    val shoaibFrames = history.sumOf { it.shoaibFrames }
    val naeemFrames = history.sumOf { it.naeemFrames }
    val highBreak = history.maxOfOrNull { it.highestBreak } ?: maxOf(s.shoaibHighestBreak, s.naeemHighestBreak)
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("RECORDS", color = Champagne, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("SHOAIB FRAMES", shoaibFrames.toString(), Modifier.weight(1f))
            StatCard("NAEEM FRAMES", naeemFrames.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("SHOAIB HIGH", (history.maxOfOrNull { it.shoaibHighestBreak } ?: s.shoaibHighestBreak).toString(), Modifier.weight(1f))
            StatCard("NAEEM HIGH", (history.maxOfOrNull { it.naeemHighestBreak } ?: s.naeemHighestBreak).toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("SHOAIB AVG", String.format("%.1f", history.map { it.shoaibAverageBreak }.filter { it > 0 }.average().takeIf { it.isFinite() } ?: 0.0), Modifier.weight(1f))
            StatCard("NAEEM AVG", String.format("%.1f", history.map { it.naeemAverageBreak }.filter { it > 0 }.average().takeIf { it.isFinite() } ?: 0.0), Modifier.weight(1f))
        }
        Panel(Modifier.fillMaxWidth()) {
            Text("FRAME WINS  •  ${history.size} MATCHES", color = Gold, fontWeight = FontWeight.Bold)
            val total = (shoaibFrames + naeemFrames).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF23372D))) {
                Box(Modifier.weight(shoaibFrames.toFloat().coerceAtLeast(.01f)).fillMaxHeight().background(Gold))
                Box(Modifier.weight(naeemFrames.toFloat().coerceAtLeast(.01f)).fillMaxHeight().background(Color(0xFF668F79)))
            }
            Text("Shoaib ${shoaibFrames}     Naeem ${naeemFrames}", color = Muted, fontSize = 11.sp)
        }
        GoldButton("THE RIVALRY", Modifier.fillMaxWidth(), onRivalry)
        GoldButton("PLAYER ANALYTICS", Modifier.fillMaxWidth(), onAnalytics)
    }
}
@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Panel(modifier) { Text(label, color = Muted, fontSize = 10.sp); Text(value, color = Champagne, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
}
@Composable
private fun Rivalry(s: ScoringState, history: List<SavedResult>, onBack: ()->Unit) {
    val shoaibFrames = history.sumOf { it.shoaibFrames }
    val naeemFrames = history.sumOf { it.naeemFrames }
    val shoaibWins = history.count { it.winner == "Shoaib" }
    val naeemWins = history.count { it.winner == "Naeem" }
    val totalMatches = history.size.coerceAtLeast(1)
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("THE RIVALRY", color = Champagne, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("SHOAIB WINS", shoaibWins.toString(), Modifier.weight(1f))
            Text("VS", color = Gold, modifier = Modifier.align(Alignment.CenterVertically))
            StatCard("NAEEM WINS", naeemWins.toString(), Modifier.weight(1f))
        }
        Panel(Modifier.fillMaxWidth()) {
            Text("MATCH WIN RATE", color = Gold, fontWeight = FontWeight.Bold)
            Text("Shoaib ${(shoaibWins * 100 / totalMatches)}%     Naeem ${(naeemWins * 100 / totalMatches)}%", color = Ivory)
            Row(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF23372D))) {
                if (shoaibWins > 0) Box(Modifier.weight(shoaibWins.toFloat()).fillMaxHeight().background(Gold))
                if (naeemWins > 0) Box(Modifier.weight(naeemWins.toFloat()).fillMaxHeight().background(Color(0xFF668F79)))
                if (shoaibWins + naeemWins == 0) Box(Modifier.fillMaxSize().background(Color(0xFF23372D)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("SHOAIB FRAMES", shoaibFrames.toString(), Modifier.weight(1f))
            StatCard("NAEEM FRAMES", naeemFrames.toString(), Modifier.weight(1f))
        }
        StatCard("MATCHES PLAYED", history.size.toString(), Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("SHOAIB AVG", String.format("%.1f", history.map { it.shoaibAverageBreak }.filter { it > 0 }.average().takeIf { it.isFinite() } ?: 0.0), Modifier.weight(1f))
            StatCard("NAEEM AVG", String.format("%.1f", history.map { it.naeemAverageBreak }.filter { it > 0 }.average().takeIf { it.isFinite() } ?: 0.0), Modifier.weight(1f))
        }
        StatCard("HIGHEST MATCH BREAK", (history.maxOfOrNull { it.highestBreak } ?: maxOf(s.shoaibHighestBreak,s.naeemHighestBreak)).toString(), Modifier.fillMaxWidth())
    }
}
@Composable
private fun EventDetails(events: List<MatchEventEntity>, frames: List<FrameEntity>, onBack: ()->Unit) {
    val shoaibPoints = events.sumOf { event ->
        when (event.type) {
            "POT" -> if (event.player == "Shoaib") event.value else 0
            "FOUL" -> if (event.player == "Naeem") event.value else 0
            else -> 0
        }
    }
    val naeemPoints = events.sumOf { event ->
        when (event.type) {
            "POT" -> if (event.player == "Naeem") event.value else 0
            "FOUL" -> if (event.player == "Shoaib") event.value else 0
            else -> 0
        }
    }
    val shoaibFouls = events.count { it.type == "FOUL" && it.player == "Shoaib" }
    val naeemFouls = events.count { it.type == "FOUL" && it.player == "Naeem" }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("MATCH DETAILS", color = Champagne, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("SHOAIB POINTS", shoaibPoints.toString(), Modifier.weight(1f))
            StatCard("NAEEM POINTS", naeemPoints.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("SHOAIB FOULS", shoaibFouls.toString(), Modifier.weight(1f))
            StatCard("NAEEM FOULS", naeemFouls.toString(), Modifier.weight(1f))
        }
        Text("FRAME TOTALS", color = Gold, fontWeight = FontWeight.Bold)
        if (frames.isEmpty()) Text("No completed frame totals recorded.", color = Muted)
        frames.forEach { frame ->
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("FRAME ${frame.frameNumber}", color = Gold, fontSize = 10.sp)
                        Text("${frame.winner} won", color = Ivory, fontWeight = FontWeight.Bold)
                    }
                    Text("${frame.shoaibScore}  –  ${frame.naeemScore}", color = Ivory, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        TextButton(onClick = onBack) { Text("BACK TO HISTORY", color = Gold) }
    }
}
@Composable
private fun Analytics(s: ScoringState, history: List<SavedResult>, onBack: ()->Unit) {
    var selected by remember { mutableStateOf("Shoaib") }
    val isShoaib = selected == "Shoaib"
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("PLAYER ANALYTICS", color = Champagne, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Shoaib", "Naeem").forEachIndexed { index, name ->
                SegmentedButton(selected = selected == name, onClick = { selected = name }, shape = SegmentedButtonDefaults.itemShape(index, 2)) { Text(name) }
            }
        }
        val framesWon = history.sumOf { if (isShoaib) it.shoaibFrames else it.naeemFrames }
        val highest = history.maxOfOrNull { if (isShoaib) it.shoaibHighestBreak else it.naeemHighestBreak } ?: if (isShoaib) s.shoaibHighestBreak else s.naeemHighestBreak
        val matchesWon = history.count { it.winner == selected }
        StatCard("MATCHES WON", matchesWon.toString(), Modifier.fillMaxWidth())
        StatCard("FRAMES WON", framesWon.toString(), Modifier.fillMaxWidth())
        StatCard("HIGHEST BREAK", highest.toString(), Modifier.fillMaxWidth())
        StatCard("AVERAGE BREAK", String.format("%.1f", history.map { if (isShoaib) it.shoaibAverageBreak else it.naeemAverageBreak }.filter { it > 0 }.average().takeIf { it.isFinite() } ?: 0.0), Modifier.fillMaxWidth())
        Text("Based on completed saved matches.", color = Muted, fontSize = 11.sp)
    }
}
@Composable
private fun Settings(onBack: ()->Unit) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("ustaad_settings", android.content.Context.MODE_PRIVATE) }
    var sound by remember { mutableStateOf(preferences.getBoolean("sound_enabled", true)) }
    var vibration by remember { mutableStateOf(preferences.getBoolean("vibration_enabled", true)) }
    var selectedOption by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SETTINGS", color = Champagne, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Panel(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Sound effects", color = Ivory); Text("Scoring and interface sounds", color = Muted, fontSize = 10.sp) }
                Switch(checked = sound, onCheckedChange = { sound = it; preferences.edit().putBoolean("sound_enabled", it).apply() })
            }
            Divider(color = Gold.copy(alpha=.25f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Vibration", color = Ivory); Text("Haptic feedback on controls", color = Muted, fontSize = 10.sp) }
                Switch(checked = vibration, onCheckedChange = { vibration = it; preferences.edit().putBoolean("vibration_enabled", it).apply() })
            }
        }
        listOf("Appearance", "Data & Storage", "About USTAAD").forEach { item ->
            Panel(Modifier.fillMaxWidth().clickable { selectedOption = item }) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(item, color = Ivory, modifier = Modifier.weight(1f)); Text("›", color = Gold, fontSize = 22.sp) }
            }
        }
    }
    if (selectedOption != null) {
        val description = when (selectedOption) {
            "Appearance" -> "USTAAD uses its approved deep-baize green, champagne-gold and ivory palette. Supplied PNG branding and player portraits can be replaced without changing layouts."
            "Data & Storage" -> "Matches are stored locally in the USTAAD Room database. Active-match snapshots and scoring events are saved for recovery. Android device backup is enabled. The previous app's SharedPreferences records are left untouched while legacy migration is validated."
            else -> "USTAAD Snooker Scoring • Version 2.0.0"
        }
        AlertDialog(onDismissRequest = { selectedOption = null }, containerColor = DeepGreen,
            title = { Text(selectedOption.orEmpty(), color = Champagne) },
            text = { Text(description, color = Ivory) },
            confirmButton = { TextButton(onClick = { selectedOption = null }) { Text("CLOSE", color = Gold) } })
    }
}
@Composable
private fun Actions(onResume: ()->Unit, onPause: ()->Unit, onSave: ()->Unit, onEnd: ()->Unit, onUndo: ()->Unit, onSettings: ()->Unit, onStats: ()->Unit, onBreakDetails: ()->Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MATCH ACTIONS", color = Champagne, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        GoldButton("RESUME MATCH", Modifier.fillMaxWidth(), onResume)
        GoldButton("PAUSE MATCH", Modifier.fillMaxWidth(), onPause)
        GoldButton("SAVE & EXIT", Modifier.fillMaxWidth(), onSave)
        GoldButton("END MATCH", Modifier.fillMaxWidth(), onEnd)
        GoldButton("UNDO LAST ACTION", Modifier.fillMaxWidth(), onUndo)
        GoldButton("MATCH STATISTICS", Modifier.fillMaxWidth(), onStats)
        GoldButton("BREAK DETAILS", Modifier.fillMaxWidth(), onBreakDetails)
        GoldButton("SETTINGS", Modifier.fillMaxWidth(), onSettings)
    }
}
@Composable
private fun BottomNavigation(selected: Destination, onSelect: (Destination)->Unit) {
    Row(Modifier.fillMaxWidth().background(Color(0xFF061B14)).border(1.dp, Color(0xFF806735)).padding(horizontal=5.dp, vertical=8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        Destination.entries.forEach { item ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if(item==selected) Color(0xFF174B35) else Color.Transparent).clickable { onSelect(item) }.padding(vertical=7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(item.glyph, color = if(item==selected) Champagne else Gold, fontSize = 20.sp)
                Text(item.label, color = if(item==selected) Champagne else Muted, fontSize = 9.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

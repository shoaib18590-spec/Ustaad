package com.ustaad.app

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.view.SoundEffectConstants
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ustaad.app.data.BackupRestoreResult
import com.ustaad.app.data.LocalMatchStore
import com.ustaad.app.data.RoomMatchRepository
import com.ustaad.app.domain.*
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Baize = Color(0xFF082D20)
private val CardGreen = Color(0xFF12432F)
private val Gold = Color(0xFFE5BD68)
private val Cream = Color(0xFFFFF5DD)
private val Muted = Color(0xFFB8C8BE)
private val LocalCompactLayout = staticCompositionLocalOf { false }
private val LocalSoundEnabled = staticCompositionLocalOf { false }
private val LocalHapticsEnabled = staticCompositionLocalOf { true }

private enum class AppTab(val label: String) {
    DASHBOARD("Home"), SCOREBOARD("Live"), RIVALRY("Head-to-head"), HISTORY("History"), RECORDS("Records"), SETTINGS("Settings"), MATCH_SUMMARY("Summary"), STATISTICS("Statistics"), PLAYER_ANALYTICS("Players"), BREAK_DETAILS("Breaks"), FRAME_COMPLETE("Frame Complete")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val store = LocalMatchStore(applicationContext)
        val roomRepository = RoomMatchRepository(applicationContext)
        // Never run the legacy trial reset during app startup: it clears the entire
        // SharedPreferences file, including genuine match and recovery records.
        setContent { UstaadApp(store, roomRepository) }
    }
}



@Composable
fun UstaadApp(store: LocalMatchStore, roomRepository: RoomMatchRepository) {
    val roomScope = rememberCoroutineScope()
    var roomReady by remember { mutableStateOf(false) }
    var archive by remember { mutableStateOf(store.loadArchive()) }
    var selectedTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var historyMatchToExpand by remember { mutableStateOf<String?>(null) }
    var startingPlayer by remember { mutableStateOf(PlayerId.ONE) }
    var compactLayout by remember { mutableStateOf(store.loadBooleanSetting("compactLayout", false)) }
    var soundEnabled by remember { mutableStateOf(store.loadBooleanSetting("sound", false)) }
    var hapticsEnabled by remember { mutableStateOf(store.loadBooleanSetting("haptics", true)) }
    var session by remember { mutableStateOf(store.loadSession()) }
    LaunchedEffect(Unit) {
        runCatching { roomRepository.reconcile(store) }
        archive = store.loadArchive()
        session = store.loadSession()
        roomReady = true
    }
    var pointsText by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(HeadToHeadFilter.ALL_TIME) }
    var showEndFrame by remember { mutableStateOf(false) }
    var showFoulDecision by remember { mutableStateOf(false) }
    var showRespottedBlackDialog by remember { mutableStateOf(false) }
    var showNewMatchConfirm by remember { mutableStateOf(false) }
    var showEndMatchConfirm by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(900)
        showSplash = false
    }
    var pendingFoul by remember { mutableIntStateOf(4) }
    val state = session.state

    fun update(
        next: MatchSession,
        recordFrameCompletion: Boolean = true,
        removeFrameRecordOnUndo: Boolean = false
    ) {
        val previous = session
        val updatedArchive = FrameArchiveManager.applyTransition(
            archive = archive,
            previous = previous.state,
            next = next.state,
            completedAtMillis = System.currentTimeMillis(),
            recordFrameCompletion = recordFrameCompletion,
            removeFrameRecordOnUndo = removeFrameRecordOnUndo,
            removeMatchRecordOnUndo = previous.state.matchFinished && !next.state.matchFinished
        )
        session = next
        archive = updatedArchive
        store.saveSnapshot(next, updatedArchive)
        roomScope.launch { roomRepository.persist(store) }
    }

    fun updateRules(next: SnookerRulesSession) {
        if (next.state == session.state.snookerRulesState && next.events == session.state.snookerRulesEvents) return
        val previous = session
        if (previous.state.matchFinished) return
        val old = previous.state
        val rules = next.state
        val players = old.players.mapValues { (id, player) ->
            player.copy(
                score = rules.score(id),
                currentBreak = if (!rules.frameFinished && id == rules.activePlayer) rules.currentBreak else 0,
                highestBreak = rules.highestBreak[id] ?: player.highestBreak,
                framesWon = player.framesWon + if (rules.frameFinished && rules.frameWinner == id && !old.frameFinished) 1 else 0
            )
        }
        val event = next.events.lastOrNull()
        val label = event?.let {
            when (it.type) {
                RulesEventType.POT -> "${it.player}: ${if (it.redCount > 1) "${it.redCount} REDS" else it.balls.joinToString { ball -> ball.name }} potted (+${it.points})"
                RulesEventType.FOUL, RulesEventType.MISS -> "${it.foul ?: "FOUL"}: ${it.penalty} penalty points"
                RulesEventType.END_VISIT -> "End visit: ${rules.activePlayer}"
                RulesEventType.COLOUR_NOMINATED -> "Colour on: ${it.balls.firstOrNull()}"
                RulesEventType.FREE_BALL_NOMINATED -> "Free ball: ${it.balls.firstOrNull()}"
            }
        } ?: "Rules scoring updated"
        val updated = old.copy(
            players = players,
            activePlayer = rules.activePlayer,
            frameFinished = rules.frameFinished,
            frameWinner = rules.frameWinner,
            respottedBlack = rules.respottedBlack,
            frameEvents = old.frameEvents + label,
            snookerRulesState = rules,
            snookerRulesEvents = next.events
        )
        update(MatchSession(updated, previous.undo + MatchEvent(label, old)))
        if (rules.frameFinished) selectedTab = AppTab.FRAME_COMPLETE
    }

    fun startRulesScoring() {
        val current = session.state
        if (current.player(PlayerId.ONE).score != 0 || current.player(PlayerId.TWO).score != 0) return
        val rules = SnookerRulesSession(matchId = current.matchId, frameId = current.frameId)
        val updated = current.copy(
            activePlayer = rules.state.activePlayer,
            snookerRulesState = rules.state,
            snookerRulesEvents = emptyList(),
            frameEvents = current.frameEvents + "Ball-by-ball scoring started"
        )
        update(MatchSession(updated, session.undo + MatchEvent("Start ball-by-ball scoring", current)))
    }

    fun beginNewMatch() {
        val fresh = MatchEngine.newMatch(session, startingPlayer)
        session = fresh
        store.saveSnapshot(fresh, archive)
        selectedTab = AppTab.SCOREBOARD
        startRulesScoring()
    }

    fun hasActiveMatch(): Boolean {
        val current = session.state
        return !current.matchFinished && (
            current.frameNumber > 1 ||
            current.player(PlayerId.ONE).score > 0 ||
            current.player(PlayerId.TWO).score > 0 ||
            current.frameEvents.isNotEmpty()
        )
    }

    val clubBackground = painterResource(R.drawable.ustaad_club_background)
    MaterialTheme(colorScheme = darkColorScheme(
        background = Baize, surface = CardGreen, primary = Gold,
        onPrimary = Baize, onBackground = Cream, onSurface = Cream
    )) {
        CompositionLocalProvider(
            LocalCompactLayout provides compactLayout,
            LocalSoundEnabled provides soundEnabled,
            LocalHapticsEnabled provides hapticsEnabled
        ) {
        if (showSplash || !roomReady) {
            SplashScreen()
        } else {
        Box(Modifier.fillMaxSize()) {
            Image(clubBackground, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Column(
            Modifier.fillMaxSize()
                .drawBehind {
                    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x550B3B2B), Color(0x6606291E), Color(0x88031C15))))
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
                    AppTab.DASHBOARD -> DashboardScreen(
                        archive = archive,
                        session = session,
                        startingPlayer = startingPlayer,
                        onStartingPlayerChange = { startingPlayer = it },
                        onNewMatch = {
                            if (hasActiveMatch()) showNewMatchConfirm = true else beginNewMatch()
                        },
                        onResume = { selectedTab = AppTab.SCOREBOARD },
                        onStatistics = { selectedTab = AppTab.STATISTICS },
                        onRecords = { selectedTab = AppTab.RECORDS },
                        onPlayerAnalytics = { selectedTab = AppTab.PLAYER_ANALYTICS },
                        onBreakDetails = { selectedTab = AppTab.BREAK_DETAILS },
                        onHeadToHead = { selectedTab = AppTab.RIVALRY },
                        onHistory = { selectedTab = AppTab.HISTORY },
                        onSettings = { selectedTab = AppTab.SETTINGS }
                    )
                    AppTab.SCOREBOARD -> ScoreboardScreen(
                        session = session,
                        pointsText = pointsText,
                        onPointsChange = { pointsText = it },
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
                        onEndMatch = { showEndMatchConfirm = true },
                        onDashboard = { selectedTab = AppTab.DASHBOARD },
                        onStatistics = { selectedTab = AppTab.STATISTICS },
                        onSaveExit = {
                            roomScope.launch {
                                roomRepository.persist(store)
                                selectedTab = AppTab.DASHBOARD
                            }
                        },
                        onNewFrame = {
                            update(MatchEngine.newFrame(session))
                            startRulesScoring()
                        },
                        onStartRules = { startRulesScoring() },
                        onPotBall = { ball, redCount ->
                            val current = session.state
                            current.snookerRulesState?.let { rules ->
                                updateRules(SnookerRulesEngine.pot(
                                    SnookerRulesSession(rules, current.snookerRulesEvents, matchId = current.matchId, frameId = current.frameId),
                                    setOf(ball),
                                    redCount = redCount
                                ))
                            }
                        },
                        onEndVisit = {
                            val current = session.state
                            current.snookerRulesState?.let { rules ->
                                updateRules(SnookerRulesEngine.endVisit(
                                    SnookerRulesSession(rules, current.snookerRulesEvents, matchId = current.matchId, frameId = current.frameId)
                                ))
                            }
                        },
                        onRulesFoul = { foulType, ballConcerned, declaredBallOnValue, opponentSnookered ->
                            val current = session.state
                            current.snookerRulesState?.let { rules ->
                                val engineSession = SnookerRulesSession(rules, current.snookerRulesEvents, matchId = current.matchId, frameId = current.frameId)
                                updateRules(SnookerRulesEngine.foul(
                                    engineSession, foulType,
                                    ballConcerned = ballConcerned,
                                    declaredBallOnValue = declaredBallOnValue,
                                    opponentSnookered = opponentSnookered
                                ))
                            }
                        },
                        onRulesMiss = { opponentSnookered ->
                            val current = session.state
                            current.snookerRulesState?.let { rules ->
                                updateRules(SnookerRulesEngine.miss(
                                    SnookerRulesSession(rules, current.snookerRulesEvents, matchId = current.matchId, frameId = current.frameId),
                                    foulAndMiss = opponentSnookered,
                                    opponentSnookered = opponentSnookered
                                ))
                            }
                        },
                        onNominateColour = { ball ->
                            val current = session.state
                            current.snookerRulesState?.let { rules ->
                                updateRules(SnookerRulesEngine.nominateColour(
                                    SnookerRulesSession(rules, current.snookerRulesEvents, matchId = current.matchId, frameId = current.frameId), ball
                                ))
                            }
                        },
                        onNominateFreeBall = { ball ->
                            val current = session.state
                            current.snookerRulesState?.let { rules ->
                                updateRules(SnookerRulesEngine.nominateFreeBall(
                                    SnookerRulesSession(rules, current.snookerRulesEvents, matchId = current.matchId, frameId = current.frameId), ball
                                ))
                            }
                        }
                    )
                    AppTab.RIVALRY -> RivalryScreen(archive, period, { period = it }) { matchId -> historyMatchToExpand = matchId; selectedTab = AppTab.HISTORY }
                    AppTab.HISTORY -> HistoryScreen(
                        archive = archive,
                        activeMatchId = session.state.matchId.takeIf { hasActiveMatch() },
                        initialMatchId = historyMatchToExpand,
                        onDeleteMatch = { matchId ->
                            store.deleteMatch(matchId)
                            archive = store.loadArchive()
                            roomScope.launch { roomRepository.persist(store) }
                        }
                    )
                    AppTab.RECORDS -> RecordsScreen(archive) { selectedTab = AppTab.DASHBOARD }
                    AppTab.SETTINGS -> SettingsScreen(
                        store = store,
                        compactLayout = compactLayout,
                        soundEnabled = soundEnabled,
                        onSoundChange = {
                            soundEnabled = it
                            store.saveBooleanSetting("sound", it)
                        },
                        hapticsEnabled = hapticsEnabled,
                        onHapticsChange = {
                            hapticsEnabled = it
                            store.saveBooleanSetting("haptics", it)
                        },
                        onCompactLayoutChange = {
                            compactLayout = it
                            store.saveBooleanSetting("compactLayout", it)
                        },
                        onRestore = {
                            archive = store.loadArchive()
                            session = store.loadSession()
                            compactLayout = store.loadBooleanSetting("compactLayout", false)
                            soundEnabled = store.loadBooleanSetting("sound", false)
                            hapticsEnabled = store.loadBooleanSetting("haptics", true)
                            roomScope.launch { roomRepository.persist(store) }
                            selectedTab = AppTab.DASHBOARD
                        }
                    )
                    AppTab.MATCH_SUMMARY -> MatchSummaryScreen(
                        session = session,
                        archive = archive,
                        onDashboard = { selectedTab = AppTab.DASHBOARD },
                        onNewMatch = { beginNewMatch() }
                    )
                    AppTab.STATISTICS -> StatisticsScreen(archive, session) { selectedTab = AppTab.DASHBOARD }
                    AppTab.PLAYER_ANALYTICS -> PlayerAnalyticsScreen(archive, session) { selectedTab = AppTab.DASHBOARD }
                    AppTab.BREAK_DETAILS -> BreakDetailsScreen(archive, session) { selectedTab = AppTab.DASHBOARD }
                    AppTab.FRAME_COMPLETE -> FrameCompleteScreen(
                        session = session,
                        onNextFrame = {
                            update(MatchEngine.newFrame(session))
                            startRulesScoring()
                            selectedTab = AppTab.SCOREBOARD
                        },
                        onEndMatch = { showEndMatchConfirm = true }
                    )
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
                AppTab.values().filter { it != AppTab.RECORDS && it != AppTab.MATCH_SUMMARY && it != AppTab.STATISTICS && it != AppTab.PLAYER_ANALYTICS && it != AppTab.BREAK_DETAILS && it != AppTab.FRAME_COMPLETE }.forEach { tab ->
                    val active = selectedTab == tab
                    val glow = when(tab) {
                        AppTab.DASHBOARD -> Gold
                        AppTab.SCOREBOARD -> Color(0xFF38F477)
                        AppTab.RIVALRY -> Color(0xFF43D8FF)
                        AppTab.HISTORY -> Gold
                        AppTab.RECORDS -> Color(0xFFD6A5FF)
                        AppTab.SETTINGS -> Color(0xFFC7C7C7)
                        AppTab.MATCH_SUMMARY -> Gold
                        AppTab.STATISTICS -> Gold
                        AppTab.PLAYER_ANALYTICS -> Gold
                        AppTab.BREAK_DETAILS -> Gold
                        AppTab.FRAME_COMPLETE -> Gold
                    }
                    Surface(
                        onClick = { selectedTab = tab },
                        modifier = Modifier.weight(1f)
                            .shadow(if(active) 12.dp else 3.dp, RoundedCornerShape(11.dp))
                            .border(if(active) 2.dp else 1.dp, if(active) glow else Color(0xFFC49A55).copy(alpha=.55f), RoundedCornerShape(11.dp)),
                        shape = RoundedCornerShape(11.dp),
                        color = Color.Transparent
                    ) {
                        val selectedFace = when(tab) {
                            AppTab.DASHBOARD -> listOf(Color(0xFF6A4C18), Color(0xFF49330F), Color(0xFF2E210B))
                            AppTab.SCOREBOARD -> listOf(Color(0xFF0B512E), Color(0xFF073B25), Color(0xFF042719))
                            AppTab.RIVALRY -> listOf(Color(0xFF0B4563), Color(0xFF082F4B), Color(0xFF051F33))
                            AppTab.HISTORY -> listOf(Color(0xFF624A19), Color(0xFF493512), Color(0xFF2E210B))
                            AppTab.RECORDS -> listOf(Color(0xFF503365), Color(0xFF352044), Color(0xFF24142F))
                            AppTab.SETTINGS -> listOf(Color(0xFF414141), Color(0xFF292929), Color(0xFF171717))
                            AppTab.MATCH_SUMMARY -> listOf(Color(0xFF6A4C18), Color(0xFF49330F), Color(0xFF2E210B))
                            AppTab.STATISTICS -> listOf(Color(0xFF0B4563), Color(0xFF082F4B), Color(0xFF051F33))
                            AppTab.PLAYER_ANALYTICS -> listOf(Color(0xFF503365), Color(0xFF352044), Color(0xFF24142F))
                            AppTab.BREAK_DETAILS -> listOf(Color(0xFF624A19), Color(0xFF493512), Color(0xFF2E210B))
                            AppTab.FRAME_COMPLETE -> listOf(Color(0xFF6A4C18), Color(0xFF49330F), Color(0xFF2E210B))
                        }
                        Column(
                            Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(
                                if(active) selectedFace
                                else listOf(Color(0xFFB18A4C).copy(alpha=.30f), Color(0xFF403322), Color(0xFF171A14))
                            )).padding(vertical=8.dp),
                            horizontalAlignment=Alignment.CenterHorizontally
                        ) {
                            Text(when(tab) { AppTab.DASHBOARD -> "⌂"; AppTab.SCOREBOARD -> "●"; AppTab.RIVALRY -> "▥"; AppTab.HISTORY -> "▤"; AppTab.RECORDS -> "♛"; AppTab.SETTINGS -> "⚙"; AppTab.MATCH_SUMMARY -> "✓"; AppTab.STATISTICS -> "▥"; AppTab.PLAYER_ANALYTICS -> "♙"; AppTab.BREAK_DETAILS -> "▤"; AppTab.FRAME_COMPLETE -> "🏆" }, color=if(active) glow else Color(0xFFE3C58A), fontSize=18.sp)
                            Text(tab.label, color=if(active) Cream else Color(0xFFE0C995), fontSize=9.sp, maxLines=1, fontWeight=if(active) FontWeight.Black else FontWeight.Medium)
                        }
                    }
                }
            }
            }
        }
        }
        }
    }

    if (showEndMatchConfirm) {
        AlertDialog(
            onDismissRequest = { showEndMatchConfirm = false },
            title = { Text("End this match?") },
            text = { Text("The current frame will remain recorded as unfinished. Only completed frames count towards the match result.") },
            confirmButton = {
                ArtworkButton(R.drawable.action_confirm, "Confirm end match", {
                    showEndMatchConfirm = false
                    update(MatchEngine.endMatch(session))
                    selectedTab = AppTab.MATCH_SUMMARY
                }, Modifier.width(112.dp))
            },
            dismissButton = {
                ArtworkButton(R.drawable.action_cancel, "Continue match", { showEndMatchConfirm = false }, Modifier.width(112.dp))
            }
        )
    }

    if (showNewMatchConfirm) {
        AlertDialog(
            onDismissRequest = { showNewMatchConfirm = false },
            title = { Text("Start a new match?") },
            text = { Text("Your current match is still in progress. End it and start a fresh match between Shoaib and Naeem?") },
            confirmButton = {
                ArtworkButton(R.drawable.action_confirm, "Start new match", {
                    showNewMatchConfirm = false
                    update(MatchEngine.endMatch(session))
                    beginNewMatch()
                }, Modifier.width(112.dp))
            },
            dismissButton = {
                ArtworkButton(R.drawable.action_cancel, "Keep current match", { showNewMatchConfirm = false }, Modifier.width(112.dp))
            }
        )
    }

    if (showEndFrame) {
        val tied = state.player(PlayerId.ONE).score == state.player(PlayerId.TWO).score
        AlertDialog(onDismissRequest = { showEndFrame = false },
            title = { Text(if (tied) "Scores level" else "End frame?") },
            text = { Text(if (tied) "The frame is tied. Start a respotted black to decide the winner." else "The player with the higher score will be recorded as the winner.") },
            confirmButton = {
                ArtworkButton(R.drawable.action_confirm, if (tied) "Respotted black" else "Confirm frame", {
                    showEndFrame = false
                    if (tied) showRespottedBlackDialog = true
                    else {
                        val winner = if (state.player(PlayerId.ONE).score > state.player(PlayerId.TWO).score) PlayerId.ONE else PlayerId.TWO
                        update(MatchEngine.finishFrame(session, winner))
                        selectedTab = AppTab.FRAME_COMPLETE
                    }
                }, Modifier.width(112.dp))
            },
            dismissButton = { ArtworkButton(R.drawable.action_cancel, "Cancel", { showEndFrame = false }, Modifier.width(112.dp)) })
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

private data class BreakDetailItem(
    val player: PlayerId,
    val matchId: String,
    val frameId: String,
    val score: Int,
    val timestampMillis: Long,
    val events: List<RulesEvent>
)

private fun buildBreakDetails(archive: MatchArchive, session: MatchSession): List<BreakDetailItem> {
    val current = session.state
    val history = archive.frames.flatMap { it.scoringEvents } +
        if (!current.frameFinished && !current.matchFinished) current.snookerRulesEvents else emptyList()
    val sorted = history.sortedWith(compareBy<RulesEvent> { it.timestampMillis }.thenBy { it.sequence })
    val results = mutableListOf<BreakDetailItem>()
    var activePlayer: PlayerId? = null
    var activeMatch = ""
    var activeFrame = ""
    var activeEvents = mutableListOf<RulesEvent>()

    fun flush() {
        val scoring = activeEvents.filter { it.type == RulesEventType.POT && it.points > 0 }
        if (activePlayer != null && scoring.isNotEmpty()) {
            results += BreakDetailItem(
                activePlayer!!, activeMatch, activeFrame,
                scoring.sumOf { it.points },
                scoring.first().timestampMillis,
                activeEvents.toList()
            )
        }
        activeEvents = mutableListOf()
        activePlayer = null
    }

    sorted.forEach { event ->
        if (activePlayer != null && (
            activePlayer != event.player || activeMatch != event.matchId || activeFrame != event.frameId
        )) flush()
        if (activePlayer == null) {
            activePlayer = event.player
            activeMatch = event.matchId
            activeFrame = event.frameId
        }
        when (event.type) {
            RulesEventType.POT, RulesEventType.COLOUR_NOMINATED, RulesEventType.FREE_BALL_NOMINATED -> activeEvents += event
            RulesEventType.END_VISIT, RulesEventType.FOUL, RulesEventType.MISS -> {
                if (event.type == RulesEventType.END_VISIT) activeEvents += event
                flush()
            }
        }
    }
    flush()
    return results.sortedByDescending { it.timestampMillis }
}

@Composable
private fun SplashScreen() {
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.ustaad_club_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Column(
            Modifier.fillMaxSize().background(Color(0x77021A12)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painterResource(R.drawable.ustaad_logo_original),
                contentDescription = "USTAAD",
                modifier = Modifier.fillMaxWidth(.78f).height(180.dp),
                contentScale = ContentScale.Fit
            )
            Text("THE GAME. THE LEGACY.", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(22.dp))
            CircularProgressIndicator(color = Gold, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun FrameCompleteScreen(
    session: MatchSession,
    onNextFrame: () -> Unit,
    onEndMatch: () -> Unit
) {
    val state = session.state
    val winner = state.frameWinner
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("FRAME COMPLETE", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text("🏆", color = Gold, fontSize = 54.sp)
        Image(
            painterResource(R.drawable.ustaad_logo_original),
            contentDescription = "USTAAD",
            modifier = Modifier.fillMaxWidth(.58f).height(80.dp),
            contentScale = ContentScale.Fit
        )
        NeonPanel("FRAME ${state.frameNumber} WINNER") {
            Text(
                when (winner) {
                    PlayerId.ONE -> "SHOAIB"
                    PlayerId.TWO -> "NAEEM"
                    null -> "RESULT PENDING"
                },
                color = Gold, fontSize = 27.sp, fontWeight = FontWeight.Black
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.shoaib_player_portrait), "Shoaib", Modifier.size(86.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text("SHOAIB", color = Cream, fontWeight = FontWeight.Bold)
                    Text(state.player(PlayerId.ONE).score.toString(), color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.naeem_player_portrait), "Naeem", Modifier.size(86.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text("NAEEM", color = Cream, fontWeight = FontWeight.Bold)
                    Text(state.player(PlayerId.TWO).score.toString(), color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        DashboardImageTile(R.drawable.action_next_frame, "NEXT FRAME", "Continue the open-ended match", onNextFrame)
        DashboardImageTile(R.drawable.action_end_match, "END MATCH", "Finish and view match summary", onEndMatch)
    }
}

@Composable
private fun BreakDetailsScreen(archive: MatchArchive, session: MatchSession, onBack: () -> Unit) {
    val breaks = remember(archive, session.state.snookerRulesEvents) { buildBreakDetails(archive, session) }
    var expanded by remember { mutableIntStateOf(-1) }
    var selectedEvent by remember { mutableStateOf<RulesEvent?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        ScreenBackHeader("BREAK DETAILS", onBack)
        Text("${breaks.size} recorded scoring visits", color = Muted, fontSize = 11.sp)
        if (breaks.isEmpty()) {
            NeonPanel("NO BREAKS RECORDED") {
                Text("Scoring visits will appear here as ball-by-ball frames are completed.", color = Muted)
            }
        } else {
            breaks.forEachIndexed { index, item ->
                val playerName = if (item.player == PlayerId.ONE) "SHOAIB" else "NAEEM"
                NeonPanel("$playerName  •  BREAK ${item.score}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("FRAME ${item.frameId.substringAfterLast("frame-", "1")}", color = Muted, fontSize = 10.sp)
                        Text(
                            Instant.ofEpochMilli(item.timestampMillis).atZone(ZoneId.systemDefault())
                                .format(DateTimeFormatter.ofPattern("dd MMM  HH:mm")),
                            color = Muted, fontSize = 10.sp
                        )
                    }
                    val sequence = item.events.filter { it.type == RulesEventType.POT }.flatMap { event ->
                        event.balls.flatMap { ball ->
                            if (ball == SnookerBall.RED) List(event.redCount) { ball }
                            else listOf(ball)
                        }
                    }
                    Text(sequence.joinToString("  •  ") { it.name }, color = Cream, fontSize = 11.sp)
                    NeonActionButton(
                        if (expanded == index) "HIDE EVENT DETAILS" else "VIEW EVENT DETAILS",
                        { expanded = if (expanded == index) -1 else index },
                        Modifier.fillMaxWidth(),
                        compact = true
                    )
                    if (expanded == index) {
                        item.events.forEach { event ->
                            TextButton(
                                onClick = { selectedEvent = event },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    "${event.sequence}. ${event.type}  •  +${event.points}  •  ${event.balls.joinToString()}",
                                    color = Cream, fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    selectedEvent?.let { event ->
        AlertDialog(
            onDismissRequest = { selectedEvent = null },
            title = { Text("SCORING EVENT  ${event.sequence}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${event.type}  •  ${event.player}", color = Gold, fontWeight = FontWeight.Bold)
                    Text("Ball on: ${event.ballOn.name}", color = Cream)
                    Text("Balls: ${event.balls.joinToString()}", color = Cream)
                    Text("Points: +${event.points}  •  Penalty: ${event.penalty}", color = Cream)
                    event.decision?.let { Text(it, color = Muted) }
                    Text(Instant.ofEpochMilli(event.timestampMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm:ss")), color = Muted, fontSize = 10.sp)
                }
            },
            confirmButton = { TextButton(onClick = { selectedEvent = null }) { Text("CLOSE") } }
        )
    }
}

@Composable
private fun StatisticsScreen(archive: MatchArchive, session: MatchSession, onBack: () -> Unit) {
    var career by remember { mutableStateOf(true) }
    var selectedFrameId by remember(career) { mutableStateOf<String?>(null) }
    val current = session.state
    val frames = if (career) archive.frames else archive.frames.filter { it.matchId == current.matchId }
    val includeLive = !current.frameFinished && !current.matchFinished
    val events = frames.flatMap { it.scoringEvents } + if (includeLive) current.snookerRulesEvents else emptyList()
    val shoaibPoints = frames.sumOf { it.shoaibScore } + if (includeLive) current.player(PlayerId.ONE).score else 0
    val naeemPoints = frames.sumOf { it.naeemScore } + if (includeLive) current.player(PlayerId.TWO).score else 0
    val shoaibHigh = maxOf(frames.maxOfOrNull { it.shoaibHighestBreak } ?: 0, if (includeLive) current.player(PlayerId.ONE).highestBreak else 0)
    val naeemHigh = maxOf(frames.maxOfOrNull { it.naeemHighestBreak } ?: 0, if (includeLive) current.player(PlayerId.TWO).highestBreak else 0)
    val fouls = events.count { it.type == RulesEventType.FOUL }
    val misses = events.count { it.type == RulesEventType.MISS }
    val allBreakRecords = buildBreakDetails(archive, session)
    val breakRecords = if (career) allBreakRecords else allBreakRecords.filter { it.matchId == current.matchId }
    val shoaibBreaks = breakRecords.filter { it.player == PlayerId.ONE }
    val naeemBreaks = breakRecords.filter { it.player == PlayerId.TWO }
    val shoaibAverageBreak = if (shoaibBreaks.isEmpty()) 0 else shoaibBreaks.sumOf { it.score } / shoaibBreaks.size
    val naeemAverageBreak = if (naeemBreaks.isEmpty()) 0 else naeemBreaks.sumOf { it.score } / naeemBreaks.size
    val potCounts = SnookerBall.values().associateWith { ball ->
        events.filter { it.type == RulesEventType.POT }.sumOf { event ->
            if (ball == SnookerBall.RED) if (SnookerBall.RED in event.balls) event.redCount else 0
            else event.balls.count { it == ball }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenBackHeader("MATCH STATISTICS", onBack)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            NeonActionButton("CAREER", { career = true }, Modifier.weight(1f), selected = career, compact = true)
            NeonActionButton("CURRENT MATCH", { career = false }, Modifier.weight(1f), accent = Color(0xFF43D8FF), selected = !career, compact = true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordDisplayCompact("SHOAIB", "POINTS SCORED", shoaibPoints.toString(), Color(0xFF35E45D), Modifier.weight(1f))
            RecordDisplayCompact("NAEEM", "POINTS SCORED", naeemPoints.toString(), Color(0xFFFF555D), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordDisplayCompact("SHOAIB", "HIGHEST BREAK", shoaibHigh.toString(), Color(0xFF35E45D), Modifier.weight(1f))
            RecordDisplayCompact("NAEEM", "HIGHEST BREAK", naeemHigh.toString(), Color(0xFFFF555D), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordDisplayCompact("SHOAIB", "AVERAGE BREAK", shoaibAverageBreak.toString(), Color(0xFF35E45D), Modifier.weight(1f))
            RecordDisplayCompact("NAEEM", "AVERAGE BREAK", naeemAverageBreak.toString(), Color(0xFFFF555D), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordDisplayCompact("FOULS", "RECORDED", fouls.toString(), Color(0xFFFF666B), Modifier.weight(1f))
            RecordDisplayCompact("MISSES", "RECORDED", misses.toString(), Gold, Modifier.weight(1f))
        }
        NeonPanel("POTS BY COLOUR") {
            StatisticsBarChart(potCounts)
        }
        BreakTrendPanel(breakRecords)
        BreakDistributionPanel(breakRecords)
        NeonPanel("POINTS PER FRAME") {
            val recentFrames = frames.sortedBy { it.completedAtMillis }.takeLast(12)
            if (recentFrames.isEmpty()) {
                Text("Completed frame scores will appear here.", color = Muted, fontSize = 10.sp)
            } else {
                val maxScore = recentFrames.maxOf { maxOf(it.shoaibScore, it.naeemScore) }.coerceAtLeast(1)
                recentFrames.forEach { frame ->
                    Row(Modifier.fillMaxWidth().clickable { selectedFrameId = frame.frameId }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("F${frame.frameNumber}", color = Muted, fontSize = 9.sp, modifier = Modifier.width(24.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.fillMaxWidth().height(7.dp).background(Color.White.copy(alpha=.08f), RoundedCornerShape(5.dp))) {
                                Box(Modifier.fillMaxWidth(frame.shoaibScore.toFloat() / maxScore).fillMaxHeight().background(Color(0xFF35E45D), RoundedCornerShape(5.dp)))
                            }
                            Box(Modifier.fillMaxWidth().height(7.dp).background(Color.White.copy(alpha=.08f), RoundedCornerShape(5.dp))) {
                                Box(Modifier.fillMaxWidth(frame.naeemScore.toFloat() / maxScore).fillMaxHeight().background(Color(0xFFFF555D), RoundedCornerShape(5.dp)))
                            }
                        }
                        Text("${frame.shoaibScore}-${frame.naeemScore}", color = Cream, fontSize = 9.sp)
                    }
                }
            }
            selectedFrameId?.let { id ->
                frames.firstOrNull { it.frameId == id }?.let { frame ->
                    Text("FRAME ${frame.frameNumber} SELECTED  •  SHO ${frame.shoaibScore}  |  NAE ${frame.naeemScore}  •  ${if (frame.winner == PlayerId.ONE) "SHOAIB WON" else "NAEEM WON"}", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text("Shoaib / Naeem  •  ${frames.size} completed frames", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun PlayerAnalyticsScreen(archive: MatchArchive, session: MatchSession, onBack: () -> Unit) {
    var player by remember { mutableStateOf(PlayerId.ONE) }
    var selectedFrameId by remember(player) { mutableStateOf<String?>(null) }
    val frames = archive.frames
    val live = session.state.takeIf { !it.frameFinished && !it.matchFinished }
    val highest = maxOf(
        frames.maxOfOrNull { if (player == PlayerId.ONE) it.shoaibHighestBreak else it.naeemHighestBreak } ?: 0,
        live?.player(player)?.highestBreak ?: 0
    )
    val points = frames.sumOf { if (player == PlayerId.ONE) it.shoaibScore else it.naeemScore } +
        (live?.player(player)?.score ?: 0)
    val pots = SnookerBall.values().associateWith { ball ->
        frames.flatMap { it.scoringEvents }.plus(live?.snookerRulesEvents.orEmpty())
            .filter { it.type == RulesEventType.POT && it.player == player }
            .sumOf { event ->
                if (ball == SnookerBall.RED) if (SnookerBall.RED in event.balls) event.redCount else 0
                else event.balls.count { it == ball }
            }
    }
    val playerBreaks = buildBreakDetails(archive, session).filter { it.player == player }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenBackHeader("PLAYER ANALYTICS", onBack)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonActionButton("SHOAIB", { player = PlayerId.ONE }, Modifier.weight(1f), selected = player == PlayerId.ONE, compact = true)
            NeonActionButton("NAEEM", { player = PlayerId.TWO }, Modifier.weight(1f), accent = Color(0xFFFF6268), selected = player == PlayerId.TWO, compact = true)
        }
        Image(
            painterResource(if (player == PlayerId.ONE) R.drawable.shoaib_avatar else R.drawable.naeem_avatar),
            contentDescription = null,
            modifier = Modifier.size(112.dp).align(Alignment.CenterHorizontally).clip(CircleShape),
            contentScale = ContentScale.Crop
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordDisplayCompact(if (player == PlayerId.ONE) "SHOAIB" else "NAEEM", "POINTS", points.toString(), Gold, Modifier.weight(1f))
            RecordDisplayCompact(if (player == PlayerId.ONE) "SHOAIB" else "NAEEM", "BEST BREAK", highest.toString(), Gold, Modifier.weight(1f))
        }
        BreakTrendPanel(playerBreaks)
        BreakDistributionPanel(playerBreaks)
        NeonPanel("POTS BY COLOUR") { StatisticsBarChart(pots) }
        NeonPanel("FRAME PERFORMANCE") {
            val scores = frames.sortedBy { it.completedAtMillis }.takeLast(12)
            scores.forEach { frame ->
                val score = if (player == PlayerId.ONE) frame.shoaibScore else frame.naeemScore
                Row(Modifier.fillMaxWidth().clickable { selectedFrameId = frame.frameId }, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("FRAME ${frame.frameNumber}", color = Muted, fontSize = 11.sp)
                    Text(score.toString(), color = Gold, fontWeight = FontWeight.Bold)
                }
            }
            selectedFrameId?.let { id ->
                scores.firstOrNull { it.frameId == id }?.let { frame ->
                    val score = if (player == PlayerId.ONE) frame.shoaibScore else frame.naeemScore
                    Text("FRAME ${frame.frameNumber}  •  ${score} POINTS  •  ${if (frame.winner == player) "WIN" else "LOSS"}", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (scores.isEmpty()) Text("Performance history will appear after completed frames.", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun StatisticsBarChart(values: Map<SnookerBall, Int>) {
    var selectedBall by remember { mutableStateOf<SnookerBall?>(null) }
    val maximum = (values.values.maxOrNull() ?: 0).coerceAtLeast(1)
    val faces = mapOf(
        SnookerBall.RED to Color(0xFFE12624), SnookerBall.YELLOW to Color(0xFFFFD52F),
        SnookerBall.GREEN to Color(0xFF20B94E), SnookerBall.BROWN to Color(0xFF8A4C25),
        SnookerBall.BLUE to Color(0xFF1477E8), SnookerBall.PINK to Color(0xFFED6B9A),
        SnookerBall.BLACK to Color(0xFF171B1A)
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { (ball, count) ->
            Row(Modifier.fillMaxWidth().clickable { selectedBall = ball }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(ball.name.take(3), color = if (selectedBall == ball) Gold else Cream, fontSize = 10.sp, modifier = Modifier.width(34.dp))
                Box(Modifier.weight(1f).height(13.dp).background(Color.White.copy(alpha = .08f), RoundedCornerShape(8.dp))) {
                    Box(Modifier.fillMaxWidth(count.toFloat() / maximum).fillMaxHeight().background(faces.getValue(ball), RoundedCornerShape(8.dp)))
                }
                Text(count.toString(), color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
            }
        }
        selectedBall?.let { ball ->
            Text("${ball.name}  •  ${values[ball] ?: 0} pots recorded", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MatchSummaryScreen(
    session: MatchSession,
    archive: MatchArchive,
    onDashboard: () -> Unit,
    onNewMatch: () -> Unit
) {
    val state = session.state
    val shoaib = state.player(PlayerId.ONE)
    val naeem = state.player(PlayerId.TWO)
    val completedFrames = archive.frames.filter { it.matchId == state.matchId }
    val matchRecord = archive.matches.firstOrNull { it.matchId == state.matchId }
    val winner = when (matchRecord?.winner) {
        PlayerId.ONE -> "SHOAIB"
        PlayerId.TWO -> "NAEEM"
        null -> when {
        shoaib.framesWon > naeem.framesWon -> "SHOAIB"
        naeem.framesWon > shoaib.framesWon -> "NAEEM"
        else -> "MATCH LEVEL"
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(13.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("MATCH SUMMARY", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Image(
            painterResource(R.drawable.ustaad_logo_original),
            contentDescription = "USTAAD",
            modifier = Modifier.fillMaxWidth(.62f).height(76.dp),
            contentScale = ContentScale.Fit
        )
        NeonPanel("FINAL MATCH RESULT") {
            Text(winner, color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.shoaib_player_portrait), "Shoaib", Modifier.size(88.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text("SHOAIB", color = Cream, fontWeight = FontWeight.Bold)
                    Text(shoaib.framesWon.toString(), color = Gold, fontSize = 34.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.naeem_player_portrait), "Naeem", Modifier.size(88.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text("NAEEM", color = Cream, fontWeight = FontWeight.Bold)
                    Text(naeem.framesWon.toString(), color = Gold, fontSize = 34.sp, fontWeight = FontWeight.Black)
                }
            }
            Text("${matchRecord?.completedFrameCount ?: completedFrames.size} completed frames recorded", color = Muted, fontSize = 11.sp)
            if (matchRecord?.unfinishedFrameNumber != null) {
                Text(
                    "Unfinished frame ${matchRecord.unfinishedFrameNumber}: ${matchRecord.unfinishedShoaibScore} - ${matchRecord.unfinishedNaeemScore}. Not counted.",
                    color = Muted, fontSize = 10.sp
                )
            }
        }
        NeonPanel("FRAME RESULTS") {
            if (completedFrames.isEmpty()) {
                Text("No completed frames in this match.", color = Muted)
            } else {
                completedFrames.sortedBy { it.frameNumber }.forEach { frame ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("FRAME ${frame.frameNumber}", color = Cream, fontWeight = FontWeight.Bold)
                        Text("${frame.shoaibScore}  -  ${frame.naeemScore}", color = Gold, fontWeight = FontWeight.Black)
                        Text(if (frame.winner == PlayerId.ONE) "SHO" else "NAE", color = Cream, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        ArtworkButton(R.drawable.action_new_match, "New match", onNewMatch, Modifier.fillMaxWidth())
        ArtworkButton(R.drawable.action_home, "Home", onDashboard, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DashboardScreen(
    archive: MatchArchive,
    session: MatchSession,
    startingPlayer: PlayerId,
    onStartingPlayerChange: (PlayerId) -> Unit,
    onNewMatch: () -> Unit,
    onResume: () -> Unit,
    onStatistics: () -> Unit,
    onRecords: () -> Unit,
    onPlayerAnalytics: () -> Unit,
    onBreakDetails: () -> Unit,
    onHeadToHead: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit
) {
    val state = session.state
    val active = !state.matchFinished && (
        state.frameNumber > 1 || state.player(PlayerId.ONE).score > 0 ||
        state.player(PlayerId.TWO).score > 0 || state.frameEvents.isNotEmpty()
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(11.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.ustaad_logo_original),
            contentDescription = "USTAAD",
            modifier = Modifier.fillMaxWidth(.72f).height(84.dp),
            contentScale = ContentScale.Fit
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.shoaib_player_portrait), "Shoaib", Modifier.size(94.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                Text("SHOAIB", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
            Text("VS", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.naeem_player_portrait), "Naeem", Modifier.size(94.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                Text("NAEEM", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
        }
        Text("WHO BREAKS OFF?", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonActionButton(
                "SHOAIB BREAKS",
                { onStartingPlayerChange(PlayerId.ONE) },
                Modifier.weight(1f),
                selected = startingPlayer == PlayerId.ONE,
                compact = true
            )
            NeonActionButton(
                "NAEEM BREAKS",
                { onStartingPlayerChange(PlayerId.TWO) },
                Modifier.weight(1f),
                accent = Color(0xFFFF6268),
                selected = startingPlayer == PlayerId.TWO,
                compact = true
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            DashboardImageTile(R.drawable.action_new_match, "New Match", "Start a fresh open-ended match", onNewMatch, Modifier.weight(1f))
            if (active) DashboardImageTile(
                R.drawable.action_resume_match, "Resume Match",
                "Frame ${state.frameNumber}  •  ${state.player(PlayerId.ONE).score} - ${state.player(PlayerId.TWO).score}",
                onResume, Modifier.weight(1f)
            ) else Spacer(Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            DashboardImageTile(R.drawable.action_statistics, "Statistics", "Match and career figures", onStatistics, Modifier.weight(1f))
            DashboardImageTile(R.drawable.action_records, "Records", "Personal bests", onRecords, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            DashboardImageTile(R.drawable.screen_all_matches, "Match History", "${archive.totalMatches} matches  •  ${archive.totalFrames} frames", onHistory, Modifier.weight(1f))
            DashboardImageTile(R.drawable.action_settings, "Settings", "App preferences", onSettings, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonActionButton("HEAD TO HEAD", onHeadToHead, Modifier.weight(1f), accent = Color(0xFF43D8FF))
            NeonActionButton("PLAYER ANALYTICS", onPlayerAnalytics, Modifier.weight(1f), accent = Gold)
        }
        DashboardImageTile(R.drawable.screen_frame_details, "Break Details", "Visit-by-visit scoring", onBreakDetails, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DashboardImageTile(
    image: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val soundEnabled = LocalSoundEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val action = {
        if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    Surface(
        onClick = action,
        modifier = modifier.fillMaxWidth().height(if (LocalCompactLayout.current) 126.dp else 146.dp)
            .border(1.5.dp, Gold.copy(alpha = .85f), RoundedCornerShape(16.dp))
            .shadow(8.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent
    ) {
        Column(
            Modifier.fillMaxSize().background(Color(0x55021A12)).padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(image),
                contentDescription = title,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentScale = ContentScale.Fit
            )
            Text(subtitle, color = Cream, fontSize = 9.sp, maxLines = 1, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ArtworkButton(
    image: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val soundEnabled = LocalSoundEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val action = {
        if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    Surface(
        onClick = action,
        enabled = enabled,
        modifier = modifier.height(if (LocalCompactLayout.current) 54.dp else 62.dp)
            .border(1.5.dp, Gold.copy(alpha = if (enabled) .9f else .25f), RoundedCornerShape(12.dp))
            .shadow(if (enabled) 7.dp else 0.dp, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent
    ) {
        Image(
            painter = painterResource(image),
            contentDescription = label,
            modifier = Modifier.fillMaxSize().padding(2.dp),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun SettingsScreen(
    store: LocalMatchStore,
    compactLayout: Boolean,
    soundEnabled: Boolean,
    onSoundChange: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onHapticsChange: (Boolean) -> Unit,
    onCompactLayoutChange: (Boolean) -> Unit,
    onRestore: () -> Unit
) {
    var backupText by remember { mutableStateOf("") }
    var backupMessage by remember { mutableStateOf("") }
    var showOverwriteConfirm by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    fun applyRestore(raw: String, allowOverwrite: Boolean = false) {
        backupText = raw
        when (store.restoreBackupJson(raw, allowOverwrite)) {
            BackupRestoreResult.RESTORED -> {
                backupMessage = "Backup restored successfully."
                showOverwriteConfirm = false
                onRestore()
            }
            BackupRestoreResult.INVALID_BACKUP -> backupMessage = "Backup is invalid or incomplete. No records were changed."
            BackupRestoreResult.NEWER_LOCAL_DATA -> showOverwriteConfirm = true
        }
    }

    fun restore(allowOverwrite: Boolean = false) = applyRestore(backupText, allowOverwrite)

    val backupFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                val output = context.contentResolver.openOutputStream(uri) ?: error("Unable to open backup file")
                output.bufferedWriter().use { it.write(store.exportBackupJson()) }
            }
            backupMessage = if (result.isSuccess) "Backup file saved successfully." else "Unable to save backup file."
        }
    }
    val restoreFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) backupMessage = "Unable to read a valid backup file."
            else applyRestore(raw, false)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SETTINGS", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        NeonPanel("APPEARANCE") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Theme", color = Cream)
                Text("Emerald & Gold", color = Gold, fontWeight = FontWeight.Bold)
            }
            Text("The approved USTAAD club theme is the default appearance.", color = Muted, fontSize = 10.sp)
        }
        NeonPanel("PREFERENCES") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Sound preference", color = Cream)
                Switch(soundEnabled, onSoundChange)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Haptic preference", color = Cream)
                Switch(hapticsEnabled, onHapticsChange)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Compact controls", color = Cream)
                Switch(compactLayout, onCompactLayoutChange)
            }
        }
        NeonPanel("BACKUP & RESTORE") {
            Text("Save a backup file or copy the JSON. Restore validates the complete archive and active match before changing anything.", color = Cream, fontSize = 10.sp)
            NeonActionButton(
                "SAVE BACKUP FILE",
                { backupFileLauncher.launch("USTAAD-backup.json") },
                Modifier.fillMaxWidth(),
                Gold
            )
            NeonActionButton(
                "RESTORE FROM FILE",
                { restoreFileLauncher.launch(arrayOf("application/json")) },
                Modifier.fillMaxWidth(),
                Color(0xFF43D8FF)
            )
            NeonActionButton(
                "COPY BACKUP JSON",
                {
                    backupText = store.exportBackupJson()
                    clipboard.setText(AnnotatedString(backupText))
                    backupMessage = "Backup copied. Paste it into a safe document for storage."
                },
                Modifier.fillMaxWidth(),
                Gold
            )
            OutlinedTextField(
                value = backupText,
                onValueChange = { backupText = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                label = { Text("Paste backup JSON here") },
                minLines = 3,
                maxLines = 6
            )
            NeonActionButton(
                "RESTORE BACKUP",
                { restore(false) },
                Modifier.fillMaxWidth(),
                Color(0xFF43D8FF),
                enabled = backupText.isNotBlank()
            )
            if (backupMessage.isNotBlank()) Text(backupMessage, color = Gold, fontSize = 10.sp)
        }
        NeonPanel("ABOUT USTAAD") {
            Text("USTAAD  •  Live snooker scoring for Shoaib and Naeem.", color = Cream)
            Text("Offline-first scoring. Match records stay on this device.", color = Muted, fontSize = 10.sp)
        }
    }

    if (showOverwriteConfirm) {
        AlertDialog(
            onDismissRequest = { showOverwriteConfirm = false },
            title = { Text("Replace newer local records?") },
            text = { Text("This backup is older than the data currently on this device, or the current data has no reliable timestamp. Your current valid records will be kept as recovery copies, but restoring will replace the active records. Continue?") },
            confirmButton = {
                ArtworkButton(R.drawable.action_confirm, "Restore and replace", { restore(true) }, Modifier.width(112.dp))
            },
            dismissButton = {
                ArtworkButton(R.drawable.action_cancel, "Cancel restore", { showOverwriteConfirm = false }, Modifier.width(112.dp))
            }
        )
    }
}

@Composable
private fun ScoreboardScreen(
    session: MatchSession,
    pointsText: String,
    onPointsChange: (String) -> Unit,
    onAdd: (Int) -> Unit,
    onFoul: (Int) -> Unit,
    onPotBlack: () -> Unit,
    onSwitch: () -> Unit,
    onUndo: () -> Unit,
    onEnd: () -> Unit,
    onEndMatch: () -> Unit,
    onDashboard: () -> Unit,
    onStatistics: () -> Unit,
    onSaveExit: () -> Unit,
    onNewFrame: () -> Unit,
    onStartRules: () -> Unit,
    onPotBall: (SnookerBall, Int) -> Unit,
    onEndVisit: () -> Unit,
    onRulesFoul: (FoulType, SnookerBall?, Int?, Boolean) -> Unit,
    onRulesMiss: (Boolean) -> Unit,
    onNominateFreeBall: (SnookerBall) -> Unit,
    onNominateColour: (SnookerBall) -> Unit
) {
    var redsInStroke by remember { mutableIntStateOf(1) }
    var showMenu by remember { mutableStateOf(false) }
    var showFoulEntry by remember { mutableStateOf(false) }
    var selectedEvent by remember { mutableStateOf<RulesEvent?>(null) }
    var selectedFoulType by remember { mutableStateOf(FoulType.WRONG_BALL_FIRST) }
    var selectedBallConcerned by remember { mutableStateOf<SnookerBall?>(null) }
    var foulBallOnValue by remember { mutableIntStateOf(4) }
    var opponentSnookered by remember { mutableStateOf(false) }
    val state = session.state
    val rules = state.snookerRulesState
    val leftId = state.frameBreaker
    val rightId = leftId.other()
    val leftPlayer = state.player(leftId)
    val rightPlayer = state.player(rightId)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("FRAME ${state.frameNumber}", color = Gold, fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text(if (rules != null) "BALL-BY-BALL" else "MATCH CENTRE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Box {
                ArtworkButton(R.drawable.action_menu, "Menu", { showMenu = true }, Modifier.width(68.dp))
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("PAUSE / DASHBOARD") },
                        onClick = { showMenu = false; onDashboard() }
                    )
                    DropdownMenuItem(
                        text = { Text("MATCH STATISTICS") },
                        onClick = { showMenu = false; onStatistics() }
                    )
                    DropdownMenuItem(
                        text = { Text("SAVE & EXIT") },
                        onClick = { showMenu = false; onSaveExit() }
                    )
                    DropdownMenuItem(
                        text = { Text("END MATCH") },
                        onClick = { showMenu = false; onEndMatch() }
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayerScorePanel(leftPlayer, avatarResource(leftId, AvatarResolver.resolve(state, leftId)),
                state.activePlayer == leftId, true, state.respottedBlack, Modifier.weight(1f))
            PlayerScorePanel(rightPlayer, avatarResource(rightId, AvatarResolver.resolve(state, rightId)),
                state.activePlayer == rightId, false, state.respottedBlack, Modifier.weight(1f))
        }

        if (rules == null) {
            if (leftPlayer.score == 0 && rightPlayer.score == 0 && !state.frameFinished) {
                ArtworkButton(R.drawable.action_live, "Live scoring", onStartRules, Modifier.fillMaxWidth())
                Text("Seven individual ball controls • automatic scoring • visit stays open until ended",
                    color = Muted, fontSize = 11.sp)
            } else {
                Text("LEGACY FRAME", color = Gold, fontWeight = FontWeight.Bold)
                Text("This saved frame predates ball-by-ball tracking. Its reds and table position cannot be reconstructed safely.",
                    color = Muted, fontSize = 11.sp)
                OutlinedTextField(
                    value = pointsText, onValueChange = { onPointsChange(it.filter(Char::isDigit).take(4)) },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Legacy manual points") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true
                )
                NeonActionButton("ADD POINTS", { onAdd(pointsText.toIntOrNull() ?: 0) },
                    Modifier.fillMaxWidth(), Color(0xFF39F477),
                    enabled = !state.frameFinished && (pointsText.toIntOrNull() ?: 0) > 0)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (4..7).forEach { n ->
                        NeonActionButton("FOUL $n", { onFoul(n) }, Modifier.weight(1f), Color(0xFFFF555D), compact = true)
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("CURRENT BREAK", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(rules.currentBreak.toString(), color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("REDS LEFT", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(rules.redsRemaining.toString(), color = Cream, fontSize = 21.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("BALL ON", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(rules.ballOn.name.replace('_', ' '), color = Color(0xFF8BFFAD), fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }
            if (rules.freeBallAvailable) {
                Text("FREE BALL AVAILABLE • NOMINATE", color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SnookerBall.values().forEach { ball ->
                        NeonActionButton(ball.name.take(1), { onNominateFreeBall(ball) },
                            Modifier.weight(1f), Color(0xFF39F477), compact = true)
                    }
                }
            }
            if (rules.ballOn == BallOn.ANY_COLOUR && rules.declaredColourOn == null && rules.freeBallNomination == null) {
                Text("NOMINATE THE COLOUR ON", color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                listOf(SnookerBall.YELLOW, SnookerBall.GREEN, SnookerBall.BROWN, SnookerBall.BLUE, SnookerBall.PINK, SnookerBall.BLACK)
                    .chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { ball ->
                                NeonActionButton(ball.name, { onNominateColour(ball) }, Modifier.weight(1f),
                                    Color(0xFF39F477), compact = true)
                            }
                        }
                    }
            } else if (rules.declaredColourOn != null) {
                Text("COLOUR ON: ${rules.declaredColourOn}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            Text("POT A BALL", color = Gold, fontWeight = FontWeight.Black, fontSize = 12.sp)
            if (rules.ballOn == BallOn.RED && rules.freeBallNomination != SnookerBall.RED) {
                NeonActionButton("RED COUNT × $redsInStroke  •  TAP TO CHANGE",
                    { redsInStroke = if (redsInStroke >= rules.redsRemaining.coerceAtLeast(1)) 1 else redsInStroke + 1 },
                    Modifier.fillMaxWidth(), Color(0xFFFF555D), compact = true)
            }
            val ballRows = listOf(
                listOf(SnookerBall.RED, SnookerBall.YELLOW, SnookerBall.GREEN, SnookerBall.BROWN),
                listOf(SnookerBall.BLUE, SnookerBall.PINK, SnookerBall.BLACK)
            )
            ballRows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally)) {
                    row.forEach { ball ->
                        SnookerBallButton(ball, enabled = !rules.frameFinished && (rules.ballOn != BallOn.ANY_COLOUR || rules.declaredColourOn != null || rules.freeBallNomination != null), onClick = { onPotBall(ball, if (ball == SnookerBall.RED && rules.freeBallNomination != SnookerBall.RED) redsInStroke else 0) })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ArtworkButton(R.drawable.action_foul, "Foul", { showFoulEntry = true }, Modifier.weight(1f), enabled = !rules.frameFinished)
                ArtworkButton(R.drawable.action_miss, "Miss", { onRulesMiss(false) }, Modifier.weight(1f), enabled = !rules.frameFinished)
                NeonActionButton("FOUL + MISS", { selectedFoulType = FoulType.FOUL_AND_MISS; showFoulEntry = true }, Modifier.weight(1.25f), Color(0xFFFF555D), compact = true, enabled = !rules.frameFinished)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ArtworkButton(R.drawable.action_undo, "Undo", onUndo, Modifier.weight(1f), enabled = session.undo.isNotEmpty())
                ArtworkButton(R.drawable.action_next_player, "End visit", onEndVisit, Modifier.weight(1.35f), enabled = !rules.frameFinished)
            }
            if (rules.frameFinished) {
                Text("FRAME WON BY ${rules.frameWinner}", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
                NeonActionButton("NEXT FRAME", onNewFrame, Modifier.fillMaxWidth(), Color(0xFFFFC857))
            } else {
                Text("RECENT EVENTS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                val recentEvents = session.state.snookerRulesEvents.takeLast(4).reversed()
                if (recentEvents.isEmpty()) {
                    Text("No scoring events yet.", color = Muted, fontSize = 10.sp)
                } else {
                    recentEvents.forEach { event ->
                        TextButton(
                            onClick = { selectedEvent = event },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                "${event.sequence}. ${event.player} • ${event.type} • +${event.points}",
                                color = Cream,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        if (rules == null && state.respottedBlack) {
            NeonActionButton("POT BLACK • WIN FRAME", onPotBlack, Modifier.fillMaxWidth(), Color(0xFF39F477), enabled = !state.frameFinished)
        }
        if (state.frameFinished && rules == null) NeonActionButton("NEW FRAME", onNewFrame, Modifier.fillMaxWidth(), Color(0xFFFFC857))
        else if (!state.respottedBlack && rules == null) NeonActionButton("END FRAME", onEnd, Modifier.fillMaxWidth(), Color(0xFFFF555D), outlined = true)
        if (rules != null && !rules.frameFinished && !state.respottedBlack) {
            Text("UNDO restores the previous score, table state and event history.", color = Muted, fontSize = 9.sp)
        }
        ArtworkButton(R.drawable.action_end_match, "End match", onEndMatch, Modifier.fillMaxWidth())
    }
    if (showFoulEntry) {
        AlertDialog(
            onDismissRequest = { showFoulEntry = false },
            title = { Text("FOUL ENTRY") },
            text = {
                Column(
                    Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("FOUL TYPE", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    FoulType.values().filter { it != FoulType.MISS }
                        .chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                row.forEach { type ->
                                    NeonActionButton(
                                        type.name.replace('_', ' '),
                                        { selectedFoulType = type },
                                        Modifier.weight(1f),
                                        accent = if (selectedFoulType == type) Gold else Color(0xFFFF555D),
                                        selected = selectedFoulType == type,
                                        compact = true
                                    )
                                }
                            }
                        }
                    Text("BALL INVOLVED", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        NeonActionButton(
                            "UNKNOWN",
                            { selectedBallConcerned = null },
                            Modifier.weight(1f),
                            accent = if (selectedBallConcerned == null) Gold else Color(0xFF52645A),
                            selected = selectedBallConcerned == null,
                            compact = true
                        )
                        SnookerBall.values().take(3).forEach { ball ->
                            NeonActionButton(
                                ball.name,
                                { selectedBallConcerned = ball },
                                Modifier.weight(1f),
                                accent = if (selectedBallConcerned == ball) Gold else Color(0xFF52645A),
                                selected = selectedBallConcerned == ball,
                                compact = true
                            )
                        }
                    }
                    SnookerBall.values().drop(3).chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            row.forEach { ball ->
                                NeonActionButton(
                                    ball.name,
                                    { selectedBallConcerned = ball },
                                    Modifier.weight(1f),
                                    accent = if (selectedBallConcerned == ball) Gold else Color(0xFF52645A),
                                    selected = selectedBallConcerned == ball,
                                    compact = true
                                )
                            }
                        }
                    }
                    if (rules != null && rules.ballOn == BallOn.ANY_COLOUR && rules.declaredColourOn == null) {
                        Text("BALL-ON VALUE", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            (2..7).forEach { value ->
                                NeonActionButton(
                                    value.toString(),
                                    { foulBallOnValue = value },
                                    Modifier.weight(1f),
                                    accent = if (foulBallOnValue == value) Gold else Color(0xFF52645A),
                                    selected = foulBallOnValue == value,
                                    compact = true
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Opponent snookered", color = Cream, fontSize = 12.sp)
                        Switch(opponentSnookered, { opponentSnookered = it })
                    }
                    Text("The penalty is calculated by the rules engine from the ball-on and ball involved.", color = Muted, fontSize = 10.sp)
                }
            },
            confirmButton = {
                ArtworkButton(R.drawable.action_confirm, "Confirm foul", {
                    val currentBallOnValue = if (rules != null && rules.ballOn == BallOn.ANY_COLOUR && rules.declaredColourOn == null) foulBallOnValue else null
                    onRulesFoul(selectedFoulType, selectedBallConcerned, currentBallOnValue, opponentSnookered)
                    showFoulEntry = false
                }, Modifier.width(112.dp))
            },
            dismissButton = {
                ArtworkButton(R.drawable.action_cancel, "Cancel foul entry", { showFoulEntry = false }, Modifier.width(112.dp))
            }
        )
    }
    selectedEvent?.let { event ->
        val isLatest = event.eventId == session.state.snookerRulesEvents.lastOrNull()?.eventId
        AlertDialog(
            onDismissRequest = { selectedEvent = null },
            title = { Text("EVENT #${event.sequence}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("PLAYER  •  ${if (event.player == PlayerId.ONE) "SHOAIB" else "NAEEM"}", color = Gold, fontWeight = FontWeight.Bold)
                    Text("ACTION  •  ${event.type}", color = Cream)
                    Text("BALLS  •  ${event.balls.joinToString().ifBlank { "None" }}", color = Cream)
                    Text("BALL ON  •  ${event.ballOn.name}", color = Cream)
                    Text("POINTS  •  +${event.points}   PENALTY  •  ${event.penalty}", color = Cream)
                    event.foul?.let { Text("FOUL  •  ${it.name}", color = Color(0xFFFF7777)) }
                    event.decision?.let { Text("DECISION  •  $it", color = Muted) }
                    Text(
                        Instant.ofEpochMilli(event.timestampMillis).atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm:ss")),
                        color = Muted, fontSize = 10.sp
                    )
                }
            },
            confirmButton = {
                if (isLatest) {
                    ArtworkButton(R.drawable.action_undo, "Undo event", {
                        onUndo()
                        selectedEvent = null
                    }, Modifier.width(112.dp))
                } else {
                    ArtworkButton(R.drawable.action_cancel, "Close event details", { selectedEvent = null }, Modifier.width(112.dp))
                }
            },
            dismissButton = {
                if (isLatest) ArtworkButton(R.drawable.action_cancel, "Close event details", { selectedEvent = null }, Modifier.width(112.dp))
            }
        )
    }
}

@Composable
private fun SnookerBallButton(ball: SnookerBall, enabled: Boolean, onClick: () -> Unit) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val soundEnabled = LocalSoundEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val action = {
        if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    Surface(
        onClick = action,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier.size(58.dp)
            .border(1.5.dp, Color(0xFFFFE9A8), CircleShape)
            .shadow(8.dp, CircleShape),
        tonalElevation = 0.dp
    ) {
        Image(
            painter = painterResource(ballResource(ball)),
            contentDescription = ball.name,
            modifier = Modifier.fillMaxSize().padding(1.dp),
            contentScale = ContentScale.Fit
        )
    }
}

private fun ballResource(ball: SnookerBall): Int = when (ball) {
    SnookerBall.RED -> R.drawable.ball_red
    SnookerBall.YELLOW -> R.drawable.ball_yellow
    SnookerBall.GREEN -> R.drawable.ball_green
    SnookerBall.BROWN -> R.drawable.ball_brown
    SnookerBall.BLUE -> R.drawable.ball_blue
    SnookerBall.PINK -> R.drawable.ball_pink
    SnookerBall.BLACK -> R.drawable.ball_black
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
        Box(Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(R.drawable.ustaad_content_panel_background),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Column(
                Modifier.fillMaxWidth().background(Color(0x99031D14))
                    .padding(horizontal = 5.dp, vertical = 9.dp),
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
                Modifier.size(if (isActive) 64.dp else 54.dp).clip(CircleShape)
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
                fontSize = 29.sp,
                fontWeight = FontWeight.Black
            )
            Text("Highest break ${player.highestBreak}", color = Cream, fontSize = 11.sp)
            Text("Frames ${player.framesWon}", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RivalryScreen(archive: MatchArchive, filter: HeadToHeadFilter, onFilter: (HeadToHeadFilter) -> Unit, onOpenMatch: (String) -> Unit) {
    var rangeStart by remember { mutableStateOf(LocalDate.now().minusMonths(1)) }
    var rangeEnd by remember { mutableStateOf(LocalDate.now()) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    val wins = RivalryStats.calculateMatches(archive.matches, filter, rangeStart, rangeEnd)
    val chart = matchArchiveChart(archive.matches, filter, rangeStart, rangeEnd)
    val displayedMatches = displayedMatchRecords(archive.matches, filter, rangeStart, rangeEnd)
    val yearStart = LocalDate.now().withDayOfYear(1)
    val yearEnd = LocalDate.now()
    val yearChart = matchArchiveChart(archive.matches, HeadToHeadFilter.DATE_RANGE, yearStart, yearEnd)
    val yearMatches = displayedMatchRecords(archive.matches, HeadToHeadFilter.DATE_RANGE, yearStart, yearEnd)
    var selectedBucket by remember(displayedMatches) { mutableIntStateOf(-1) }
    var selectedMonth by remember(yearMatches) { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("HEAD TO HEAD", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            HeadToHeadFilter.values().forEach { option ->
                NeonActionButton(
                    text = when (option) {
                        HeadToHeadFilter.ALL_TIME -> "ALL TIME"
                        HeadToHeadFilter.LAST_FIVE -> "LAST 5"
                        HeadToHeadFilter.LAST_TEN -> "LAST 10"
                        HeadToHeadFilter.DATE_RANGE -> "DATES"
                    },
                    onClick = { onFilter(option) },
                    modifier = Modifier.weight(1f),
                    accent = if (filter == option) Color(0xFF37F477) else Color(0xFF287A54),
                    selected = filter == option,
                    compact = true
                )
            }
        }
        if (filter == HeadToHeadFilter.DATE_RANGE) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                NeonActionButton("FROM  ${rangeStart.format(DateTimeFormatter.ofPattern("dd MMM"))}", { showStartPicker = true }, Modifier.weight(1f), compact = true)
                NeonActionButton("TO  ${rangeEnd.format(DateTimeFormatter.ofPattern("dd MMM"))}", { showEndPicker = true }, Modifier.weight(1f), compact = true)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RivalryPlayer(PlayerId.ONE, wins.shoaib, wins.leader() == PlayerId.ONE)
            Text("VS", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
            RivalryPlayer(PlayerId.TWO, wins.naeem, wins.leader() == PlayerId.TWO)
        }
        if (wins.shoaib + wins.naeem == 0) {
            Text("NO DECIDED MATCHES IN THIS FILTER", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        } else {
            val ratioTotal = wins.shoaib + wins.naeem
            val shPercent = wins.shoaib * 100 / ratioTotal
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SHO  $shPercent%", color = Color(0xFF42F477), fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text("MATCH WIN RATIO", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text("NAE  ${100-shPercent}%", color = Color(0xFFFF6268), fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Row(Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF7B343A))) {
                Box(Modifier.weight(wins.shoaib.toFloat().coerceAtLeast(.001f)).fillMaxHeight().background(Color(0xFF35E96C)))
                Box(Modifier.weight(wins.naeem.toFloat().coerceAtLeast(.001f)).fillMaxHeight().background(Color(0xFFFF555D)))
            }
        }
        NeonPanel("MATCHES WON • ${filter.name.replace('_', ' ')}") {
            Text("FROM COMPLETED MATCH RECORDS", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            RivalryBarChart(chart.first, chart.second, chart.third) { selectedBucket = it }
            if (selectedBucket in displayedMatches.indices) {
                val match = displayedMatches[selectedBucket]
                Text(
                    "Shoaib ${if (match.winner == PlayerId.ONE) "won" else "did not win"}  •  Naeem ${if (match.winner == PlayerId.TWO) "won" else "did not win"}  •  ${match.completedFrameCount} frames",
                    color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
                NeonActionButton("OPEN MATCH HISTORY", { onOpenMatch(match.matchId) }, Modifier.fillMaxWidth(), compact = true)
            } else {
                Text("Tap a bar to inspect a completed match.", color = Muted, fontSize = 10.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(Color(0xFF28E45D), "Shoaib")
                LegendDot(Color(0xFFFF4A50), "Naeem")
                Spacer(Modifier.weight(1f))
                Text("${wins.shoaib + wins.naeem} decided matches", color = Muted, fontSize = 10.sp)
            }
        }
        NeonPanel("CURRENT YEAR • MATCH WINS BY MATCH") {
            RivalryBarChart(yearChart.first, yearChart.second, yearChart.third) { selectedMonth = it }
            if (selectedMonth in yearMatches.indices) {
                val match = yearMatches[selectedMonth]
                Text(
                    "Shoaib ${if (match.winner == PlayerId.ONE) "won" else "did not win"}  •  Naeem ${if (match.winner == PlayerId.TWO) "won" else "did not win"}",
                    color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
                NeonActionButton("OPEN MATCH HISTORY", { onOpenMatch(match.matchId) }, Modifier.fillMaxWidth(), compact = true)
            } else {
                Text("Tap a match bar to inspect the result.", color = Muted, fontSize = 10.sp)
            }
        }
    }

    if (showStartPicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = rangeStart.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { rangeStart = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showStartPicker = false
                }) { Text("SET START") }
            },
            dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text("CANCEL") } }
        ) { DatePicker(state = picker) }
    }
    if (showEndPicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = rangeEnd.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { rangeEnd = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showEndPicker = false
                }) { Text("SET END") }
            },
            dismissButton = { TextButton(onClick = { showEndPicker = false }) { Text("CANCEL") } }
        ) { DatePicker(state = picker) }
    }
}

private fun displayedMatchRecords(
    matches: List<MatchRecord>,
    filter: HeadToHeadFilter,
    rangeStart: LocalDate,
    rangeEnd: LocalDate
): List<MatchRecord> {
    val selected = RivalryStats.selectMatches(matches, filter, rangeStart, rangeEnd)
    return when (filter) {
        HeadToHeadFilter.ALL_TIME, HeadToHeadFilter.LAST_TEN, HeadToHeadFilter.DATE_RANGE -> selected.takeLast(10)
        HeadToHeadFilter.LAST_FIVE -> selected.takeLast(5)
    }
}

private fun matchArchiveChart(
    matches: List<MatchRecord>,
    filter: HeadToHeadFilter,
    rangeStart: LocalDate = LocalDate.now().minusMonths(1),
    rangeEnd: LocalDate = LocalDate.now()
): Triple<List<Int>, List<Int>, List<String>> {
    val displayed = displayedMatchRecords(matches, filter, rangeStart, rangeEnd)
    val one = mutableListOf<Int>()
    val two = mutableListOf<Int>()
    val labels = mutableListOf<String>()
    displayed.forEachIndexed { index, match ->
        one += if (match.winner == PlayerId.ONE) 1 else 0
        two += if (match.winner == PlayerId.TWO) 1 else 0
        labels += "M${index + 1}"
    }
    if (displayed.isEmpty()) labels += "NO MATCHES"
    return Triple(one.ifEmpty { listOf(0) }, two.ifEmpty { listOf(0) }, labels)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryScreen(
    archive: MatchArchive,
    activeMatchId: String?,
    initialMatchId: String?,
    onDeleteMatch: (String) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var expandedMatch by remember(initialMatchId) { mutableStateOf(initialMatchId) }
    var filter by remember { mutableStateOf("ALL") }
    var rangeStart by remember { mutableStateOf(LocalDate.now().minusMonths(1)) }
    var rangeEnd by remember { mutableStateOf(LocalDate.now()) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    val allMatchIds = (archive.matches.map { it.matchId } + archive.frames.map { it.matchId }).distinct()
        .sortedByDescending { matchId ->
            archive.matches.firstOrNull { it.matchId == matchId }?.completedAtMillis
                ?: archive.frames.filter { it.matchId == matchId }.maxOfOrNull { it.completedAtMillis }
                ?: 0L
        }
    val matchIds = allMatchIds.filter { matchId ->
        val record = archive.matches.firstOrNull { it.matchId == matchId }
        val frames = archive.frames.filter { it.matchId == matchId }
        val sh = record?.shoaibFramesWon ?: frames.count { it.winner == PlayerId.ONE }
        val na = record?.naeemFramesWon ?: frames.count { it.winner == PlayerId.TWO }
        val winner = record?.winner ?: when {
            sh > na -> PlayerId.ONE
            na > sh -> PlayerId.TWO
            else -> null
        }
        val timestamp = record?.completedAtMillis ?: frames.maxOfOrNull { it.completedAtMillis } ?: 0L
        val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        when (filter) {
            "SHO WINS" -> winner == PlayerId.ONE
            "NAE WINS" -> winner == PlayerId.TWO
            "DATE RANGE" -> !date.isBefore(rangeStart) && !date.isAfter(rangeEnd)
            else -> true
        }
    }
    Column(Modifier.fillMaxSize()) {
        Text("MATCH HISTORY", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("ALL", "SHO WINS", "NAE WINS", "DATE RANGE").forEach { option ->
                NeonActionButton(
                    option,
                    { filter = option },
                    Modifier.weight(1f),
                    accent = if (filter == option) Color(0xFF37F477) else Color(0xFF287A54),
                    selected = filter == option,
                    compact = true
                )
            }
        }
        if (filter == "DATE RANGE") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                NeonActionButton("FROM ${rangeStart.format(DateTimeFormatter.ofPattern("dd MMM"))}", { showStartPicker = true }, Modifier.weight(1f), compact = true)
                NeonActionButton("TO ${rangeEnd.format(DateTimeFormatter.ofPattern("dd MMM"))}", { showEndPicker = true }, Modifier.weight(1f), compact = true)
            }
        }
        if (matchIds.isEmpty()) {
            Text("No matches found for this filter.", color = Muted, modifier = Modifier.padding(top = 12.dp))
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            matchIds.forEach { matchId ->
                val frames = archive.frames.filter { it.matchId == matchId }.sortedBy { it.frameNumber }
                val record = archive.matches.firstOrNull { it.matchId == matchId }
                val latestMillis = record?.completedAtMillis ?: frames.maxOfOrNull { it.completedAtMillis } ?: 0L
                val date = Instant.ofEpochMilli(latestMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                val expanded = expandedMatch == matchId
                val sh = record?.shoaibFramesWon ?: frames.count { it.winner == PlayerId.ONE }
                val na = record?.naeemFramesWon ?: frames.count { it.winner == PlayerId.TWO }
                val matchOutcome = when (record?.winner) {
                    PlayerId.ONE -> "SHOAIB WON"
                    PlayerId.TWO -> "NAEEM WON"
                    null -> if (record == null) "LEGACY HISTORY" else "LEVEL MATCH"
                }
                item(key = matchId) {
                    Card(
                        onClick = { expandedMatch = if (expanded) null else matchId },
                        modifier = Modifier.fillMaxWidth().border(1.dp, Gold.copy(alpha=.55f), RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box {
                            Image(painterResource(R.drawable.ustaad_content_panel_background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                            Row(Modifier.fillMaxWidth().background(Color(0x99031D14)).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("▦", color = Gold, fontSize = 22.sp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("MATCH  •  ${date.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}", color = Cream, fontWeight = FontWeight.Bold)
                                    Text("${record?.completedFrameCount ?: frames.size} completed frame(s)  •  $matchOutcome", color = Muted, fontSize = 10.sp)
                                }
                                Text("$sh  -  $na", color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
                                if (expanded && matchId != activeMatchId) {
                                    TextButton(onClick = { deleteTarget = matchId }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
                                        Text("DELETE", color = Color(0xFFFF7777), fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                                Text(if(expanded) "⌃" else "⌄", color = Gold, fontSize = 22.sp)
                            }
                        }
                    }
                }
                if (expanded) {
                    if (record?.unfinishedFrameNumber != null) {
                        item(key = "unfinished-$matchId") {
                            NeonPanel("UNFINISHED FRAME ${record.unfinishedFrameNumber}") {
                                Text("Shoaib ${record.unfinishedShoaibScore}  -  Naeem ${record.unfinishedNaeemScore}", color = Cream, fontWeight = FontWeight.Bold)
                                Text("This frame was not counted towards the match result.", color = Muted, fontSize = 10.sp)
                            }
                        }
                    }
                    items(frames, key = { "frame-${matchId}-${it.frameNumber}-${it.frameId}" }) { frame ->
                        val shoaibFouls = frame.scoringEvents.count { it.type == RulesEventType.FOUL && it.player == PlayerId.ONE }
                        val naeemFouls = frame.scoringEvents.count { it.type == RulesEventType.FOUL && it.player == PlayerId.TWO }
                        Card(
                            Modifier.fillMaxWidth().padding(start=12.dp).border(1.dp, Color(0xFF277A50), RoundedCornerShape(14.dp)),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                        ) {
                            Box {
                                Image(painterResource(R.drawable.ustaad_content_panel_background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                                Column(Modifier.fillMaxWidth().background(Color(0x99031D14)).padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("FRAME ${frame.frameNumber}", color = Gold, fontWeight = FontWeight.Bold)
                                        Text("${frame.shoaibScore}  -  ${frame.naeemScore}", color = Cream, fontWeight = FontWeight.Bold)
                                    }
                                    val completedAt = Instant.ofEpochMilli(frame.completedAtMillis).atZone(ZoneId.systemDefault())
                                    Text("${completedAt.format(DateTimeFormatter.ofPattern("HH:mm"))}  •  ${if (frame.winner == PlayerId.ONE) "Shoaib" else "Naeem"} won", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                                    Text("FRAME BREAKDOWN", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    frame.events.forEach { event -> Text("•  " + event, color = Muted, fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    deleteTarget?.let { matchId ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete this match?") },
            text = { Text("This removes the match result and all its completed-frame details from the local archive. A recovery copy is retained.") },
            confirmButton = {
                ArtworkButton(R.drawable.action_confirm, "Delete match", {
                    onDeleteMatch(matchId)
                    deleteTarget = null
                    expandedMatch = null
                }, Modifier.width(112.dp))
            },
            dismissButton = {
                ArtworkButton(R.drawable.action_cancel, "Cancel deletion", { deleteTarget = null }, Modifier.width(112.dp))
            }
        )
    }
    if (showStartPicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = rangeStart.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { rangeStart = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showStartPicker = false
                }) { Text("SET START") }
            },
            dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text("CANCEL") } }
        ) { DatePicker(state = picker) }
    }
    if (showEndPicker) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = rangeEnd.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { rangeEnd = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showEndPicker = false
                }) { Text("SET END") }
            },
            dismissButton = { TextButton(onClick = { showEndPicker = false }) { Text("CANCEL") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun ScreenBackHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        ArtworkButton(R.drawable.action_home, "Back to dashboard", onBack, Modifier.width(68.dp))
    }
}

@Composable
private fun BreakTrendPanel(records: List<BreakDetailItem>) {
    var selectedIndex by remember(records) { mutableIntStateOf(-1) }
    val recent = records.take(10)
    val maximum = recent.maxOfOrNull { it.score }?.coerceAtLeast(1) ?: 1
    NeonPanel("BREAK TREND") {
        if (recent.isEmpty()) {
            Text("Scoring visits will appear here when breaks are recorded.", color = Muted, fontSize = 10.sp)
        } else {
            recent.forEachIndexed { index, item ->
                Row(
                    Modifier.fillMaxWidth().clickable { selectedIndex = index },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(if (item.player == PlayerId.ONE) "SHO" else "NAE", color = if (item.player == PlayerId.ONE) Color(0xFF35E45D) else Color(0xFFFF6268), fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(28.dp))
                    Box(Modifier.weight(1f).height(10.dp).background(Color.White.copy(alpha = .08f), RoundedCornerShape(6.dp))) {
                        Box(Modifier.fillMaxWidth(item.score.toFloat() / maximum).fillMaxHeight().background(if (item.player == PlayerId.ONE) Color(0xFF35E45D) else Color(0xFFFF6268), RoundedCornerShape(6.dp)))
                    }
                    Text(item.score.toString(), color = if (selectedIndex == index) Gold else Cream, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                }
            }
            if (selectedIndex in recent.indices) {
                val item = recent[selectedIndex]
                Text(
                    "${if (item.player == PlayerId.ONE) "Shoaib" else "Naeem"}  •  Frame ${item.frameId.substringAfterLast("frame-", "1")}  •  ${item.events.count { it.type == RulesEventType.POT }} scoring events",
                    color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold
                )
                Text(item.events.filter { it.type == RulesEventType.POT }.flatMap { event ->
                    event.balls.flatMap { ball -> if (ball == SnookerBall.RED) List(event.redCount) { ball.name } else listOf(ball.name) }
                }.joinToString("  •  "), color = Muted, fontSize = 9.sp)
            } else {
                Text("Tap a break to inspect its scoring sequence.", color = Muted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun BreakDistributionPanel(records: List<BreakDetailItem>) {
    val ranges = listOf(
        "1–19" to (1..19),
        "20–39" to (20..39),
        "40–59" to (40..59),
        "60–79" to (60..79),
        "80–99" to (80..99),
        "100+" to (100..Int.MAX_VALUE)
    )
    val counts = ranges.map { (label, range) -> label to records.count { it.score in range } }
    val maximum = counts.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    var selected by remember(records) { mutableStateOf<String?>(null) }
    NeonPanel("BREAK DISTRIBUTION") {
        counts.forEach { (label, count) ->
            Row(
                Modifier.fillMaxWidth().clickable { selected = label },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(label, color = if (selected == label) Gold else Cream, fontSize = 9.sp, modifier = Modifier.width(42.dp))
                Box(Modifier.weight(1f).height(11.dp).background(Color.White.copy(alpha = .08f), RoundedCornerShape(6.dp))) {
                    Box(Modifier.fillMaxWidth(count.toFloat() / maximum).fillMaxHeight().background(Gold, RoundedCornerShape(6.dp)))
                }
                Text(count.toString(), color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
            }
        }
        selected?.let { label ->
            Text("$label points  •  ${counts.firstOrNull { it.first == label }?.second ?: 0} breaks", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        } ?: Text("Tap a range to inspect its break count.", color = Muted, fontSize = 9.sp)
    }
}

@Composable
private fun RecordsScreen(archive: MatchArchive, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        ScreenBackHeader("RECORDS", onBack)
        RecordDisplay("♛", "MATCHES PLAYED", archive.totalMatches.toString(), Gold, "Completed open-ended matches")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordDisplayCompact("SHOAIB", "MATCHES WON", archive.shoaibMatchWins.toString(), Color(0xFF35E45D), Modifier.weight(1f))
            RecordDisplayCompact("NAEEM", "MATCHES WON", archive.naeemMatchWins.toString(), Color(0xFFFF555D), Modifier.weight(1f))
        }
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
        Box {
            Image(painterResource(R.drawable.ustaad_content_panel_background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Column(Modifier.fillMaxWidth().background(Color(0x99031D14)).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (label == "FRAMES PLAYED" || label == "MATCHES PLAYED") {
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
}

@Composable
private fun RecordDisplayCompact(player: String, label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier.shadow(12.dp, RoundedCornerShape(18.dp)).border(1.dp, accent.copy(alpha=.9f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF092D20))
    ) {
        Box {
            Image(painterResource(R.drawable.ustaad_content_panel_background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Column(Modifier.fillMaxWidth().background(Color(0x99031D14)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(player, color = Cream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Muted, fontSize = 9.sp)
            Text(value, color = accent, fontSize = 30.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

private fun avatarResource(player: PlayerId, state: AvatarState): Int = when (player) {
    PlayerId.ONE -> when (state) {
        AvatarState.ACTIVE -> R.drawable.shoaib_avatar
        AvatarState.SEATED -> R.drawable.shoaib_player_portrait
        AvatarState.CRYING -> R.drawable.shoaib_crying
        AvatarState.GRINNING -> R.drawable.shoaib_grinning
    }
    PlayerId.TWO -> when (state) {
        AvatarState.ACTIVE -> R.drawable.naeem_avatar
        AvatarState.SEATED -> R.drawable.naeem_player_portrait
        AvatarState.CRYING -> R.drawable.naeem_crying
        AvatarState.GRINNING -> R.drawable.naeem_grinning
    }
}


@Composable
private fun NeonPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(18.dp))
            .border(2.dp, Gold.copy(alpha = .78f), RoundedCornerShape(18.dp))
    ) {
        Image(
            painter = painterResource(R.drawable.ustaad_content_panel_background),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop
        )
        Column(
            Modifier.fillMaxWidth().background(Color(0x88031D14)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Black)
            content()
        }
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
    val compactMode = compact || LocalCompactLayout.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val soundEnabled = LocalSoundEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val action = {
        if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    val shape = RoundedCornerShape(if (compactMode) 13.dp else 17.dp)
    fun shade(factor: Float) = Color(
        red = (accent.red * factor).coerceIn(0f, 1f),
        green = (accent.green * factor).coerceIn(0f, 1f),
        blue = (accent.blue * factor).coerceIn(0f, 1f),
        alpha = 1f
    )
    val face = if (!enabled) Color(0xFF171C1A) else shade(if (outlined) .17f else .22f)
    Surface(
        onClick = action,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = if (compactMode) 48.dp else 54.dp)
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
                .padding(horizontal = if (compactMode) 7.dp else 14.dp, vertical = if (compactMode) 11.dp else 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text,
                color = if (enabled) if (outlined) accent else Cream else Muted.copy(alpha = .55f),
                fontSize = if (compactMode) 10.sp else 13.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

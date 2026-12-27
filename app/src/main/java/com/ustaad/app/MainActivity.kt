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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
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
    DASHBOARD("Home"), SCOREBOARD("Live"), RIVALRY("Head-to-head"), HISTORY("History"), RECORDS("Records"), BACKUP_RESTORE("Backup"), MATCH_SUMMARY("Summary"), STATISTICS("Statistics"), PLAYER_ANALYTICS("Players"), BREAK_DETAILS("Breaks"), FRAME_COMPLETE("Frame Complete")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val store = LocalMatchStore(applicationContext)
        val roomRepository = RoomMatchRepository(applicationContext)
        setContent { UstaadApp(store, roomRepository) }
    }
}



@Composable
fun UstaadApp(store: LocalMatchStore, roomRepository: RoomMatchRepository) {
    val roomScope = rememberCoroutineScope()
    var roomReady by remember { mutableStateOf(false) }
    var startupRecoveryWarning by remember { mutableStateOf<String?>(null) }
    var archive by remember { mutableStateOf(store.loadArchive()) }
    var selectedTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var historyMatchToExpand by remember { mutableStateOf<String?>(null) }
    var startingPlayer by remember { mutableStateOf(PlayerId.ONE) }
    var session by remember { mutableStateOf(store.loadSession()) }
    LaunchedEffect(Unit) {
        val reconciliation = runCatching { roomRepository.reconcile(store) }
        val persistence = runCatching { roomRepository.persist(store) }
        val failure = reconciliation.exceptionOrNull() ?: persistence.exceptionOrNull()
        startupRecoveryWarning = failure?.let {
            "Your local match records remain available, but database synchronisation needs attention. You can retry or continue offline. ${it.message.orEmpty()}"
        }
        archive = store.loadArchive()
        session = store.loadSession()
        roomReady = true
    }
    var pointsText by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(HeadToHeadFilter.WEEKLY) }
    var showEndFrame by remember { mutableStateOf(false) }
    var showNewMatchConfirm by remember { mutableStateOf(false) }
    var showEndMatchConfirm by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(900)
        showSplash = false
    }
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
                RulesEventType.FOUL -> "FOUL: ${it.penalty} penalty points"
                RulesEventType.MISS -> "Legacy miss record"
                RulesEventType.END_VISIT -> "End visit: ${rules.activePlayer}"
                RulesEventType.COLOUR_NOMINATED -> "Colour on: ${it.balls.firstOrNull()}"
                RulesEventType.FREE_BALL_NOMINATED -> "Legacy event"
            }
        } ?: "Rules scoring updated"
        val updated = old.copy(
            players = players,
            activePlayer = rules.activePlayer,
            frameFinished = rules.frameFinished,
            frameWinner = rules.frameWinner,
            frameEvents = old.frameEvents + label,
            snookerRulesState = rules,
            snookerRulesEvents = next.events
        )
        update(MatchSession(updated, previous.undo + MatchEvent(label, old)))
        // The scorer explicitly ends every frame.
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
            LocalCompactLayout provides false,
            LocalSoundEnabled provides false,
            LocalHapticsEnabled provides true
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
                        onBackupRestore = { selectedTab = AppTab.BACKUP_RESTORE }
                    )
                    AppTab.SCOREBOARD -> ScoreboardScreen(
                        session = session,
                        pointsText = pointsText,
                        onPointsChange = { pointsText = it },
                        onAdd = { n -> update(MatchEngine.addVisitPoints(session, n)); pointsText = "" },
                        onFoul = { n -> update(MatchEngine.foul(session, n)) },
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
                        onRulesFoul = { penalty ->
                            val current = session.state
                            current.snookerRulesState?.let { rules ->
                                val engineSession = SnookerRulesSession(rules, current.snookerRulesEvents, matchId = current.matchId, frameId = current.frameId)
                                updateRules(SnookerRulesEngine.foulPenalty(engineSession, penalty))
                            }
                        },
                    )
                    AppTab.RIVALRY -> RivalryScreen(
                        archive = archive,
                        filter = period,
                        onFilter = { period = it },
                        onOpenMatch = { matchId ->
                            historyMatchToExpand = matchId
                            selectedTab = AppTab.HISTORY
                        }
                    )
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
                    AppTab.BACKUP_RESTORE -> BackupRestoreScreen(
                        store = store,
                        onBack = { selectedTab = AppTab.DASHBOARD },
                        onRestore = {
                            archive = store.loadArchive()
                            session = store.loadSession()
                            roomScope.launch { roomRepository.persist(store) }
                            selectedTab = AppTab.DASHBOARD
                        }
                    )
                    AppTab.MATCH_SUMMARY -> MatchSummaryScreen(
                        session = session,
                        archive = archive,
                        onDashboard = { selectedTab = AppTab.DASHBOARD },
                        onNewMatch = { beginNewMatch() },
                        onStatistics = { selectedTab = AppTab.STATISTICS },
                        onAnalytics = { selectedTab = AppTab.PLAYER_ANALYTICS },
                        onHistory = { selectedTab = AppTab.HISTORY }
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
                AppTab.values().filter { it != AppTab.RECORDS && it != AppTab.BACKUP_RESTORE && it != AppTab.MATCH_SUMMARY && it != AppTab.STATISTICS && it != AppTab.PLAYER_ANALYTICS && it != AppTab.BREAK_DETAILS && it != AppTab.FRAME_COMPLETE }.forEach { tab ->
                    val active = selectedTab == tab
                    val glow = when(tab) {
                        AppTab.DASHBOARD -> Gold
                        AppTab.SCOREBOARD -> Color(0xFF38F477)
                        AppTab.RIVALRY -> Color(0xFF43D8FF)
                        AppTab.HISTORY -> Gold
                        AppTab.RECORDS -> Color(0xFFD6A5FF)
                        AppTab.BACKUP_RESTORE -> Gold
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
                            AppTab.BACKUP_RESTORE -> listOf(Color(0xFF6A4C18), Color(0xFF49330F), Color(0xFF2E210B))
                            AppTab.MATCH_SUMMARY -> listOf(Color(0xFF6A4C18), Color(0xFF49330F), Color(0xFF2E210B))
                            AppTab.STATISTICS -> listOf(Color(0xFF0B4563), Color(0xFF082F4B), Color(0xFF051F33))
                            AppTab.PLAYER_ANALYTICS -> listOf(Color(0xFF503365), Color(0xFF352044), Color(0xFF24142F))
                            AppTab.BREAK_DETAILS -> listOf(Color(0xFF624A19), Color(0xFF493512), Color(0xFF2E210B))
                            AppTab.FRAME_COMPLETE -> listOf(Color(0xFF6A4C18), Color(0xFF49330F), Color(0xFF2E210B))
                        }
                        val artwork = when (tab) {
                            AppTab.DASHBOARD -> R.drawable.home_button
                            AppTab.SCOREBOARD -> R.drawable.live_button
                            AppTab.RIVALRY -> R.drawable.head_to_head_button
                            AppTab.HISTORY -> R.drawable.match_history
                            else -> R.drawable.home_button
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(62.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val removeBlackBackdrop = artwork == R.drawable.home_button ||
                                artwork == R.drawable.live_button || artwork == R.drawable.head_to_head_button ||
                                artwork == R.drawable.match_history
                            // painterResource only supports raster images and VectorDrawable XML.
                            // Resolve through Android Resources so other drawable types are supported.
                            // Guard decoding so a bad artwork file can never crash app startup.
                            val artworkContext = LocalContext.current
                            val artworkDrawable = remember(artwork, artworkContext, removeBlackBackdrop) {
                                runCatching {
                                    artworkContext.getDrawable(artwork)?.mutate()?.apply {
                                        if (removeBlackBackdrop) {
                                            colorFilter = android.graphics.ColorMatrixColorFilter(
                                                android.graphics.ColorMatrix(floatArrayOf(
                                                    1f, 0f, 0f, 0f, 0f,
                                                    0f, 1f, 0f, 0f, 0f,
                                                    0f, 0f, 1f, 0f, 0f,
                                                    1.5f, 1.5f, 1.5f, 0f, -0.42f
                                                ))
                                            )
                                        }
                                    }
                                }.getOrNull()
                            }
                            if (artworkDrawable != null) {
                                Box(
                                    modifier = Modifier.fillMaxSize().drawBehind {
                                        val intrinsicWidth = artworkDrawable.intrinsicWidth
                                        val intrinsicHeight = artworkDrawable.intrinsicHeight
                                        val sourceWidth = if (intrinsicWidth > 0) intrinsicWidth.toFloat() else size.width
                                        val sourceHeight = if (intrinsicHeight > 0) intrinsicHeight.toFloat() else size.height
                                        val scale = minOf(size.width / sourceWidth, size.height / sourceHeight)
                                        val drawWidth = (sourceWidth * scale).toInt()
                                        val drawHeight = (sourceHeight * scale).toInt()
                                        val left = (size.width.toInt() - drawWidth) / 2
                                        val top = (size.height.toInt() - drawHeight) / 2
                                        artworkDrawable.setBounds(left, top, left + drawWidth, top + drawHeight)
                                        drawIntoCanvas { canvas ->
                                            artworkDrawable.draw(canvas.nativeCanvas)
                                        }
                                    }
                                )
                            } else {
                                // Keep navigation usable if an individual artwork asset is invalid.
                                Box(
                                    modifier = Modifier.fillMaxSize()
                                        .background(Color(0xFF17231B)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tab.label.uppercase(),
                                        color = Gold,
                                        style = MaterialTheme.typography.labelMedium
                                    )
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
    }

    startupRecoveryWarning?.let { warning ->
        AlertDialog(
            onDismissRequest = { startupRecoveryWarning = null },
            title = { Text("LOCAL DATA RECOVERY") },
            text = { Text(warning) },
            confirmButton = {
                TextButton(onClick = { startupRecoveryWarning = null }) { Text("CONTINUE OFFLINE") }
            },
            dismissButton = {
                TextButton(onClick = {
                    roomScope.launch {
                        val retry = runCatching {
                            roomRepository.reconcile(store)
                            roomRepository.persist(store)
                        }
                        startupRecoveryWarning = retry.exceptionOrNull()?.let {
                            "Database synchronisation is still unavailable. Your local records remain available. ${it.message.orEmpty()}"
                        }
                        archive = store.loadArchive()
                        session = store.loadSession()
                    }
                }) { Text("RETRY") }
            }
        )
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
                ArtworkButton(R.drawable.action_cancel, "Continue match", { showEndMatchConfirm = false }, Modifier.width(112.dp), removeBlackBackdrop = true)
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
        fun recordFrameWinner(winner: PlayerId) {
            val rules = session.state.snookerRulesState
            if (rules != null) {
                updateRules(SnookerRulesSession(
                    rules.copy(frameFinished = true, frameWinner = winner),
                    session.state.snookerRulesEvents,
                    matchId = session.state.matchId,
                    frameId = session.state.frameId
                ))
            } else {
                update(MatchEngine.finishFrame(session, winner))
            }
            selectedTab = AppTab.FRAME_COMPLETE
        }
        AlertDialog(
            onDismissRequest = { showEndFrame = false },
            title = { Text(if (tied) "FRAME CANNOT BE TIED" else "End frame?") },
            text = { Text(if (tied) "A frame can only be recorded when one player has more points. Correct the score before ending the frame." else "Confirm the frame has finished. The higher-scoring player will be recorded as winner.") },
            confirmButton = {
                if (tied) {
                    TextButton(onClick = { showEndFrame = false }) { Text("CLOSE") }
                } else {
                    ArtworkButton(R.drawable.action_confirm, "Confirm frame", {
                        showEndFrame = false
                        recordFrameWinner(if (state.player(PlayerId.ONE).score > state.player(PlayerId.TWO).score) PlayerId.ONE else PlayerId.TWO)
                    }, Modifier.width(112.dp))
                }
            },
            dismissButton = { ArtworkButton(R.drawable.action_cancel, "Cancel", { showEndFrame = false }, Modifier.width(112.dp)) }
        )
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
    Box(
        Modifier.fillMaxSize().background(Baize),
        contentAlignment = Alignment.Center
    ) {
        // Fill the unused letterbox area with a cropped background layer.
        // The foreground layer remains complete and undistorted, so neither person is cropped.
        Image(
            painterResource(R.drawable.ustaad_splash_screen),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Image(
            painterResource(R.drawable.ustaad_splash_screen),
            contentDescription = "USTAAD splash screen",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
        CircularProgressIndicator(
            color = Gold,
            strokeWidth = 2.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 34.dp)
                .size(24.dp)
        )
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
        DashboardImageTile(R.drawable.next_frame_button, "NEXT FRAME", "Continue the open-ended match", onNextFrame, removeBlackBackdrop = true)
        DashboardImageTile(R.drawable.action_end_match, "END MATCH", "Finish and view match summary", onEndMatch)
    }
}

@Composable
private fun PlayerVisitBreakdown(title: String, visits: List<BreakDetailItem>, accent: Color) {
    val orderedVisits = visits.sortedBy { it.timestampMillis }
    NeonPanel("$title  •  ${orderedVisits.size} VISITS") {
        if (orderedVisits.isEmpty()) {
            Text("No scoring visits recorded yet.", color = Muted, fontSize = 11.sp)
        } else {
            orderedVisits.forEachIndexed { index, item ->
                val visitNumber = orderedVisits.take(index).count { it.frameId == item.frameId } + 1
                Column(
                    Modifier.fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = .45f), RoundedCornerShape(10.dp))
                        .background(Color(0x55031D14), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("VISIT $visitNumber  •  FRAME ${item.frameId.substringAfterLast("frame-", "1")}", color = accent, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Text("+${item.score} POINTS", color = Gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    item.events.filter { it.type == RulesEventType.POT }.forEach { event ->
                        val ballSequence = event.balls.flatMap { ball ->
                            if (ball == SnookerBall.RED) List(event.redCount) { "RED" } else listOf(ball.name)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(ballSequence.joinToString("  •  "), color = Cream, fontSize = 10.sp, modifier = Modifier.weight(1f))
                            Text("+${event.points}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                    item.events.filter { it.type == RulesEventType.FOUL }.forEach { event ->
                        Text("FOUL  •  ${event.penalty} penalty points", color = Color(0xFFFF8585), fontSize = 10.sp)
                    }
                    Text(
                        Instant.ofEpochMilli(item.timestampMillis).atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm")),
                        color = Muted, fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakDetailsScreen(archive: MatchArchive, session: MatchSession, onBack: () -> Unit) {
    val breaks = remember(archive, session.state.snookerRulesEvents) { buildBreakDetails(archive, session) }
    val shoaibBreaks = breaks.filter { it.player == PlayerId.ONE }
    val naeemBreaks = breaks.filter { it.player == PlayerId.TWO }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        ScreenBackHeader("BREAK DETAILS", onBack)
        Text("${breaks.size} recorded visits across both players", color = Muted, fontSize = 11.sp)
        PlayerVisitBreakdown("SHOAIB", shoaibBreaks, Color(0xFF42F477))
        PlayerVisitBreakdown("NAEEM", naeemBreaks, Color(0xFFFF777C))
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
    val shoaibFouls = events.count { it.type == RulesEventType.FOUL && it.player == PlayerId.ONE }
    val naeemFouls = events.count { it.type == RulesEventType.FOUL && it.player == PlayerId.TWO }
    val allBreakRecords = buildBreakDetails(archive, session)
    val breakRecords = if (career) allBreakRecords else allBreakRecords.filter { it.matchId == current.matchId }
    val shoaibBreaks = breakRecords.filter { it.player == PlayerId.ONE }
    val naeemBreaks = breakRecords.filter { it.player == PlayerId.TWO }
    val shoaibAverageBreak = if (shoaibBreaks.isEmpty()) 0 else shoaibBreaks.sumOf { it.score } / shoaibBreaks.size
    val naeemAverageBreak = if (naeemBreaks.isEmpty()) 0 else naeemBreaks.sumOf { it.score } / naeemBreaks.size
    fun potsFor(player: PlayerId) = SnookerBall.values().associateWith { ball ->
        events.filter { it.type == RulesEventType.POT && it.player == player }.sumOf { event ->
            if (ball == SnookerBall.RED) {
                if (SnookerBall.RED in event.balls) event.redCount.coerceAtLeast(1) else 0
            } else {
                event.balls.count { it == ball }
            }
        }
    }
    val shoaibPots = potsFor(PlayerId.ONE)
    val naeemPots = potsFor(PlayerId.TWO)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenBackHeader("MATCH STATISTICS", onBack)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ArtworkButton(
                R.drawable.career_button, "Career", { career = true },
                Modifier.weight(1f), selected = career
            )
            ArtworkButton(
                R.drawable.current_match_button, "Current match", { career = false },
                Modifier.weight(1f), selected = !career
            )
        }
        Text(
            if (career) "CAREER STATISTICS • ALL COMPLETED FRAMES" else "CURRENT MATCH STATISTICS",
            color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold
        )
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
            RecordDisplayCompact("SHOAIB", "FOULS", shoaibFouls.toString(), Color(0xFF35E45D), Modifier.weight(1f))
            RecordDisplayCompact("NAEEM", "FOULS", naeemFouls.toString(), Color(0xFFFF555D), Modifier.weight(1f))
        }
        NeonPanel("SHOAIB • POTS BY COLOUR") { StatisticsBarChart(shoaibPots) }
        NeonPanel("NAEEM • POTS BY COLOUR") { StatisticsBarChart(naeemPots) }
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
                if (ball == SnookerBall.RED) {
                    if (SnookerBall.RED in event.balls) event.redCount.coerceAtLeast(1) else 0
                } else {
                    event.balls.count { it == ball }
                }
            }
    }
    val playerBreaks = buildBreakDetails(archive, session).filter { it.player == player }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenBackHeader("PLAYER ANALYTICS", onBack)
        Row(
            Modifier.fillMaxWidth().height(94.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DashboardImageTile(
                R.drawable.shoaib_button, "SHOAIB", "", { player = PlayerId.ONE },
                Modifier.weight(1f).fillMaxHeight(),
                selected = player == PlayerId.ONE
            )
            DashboardImageTile(
                R.drawable.naeem_button, "NAEEM", "", { player = PlayerId.TWO },
                Modifier.weight(1f).fillMaxHeight(),
                selected = player == PlayerId.TWO
            )
        }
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
    onNewMatch: () -> Unit,
    onStatistics: () -> Unit,
    onAnalytics: () -> Unit,
    onHistory: () -> Unit
) {
    val state = session.state
    val shoaib = state.player(PlayerId.ONE)
    val naeem = state.player(PlayerId.TWO)
    val completedFrames = archive.frames.filter { it.matchId == state.matchId }
    val matchRecord = archive.matches.firstOrNull { it.matchId == state.matchId }
    val completedAtMillis = matchRecord?.completedAtMillis
        ?: completedFrames.maxOfOrNull { it.completedAtMillis }
        ?: 0L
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
            if (completedAtMillis > 0L) {
                Text(
                    "COMPLETED  •  ${Instant.ofEpochMilli(completedAtMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}",
                    color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold
                )
            }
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ArtworkButton(R.drawable.statistics_button, "Statistics", onStatistics, Modifier.weight(1f))
            ArtworkButton(R.drawable.player_analytics_button, "Player analytics", onAnalytics, Modifier.weight(1f))
            ArtworkButton(R.drawable.match_history, "History", onHistory, Modifier.weight(1f))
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
    onBackupRestore: () -> Unit
) {
    val state = session.state
    val active = !state.matchFinished && (
        state.frameNumber > 1 || state.player(PlayerId.ONE).score > 0 ||
        state.player(PlayerId.TWO).score > 0 || state.frameEvents.isNotEmpty()
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 620.dp
        val portraitSize = if (compact) 56.dp else 70.dp
        val selectorHeight = if (compact) 54.dp else 64.dp
        val tileHeight = ((maxHeight - portraitSize - selectorHeight - 92.dp) / 3)
            .coerceIn(68.dp, 140.dp)
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth().height(portraitSize + 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Image(painterResource(R.drawable.shoaib_player_portrait), "Shoaib", Modifier.size(portraitSize).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text("SHOAIB", color = Gold, fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.Black)
                }
                Text("VS", color = Gold, fontSize = if (compact) 17.sp else 20.sp, fontWeight = FontWeight.Black)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Image(painterResource(R.drawable.naeem_player_portrait), "Naeem", Modifier.size(portraitSize).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text("NAEEM", color = Gold, fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.Black)
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("WHO BREAKS OFF?", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Row(Modifier.fillMaxWidth().height(selectorHeight), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    DashboardImageTile(R.drawable.shoaib_breaks_button, "Shoaib's break", "", { onStartingPlayerChange(PlayerId.ONE) }, Modifier.weight(1f).fillMaxHeight(), selected = startingPlayer == PlayerId.ONE)
                    DashboardImageTile(R.drawable.naeem_breaks_button, "Naeem's break", "", { onStartingPlayerChange(PlayerId.TWO) }, Modifier.weight(1f).fillMaxHeight(), selected = startingPlayer == PlayerId.TWO)
                }
            }
            val actions = listOf(
                Triple(R.drawable.action_new_match, "New Match", onNewMatch),
                Triple(R.drawable.action_resume_match, "Resume Match", onResume),
                Triple(R.drawable.action_statistics, "Statistics", onStatistics),
                Triple(R.drawable.action_records, "Records", onRecords),
                Triple(R.drawable.screen_all_matches, "Match History", onHistory),
                Triple(R.drawable.action_confirm, "Backup & Restore", onBackupRestore),
                Triple(R.drawable.head_to_head_button, "Head to Head", onHeadToHead),
                Triple(R.drawable.player_analytics_button, "Player Analytics", onPlayerAnalytics),
                Triple(R.drawable.screen_frame_details, "Break Details", onBreakDetails)
            )
            actions.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().height(tileHeight), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { (image, label, callback) ->
                        DashboardImageTile(
                            image, label, "", callback,
                            Modifier.weight(1f).fillMaxHeight(),
                            enabled = label != "Resume Match" || active,
                            removeBlackBackdrop = image == R.drawable.screen_all_matches || image == R.drawable.screen_frame_details
                        )
                    }
                }
            }
        }
    }
}

// The checked-in artwork is the authoritative image set. The optional
// *_clean variants are not present in this project revision, so keep the
// original resource IDs rather than referencing generated, missing resources.
private fun cleanArtworkResource(image: Int): Int = image

@Composable
private fun DashboardImageTile(
    image: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.height(146.dp),
    selected: Boolean = false,
    enabled: Boolean = true,
    removeBlackBackdrop: Boolean = false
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
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(0.dp),
        color = Color.Transparent
    ) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(cleanArtworkResource(image)),
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                colorFilter = if (removeBlackBackdrop) ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                                        1f, 0f, 0f, 0f, 0f,
                                        0f, 1f, 0f, 0f, 0f,
                                        0f, 0f, 1f, 0f, 0f,
                                        1.5f, 1.5f, 1.5f, 0f, -0.42f
                                    ))) else null
            )
            if (selected) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(Color(0xFF39F477)))
        }
    }
}

@Composable
private fun ArtworkButton(
    image: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    removeBlackBackdrop: Boolean = false
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val soundEnabled = LocalSoundEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val action = {
        if (enabled) {
            if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        }
    }
    Box(
        modifier = modifier
            .height(if (LocalCompactLayout.current) 66.dp else 74.dp)
            .clickable(enabled = enabled, onClick = action),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(cleanArtworkResource(image)),
            contentDescription = label,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            colorFilter = if (removeBlackBackdrop) ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                                        1f, 0f, 0f, 0f, 0f,
                                        0f, 1f, 0f, 0f, 0f,
                                        0f, 0f, 1f, 0f, 0f,
                                        1.5f, 1.5f, 1.5f, 0f, -0.42f
                                    ))) else null
        )
        if (selected) {
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth(.82f).height(3.dp)
                    .background(Gold, RoundedCornerShape(2.dp))
            )
        }
    }
}


@Composable
private fun BackupRestoreScreen(
    store: LocalMatchStore,
    onBack: () -> Unit,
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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("BACKUP & RESTORE", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
            ArtworkButton(R.drawable.action_back, "Back", onBack, Modifier.width(88.dp))
        }
        NeonPanel("PROTECT MATCH RECORDS") {
            Text("Export a backup file or copy the JSON. Restore validates the complete archive and active match before changing anything.", color = Cream, fontSize = 11.sp)
            NeonActionButton("SAVE BACKUP FILE", { backupFileLauncher.launch("USTAAD-backup.json") }, Modifier.fillMaxWidth(), Gold)
            NeonActionButton("RESTORE FROM FILE", { restoreFileLauncher.launch(arrayOf("application/json")) }, Modifier.fillMaxWidth(), Color(0xFF43D8FF))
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
    onRulesFoul: (Int) -> Unit
) {
    var showFoulEntry by remember { mutableStateOf(false) }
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("FRAME ${state.frameNumber}", color = Gold, fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text(if (rules != null) "BALL-BY-BALL" else "MATCH CENTRE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayerScorePanel(leftPlayer, playerPortraitResource(leftId),
                state.activePlayer == leftId, true, Modifier.weight(1f))
            PlayerScorePanel(rightPlayer, playerPortraitResource(rightId),
                state.activePlayer == rightId, false, Modifier.weight(1f))
        }

        if (rules == null) {
            if (leftPlayer.score == 0 && rightPlayer.score == 0 && !state.frameFinished) {
                ArtworkButton(R.drawable.live_button, "Live scoring", onStartRules, Modifier.fillMaxWidth())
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
            Column(horizontalAlignment = Alignment.Start) {
                Text("CURRENT BREAK", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(rules.currentBreak.toString(), color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Black)
            }
            Text("POT A BALL", color = Gold, fontWeight = FontWeight.Black, fontSize = 12.sp)
            val ballRows = listOf(
                listOf(SnookerBall.RED, SnookerBall.YELLOW, SnookerBall.GREEN, SnookerBall.BROWN),
                listOf(SnookerBall.BLUE, SnookerBall.PINK, SnookerBall.BLACK)
            )
            ballRows.forEachIndexed { index, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally)) {
                    row.forEach { ball ->
                        SnookerBallButton(
                            ball,
                            enabled = !rules.frameFinished,
                            onClick = { onPotBall(ball, if (ball == SnookerBall.RED) 1 else 0) }
                        )
                    }
                    if (index == 1) CueBallButton(enabled = !rules.frameFinished, onClick = onEndVisit)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtworkButton(R.drawable.action_foul, "Foul", { showFoulEntry = true }, Modifier.weight(1f), enabled = !rules.frameFinished)
                ArtworkButton(R.drawable.action_undo, "Undo", onUndo, Modifier.weight(1f), enabled = session.undo.isNotEmpty())
            }
            if (showFoulEntry && !rules.frameFinished) {
                Column(
                    Modifier.fillMaxWidth()
                        .border(1.dp, Gold.copy(alpha = .75f), RoundedCornerShape(12.dp))
                        .background(Color(0xAA031D14), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("SELECT FOUL PENALTY", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (4..7).forEach { penalty ->
                            val artwork = when (penalty) {
                                4 -> R.drawable.foul_4
                                5 -> R.drawable.foul_5
                                6 -> R.drawable.foul_6
                                else -> R.drawable.foul_7
                            }
                            Column(
                                Modifier.weight(1f).clickable {
                                    onRulesFoul(penalty)
                                    showFoulEntry = false
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Image(
                                    painter = painterResource(artwork),
                                    contentDescription = "Award $penalty foul points",
                                    modifier = Modifier.fillMaxWidth().height(62.dp),
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                                        1f, 0f, 0f, 0f, 0f,
                                        0f, 1f, 0f, 0f, 0f,
                                        0f, 0f, 1f, 0f, 0f,
                                        1.5f, 1.5f, 1.5f, 0f, -0.42f
                                    )))
                                )
                                Text("$penalty POINTS", color = Cream, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            if (rules.frameFinished) {
                Text("FRAME RECORDED", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
                ArtworkButton(R.drawable.next_frame_button, "Next frame", onNewFrame, Modifier.fillMaxWidth(), removeBlackBackdrop = true)
            }
        }
        if (state.frameFinished && rules == null) ArtworkButton(R.drawable.next_frame_button, "Next frame", onNewFrame, Modifier.fillMaxWidth())
        else if (!state.frameFinished) ArtworkButton(R.drawable.end_frame_button, "End frame", onEnd, Modifier.fillMaxWidth())
        if (rules != null && !rules.frameFinished) {
            Text("UNDO restores the previous score, table state and event history.", color = Muted, fontSize = 9.sp)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ArtworkButton(R.drawable.action_end_match, "End match", onEndMatch, Modifier.width(240.dp))
        }
    }
}

@Composable
private fun CueBallButton(enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier.size(66.dp),
        tonalElevation = 0.dp
    ) {
        Image(
            painter = painterResource(R.drawable.ball_white),
            contentDescription = "Cue ball • End visit",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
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
        modifier = Modifier.size(66.dp),
        tonalElevation = 0.dp
    ) {
        Image(
            painter = painterResource(ballResource(ball)),
            contentDescription = ball.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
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

@Composable
private fun RivalryScreen(
    archive: MatchArchive,
    filter: HeadToHeadFilter,
    onFilter: (HeadToHeadFilter) -> Unit,
    onOpenMatch: (String) -> Unit
) {
    // Head-to-head is a frame-winner comparison, so it updates as soon as a
    // frame is completed. It must not wait for the whole open-ended match to end.
    val period = when (filter) {
        HeadToHeadFilter.WEEKLY -> RivalryPeriod.WEEKLY
        HeadToHeadFilter.MONTHLY -> RivalryPeriod.MONTHLY
        HeadToHeadFilter.YEARLY -> RivalryPeriod.YEARLY
    }
    val wins = RivalryStats.calculate(archive.frames, period)
    val buckets = frameArchiveBuckets(archive.frames, filter)
    val chart = Triple(
        buckets.second.map { bucket -> bucket.count { it.winner == PlayerId.ONE } },
        buckets.second.map { bucket -> bucket.count { it.winner == PlayerId.TWO } },
        buckets.first
    )
    var selectedBucket by remember(filter, archive.frames) { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("HEAD TO HEAD", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            HeadToHeadFilter.values().forEach { option ->
                ArtworkButton(
                    image = when (option) {
                        HeadToHeadFilter.WEEKLY -> R.drawable.weekly_statistics
                        HeadToHeadFilter.MONTHLY -> R.drawable.monthly_statistics
                        HeadToHeadFilter.YEARLY -> R.drawable.yearly_statistics
                    },
                    label = option.name,
                    onClick = { onFilter(option) },
                    modifier = Modifier.weight(1f),
                    selected = filter == option,
                    removeBlackBackdrop = true
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RivalryPlayer(PlayerId.ONE, wins.shoaib, wins.leader() == PlayerId.ONE)
            Text("VS", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
            RivalryPlayer(PlayerId.TWO, wins.naeem, wins.leader() == PlayerId.TWO)
        }
        if (wins.shoaib + wins.naeem == 0) {
            Text("NO COMPLETED FRAMES IN THIS PERIOD", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        } else {
            val total = wins.shoaib + wins.naeem
            val shPercent = wins.shoaib * 100 / total
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SHO  $shPercent%", color = Color(0xFF42F477), fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text("FRAME WIN RATIO", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text("NAE  ${100-shPercent}%", color = Color(0xFFFF6268), fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
            Row(Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF7B343A))) {
                Box(Modifier.weight(wins.shoaib.toFloat().coerceAtLeast(.001f)).fillMaxHeight().background(Color(0xFF35E96C)))
                Box(Modifier.weight(wins.naeem.toFloat().coerceAtLeast(.001f)).fillMaxHeight().background(Color(0xFFFF555D)))
            }
        }
        NeonPanel("FRAMES WON • ${filter.name}") {
            Text("COMPLETED FRAMES IN THIS PERIOD", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            RivalryBarChart(chart.first, chart.second, chart.third) { selectedBucket = it }
            val selectedFrames = buckets.second.getOrNull(selectedBucket).orEmpty()
            if (selectedFrames.isNotEmpty()) {
                val matchIds = selectedFrames.map { it.matchId }.toSet()
                val shPoints = selectedFrames.sumOf { it.shoaibScore }
                val naPoints = selectedFrames.sumOf { it.naeemScore }
                val shFramesWon = selectedFrames.count { it.winner == PlayerId.ONE }
                val naFramesWon = selectedFrames.count { it.winner == PlayerId.TWO }
                val latestMatchId = selectedFrames.maxByOrNull { it.completedAtMillis }?.matchId
                val latestMatchFrames = archive.frames.filter { it.matchId == latestMatchId }
                Text(
                    "${chart.third.getOrNull(selectedBucket) ?: "SELECTED PERIOD"}  •  ${selectedFrames.size} FRAMES",
                    color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecordDisplayCompact("SHO", "FRAMES WON", shFramesWon.toString(), Color(0xFF35E45D), Modifier.weight(1f))
                    RecordDisplayCompact("NAE", "FRAMES WON", naFramesWon.toString(), Color(0xFFFF555D), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("PERIOD POINTS SCORED", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("$shPoints  -  $naPoints", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    "LATEST MATCH  •  ${latestMatchFrames.size} COMPLETED FRAMES",
                    color = Cream, fontSize = 10.sp, fontWeight = FontWeight.Bold
                )
                latestMatchId?.let { matchId ->
                    ArtworkButton(
                        R.drawable.screen_all_matches,
                        "Open selected match",
                        { onOpenMatch(matchId) },
                        Modifier.fillMaxWidth()
                    )
                }
            } else {
                Text("Select a period on the chart to see its frame breakdown here.", color = Muted, fontSize = 10.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(Color(0xFF28E45D), "Shoaib")
                LegendDot(Color(0xFFFF4A50), "Naeem")
                Spacer(Modifier.weight(1f))
                Text("${wins.shoaib + wins.naeem} completed frames", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

private fun frameArchiveBuckets(
    frames: List<FrameRecord>,
    filter: HeadToHeadFilter
): Pair<List<String>, List<List<FrameRecord>>> {
    val today = LocalDate.now()
    val labels = when (filter) {
        HeadToHeadFilter.WEEKLY -> listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
        HeadToHeadFilter.MONTHLY -> (1..6).map { "W$it" }
        HeadToHeadFilter.YEARLY -> listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
    }
    val buckets = List(labels.size) { mutableListOf<FrameRecord>() }
    frames.forEach { frame ->
        val date = Instant.ofEpochMilli(frame.completedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val inPeriod = when (filter) {
            HeadToHeadFilter.WEEKLY -> date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)) ==
                today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            HeadToHeadFilter.MONTHLY -> date.year == today.year && date.monthValue == today.monthValue
            HeadToHeadFilter.YEARLY -> date.year == today.year
        }
        if (!inPeriod) return@forEach
        val index = when (filter) {
            HeadToHeadFilter.WEEKLY -> date.dayOfWeek.value - 1
            HeadToHeadFilter.MONTHLY -> {
                val firstDayOffset = today.withDayOfMonth(1).dayOfWeek.value - 1
                ((date.dayOfMonth - 1 + firstDayOffset) / 7).coerceIn(0, 5)
            }
            HeadToHeadFilter.YEARLY -> date.monthValue - 1
        }
        buckets[index] += frame
    }
    return labels to buckets.map { it.toList() }
}

@Composable
private fun RivalryPlayer(player: PlayerId, wins: Int, leader: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (leader) "👑" else " ", fontSize = 30.sp)
        Image(
            painterResource(playerPortraitResource(player)),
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
    val matchIds = (archive.matches.map { it.matchId } + archive.frames.map { it.matchId }).distinct()
        .sortedByDescending { matchId ->
            archive.matches.firstOrNull { it.matchId == matchId }?.completedAtMillis
                ?: archive.frames.filter { it.matchId == matchId }.maxOfOrNull { it.completedAtMillis }
                ?: 0L
        }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("MATCH HISTORY", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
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
                    item(key = "summary-$matchId") {
                        val shoaibHighest = frames.maxOfOrNull { it.shoaibHighestBreak } ?: 0
                        val naeemHighest = frames.maxOfOrNull { it.naeemHighestBreak } ?: 0
                        val shoaibFouls = frames.sumOf { frame -> frame.scoringEvents.filter { it.type == RulesEventType.FOUL && it.player == PlayerId.ONE }.sumOf { it.penalty } }
                        val naeemFouls = frames.sumOf { frame -> frame.scoringEvents.filter { it.type == RulesEventType.FOUL && it.player == PlayerId.TWO }.sumOf { it.penalty } }
                        NeonPanel("MATCH SUMMARY") {
                            Text("FINAL SCORE  •  SHOAIB  $sh  -  $na  NAEEM", color = Cream, fontSize = 15.sp, fontWeight = FontWeight.Black)
                            HorizontalDivider(color = Gold.copy(alpha=.28f))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("SHOAIB", color = Color(0xFF40E76D), fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    Text("Highest break  $shoaibHighest", color = Cream, fontSize = 12.sp)
                                    Text("Foul points  $shoaibFouls", color = Muted, fontSize = 12.sp)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("NAEEM", color = Color(0xFFFF666B), fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    Text("Highest break  $naeemHighest", color = Cream, fontSize = 12.sp)
                                    Text("Foul points  $naeemFouls", color = Muted, fontSize = 12.sp)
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

}

@Composable
private fun ScreenBackHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black)
        ArtworkButton(R.drawable.action_home, "Back to dashboard", onBack, Modifier.width(84.dp))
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
    Box(
        Modifier.fillMaxWidth().height(270.dp)
            .shadow(10.dp, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.wreath),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth(.72f).height(270.dp)
                .border(1.5.dp, accent.copy(alpha = .9f), RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Fit
        )
        Column(
            Modifier.fillMaxWidth().background(Color(0x3300190F)).padding(horizontal = 58.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(icon, color = Color(0xFFFFE2A0), fontSize = 24.sp)
            Text(label, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(value, color = accent, fontSize = 42.sp, fontWeight = FontWeight.Black)
            Text(subtitle, color = Color(0xFFB9D0C2), fontSize = 10.sp)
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

private fun playerPortraitResource(player: PlayerId): Int = when (player) {
    PlayerId.ONE -> R.drawable.shoaib_player_portrait
    PlayerId.TWO -> R.drawable.naeem_player_portrait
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
            .heightIn(min = if (compactMode) 58.dp else 64.dp)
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
                .padding(horizontal = if (compactMode) 7.dp else 14.dp, vertical = if (compactMode) 13.dp else 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text,
                color = if (enabled) if (outlined) accent else Cream else Muted.copy(alpha = .55f),
                fontSize = if (compactMode) 11.sp else 14.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

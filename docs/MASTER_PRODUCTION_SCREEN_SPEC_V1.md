# USTAAD Master Production Screen Specification V1.0

Status: Approved product baseline; implementation work in progress.

## Product decisions

- Fixed players: Shoaib and Naeem only.
- Open-ended matches; no best-of selector and no frame limit.
- One combined live scoreboard and scoring interface.
- Record every pot, miss, foul, penalty, visit, break, frame, correction and relevant timestamp.
- No match replay screen.
- No match report screen.
- Visual-first interface: large controls, ball imagery, player cards, graphs and short labels. Avoid explanatory paragraphs.
- Offline-first operation and reliable recovery.

## Visual system

| Token | Value | Use |
|---|---|---|
| Emerald | #073B29 | Primary background |
| Deep green | #041C14 | Recessed panels |
| Gold | #D6B45E | Primary accent and borders |
| Light gold | #F3D98D | Highlights |
| White | #FFFFFF | Main text and scores |
| Soft grey | #A9B7AD | Secondary information |

Use one consistent USTAAD wordmark, crown/laurel artwork, header, gold separator, rounded panel treatment and typography system. Reuse components rather than drawing independent variants per screen. Maintain at least 48dp touch targets. Keep the normal live scoring screen usable without scrolling on supported phone sizes.

## Approved screen inventory

1. Splash
2. Dashboard / Match Centre
3. New Match Setup
4. Live Match Scoring
5. Foul Entry
6. Frame Complete
7. Match Summary
8. Match Statistics
9. Head-to-Head
10. Match History
11. Break Details
12. Player Analytics
13. Settings
14. Confirmations and Shortcuts

Do not add replay or match-report screens.

## Screen requirements

### 01 Splash
Full-screen emerald background; approved gold crown/laurel and USTAAD identity; snooker-ball artwork; compact loading indicator. Initialise local data, load preferences and recover an unfinished match before navigating. Provide a recoverable error state if loading fails.

### 02 Dashboard / Match Centre
Consistent brand header and settings shortcut; Shoaib and Naeem portrait/VS panel; four primary tiles (New Match, Statistics, Head to Head, History); latest completed match card; five-icon navigation. Show a prominent Resume Match tile whenever an unfinished match exists. All figures must come from stored records.

### 03 New Match Setup
Show the two fixed player portraits and VS emblem. Provide only starting-player selection (Shoaib or Naeem) and Start Match. No player selector, player creation, best-of or frame-count setting. Create a unique match, frame 1, zero scores and frame wins, selected breaker/active player, initial reds-on state, then persist before opening live scoring.

### 04 Live Match Scoring
This is the primary operating screen. Use a compact header with back, USTAAD brand and overflow menu; frame-win totals and current frame number; two player scorecards with large scores and unmistakable active-player highlight; current-break panel; reds-remaining and ball-on indicators; seven individual glossy ball controls; compact recent-pot sequence; and four bottom controls: Undo, Foul, Miss, End Visit.

Ball controls: Red=1, Yellow=2, Green=3, Brown=4, Blue=5, Pink=6, Black=7. Each tap must be validated against the rules engine, create exactly one event, update score/break/table state/sequence and persist atomically. Do not ask for confirmation for ordinary pots. Illegal taps must not mutate state and must show a brief visual cue. Tapping a recent pot opens its event detail. The overflow menu contains Pause, Match Statistics, Save and Exit, End Match.

The normal layout must fit without scrolling. Priority order: scorecards, frame indicator, current break, ball-on state, seven balls, recent sequence, bottom controls. Decorative elements shrink before controls.

Undo restores the complete preceding state, including score, break, ball-on, reds, visit, active player, event history and derived statistics. Foul opens foul entry. Miss records an unsuccessful attempt and does not award points unless the foul workflow records a foul. End Visit closes the visit, records its completion and passes play to the opponent.

### 05 Foul Entry
Compact visual foul workflow with offender, ball-on, ball involved, foul type, validated penalty and recipient. Foul types include failure to hit ball on, wrong ball, cue ball in pocket, touching/moving a ball, double hit, push shot, jump shot and other. Support relevant free-ball, replacement and replay decisions. Penalty is calculated/validated by the rules engine, not selected as an arbitrary 4–7 value. Show a concise confirmation summary before committing.

### 06 Frame Complete
Gold trophy/laurel, frame number, both player portraits, final scores and winner highlight. Next Frame creates the next frame and alternates the breaker according to the existing product rule; Summary opens match summary. Only the rules engine may confirm frame completion, including final-colour and re-spotted-black situations.

### 07 Match Summary
Completed match result, portraits, final frame-win score, winner, date and duration. Three visual analytical tiles open match statistics, scoring distribution and performance comparison. Only show final result after explicit End Match confirmation. Preserve incomplete-frame state and distinguish completed frames from the unfinished frame.

### 08 Match Statistics
Match/Career selector; player comparison; wins; highest and average breaks; fouls; pot distribution; interactive graphs for break distribution, points per frame, break trends and scoring colours. Every figure must be traceable to event records and every graph point must be inspectable.

### 09 Head-to-Head
Player portraits and VS; match wins and win percentage; match-by-match graph; total matches, frames and highest breaks. Filters: all-time, last five, last ten and date range. Tapping a point opens the corresponding match. Use consistent denominators and exclude unfinished matches from completed-match win rates.

### 10 Match History
Newest-first visual match cards with portraits, final frame-win score, date and winner. Filters for all, wins, losses and date range/statistics. Tap opens summary/details. Deletion requires confirmation and must update derived statistics without leaving orphaned records.

### 11 Break Details
Player, break score, frame/match context, chronological coloured-ball sequence, pot count, duration when measurable and previous/next break navigation. Each ball opens its original event.

### 12 Player Analytics
Shoaib/Naeem selector and four interactive graph panels: break trend, break distribution, pots by colour and performance trend. Expanded graph view should remain visual-first. Never fabricate missing data.

### 13 Settings
Six visual tiles: Theme, Sound, Haptic, Layout, Backup, About. Persist settings. Default theme remains emerald/gold. Sound and haptic controls are optional preferences. Backup/restore must validate integrity and never silently overwrite a newer valid archive.

### 14 Confirmations and Shortcuts
Reusable overlays for pause/resume, end match, destructive actions and exceptional corrections. Ordinary pot undo is immediate; confirmation is reserved for destructive or ambiguous operations. Cancel leaves state unchanged.

## Live scoring interaction contract

- The UI sends an intent to the domain rules engine; it does not implement snooker rules.
- A successful pot is a single atomic event.
- Red/colour sequence, colour respotting, final clearance, free-ball nomination, foul penalty, miss/foul-and-miss, touching ball, replacement/replay decisions and re-spotted black must be represented explicitly.
- A miss is not automatically a foul.
- A foul penalty is at least four and may be higher according to the ball on and ball involved; calculate from the official rules.
- A free ball nominated as a red must not decrement the original-red count.
- The current break is the uninterrupted scoring visit, not penalty points received by the opponent.
- A foul closes or otherwise transitions the visit according to the selected legal decision; record offender, recipient, penalty and next-player/replay decision.
- Frame completion cannot be inferred solely from a score lead. The rules engine must evaluate the table state and re-spotted-black condition.
- Re-spotted black: record first player, black pot or foul outcome and frame winner.

## Data and persistence contract

Use event-sourced match records with stable IDs and deterministic sequence ordering. Each event should include match ID, frame ID, event ID, event type, player, ball/ball-on context, points, timestamp, sequence, relevant decision metadata and state transition information. Store enough information to rebuild the current state and support undo/correction audit history.

All writes must be transactional. App restart, process death and offline use must preserve active match and completed history. Migrate existing SharedPreferences JSON data safely if moving to Room; preserve genuine user records and never run a destructive trial reset against existing user data.

## Technical and QA contract

Native Android, Kotlin, Jetpack Compose. Preserve the existing package and original artwork. Use a dedicated testable rules-engine module, repository boundary, ViewModels/state holders and a reliable local persistence layer. Room is the target structured database; migration must be backward compatible and tested.

For every screen verify visual layout, touch targets, navigation, state, empty/loading/error states and persistence. Test rules scenarios, undo, fouls, frame transitions, re-spotted black, statistics, backups and recovery. A screen is not accepted merely because it renders. Physical Samsung-device testing remains a separate acceptance gate from CI.

## Acceptance

All 14 screens implemented and visually aligned with the approved storyboard; all visible controls functional; legal scoring and foul rules validated; all events persist; undo/correction restore complete state; graphs derive from real records; offline operation works; automated tests and lint pass; debug/release build checks pass; physical-device acceptance is documented. Do not claim any gate passed without evidence.

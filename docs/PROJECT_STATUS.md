# USTAAD project status

## Product baseline

- Native Android app using Kotlin and Jetpack Compose, package `com.ustaad.app`, minimum Android 9.
- Fixed players: Shoaib and Naeem only.
- Open-ended matches with no best-of selector or frame limit.
- One combined live scoreboard and ball-by-ball scoring workflow.
- No match replay or separate match-report screen.
- Visual-first emerald club and metallic-gold identity, using the supplied artwork.
- Offline-first match records with recoverable active-session state.

## Implemented application experiences

1. Branded splash and startup recovery.
2. Dashboard / Match Centre with fixed player portraits, inline break-off selector, New Match, Resume Match and shortcuts.
3. Live scoring with seven ball controls, multi-red strokes, ball-on and reds-remaining state, recent events, Undo, End Visit, Miss and foul workflows.
4. Referee-assisted foul entry with foul type, ball involved, ball-on value, penalty calculation and next-player/free-ball decisions.
5. Frame completion with winner, score, Next Frame and End Match.
6. Match summary with completed-frame results and unfinished-frame disclosure.
7. Match statistics with career/current-match figures, break averages, fouls, misses, pots by colour, break trend/distribution and points per frame.
8. Head-to-head with all-time, last-five, last-ten and date-range filters, match-by-match graphs and links into the selected history record.
9. Match history with newest-first match cards, filters, frame details and confirmed deletion.
10. Break details with chronological ball sequence and selectable source events.
11. Player analytics for both fixed players with break trend/distribution, pots by colour and frame performance.
12. Settings for sound, haptics, compact layout, About and backup/restore.
13. Backup & Restore using validated versioned JSON, file and clipboard export, file/paste restore and explicit protection against overwriting newer local data.
14. Reusable confirmation and shortcut flows for ending a match/frame, replacing an active match, foul decisions and live-match navigation.

## Visual and asset integration

- Supplied snooker-club photograph is the app-wide background. `Live.jpg` remains a live-action button asset, not the background.
- Supplied content-panel artwork is used by shared panels, player scorecards, history cards and record cards.
- Adaptive launcher icon points to the supplied USTAAD app-icon artwork.
- Shoaib and Naeem portraits and their two player avatars are integrated.
- Seven scoring-ball images are connected to the seven legal ball controls.
- Supplied action artwork is connected to primary navigation and scoring actions.
- Interactive controls use touch targets of at least 48dp; the seven ball controls are 58dp.

## Data and persistence

- Typed scoring events carry stable event, match and frame identifiers, sequence, timestamp, ball/ball-on context, points, penalties and decisions.
- Undo restores the previous scoring state and event ledger.
- Completed frames and completed matches are stored separately from the active match.
- Room contains completed-frame, completed-match and active-match tables.
- SharedPreferences remains a backward-compatible recovery copy; startup reconciliation preserves the newer valid copy.
- Backup restore validates the archive and active session before committing and retains recovery copies when replacement is explicitly approved.
- Automatic destructive trial-data reset is not called during startup.

## Implementation close-out

- Added explicit return-to-dashboard navigation to secondary screens that are not in the bottom navigation.
- Made statistics and player analytics show four inspectable graph panels.
- Made break-detail events selectable and inspectable.
- Changed head-to-head charts to match-by-match records and added a route to the selected match in history.
- Removed an unused duplicate screen file so the integrated navigation remains the single source of truth.
- Updated the delivery register to distinguish implementation completion from verification.

## Verification status

**Implementation pass: complete pending verification.**

As explicitly requested, no final Gradle tests, lint, APK/AAB build, emulator run or Samsung-device test has been started during this implementation pass. Those are reserved for the final stage.

The application must not be described as verified or release-ready until the final automated verification, installation, scoring, persistence, backup/restore and physical-device acceptance gates pass.

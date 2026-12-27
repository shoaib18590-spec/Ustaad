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
3. Live scoring with seven ball controls, single-stroke multiple-red selection, reds remaining, Undo, End Visit and the four-choice 4–7 foul picker. Ball-on remains internal rules state and is not displayed.
4. Simple foul picker with four penalties (4, 5, 6 or 7), awarded directly to the opponent. No miss recording or free-ball play.
5. Frame completion with winner, score, Next Frame and End Match.
6. Match summary with completed-frame results and unfinished-frame disclosure.
7. Match statistics with career/current-match figures, break averages, fouls, pots by colour, break trend/distribution and points per frame.
8. Head-to-head with all-time, last-five, last-ten and date-range filters, match-by-match graphs and links into the selected history record.
9. Match history with newest-first match cards, filters, frame details and confirmed deletion.
10. Break details with chronological ball sequence and selectable source events.
11. Player analytics for both fixed players with break trend/distribution, pots by colour and frame performance.
12. Backup & Restore using validated versioned JSON, file and clipboard export, file/paste restore and explicit protection against overwriting newer local data.
13. Reusable confirmation and shortcut flows for ending a match/frame, replacing an active match, simple foul penalty selection and live-match navigation.

## Visual and asset integration

- Supplied snooker-club photograph is the app-wide background. `Live.jpg` remains a live-action button asset, not the background.
- Supplied content-panel artwork is used by shared panels, player scorecards, history cards and record cards.
- Adaptive launcher icon points to the supplied USTAAD app-icon artwork.
- Shoaib and Naeem portraits and their two player avatars are integrated.
- Seven scoring-ball images are connected to the seven legal ball controls. No free-ball controls or scoring path is included.
- Supplied action artwork is connected to primary navigation and scoring actions.
- Interactive controls use touch targets of at least 48dp; the seven ball controls are 58dp.

## Data and persistence

- Typed scoring events carry stable event, match and frame identifiers, sequence, timestamp, ball/ball-on context, points, penalties and decisions.
- Undo restores the previous scoring state and event ledger.
- Completed frames and completed matches are stored separately from the active match.
- Room contains completed-frame, completed-match and active-match tables.
- SharedPreferences remains a backward-compatible recovery copy; startup reconciliation preserves the newer valid copy.
- Backup restore validates the archive and active session before committing and retains recovery copies when replacement is explicitly approved.
- Synthetic trial-history generation and trial-cleanup code have been removed. Fresh installs start with an empty archive; existing saved records are not automatically cleared.

## Implementation close-out

- Added explicit return-to-dashboard navigation to secondary screens that are not in the bottom navigation.
- Made statistics and player analytics show four inspectable graph panels.
- Made break-detail events selectable and inspectable.
- Changed head-to-head charts to match-by-match records and added a route to the selected match in history.
- Removed an unused duplicate screen file so the integrated navigation remains the single source of truth.
- Updated the delivery register to distinguish implementation completion from verification.

## Verification status

The final user-requested verification programme (Gradle tests, lint, release/debug packaging, emulator and Samsung-device acceptance) remains deferred. The free-ball scoring path has been removed from the active build; a final verification run is still required.

**Workflow-trigger incident:** the working-branch workflow originally included the feature branch in its automatic push trigger. Commits made during implementation therefore started unintended GitHub Actions runs before this was discovered. The trigger has now been restricted to `main` pushes, pull requests into `main`, and manual dispatch; a push to the working branch no longer starts verification. The unintended runs are not accepted as final verification because implementation was still changing. At the time the trigger was disabled, run #333 was still in progress and no cancellation action was available through the connected GitHub tools.

The final implementation must still pass a fresh, deliberately started verification programme and physical Samsung-device acceptance. Do not describe the app as verified or release-ready until those gates pass.

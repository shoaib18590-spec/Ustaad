# Ustaad project status

## Confirmed product decisions

- Two fixed players: Shoaib and Naeem.
- Manual points entry and dedicated 4, 5, 6 and 7-point foul controls.
- Unlimited frames; no best-of format.
- Tabs: Scoreboard, The Rivalry, History and Records.
- The frame breaker is anchored on the left for that frame. Break order alternates between players independently of frame winner and last active player.
- The active player's avatar is larger and marked as at the table.
- Original user artwork is authoritative and must not be redesigned.
- Offline-first local match records.

## Implemented source

- Compose app shell with Scoreboard, Rivalry, History and Records screens.
- Player/match models, scoring engine, turn switching and undo.
- Ordinary foul points awarded to the opponent, with a choice of who takes the next turn.
- Respotted-black tie resolution, including immediate frame loss on a foul.
- Explicit frame-breaker state and alternating break order.
- Avatar state resolver.
- Completed-frame scorecard and archive aggregation.
- SharedPreferences JSON persistence for completed-frame archive, active frame and undo snapshots.
- Backward-compatible reads for older state records.
- Daily, weekly, monthly and yearly rivalry calculations.
- Highest break tracked separately from current break.
- JVM tests cover scoring, fouls, respotted black, undo, avatar rules, frame event reset, break alternation and rivalry date windows.

## Review findings and fixes

- Fixed the scoreboard compile error caused by a stale reference to the former active-player variable.
- Corrected the scoreboard to place the frame breaker on the left and keep both player panels in fixed positions for the frame.
- Found and corrected an archive lifecycle bug: starting a new frame must not delete the frame that has just been completed. Archive removal is now explicitly tied to undoing a frame completion, rather than every transition from a finished frame to an unfinished one.
- The archive lifecycle correction has been extracted into a pure `FrameArchiveManager` so archive retention and undo behavior can be unit-tested directly.
- Added regression tests for keeping completed frames when starting a new frame, removing a frame only when undoing its completion, and avoiding duplicate records when undoing a new frame.
- Added Robolectric round-trip tests for persisted frame breaker, respotted-black state, frame event history, undo snapshots and completed-frame archive details.
- The new archive and persistence regression tests passed in GitHub Actions run #32.

## Verification status

- GitHub Actions runs JVM/Robolectric tests and assembles a debug APK on pushes to `main`.
- The latest source audit removed automatic synthetic demo-frame insertion and added regression coverage for cleaning legacy sample records without deleting genuine history.
- The weekly rivalry chart now uses the same Monday-to-Sunday boundaries as the weekly win totals.
- A successful CI build does not prove real-device behaviour. Samsung-device testing is still required for scoring, undo, respotted black, app restart recovery, navigation and visual layout.
- No signed release APK has been produced.
- Android automatic backup is disabled so match data remains local to the device.

## Next review priorities

1. Complete the latest CI run after the audit fixes.
2. Test a full match on the Samsung device: points, visits, fouls, switch, undo, frame completion and respotted black.
3. Force-close/reopen the app and confirm active match plus archive are retained.
4. Inspect avatar crops, launcher icon, navigation and short-screen scrolling.
5. Produce a signed release build only after device testing and release checks.
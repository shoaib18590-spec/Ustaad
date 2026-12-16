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
- These new tests and the latest source changes have not yet been run in GitHub Actions.

## Verification status

- GitHub Actions run `49914406490` passed on commit `bf54e3a9c4cb0db75123d9f0387b4533e5ea00ec`. Unit-test task, Android debug build, APK upload and final workflow report all succeeded.
- That successful run predates the archive lifecycle correction.
- No emulator, instrumentation, or Samsung-device test has been completed.
- Persistence and recovery have not yet been runtime-tested on a physical device.
- No signed release APK has been produced.
- Workflow trigger is temporarily manual-only while review is underway. Do not run it until the review is complete.

## Next review priorities

1. Review the new archive and persistence regression tests, then run one controlled CI verification.
2. Review the scoreboard and History/Records layouts on a small Android screen.
3. Inspect original image resources and launcher icon behavior on device.
4. Complete a physical-device install and interaction test. No emulator or Samsung-device test has been completed yet.
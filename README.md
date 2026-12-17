# Ustaad

Native Android snooker scoring and rivalry tracker for Shoaib and Naeem.

> **Development status:** Core scoring, archive, persistence and Android debug-build checks are under active verification. CI success does not replace a real Samsung-device interaction test. This repository currently produces a debug APK, not a signed release.

## Confirmed product decisions

- Native Android app using Kotlin and Jetpack Compose.
- Offline-first local match scoring.
- Fixed players: Shoaib and Naeem.
- Manual point entry and dedicated 4, 5, 6 and 7-point foul controls.
- Unlimited frames, with no best-of limit.
- Four tabs: Scoreboard, The Rivalry, History and Records.
- The player who breaks in a frame stays on the left for that frame. The next frame's breaker alternates sides.
- The active player's avatar is larger and marked as at the table; the other player remains on the opposite side.
- Original user-supplied logo and avatar artwork are used without redesign.

## Implemented in source

- Manual scoring, foul awards, turn switching and undo.
- Optional foul-turn decision: opponent plays next or fouling player plays again.
- Respotted-black flow: choose first player, potting the black wins the frame, and a foul loses the frame.
- Frame-breaker state stored independently from frame winner and active player.
- Automatic alternating break order when a new frame starts.
- Avatar-state resolution from score, turn and frame result.
- Completed-frame scorecards with timestamps, scores, winner, event history and highest break.
- Daily, weekly, monthly and yearly rivalry aggregation.
- Records totals for completed frames, wins and highest recorded breaks.
- SharedPreferences JSON persistence for the active match, undo snapshots and completed-frame archive, with last-known-good recovery backups.
- Backward-compatible defaults for older saved sessions without frame-breaker or frame-event fields.
- JVM unit tests for core scoring, fouls, respotted black, undo, frame-break alternation, avatar states and rivalry periods.

## Verification and remaining work

- GitHub Actions run `49914406490` completed successfully on commit `bf54e3a9c4cb0db75123d9f0387b4533e5ea00ec`: unit-test task, Android debug APK assembly and artifact upload all passed.
- The APK artifact from that run is retained in GitHub Actions until 30 December 2026.
- The archive-retention and persistence regression tests passed in run #32.
- JVM and Robolectric unit tests, Android lint and debug APK assembly run in GitHub Actions on pushes to `main` and manual dispatch.
- A real Samsung-device test is still required for scoring flows, app restart recovery, navigation, visual layout and data retention.
- No emulator or instrumentation test has been completed.
- No signed release APK has been produced.

## Build configuration

- Package: `com.ustaad.app`
- Minimum Android: API 28 (Android 9)
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- CI uses Gradle 8.9 installed by the workflow; a Gradle wrapper is generated inside the optional Codespaces development container.

## Development rule

Do not describe a feature or build as verified until the relevant implementation and tests have actually run. Keep credentials, signing keys and personal information out of this public repository.

### Testing data

The current testing build intentionally includes sample match records so the History, statistics, charts and scorecards can be exercised before real match testing. These sample records will be removed only when the clean production build is prepared after testing is approved.

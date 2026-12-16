# Ustaad

Native Android snooker scoring and rivalry tracker for Shoaib and Naeem.

> **Development status:** Core scoring, frame rotation, local persistence, history, rivalry and records are implemented. A GitHub Actions run successfully built the debug APK and passed the JVM unit-test task on commit `bf54e3a9c4cb0db75123d9f0387b4533e5ea00ec`. The subsequent archive-retention correction is committed separately and has not yet been verified. No real-device or emulator test has been completed.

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
- Records totals for frames, wins, points and highest recorded break.
- SharedPreferences JSON persistence for the active match, undo snapshots and completed-frame archive.
- Backward-compatible defaults for older saved sessions without frame-breaker or frame-event fields.
- JVM unit tests for core scoring, fouls, respotted black, undo, frame-break alternation, avatar states and rivalry periods.

## Verification and remaining work

- GitHub Actions run `49914406490` completed successfully on commit `bf54e3a9c4cb0db75123d9f0387b4533e5ea00ec`: unit-test task, Android debug APK assembly and artifact upload all passed.
- The APK artifact from that run is retained in GitHub Actions until 30 December 2026.
- The archive-retention correction committed after that run is not yet verified.
- No emulator, instrumentation, or Samsung-device interaction test has been completed.
- Local persistence and recovery have not yet been exercised on a real device.
- No signed release APK has been produced.
- The verification workflow is temporarily set to manual dispatch only while the repository is reviewed. Do not start another run until the review is complete.

## Build configuration

- Package: `com.ustaad.app`
- Minimum Android: API 28 (Android 9)
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- CI uses Gradle 8.9 installed by the workflow; a Gradle wrapper is not currently committed.

## Development rule

Do not describe a feature or build as verified until the relevant implementation and tests have actually run. Keep credentials, signing keys and personal information out of this public repository.
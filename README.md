# Ustaad

Native Android snooker scoring and rivalry tracker for Shoaib and Naeem.

> **Development status:** The latest GitHub Actions verification (run #32, commit `286853223a1f3a0e9f0ae25f65aea12a36d0ef47`) passed the JVM unit-test task, Android debug APK assembly, artifact upload and final verification step. The archive-retention and persistence regression tests are included in this successful run. This is a verified debug build, not yet a signed release or a physical-device-tested app.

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
- The archive-retention and persistence regression tests passed in run #32.
- No emulator, instrumentation, or Samsung-device interaction test has been completed.
- Follow-up UI polish for shorter displays and the local-only backup setting are awaiting a fresh verification run.
- Local persistence and recovery have not yet been exercised on a real device.
- No signed release APK has been produced.
- The verification workflow currently runs on pushes to `main` and manual dispatch while final review continues.

## Build configuration

- Package: `com.ustaad.app`
- Minimum Android: API 28 (Android 9)
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- CI uses Gradle 8.9 installed by the workflow; a Gradle wrapper is not currently committed.

## Development rule

Do not describe a feature or build as verified until the relevant implementation and tests have actually run. Keep credentials, signing keys and personal information out of this public repository.
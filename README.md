# Ustaad

Native Android snooker match scoring app for Shoaib and Naeem.

> **Work in progress.** This repository is an early implementation, not a verified or installable release.

## Confirmed product decisions
- Native Android app using Kotlin and Jetpack Compose.
- Offline-first local match scoring.
- Fixed players: Shoaib and Naeem.
- Manual point entry and dedicated 4, 5, 6 and 7-point foul controls.
- Unlimited frames, with no best-of limit.
- Four tabs: Scoreboard, The Rivalry, History and Records.
- The active player's avatar is shown at the table and larger than the waiting player's avatar.
- Original user-supplied logo and avatar artwork must be used without redesign.

## Implemented in source
- Compose app shell and four screen entry points.
- Manual scoring, foul awards, turn switching and in-memory undo.
- Avatar-state resolution from score, turn and frame result.
- Completed-frame archive model and SharedPreferences JSON storage.
- In-progress match and undo history persistence, restored when the app starts.
- JUnit tests added for scoring, fouls, undo, avatars, tied frames and rivalry periods (not yet executed).
- Daily, weekly, monthly and yearly rivalry aggregation.
- Frame completion rejects tied scores until a tie-resolution rule is implemented.
- Highest break is tracked separately from the current break for the active frame.

## Not yet complete or verified
- Original image resources are present in the working project folder but have not yet been committed to this repository.
- In-progress match persistence has been implemented but is not yet runtime-tested.
- Respotted-black/tied-frame resolution is not implemented.
- Android Gradle build, unit tests, emulator/device testing and APK generation have not been run successfully.
- No GitHub Actions workflow is configured by design.

## Build configuration
- Package: `com.ustaad.app`
- Minimum Android: API 28 (Android 9)
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21

## Development rule
Do not describe a feature or build as verified until the relevant implementation and tests have actually run. Keep credentials, signing keys and personal information out of this public repository.

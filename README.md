# Ustaad

Native Android snooker match scoring app for Shoaib and Naeem.

> **Work in progress.** This repository currently contains an early Android scaffold, not a finished or verified release. Do not treat the current app as production-ready.

## Product decisions
- Android native app using Kotlin and Jetpack Compose.
- Offline-first; no account or cloud backend required for match scoring.
- Fixed players: Shoaib and Naeem.
- Manual point entry, plus dedicated 4, 5, 6 and 7-point foul buttons.
- Unlimited frames; no best-of limit.
- Four tabs: Scoreboard, The Rivalry, History and Records.
- The active player's avatar is larger and shown at the table.
- Original user-supplied Ustaad logo and avatar illustrations must be preserved without redesign.

## Current implementation status
- Basic scoreboard UI and in-memory scoring engine exist.
- Manual points, foul awards, switch turn and in-memory undo are present.
- History, persistent storage, period-based rivalry statistics and complete records are not yet implemented.
- Android build and device testing have not yet been verified.

## Build configuration
- Package: `com.ustaad.app`
- Minimum Android: API 28 (Android 9)
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21

## Development rule
Only mark a feature complete after its implementation and relevant tests have been run. GitHub Actions are intentionally not configured yet.

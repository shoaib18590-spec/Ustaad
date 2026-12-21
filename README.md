# USTAAD

Premium native Android snooker scoring application for Shoaib and Naeem.

## Rebuild branch

The clean rebuild is being developed on:

`work/ustaad-clean-rebuild-2026-12-21`

The protected `main` branch is not modified by this work. The previous implementation remains available as a reference and has not been deleted.

## Product decisions

- Kotlin and Jetpack Compose, Android 9+.
- Fixed players: Shoaib and Naeem.
- Four primary destinations: Scoreboard, The Rivalry, History and Records.
- Open-ended matches with no best-of format.
- Seven scoring balls plus a white cue-ball visit handover control.
- No reds-remaining or ball-on display.
- No colour nomination and no free-ball controls.
- Foul penalty selection is limited to 4, 5, 6 and 7.
- Match history headlines the winner's name and final frame score.
- Match events are stored individually.
- Owner-supplied PNG logo artwork and player avatars are replaceable resources.

## Architecture introduced in the clean rebuild

- Compose UI and reusable visual components.
- Independent scoring domain in `domain/ScoringEngine.kt`.
- Room database entities and DAO in `data/UstaadDatabase.kt`.
- Active match snapshot codec in `data/ScoringSnapshotCodec.kt`.
- Replaceable avatar placeholders and an asset handoff guide in `assets/README.md`.

## Verification status

This branch is under active implementation and verification. Do not treat the current interface as final or production-ready until the full screen/dialog inventory, complete persistence and backup recovery, automated tests, Android lint, APK build and real-device acceptance have all passed.

The new Room database is separate from the previous SharedPreferences store. The old store has not been deliberately cleared by the clean rebuild. A verified migration of retained legacy match data remains a release gate.

## Owner-supplied assets

See [assets/README.md](assets/README.md) for the exact resource names and replacement rules for the USTAAD logo, Shoaib and Naeem portraits, and optional ball artwork.

## Development rule

Do not claim a feature, test, build or physical-device check has passed unless there is evidence from the actual implementation and test run. Never merge this branch into `main` without explicit approval.

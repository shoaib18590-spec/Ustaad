# Ustaad project status

## Confirmed product decisions
- Two fixed players: Shoaib and Naeem.
- Manual points entry and dedicated 4, 5, 6, 7 foul controls.
- Unlimited frames, no best-of format.
- Tabs: Scoreboard, The Rivalry, History, Records.
- Active player's portrait is larger and shown at the table.
- Original user artwork is authoritative and must not be redesigned.
- Offline-first local match records.

## Source added to this repository
- Basic Compose app shell and scoreboard scaffold.
- Domain player/match models and scoring engine.
- Completed-frame scorecard model.
- Daily/weekly/monthly/yearly calendar aggregation logic.
- SharedPreferences-backed JSON archive store for completed frames.

## Explicitly not yet verified
- Android/Compose build.
- Rendering of the original artwork on a real device.
- End-to-end wiring of archive persistence into the scoreboard.
- Full history, rivalry and records screen interactions.
- App restart recovery of the in-progress frame and undo stack.
- Unit and instrumentation test suite.
- APK generation and device installation.

GitHub Actions are intentionally not configured until local/cloud build preparation is agreed.

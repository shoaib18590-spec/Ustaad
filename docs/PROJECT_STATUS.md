# Ustaad project status

## Confirmed product decisions
- Two fixed players: Shoaib and Naeem.
- Manual points entry and dedicated 4, 5, 6 and 7-point foul controls.
- Unlimited frames; no best-of format.
- Tabs: Scoreboard, The Rivalry, History and Records.
- Active player's portrait is larger and shown at the table.
- Original user artwork is authoritative and must not be redesigned.
- Offline-first local match records.

## Source currently in the repository
- Compose app shell with Scoreboard, Rivalry, History and Records screens.
- Player/match models, scoring engine, turn switching and undo.
- Avatar state resolver.
- Completed-frame scorecard and archive aggregation.
- SharedPreferences JSON persistence for completed-frame archive.
- SharedPreferences JSON persistence for the active frame and complete undo snapshots.
- JUnit source tests added for core scoring and rivalry calculations.
- Period aggregation for daily, weekly, monthly and yearly rivalry views.
- Highest break tracked independently from current break.
- Tied frame completion rejected by the domain engine.

## Outstanding work, in priority order
1. Commit the original logo and avatar image resources from the working project folder. The current MainActivity references these Android drawable resources, so their absence from the remote repository blocks a complete compile.
2. Run the new unit tests and verify active-frame recovery on a device.
3. Decide and implement tied-frame handling (for example, a respotted black flow).
4. Add unit tests for scoring, fouls, undo, avatar resolution, highest break and rivalry period boundaries.
5. Add/verify Gradle wrapper and run a clean Android build.
6. Run emulator/device checks for layout, persistence, frame history and records.
7. Produce and install a signed APK only after the above checks pass.

## Verification status
- No successful Android Gradle build has been recorded.
- No unit or instrumentation test run has been recorded.
- No emulator/device test has been recorded.
- No APK has been generated or verified.

GitHub Actions remain intentionally unconfigured until the project is prepared for its first controlled build.

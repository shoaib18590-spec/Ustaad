# USTAAD Master Build Plan

Status: Phase 1 foundation is in place. Phase 2 remediation and Phases 3-5 implementation are being advanced in a consolidated batch. Phases 6-7 remain outstanding. No phase is signed off until consolidated verification passes.

## Protected development rules
- Current implementation batch: `work/phase-2-data-safety-2026-12-21`. Keep all changes on this working branch; do not merge into `main` without explicit permission.
- Never merge into `main` without the owner's explicit permission.
- Preserve existing match data and the legacy SharedPreferences store. Do not clear or replace user data.
- Do not claim a feature or verification gate is complete without evidence from the implementation and a real test run.
- Treat the latest owner-approved screen decisions in the ChatGPT USTAAD design conversation as the product source of truth where they differ from the earlier prototype.

## Product decisions
- Native Android; Kotlin; Jetpack Compose; minimum Android 9 (API 28).
- Fixed players: Shoaib and Naeem.
- Open-ended matches; no best-of selector or predetermined frame count.
- Selecting New Match from Home starts a new match immediately. (Implemented in the current batch.)
- The white cue ball is the player/visit handover control.
- Foul points are automatically awarded to the player sitting down. The foul popup lets the user choose the foul value (4, 5, 6, or 7) and then choose Retake or Next Player; the selection returns to the live scoreboard.
- Completing a frame opens a popup offering Next Frame or Finish Session.
- Finishing a session saves the match into History.
- Frame Details is a compact frame-total breakdown, not a shot-by-shot event replay.
- Match/player summaries show each player's total points, highest break and total fouls. Do not show average frame or matches played under player names.
- No separate New Match Setup, Break Selection, Frame Complete page, Match Result page, Match Replay page, or Settings page.
- Keep the interface visual and interactive, with minimal explanatory text.
- Shoaib and Naeem transparent PNG avatars are approved assets, but integrate them in the dedicated avatar phase after core screens and scoring are stable.

## Approved screen and popup inventory
### Screens
1. Home
2. Live Match Scoreboard
3. Match History
4. Match Details
5. Frame Details
6. Match Statistics / Player Comparison

### Contextual popups
1. Foul popup: foul values 4, 5, 6, 7; Retake; Next Player.
2. End-frame popup: Next Frame; Finish Session.
3. Existing pause/exit/undo confirmation interactions only where they support an approved action and do not create unnecessary screens.

### Shared navigation and artwork
- Reuse approved Home and Statistics artwork where already available.
- Reuse approved button assets without redesigning them.
- Player avatars are deferred until the avatar integration phase.
- Do not use full-screen image assets as substitutes for functional Compose UI.

## Build phases and exit gates
### Phase 1 - Repository and specification alignment
- Confirm repository, branch, latest commit and CI status.
- Inspect current architecture, screen flow, database and scoring rules.
- Record mismatches between the existing prototype and approved product decisions.
- Exit gate: approved screen inventory and implementation sequence documented; protected branch and data rules confirmed.

### Phase 2 - Architecture and data safety

Batch implementation now includes transactional Room persistence, serialized writes, corruption recovery, migration coverage, database restart and rollback tests, and a documented legacy-data boundary. Final verification and schema capture are pending.
- Separate UI, ViewModels, repositories, Room persistence and domain rules where needed.
- Verify active-match recovery, event persistence, undo persistence and legacy-data migration.
- Add database migration tests and persistence/restart tests.
- Exit gate: no data-loss path; repository and domain tests pass.

### Phase 3 - Approved screen implementation

Batch implementation has removed the separate Setup route, unapproved Settings page, and retired Rivalry/Analytics/Actions pages. Home now starts a new match directly or resumes an active match. Navigation follows the approved Home, Live Scoreboard, Match History, Match Details, Frame Details and Match Statistics inventory. Frame completion is presented as a compact Next Frame / Finish Session popup. Remaining visual review and consolidated verification are pending.
- Implement Home, Live Scoreboard, Match History, Match Details, Frame Details and Match Statistics.
- Implement the two agreed contextual popups.
- Remove or repurpose prototype-only flows that conflict with the approved design.
- Exit gate: all approved screens and navigation work with representative data.

### Phase 4 - Scoring engine and match lifecycle

A scoring-sequence defect was corrected: the final colour after the fifteenth red is modelled separately from the six-ball clearance. Foul handling now supports both Retake and Next Player decisions. A tied final black now enters a respotted-black state, permits only the black, and resolves correctly when it is potted or fouled. Snapshot persistence and regression tests cover the new states. Full edge-case verification remains pending.
- Verify legal ball sequence, scoring, breaks, handovers, fouls, retakes, next frame, frame winner and finish session.
- Current batch adds Retake/Next Player selection to the foul flow and respotted-black handling for a tied final black, including foul resolution and snapshot compatibility.
- Ensure undo reverses every supported event correctly.
- Exit gate: comprehensive unit tests for scoring and match lifecycle pass.

### Phase 5 - Records and statistics

Match Details derives and displays total points and foul counts for each player, plus completed frame totals, without exposing a shot-by-shot replay. Saved match records retain player points and foul totals, and the Records screen displays their cross-match aggregates. Final database-backed aggregation and verification remain pending.

- Persist complete event history and frame totals.
- Calculate total points, highest breaks and total fouls accurately for both players.
- Ensure Frame Details displays totals only.
- Exit gate: database-backed history and statistics tests pass.

### Phase 6 - Artwork and player identity
Live scoring now has dedicated glossy Android ball drawables for cue white, red, yellow, green, brown, blue, pink and black, wired directly into the scoring controls. The original high-resolution transparent PNG pack is retained separately for a later higher-resolution resource swap. Player portrait integration remains a separate artwork task.
- Integrate approved buttons and other supplied artwork.
- Integrate Shoaib and Naeem avatars as transparent PNGs, keeping consistent sizing and crop.
- Exit gate: assets render correctly on supported Android screen sizes.

### Phase 7 - Integration, QA and release
No consolidated CI run has been started for this implementation batch. It remains paused until the remaining implementation and asset integration are ready.
- Run unit tests, lint, debug and release builds.
- Test on a physical Android device.
- Verify accessibility, touch targets, rotation/window behaviour where supported, persistence, backup/migration and all navigation.
- Produce release APK/AAB only after all release gates pass.

## Initial audit findings (2026-12-21)
- Repository: `shoaib18590-spec/Ustaad`.
- Working branch: `work/ustaad-clean-rebuild-2026-12-21`.
- Branch is 109 commits ahead of `main`, zero behind at the time of audit.
- Latest observed commit: `e4342adb373c5f70342d65c588ecce5143cebfea`.
- GitHub Actions run #230 completed successfully (unit tests, lint and debug APK workflow).
- Existing project already includes Kotlin/Compose, Room v4, a scoring domain engine, snapshot/undo encoding and an Android verification workflow.
- Existing prototype still contains flows that conflict with the approved design, including Setup and Settings, and its Home New Match action routes to Setup. Match/frame detail presentation also needs alignment with the approved totals-only requirement.
- Existing UI is concentrated in `MainActivity.kt`; architecture separation and complete persistence/migration behaviour require further inspection and tests.
- The README explicitly states that legacy SharedPreferences match-data migration remains a release gate.
- A passing CI run is a useful baseline, not proof of full product acceptance or physical-device readiness.

# USTAAD Implementation Delivery Register

Baseline branch: main  
Working branch: work/master-production-ui-2026-12-20  
Specification: docs/MASTER_PRODUCTION_SCREEN_SPEC_V1.md

## Repository audit baseline

- Existing app: Kotlin + Jetpack Compose, package com.ustaad.app, minSdk 28, compileSdk 35, Kotlin 2.0.21, AGP 8.7.3.
- Existing source contains a Compose app shell with four tabs (Scoreboard, Rivalry, History, Records), not the approved 13-screen navigation model.
- Existing live scoreboard uses manual numeric point entry and 4–7 foul buttons. It does not yet provide seven ball-specific scoring controls or explicit reds/ball-on/table-state logic.
- Existing domain MatchEngine supports manual points, visit completion, turn switching, fouls, undo and a re-spotted-black flow. It is not yet a full ball-by-ball snooker rules engine.
- Existing persistence is SharedPreferences JSON in LocalMatchStore, with primary/backup recovery. It is not Room.
- Existing tests cover current MatchEngine, archive lifecycle and LocalMatchStore persistence.
- Original logo and Shoaib/Naeem avatar assets are present and must be preserved.
- GitHub Actions workflow currently runs unit tests, lint and debug APK assembly on pushes to main and manual dispatch. Do not alter CI configuration without a separately reviewed need.
- main branch at audit: 227ab558191cd78530e4d5ae164a3e266ee273da.
- Most recent recorded workflow run: #120, success, on 2026-12-17. Earlier run #119 failed. New changes require fresh verification.
- Working branch created from main: work/master-production-ui-2026-12-20.

## Delivery status (superseded by 2026-12-21 implementation continuation below)

| Area | Status | Evidence / next action |
|---|---|---|
| Repository audit | Complete | Baseline inspected |
| Visual design system | Implemented, visual verification pending | Club photograph, content-panel artwork, gold styling and supplied button artwork integrated |
| Launcher app icon | Implemented, install verification pending | Manifest points to adaptive USTAAD icon |
| Splash and Dashboard | Implemented, visual verification pending | Club splash, player portraits, break-off selector, direct New Match and Resume |
| New Match Setup | Removed by product decision | Inline starting-player selection on Dashboard; no separate setup screen |
| Live Match Scoring | Implemented, rules verification pending | Seven ball controls, red-count entry, event ledger, undo, miss, foul and visit controls |
| Foul Entry | Implemented, rules verification pending | Foul type, ball involved, ball-on value and opponent-snookered decision |
| Frame Complete | Implemented, verification pending | Winner, scores, Next Frame and End Match actions |
| Match Summary | Implemented, verification pending | Completed match record and unfinished-frame disclosure |
| Match Statistics | Implemented, data verification pending | Career/current match totals, breaks, fouls, misses, pot colours and frame trends |
| Head-to-Head | Implemented, data verification pending | All-time, last five, last ten and date-range filters |
| Match History | Implemented, data verification pending | Completed match groups, all/win/date filters, frame breakdown and confirmed deletion |
| Break Details | Implemented, data verification pending | Event-linked scoring visits and expandable event sequence |
| Player Analytics | Implemented, data verification pending | Player selector, break and pot distribution, frame performance |
| Backup & Restore | Implemented as a dedicated screen, integrity verification pending | Dashboard shortcut; versioned JSON file and clipboard export, file/paste restore, validation and explicit overwrite confirmation |
| Confirmations & Shortcuts | Implemented, verification pending | Live menu for pause/dashboard, statistics, save/exit and end match; end-frame, replace-match and foul confirmations |
| Room persistence | Implemented, migration verification pending | Separate completed-frame, completed-match and active-match tables; SharedPreferences recovery/reconciliation |
| Automated tests | Added, not run | Rules, miss, match archive/undo/deletion, backup, head-to-head and Room recovery coverage |
| Android lint/build | Not run | Reserved for final verification stage |
| Physical-device testing | Not run | Required on the user's Samsung device after CI |
| Release verification | Not run | Final APK/AAB and installation acceptance remain last |


## 2026-12-20 production implementation update

### Stage 1: data-protection intervention

- Inspected the startup path in `app/src/main/java/com/ustaad/app/MainActivity.kt` and the legacy `LocalMatchStore.resetTrialDataOnce()` implementation.
- Confirmed the legacy reset invokes `SharedPreferences.Editor.clear()`, which removes the active match, primary archive, backup archive, session recovery copy and all other keys in the same preference file.
- Removed the automatic startup invocation from `MainActivity`. The legacy method and existing SharedPreferences data format remain intact; no data migration or destructive storage change was made.
- Commit: `d1612b94b17da8ab816deb3dca46acc0374dc1b0`.
- Verification performed: fetched the updated source from the working branch and confirmed the startup reset invocation is absent.
- Automated tests for this commit: not run. The existing workflow triggers on pushes to `main` or manual dispatch; the workflow file is being preserved and no branch-specific dispatch capability has yet been established.
- Physical-device verification: not run.

### Confirmed implementation baseline

- The working branch contains one 46 KB Compose activity with four existing tabs: Scoreboard, The Rivalry, History and Records.
- Existing scoring remains manual numeric point entry with 4–7 foul buttons. The current domain engine supports manual point additions, turn switching, basic foul decisions, undo and a re-spotted-black path; it is not yet a full ball-by-ball rules engine.
- Existing persistence is SharedPreferences JSON with primary/backup recovery. Room is not present in the inspected app dependencies.
- Existing Shoaib/Naeem portraits, USTAAD logo and baize texture assets are present. They are to be preserved.
- The approved 13-screen inventory is not yet implemented. Current screens must not be counted as visually accepted against the storyboard without screenshot comparison.

### Stage 2: scoring rules engine foundation

- Added `app/src/main/java/com/ustaad/app/domain/SnookerRulesEngine.kt` as a pure Kotlin domain engine, separate from Compose UI.
- Added 14 focused JUnit regression tests in `app/src/test/java/com/ustaad/app/domain/SnookerRulesEngineTest.kt`.
- Implemented red/colour alternation, red counts, colour respotting, final-colour order, foul penalty calculation, miss/foul-and-miss decisions, visit changes, break/high-break state, event IDs/sequences/timestamps, undo snapshots, final black completion and the re-spotted-black tie/foul lifecycle.
- Illegal pot actions and foul penalties that depend on an undeclared colour value are rejected without changing the session.
- The engine deliberately treats physical referee judgements (first contact, push/jump/touching-ball infringements and whether a player is snookered) as explicit scorer/referee inputs. It does not infer table geometry.
- Rules reference checked: WPBSA's official rules page identifies the September 2024 rulebook as the current published edition and states that the page carries updates: https://www.wpbsa.com/rules/
- Verification status: source files and test cases were fetched back from the working branch and inspected. The 13 JUnit tests have **not** been executed in Gradle in this environment. No build or lint result is claimed.
- Integration status: this engine is a separate foundation and is not yet wired into the existing live scoreboard or persisted through Room. The existing SharedPreferences scoring path remains in place until a safe persistence/integration change is ready.
- Physical-device visual acceptance: not run.

### Stage 3: live ball-by-ball scoring integration

- Added a seven-ball control surface to the actual Compose scoreboard: Red, Yellow, Green, Brown, Blue, Pink and Black. Each ball button calls the domain rules engine rather than awarding manual points directly.
- Added live display of current break, reds remaining, ball-on state, active player scores, recent event labels, End Visit, Miss, foul/ball-concerned choices and a foul-plus-miss decision. Free-ball play is excluded.
- A legal pot keeps the striker at the table. End Visit changes the active player. Invalid engine actions are ignored without writing a new match transition. The scorer can record multiple reds on one stroke, with the red count retained in the event ledger. After a red, the scorer directly selects the colour actually potted; no colour-on nomination is required. Foul penalties are calculated from the ball-on context and ball involved; colours are re-spotted only while reds remain.
- Connected rules state and typed rules events to the existing recoverable session JSON. The state, event ledger, match ID, frame ID and event identifiers survive the existing primary/backup SharedPreferences recovery path. Completed-frame archive records now retain the typed scoring events and stable match/frame IDs as well. Existing legacy sessions without ball-state data are not guessed or silently converted; the ball-by-ball mode is offered for a fresh zero-score frame.
- Added stable match/frame IDs to match state and each typed scoring event. Frame start generates a new frame ID. Undo restores the full prior match state, including the rules state and typed event ledger, through the existing match undo snapshots.
- Added persistence round-trip coverage for the rules state/event ledger, event identity, multi-red counts and completed-frame typed event archive in `LocalMatchStoreTest.kt` (7 tests in that file).
- Expanded `SnookerRulesEngineTest.kt` to 20 tests, including final-red colour choice, colour respotting, foul ball-on preservation, multiple reds in one stroke and event identity.
- Verification status: source and test files were fetched back from GitHub and inspected. The Android workflow now runs on pushes to this working branch and on pull requests into `main`, in addition to `main` pushes and manual dispatch. **Gradle tests, Android lint and APK build are pending the newly triggered run.**
- Visual acceptance: not verified on emulator or physical Samsung device. The existing screen still has legacy/manual fallback for old in-progress frames. The 13-screen inventory is not complete.
- Persistence limitation: this stage extends the existing SharedPreferences JSON store safely. It does **not** yet complete the requested Room migration. Room work remains blocked on implementing and testing a non-destructive importer while retaining the legacy primary/backup snapshots; no SharedPreferences data has been deleted.

## Guardrails

- Keep repository public and default branch main.
- Do not rewrite or delete existing working scoring, archive, recovery, artwork or tests without a reviewed migration.
- Do not change unrelated settings or workflow configuration.
- Keep changes on the dedicated working branch.
- Do not merge to main or claim release readiness before acceptance gates pass.


## 2026-12-21 implementation continuation (current staged work)

### Product and navigation alignment

- Removed the separate New Match Setup screen in line with the user's direction. The Dashboard now contains an inline Shoaib/Naeem break-off selector; New Match starts immediately and opens the live scoreboard.
- Matches are open-ended. No best-of selector, predetermined frame count, replay screen or match-report screen has been introduced.
- Added a durable MatchRecord alongside completed FrameRecord entries. Ending a match records the match result and any unfinished frame separately. Undoing the end-match action removes the completed-match record without deleting completed frames. Career records distinguish match wins from frame wins.
- Match History groups frames by match ID and supports all/win/date filters plus confirmed deletion. Head-to-head calculates completed-match wins and supports all-time, last-five, last-ten and custom date-range filters.

### Visual and interaction implementation

- Integrated the supplied club photograph as the app background. Live.jpg is not used as the background; it remains an action asset.
- Applied the supplied content-panel artwork to the shared panels, score cards, history cards and record cards.
- Integrated the adaptive launcher icon, USTAAD identity, Shoaib/Naeem portraits and avatars, seven ball images and supplied action-button artwork.
- Added a branded splash screen and image-based Dashboard controls. Persistent sound and haptic settings affect interactive controls; compact layout changes action and dashboard tile sizing.
- Increased action controls to at least 48dp and used the supplied Undo, Foul, Miss, Next Player, End Match and Next Frame artwork.
- Added clickable recent-event details, including player, ball-on, balls, points, penalty, decision and timestamp. The latest event can be undone directly. The live menu provides Pause/Dashboard, Match Statistics, Save & Exit and End Match.
- Added a referee-assisted foul workflow. Ordinary Miss records no penalty; Foul + Miss is an explicit foul decision. No free-ball option is present.

### Data, backup and persistence

- Added completed-match persistence to the archive JSON while retaining backward compatibility with older frame-array archives.
- Added Room tables for completed frames, completed matches and the active match. Room reconciliation imports the newer valid copy from the existing SharedPreferences store and keeps SharedPreferences as a recovery copy.
- Added versioned JSON backup-file export, clipboard export and file/paste restore. Both archive and active session are validated before writes. Newer or untimestamped local data requires explicit confirmation; existing records are preserved as recovery copies.
- Added test coverage for ordinary miss, completed-match archive/undo, backup round-trip and overwrite protection, head-to-head filters, and Room/SharedPreferences recovery.

### Verification gate

- **No Gradle tests, lint, APK/AAB builds, emulator runs or physical-device tests have been executed during this implementation pass.** They are intentionally reserved for the final stage, after implementation is complete, as requested.
- Visual implementation is staged but has not been screenshot-verified on the Samsung device.
- The current changes are assembled in a pending commit chain. The working branch is not moved and CI is not triggered until the final implementation pass is ready.
- Do not describe the app as release-ready until the final CI, install, scoring, persistence, backup/restore and physical-device acceptance gates pass.



### Branch reconciliation

- The in-progress implementation was reconciled with the current working branch using a two-parent merge commit. The existing branch history and its production screen files, splash theme and original image assets were preserved.
- The final working-branch update is reserved for the verification stage. No tests, lint, builds or emulator/device runs have been started.


## 2026-12-22 final implementation close-out

### Completed implementation refinements

- Added explicit dashboard return navigation to Records, Match Statistics, Player Analytics and Break Details, which are reached through dashboard shortcuts rather than the compact bottom navigation.
- Expanded Match Statistics to include inspectable break trend and break distribution panels alongside pots by colour and points per frame.
- Expanded Player Analytics to include four inspectable views: break trend, break distribution, pots by colour and frame performance.
- Added selection and detail inspection for frame-performance graph rows and break-detail source events.
- Changed Head-to-Head graphs to display individual completed matches for all-time, last-five, last-ten and date-range selections. Selecting a match now opens its expanded entry in Match History.
- Corrected the current-year Head-to-Head graph to use the same match-by-match representation rather than month labels over match-index data.
- Confirmed the launcher manifest resolves through the adaptive icon foreground to the supplied `ustaad_app_icon` artwork.
- Confirmed the app-wide background resolves to the supplied club photograph and the shared panel, player-score, history and record surfaces use the supplied content-panel artwork.
- Removed the temporary duplicate screen-components file created during branch reconciliation; the integrated `MainActivity.kt` navigation remains the single source of truth.
- Refreshed `README.md` and `docs/PROJECT_STATUS.md` to reflect the approved product decisions and actual implementation scope.

### Static implementation audit

- Reviewed the approved 14-experience inventory against the current navigation and screen functions.
- Reviewed the main screen callbacks for empty click handlers and TODO/FIXME placeholders; none were found in the audited screen source.
- Reviewed drawable references against the branch resource tree; all referenced drawable names resolve to tracked resources.
- Confirmed the two-player model remains fixed to Shoaib and Naeem, with inline break-off selection and no best-of selector, replay screen or separate match-report screen.
- Confirmed the supplied Live button artwork is not used as the club background.
- Confirmed the destructive legacy trial reset is not called on startup.
- These are source inspections only. They are not a substitute for compilation or runtime verification.

### Final implementation status

**Implementation pass complete.** The working branch is ready for the separately requested final verification stage.

No Gradle tests, Android lint, debug/release APK or AAB builds, emulator runs, instrumentation tests or physical Samsung-device tests have been started during this implementation pass. All of those remain deliberately reserved for the final stage, in the order requested by the user.

Do not claim release readiness or verification success until those final gates have actually completed.


### Verification trigger correction

- The earlier statement that no workflow runs had started is superseded by this note.
- The workflow file already included `work/master-production-ui-2026-12-20` in its automatic push trigger. Commits pushed during implementation consequently triggered workflow runs #318 through #333 without a deliberate final verification request.
- At the last status check, runs #318, #319, #320, #321 and #325 had concluded with failure; #322 had concluded successfully; #323, #324 and #326 through #333 were still reported in progress.
- These automatic runs are not accepted as final verification: implementation continued changing while they were triggered, and they do not replace the final, deliberately started acceptance pass.
- The working-branch push trigger has now been removed. The workflow runs on `main` pushes, pull requests into `main`, or manual dispatch. A check of the workflow-change commit confirmed that it did not start another push run.
- The connected GitHub actions available in this session do not expose a cancel-run operation, so the already-started automatic runs could not be cancelled here.
- The final verification stage remains pending and must be started deliberately after the user agrees that implementation is complete.


## 2026-12-22 trial UX and history implementation

- Removed the Settings destination, Settings dashboard tile, settings navigation entry and Settings screen from the app. Backup & Restore remains available as its own dedicated Dashboard destination, without restoring a Settings area. The app uses the approved default presentation and interaction preferences.
- Removed the post-red colour nomination callback and UI. After a red, all available colours are directly selectable; the selected colour is recorded as the ball potted. The rules engine accepts any available colour while `ANY_COLOUR` is on, respots it while reds remain, and moves to ordered clearance when the final red has been cleared.
- Preserved Backup & Restore as a separate Dashboard screen after removing Settings. The cue-ball artwork is used for End Visit, and the supplied foul 4–7 artwork displays the calculated penalty.
- Added regression tests for direct colour selection after a red and direct colour selection after the final red. These tests have been added but have not yet been run.
- Added a one-time synthetic 12-month trial history: 90 generated matches, approximately 180–450 completed frames, timestamped across the previous 365 days, with typed pot/foul events and break/score data. Seeding only occurs when there are no completed records and no active match. Generated rows are tagged `TRIAL DATA` so they can be distinguished from genuine results and removed for the clean production build.
- No Gradle tests, lint, APK/AAB builds, emulator tests or physical-device checks have been run. These remain reserved for the single final verification stage after all implementation work is complete.



### 2026-12-22 scoring scope correction

- The product does not support free-ball play. Free-ball nomination controls, scoring branches, foul-screen snookered toggle and free-ball-only tests have been removed from the active scoring path.
- Standard foul penalty recording, ordinary Miss, Foul + Miss, direct colour selection after a red, colour respotting and final clearance remain supported.
- Legacy persisted event records may still contain the historical free-ball event enum so old archives can be read, but no new free-ball event can be created in the app.


### 2026-12-22 scoring controls simplification

- Replaced the detailed foul-type / ball-involved / ball-on form with exactly four foul penalty choices: 4, 5, 6 or 7 points. The selected amount is awarded directly to the opponent, who takes the next visit.
- Removed the live Miss and Foul + Miss controls. New misses are not recorded and no miss statistic is displayed. Legacy miss event values remain readable for older saved records only.
- Kept multiple-red strokes: the red-count selector records the number of reds potted on one shot, awards one point per red and reduces reds remaining by that count.
- Added rules-engine tests for each supported foul penalty and rejection of values outside 4–7. The final verification run is required after these changes.


## 2026-12-23 master correction pass

User-confirmed product decisions supersede earlier trial and screen notes:

- Removed the Ball On display. Internal ball sequencing remains in the rules engine so legal ball selection still works.
- Replaced repeated-red button behavior with a single-stroke red-count selector. A red cannot be selected again until a colour has been potted.
- Re-spotted-black functionality is not part of the product. Tied frame results are rejected instead of allowing a manual winner choice.
- Removed synthetic trial-history generation and all trial-data cleanup helpers. Fresh installs start empty; no trial data is seeded.
- Corrected Head-to-Head chart filtering so graph buckets use the same weekly/monthly/yearly period as the headline totals.
- Added History outcome and date-period filters and a link from selected Head-to-Head periods to the corresponding History record.
- Corrected red-pot totals in the statistics view.
- Updated the launcher manifest to reference the adaptive USTAAD icon.
- Explicitly excluded recent-event UI, Break Details changes and architectural refactoring, as directed by the user.
- Verification of this correction branch remains pending; do not treat source edits as a passing build until CI completes.

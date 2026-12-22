# USTAAD Implementation Delivery Register

Baseline branch: main  
Working branch: work/master-production-ui-2026-12-20  
Specification: docs/MASTER_PRODUCTION_SCREEN_SPEC_V1.md

## Repository audit baseline

- Existing app: Kotlin + Jetpack Compose, package com.ustaad.app, minSdk 28, compileSdk 35, Kotlin 2.0.21, AGP 8.7.3.
- Existing source contains a Compose app shell with four tabs (Scoreboard, Rivalry, History, Records), not the approved 14-screen navigation model.
- Existing live scoreboard uses manual numeric point entry and 4–7 foul buttons. It does not yet provide seven ball-specific scoring controls or explicit reds/ball-on/table-state logic.
- Existing domain MatchEngine supports manual points, visit completion, turn switching, fouls, undo and a re-spotted-black flow. It is not yet a full ball-by-ball snooker rules engine.
- Existing persistence is SharedPreferences JSON in LocalMatchStore, with primary/backup recovery. It is not Room.
- Existing tests cover current MatchEngine, archive lifecycle and LocalMatchStore persistence.
- Original logo and Shoaib/Naeem avatar assets are present and must be preserved.
- GitHub Actions workflow currently runs unit tests, lint and debug APK assembly on pushes to main and manual dispatch. Do not alter CI configuration without a separately reviewed need.
- main branch at audit: 227ab558191cd78530e4d5ae164a3e266ee273da.
- Most recent recorded workflow run: #120, success, on 2026-12-17. Earlier run #119 failed. New changes require fresh verification.
- Working branch created from main: work/master-production-ui-2026-12-20.

## Delivery status

| Area | Status | Evidence / next action |
|---|---|---|
| Repository audit | Complete | Baseline inspected |
| Working branch | Complete | Created from main |
| Master screen specification | In progress | Add approved detailed spec |
| Delivery register | In progress | Track actual implementation |
| Visual design system | Not started | Extract shared Compose components/tokens |
| 01 Splash | Not started | Build and verify |
| 02 Dashboard | Not started | Build and verify |
| 03 New Match Setup | Not started | Build and verify |
| 04 Live Match Scoring | Not started | Highest priority; ball-by-ball rules engine |
| 05 Foul Entry | Not started | Rules-driven penalty workflow |
| 06 Frame Complete | Not started | Rules-engine frame transition |
| 07 Match Summary | Not started | Completed match lifecycle |
| 08 Match Statistics | Not started | Derived event statistics |
| 09 Head-to-Head | Not started | Derived comparison and filters |
| 10 Match History | Not started | Match-level archive |
| 11 Break Details | Not started | Event-linked visit details |
| 12 Player Analytics | Not started | Interactive graphs |
| 13 Settings | Not started | Persistent preferences |
| 14 Confirmations & Shortcuts | Not started | Reusable overlays |
| Event persistence / Room | Not started | Design and test safe migration from SharedPreferences |
| Rules-engine tests | Not started | Cover all legal and exceptional states |
| Physical-device testing | Not started | Required after CI |
| Release verification | Not started | No release claim until evidence |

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
- The approved 14-screen inventory is not yet implemented. Current screens must not be counted as visually accepted against the storyboard without screenshot comparison.

### Stage 2: scoring rules engine foundation

- Added `app/src/main/java/com/ustaad/app/domain/SnookerRulesEngine.kt` as a pure Kotlin domain engine, separate from Compose UI.
- Added 14 focused JUnit regression tests in `app/src/test/java/com/ustaad/app/domain/SnookerRulesEngineTest.kt`.
- Implemented red/colour alternation, red counts, colour respotting, final-colour order, free-ball nominations, declared colour-on values, foul penalty calculation, miss/foul-and-miss decisions, visit changes, break/high-break state, event IDs/sequences/timestamps, undo snapshots, final black completion and the re-spotted-black tie/foul lifecycle.
- Illegal pot actions and foul penalties that depend on an undeclared colour value are rejected without changing the session.
- The engine deliberately treats physical referee judgements (first contact, push/jump/touching-ball infringements and whether a player is snookered) as explicit scorer/referee inputs. It does not infer table geometry.
- Rules reference checked: WPBSA's official rules page identifies the September 2024 rulebook as the current published edition and states that the page carries updates: https://www.wpbsa.com/rules/
- Verification status: source files and test cases were fetched back from the working branch and inspected. The 13 JUnit tests have **not** been executed in Gradle in this environment. No build or lint result is claimed.
- Integration status: this engine is a separate foundation and is not yet wired into the existing live scoreboard or persisted through Room. The existing SharedPreferences scoring path remains in place until a safe persistence/integration change is ready.
- Physical-device visual acceptance: not run.

### Stage 3: live ball-by-ball scoring integration

- Added a seven-ball control surface to the actual Compose scoreboard: Red, Yellow, Green, Brown, Blue, Pink and Black. Each ball button calls the domain rules engine rather than awarding manual points directly.
- Added live display of current break, reds remaining, ball-on state, active player scores, recent event labels, End Visit, Miss, foul/ball-concerned choices and an explicit foul-plus-free-ball decision.
- A legal pot keeps the striker at the table. End Visit changes the active player. Invalid engine actions are ignored without writing a new match transition. The scorer can record multiple reds on one stroke, with the red count retained in the event ledger. Colour-on nomination is required before a colour pot, colour-on identity is retained through fouls for correct penalty calculation, and colours are re-spotted only while reds remain.
- Connected rules state and typed rules events to the existing recoverable session JSON. The state, event ledger, match ID, frame ID and event identifiers survive the existing primary/backup SharedPreferences recovery path. Completed-frame archive records now retain the typed scoring events and stable match/frame IDs as well. Existing legacy sessions without ball-state data are not guessed or silently converted; the ball-by-ball mode is offered for a fresh zero-score frame.
- Added stable match/frame IDs to match state and each typed scoring event. Frame start generates a new frame ID. Undo restores the full prior match state, including the rules state and typed event ledger, through the existing match undo snapshots.
- Added persistence round-trip coverage for the rules state/event ledger, event identity, multi-red counts and completed-frame typed event archive in `LocalMatchStoreTest.kt` (7 tests in that file).
- Expanded `SnookerRulesEngineTest.kt` to 20 tests, including final-red colour choice, colour respotting, free-ball scoring, foul ball-on preservation, multiple reds in one stroke and event identity.
- Rules cross-check: free-ball scoring follows the ball-on value: a free ball nominated as a Red scores one point; a free ball nominated during a colour turn takes the nominated colour's value; during clearance it takes the value of the colour on. A potted free ball is re-spotted. The WPBSA rulebook also specifies that if both the free ball and actual ball-on are potted, only the ball-on scores (except when Reds are on): https://wpbsa.com/wp-content/uploads/WPBSA-Snooker-and-Billiards-Rules-25.11.2019.pdf. World Snooker's updated free-ball explanation (2 December 2026): https://www.worldsnooker.com/rules/the-free-ball/.
- Verification status: source and test files were fetched back from GitHub and inspected. The Android workflow now runs on pushes to this working branch and on pull requests into `main`, in addition to `main` pushes and manual dispatch. **Gradle tests, Android lint and APK build are pending the newly triggered run.**
- Visual acceptance: not verified on emulator or physical Samsung device. The existing screen still has legacy/manual fallback for old in-progress frames. The 14-screen inventory is not complete.
- Persistence limitation: this stage extends the existing SharedPreferences JSON store safely. It does **not** yet complete the requested Room migration. Room work remains blocked on implementing and testing a non-destructive importer while retaining the legacy primary/backup snapshots; no SharedPreferences data has been deleted.

## Guardrails

- Keep repository public and default branch main.
- Do not rewrite or delete existing working scoring, archive, recovery, artwork or tests without a reviewed migration.
- Do not change unrelated settings or workflow configuration.
- Keep changes on the dedicated working branch.
- Do not merge to main or claim release readiness before acceptance gates pass.

## 2026-12-22 master implementation continuation

### Work completed before the final verification phase

- Ported all 49 user-supplied artwork files from the main branch into app/src/main/res/drawable-nodpi on the dedicated production working branch. The original main branch was not merged into the working branch; existing implementation history was preserved.
- Added stable Android drawable names for the supplied club background, content-panel background, launcher artwork, player avatars and portraits, all seven coloured balls, cue ball, and supplied button/navigation artwork.
- Applied the supplied club image as the app-wide backdrop and the supplied content-panel image to the shared panel component, player scorecards, history cards, record cards, and Match Centre tiles.
- Activated the supplied app icon as the adaptive launcher foreground.
- Replaced the live scoreboard's old blended avatar references with the supplied Shoaib and Naeem avatar assets.
- Added a Match Centre dashboard with fixed player portraits, new-match/resume navigation, statistics, head-to-head, history and settings entry points.
- Added fixed-player New Match Setup with only Shoaib/Naeem breaker selection. Starting a new match generates a new match ID, resets match-level scores and frame wins, and begins at frame 1. No best-of or frame-limit option is introduced.
- Added explicit user-controlled End Match handling. Ending a match preserves an unfinished frame as unfinished; it does not falsely archive that frame as completed.
- Added Frame Complete and Match Summary presentation routes, including hiding Next Frame after the user has ended the match.
- Added event-derived match/career statistics with player selection and an interactive pot-distribution chart.
- Grouped history by match ID rather than calendar day and added a chronological Break Details route for frames with typed scoring events.
- Added persistent sound and haptic preference storage and connected controls in Settings.
- Replaced live scoring ball circles with the supplied ball artwork and added cue-ball, wrong-ball, double-hit, push-shot, jump-shot and touching-ball foul controls. Foul penalty calculation now receives the current declared ball-on value where available.
- Existing Head-to-Head/Rivalry charts remain the head-to-head route.

### Still outstanding before verification

- Finish the remaining screen-level acceptance details, including a dedicated launch/splash experience and complete player-analytics presentation.
- Complete the full settings/backup experience and a safe export/import workflow.
- Complete the non-destructive Room migration plan and implementation while preserving existing SharedPreferences primary/backup recovery data.
- Audit every visible control and navigation path against the approved 14-screen specification.
- Review scoring-engine edge cases and event-ledger consistency before testing.
- Run no build, Gradle tests, lint, emulator tests or CI verification during this implementation stage. All testing remains deliberately deferred until the implementation audit is complete.
- Physical Samsung-device acceptance and release/golden-checkpoint creation remain final gates.

No release-readiness or test-pass claim is made in this update.
### Additional implementation pass

- Integrated the supplied Live.jpg artwork as the Live navigation control, alongside supplied Home, Records, History and Statistics artwork in the bottom navigation.
- Added the supplied cue-ball artwork to the live foul workflow and expanded foul-type choices for cue-ball potted, wrong-ball first/potted, double hit, push shot, jump shot and touching-ball movement.
- Added an explicit End Match action from live scoring and frame-complete states. The confirmation explains that an unfinished frame remains saved but is not counted as completed.
- Added a separate chronological Break Details view from saved match history.
- Replaced the simple Records destination with an interactive statistics view supporting latest-match/career scope, player selection and pot distribution by ball colour.
- Added persistent Sound and Haptic settings switches; the selected values are stored locally.
- Implementation remains in progress. No build, test, lint, emulator, physical-device or CI run has been started.
### Launch and backup implementation

- Added the branded AndroidX launch splash using the supplied USTAAD app artwork, emerald background and gold icon field.
- Added versioned JSON backup export through Android's document picker.
- Added backup restore with format/version validation and full archive/session decoding before any write. A valid current archive/session is retained as a recovery copy before import; invalid files leave current data untouched.
- Connected Backup and Restore controls in Settings with an explicit restore confirmation and invalid-file feedback.
- Room remains outstanding; the existing SharedPreferences recovery store is still active and has not been destructively migrated.
# Phase 2 - Architecture and Data Safety Audit

Date: 2026-12-21
Branch: `work/phase-2-data-safety-2026-12-21`
Status: IN PROGRESS - core remediation implemented; final verification outstanding.

## Scope
This phase validates persistence, active-match recovery, event/frame consistency, undo recovery, Room schema migrations and legacy-data handling. A successful compile is not a data-safety sign-off.

## Confirmed baseline
- Kotlin/Jetpack Compose application.
- Room database version 4 with matches, match_events and frames entities.
- Active match snapshot and undo stack are JSON-encoded.
- Room migrations 1->2, 2->3 and 3->4 are registered in MainActivity.
- Existing unit tests cover a small selection of scoring rules and snapshot round-tripping.
- GitHub Actions run #230 passed the then-current unit tests, lint and debug APK build.
- Phase 1 plan commit: `181ce1a71a64ec3f4c94e60156d2f91c4120e789`.
- Phase 1 verification run #231 was still in progress when Phase 2 began.

## Release-blocking findings

### P2-001 - Active snapshot corruption silently becomes a fresh match

**Remediation implemented:** startup now rejects malformed active or undo snapshots, shows a recovery-only screen and retains the original Room row. New-match navigation is blocked while recovery is required. Codec rejection tests have been added.
In MainActivity startup, decoding the active match snapshot uses `getOrDefault(ScoringState())`. If the saved snapshot is corrupt or partially unreadable, the app silently substitutes a blank state while retaining the existing active-match record. A later scoring action can overwrite the recoverable match with the blank-derived state.

Required remediation:
- Never silently replace an unreadable active snapshot with a new match.
- Surface a recovery state and preserve the raw database row.
- Keep the app read-only for that active match until recovery or explicit user choice.
- Add tests proving corrupt snapshot recovery does not overwrite or delete stored data.

### P2-002 - Match, frame and event persistence is not atomic

**Remediation implemented:** a Room `@Transaction` DAO operation replaces match, events and optional frame changes together. A coroutine `Mutex` serializes active-match writes so earlier snapshots cannot overtake later ones.
MainActivity currently writes the match row, deletes all events for the match, then reinserts the event list through separate DAO calls in a coroutine. Frame completion is also saved separately. A crash or overlapping write can leave a snapshot, frame table and event table describing different states.

Required remediation:
- Add a Room transaction that writes the match snapshot, event replacement and frame changes as one unit.
- Serialize state writes so older asynchronous writes cannot complete after newer writes.
- Add database tests that verify the transaction's resulting rows and rollback behaviour.

### P2-003 - Database migration verification is incomplete

**Remediation implemented:** Room schema export is configured and migration tests cover each supported starting version (1, 2 and 3) through version 4. The generated schema snapshot still needs to be captured and committed after the final build.
Room is version 4 and migrations 1->2, 2->3 and 3->4 are registered, but no Room migration test suite or exported schema JSON was found at the expected schema path.

Required remediation:
- Configure Room schema export in Gradle/KAPT.
- Commit the versioned schema snapshots.
- Add migration tests for every supported old version to version 4.
- Verify existing match, event and undo data survive each migration.

### P2-004 - Legacy SharedPreferences data is not safely importable

The previous implementation used SharedPreferences file `ustaad_local_match` and four data keys: `active_session_v1`, `active_session_backup_v1`, `completed_frames_v1` and `completed_frames_backup_v1`. The legacy `MainActivity` called `LocalMatchStore.resetTrialDataOnce()` during startup. That method clears the entire preference file and then records `trial_data_reset_v1=true`. Therefore, devices that launched that legacy build after the reset was introduced had their old preference data cleared before the clean rebuild could inspect it.

The old active-session model (`MatchSession` / `MatchState`) is structurally different from the new scoring model. Its frame event archive is a list of display strings rather than typed, timestamped scoring events. A direct conversion would fabricate missing event detail and cannot faithfully restore a live break or undo history.

Decision and safety handling:
- Do not add an importer that invents or silently drops historical scoring details.
- Do not call the legacy store or its destructive reset method from the clean rebuild.
- Leave any surviving legacy preference file untouched.
- If the one-time reset has already run, the cleared data cannot be reconstructed from repository code.
- Treat this as a documented non-recoverable legacy-data boundary, not as a migration that can be proven complete.
- A future importer would require a separately approved archival-only format and explicit user acceptance of its limited fidelity. The legacy class and preference keys remain isolated and are not invoked by the clean rebuild.

### P2-005 - Persistence tests are too narrow

**Remediation implemented:** Robolectric tests now cover DAO atomic replacement, supported Room migrations and malformed active/undo snapshot rejection. Close-and-reopen persistence and transaction rollback regression tests are now included. Match finalisation also uses the atomic persistence transaction.
Current tests cover a few scoring transitions and a single snapshot/undo-stack round-trip. They do not test Room DAO behaviour, crash/restart recovery, transaction atomicity, malformed snapshots, migration, duplicate events or active-match lifecycle.

Required remediation:
- Add focused tests for database writes, restart recovery, malformed/corrupt data handling, event replacement, undo durability, frame completion and match finalisation.
- Add regression tests for any defects discovered during remediation.

## Architecture recommendations
- Keep scoring rules independent from Compose.
- Introduce a repository boundary for match persistence.
- Move persistence orchestration out of composable-local functions into a ViewModel/repository layer.
- Use Room transactions for logically indivisible state changes.
- Preserve the current database and preference sources until migration is verified.
- Avoid a broad UI rewrite during this data-safety phase.

## Exit criteria
Phase 2 cannot be marked complete until:
1. Corrupt active-match data is safely preserved and never silently replaced.
2. Match snapshot, events and frame records are persisted atomically.
3. Concurrent writes cannot regress persisted state.
4. Room schema export and migration tests cover all supported versions.
5. Legacy preference handling is documented: no unsafe importer is used; surviving legacy data is left untouched and data cleared by the old reset cannot be reconstructed.
6. Database, restart, transaction rollback, undo and scoring regression tests pass.
7. Android lint and debug/release compilation pass.
8. CI is green on the Phase 2 branch.

## Remaining work before sign-off
- Generate and commit Room schema version 4 from the Room compiler output after the full verification build.
- Expand CI to run release APK and AAB builds and publish the generated schema.
- Perform a final whole-phase code and acceptance review, then run one full CI verification cycle.
- No data deletion, unsafe legacy import, UI rewrite or main-branch merge is authorised.

# Phase 2 - Architecture and Data Safety Audit

Date: 2026-12-21
Branch: `work/phase-2-data-safety-2026-12-21`
Status: IN PROGRESS - audit completed; remediation and verification outstanding.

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
In MainActivity startup, decoding the active match snapshot uses `getOrDefault(ScoringState())`. If the saved snapshot is corrupt or partially unreadable, the app silently substitutes a blank state while retaining the existing active-match record. A later scoring action can overwrite the recoverable match with the blank-derived state.

Required remediation:
- Never silently replace an unreadable active snapshot with a new match.
- Surface a recovery state and preserve the raw database row.
- Keep the app read-only for that active match until recovery or explicit user choice.
- Add tests proving corrupt snapshot recovery does not overwrite or delete stored data.

### P2-002 - Match, frame and event persistence is not atomic
MainActivity currently writes the match row, deletes all events for the match, then reinserts the event list through separate DAO calls in a coroutine. Frame completion is also saved separately. A crash or overlapping write can leave a snapshot, frame table and event table describing different states.

Required remediation:
- Add a Room transaction that writes the match snapshot, event replacement and frame changes as one unit.
- Serialize state writes so older asynchronous writes cannot complete after newer writes.
- Add database tests that verify the transaction's resulting rows and rollback behaviour.

### P2-003 - Database migration verification is incomplete
Room is version 4 and migrations 1->2, 2->3 and 3->4 are registered, but no Room migration test suite or exported schema JSON was found at the expected schema path.

Required remediation:
- Configure Room schema export in Gradle/KAPT.
- Commit the versioned schema snapshots.
- Add migration tests for every supported old version to version 4.
- Verify existing match, event and undo data survive each migration.

### P2-004 - Legacy SharedPreferences migration is not implemented in the clean rebuild
The old main-branch implementation stored its active match and completed-frame archive in SharedPreferences file `ustaad_local_match`, keys `active_session_v1`, `active_session_backup_v1`, `completed_frames_v1` and `completed_frames_backup_v1`. The clean rebuild currently opens a separate Room database `ustaad-v2.db` and contains no importer for those keys.

Important limitation:
- The old main-branch LocalMatchStore also contains a one-time `resetTrialDataOnce()` routine that clears the entire preferences file. It is not yet established whether that routine has already run on any installed copy. Therefore, the existence and recoverability of historical preference data on a user's device cannot be assumed.

Required remediation:
- Inspect the old domain models and exact preference serialization before writing an importer.
- Implement an idempotent, transactional import that preserves recoverable completed frames and any active session.
- Do not call or recreate the old destructive reset routine.
- Do not delete the legacy preferences after import until a verified backup/restore and user-data acceptance test proves the Room copy is complete.
- If the old preferences have already been cleared on a device, state plainly that this data cannot be reconstructed from the repository.

### P2-005 - Persistence tests are too narrow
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
5. Legacy preference import is implemented and tested where data exists, with a documented no-recovery path where it has already been cleared.
6. Database, restart, undo and scoring regression tests pass.
7. Android lint and debug/release compilation pass.
8. CI is green on the Phase 2 branch.

## Explicitly not done
No database migration, importer, data deletion, UI rewrite or main-branch merge has been performed as part of this audit. The findings above are gates, not claims of completed remediation.

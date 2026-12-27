# USTAAD Master Release Readiness

Status: PREPARATION IN PROGRESS
Baseline: `bf2344f92a1aac2083fa92a1dac1bea57c5ac814`
Preparation branch: `work/master-release-preparation-2026-12-27`

This checklist is the release gate for the native Android USTAAD application. It does not authorise a production release, Play Store submission, or replacement of the current app until every required gate is signed off.

## Product invariants

- Exactly two players: Shoaib and Naeem.
- Open-ended matches. No best-of selector or predetermined frame limit.
- Preserve the approved live scoring, foul, undo, frame, match, history, statistics, Break Details, and Backup & Restore behaviour.
- Preserve the approved club background, content panels, splash screen, launcher icon, portraits, ball artwork, and button artwork.
- No old USTAAD project screens, player systems, or assets.
- No synthetic trial data in a production build. A fresh install must start with empty match history.

## Gate 1: Source and change control

- [x] Create a dedicated master-release preparation branch from the latest user-approved working-branch commit.
- [x] Restrict Android verification push triggers to `main`; retain pull-request-to-main and manual triggers.
- [ ] Review all three open draft pull requests (#1, #2, #3) and consolidate their intended changes into one reviewed release candidate. Do not merge a trial-only PR.
- [ ] Review all open GitHub issues and close only items demonstrably resolved.
- [ ] Confirm the final release candidate is based on the current approved UI and scoring work, not an older checkpoint.

## Gate 2: Functional and data acceptance

Automated test sources currently cover MatchEngine, SnookerRulesEngine, FrameArchiveManager, HeadToHeadStats, LocalMatchStore, and RoomMatchRepository.

- [ ] Verify each coloured ball input, red scoring, final black, turn switching, undo, and foul options (4-7).
- [ ] Verify retake / next-player foul decisions match the approved product behaviour.
- [ ] Verify frame completion rejects tied scores and alternates the break-off correctly.
- [ ] Verify open-ended match progression, manual match ending, and active-match recovery after process/app restart.
- [ ] Verify history summaries, highest breaks, fouls, break-by-visit details, and weekly/monthly/yearly analytics.
- [ ] Verify Room persistence, import/export, malformed backup handling, and restore failure recovery.
- [ ] Verify fresh install has no trial/demo match data.
- [ ] Confirm only Shoaib and Naeem can be selected.

## Gate 3: Android platform and release configuration

Current inspected configuration (after the API 36 preparation change):
- applicationId: `com.ustaad.app`
- minSdk: 28 (Android 9)
- compileSdk / targetSdk: 36
- Android Gradle Plugin: 8.9.1
- Kotlin: 2.0.21
- versionCode: 1
- versionName: 0.1.0
- Room database: version 1, schema export disabled
- Manifest currently declares no runtime permissions and sets `allowBackup=false`.

Required before a public Google Play release:
- [x] Upgrade compileSdk and targetSdk to API 36 and align the toolchain to AGP 8.9.1 / Gradle 8.11.1 (API 36 minimum AGP is 8.9.1).
- [ ] Verify the API 36 toolchain and runtime behaviour in CI and on the Samsung device.
- [ ] Test API 36 behaviour changes on a device/emulator; do not treat an SDK-number change as sufficient.
- [ ] Set production versionCode/versionName policy. Never reuse a published versionCode.
- [ ] Review manifest, exported components, permissions, backup/data handling, and privacy disclosures.
- [ ] Enable Room schema export and add migration tests before any schema changes are shipped.
- [ ] Add release minification/resource shrinking only after verifying the release build and all artwork.

Google Play policy requires new apps and app updates to target Android 16 (API 36) or higher from 31 August 2026. See https://support.google.com/googleplay/android-developer/answer/11926878

## Gate 4: Build, signing, and artefacts

- [x] Replace the 50 MiB hard stop with a 75 MiB preparation ceiling. The last measured debug APK was 62,768,719 bytes; the smaller size target was not a user requirement and must not damage supplied artwork.
- [ ] Run unit tests and Android lint successfully on the release candidate.
- [ ] Build debug APK, release APK, and release AAB successfully.
- [ ] Inspect APK/AAB contents and confirm package identity, version, SDK levels, and resource integrity.
- [ ] Configure production signing using a securely stored private key / CI secrets. Never commit signing keys or passwords.
- [ ] Verify the signed APK certificate and AAB signing identity; retain secure backup of the production key.
- [ ] Produce checksums and retain the exact signed release artefacts.

The current project has no production signing configuration. Any release artefact built before signing is configured is a verification artefact only, not a distributable master release.

## Gate 5: Real-device acceptance

- [ ] Install the signed release candidate on the user's Samsung device.
- [ ] Run a complete real match including fouls, undo, frame changes, match end, and history.
- [ ] Force-close/reopen during an active match and verify recovery.
- [ ] Test backup and restore with real match history.
- [ ] Review every screen for clipping, scaling, unreadable text, missing images, and navigation failures.
- [ ] Confirm no data loss across app updates from the previous test build.

## Gate 6: Master release

- [ ] All automated checks pass on the exact release commit.
- [ ] All real-device acceptance checks pass.
- [ ] No open release-blocking defects.
- [ ] Create a protected, immutable master checkpoint/tag.
- [ ] Publish the final signed APK and AAB with checksums and release notes.
- [ ] Only then mark USTAAD MASTER RELEASE as complete.

## Known blockers at start of preparation

1. Latest completed CI run failed only at the previous 50 MiB size gate after producing a 62,768,719-byte debug APK; the release build steps were skipped. The preparation branch now raises the ceiling to 75 MiB and adds the API 36 toolchain update. A new passing run is still required.
2. Three draft PRs (#1, #2, #3) remain open and need deliberate consolidation/review.
3. Current targetSdk is 35; a new Play Store app/update must target API 36 or higher.
4. No production signing configuration or signed release artefact is present.
5. No physical Samsung-device acceptance has been recorded.
6. Room schema export is disabled, so migration readiness is not yet established.

## Release decision

Do not merge to `main`, tag a master release, or describe any current APK as production-ready until Gates 1-6 are complete.
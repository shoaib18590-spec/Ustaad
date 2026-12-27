# USTAAD Private APK Readiness

Status: PREPARATION IN PROGRESS
Preparation branch: `work/master-release-preparation-2026-12-27`

This is a private, one-off USTAAD APK for installation on the user's Samsung device. There is no Google Play submission and no planned update path. The deliverable is the automatically signed debug APK. Do not add production keystore, CI signing-secret, AAB, or Play Store work.

## Product invariants

- Exactly two players: Shoaib and Naeem.
- Open-ended matches. No best-of selector or predetermined frame limit.
- Preserve the approved live scoring, foul, undo, frame, match, history, statistics, Break Details, and Backup & Restore behaviour.
- Preserve the approved club background, content panels, splash screen, launcher icon, portraits, ball artwork, and button artwork.
- No old USTAAD project screens, player systems, or assets.
- No Settings section.
- No synthetic trial data. A fresh install must start with empty match history.

## Gate 1: Source and scope review

- [ ] Review the consolidated change set against the latest approved USTAAD design and scoring decisions.
- [ ] Confirm no Settings entry or Settings screen is reachable.
- [ ] Confirm no Match Replay or separate Match Report screen is present.
- [ ] Confirm Backup & Restore remains unchanged.
- [ ] Confirm only Shoaib and Naeem can be selected.
- [ ] Confirm fresh installs contain no synthetic trial history.
- [ ] Confirm the final candidate is not based on an older checkpoint.

## Gate 2: Functional and data verification

- [ ] Verify each coloured ball input, multiple reds, final black, turn switching, undo, and foul options (4-7).
- [ ] Verify the approved foul retake / next-player behaviour.
- [ ] Verify frame completion, open-ended progression, and manual match ending.
- [ ] Verify active-match recovery after force-close and app restart.
- [ ] Verify match history summaries, highest breaks, fouls, break-by-visit details, and weekly/monthly/yearly analytics.
- [ ] Verify Room persistence and Backup & Restore, including malformed backup handling and restore failure recovery.
- [ ] Verify navigation and every screen at the target phone's display size.

## Gate 3: Automated Android verification

Current configuration:
- applicationId: `com.ustaad.app`
- minSdk: 28 (Android 9)
- compileSdk / targetSdk: 36
- Android Gradle Plugin: 8.9.1
- Gradle: 8.11.1
- Kotlin: 2.0.21, retained for compatibility with Room 2.6.1's annotation processor
- versionCode: 1
- versionName: 0.1.0
- Manifest disables Android automatic backup.

- [ ] Unit tests pass on the exact final commit.
- [ ] Android lint passes on the exact final commit.
- [ ] Debug APK assembles successfully.
- [ ] Debug APK is below the 75 MiB CI ceiling.
- [ ] Confirm APK package identity, version, SDK levels, and required artwork.
- [ ] Confirm the APK is signed by the Android debug build process and is installable.

## Gate 4: Samsung-device acceptance

- [ ] Install the debug-signed APK on the Samsung device. If its signature differs from an older installed test build, uninstall that build first.
- [ ] Run a complete match including scoring, fouls, undo, frame changes, and match end.
- [ ] Force-close/reopen during an active match and verify recovery.
- [ ] Test Backup & Restore with real match history.
- [ ] Review every screen for clipping, scaling, unreadable text, missing images, and navigation failures.
- [ ] Confirm match data remains available after app restart.

## Gate 5: Completion

- [ ] All automated checks pass on the exact candidate commit.
- [ ] Samsung-device acceptance checks pass.
- [ ] No open release-blocking defects.
- [ ] Preserve the verified source commit and exact APK artifact.
- [ ] Provide the final debug-signed APK for private installation.

## Known technical context

- Run #496 exposed a Room 2.6.1 metadata limitation with Kotlin 2.2.21. Kotlin was returned to 2.0.21, matching the previously successful build toolchain. A fresh run on the current commit is required.
- The previous successful Run #494 was before the current release-preparation changes; it is not proof that this candidate passes.
- The previous measured debug APK was 62,768,719 bytes. Image quality must not be reduced merely to chase a smaller file.

## Completion rule

Do not call USTAAD finished until the current candidate passes automated checks and the private APK has been installed and exercised on the Samsung device.

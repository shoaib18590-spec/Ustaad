# USTAAD

Native Android snooker scoring and match-history app for Shoaib and Naeem.

## Product decisions

- Kotlin + Jetpack Compose, Android 9 and later.
- Two fixed players: Shoaib and Naeem.
- Open-ended matches, no best-of selector and no frame limit.
- Combined live scoreboard with ball-by-ball scoring.
- No replay screen or separate match-report screen.
- Offline-first records and active-match recovery.
- Emerald club visual identity, metallic gold accents and the supplied USTAAD artwork.

## Implemented

- Branded splash and Match Centre dashboard.
- Inline break-off selection, New Match and Resume Match.
- Seven ball controls, single-stroke multiple-red count selection, reds remaining, visits, four foul penalties and undo.
- Frame completion, match ending and match summary.
- Match history, records, head-to-head and player analytics.
- Break details with selectable scoring events.
- Statistics and records for breaks, fouls, pot colours, frame scores and match results.
- Settings for sound, haptics and compact controls.
- Validated JSON backup/restore through files and clipboard.
- Room persistence for completed frames, completed matches and the active match, with SharedPreferences recovery.
- Supplied club background, content-panel image, launcher icon, player portraits/avatars, ball images and action artwork.

## Verification and release status

The final user-requested verification programme remains deferred. A working-branch push trigger in the Android workflow unintentionally started several GitHub Actions runs during implementation. Those runs are not treated as final acceptance because the source was still changing. The trigger has now been restricted to `main` pushes, pull requests into `main`, and manual dispatch, so working-branch implementation commits no longer start runs.

A fresh final verification programme and real Samsung-device acceptance are still required. This repository does not claim a signed production release.

## Build configuration

- Package: `com.ustaad.app`
- Minimum SDK: 28
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- Room: 2.6.1

# USTAAD

Native Android snooker scoring and match-history app for Shoaib and Naeem.

## Product decisions

- Kotlin + Jetpack Compose, Android 9 and later.
- Two fixed players: Shoaib and Naeem.
- Open-ended matches, no best-of selector and no frame limit.
- Combined live scoreboard with ball-by-ball scoring.
- No replay screen, separate match-report screen, or Settings section.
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
- Validated JSON backup/restore through files and clipboard.
- Room persistence for completed frames, completed matches and the active match, with SharedPreferences recovery.
- Supplied club background, content-panel image, launcher icon, player portraits/avatars, ball images and action artwork.

## Verification and private installation

The current working branch is undergoing automated verification. CI success does not replace installing and testing the debug-signed APK on the Samsung device.

The deliverable is one automatically debug-signed APK for private installation. There is no Google Play submission, production signing setup, AAB deliverable, or planned update path.

## Build configuration

- Package: `com.ustaad.app`
- Minimum SDK: 28
- Compile/target SDK: 36
- Android Gradle Plugin: 8.9.1
- Kotlin: 2.0.21
- Room: 2.6.1

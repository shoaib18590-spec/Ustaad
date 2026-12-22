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
- Seven ball controls, multi-red scoring, ball-on state, reds remaining, visits, misses, foul decisions and undo.
- Frame completion, match ending and match summary.
- Match history, records, head-to-head and player analytics.
- Break details with selectable scoring events.
- Statistics for breaks, fouls, misses, pot colours and frame scores.
- Settings for sound, haptics and compact controls.
- Validated JSON backup/restore through files and clipboard.
- Room persistence for completed frames, completed matches and the active match, with SharedPreferences recovery.
- Supplied club background, content-panel image, launcher icon, player portraits/avatars, ball images and action artwork.

## Current development status

The implementation pass is complete and has been committed to the dedicated working branch:

`work/master-production-ui-2026-12-20`

**Verification has intentionally been left until last.** No final Gradle tests, Android lint, APK/AAB builds, emulator runs or physical Samsung-device tests have been started in this implementation pass.

Do not treat the app as release-ready until the final automated verification and real-device acceptance programme passes. The current repository does not claim a signed production release.

## Build configuration

- Package: `com.ustaad.app`
- Minimum SDK: 28
- Compile/target SDK: 35
- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- Room: 2.6.1

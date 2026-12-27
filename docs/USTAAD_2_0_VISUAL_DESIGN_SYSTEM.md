# USTAAD 2.0 Visual Design System

## Product separation
- Display name: USTAAD 2.0
- Version: 2.0.0
- Application ID: com.ustaad.app.v2
- Keep the original com.ustaad.app application identity and its release branch unchanged. Both apps must be installable side by side.

## Design intent
A premium private snooker-club atmosphere: refined, calm, tactile and legible. The interface should feel crafted rather than overloaded with effects.

## Palette
- Deep baize: #061F18
- Dark emerald: #103B2B
- Champagne gold: #DDBB70
- Warm ivory: #FFF4DF
- Muted sage: #B7C5BA
- Near-black green: #03140F

Use gold for hierarchy, selected states and fine framing. Reserve brighter snooker-ball colours for actual balls, player comparison data and meaningful scoring states.

## Component rules
- Use one consistent rounded-panel geometry and restrained champagne-gold border.
- Use soft, short shadows. Avoid thick neon outlines and excessive glow.
- Keep panel photography subtle beneath a dark emerald overlay so text remains readable.
- Use warm ivory for primary content, muted sage for supporting labels and gold for headings and key values.
- Keep button artwork proportional and edge-aligned within its established frame. Do not distort, crop or substitute approved artwork without a reason.
- Keep active navigation treatment consistent across all four existing tabs.
- Keep typography hierarchy and spacing consistent across screens.

## Scope lock
- No new screens, buttons, navigation destinations or product features.
- Do not remove existing screens or controls.
- Do not change scoring rules, scoring engine, frame handling, match recording, statistics calculations, backup/restore or persistence.
- Do not alter the original USTAAD app or its package identity.
- Keep the two fixed players, Shoaib and Naeem.

## Acceptance
- USTAAD and USTAAD 2.0 can be installed side by side.
- All existing navigation and features remain available.
- Unit tests, lint and debug build pass.
- Install and manually test USTAAD 2.0 on the target Samsung device before considering the visual edition complete.

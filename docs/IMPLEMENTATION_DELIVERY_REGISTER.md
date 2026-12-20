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

## Guardrails

- Keep repository public and default branch main.
- Do not rewrite or delete existing working scoring, archive, recovery, artwork or tests without a reviewed migration.
- Do not change unrelated settings or workflow configuration.
- Keep changes on the dedicated working branch.
- Do not merge to main or claim release readiness before acceptance gates pass.

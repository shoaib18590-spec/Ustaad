# USTAAD: Product Brief

## Purpose
Build a native Android application for live snooker scoring between two fixed players: Shoaib and Naeem.

## Core match behaviour
- Matches are open-ended. There is no best-of selector or predetermined frame count.
- The user manually ends a match.
- Record every scoring and match event in order.
- After a foul, record the offender and penalty, then explicitly let the user choose who takes the next shot.
- Support reliable undo and recovery of an unfinished match.

## Product boundaries
This document preserves product requirements only. It does not prescribe or reuse any previous implementation, screen design, visual asset, source code, or database structure.

## Platform
Native Android. The implementation and architecture will be designed afresh.
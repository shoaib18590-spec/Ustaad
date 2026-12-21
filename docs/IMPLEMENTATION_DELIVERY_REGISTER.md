# USTAAD fresh-build delivery register

Branch: work/ustaad-fresh-build-2026-12-21

| Feature | Status | Evidence / files | Verification |
|---|---|---|---|
| Product boundary and clean-sheet principles | Present | docs/PRODUCT_BRIEF.md, docs/DESIGN_PRINCIPLES.md | Inspected |
| Home and live scoreboard | Implemented in source | MainActivity.kt | Build pending |
| Pure scoring engine | Implemented | domain/MatchModels.kt | Unit tests added; run pending |
| Ball sequence and colour clearance | Implemented | SnookerEngine | Unit tests added; run pending |
| Foul, retake and next player | Implemented | SnookerEngine, MatchViewModel | Unit tests added; run pending |
| Event-based undo | Implemented | SnookerEngine | Unit tests added; run pending |
| Room persistence | Implemented in source | data/UstaadDatabase.kt, MatchRepository.kt | Build and restart test pending |
| History and match details | Implemented in source | MainActivity.kt | Build pending |
| Frame details | Implemented in source | MainActivity.kt | Build pending |
| Statistics | Implemented in source | MainActivity.kt | Data-backed; verification pending |
| CI verification workflow | Added | .github/workflows/android.yml | First run pending |
| Artwork integration | Blocked by asset availability | No approved images on fresh branch tree | Awaiting supplied assets |
| Device acceptance | Not verified | Requires emulator or physical device | Outstanding |
| Release APK/AAB | Not verified | CI workflow configured | Outstanding |

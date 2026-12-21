# USTAAD fresh-build delivery register

Branch: work/ustaad-fresh-build-2026-12-21
Latest verified commit: 97d7637e007a6250dd02ee35a85cdfb764c08152
Verification: GitHub Actions run 8 (50858722429), completed successfully on 2026-12-21.

| Feature | Status | Evidence / files | Verification |
|---|---|---|---|
| Product boundary and clean-sheet principles | Present | docs/PRODUCT_BRIEF.md, docs/DESIGN_PRINCIPLES.md | Inspected; two fixed players and open-ended matches specified |
| Home and live scoreboard | Implemented in source | MainActivity.kt | Debug and release Kotlin compilation passed |
| Pure scoring engine | Implemented | domain/MatchModels.kt | testDebugUnitTest passed |
| Ball sequence and colour clearance | Implemented | SnookerEngine | testDebugUnitTest passed |
| Foul, retake and next player | Implemented | SnookerEngine, MatchViewModel | testDebugUnitTest passed |
| Event-based undo | Implemented | SnookerEngine | testDebugUnitTest passed |
| Room persistence | Implemented in source | data/UstaadDatabase.kt, MatchRepository.kt | Compiled; restart/recovery behaviour still needs device acceptance |
| History and match details | Implemented in source | MainActivity.kt | Debug and release compilation passed |
| Frame details | Implemented in source | MainActivity.kt | Debug and release compilation passed |
| Statistics | Implemented in source | MainActivity.kt | Debug and release compilation passed |
| CI verification workflow | Passed | .github/workflows/android.yml | Unit tests and Android lint passed |
| Debug APK | Built | GitHub Actions artifact ustaad-release | Included in successful release artifact |
| Release APK | Built | GitHub Actions artifact ustaad-release | assembleRelease passed |
| Release AAB | Built | GitHub Actions artifact ustaad-release | bundleRelease passed |
| Artwork integration | Partial | app/src/main/res/drawable-nodpi | Ball and action artwork present; player avatar artwork and complete supplied-screen artwork not yet confirmed |
| Device acceptance | Not verified | Physical Android device required | Outstanding |
| Release acceptance | Not complete | Requires visual, functional and device checks | Outstanding |

## Latest CI evidence

- Run: 8
- Run ID: 50858722429
- Commit: 97d7637e007a6250dd02ee35a85cdfb764c08152
- Job: android — success
- Debug unit tests: passed
- Android lint: passed
- Debug build: passed
- Release APK build: passed
- Release AAB build: passed
- Artifact: ustaad-release (APK and AAB), 46,725,112 bytes
- Artifact expires: 2027-03-21

This is build verification, not a claim of full product acceptance. Device testing, avatar/artwork completion, and end-to-end match recovery checks remain open.

# PR46 occupied-position validation

PR46's hollow frame, cross and crossing ranks are sparse layouts. The configured
width and height describe an envelope; they are not the number of enemies.
Stage 7 contains 28 enemies, not 10 x 6 = 60. Stages 8 and 9 contain 28 and 33.

`KfcProgressionChecks` now uses `GameSettings.getEnemyCount()` for ordinary stages
and checks the actual boss type on stages 5/10. Its fixture uses the current
six-argument GameState API and a font-capability assertion, consistent with the
restoration already proposed in PR47. No PR47 branch or CI workflow is changed.

The campaign verification command compiles/runs this count check alongside the
movement and two-hit suites, in disposable class/save directories. Campaign stage
lifecycle tests start fresh item runs so one stage's inventory cannot affect the
next stage's Freeze assertion.

```powershell
powershell -ExecutionPolicy Bypass -File tests/campaign/verify-movement.ps1
```

This branch contains formation/balance work only. Independent wave entry remains
in PR48. Its count fixture must validate each planned wave, then compare the main
wave against the occupied-position total; it must not reuse the main total for
scout waves. The PR47 integration is checked separately before merging.

Validation on 2026-12-01 (Windows, OpenJDK 21.0.10, Java 17 compilation):
CampaignMovementTest passed 8,621,095 assertions; TwoHitEnemyTest passed 275;
KfcProgressionChecks passed 27, including all eight occupied-layout counts and
the stage 5/10 boss boundary. Logs were written to bin/campaign-check-7587079e.

# Campaign wave review — 2026-12-01

## Submission scope

This submission contains Haozhe's campaign-wave work and its regression fixes.
It is based on PR #46 at `253a5735709902c348b0e6ab21ef285d621f20f4`.
The main formation settings, sprites, logical screen size and window settings remain
those of that baseline. Independent scout waves, raised centered entries, solid
sprite pixels and the vertical-leg movement fix are included.

PR #47's workflow and KFC fixture files are **not changed or merged here**, per the
requested ownership boundary. No pull request has been merged by this work.

## Separate #46 / #47 combination check

Inputs:

- [PR #46](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/46):
  `253a5735709902c348b0e6ab21ef285d621f20f4`.
- [PR #47](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/47):
  `427efa9274647b8fd89e50f2764625053ce9994d`.

They were combined in an isolated local checkout. `KfcBossChecks` passed 62 checks.
`KfcProgressionChecks` failed on stage 7: its rectangular expectation is 10 x 6 = 60,
whereas PR46's hollow frame has 28 occupied positions. The cross on stage 8 also has
28 positions, and the crossing ranks on stage 9 have 33. Grid dimensions describe
the envelope, not the population of a sparse silhouette.

Changing the combined fixture's full-formation assertion to
`count == settings.getEnemyCount()` resolved the mismatch. On local verification
commit `50f823a9e3dfa389626ee81b3b70ecceac8b1d35`, the unchanged combined runtime
passed `KfcBossChecks` (62) and `KfcProgressionChecks` (27), using separate class,
working and save directories. That verification commit is local-only; the peer's
fixture patch is not part of this submission.

For the wave version, the KFC fixture owner must additionally check the active
wave rather than expecting the full main formation immediately after initialize:

- `CampaignWaves.plannedEnemyCount(1/2/3)` supplies each planned wave count.
- The third wave retains `GameSettings.getEnemyCount()` and the original elite budget.
- Wait for entry to finish before the visible enemy-hit/coin/VFX fixture.
- Early clears must advance to the next wave; only the main clear completes the stage.

A local wave-aware fixture adaptation also passed 70 boss and 107 progression
checks. It was kept separate and handed off as integration evidence, rather than
changing the teammate's tests here. These checks are not a claim that PR47's
unchanged fixtures already accept the new wave system.

## Column-clear acceleration and movement

Classic movement retains its original count-based acceleration: fewer enemies
reduce the movement interval. Patrol encounters retain their route timing; clearing
an outer column expands the available wall-to-wall travel distance, increasing
linear movement speed. There is no additional kill-based speed multiplier. Patrol displacement
remains capped at four logical pixels per active update, and a moving leg reaches
the current surviving edge's wall before turning.

Measured horizontal travel over 3,600 active updates after settling:

| Stage | Intact formation | Right column cleared |
| --- | ---: | ---: |
| 2 | 2080 px | 2480 px |
| 4 | 1360 px | 1760 px |
| 6 | 2720 px | 3520 px |
| 7 | 960 px | 1344 px |
| 8 | 1872 px | 2288 px |
| 9 | 4752 px | 5616 px |

An additional runtime bug was reproduced in stages 4 and 8: clearing the right
column during a vertical leg left `patrolFrame` stuck at 210. The wall catch-up
condition now applies only to horizontal motion. New checks require progress after
that clear and continuous movement over the following 1,440 updates.

## Wave scope and validation

Implemented: stage-specific scout pairs and entry directions, top/left/right
entries, rigid intact silhouettes, a raised horizontal-center landing, original
main-wave layouts and elites, pause/Freeze/death/countdown holds, restart, final-only
level rewards, HUD clipping for top entry, and a sprite fill fix for fractional zoom.
Stages 5 and 10 retain their boss encounters. Full stage/wave settings are in
[the campaign checks guide](../../tests/campaign/README.md).

The raised patrol was compared against the previous version across all 48
stage/wave/size combinations (eight ordinary stages, three waves, two sizes).
All previous lowest endpoints stayed identical. Upper travel expanded while
remaining below the HUD. No personal saves were used.

Run the submitted campaign and connected-system regression set with JDK17+:

```sh
python tests/display/verify-display.py --full --output campaign-results
```

The runner covers 22 suites with isolated packaged-game/save/settings directories.
Its wave regression includes count budgets, all eight scout pairs, entry geometry,
pause/Freeze/restart, real projectile collisions, final-only rewards, wall turns,
vertical-leg column clears, pacing and solid pixels at fractional zoom. The current
KFC-owned legacy fixtures are excluded and left to their owner as described above.
CI/build evidence and the tested head SHA are recorded in the submission PR.

![Independent campaign waves and top entry](screenshots/campaign-wave-entry.png)

The image is rendered through the actual GameScreen; it is not a native-window
playthrough. Remaining acceptance: compare the same final commit, ship and equipment
in a human playtest, record time/lives/item use and assess added scout income, then
coordinate the KFC fixture update with Seonghyeon before final integration. No new
wave feature is required to complete this submission's implemented scope.

## Final own-scope validation

`python tests/display/verify-display.py --full --output bin/own-campaign-final`
passed all **22** selected suites on Windows / OpenJDK 21.0.10, compiling with
`--release 17` and exercising the packaged game with isolated settings and saves.
This includes campaign movement (8,621,127 assertions), wave/entry/pacing checks
(935,491 assertions), two-hit checks (275), boss attacks, effects, navigation,
window-size behavior, startup and the connected Endless/shop/reward systems.

The machine-readable results are in [campaign-regression-results.json](campaign-regression-results.json).
The screenshot below renders the actual GameScreen, with no native window opened.
Human difficulty/equipment playtesting and the test owner's PR47 fixture update
remain separate review work.

![Independent campaign waves and top entry](screenshots/campaign-wave-entry.png)

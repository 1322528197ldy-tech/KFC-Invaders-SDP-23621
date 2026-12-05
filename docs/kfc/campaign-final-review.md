# Campaign wave review — 2026-12-01

## Submission scope

This submission contains Haozhe's campaign-wave work and its regression fixes.
It includes the PR #46 count fix at `17027061bd61923aa98c573d885311a95fb68717`.
The main formation settings, sprites, logical screen size and window settings remain
those of that baseline. Independent scout waves, raised centered entries, solid
sprite pixels and the vertical-leg movement fix are included.

The progression/count fixture is fixed in PR46 and extended for waves in PR48.
PR47's branch, boss fixture and CI workflow are not modified or merged here.
Neither PR46 nor PR48 has been merged into main by this work.

## Enemy-count regression and PR47 compatibility

The original PR46/PR47 combination failed at stage 7: its rectangular expectation
was 10 x 6 = 60, but the hollow frame contains 28 occupied positions. Stage 8's
cross contains 28 and stage 9's crossing ranks contain 33. Grid dimensions describe
the envelope, not the population of a sparse silhouette.

PR46 commit `17027061bd61923aa98c573d885311a95fb68717` formally fixes the
progression assertion to `GameSettings.getEnemyCount()`, updates the fixture for
the current GameState API, and checks stages 5/10 as boss encounters. Its focused
runner passes 8,621,095 campaign assertions, 275 two-hit and 27 progression checks.

That exact fix and PR47 head `427efa9274647b8fd89e50f2764625053ce9994d` were
combined only in a local verification checkout at
`f0d1af1352fc14dba9b75bb840da26b2bc706cfe`. Both `KfcBossChecks` (62) and
`KfcProgressionChecks` (27) passed using isolated class/working/save directories.
No commits were pushed to PR47.

PR48 also needs a wave-aware expectation: the first two scout encounters are
smaller than the main layout. Its submitted `KfcProgressionChecks` now runs the
actual GameScreen through all three waves in each ordinary stage, waits for entry,
checks `CampaignWaves.plannedEnemyCount(wave)` for active counts, and checks the
third wave against `GameSettings.getEnemyCount()`. Real projectile collisions clear
the scouts, which must advance waves without finishing the stage. Boss stages
remain separate. This fixture passes 107 checks and is included in both the
focused campaign runner and the 23-suite packaged regression run.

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

The runner covers 23 suites with isolated packaged-game/save/settings directories.
Its wave regression includes count budgets, all eight scout pairs, entry geometry,
pause/Freeze/restart, real projectile collisions, final-only rewards, wall turns,
vertical-leg column clears, pacing and solid pixels at fractional zoom. The wave-aware progression fixture is included; PR47
continues to own its separate boss-fixture and CI changes.
CI/build evidence and the tested head SHA are recorded in the submission PR.

![Independent campaign waves and top entry](screenshots/campaign-wave-entry.png)

The image is rendered through the actual GameScreen; it is not a native-window
playthrough. Remaining acceptance: compare the same final commit, ship and equipment
in a human playtest, record time/lives/item use and assess added scout income, then
coordinate final integration with Seonghyeon. No new
wave feature is required to complete this submission's implemented scope.

## Final own-scope validation

`python tests/display/verify-display.py --full --output bin/pr48-final-counts`
passed all **23** selected suites on Windows / OpenJDK 21.0.10, compiling with
`--release 17` and exercising the packaged game with isolated settings and saves.
This includes campaign movement (8,621,143 assertions), wave/entry/pacing checks
(935,491 assertions), two-hit checks (275), progression/count checks (107), boss attacks, effects, navigation,
window-size behavior, startup and the connected Endless/shop/reward systems.

The machine-readable results are in [campaign-regression-results.json](campaign-regression-results.json).
The screenshot below renders the actual GameScreen, with no native window opened.
Human difficulty/equipment playtesting remains separate review work.

![Independent campaign waves and top entry](screenshots/campaign-wave-entry.png)


## December 3 review follow up

The [review reply](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/48#issuecomment-7371559588)
confirms the intended label sequence: the opening countdown introduces wave 1,
and only the breaks before waves 2/3 show the upcoming wave label. No new banner
or gameplay change is needed for that clarification.

Donghee's [review on fedc1bd](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/48#pullrequestreview-6151117230)
reports manual stages 1–9, English/Korean/Chinese labels and Endless to wave 33.
Yoonsoo also reran the focused suites and reported the wave counts and transitions
passing. These are attributed teammate checks, separate from the automated probe.

On December 3, KAN-13 and subtasks KAN-14–17 moved to In Review, with the PR link,
exact gameplay commit and lifecycle/count evidence recorded on the task. The
feature is submitted for review; final balance and release sign-off remain pending.

The [automated balance comparison](campaign-balance-review.md) adds 48 isolated
trials and identifies stage 7 as the next pacing-review priority. It uses a
state-aware bot in a disposable instrumented build. Gameplay source/settings
remain at the reviewed fedc1bd version. [Presentation notes](campaign-presentation-notes.md)
provide the feature summary, demonstrations and evidence links for KAN-30.

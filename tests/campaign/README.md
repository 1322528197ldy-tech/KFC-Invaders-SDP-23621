# Campaign movement checks (stages 1-4 and 6-9)

These checks exercise ordinary campaign stages 1-4 and 6-9.

## KAN-20 campaign layout and balance candidate

| Stage | Enemies | Layout | Firing sequence | Configured interval (ms) |
| --- | --- | --- | --- | --- |
| 1 | 15 | Grid | Random exposed column | 2000 |
| 2 | 20 | Descending staircase | Random exposed column | 2500 |
| 3 | 20 | Two separated wings | Left wing, right wing | 1500 |
| 4 | 30 | Forward center with recessed wings | Center, wings | 1100 |
| 6 | 24 | Three stepped squads | Left to right | 750 |
| 7 | 28 | Hollow rectangular frame | Outer columns inward | 625 |
| 8 | 28 | Thick cross | Center columns outward | 500 |
| 9 | 33 | Crossing diagonal ranks | Sweep, alternate wings, center/wings with each route | 475 |

Each firing turn emits one straight bullet from an exposed enemy. Empty groups
are skipped immediately while surviving enemies retain their original group.
Stage 9 follows its existing diamond, serpentine and figure-eight route phases.
Ordered firing uses fixed intervals, so successive shots cannot randomly swing
between rapid fire and long gaps. Stages 1-2 retain their variable random-column
shots. Two-hit enemy counts for stages 6-9 are 2, 4, 8 and 8; their total health
budgets are 26, 32, 36 and 41. Stage 6's serpentine cycle takes 1080 updates
(18 seconds at 60 Hz) to provide a gentler introduction to late campaigns.
The December 5 calibration preserves stages 1-4 and strengthens only stages 6-9; see
[the exact delta and verification](../../docs/kfc/final-balance-dec05.md).

## Independent centered-entry waves (KAN-13)

The main formation settings and sprite assets come from PR #46 (`253a573`).
Logical screen size and window scaling are unchanged. Campaign encounters now opt
into a centered landing and smooth patrol start. The renderer fills each sprite
pixel as a solid 2x2 block instead of outlining a 1x1 box: the old stroke geometry
left visible grid gaps at 1.25x rendering. Top-entry enemies are clipped below the
HUD so they cannot paint across its text and separator.

Each ordinary stage has its own pair of short scout encounters, followed by its
original complete main silhouette. The first two waves differ in both geometry
and entry direction; each stage uses all three directions once:

| Stage | Wave 1 | Wave 2 | Main-wave entry | Extra scouts |
| --- | --- | --- | --- | --- |
| 1 | 3-ship V, top | 4-ship diamond, left | Right | 7 |
| 2 | 3-ship diagonal, right | 4-ship zigzag, top | Left | 7 |
| 3 | 4-ship horizontal rank, top | 5-ship arrow, right | Left | 9 |
| 4 | 4-ship echelon, left | 5-ship split wings, top | Right | 9 |
| 6 | 4-ship staircase, top | 5-ship arrow, left | Right | 9 |
| 7 | 5-ship wide V, right | 6-ship twin columns, top | Left | 11 |
| 8 | 5-ship trident, top | 6-ship stacked chevrons, left | Right | 11 |
| 9 | 5-ship broken rank, left | 6-ship double V, right | Top | 11 |

A whole formation starts entirely offscreen and translates rigidly over 1.2 active
seconds to a horizontally centered landing, up to 36 logical pixels above its
previous vertical center. Tall formations reserve enough room for the upper arc.
Entry never advances the patrol phase or enables enemy fire. Player bullets can
hit arriving enemies. Once settled, patrol movement ramps in smoothly and remains
between the HUD and the player area. Surviving edges still reach a side wall after
outer-column losses, without a jump. Main-wave layouts, machine types, elites,
firing intervals and route families/cycle lengths remain those configured in PR46.
The centered encounter uses a different start position and vertical travel extent.
The raised patrol expands into the space above while retaining each route's previous
lowest point and player clearance. Upper arcs stay below the HUD at y=80; large
formations reduce the lift rather than flattening their upward motion.

The next encounter requires a completely cleared field and a 0.75-second active
break. Surviving enemy bullets are cleared during that break; the small wave label
is shown only on the empty field. Pause, Freeze, opening countdown, player respawn
and game over hold entry and transition timers. Restart starts wave one again.
Only clearing wave three awards the level reward and enables the next stage.
Boss stages 5/10 keep their existing encounters.

The scout waves add ordinary one-hit enemies before the complete main formation.
Whole-level enemy counts are 22, 27, 29, 39, 33, 39, 39 and 44 for stages 1-4 and 6-9;
late-stage health totals are 35, 43, 47 and 52. Scout fire is gentler, with no elites.
Human playtesting should assess clear time and added item/coin income; geometry
checks alone do not establish balance approval.

Stage 8 scales only ordinary-enemy item probability by 2/3: with the stock
15% configuration this is 10%, or 3.9 expected ordinary supplies across 39 kills
instead of 5.85. Special-enemy supplies, coins, item weights/effects and all other
stages, including stage 4, retain their rules. Endless uses the unchanged level-1 item bridge.

From the repository root, with JDK 17 or later on PATH, run:

```powershell
powershell -ExecutionPolicy Bypass -File tests/campaign/verify-movement.ps1
```

The script compiles production code and the four selected suites, runs with an
offscreen renderer, and prints `PASS:` results. Build output, logs, and disposable
save files stay in a new `bin/campaign-check-*` directory. Player saves are not used.
The test renderer follows the existing Endless checks' `Unsafe` adapter and needs
no additional libraries or visible window.

The same focused set can also be run through the packaged runner on JDK17+:

```sh
python tests/display/verify-display.py --suite CampaignMovementTest --suite CampaignWavesTest --suite TwoHitEnemyTest --suite KfcProgressionChecks
```

`CampaignMovementTest` checks the retained PR46 main encounter:

- Campaign layouts, enemy counts and non-overlapping spawn positions.
- Three full 720-update loops for stages 2-4, plus stage 1's diagonal return trips.
- Three cycles for stages 6-9 (1080, 600, 540 and 1440 updates respectively),
  including all three stage 9 patterns and their 480-update transitions.
- Route waypoints/geometry, bounds, and formation spacing at 448x520 and 432x497.
- Removing edge enemies during patrol. Stages 2, 4 and 6-9 extend their horizontal
  turns to the walls using the outermost surviving enemies, without a position
  jump. Late campaigns are also tested for clearing either or both outer columns
  just before a turn, including each of stage 9’s three patterns.
- Shooting after edge removal and cleanup.
- Group/column firing order, single-shot cooldown, stage 9 phase changes, skipping
  several destroyed columns together, and firing after only one column remains.
- Sparse batch partitions preserve types, health, positions, full patrol envelopes
  and firing groups at 432x497; empty and duplicate batches are exercised.
- Total late-stage health increases while fixed shot intervals decrease.
- The actual `GameScreen` pause-key path and Freeze item: positions and route
  progress stop, then continue at the next phase after resume/expiry.
- Bullet collisions, stage-clear detection, next-stage initialization (including
  the stage 5 and stage 10 bosses), and restart resetting the formation and movement progress.

An optional output-directory argument to `CampaignMovementTest` renders the real
campaign screens into `campaign-formations.png` for PR layout review. These are
offscreen renders, and do not constitute an interactive human playtest.

`CampaignWavesTest` checks every wave at 432x497 and 448x520: fully offscreen
starts from three edges, rigid spacing on every entry frame, horizontally centered, raised end positions,
eight distinct scout pairs, original main-wave types/elite counts, no replacement while enemies
live, inter-wave delay, final-clear gating and no extra wave. It also uses the real
GameScreen update/collision path for countdown, pause, Freeze, restart, kill counts
and one-time level rewards. It also checks patrol bounds, smooth handoff and live-edge
wall turns, vertical-leg column clears, measured clear-column pacing, plus solid pixel coverage at 1x/1.25x/1.5x/2x zoom. An optional output-directory argument renders a wave
and entry review sheet without opening a native window.

`TwoHitEnemyTest` expects stage 3's ellipse patrol, checks stage 9's mixed
patrol, and preserves the two-hit enemy assertions.

This focused command runs four suites. `KfcProgressionChecks` validates every
scout wave against `CampaignWaves.plannedEnemyCount(wave)` and the main wave
against `GameSettings.getEnemyCount()`. It checks visible entry, transitions and
that early clears do not finish the stage; stages 5/10 verify their bosses.
The packaged full runner also includes this progression fixture (23 suites).
`KfcBossChecks` and CI changes remain in the separate PR47.
For count and integration evidence, see [the campaign final review](../../docs/kfc/campaign-final-review.md).


## Automated late stage comparison

[The balance review](../../docs/kfc/campaign-balance-review.md) records 48
instrumented automated-player trials comparing PR46 and PR48 on stages 6–9,
with fixed ship/equipment and separate item policies. The probe, its disposable
clock/random instrumentation, raw data and limits are documented there. It is
separate from the regression runner and does not establish human balance approval.
[Presentation notes](../../docs/kfc/campaign-presentation-notes.md) collect the
feature demonstration, review links and KAN-30 contribution evidence.

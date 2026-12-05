# December 5 campaign balance candidate

Based on PR52 gameplay commit `ccce10cf18640f1791899b30b69f032a0fe0a834`.
This is a balance candidate for review alongside PR52; human acceptance is pending.

## Reported problem and scope

The supplied teammate feedback reports stage 4 feeling slightly easier than stage
3 with ten collected items, stage 7 taking 58 seconds, stage 8 taking 40 seconds
with eight collected items, and stage 9 feeling appropriate with two lost lives.
These are attributed human observations, not measurements reproduced by this change.

Only stages 1-4 and 8 are tuned. Stage 5/6/7/9/10 configurations are unchanged.
Formation dimensions, occupied cells, routes, patrol cycles, entry sides/timing,
scout shapes, wave transitions, enemy bullet speed and player controls are retained.
No changes are made to the global item properties, coin economy, item effects,
Endless, exit, menus or rendering.

## Exact parameter changes

| Stage | Main firing interval before -> after (ms) | Main two-hit enemies | Ordinary item probability |
| --- | --- | --- | --- |
| 1 | 2000 -> 3200 | 0, unchanged | 15%, unchanged |
| 2 | 2500 -> 2800 | 0, unchanged | 15%, unchanged |
| 3 | 1500 -> 2200 | 0, unchanged | 15%, unchanged |
| 4 | 1100 -> 1750 | 0, unchanged | 15% -> 10% |
| 6 | 900, unchanged | 2, unchanged | 15%, unchanged |
| 7 | 750, unchanged | 4, unchanged | 15%, unchanged |
| 8 | 625 -> 550 | 6 -> 8 | 15% -> 10% |
| 9 | 500, unchanged | 8, unchanged | 15%, unchanged |

Stages 1/2 keep their existing +/-20% random firing variance. Later ordered
firing stays fixed. The existing scout formula is retained: the scout intervals
for stages 1-4 consequently become 3800/3400/2800/2350 ms (previously
2600/3100/2100/1700); all late-stage scouts stay at the 1600 ms floor.

Opening main encounters now fire progressively faster from stages 1 through 4.
Stage 6 fires about 1.94 times as frequently as stage 4, compared with about
1.22 times before, giving the late campaign a clearer increase in attack pressure.
Stage 8 main firing is 13.6% faster than before. Including scouts, stage 7/8/9
still contain 39/39/44 enemies, but their required damage totals are now
43/47/52 (previously 43/45/52). Stage 8's firing interval remains between stage
7's 750 ms and stage 9's 500 ms.

`baseSpeed` is deliberately unchanged: these campaign encounters use centered
patrols with fixed frame cycles, so editing that legacy value would not adjust
their actual patrol speed. No movement code is altered.

## Drop inspection

`GameScreen` notifies the item system only after an enemy is destroyed; the
surviving first hit on a two-hit enemy does not award another drop. `ItemDropSystem`
rolls the ordinary supply chance once per notified kill. It does not guarantee an
item from every kill or reset the drop roll at each wave. Rapid-fire and bullet-speed
upgrades can persist across stages; stacking reduces their selection weights,
but does not lower the overall chance to receive some item.

Stages 4 and 8 each have 39 ordinary enemies across their three waves. At 15%,
the theoretical ordinary supply count is 5.85; ten or more ordinary drops have
about a 5.79% probability. Special ships can add guaranteed supplies, so a single
ten-item report alone does not demonstrate a duplicate-drop bug. Nevertheless,
the high supply can soften the encounter, so these two stages now multiply the
configured ordinary probability by 2/3: the stock 15% becomes 10%, with an
ordinary-drop expectation of 3.9. This is an expectation, not a per-stage cap.

Special-enemy supplies remain at their configured probability (stock 100%).
Weights, stack decay, item durations/strength, coins and all other stage drop rules
are unchanged. A custom configured ordinary probability is scaled proportionally,
not replaced with a hardcoded 10%. On a continuous campaign run, receiving fewer
permanent upgrades can also affect the loadout carried into subsequent stages;
their enemy configurations are still unchanged. Endless initializes its native
item bridge at level 1 and therefore retains its original supply probability.

## Verification

On Windows, OpenJDK 21.0.10, compiled with `--release 17`:

- All 23 existing packaged suites pass. Movement: 8,621,224 checks; independent
  waves: 935,491; two-hit enemies: 275; progression: 107.
- Additional KfcBossChecks: 62 checks pass, including stage 5/10 bosses.
- The movement suite now checks increasing early firing pressure and uses the
  real native item bridge to test stages 4/8, transitions away from them, restart,
  both sides of the supply threshold, special supplies and the level-1 bridge.
- The two-hit fixture checks stage 8's new count explicitly, then verifies random
  placements match the configured count. Its old six-elite assertion was updated;
  no failed assertion is ignored.
- Git-content comparison confirms protected stage configurations and formation,
  wave, GameScreen, Endless, item-drop-engine and global properties are unchanged.
- Automated-player probes: 48 baseline plus 48 candidate trials, all clear.
  Stages 6/7/9 match result-for-result for all tested seeds and item policies.
  Trials use isolated saves and a fresh standard ship, with seeds 11/29/47 and
  separate manual-item-use policies. Rendering, time and randomness are instrumented
  only in disposable builds. Native windows and user saves are not used.

The initial packaged run passed the nine UI suites and movement before stopping
at the stale two-hit fixture. After correcting that expectation, the remaining
13 suites passed. Production sources did not change between these runs.

## Probe limits and remaining human acceptance

The existing automated player anticipates enemy motion and dodges bullets. All
96 trials lose zero lives, so this bot cannot certify human difficulty or the
desired ordering of stage-clear times. Its six-run mean times are reported below
without treating a longer time as a difficulty pass:

| Stage | Baseline mean seconds | Candidate mean seconds |
| --- | --- | --- |
| 1 | 54.331 | 56.572 |
| 2 | 44.916 | 46.230 |
| 3 | 54.636 | 56.094 |
| 4 | 84.811 | 65.725 |
| 6 | 83.897 | 83.897 |
| 7 | 124.677 | 124.677 |
| 8 | 104.508 | 91.483 |
| 9 | 100.070 | 100.070 |

In particular, the candidate bot still clears stage 8 faster than stage 7; the
parameter ordering is verified, but the requested human experience is not yet
confirmed. Reduced supplies and different firing timings change the bot's pickup,
aiming and random-number consumption, so raw time differences are not controlled
measures of difficulty. Do not claim that these probes reproduce the teammate's
58/40-second session or prove the new balance acceptable.

Before final acceptance, use one consistent ship/equipment and record carried
rapid-fire/bullet-speed stacks, damage/lives lost, items collected and clear time.
Check stages 3->4 and 7->8->9, ideally once with few upgrades and once on a normal
continuous run. Keep the existing stage-5 boss as a separate encounter rather
than claiming a linear numerical difficulty scale across a boss transition.

Local raw trial data, manifests, the disposable working-tree probe runner,
suite logs and the checked JAR are under `outputs/pr52-balance-dec05` in the
parent task workspace. Regressions can be reproduced from the repository root:

```powershell
python tests/display/verify-display.py --full --java-home "C:/Program Files/Eclipse Adoptium/jdk-21.0.10.7-hotspot" --output bin/final-balance-check
```

After committing the reviewed candidate, the existing `tests/campaign/balance_probe.py`
can compare its ref with baseline `ccce10c` using the same stages/seeds and JDK.

# December 5 late-campaign balance candidate

Based on PR52 gameplay commit `ccce10cf18640f1791899b30b69f032a0fe0a834`.
The final scope strengthens stages 6-9 while preserving stages 1-4. Human balance
acceptance remains pending. PR53 is the review vehicle for this follow-up.

## Scope and rationale

The supplied teammate feedback reports stage 7 taking 58 seconds and stage 8
only 40 seconds with eight collected items, while stage 9 felt appropriate and
cost two lives. It also reports too little separation between early and late
campaigns. These are attributed human observations, not reproduced measurements.

The clarified requirement is to increase late-stage challenge. Stages 1-4 keep
their complete original settings and item probabilities, including stage 4's 15%
ordinary chance. Stage 5/10 boss settings are unchanged. Changes to early-stage
fire and stage-4 drops are absent from the final diff against PR52.

## Exact changes against PR52

| Stage | Main interval before -> after (ms) | Firing-rate increase | Main two-hit enemies | Ordinary item probability |
| --- | --- | --- | --- | --- |
| 1-4 | 2000/2500/1500/1100, unchanged | None | 0, unchanged | 15%, unchanged |
| 6 | 900 -> 750 | 20% | 2, unchanged | 15%, unchanged |
| 7 | 750 -> 625 | 20% | 4, unchanged | 15%, unchanged |
| 8 | 625 -> 500 | 25% | 6 -> 8 | 15% -> 10% |
| 9 | 500 -> 475 | 5.3% | 8, unchanged | 15%, unchanged |

Stage 6 fires about 1.47 times as frequently as stage 4 (previously 1.22), with
no opening-stage nerf. Stage 8 gets the largest fire increase, plus two additional
two-hit enemies and fewer ordinary supplies. Stage 9 receives only a small fire
increase because the supplied human report already judged its difficulty normal.

Late-stage main health totals are 26/32/36/41; with scouts they are 35/43/47/52.
Firing intervals decrease and health totals increase from stage 6 through stage 9.
Stage 8 therefore remains below stage 9 on those configured measures, even though
both have eight two-hit enemies: stage 9 has more enemies overall.

Formation dimensions, occupied slots, machine types, patrol routes/cycles, entry
sides/timing, scout shapes, wave transitions, enemy bullet speed and player controls
are retained. The original early scout intervals are unchanged; all late scouts
still use the existing 1600 ms floor. `baseSpeed` is untouched because centered
campaign routes use fixed frame cycles. No movement code is changed.

## Item inspection and scope

The kill callback only rolls an item after an enemy is destroyed; a surviving
first hit on a two-hit enemy awards no second supply. Drops are random, not
one per enemy. Permanent rapid-fire and bullet-speed stacks can carry into later
stages; their selection weights decay but the overall ordinary chance stays 15%.

Stage 8 has 39 ordinary enemies across its three waves. Scaling only its
configured ordinary probability by 2/3 changes the stock 15% to 10%, reducing the
expected ordinary supplies from 5.85 to 3.9. This is not a fixed cap. A custom
configured chance is scaled proportionally. Special-enemy supplies remain at
the configured chance (stock 100%); coins, weights, stack decay and effect strength
are unchanged. Receiving fewer permanent stacks may affect later carried loadouts.
Stage 4 and every other stage keep their PR52 drop probabilities. Endless starts
its native item bridge at level 1, preserving its original supply rules.

## Verification on the corrected candidate

Windows / OpenJDK 21.0.10 compiling with `--release 17`:

- All 23 packaged suites pass in one complete run: movement 8,621,228 checks,
  waves 935,491, two-hit enemies 275, progression 107, plus Endless, item, quit,
  input, navigation and display-size regressions.
- Separate KfcBossChecks: 62 checks pass, including bosses at stages 5/10.
- Added checks retain original opening fire settings, verify stronger fire in
  each late stage, and exercise real ordinary/special drop behavior across stage
  changes and restart. Stage 4 is explicitly verified at its original 15% chance.
- Original stage 1-5/10 configurations and formation/wave/Endless/shared resource
  files are compared with PR52 and remain unchanged.
- Reused 48 PR52 baseline trials and ran 48 corrected-candidate trials. All clear;
  stages 1-4 match result-for-result under the same seeds and item policies.
  Probes use a fresh standard ship, isolated saves, seeds 11/29/47, and separate
  manual-item-use policies. Instrumentation is confined to disposable builds.

## Automated-player limits and human review

The bot anticipates movement and dodges bullets; all sampled runs lose zero lives.
These times demonstrate playability and preservation, not human difficulty acceptance:

| Stage | PR52 mean seconds | Corrected candidate mean seconds |
| --- | --- | --- |
| 1 | 54.331 | 54.331 |
| 2 | 44.916 | 44.916 |
| 3 | 54.636 | 54.636 |
| 4 | 84.811 | 84.811 |
| 6 | 83.897 | 88.533 |
| 7 | 124.677 | 101.570 |
| 8 | 104.508 | 95.433 |
| 9 | 100.070 | 89.919 |

The bot still does not establish the intended human stage 7 < 8 < 9 difficulty
order. Firing and pickup changes affect its route, aiming and random-number
consumption; a shorter clear time does not by itself mean a stage was weakened.
Do not substitute these results for the teammate's original 58/40-second session.
Native-window and human play were not performed for this correction.

Please replay stages 6-9 using a consistent ship/equipment and record carried
rapid-fire/bullet-speed stacks, damage/lives lost, pickups and clear time. Pay
particular attention to 7->8->9 and a normal continuous campaign run. Keep final
integration and release acceptance with the PR52 owner.

## Files and reproduction

Production: `src/engine/Core.java`, `src/item/ItemSystem.java`.
Regression fixtures: `tests/CampaignMovementTest.java`, `tests/TwoHitEnemyTest.java`.
Documentation: `tests/campaign/README.md`, this review note.

```powershell
python tests/display/verify-display.py --full --java-home "C:/Program Files/Eclipse Adoptium/jdk-21.0.10.7-hotspot" --output bin/late-balance-check
```

The parent task workspace's `outputs/pr53-late-balance-correction` contains the
local raw trials, scope manifest, suite logs and checked JAR. For comparisons
after committing, run the existing `tests/campaign/balance_probe.py` against
`ccce10c` and the reviewed candidate with the same stages/seeds and JDK.

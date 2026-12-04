# Campaign late stage automated comparison

On December 3, 48 automated-player trials cleared stages 6–9 across the PR46
formation build and PR48 wave build. The wave version took longer to clear in
this sample, with stage 7 taking the longest. Stage 7 pacing and the transition
from stage 7 to 8 should receive the next human balance check. These results
support progression and pacing review; they do not establish human difficulty.

## Compared builds and setup

- PR46 gameplay commit: `17027061bd61923aa98c573d885311a95fb68717`.
- PR48 gameplay commit: `fedc1bdf58d3a06cc5762a64c54538ab19930079`.
- Standard ship, no equipment, three starting lives, fresh stage/save/settings
  state for each trial, 432×497 logical pixels, 60 updates per simulated second.
- Stages 6, 7, 8 and 9; seeds 11, 29 and 47; two item policies per stage/seed/build.
  Both policies pursue nearby falling items. The control stores manual items
  without activating them; the active policy uses available manual items.
  Passive pickups apply normally in both policies. No items are granted.
- Each trial stops on a clear, game over or 240 simulated seconds. Reported time
  includes the opening countdown, entries and wave breaks.

The probe runs the actual GameScreen update, firing, collisions, wave transitions,
drops, items and rewards in an isolated build. Only that disposable build replaces
time and random sources, seeds elite placement, stabilizes actor/projectile set
iteration and skips rendering. No shipped source or balance setting is patched.
The player holds fire, follows visible targets and uses a 35-update bullet forecast
to choose left, right or stationary input at the normal ship speed. No targets are
teleported and no kills are injected. This bot has more state awareness than a
human. Its zero-hit results are unsuitable for estimating human survival rates.

## Observed clearing times

Median simulated seconds over three seeds for each cell. All 48 trials cleared
within the cap, with no lost lives or collected extra lives.

| Stage | PR46 store items | PR46 use items | PR48 store items | PR48 use items |
| --- | ---: | ---: | ---: | ---: |
| 6 | 51.8 | 51.8 | 81.6 | 82.4 |
| 7 | 77.4 | 73.4 | 147.8 | 107.0 |
| 8 | 55.9 | 53.8 | 107.1 | 107.1 |
| 9 | 72.7 | 85.8 | 94.1 | 95.8 |

The comparison includes the complete delivered encounter: PR48 adds entries and
scouts and opts into centered patrols. It does not isolate the causal effect of
scout count alone. Activating manual items did not consistently shorten clears;
the raw per-seed results should be retained rather than treating every bonus as
a fixed time reduction. Three seeds per cell are a small balance-review sample.

## Enemy and health budgets

Health is the sum of required one-point hits before special enemies or meteors.
The PR46 main formation and elite counts remain intact in the wave version.

| Stage | PR46 enemies | PR46 health | PR48 enemies | PR48 health | Added scouts |
| --- | ---: | ---: | ---: | ---: | ---: |
| 6 | 24 | 26 | 33 | 35 | 9 |
| 7 | 28 | 32 | 39 | 43 | 11 |
| 8 | 28 | 34 | 39 | 45 | 11 |
| 9 | 33 | 41 | 44 | 52 | 11 |

The configured regular coin-drop chance is 10%, at one coin per successful roll.
Clearing the added scouts therefore generates an expected 0.9 extra regular-drop
coins in stage 6 and 1.1 in stages 7–9, before pickup losses. That calculation
excludes special ships, extra time in a stage, passive bonuses and shop spending.
Observed collected coins, item activations and projectile counts are recorded in
the trial CSV. Collected coins are not the same as generated drops or banked money.

## Evidence and reproduction

[Raw trial records](campaign-balance-trials.csv) include each build, seed, stage,
item policy, outcome, time, life changes, item activations, collected coins,
shots and peak hostile projectile count. The [run manifest](campaign-balance-manifest.json)
records source and harness hashes. One stage 9/seed 11/control trial on each build
was repeated in a fresh process and produced an identical complete result.

Run from the repository root on Windows with JDK17+ and Python3:

```powershell
python tests/campaign/balance_probe.py --java-home "C:/Program Files/Eclipse Adoptium/jdk-21.0.10.7-hotspot" --output bin/campaign-balance --ref 17027061bd61923aa98c573d885311a95fb68717 --ref fedc1bdf58d3a06cc5762a64c54538ab19930079
```

The output contains raw JSON, CSV and per-trial logs. The generated source and
classes stay under that output directory; each trial has its own working/save
root and a fresh JVM. The two build SHAs must be present in the local Git history.

## Human acceptance still needed

Use the same final gameplay commit and standard ship with no equipment for all
four stages, then repeat with a fixed agreed item policy. Record time, lost lives,
items used, pickups and subjective pressure. Give stage 7 and the 7→8 transition
priority. Carry-over equipment and the shop economy require a separate full-run
check; these isolated-stage trials start with empty inventory and zero coins.

Donghee's [PR48 review](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/48#pullrequestreview-6151117230)
reports manual stages 1–9, three-language UI checks and Endless through wave 33.
That supports the listed functionality and compatibility, while quantitative
human difficulty and bonus-economy acceptance remain with the team. No gameplay
parameter change is proposed solely from this automated sample.

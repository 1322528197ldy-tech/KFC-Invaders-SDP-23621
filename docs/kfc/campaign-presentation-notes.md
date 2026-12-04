# Haozhe campaign contribution and demonstration notes

Haozhe's contribution covers campaign movement, formation variety, firing order,
and independent wave entry. PR46 supplies the main formations and count fix;
PR48 adds the wave lifecycle. Both are in review. The team should use the recorded
gameplay commits for comparison and confirm the final integrated build in KAN-28.

## Features and pull requests

| Work | Delivered behavior | Review evidence |
| --- | --- | --- |
| KAN-20, [PR46](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/46) | Distinct formations and firing orders across stages 1–4 and 6–9; late stages use stepped squads, a hollow frame, a thick cross and crossing ranks. Sparse formations count occupied positions, not rectangular capacity. | Gameplay commit `1702706`; movement 8,621,095 assertions, two-hit 275 and progression 27 passed. |
| KAN-13, [PR48](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/48) | Two different scouts followed by the complete main formation; top/left/right entries keep silhouettes intact. Pause, Freeze and restart preserve the wave lifecycle; only the last wave completes the stage. | Gameplay commit `fedc1bd`; 23 packaged suites passed, including 935,491 wave and 107 progression checks. |
| Movement and rendering fixes in PR48 | Clearing an outer column on a vertical route no longer stalls stages 4/8. Raised, centered entry preserves the previous lowest patrol endpoint. Solid sprite pixels fix gaps at fractional zoom; top entry stays behind the HUD. | Route, bounds, live-edge turning, zoom and real GameScreen checks included in the same regression set. |

Stage 5 and stage 10 keep their boss encounters. The opening countdown introduces
wave 1; the wave label announces waves 2/3 during the empty-field break. This was
confirmed in the [review reply](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/48#issuecomment-7371559588).

## Test and integration evidence

- [PR46 CI](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/actions/runs/46618843567)
  and [PR48 CI](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/actions/runs/46619152080)
  passed build and startup smoke for the gameplay commits above.
- [PR50](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/50)
  is Seonghyeon's separate PR46/47 integration candidate. Its description records
  62 boss, 27 progression, 8,621,095 movement and 275 two-hit checks. It does not
  contain the PR48 wave feature; its sign-off does not approve waves automatically.
- Donghee's [manual review](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/48#pullrequestreview-6151117230)
  reports campaign stages 1–9, English/Korean/Chinese wave labels, and Endless
  through wave 33. Yoonsoo also [reran the focused wave regressions](https://github.com/1322528197ldy-tech/KFC-Invaders-SDP-23621/pull/48#issuecomment-7362920385).
- [Automated comparison](campaign-balance-review.md): 48 isolated trials across
  stages 6–9 and the two builds, using a standard ship, no equipment, three
  seeds and two item policies. Every trial cleared; stage 7 took longest in the
  wave version. The bullet-aware bot's zero-hit result is not human balance approval.
- [KAN-13](https://1322528197ldy.atlassian.net/browse/KAN-13) and its implementation,
  configuration and test subtasks KAN-14–17 moved to In Review on December 3.
  Human difficulty/economy acceptance and final release integration are pending.

## Suggested short demonstration

1. Show the [formation montage](screenshots/campaign-formations.png): identify
   stage 7's hollow frame, stage 8's cross and stage 9's crossing ranks.
2. Show the [actual GameScreen wave montage](screenshots/campaign-wave-entry.png)
   and explain the two scouts followed by the retained full main silhouette.
   These images are offscreen game renders, not a recording of a native playthrough.
3. On the final agreed executable, demonstrate one top entry and a complete scout
   clear, pause during a wave break, then resume. The next wave should enter intact
   and the scout clear should not award the stage-clear reward.
4. Explain the occupied-count regression and the final-wave-only completion check.
   Finish with the measured stage 7 pacing concern and the remaining human review.

## Short speaking script

My work focuses on making the campaign stages recognizable through their enemy
formations and movement. PR46 gives the ordinary stages different silhouettes and
ordered firing patterns. It also fixes a regression test that treated a hollow
formation as a full rectangle: the test now counts actual occupied positions.

PR48 builds on those formations with three independent encounters. The first two
use different scout shapes and entry directions, and the final encounter preserves
the complete main formation. Enemies enter together so the silhouette stays clear.
Pause, Freeze and restart are covered, and the stage completes only after the last
wave. We also checked compatibility with the existing boss and Endless systems.
The regression suites and teammate playtests support the feature's behavior.
Our automated comparison highlights stage 7 for further pacing review; final human
difficulty and economy acceptance will be recorded on the integrated release build.

## Material for KAN-30

Jeremie can use this feature summary, the two existing game montages, the PR/CI
links and the automated-comparison table in the final presentation. Keep PR50's
PR46/47 integration evidence separate from PR48's wave evidence. Record the final
release commit once the KAN-28 owner selects it.

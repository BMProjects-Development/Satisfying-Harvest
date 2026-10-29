# Tall crop particle placement validation

Date: 29 October 2026.

Wind, growth, bone-meal and harvest emissions now use the top block of the whole
plant. Harvest updates snapshot the original root and height before either half
changes; queued bursts and split removal/replant tracking retain that height.
Soil dust/chips remain at the supporting surface. Existing single-block vertical
offsets and shared particle budgets are preserved.

Four additional regression tests cover origins from either pitcher half and from
three-block columns, original root/height through either update order, bounded
remembered heights, and delayed replant/expiry. The common suite now has 40 tests.

A local game probe checks the actual bounding-box Y of particles added to the
engine. On a two-block pitcher crop, all observed wind/growth/bone-meal/harvest
particles must start inside its original upper block, including after that block
is removed. Single-block crop emissions remain within their own block, and
planting emissions stay at soil level. Full two-block removal must produce one
harvest burst at the original canopy.

| Loader | Renderer | Result |
| --- | --- | --- |
| Fabric | Sodium 0.6.13 + Iris 1.8.8, shaders disabled | Pass |
| NeoForge | Standard renderer | Pass |

Each run checked 49 actual pitcher particles inside the original upper block:
24 cut fragments, 14 destruction fragments, six bone-meal particles, three growth
fragments and two wind particles from different input halves. Both also checked
29 ground-level planting particles and the original single-block crop height.
Sampled screenshots show elevated fragments after complete pitcher removal and
green particles in its upper foliage. Vanilla bone-meal particles remain vanilla.
The first probe counted only root-position wind calls; its accounting was corrected
to include upper-half calls before both final passing runs.

---
# Crop compatibility and mature-flash regression validation

Date: 29 October 2026. Minecraft 1.21.1, JDK 21.

The current pass covers immediate young-model rendering after harvesting,
automatic crop discovery, shared roots and fruit/stem feedback. Older validation
records are retained below as history; their explicit-only crop and static-pitcher
limitations describe earlier implementations.

## Automated checks

The common suite contains 36 tests, including synthetic modded blocks with their
own age/harvest threshold, enum growth stages and boolean fruit flags. It checks
partial-stage resets and duplicate suppression, tag changes without stale cached
decisions, explicit adapter precedence, root queries across section boundaries,
contiguous different-block parts, excluded fruit/wall pods, sixteen-block query
bounds, and live model selection throughout a delayed harvest/rebuild interval.
Earlier configuration, packet tracking, animation and budget tests remain enabled.

Synthetic modded block fixtures run in the vanilla test harness, not a specific
crop mod. They do not establish compatibility with every real mod's renderer.

## In-game regression scenario

Fresh flat worlds and ignored test instrumentation exercise real uploaded model
batches and every call that resolves a live model. The scene contains mature wheat,
both pitcher halves, three sugar-cane blocks, melon/pumpkin fruits and attached
stems. It checks one burst per two-block reset/growth, immediate young rendering,
fruit attachment/detachment, surviving stem motion, actual harvesting input and
Minimal particles. Drawn model states must equal the current world state on every
instrumented draw; stale mature geometry fails the scenario.

Completed passing runs:

| Loader | Optional mods | Result |
| --- | --- | --- |
| Fabric | Harvest with Ease 9.4.0 and its libraries | Pass, including real right-click harvest |
| Fabric | Actually Harvest 1.1.7.6, Sodium 0.6.13, Iris 1.8.8, shaders disabled | Pass, including real right-click harvest |
| NeoForge | None | Pass; use alone produces no harvest response |
| NeoForge | Sodium 0.6.13, Iris 1.8.12, shaders disabled | Pass; use alone produces no harvest response |

Each run checked approximately 14,900 live model resolutions. All four passed
pitcher growth/reset coalescing, young-state selection, attached-stem rendering,
stem motion after fruit removal, fruit appearance feedback and Minimal particles.

Screenshots are inspected for coherent tall geometry, visible stems and static
fruit; these sampled frames complement the per-draw state assertions. The first
Fabric run stopped at a test click outside interaction reach; the fixture was
corrected to move into reach before the click and rerun.

Custom shader packs, arbitrary crop-mod models, disconnected structures and large
farm frame-time distributions remain unverified. No measured 99% coverage or new
performance claim is made. Test helpers, optional mods and worlds are excluded
from the clean release build.

---

# Right-click harvest and particle validation

Date: 29 October 2026. Minecraft 1.21.1, JDK 21.

## Scope of this pass

The subsequent planting-dust refinement replaces the oversized opaque vanilla
dust response with small translucent puffs around an open centre, lower upward
motion and a short fading tail. Normal now requests five dust puffs and four soil
chips. It reuses the resource-reloaded vanilla dust SpriteSet; vanilla dust from
other actions keeps its normal render mode. The full scenario was rerun on Fabric
and NeoForge with Sodium/Iris (shaders disabled), followed by a short visual pass
on the four planting crops at the same approximately 3.5-block camera distance.

The right-click tracker, cut envelope, planting dust, crop-fragment changes and
particle caps are checked separately from the earlier animation overhaul below.
Temporary local instrumentation and fresh flat test worlds live in ignored local
folders and are excluded from release JARs.

The shared unit suite now contains 25 tests. New cases cover failed/immature use,
confirmed resets without a local input hint, duplicate packets, split air/replant
updates, nearby area updates, left-click/manual planting separation, expiry,
world reset, thousands of resets, new config persistence/bounds and continuous
cut/recovery curves with anchored roots.

## Runtime checks

Completed local client scenarios:

| Loader | Optional mods | Result |
| --- | --- | --- |
| Fabric | None | Pass: four planting crops, no effect for use alone, confirmed reset, failed bone meal, actual particle cap and Minimal |
| Fabric | Harvest with Ease 9.4.0 + its required libraries | Pass: real right-click input, one cut burst, no false immature use, split packets, 100 resets and world cleanup |
| Fabric | Actually Harvest 1.1.7.6 + embedded WhiteNoise 2.2.0 | Pass: same complete scenario with real harvesting input |
| Fabric | RightClickHarvest 4.6.1 + Sodium 0.6.13 + Iris 1.8.8, shaders disabled | Pass: real right-click input, planting, split packets, mass resets, bone meal, caps and world cleanup |
| NeoForge | Sodium 0.6.13 + Iris 1.8.12, shaders disabled; no harvesting mod | Pass: planting, reset/split paths, no effect for use alone, bone meal, Minimal/Decreased, wind, caps and world cleanup |

Both full scenarios also exercise three upward natural-growth fragments and the
unchanged six-particle green bone-meal response, timed confirmed block updates,
removal timeout, 100 simultaneous planting updates with a seven-live-particle cap,
and 100 mature-to-young updates with staggered bursts under the shared budget.
A Nether teleport verifies that live particles, queued work and envelopes clear.

The final wrapper check is `gradlew.bat clean build releaseBundle --offline`.
The release JARs are checked for test classes, test mixins and bundled optional mods.

The test uses actual mod callbacks for the single right click, but synthetic
server-side crop updates for large batches and split-packet cases. It does not
claim to test every harvesting-mod tool tier or configuration.

## Visual inspection and visibility fixes

Screenshots were inspected at 854 x 480 with a first-person camera approximately
3.5 blocks from the crop, without zoom. Planting snapshots include wheat, carrot,
potato and beetroot; cut snapshots show the mature model before young recovery,
plus directed plant fragments. The final dust size and soil tint were inspected
with Sodium/Iris on both loaders, with shaders disabled.

The original debris was scaled to 0.32 for planting and 0.22 for wind on top of
TerrainParticle's already-halved quad size. Planting had no separate dust cloud.
Harvest fragments disappeared after 6–9 ticks, and natural growth reused tiny green
sparkles rather than plant texture. Random quarter-sprite terrain sampling can
also land in transparent portions of crop sprites. The revisions use visible,
varied fragment sizes, a leafy-base texture region, a longer destruction tail,
and upward crop debris for ordinary growth. Planting now uses vanilla animated
dust tinted to the actual soil and separate soil-textured chips. Particle origins
use the supporting block's collision surface, including lowered farmland.

An initial attempt to use translucent terrain chips for dust still blended into
the soil in real frames. It was replaced with the vanilla dust sprite, then its
size and tint were initially adjusted with eight dust particles and four chips
at Normal intensity. That opaque cloud was later replaced by the smaller,
translucent five-puff response described above after player feedback. Fragment
alpha blending was checked in Minecraft's terrain
particle render type: lack of blending was not the cause. Bone meal keeps its
existing sprite/count/size and stronger animation; ordinary-growth emission waits
up to four ticks so a late bone-meal hint can replace it without a duplicate burst.

## Development environment details

Optional mods were downloaded from Modrinth and originals retained separately.
For local Loom 1.7.4 remapping, separate dev copies have only the manifest's Loom
version adjusted; nested library JARs were exposed on the dev classpath. Game
classes were not patched. These are development launch tests, not a production
launcher installation test. The same existing workaround is used for the local
Sodium test JAR. No third-party JARs or instrumentation are bundled.

## Remaining limits

- Dedicated-server connections, remote-player split removal/replant sequences,
  disconnect/reconnect and network latency extremes were not exercised in this pass.
  The mod remains client-only and introduces no server code or required packets.
- Third-party harvesting mods on NeoForge, every supported crop, nether soil,
  arbitrary crop adapters/resource packs and active shader packs need separate tests.
- Random-tick natural growth was exercised through confirmed age updates instead
  of waiting for random ticks. Large batches simulate state changes, not every mod's
  area-harvest algorithm.
- No controlled on/off p95/p99 frame-time benchmark was performed. Particle and
  queue bounds are verified; that is not a claim of zero rendering overhead.
- Geometry capacity and static/two-block crop limitations still apply. A slow
  chunk rebuild can shorten the visible mature-cut stage. Large batches may show
  animation with fewer or no extra particles when the shared budget is exhausted.
- Unknown crop textures can have transparent pixels in the selected leafy-base
  region; custom packs/adapters need visual verification.

See [harvesting compatibility](harvesting-compatibility.md) for inference and
split-packet detection limits, and [CONTRIBUTING](../CONTRIBUTING.md) for commands.

---

# Earlier animation overhaul baseline

Date: 29 October 2026. Minecraft 1.21.1, JDK 21.

## Builds and automated tests

Both loader builds and the shared unit suite are run with the repository wrapper.
The suite contains 17 tests: crop maturity and safe recognition, configuration
round trips and invalid/range values, planting/growth curves, continuous wind and
root anchoring, bounded collection for 100/500/1152/10000 candidates, envelope
capacity/expiry, echo suppression and tick/second/concurrent particle budgets.

Final command: `gradlew.bat clean build releaseBundle --offline` — successful.
All 17 tests passed. Both playable JARs were inspected: smoke classes and mixins,
test libraries, ASM and third-party renderer code are absent. Their own optional
Sodium integration mixins are included. See CONTRIBUTING.md for build commands
and the remaining manual acceptance checklist.

## Automated in-world scenarios

Temporary local instrumentation creates a separate flat world on each loader.
It is excluded from release artifacts. Each scenario checks:

- Server-confirmed planting, growth and mature harvest through real integrated
  server updates; no harvesting effect for the rejected planting test.
- Bone-meal hints without an age change produce no extra response.
- Actual bone-meal growth produces the stronger response; repeated events share
  the budget. Normal growth produces the smaller response.
- A rejected client planting prediction produces no planting effect.
- A compiled and uploaded section owns dynamic crop geometry.
- Fields containing 100, 500 and 1152 mature wheat plants remain bounded.
- Performance-mode changes rebuild ownership with the lower cap; disabling all
  effects returns the tested section's models to normal terrain rendering.
- Mass harvest and simultaneous fertilization of 32 crops respect the particle
  budget and animation-envelope cap.
- A real server-command teleport to the Nether clears old-world geometry and
  short animations.

Successful configurations:

| Loader | Renderer configuration |
| --- | --- |
| Fabric | Fabric API / Indigo |
| NeoForge | Default renderer |
| Fabric | Sodium 0.6.13 + Iris 1.8.8, shaders disabled |
| NeoForge | Sodium 0.6.13 + Iris 1.8.12, shaders disabled |

Sodium's Fabric JAR declares a newer Loom tool version than this project's Loom.
For the local development launch only, its manifest's Loom version was adjusted
in a separate test copy to allow remapping; game classes were unchanged. This is
a development-environment check, not a test of a production launcher installation.
Original third-party JARs were preserved and are not bundled with the mod.

## Inspected frames and performance limits

Rendered screenshots were inspected for planting, growth, bone meal and mature
wheat fields. Geometry is visible with Iris after moving drawing into the standard
dynamic block phase. A sampled planting height factor was 0.827, normal growth
1.094 and bone-meal growth 1.166. Wind frames show displaced tops and a stable
plant base; particle counts are not used as evidence that geometry moved.

The field scenario transferred 100 / 368 / 384 crop models for 100 / 500 / 1152
plants under the tested camera position and per-section limits. Remaining plants
stay in their normal terrain mesh. Short FPS snapshots were around 118–120 with
a 120 FPS cap on a Ryzen 5 7500F / RTX 5060 at 854 x 480 and four-chunk distance.
These are smoke-test observations, not a representative frame-time benchmark or
proof of zero overhead. No controlled on/off p95/p99 benchmark was performed.

Two issues caught during validation were fixed: conflicting interception of
Indigo's renderBatched call, and applying the camera transform twice with Iris.
Sodium metadata publication was also corrected to run on every setInfo return.
Earlier passing event counters did not establish correct geometry visibility;
visual claims above refer to frames from the corrected rendering path.

## Not verified / known limits

- Arbitrary active shader packs, resource packs and third-party crop adapters.
- Dedicated-server connections without the mod and disconnect/reconnect cycles.
- Exhaustive visual comparison for every supported crop and boundary/teleport
  trajectory; the scene primarily uses wheat.
- Natural growth through randomly timed ticks: its confirmed age-change path was
  exercised directly instead of waiting for random ticks.
- GPU/CPU frame-time distributions under long-running automated farms, high render
  distances or rapid movement across many ownership windows.
- Cocoa keeps event scaling but no wind bending. Two-block pitcher geometry stays
  static, with particle feedback. Other renderer architectures need an adapter.

This record supersedes the earlier particle-only validation dated 21 October 2026.

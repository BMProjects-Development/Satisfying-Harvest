# Animation overhaul validation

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


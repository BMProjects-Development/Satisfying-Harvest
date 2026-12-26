# Testing Satisfying Harvest

See [build instructions](../README.md#build-from-source) and [the release process](releasing.md).

## 1.1 compatibility checks

The client probe is a separate test mod. It loads a disposable field on the
integrated server, changes wheat on the server thread, signals bone meal,
observes particle bursts and animation scale, counts published crops and draw
calls, captures a frame and checks settings persistence. The F8 test dispatches
the default key mapping. The menu test calls Mod Menu's own config factory and
checks the exact parent after closing. These checks do not exercise physical
keyboard events or every UI button.

| Minecraft | Loader | Installed builds | Observed scope |
| --- | --- | --- | --- |
| 1.21.1 | Fabric, NeoForge | Sodium 0.6.13 | Field, draw calls, wheat effects and settings |
| 1.21.1 | Fabric, NeoForge | Iris 1.8.8 Fabric, 1.8.12 NeoForge with Sodium 0.6.13 | Field with shaders disabled and with Complementary Reimagined r5.6.1 active. Iris reported an unresolved `BIOME_PALE_GARDEN` shader variable. |
| 26.1.2, 26.2, 26.3, 26.4 | Fabric, NeoForge | Sodium 0.9.4 | Dynamic field, settings and wheat effects on all eight builds. On 26.4 Sodium warns about NeoForge's terrain shader override. |
| All 17 releases | Fabric | [Mod Menu versions by target](../gradle/targets.json) | F8, Mod Menu factory, parent return and persistence |
| 1.21.1 | Fabric, NeoForge | RightClickHarvest 4.7.2, Harvest with Ease 9.4.0, Actually Harvest 1.1.7.6 | Separate installs. Standard client use on ripe wheat, age 7 to 0 and one reset burst |
| 1.21.1 | Fabric, NeoForge | Replanting Crops 6.0 with Collective 9.8 | Survival break with a diamond hoe, automatic replant and one reset burst. Creative break left air. |
| 1.21.1 | Fabric, NeoForge | Farmer's Delight Refabricated 3.3.6 Fabric, Farmer's Delight 1.3.4 NeoForge | Rice growth, top-only reset and panicle removal with base update. Budding tomato to vine and actual right-click picking |
| 1.21.1 | Fabric, NeoForge | Farm & Charm 1.1.31, Vinery 1.5.7 | Barley, corn and red grape bush |
| 1.21.1 | NeoForge | Expanded Delight 0.1.4, Mystical Agriculture 8.0.30, Pam's HarvestCraft 2 Crops 1.0.0 | Asparagus, inferium and agave |
| 1.21.1 | Fabric | Croptopia 4.2.4 | Asparagus |
| 1.21.1 | NeoForge | Create 6.0.10 | Ran the mechanical harvester's `cutCrop` on ripe wheat and applied the result in the integrated server. The client saw a reset to age zero and one burst. |

For the listed examples from Farm & Charm, Vinery, Expanded Delight, Mystical
Agriculture, Pam's and Croptopia, a probe placed the real blocks in the world,
advanced them to maturity and reset their stage via server updates. It checked
planting, growth and reset bursts, wind eligibility and captured mature frames.
These simulated state updates do not confirm natural tick rates, bone meal
acceptance or each mod's harvesting mechanics.

A separate 33 × 32 wheat reset exercised 1,056
server block changes on each loader. The controller sampled 733 managed models
in the surrounding sections. The section, animation and particle limits remain
in force. This test is not a frame-time benchmark.

### Release candidate matrix

The [build run](https://github.com/BMProjects-Development/Satisfying-Harvest/actions/runs/51926269881)
produced [34 tested client JARs](../releases/1.1.0.json). Each passed the field
probe on the standard renderer without optional mods. Fabric also passed with
the listed Mod Menu builds. Sodium entries apply to both loaders. A dash means
the target was not tested with Sodium in this matrix.

| Minecraft | Fabric API | NeoForge | Mod Menu (Fabric) | Sodium |
| --- | --- | --- | --- | --- |
| 1.21.1 | 0.116.19+1.21.1 | 21.1.268 | 11.0.5 | 0.6.13 |
| 1.21.2 | 0.106.1+1.21.2 | 21.2.1-beta | 12.0.1 | — |
| 1.21.3 | 0.114.1+1.21.3 | 21.3.100 | 12.0.1 | — |
| 1.21.4 | 0.119.4+1.21.4 | 21.4.161 | 13.0.4 | — |
| 1.21.5 | 0.128.2+1.21.5 | 21.5.101 | 14.0.2 | — |
| 1.21.6 | 0.128.2+1.21.6 | 21.6.20-beta | 15.0.2 | — |
| 1.21.7 | 0.129.0+1.21.7 | 21.7.25-beta | 15.0.2 | — |
| 1.21.8 | 0.136.1+1.21.8 | 21.8.57 | 15.0.2 | — |
| 1.21.9 | 0.134.1+1.21.9 | 21.9.16-beta | 16.0.1 | — |
| 1.21.10 | 0.138.4+1.21.10 | 21.10.64 | 16.0.1 | — |
| 1.21.11 | 0.141.7+1.21.11 | 21.11.48 | 17.1.0-beta.2 | — |
| 26.1 | 0.145.1+26.1 | 26.1.0.19-beta | 18.1.0-beta.2 | — |
| 26.1.1 | 0.145.4+26.1.1 | 26.1.1.15-beta | 18.1.0-beta.2 | — |
| 26.1.2 | 0.155.5+26.1.2 | 26.1.2.130 | 18.1.0-beta.2 | 0.9.4 |
| 26.2 | 0.161.2+26.2 | 26.2.0.95 | 20.0.5 | 0.9.4 |
| 26.3 | 0.169.4+26.3 | 26.3.0.119 | 21.0.3 | 0.9.4 |
| 26.4 | 0.169.4+26.4 | 26.4.0.34-beta | 22.0.0-rc.3 | 0.9.4 |

The harvesting, replanting, Farmer's Delight and mass reset scenarios used
development builds. The matrix above, the active shader test, the other
crop samples, Create and the network check used release candidates.

### Network and data reload

On NeoForge 1.21.1 a second client connected over loopback to an integrated
server running only a test harness without Satisfying Harvest. Server block
updates triggered motion. Adding wheat to `static_crops` in a server data pack
and reloading reduced the active model count from 36 to 2. Removing the tag
and reloading restored 36. The Nether had zero managed crops. Returning to the
Overworld restored the field. This did not test a dedicated or public server.

### Code inspection and coverage limits

On Minecraft 26.3 with NeoForge 26.3.0.119, some Windows launches exited with
`0xC0000005` before the field scenario. This also reproduced with 1.0.2 and
with Sodium and no Satisfying Harvest installed. The same 1.1.0 JAR passed
three subsequent standard-renderer runs. With Sodium 0.9.4, two runs passed
after switching GraalVM CE 25.0.2 to HotSpot C2
(`-XX:+UnlockExperimentalVMOptions -XX:-UseJVMCICompiler`). The native fault
is unresolved. This result does not establish a cause or a general workaround.

The link from Create's `visitNewPosition` to the crop calculation and world
update was inspected in bytecode. No moving contraption was assembled.
The 0.6 and 0.9 Sodium endpoints have game evidence. Intermediate releases
are gated by class and method signatures and do not inherit those test results.
Modded crops with opaque model data, growth timers, arbitrary block swaps or
no state change need separate checks. No compatibility claim covers every
crop or all combinations of the projects in the table.

## In-game acceptance checklist

Run on both loaders, then with the intended supported Sodium/Iris versions:

1. Plant wheat, carrots, potatoes, beetroot and nether wart. Inspect the height
   overshoot and settling motion; rejected actions must not start an animation.
2. Grow each crop naturally and with bone meal. Failed bone meal must do nothing
   extra; packet order must not duplicate the green burst.
3. Harvest mature and immature plants. Only mature plants receive extra harvest
   fragments; real drops and their motion must remain vanilla.
4. Inspect wind on 100, 500 and 1000+ mature crops. Confirm moving tops and stable
   roots, different phases and sparse directional particles. Excess plants must
   stay visible as normal terrain.
5. Move across section boundaries, teleport, reload resources, toggle every option
   and switch performance mode. Look for missing/doubled models during mesh upload.
6. Mass-harvest and rapidly fertilize; verify bounded envelopes and particle output.
7. Check cocoa attachments, berries, stems, torchflowers and both pitcher halves.
   Cocoa wind is excluded; pitcher halves must move together without a seam.
8. Check Minimal/Decreased particles, F8 rebinding, persistence and config reload.
9. Change dimension, disconnect and reconnect; no old-world geometry should survive.
10. Connect to a dedicated server without this mod, and test the intended shader
    pack/resource pack and any explicitly registered modded-crop adapters.
11. Test Harvest with Ease, RightClickHarvest and Actually Harvest separately.
    Verify real right clicks, immature/failed use, tool-radius harvest, delayed
    replanting and duplicate packets. Compare with no harvesting mod installed.
12. Inspect planting at a normal camera distance with dust/chips independently
    toggled. Test farmland and nether soil, Minimal/Decreased, particle-size changes,
    per-event caps, and a low live-particle cap under mass planting/harvesting.
13. Test modded crops with custom age ranges, enum stages and fruit flags, including
    two-block updates in either order. Inspect the young model immediately after a
    reset, with slow chunk compilation and staggered mass harvests.
14. Check melon/pumpkin attachment and detachment, modded stem subclasses, tall
    columns and plants across section boundaries. Capacity limits must leave a
    partly owned tall plant at rest. Fruits and real drops must remain unchanged.

Record frame time distributions with effects on/off under the same camera, field,
weather, settings and hardware before making performance claims. A capped FPS
snapshot from a smoke scenario is only a coarse regression signal.

## Historical checks (before 1.0.2)

The October 2026 development runs covered Fabric and NeoForge with the default
renderer and Sodium 0.6.13 with Iris (shaders disabled). Fabric also exercised
Harvest with Ease, RightClickHarvest and Actually Harvest in separate runs.
Tall-plant probes checked canopy emission and ground-level planting particles.

For 1.0.1, both development clients ran Complementary Reimagined r5.6.1
(High) with Sodium 0.6.13 and Iris (Fabric 1.8.8, NeoForge 1.8.12).
The local scenario queried `IrisApi.isShaderPackInUse()` at each stage, checked
live crop models and particle heights, and captured field and harvest frames.
It also exercised the F8 read warning, failed reload, file protection and
recovery. Fabric Loom needed the JCPP, ANTLR and GLSL transformer libraries
from the Iris JAR on the development runtime classpath.

At that time, dedicated servers, other shader packs, third-party harvesting mods on NeoForge
and production launcher installs still needed verification.

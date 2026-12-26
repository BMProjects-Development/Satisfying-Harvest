# Testing Satisfying Harvest

See [build instructions](../README.md#build-from-source) and [the release process](releasing.md).

## 1.1 development checks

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
| 1.21.1 | Fabric, NeoForge | Iris 1.8.8 Fabric, 1.8.12 NeoForge with Sodium 0.6.13 | Field scenario with shaders disabled |
| 26.4 | Fabric, NeoForge | Sodium 0.9.4 | Dynamic field and wheat effects. Sodium warns about NeoForge's terrain shader override. |
| 1.21.1 | Fabric | Mod Menu 11.0.5 | Settings factory and parent return |
| 26.4 | Fabric | Mod Menu 22.0.0-rc.3 | Settings factory and parent return |
| 1.21.1 | Fabric, NeoForge | RightClickHarvest 4.7.2 | Real use on ripe wheat, age 7 to 0 and one reset burst |
| 1.21.1 | Fabric, NeoForge | Farmer's Delight Refabricated 3.3.6 Fabric, Farmer's Delight 1.3.4 NeoForge | Rice base and panicle, server-driven growth, top-only reset, budding tomato to vine |
| 1.21.1 | Fabric, NeoForge | Farm & Charm 1.1.31, Vinery 1.5.7 | Loaded registry states for barley, corn and red grapes |
| 1.21.1 | NeoForge | Expanded Delight 0.1.4, Mystical Agriculture 8.0.30, Pam's HarvestCraft 2 Crops 1.0.0 | Loaded registry states for asparagus, inferium and agave |
| 1.21.1 | Fabric | Croptopia 4.2.4 | Loaded registry states for asparagus |

Registry checks query actual blocks in a running client for growth, maturity
reset, dynamic eligibility and wind. They do not prove harvesting or model
rendering for those blocks. A separate 33 × 32 wheat reset exercised 1,056
server block changes on each loader. The controller sampled 733 managed models
in the surrounding sections. The section, animation and particle limits remain
in force. This test is not a frame-time benchmark.

### Code inspection only

Create 6.0.10 on NeoForge 1.21.1 has a mechanical harvester path using
`CropBlock.getStateForAge` and a world update. Ordinary confirmed resets fit
the detection model. Moving contraptions and custom harvesters need gameplay
checks. A successful launch with a mod does not verify all its content.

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

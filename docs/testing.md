# Testing Satisfying Harvest

See [build instructions](../README.md#build-from-source) and [the release process](releasing.md).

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

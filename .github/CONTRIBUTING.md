# Building and testing

Use JDK 21 and the checked-in Gradle wrapper. Exact dependency versions are in
`gradle.properties`; the modules are `common`, `fabric` and `neoforge`.

```shell
bash ./gradlew clean build releaseBundle
bash ./gradlew :fabric:runClient
bash ./gradlew :neoforge:runClient
```

On Windows use `gradlew.bat`. Set `JAVA_HOME` to JDK 21. The two playable
JARs and their source archives are in `build/release/`. The player ZIP in
`build/distributions/` contains the playable files under `mods/<loader>/`,
the README, GIFs, license, player guides and changelogs.

For the event pipeline, crop adapters and mesh ownership rules, see the
[rendering architecture](../docs/animation-architecture.md). The common JUnit tests
cover crop detection, tall plants, animation curves, configuration, event
ordering, duplicate suppression and particle budgets. Renderer changes also
need in-game checks.

## Releases

1. Set `version` in `gradle.properties` (for example `1.0.1` or `1.1.0-beta.1`).
   Add `changelogs/<version>.md` and update [the index](../changelogs/README.md).
   Use self-contained Markdown because both platforms display the same notes.
2. Run the Gradle build above. With Node.js 24, run `node --test .github/scripts/release.test.mjs`
   and `node .github/scripts/release.mjs verify` to check the release locally.
3. Push to the default branch or push a matching tag such as `v1.0.1`. Either
   trigger publishes after tests pass. Other branches, pull requests and
   **Run workflow** only build and upload an Actions artifact.

GitHub Actions uses its built-in token to stage five tested files in a draft.
A push with the same version refreshes that GitHub release and moves its tag
to the tested commit. Earlier versions and prereleases cannot take the Latest
label from a newer stable release. Keep GitHub release immutability disabled
if you need same-version updates.

CurseForge project [1857979](https://www.curseforge.com/minecraft/mc-mods/satisfying-harvest)
uses the author upload token stored as the repository Actions secret
`CURSEFORGE_TOKEN`. Each loader gets one client JAR per Minecraft and mod version.
Fabric declares Fabric API as required. **Bump the version for changes to the
playable JARs.** The two manual 1.0.0 uploads are already recorded.

If a job fails, check the Actions summary. Rerun failed jobs while the branch
or tag still points to the same commit. A failed GitHub asset upload leaves
a draft. The workflow records accepted CurseForge file IDs in a hidden release
comment, so keep that comment when editing notes. If the connection dropped
during an upload or before its ID was saved, check the project's files before
retrying. CurseForge moderation can delay visibility.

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

## Prior in-game checks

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

Dedicated servers, other shader packs, third-party harvesting mods on NeoForge
and production launcher installs still need verification.

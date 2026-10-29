# Building and testing

Use JDK 21 and the checked-in Gradle wrapper. Exact dependency versions are in
`gradle.properties`; the modules are `common`, `fabric` and `neoforge`.

```shell
./gradlew clean build releaseBundle
./gradlew :fabric:runClient
./gradlew :neoforge:runClient
```

On Windows use `gradlew.bat`. Set `JAVA_HOME` to JDK 21 if needed. Playable JARs
are in `fabric/build/libs` and `neoforge/build/libs`, excluding sources JARs.
Never distribute the common JAR. `releaseBundle` collects the two playable JARs,
sources, guides and version-specific changelog in `build/release` and a ZIP.

`common:test` checks configuration persistence and numeric bounds, vanilla crop
maturity, animation curves, root anchoring, wind continuity, bounded geometry
collection, event-envelope expiry, duplicate suppression and shared particle limits
under thousands of simulated updates. Regression cases also cover custom crop ages,
enum/boolean stages, tag reloads, shared tall roots and live models during harvest.
Runtime mesh ownership and loader hooks must
also be tested in game; successful compilation does not establish visual quality.
The suite also checks right-click reset detection, split removal/replant packets,
expiry, false interactions, cut curves and the new particle configuration bounds.

[Rendering architecture and crop adapters](docs/animation-architecture.md) explains
the client event path, asynchronous ownership handoff and per-section limits.
[Validation record](docs/testing.md) distinguishes automated scenarios, inspected
frames and checks that remain manual. Keep test worlds, temporary instrumentation,
renderer dependencies and screenshots out of release artifacts.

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

## Сборка и проверка

Нужен JDK 21. `gradlew.bat clean build releaseBundle` собирает оба загрузчика,
запускает автотесты и готовит комплект в `build/release`. Запуск игры:
`:fabric:runClient` и `:neoforge:runClient`. Визуальные проверки и ограничения
описаны в [протоколе](docs/testing.md), архитектура — в отдельном документе выше.

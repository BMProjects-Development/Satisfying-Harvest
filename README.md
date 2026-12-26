# Satisfying Harvest

[Download on CurseForge](https://www.curseforge.com/minecraft/mc-mods/satisfying-harvest/files/all) · [GitHub Releases](https://github.com/BMProjects-Development/Satisfying-Harvest/releases) · [English guide](docs/en.md) · [Руководство на русском](docs/ru.md)

Seeds push through the soil, crops spring up with bone meal, and waves of wind
roll across ripe fields. Break a mature plant and fragments of its own texture
scatter in the direction of your swing. Growth speed, drops and farming rules
stay the same.

| Planting and bone meal | Harvesting |
| :---: | :---: |
| ![A seedling emerges and grows with bone meal](docs/media/planting.gif) | ![Fragments scatter as a ripe crop is harvested](docs/media/harvest.gif) |
| **Harvesting a modded bush** | **Wind in a wheat field** |
| ![A bush reacts when its fruit is picked](docs/media/bush.gif) | ![Waves of wind move through ripe wheat](docs/media/field.gif) |

## Get started

**1.1.0 is client-only** on Fabric and NeoForge. Each loader has a separate file for each release below.

| Minecraft Java Edition | Java | Loaders |
| --- | --- | --- |
| 1.21.1 through 1.21.11 (all eleven patches) | 21 | Fabric, NeoForge |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4 | 25 | Fabric, NeoForge |

See the [exact loader and API builds](gradle/targets.json). Some Minecraft
releases have only beta builds of NeoForge. Fabric Loader 0.20.1 or later is required.

1. Download **one** JAR for your Minecraft version and loader. Choose the file
   marked `fabric` or `neoforge` and skip files ending in `-sources.jar`.
2. Put it in your client's `mods` folder. On Fabric, install
   [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) too.
   The server needs no installation.
3. Press **F8** in game to toggle effects or adjust particle intensity. On Fabric,
   you can also open the same screen from Mod Menu.
   For wind, range and performance settings, see the [configuration guide](docs/en.md#settings).

Already using a right-click harvesting mod? Satisfying Harvest animates the
young plant as it springs back after picking. The harvesting mechanic comes
from the other mod. See [compatible plants and limitations](docs/harvesting-compatibility.md).

## Farming Compatibility Update

The [1.1 update](changelogs/1.1.0.md) restores animated plants with Sodium
0.9.4 and handles harvests on multi-block crops. See the [test matrix](testing.md)
for versions, scenarios and limits. Pack authors can [define crop rules](custom-crops.md)
for unusual maturity thresholds, separate growth blocks and custom models.

## Build from source

Install Node.js 24 and JDK 25. Set `JAVA_HOME` to JDK 25 and make JDK 21
available to Gradle for the 1.21.x toolchain. From a checkout run

```sh
bash ./gradlew -Pmc=1.21.1 releaseBundle
```

On Windows use `gradlew.bat "-Pmc=1.21.1" releaseBundle`. Replace the game
version as needed. The task tests the shared code and puts both loaders' files
in `build/release/<mc>/` and the player ZIP in `build/distributions/`.
Use `-Ploader=fabric` or `-Ploader=neoforge` to work on one loader.
Run [Build and release](https://github.com/BMProjects-Development/Satisfying-Harvest/actions/workflows/build.yml)
to build the entire matrix. Only a matching release tag can publish tested files.

## Help and feedback

[Report an issue](https://github.com/BMProjects-Development/Satisfying-Harvest/issues)
with your Minecraft version, loader, mod version and steps to reproduce it.
For visual issues, include a clip or screenshot and mention any shaders or rendering mods.

[Changelog](changelogs/README.md) · [Architecture](docs/animation-architecture.md) · [Testing](docs/testing.md) · [Releasing](docs/releasing.md) · [License](LICENSE.txt)

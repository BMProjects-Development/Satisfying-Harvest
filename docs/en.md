# Player guide

[Home](../README.md) · [Русский](ru.md)

## Effects

- Planting: the plant rises from its root over 350 ms, slightly overshoots and settles.
  Small translucent puffs circle the root with soil-textured fragments, keeping
  the young plant visible. Normal requests five puffs and four fragments.
- Growth: a short upward stretch and a settling bend, enabled by default.
- Bone meal: a stronger 450 ms growth impulse, only after an actual age change.
- Harvesting: directed fragments of the mature plant's texture fade over 450–650 ms.
- Right-click harvesting provided by another mod: directed mature-texture
  fragments and a 350 ms bend/recovery of the current young plant.
- Wind: nearby mature crops bend from their roots in overlapping waves. Occasional
  tiny plant fragments drift with the wind.
- Tilling: a small directed burst of soil at the farmland surface.

Drops, growth speed and interactions remain unchanged. Install only on the client;
Fabric requires Fabric API. No texture pack or server installation is needed.

## Settings

Press **F8** to switch effects on or off and choose Low, Normal or High particle
intensity. You can rebind the key in Controls. On NeoForge, you can also open
the settings from the mod list.

For a busy farm, try `performanceMode=true` and `animationDistance=12` in
`config/satisfyingharvest.properties`. Press **F8** and choose **Reload from file**
to apply the changes. Opening and closing the screen without making changes
leaves the file untouched.

If F8 says **Can't read settings**, the mod keeps your current settings or uses
defaults on first launch. Changes stay in memory while saving is paused. Fix
the file, then choose **Reload from file**. A successful reload replaces any
temporary changes with the settings from disk and enables saving again.

The default settings are shown below.

```properties
enabled=true
planting=true
harvesting=true
boneMeal=true
tilling=true
growth=true
intensity=NORMAL
plantingAnimation=true
growthAnimation=true
harvestAnimation=true
matureCropSway=true
matureCropParticles=true
windStrength=1.0
windSpeed=1.0
particleIntensity=1.0
particleSizeMultiplier=1.0
plantingDustParticles=true
plantingDirtParticles=true
rightClickHarvestAnimation=true
rightClickHarvestParticles=true
matureCropWindParticles=true
maxActiveParticles=256
maxParticlesPerEvent=24
animationDistance=24.0
maxActiveEffects=128
performanceMode=false
```

| Option | Range / behaviour |
| --- | --- |
| `windStrength` | 0–2; 0 removes wind motion and wind particles |
| `windSpeed` | 0.1–3; rate of the wind waves |
| `plantingDustParticles`, `plantingDirtParticles` | Separate soil-coloured dust and soil-textured fragments |
| `rightClickHarvestAnimation`, `rightClickHarvestParticles` | Separate confirmed right-click motion and particles |
| `matureCropWindParticles` | Additional wind-debris switch; legacy `matureCropParticles` must also be enabled |
| `particleSizeMultiplier` | 0.25–3; size of extra particles |
| `maxActiveParticles` | 0–2048 actual live particles owned by this mod |
| `maxParticlesPerEvent` | 0–64 particles for one event |
| `particleIntensity` | 0–2; 0 removes all extra particles |
| `animationDistance` | 4–32 blocks from the player |
| `maxActiveEffects` | 8–512 short event envelopes / concurrent particle bursts |
| `performanceMode` | Halves dynamic crops per section and particle requests; wind particles are less frequent |

Invalid numeric values use defaults; finite values outside a range are clamped.
Existing action toggles remain master switches for their animation and particles.
Vanilla Minimal removes extra particles while plant motion remains available;
Decreased reduces particles. Shared budgets suppress excess effects on dense farms.

## Right-click harvesting

On Fabric, optional Mod Menu opens the same settings as F8. Pack authors can
[configure individual crops](custom-crops.md) and reload rules from this screen.

A confirmed mature-to-young transition triggers the cut effect. Clicking alone
never does and this mod does not harvest anything. Another mod must provide that
mechanic, such as Harvest with Ease, RightClickHarvest or Actually Harvest.
See [compatibility and detection limits](harvesting-compatibility.md).

`NORMAL` is the default intensity; legacy `MEDIUM` is accepted too. Disabling
`plantingAnimation` retains its particles; the right-click switches are independent.

## Supported plants and limits

Modded crops are discovered through plant classes, growth properties and crop tags,
including custom ages, enum stages and boolean fruit flags. Two-block pitcher crops
and contiguous vertical plant parts share one root. Melon and pumpkin fruits stay still;
ordinary and attached stems sway and receive motion/particles when fruit appears
or is harvested. Wind, growth, bone-meal and harvest particles originate in the
top block of tall plants; planting dust stays at soil level. Cocoa retains event
motion without wind bending.

Right-click harvesting animates the young crop immediately; the mature model never
returns. Unusual state-free growth, disconnected plant parts and special renderers
may need an adapter. See [compatibility and pack tags](harvesting-compatibility.md).

The nearest section window transfers at most 128 plants per section (64 in
performance mode). Plants beyond this limit remain normal terrain. Geometry moves
without rebuilding chunks each frame; crossing section boundaries or changing the
ownership settings can trigger a normal asynchronous terrain refresh. A very busy
chunk rebuild may delay the start of an event animation.

The 1.0.1 tests covered Fabric and NeoForge with Sodium, Iris and Complementary Reimagined
on the High profile. Other packs and custom renderers may behave differently.
If your shader pack already waves crops, set `matureCropSway=false` to avoid
combining wind effects.

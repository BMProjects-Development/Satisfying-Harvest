# Player guide

[Home](../README.md) · [Русский](ru.md)

## Effects

- Planting: the plant rises from its root over 350 ms, slightly overshoots and settles.
- Growth: a short upward stretch and a settling bend, enabled by default.
- Bone meal: a stronger 450 ms growth impulse, only after an actual age change.
- Harvesting: directed fragments of the mature plant's texture fade over 300–450 ms.
- Wind: nearby mature crops bend from their roots in overlapping waves. Occasional
  tiny plant fragments drift with the wind.
- Tilling: a small directed burst of soil at the farmland surface.

Drops, growth speed and interactions remain unchanged. Install only on the client;
Fabric requires Fabric API. No texture pack or server installation is needed.

## Settings

The existing **F8** screen controls the master switch, individual farming actions,
and Low/Medium/High particle budgets. NeoForge also exposes it through the mod list.
New animation and wind options live in `config/satisfyingharvest.properties`;
use **Reload from file** on the existing screen after editing.

```properties
enabled=true
planting=true
harvesting=true
boneMeal=true
tilling=true
growth=true
intensity=MEDIUM
plantingAnimation=true
growthAnimation=true
harvestAnimation=true
matureCropSway=true
matureCropParticles=true
windStrength=1.0
windSpeed=1.0
particleIntensity=1.0
animationDistance=24.0
maxActiveEffects=128
performanceMode=false
```

| Option | Range / behaviour |
| --- | --- |
| `windStrength` | 0–2; 0 removes wind motion and wind particles |
| `windSpeed` | 0.1–3; rate of the wind waves |
| `particleIntensity` | 0–2; 0 removes all extra particles |
| `animationDistance` | 4–32 blocks from the player |
| `maxActiveEffects` | 8–512 short event envelopes / concurrent particle bursts |
| `performanceMode` | Halves dynamic crops per section and particle requests; wind particles are less frequent |

Invalid numeric values use defaults; finite values outside a range are clamped.
Existing action toggles remain master switches for their animation and particles.
Vanilla Minimal removes extra particles while plant motion remains available;
Decreased reduces particles. Shared budgets suppress excess effects on dense farms.

## Supported plants and limits

Wheat, carrots, potatoes, beetroot, nether wart, berries, stems and torchflowers use
existing block models. Cocoa has event animations; its wall-attached geometry does
not sway. Pumpkins, melons and two-block pitcher crops retain particle feedback.
Unknown modded crops require an explicit client adapter; tags and guessed age
properties alone no longer enable a plant. See [the architecture](animation-architecture.md).

The nearest section window transfers at most 128 plants per section (64 in
performance mode). Plants beyond this limit remain normal terrain. Geometry moves
without rebuilding chunks each frame; crossing section boundaries or changing the
ownership settings can trigger a normal asynchronous terrain refresh. A very busy
chunk rebuild may delay the start of an event animation.

Sodium integration targets the 0.6 renderer for this game version. Check the
[validation record](testing.md) for versions actually tested. Arbitrary shader
packs, custom model-data-dependent models and other renderer implementations
need separate verification. If a shader pack already waves crops, disable
`matureCropSway` to avoid combining wind effects.

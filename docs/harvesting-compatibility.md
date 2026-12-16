# Right-click harvesting compatibility

[English guide](en.md) · [Руководство](ru.md)

Satisfying Harvest observes client input and server-confirmed block states. It
never harvests crops, computes loot or sends custom gameplay packets. No
harvesting mod is required to load it.

## Detection

A recognised plant changing to an earlier growth stage confirms a harvest, including
updates caused by another player or an area-harvesting mod. Discovery supports
`CropBlock` subclasses with their own age property and harvest threshold, growing
bushes and vines, integer and enum growth stages, and boolean fruit/berry flags.
Vanilla berry bushes are harvestable at ages two and three. A recognised mature
plant changing to a different recognised young plant also supports crops whose
stages use separate block types. Commands producing these transitions receive the
same visual response; they cannot be distinguished from harvesting.

Plant classes and crop tags establish that a block is a crop. An arbitrary `age`
property on fire, leaves or machinery does not opt it in. Supported growth property
names are `age`, `age_*`, `growth`, `growth_*`, `growthstage`, `maturity`, `ripeness`,
`stage`, and the readiness flags `berries`, `ripe`, `mature`, `harvestable`, `fruit`
and `fruits`. Readiness flags take precedence over age. Enum stages follow their
declared order. Sugar cane, cactus and bamboo age timers are not maturity stages.
Explicit adapters override automatic discovery.

For removal followed by replanting in separate packets, a local right click on a
mature plant opens a twelve-tick context. Confirmed removals within eight blocks
and one vertical block wait up to eight client ticks for a young crop. Clicking a
high plant's upper half resolves its root first. Replanting produces one response;
an expired removal produces destruction fragments. Starting a left-click attack
clears input hints. Echoes are suppressed for eight ticks; all queues are bounded
and cleared on world changes.

## Rendering without a mature flash

The seven-tick harvest envelope always animates the current young model. It never
substitutes the harvested model back into the scene. The old state is retained
only as the texture source for fragments. An uploaded dynamic batch resolves the
live block model immediately while its replacement chunk mesh is pending. Air
and unrelated terrain are never drawn as the old crop. Dense batches stagger
starts over zero to two ticks and reduce particle density.

Pitcher halves and contiguous vertical plant parts share a root and motion phase,
including separate base/top block types. Cocoa wall pods and fruits stay separate. Events
from both halves in one update batch coalesce at the root. If ownership limits or
pending section uploads leave part of a plant in static terrain, the whole plant
keeps its normal shape until all parts have dynamic ownership. Queries are local
and bounded to sixteen vertical blocks.

Melons and pumpkins remain static. Both ordinary and attached stems sway; a
confirmed attachment change produces a growth/harvest impulse and fragments.
Fruit changes also notify nearby stems, including modded attached stems that
point toward an otherwise unknown fruit. This does not move the fruit or drops.

## Optional pack and mod integration

Common crop tags named `crops` or `crops/...` are recognised, including Minecraft,
Fabric and NeoForge conventions. Additional block tags are available:

| Tag | Purpose |
| --- | --- |
| `satisfyingharvest:crops` | Recognise a crop outside the known plant classes |
| `satisfyingharvest:static_crops` | Keep custom geometry in terrain while retaining event particles |
| `satisfyingharvest:fruits` | Recognise a fruit whose geometry must remain static |
| `satisfyingharvest:stems` | Recognise another mod's plant part for fruit feedback |

These are ordinary data-pack block tags; tag definitions follow the game's
`data/<namespace>/tags/block/<name>.json` format. Tag decisions are checked again
after data reloads. No tag pack is needed for automatically discovered plants.
Mod authors can use `CropTraits.register(Block, CropTraits.Adapter)` for unusual
maturity rules, growth order or rendering requirements.

## Tested combinations

On Fabric, the right-click effect was tested separately with Harvest with Ease,
RightClickHarvest and Actually Harvest. Install just one of these if you want
right-click harvesting for ordinary crops. On NeoForge, the reset effect was
tested with simulated block updates. Third-party harvesting mods on NeoForge
still need in-game checks.

## Limits

- Custom growth with no observable
  block-state change cannot be detected. Unusual property names or harvest
  thresholds outside `CropBlock` may need a tag or adapter.
- Shared roots connect vertically adjacent plant parts. Disconnected structures and
  plants above sixteen blocks are outside this model. Explicit lower halves start
  a new root, and solid fruits/wall pods are never grouped into a plant column.
- Block entities, custom renderers and occluding solid models keep static geometry.
  Arbitrary model-data-dependent, translucent or renderer-specific models need
  separate validation. Extra plants beyond the per-section cap remain static.
- An air/replant sequence beyond eight client ticks, or a remote split sequence
  without a local input hint, appears as destruction and planting. Direct resets
  do not need an input hint. Failed actions produce no confirmed event.
- Other mods can emit their own particles; this mod's budgets cannot limit them.

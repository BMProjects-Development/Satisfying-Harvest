# Right-click harvesting compatibility

[English guide](en.md) · [Руководство](ru.md)

Satisfying Harvest observes client input and server-confirmed block states. It
never harvests crops, computes loot or sends custom gameplay packets. No
harvesting mod is required to load it.

## Detection

A ripe plant changing to a younger, unripe stage confirms a reset, including
updates from another player or an area harvester. Immature rollbacks and swaps
between unrelated crops do not count. Vanilla berry bushes are ready at ages
two and three. A pack can define earlier thresholds and exact reset values.
The vanilla torchflower transition and Farmer's Delight budding tomato to vine
are recognized growth transitions. The latter may decrease the numeric age.
Farmer's Delight rice and its panicles form one plant. The panicle carries the
harvestable stage. The base's supporting flag alone never confirms a cut.
Commands producing these transitions receive the same visual response.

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
clears input hints. A confirmed growth cycle rearms a reset
before the eight-tick duplicate window expires. Otherwise echoes are suppressed
for eight ticks. All queues are bounded
and cleared on world changes.

## Rendering without a mature flash

The seven-tick harvest envelope always animates the current young model. It never
substitutes the harvested model back into the scene. The old state is retained
only as the texture source for fragments. An uploaded dynamic batch resolves the
live block model immediately while its replacement chunk mesh is pending. Air
and unrelated terrain are never drawn as the old crop. Dense batches stagger
starts over zero to two ticks and reduce particle density.

Pitcher halves and contiguous vertical plant parts share a root and motion phase,
including known or configured separate base/top block types. Cocoa wall pods and fruits stay separate. Events
from both halves in one update batch coalesce at the root. Pending resets and
live model checks use the changed block's position, even on an upper vine. If ownership limits or
pending section uploads leave part of a plant in static terrain, the whole plant
keeps its normal shape until all parts have dynamic ownership. Queries are local
and bounded to sixteen vertical blocks.

Melons and pumpkins remain static. Both ordinary and attached stems sway; a
confirmed attachment change produces a growth/harvest impulse and fragments.
Fruit changes also notify nearby stems, including modded attached stems that
point toward an otherwise unknown fruit. This does not move the fruit or drops.

## Optional pack and mod integration

Automatic tag discovery accepts `crops` and `crops/...` under the namespaces
`minecraft`, `c`, `fabric`, `forge` and `neoforge`. Additional block tags are available:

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

See [pack examples and client rules](custom-crops.md) and the
[versioned test record](testing.md). The mod never installs harvesting mechanics.
Use one right-click harvesting mod at a time to avoid overlapping actions.

## Limits

- Custom growth with no observable
  block-state change cannot be detected. Unusual property names or harvest
  thresholds outside `CropBlock` may need a rule or adapter.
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

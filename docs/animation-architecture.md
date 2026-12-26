# Animation rendering and extension points

[Player guide](en.md) · [Русский](ru.md) · [Harvest detection](harvesting-compatibility.md)

## Confirmed events

Client block updates remember the state preceding prediction. Only
`ClientLevel.setServerVerifiedBlockState` confirms an action and queues a response.
Single-block and section packets share this path. Initial chunk loads do not emit
planting effects. Bone-meal hints correlate with growth within four client ticks
in either order; a hint without growth does nothing. Upper-half interactions and
events resolve the same root. The tracker keys delayed resets by the changed
part. Each root selects one event per batch, preferring a reset, removal or
growth over metadata. The base wins a tie.

`CropTraits` caches class/property descriptors in concurrent maps, safe for chunk
workers. `CropBlock` adapters use the actual overridden age methods and maximum;
other plant classes use integer/enum growth or boolean readiness properties.
Crop tag decisions remain live across data reloads; tags never cache a negative
result. Explicit `register(Block, Adapter)` registrations take precedence.

## Geometry ownership

The normal section compiler collects eligible baked models and omits their static
geometry. On Fabric 1.21.5 through 1.21.11, a MixinExtras wrapper delegates
unowned blocks to Indigo's render-shape redirect. NeoForge uses its compile
overload. Batches travel with `VisibilitySet` to `CompiledSection` or, from
1.21.6, `SectionMesh`. Only the batch whose buffers were uploaded becomes
active in `setCompiled` or `setSectionMesh`. Cancelled builds cannot activate a
second dynamic copy. Recycling removes ownership before moving a section.

Optional Sodium mixins collect batches in `BuiltSectionInfo.Builder.build` and
publish them from `RenderSection.setInfo` with the installed mesh. There is no
compile-time Sodium dependency. Both the boolean and integer returns of
`setInfo` are accepted. Model arguments must match the runtime mapping of
the capture handler. The version gate excludes prereleases and unknown lines.
The plugin checks the required classes and methods as a group. If the check
fails, terrain stays with Sodium and dynamic geometry may be unavailable.

An owned position draws its current eligible block state, with cached replacement
models during mesh rebuilds. Harvest animation never restores a mature model;
only particle textures retain the previous state. Removed plants stop drawing
immediately. This also avoids hiding a young crop until a new batch uploads.
Custom-renderer models, block entities, solid occluding models and tagged static
crops retain terrain ownership. Static fruits receive event feedback through
nearby stems and confirmed stem attachment changes.

From 1.21.9 the extraction pass records crop data in reusable arrays attached
to the level render state. The submission pass reads that frame without
accessing the next frame's world. Older versions render directly.
The world pass uses the dynamic cutout block sheet after the camera matrix is
installed. Vertices remain camera-relative, including with Iris. It preserves
textures, tint, deterministic model variants and world light. Quads are cached per
owned model instance. Arbitrary translucent and model-data-dependent models need
separate renderer support.

## Shared plant roots

`PlantStructure` follows at most sixteen contiguous vertical plant parts. Explicit lower
halves stop root traversal; upper halves and columns resolve their base. Height,
root and ownership completeness are cached per model per client tick. Ownership
membership uses immutable per-section position sets.

All parts use the root's animation envelope, wind phase, scale pivot and distance
check. Vertex height is measured from that root; quadratic bending is divided by
plant height to bound displacement on columns. Top and bottom vertices at a shared
seam therefore use the same transform, including across section boundaries.
Motion starts only when all parts have published dynamic ownership. A partial
capture, section upload or capacity limit leaves the entire plant at rest.
Separate base/top block types join through a known pair or a crop rule. Explicit lower
halves always start a new root. Cocoa pods and solid fruits never join a column.
Cocoa keeps event scaling but no wind bending. Melon and pumpkin fruits stay in
terrain; attached and unattached stems receive motion and fragments.

## Particle placement

Plant emissions use the top block found from the shared root and bounded height.
Wind, growth and bone meal resolve the current structure. Harvest updates retain a
snapshot of the original root and height before block changes, including pending
upper/lower updates in the same tick. The removal tracker and scheduled bursts
carry the saved height through delayed replanting or destruction expiry, so a
removed upper model does not lower its particles. Occlusion targets the actual
emission block. Planting dust/chips remain at the soil surface.

## Bounds and lifecycle

- Ownership covers a 3 x 3 x 3 section window with a distance margin. At most 128
  models per section transfer (64 in performance mode). Extra models stay static.
- Movement across section boundaries or changed ownership settings dirties the
  old/new windows. Animation frames do not rebuild chunks.
- Only loaded, frustum-visible owned sections are rendered. Root queries visit
  only local vertical neighbours; fruit matching examines four horizontal blocks.
- Event maps hold at most 512 positions. Short envelopes respect `maxActiveEffects`.
  HarvestTracker bounds removal/replant hints and suppresses echoes for eight ticks.
- Shared particle budgets cover actions and wind. Independent active/per-event
  limits track the mod's actual live particles. Dense events reduce density and
  stagger right-click bursts. Only budgeted emissions perform occlusion queries.
- Wind considers one candidate globally every four ticks (eight in performance
  mode). Vanilla Minimal suppresses particles while retaining model motion.
- Disconnect and dimension changes reset all state. Chunk recycling removes owned
  batches; resource reloads rebuild matching models normally.
- No gameplay changes, entities, artificial world states or custom packets occur.

An asynchronous window retirement can retain old batches until their replacement
terrain uploads; those batches remain drawable to avoid losing plants.

## Adapters and tags

`CropTraits.Adapter` declares `mature`, optional integer `age`, `dynamic` and `sway`.
For nonstandard growth, override `grew(before, after)` and `reset(before, after)`.
Defaults compare the declared age. Register during client initialization before
meshing starts. Automatic enum growth assumes declaration order; special order or
nonstandard harvest thresholds should use an adapter. Server-supplied crop/static/
fruit/stem tags are documented in the compatibility guide.

Shared roots require vertical adjacency; disconnected structures need a dedicated
renderer. A plant with no visible state transition or with renderer-owned data
cannot be inferred reliably. There is no quantified compatibility percentage.

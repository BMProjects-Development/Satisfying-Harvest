# Animation rendering and extension points

The original implementation emitted particles only. It did not transform plant models;
`growth` was off by default and the bone-meal event did not require a changed age.

## Geometry ownership

Client block updates remember the state preceding local prediction. Only
`ClientLevel.setServerVerifiedBlockState` confirms an action and queues its visual
response. Single-block and section update packets share this path. Initial chunk
loads do not generate planting effects. Bone-meal hints and actual growth correlate
within four client ticks, in either arrival order. A hint without growth does nothing.

The normal section compiler records eligible models in a small immutable batch and
omits their static geometry. Its position cursor and model-render decision are the
only meshing hooks; Fabric Indigo's `renderBatched` interception remains intact.
NeoForge has a separate compiler mixin for its five-argument compile overload.
The batch travels with `VisibilitySet` to the completed vanilla `CompiledSection`.
It becomes drawable only when `RenderSection.setCompiled` publishes the uploaded
mesh. A superseded/cancelled build cannot independently activate a dynamic copy.
Reset/recycling removes ownership before a section moves.

Sodium uses its own meshing task and model renderer. Optional mixins collect the
same batch in `BuiltSectionInfo.Builder.build`; `RenderSection.setInfo` publishes it
when the matching mesh is installed. There is no compile-time Sodium dependency.
These hooks target the 0.6 implementation for Minecraft 1.21.1. Other renderer
implementations require their own adapter and must not be assumed compatible.

The world renderer draws owned models through the standard dynamic cutout block sheet, after the camera matrix is installed for dynamic geometry. Vertices remain camera-relative; applying the view matrix again would hide models with Iris. Rendering uses depth testing,
vanilla textures, tint, deterministic model variants and world light. Quads are
cached per owned model instance. Wind bends vertices proportional to their squared
height, keeping roots fixed. A travelling sine wave plus a quieter positional
harmonic changes amplitude and phase between neighbours. Event envelopes scale
height and add a brief settling bend; wind needs no per-plant animation object.
Cocoa receives event scaling but no wind bending because its wall attachment must
remain stable. Pitcher crops keep particle feedback but use static geometry: their
two-block model needs a separate shared-root renderer.

## Bounds and lifecycle

- Ownership is restricted to a 3 x 3 x 3 section window around the player, with a
  distance margin to avoid rebuilding on every step. At most 128 crops per section
  transfer (64 in performance mode): 3456/1728 globally in the settled window.
  Additional plants keep their original chunk geometry.
- Walking across a section boundary or changing ownership-related options dirties
  only the old/new window. Animation frames never dirty sections. Normal world
  block updates still cause Minecraft's normal rebuilds.
- Only owned, loaded, frustum-visible sections are visited during rendering.
  Plants beyond `animationDistance` retain their normal shape while ownership
  transfers back asynchronously. Confirmed right-click harvests may retain the
  mature visual model for two ticks, only while the current state is a matching
  replanted crop. World state and collision are never replaced.
- Events coalesce by position, with at most 512 pending positions. Short animation
  envelopes and concurrent particle bursts each respect `maxActiveEffects`.
- Particle limits are shared by all actions and wind: LOW/MEDIUM/HIGH allow
  16/32/48 per tick and 48/96/144 per twenty ticks. Echo suppression lasts eight
  ticks. Destruction fragments last 11–13 ticks, cut fragments 9–11 ticks and wind
  fragments 22 ticks. The independent `maxActiveParticles` cap tracks actual live
  particles, including vanilla dust and green bone-meal particles emitted here.
- `maxParticlesPerEvent` caps a single burst. Dense batches lower requested density;
  cut animation starts are staggered over three ticks and emit at the cut boundary.
  Only budgeted events perform an occlusion ray check; distance is checked first.
- Planting samples the supporting collision surface and emits small translucent
  puffs using vanilla dust sprites plus soil-textured chips. A read-only particle
  engine accessor supplies the resource-reloaded SpriteSet. The open-centre spread
  keeps the young plant visible. Crop fragments sample the leafy sprite base to
  avoid the large transparent area of crossed crop textures.
- Wind considers only one particle candidate globally every four ticks (eight in
  performance mode), rather than emitting at every mature plant. Vanilla Minimal
  suppresses extra particles while geometry animations continue.
- Disconnect/dimension changes reset all client state. Chunk unload/recycling
  removes owned batches. Resource reloads rebuild their matching models normally.
- No world scans, artificial block states, entities, block entities, custom assets,
  server handlers or network messages are introduced.

The upper bound describes a settled window; asynchronous retirement may briefly
retain old batches while their replacement meshes upload. Those batches must stay
drawable until the static terrain takes over to avoid disappearing plants.

## Crop adapters

Right-click detection and its bounded removal/replant tracker are described in
[harvesting compatibility](harvesting-compatibility.md). Direct age resets need no
input hint. Natural growth waits four ticks before its envelope/particle burst so
a correlated bone-meal event can replace it while retaining the stronger response.

`CropTraits.register(Block, CropTraits.Adapter)` is a client-init extension point.
Adapters explicitly declare maturity, the actual integer age property if any,
and whether their single-block baked model supports dynamic rendering and wind.
Unknown tags, arbitrary `age_*` properties and subclasses are not automatically
opted in. Do not enable dynamic rendering for block entities, multi-block geometry,
custom model-data-dependent models or non-cutout models without a suitable renderer.

## Visual limits

The harvest response deliberately uses short, directed, fading fragments of the
original block texture; it never moves real item drops. Cocoa wall bending and
shared-root pitcher geometry are not implemented. Geometry ownership can arrive a
few frames after an event because section compilation stays asynchronous. Arbitrary
resource-pack models and shader-pack lighting/waving require separate verification.


package org.bmp.satisfying_harvest.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.bmp.satisfying_harvest.Constants;
import org.bmp.satisfying_harvest.config.HarvestConfig;
import com.mojang.blaze3d.platform.InputConstants;

public final class HarvestClient {
    public static final KeyMapping OPEN_CONFIG = new KeyMapping("key.satisfyingharvest.config", InputConstants.KEY_F8,
            //#if 1.21.9
            //| KeyMapping.Category.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("satisfyingharvest", "general")));
            //#else
            "key.categories.satisfyingharvest");
            //#endif
    private static final int MAX_PENDING = 512;
    private static final Map<BlockPos, Change> CHANGES = new LinkedHashMap<>();
    private static final Map<BlockPos, Change> OBSERVED = new LinkedHashMap<>();
    private static final Map<BlockPos, Long> BONE_MEAL = new LinkedHashMap<>();
    private static final Map<BlockPos, Long> GREW = new LinkedHashMap<>();
    private static final HarvestTracker HARVESTS = new HarvestTracker();
    private static final Map<BlockPos, Scheduled> SCHEDULED = new LinkedHashMap<>();
    private record Scheduled(BlockPos part, BlockState texture, EffectType type, long tick, int density, int height) {}
    private static int eventDensity = 1;
    private static HarvestConfig config = new HarvestConfig();
    private static Path configPath;
    private static boolean configLoaded;
    private static ClientLevel activeLevel;
    private static EffectBudget budget = new EffectBudget();
    private static long clock;
    private record Change(BlockState before, BlockState after, long tick, PlantStructure.Extent source) {}
    private HarvestClient() {}
    public static void init(Path directory) {
        configPath = directory.resolve(Constants.MOD_ID + ".properties");
        config = new HarvestConfig();
        // NeoForge constructs mods before other projects finish registering their blocks.
        loadSettings();
        Constants.LOG.info("Satisfying Harvest client animations ready");
    }
    public static HarvestConfig config() { return config; }
    static boolean canSaveConfig() { return configLoaded; }
    public static long clock() { return clock; }
    public static void reload() {
        loadSettings();
        CropRules.reload(configPath.resolveSibling(Constants.MOD_ID + "-crops.json"));
        CropRenderer.refresh();
    }
    private static void loadSettings() {
        try {
            config = HarvestConfig.load(configPath);
            configLoaded = true;
        } catch (IOException | IllegalArgumentException exception) {
            configLoaded = false;
            Constants.LOG.warn("Could not read {}. Keeping current settings and pausing saves until reload.", configPath, exception);
        }
    }
    public static void save() {
        if (!configLoaded) return;
        try { config.save(configPath); }
        catch (IOException exception) { Constants.LOG.error("Could not save {}", configPath, exception); }
    }
    private static boolean accepts(ClientLevel level, BlockPos position) {
        Minecraft minecraft = Minecraft.getInstance();
        return config.enabled && minecraft.level == level && minecraft.player != null
                && minecraft.player.distanceToSqr(position.getX() + 0.5, position.getY() + 0.5, position.getZ() + 0.5)
                <= config.animationDistance * config.animationDistance;
    }
    /** Remember the pre-prediction state, but never animate an unconfirmed action. */
    public static void blockChanged(ClientLevel level, BlockPos pos, BlockState before, BlockState after) {
        if (before == null || before == after || !accepts(level, pos) || !relevant(level, pos, before, after)) return;
        ensureLevel(level);
        if (OBSERVED.size() >= MAX_PENDING && !OBSERVED.containsKey(pos)) return;
        Change previous = OBSERVED.get(pos);
        PlantStructure.Extent source = sourceExtent(level, pos, before);
        OBSERVED.put(pos.immutable(), new Change(previous == null ? before : previous.before, after, clock,
                mergeSource(previous, source)));
    }
    private static PlantStructure.Extent mergeSource(Change previous, PlantStructure.Extent source) {
        return previous == null ? source : new PlantStructure.Extent(previous.source.root(),
                Math.max(source.height(), previous.source.height()));
    }
    private static PlantStructure.Extent sourceExtent(ClientLevel level, BlockPos pos, BlockState before) {
        if (!CropTraits.isPlant(before)) return new PlantStructure.Extent(pos.immutable(), 1);
        return PlantStructure.before(level, pos, before, p -> {
            Change change = CHANGES.get(p);
            if (change == null) change = OBSERVED.get(p);
            return change == null ? level.getBlockState(p) : change.before;
        });
    }
    private static boolean relevant(ClientLevel level, BlockPos pos, BlockState before, BlockState after) {
        return CropTraits.isPlant(before) || CropTraits.isPlant(after) || after.getBlock() instanceof FarmBlock
                || PlantStructure.hasAttachedStem(level, pos);
    }
    /** Called for both single-block and section-update server packets, including prediction acknowledgements. */
    public static void serverBlockChanged(ClientLevel level, BlockPos pos, BlockState after) {
        if (!accepts(level, pos)) return;
        ensureLevel(level);
        Change observed = OBSERVED.get(pos);
        BlockState before = observed == null ? level.getBlockState(pos) : observed.before;
        if (before == after) {
            Change pending = CHANGES.get(pos);
            if (pending != null && pending.before == after) CHANGES.remove(pos);
            return;
        }
        if (!relevant(level, pos, before, after) || CHANGES.size() >= MAX_PENDING && !CHANGES.containsKey(pos)) return;
        Change previous = CHANGES.get(pos);
        PlantStructure.Extent source = mergeSource(observed, sourceExtent(level, pos, before));
        CHANGES.put(pos.immutable(), new Change(previous == null ? before : previous.before, after, clock,
                mergeSource(previous, source)));
    }
    public static void verified(BlockPos pos) { OBSERVED.remove(pos); }
    public static void useCrop(ClientLevel level, BlockPos pos) {
        if (!accepts(level, pos)) return;
        ensureLevel(level);
        BlockState state = level.getBlockState(pos);
        BlockPos root = PlantStructure.root(level, pos, state);
        HARVESTS.use(root, CropTraits.lowerHalf(state), clock);
    }
    public static void attackCrop() { HARVESTS.attack(); }
    public static void boneMeal(ClientLevel level, BlockPos pos) {
        if (!config.boneMeal || !accepts(level, pos)) return;
        ensureLevel(level);
        pos = PlantStructure.root(level, pos, level.getBlockState(pos));
        if (BONE_MEAL.size() >= MAX_PENDING && !BONE_MEAL.containsKey(pos)) return;
        Long grew = GREW.remove(pos);
        if (grew != null && clock - grew <= 4) {
            Scheduled pending = SCHEDULED.get(pos);
            if (pending != null && pending.type == EffectType.GROWTH) SCHEDULED.remove(pos);
            PlantAnimations.start(pos, EffectType.BONE_MEAL, clock);
            BlockPos part = pending == null ? pos : pending.part;
            emit(level, pos, level.getBlockState(part), EffectType.BONE_MEAL);
        } else BONE_MEAL.put(pos.immutable(), clock);
    }
    private static void ensureLevel(ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        if (level != null) CropRules.reload(configPath.resolveSibling(Constants.MOD_ID + "-crops.json"));
        CHANGES.clear(); OBSERVED.clear(); BONE_MEAL.clear(); GREW.clear();
        HARVESTS.clear(); SCHEDULED.clear(); HarvestParticles.clear();
        PlantAnimations.clear(); CropRenderer.reset();
        budget = new EffectBudget(); clock = 0;
    }
    // Select one meaningful transition per plant, independent of packet order.
    // A base metadata update must never hide an actual cut or growth at the canopy.
    static int priority(BlockState before, BlockState after, boolean base) {
        int rank = CropTraits.replanted(before, after) ? 5 : CropTraits.harvested(before, after) ? 4
                : CropTraits.grew(before, after) ? 3 : before.isAir() && CropTraits.isPlant(after) ? 2 : 1;
        return rank * 2 + (base ? 1 : 0);
    }
    private static Map<BlockPos, BlockPos> events(ClientLevel level) {
        Map<BlockPos, BlockPos> selected = new LinkedHashMap<>();
        CHANGES.forEach((part, change) -> {
            if (change.before == change.after || !level.hasChunkAt(part)) return;
            BlockPos root = CropTraits.isPlant(change.before) ? change.source.root()
                    : PlantStructure.root(level, part, change.after);
            BlockPos other = selected.get(root);
            Change previous = CHANGES.get(other);
            if (previous == null || priority(change.before, change.after, part.equals(root))
                    > priority(previous.before, previous.after, other.equals(root))) selected.put(root, part);
        });
        return selected;
    }
    public static void tick(Minecraft minecraft) {
        ensureLevel(minecraft.level);
        //#if 26.2
        //| while (OPEN_CONFIG.consumeClick()) if (minecraft.gui.screen() == null) minecraft.gui.setScreen(new HarvestConfigScreen(null));
        //#else
        while (OPEN_CONFIG.consumeClick()) if (minecraft.screen == null) minecraft.setScreen(new HarvestConfigScreen(null));
        //#endif
        if (minecraft.level == null || minecraft.isPaused()) return;
        clock++;
        HarvestParticles.tick();
        CropRenderer.tick(minecraft);
        PlantAnimations.tick(clock);
        if (!config.enabled) {
            CHANGES.clear(); OBSERVED.clear(); BONE_MEAL.clear(); GREW.clear();
            HARVESTS.clear(); SCHEDULED.clear(); HarvestParticles.clear(); return;
        }
        BONE_MEAL.entrySet().removeIf(entry -> clock - entry.getValue() > 4);
        GREW.entrySet().removeIf(entry -> clock - entry.getValue() > 4);
        OBSERVED.entrySet().removeIf(entry -> clock - entry.getValue().tick > 40);
        eventDensity = Math.max(1, CHANGES.size() / 4);
        int phase = 0;
        for (var entry : events(minecraft.level).entrySet()) {
            BlockPos pos = entry.getKey();
            BlockPos changedPos = entry.getValue();
            Change change = CHANGES.get(changedPos);
            BlockState before = change.before;
            BlockState after = change.after;
            if (stemTransition(before, after)) {
                stemEffect(minecraft.level, pos, after, before.getBlock() instanceof AttachedStemBlock);
                continue;
            }
            boolean fruitHarvest = CropTraits.isFruit(before) && CropTraits.harvested(before, after);
            boolean attachedFruit = PlantStructure.hasAttachedStem(minecraft.level, changedPos);
            if (fruitHarvest || CropTraits.isFruit(after) && !CropTraits.isFruit(before)
                    || attachedFruit && (before.isAir() || after.isAir()))
                fruitNeighbours(minecraft.level, changedPos, fruitHarvest || after.isAir());
            int height = change.source.height();
            HarvestTracker.Result harvest = HARVESTS.change(changedPos, pos, before, after, clock, height);
            if (harvest != null) {
                pos = harvest.root();
                if (harvest.type() == EffectType.RIGHT_CLICK_HARVEST && config.harvesting) {
                    long start = clock + (CHANGES.size() > 4 ? phase++ % 3 : 0);
                    PlantAnimations.harvest(pos, start);
                    if (config.rightClickHarvestParticles && (SCHEDULED.size() < MAX_PENDING || SCHEDULED.containsKey(pos)))
                        SCHEDULED.put(pos, new Scheduled(changedPos, harvest.texture(), harvest.type(), start + 2, eventDensity, harvest.height()));
                } else if (harvest.type() == EffectType.HARVESTING && config.harvesting)
                    emit(minecraft.level, pos, harvest.texture(), EffectType.HARVESTING, harvest.height());
                continue;
            }
            if (config.harvesting && CropTraits.harvested(before, after)) {
                if (pos.equals(changedPos)) PlantAnimations.remove(pos);
                else PlantAnimations.start(pos, EffectType.HARVESTING, clock);
                emit(minecraft.level, pos, before, EffectType.HARVESTING, height);
            } else if (config.tilling && after.getBlock() instanceof FarmBlock && !(before.getBlock() instanceof FarmBlock)) {
                emit(minecraft.level, pos, before, EffectType.TILLING);
            } else if (pos.equals(changedPos) && config.planting && (before.isAir() || before.canBeReplaced()) && CropTraits.isPlant(after)
                    && !CropTraits.isPlant(before) && !CropTraits.isUpperHalf(after)) {
                PlantAnimations.start(pos, EffectType.PLANTING, clock);
                BlockState soil = minecraft.level.getBlockState(pos.below());
                if (soil.isAir() || CropTraits.isPlant(soil)) soil = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
                emit(minecraft.level, pos, soil, EffectType.PLANTING);
            } else if (CropTraits.grew(before, after)
                    || !pos.equals(changedPos) && before.isAir() && CropTraits.isPlant(after)) {
                EffectType type = BONE_MEAL.remove(pos) != null && config.boneMeal ? EffectType.BONE_MEAL : EffectType.GROWTH;
                if (type == EffectType.GROWTH && GREW.size() < MAX_PENDING) GREW.put(pos, clock);
                PlantAnimations.start(pos, type, type == EffectType.GROWTH ? clock + 4 : clock);
                if (type == EffectType.BONE_MEAL) emit(minecraft.level, pos, after, type);
                else if (config.growth && SCHEDULED.size() < MAX_PENDING)
                    SCHEDULED.put(pos, new Scheduled(changedPos, after, type, clock + 4, eventDensity, 1));
            }
        }
        CHANGES.clear();
        for (HarvestTracker.Result expired : HARVESTS.tick(clock)) {
            if (config.harvesting && minecraft.level.hasChunkAt(expired.root()))
                emit(minecraft.level, expired.root(), expired.texture(), EffectType.HARVESTING, expired.height());
        }
        SCHEDULED.entrySet().removeIf(entry -> {
            Scheduled scheduled = entry.getValue();
            if (clock < scheduled.tick) return false;
            boolean growth = scheduled.type == EffectType.GROWTH;
            if (minecraft.level.hasChunkAt(entry.getKey()) && (growth ? config.growth
                    && minecraft.level.getBlockState(scheduled.part) == scheduled.texture
                    : config.harvesting && config.rightClickHarvestParticles
                    && CropTraits.replanted(scheduled.texture, minecraft.level.getBlockState(scheduled.part)))) {
                eventDensity = scheduled.density;
                emit(minecraft.level, entry.getKey(), scheduled.texture, scheduled.type, scheduled.height);
            }
            return true;
        });
        eventDensity = 1;
    }
    public static void windParticle(ClientLevel level, BlockPos pos, BlockState state) {
        emit(level, pos, state, EffectType.WIND);
    }
    private static boolean stemTransition(BlockState before, BlockState after) {
        return before.getBlock() != after.getBlock() && CropTraits.isStem(before) && CropTraits.isStem(after);
    }
    private static void stemEffect(ClientLevel level, BlockPos pos, BlockState stem, boolean harvest) {
        if (harvest ? !config.harvesting : !config.growth) return;
        if (harvest) PlantAnimations.start(pos, EffectType.HARVESTING, clock);
        else PlantAnimations.start(pos, EffectType.GROWTH, clock);
        emit(level, pos, stem, harvest ? EffectType.HARVESTING : EffectType.GROWTH);
    }
    private static void fruitNeighbours(ClientLevel level, BlockPos fruit, boolean harvest) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pos = fruit.relative(direction);
            if (!level.hasChunkAt(pos) || CHANGES.containsKey(pos)) continue;
            BlockState stem = level.getBlockState(pos);
            if (!CropTraits.isStem(stem)) continue;
            if (stem.hasProperty(AttachedStemBlock.FACING)
                    && stem.getValue(AttachedStemBlock.FACING) != direction.getOpposite()) continue;
            stemEffect(level, pos, stem, harvest);
        }
    }
    private static void emit(ClientLevel level, BlockPos pos, BlockState texture, EffectType type) {
        emit(level, pos, texture, type, 1);
    }
    private static void emit(ClientLevel level, BlockPos pos, BlockState texture, EffectType type, int height) {
        if (!accepts(level, pos) || !level.hasChunkAt(pos) || config.particleIntensity <= 0) return;
        if (type == EffectType.PLANTING && !config.plantingDustParticles && !config.plantingDirtParticles) return;
        int requested = switch (type) {
            case WIND -> 1;
            case GROWTH -> 3;
            case BONE_MEAL -> Math.min(6, config.intensity.particles);
            case PLANTING -> config.intensity.particles + 3;
            case RIGHT_CLICK_HARVEST -> config.intensity.particles * 2;
            case HARVESTING -> config.intensity.particles * 2 + 2;
            default -> config.intensity.particles;
        };
        if (type == EffectType.PLANTING && (!config.plantingDustParticles || !config.plantingDirtParticles))
            requested = Math.max(1, (int) Math.round(requested * (config.plantingDustParticles ? 0.56 : 0.44)));
        requested = (int) Math.round(requested * config.particleIntensity);
        requested = Math.max(0, (int) Math.ceil(requested / Math.sqrt(eventDensity)));
        if (requested <= 0) return;
        if (config.performanceMode) requested = Math.max(1, requested / 2);
        switch (Minecraft.getInstance().options.particles().get()) {
            case MINIMAL -> { return; }
            case DECREASED -> requested = Math.max(1, requested / 2);
            default -> { }
        }
        requested = Math.min(requested, Math.min(config.maxParticlesPerEvent,
                Math.max(0, config.maxActiveParticles - HarvestParticles.activeCount())));
        if (requested <= 0) return;
        int count = budget.claim(clock, pos.asLong(), type, requested, config.intensity, config.maxActiveEffects);
        // Bound occlusion queries by the same burst budget as particle creation.
        BlockPos origin = type == EffectType.PLANTING || type == EffectType.TILLING ? pos
                : PlantStructure.particleOrigin(level, pos, texture, height);
        if (count > 0 && visible(level, origin)) HarvestParticles.spawn(level, pos, texture, type, count, origin);
    }
    private static boolean visible(ClientLevel level, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 target = Vec3.atCenterOf(pos);
        var hit = level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }
}

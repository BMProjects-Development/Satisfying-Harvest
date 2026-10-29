package org.bmp.satisfying_harvest.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.satisfying_harvest.Constants;
import org.bmp.satisfying_harvest.config.HarvestConfig;
import org.lwjgl.glfw.GLFW;

public final class HarvestClient {
    public static final KeyMapping OPEN_CONFIG = new KeyMapping("key.satisfyingharvest.config", GLFW.GLFW_KEY_F8, "key.categories.satisfyingharvest");
    private static final int MAX_PENDING = 512;
    private static final Map<BlockPos, Change> CHANGES = new LinkedHashMap<>();
    private static final Map<BlockPos, Change> OBSERVED = new LinkedHashMap<>();
    private static final Map<BlockPos, Long> BONE_MEAL = new LinkedHashMap<>();
    private static final Map<BlockPos, Long> GREW = new LinkedHashMap<>();
    private static HarvestConfig config = new HarvestConfig();
    private static Path configPath;
    private static ClientLevel activeLevel;
    private static EffectBudget budget = new EffectBudget();
    private static long clock;
    private record Change(BlockState before, BlockState after, long tick) {}
    private HarvestClient() {}
    public static void init(Path directory) {
        configPath = directory.resolve(Constants.MOD_ID + ".properties");
        reload();
        Constants.LOG.info("Satisfying Harvest client animations ready");
    }
    public static HarvestConfig config() { return config; }
    public static long clock() { return clock; }
    public static void reload() {
        try { config = HarvestConfig.load(configPath); }
        catch (IOException | IllegalArgumentException exception) {
            Constants.LOG.warn("Could not read {}; using default effects", configPath, exception);
            config = new HarvestConfig();
        }
    }
    public static void save() {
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
        if (before == null || before == after || !accepts(level, pos) || !relevant(before, after)) return;
        ensureLevel(level);
        if (OBSERVED.size() >= MAX_PENDING && !OBSERVED.containsKey(pos)) return;
        Change previous = OBSERVED.get(pos);
        OBSERVED.put(pos.immutable(), new Change(previous == null ? before : previous.before, after, clock));
    }
    private static boolean relevant(BlockState before, BlockState after) {
        return CropTraits.isPlant(before) || CropTraits.isPlant(after) || after.getBlock() instanceof FarmBlock;
    }
    /** Called for both single-block and section-update server packets, including prediction acknowledgements. */
    public static void serverBlockChanged(ClientLevel level, BlockPos pos, BlockState after) {
        if (!accepts(level, pos)) return;
        ensureLevel(level);
        Change observed = OBSERVED.get(pos);
        BlockState before = observed == null ? level.getBlockState(pos) : observed.before;
        if (before == after || !relevant(before, after) || CHANGES.size() >= MAX_PENDING && !CHANGES.containsKey(pos)) return;
        Change previous = CHANGES.get(pos);
        CHANGES.put(pos.immutable(), new Change(previous == null ? before : previous.before, after, clock));
    }
    public static void verified(BlockPos pos) { OBSERVED.remove(pos); }
    public static void boneMeal(ClientLevel level, BlockPos pos) {
        if (!config.boneMeal || !accepts(level, pos)) return;
        ensureLevel(level);
        if (BONE_MEAL.size() >= MAX_PENDING && !BONE_MEAL.containsKey(pos)) return;
        Long grew = GREW.remove(pos);
        if (grew != null && clock - grew <= 4) {
            PlantAnimations.start(pos, EffectType.BONE_MEAL, clock);
            emit(level, pos, level.getBlockState(pos), EffectType.BONE_MEAL);
        } else BONE_MEAL.put(pos.immutable(), clock);
    }
    private static void ensureLevel(ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        CHANGES.clear(); OBSERVED.clear(); BONE_MEAL.clear(); GREW.clear();
        PlantAnimations.clear(); CropRenderer.reset();
        budget = new EffectBudget(); clock = 0;
    }
    public static void tick(Minecraft minecraft) {
        ensureLevel(minecraft.level);
        while (OPEN_CONFIG.consumeClick()) if (minecraft.screen == null) minecraft.setScreen(new HarvestConfigScreen(null));
        if (minecraft.level == null || minecraft.isPaused()) return;
        clock++;
        CropRenderer.tick(minecraft);
        PlantAnimations.tick(clock);
        if (!config.enabled) { CHANGES.clear(); OBSERVED.clear(); BONE_MEAL.clear(); GREW.clear(); return; }
        BONE_MEAL.entrySet().removeIf(entry -> clock - entry.getValue() > 4);
        GREW.entrySet().removeIf(entry -> clock - entry.getValue() > 4);
        OBSERVED.entrySet().removeIf(entry -> clock - entry.getValue().tick > 40);
        for (Map.Entry<BlockPos, Change> entry : CHANGES.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState before = entry.getValue().before;
            BlockState after = entry.getValue().after;
            if (before == after || !minecraft.level.hasChunkAt(pos)) continue;
            if (config.harvesting && CropTraits.harvested(before, after)) {
                PlantAnimations.remove(pos);
                if (config.harvestAnimation) emit(minecraft.level, pos, before, EffectType.HARVESTING);
            } else if (config.tilling && after.getBlock() instanceof FarmBlock && !(before.getBlock() instanceof FarmBlock)) {
                emit(minecraft.level, pos, before, EffectType.TILLING);
            } else if (config.planting && (before.isAir() || before.canBeReplaced()) && CropTraits.isPlant(after)
                    && !CropTraits.isPlant(before) && !CropTraits.isUpperHalf(after)) {
                PlantAnimations.start(pos, EffectType.PLANTING, clock);
                BlockState soil = minecraft.level.getBlockState(pos.below());
                if (soil.isAir() || CropTraits.isPlant(soil)) soil = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
                emit(minecraft.level, pos, soil, EffectType.PLANTING);
            } else if (CropTraits.grew(before, after)) {
                EffectType type = BONE_MEAL.remove(pos) != null && config.boneMeal ? EffectType.BONE_MEAL : EffectType.GROWTH;
                if (type == EffectType.GROWTH && GREW.size() < MAX_PENDING) GREW.put(pos, clock);
                PlantAnimations.start(pos, type, clock);
                if (type == EffectType.BONE_MEAL || config.growth) emit(minecraft.level, pos, after, type);
            }
        }
        CHANGES.clear();
    }
    public static void windParticle(ClientLevel level, BlockPos pos, BlockState state) {
        emit(level, pos, state, EffectType.WIND);
    }
    private static void emit(ClientLevel level, BlockPos pos, BlockState texture, EffectType type) {
        if (!accepts(level, pos) || config.particleIntensity <= 0) return;
        int requested = type == EffectType.WIND ? 1 : type == EffectType.GROWTH ? 2 : Math.min(6, config.intensity.particles);
        requested = (int) Math.round(requested * config.particleIntensity);
        if (requested <= 0) return;
        if (config.performanceMode) requested = Math.max(1, requested / 2);
        switch (Minecraft.getInstance().options.particles().get()) {
            case MINIMAL -> { return; }
            case DECREASED -> requested /= 2;
            default -> { }
        }
        int count = budget.claim(clock, pos.asLong(), type, requested, config.intensity, config.maxActiveEffects);
        HarvestParticles.spawn(level, pos, texture, type, count);
    }
}

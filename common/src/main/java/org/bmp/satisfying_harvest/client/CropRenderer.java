package org.bmp.satisfying_harvest.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bmp.satisfying_harvest.config.HarvestConfig;

/** Ownership travels with a completed chunk mesh, never with a pending build. */
public final class CropRenderer {
    public record Settings(Object world, int x, int y, int z, double radius, int limit, boolean enabled) {}
    public record Batch(Settings settings, List<Crop> crops) {}
    private record Section(Object owner, Batch batch, AABB bounds, Set<Long> positions) {}
    private static final Map<Long, Section> SECTIONS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Collector> BUILD = new ThreadLocal<>();
    private static volatile Settings settings = new Settings(null, 0, 0, 0, 24, 128, false);
    private static long particleCursor;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final class Collector {
        final Settings settings;
        final List<Crop> crops = new ArrayList<>();
        BlockPos currentPosition;
        Collector(Settings settings) { this.settings = settings; }
    }
    public static final class Crop {
        public final BlockPos position;
        public final BlockState state;
        private final BakedModel model;
        private List<BakedQuad> quads;
        private int light;
        private long lightTick = Long.MIN_VALUE;
        private Crop replacement;
        private BlockPos root;
        private int height = 1;
        private boolean complete;
        private long structureTick = Long.MIN_VALUE;
        Crop(BlockPos position, BlockState state, BakedModel model) {
            this.position = position.immutable(); this.state = state; this.model = model;
        }
        Crop live(BlockState current, Function<BlockState, BakedModel> models) {
            if (!CropTraits.dynamic(current)) return null;
            if (current == state) return this;
            if (replacement == null || replacement.state != current)
                replacement = new Crop(position, current, models.apply(current));
            return replacement;
        }
        List<BakedQuad> quads() {
            if (quads == null) {
                List<BakedQuad> result = new ArrayList<>();
                RandomSource random = RandomSource.create(state.getSeed(position));
                result.addAll(model.getQuads(state, null, random));
                for (Direction direction : DIRECTIONS) {
                    random.setSeed(state.getSeed(position));
                    result.addAll(model.getQuads(state, direction, random));
                }
                quads = List.copyOf(result);
            }
            return quads;
        }
    }
    private CropRenderer() {}
    public static void beginBuild() { beginBuild(settings); }
    static void beginBuild(Settings snapshot) {
        if (snapshot.enabled) BUILD.set(new Collector(snapshot));
        else BUILD.remove();
    }
    public static Batch batch() {
        Collector collector = BUILD.get();
        return collector == null ? null : new Batch(collector.settings, List.copyOf(collector.crops));
    }
    public static void endBuild() { BUILD.remove(); }
    public static void buildingPosition(BlockPos position) {
        Collector collector = BUILD.get();
        if (collector != null) collector.currentPosition = position;
    }
    public static boolean captureCurrent(BlockState state, net.minecraft.client.renderer.block.BlockRenderDispatcher dispatcher) {
        Collector collector = BUILD.get();
        return collector != null && collector.currentPosition != null && CropTraits.dynamic(state)
                && capture(state, collector.currentPosition, dispatcher.getBlockModel(state));
    }
    public static boolean capture(BlockState state, BlockPos position, BakedModel model) {
        Collector collector = BUILD.get();
        if (collector == null || !collector.settings.enabled || collector.crops.size() >= collector.settings.limit
                || !CropTraits.dynamic(state) || model != null && model.isCustomRenderer()) return false;
        Settings s = collector.settings;
        if (Math.abs(SectionPos.blockToSectionCoord(position.getX()) - s.x) > 1
                || Math.abs(SectionPos.blockToSectionCoord(position.getY()) - s.y) > 1
                || Math.abs(SectionPos.blockToSectionCoord(position.getZ()) - s.z) > 1) return false;
        double dx = position.getX() + 0.5 - (s.x * 16 + 8);
        double dy = position.getY() + 0.5 - (s.y * 16 + 8);
        double dz = position.getZ() + 0.5 - (s.z * 16 + 8);
        // The extra section margin prevents frequent ownership changes while walking.
        if (dx * dx + dy * dy + dz * dz > (s.radius + 12) * (s.radius + 12)) return false;
        collector.crops.add(new Crop(position, state, model));
        return true;
    }
    public static void publish(Object owner, BlockPos origin, Batch batch) {
        long key = SectionPos.asLong(origin);
        if (batch == null || batch.crops.isEmpty()) { remove(owner, origin); return; }
        if (batch.settings.world != settings.world || settings.world == null) return;
        SECTIONS.put(key, new Section(owner, batch, new AABB(origin).expandTowards(15, 15, 15).inflate(3.3),
                batch.crops.stream().map(crop -> crop.position.asLong()).collect(Collectors.toUnmodifiableSet())));
    }
    public static void remove(Object owner, BlockPos origin) {
        SECTIONS.computeIfPresent(SectionPos.asLong(origin), (key, section) -> section.owner == owner ? null : section);
    }
    public static void reset() {
        settings = new Settings(null, 0, 0, 0, 24, 128, false);
        SECTIONS.clear(); particleCursor = 0;
    }
    public static int managedCropCount() {
        return SECTIONS.values().stream().mapToInt(section -> section.batch.crops.size()).sum();
    }
    private static boolean ownsPlant(BlockPos root, int height) {
        for (int i = 0; i < height; i++) {
            BlockPos pos = root.above(i);
            Section section = SECTIONS.get(SectionPos.asLong(pos));
            if (section == null || !section.positions.contains(pos.asLong())) return false;
        }
        return true;
    }
    public static void tick(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) return;
        HarvestConfig c = HarvestClient.config();
        SECTIONS.entrySet().removeIf(entry -> !minecraft.level.hasChunk(
                SectionPos.x(entry.getKey()), SectionPos.z(entry.getKey())));
        BlockPos pos = minecraft.player.blockPosition();
        Settings next = new Settings(minecraft.level, pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4,
                c.animationDistance, c.performanceMode ? 64 : 128,
                c.enabled && (c.plantingAnimation && c.planting || c.growthAnimation && (c.growth || c.boneMeal)
                        || c.harvesting && c.rightClickHarvestAnimation || c.matureCropSway && c.windStrength > 0));
        Settings previous = settings;
        if (!next.equals(previous)) {
            settings = next;
            if (previous.world == next.world) dirty(minecraft, previous);
            dirty(minecraft, next);
        }
        if (c.enabled && c.matureCropParticles && c.matureCropWindParticles && c.particleIntensity > 0 && c.windStrength > 0
                && HarvestClient.clock() % (c.performanceMode ? 8 : 4) == 0 && !SECTIONS.isEmpty()) {
            // One candidate per interval for the entire field, sharing the burst budget.
            int candidate = (int) (particleCursor++ % SECTIONS.size());
            for (Section section : SECTIONS.values()) {
                if (candidate-- != 0) continue;
                List<Crop> crops = section.batch.crops;
                Crop crop = crops.get((int) (particleCursor % crops.size()));
                if (CropTraits.sways(crop.state) && minecraft.level.hasChunkAt(crop.position)
                        && minecraft.level.getBlockState(crop.position) == crop.state) {
                    HarvestClient.windParticle(minecraft.level, crop.position, crop.state);
                }
                break;
            }
        }
    }
    private static void dirty(Minecraft minecraft, Settings s) {
        if (s.world == null) return;
        for (int x = s.x - 1; x <= s.x + 1; x++)
            for (int y = s.y - 1; y <= s.y + 1; y++)
                for (int z = s.z - 1; z <= s.z + 1; z++)
                    minecraft.levelRenderer.setSectionDirty(x, y, z);
    }
    public static void render(Camera camera, Frustum frustum, MultiBufferSource buffers, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || settings.world != level || SECTIONS.isEmpty()) return;
        Vec3 eye = camera.getPosition();
        HarvestConfig c = HarvestClient.config();
        double time = (HarvestClient.clock() + partialTick) / 20.0;
        VertexConsumer consumer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        Function<BlockState, BakedModel> models = minecraft.getBlockRenderer()::getBlockModel;
        for (Section section : SECTIONS.values()) {
            if (!frustum.isVisible(section.bounds) || !level.hasChunkAt(BlockPos.containing(section.bounds.minX, section.bounds.minY, section.bounds.minZ))) continue;
            for (Crop crop : section.batch.crops) {
                BlockPos pos = crop.position;
                BlockState current = level.getBlockState(pos);
                // Ownership belongs to the uploaded mesh position. Draw its live state even
                // while a replacement mesh is pending; never resurrect the harvested model.
                Crop drawn = crop.live(current, models);
                if (drawn == null) continue;
                if (drawn.model.isCustomRenderer()) continue;
                if (drawn.structureTick != HarvestClient.clock()) {
                    drawn.root = PlantStructure.root(level, pos, current);
                    drawn.height = PlantStructure.height(level, drawn.root, current);
                    // Capacity limits and independent section uploads must never split
                    // a moving lower half from an upper half still in static terrain.
                    drawn.complete = ownsPlant(drawn.root, drawn.height);
                    drawn.structureTick = HarvestClient.clock();
                }
                BlockPos root = drawn.root;
                BlockState baseState = root.equals(pos) ? current : level.getBlockState(root);
                boolean nearby = drawn.complete && root.distToCenterSqr(eye) <= c.animationDistance * c.animationDistance;
                double wind = nearby && c.enabled && c.matureCropSway && CropTraits.sways(baseState)
                        ? AnimationMath.wind(time, root.getX(), root.getZ(), c.windStrength, c.windSpeed) : 0;
                double scale = nearby ? PlantAnimations.scale(root.asLong(), HarvestClient.clock() + partialTick) : 1;
                double settle = nearby ? PlantAnimations.sway(root.asLong(), HarvestClient.clock() + partialTick) : 0;
                if (crop.lightTick != HarvestClient.clock()) {
                    crop.light = LevelRenderer.getLightColor(level, current, pos);
                    crop.lightTick = HarvestClient.clock();
                }
                Vec3 offset = current.getOffset(level, pos);
                for (BakedQuad quad : drawn.quads()) {
                    int tint = quad.isTinted() ? minecraft.getBlockColors().getColor(current, level, pos, quad.getTintIndex()) : 0xFFFFFF;
                    int[] vertices = quad.getVertices();
                    Direction normal = quad.getDirection();
                    float shade = level.getShade(normal, quad.isShade());
                    for (int v = 0; v < 4; v++) {
                        int base = v * 8;
                        float x = Float.intBitsToFloat(vertices[base]);
                        float y = Float.intBitsToFloat(vertices[base + 1]);
                        float z = Float.intBitsToFloat(vertices[base + 2]);
                        double height = pos.getY() - root.getY() + y;
                        double bend = AnimationMath.bend(height, wind + settle) / drawn.height;
                        float px = (float) (pos.getX() + x + offset.x + bend - eye.x);
                        float py = (float) (root.getY() + height * scale + offset.y - eye.y);
                        float pz = (float) (pos.getZ() + z + offset.z + bend * 0.55 - eye.z);
                        // The dynamic block pass already supplies the camera matrix (also with Iris).
                        consumer.addVertex(px, py, pz)
                                .setColor((int) (((tint >> 16) & 255) * shade), (int) (((tint >> 8) & 255) * shade), (int) ((tint & 255) * shade), 255)
                                .setUv(Float.intBitsToFloat(vertices[base + 4]), Float.intBitsToFloat(vertices[base + 5]))
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(crop.light)
                                .setNormal(normal.getStepX(), normal.getStepY(), normal.getStepZ());
                    }
                }
            }
        }
    }
}

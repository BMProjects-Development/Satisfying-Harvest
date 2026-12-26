package org.bmp.satisfying_harvest.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
//#if 26.1
//| import net.minecraft.client.resources.model.geometry.BakedQuad;
//| import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
//| import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
//#else
import net.minecraft.client.renderer.block.model.BakedQuad;
//#if 1.21.5
//| import net.minecraft.client.renderer.block.model.BlockStateModel;
//#else
import net.minecraft.client.resources.model.BakedModel;
//#endif
//#endif
import net.minecraft.client.renderer.culling.Frustum;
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
            // A tag reload may revoke eligibility before the replacement terrain is uploaded.
            if (current == state) return this;
            if (!CropTraits.dynamic(current)) return null;
            if (replacement == null || replacement.state != current)
                replacement = new Crop(position, current, models.apply(current));
            return replacement;
        }
        List<BakedQuad> quads() {
            if (quads == null) {
                List<BakedQuad> result = new ArrayList<>();
                RandomSource random = RandomSource.create(state.getSeed(position));
                //#if 1.21.5
                //#if 26.1
                //| var parts = new ArrayList<BlockStateModelPart>();
                //| model.collectParts(random, parts);
                //#else
                //| var parts = model.collectParts(random);
                //#endif
                //| for (var part : parts) {
                    //| result.addAll(part.getQuads(null));
                    //| for (Direction direction : DIRECTIONS) result.addAll(part.getQuads(direction));
                //| }
                //#else
                result.addAll(model.getQuads(state, null, random));
                for (Direction direction : DIRECTIONS) {
                    random.setSeed(state.getSeed(position));
                    result.addAll(model.getQuads(state, direction, random));
                }
                //#endif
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
    //#if 26.1
    //| public static boolean captureCurrent(BlockState state, net.minecraft.client.renderer.block.BlockStateModelSet dispatcher) {
    //#else
    public static boolean captureCurrent(BlockState state, net.minecraft.client.renderer.block.BlockRenderDispatcher dispatcher) {
    //#endif
        Collector collector = BUILD.get();
        return collector != null && collector.currentPosition != null && CropTraits.dynamic(state)
                //#if 26.1
                //| && capture(state, collector.currentPosition, dispatcher.get(state));
                //#else
                && capture(state, collector.currentPosition, dispatcher.getBlockModel(state));
                //#endif
    }
    private static boolean custom(BakedModel model) {
        if (model == null) return true;
        //#if 1.21.4
        //| return false; // Item renderers are separate from block state models.
        //#else
        return model.isCustomRenderer();
        //#endif
    }
    public static boolean capture(BlockState state, BlockPos position, BakedModel model) {
        Collector collector = BUILD.get();
        if (collector == null || !eligible(collector.settings, collector.crops.size(), state, position) || custom(model)) return false;
        Crop crop = new Crop(position, state, model);
        // A renderer-specific model may supply no vanilla quads or require extra model data.
        // Keep terrain ownership unless we can actually draw it.
        if (!drawable(crop)) return false;
        collector.crops.add(crop);
        return true;
    }
    static boolean eligible(Settings s, int count, BlockState state, BlockPos position) {
        if (!s.enabled || count >= s.limit || !CropTraits.dynamic(state)) return false;
        if (Math.abs(SectionPos.blockToSectionCoord(position.getX()) - s.x) > 1
                || Math.abs(SectionPos.blockToSectionCoord(position.getY()) - s.y) > 1
                || Math.abs(SectionPos.blockToSectionCoord(position.getZ()) - s.z) > 1) return false;
        double dx = position.getX() + 0.5 - (s.x * 16 + 8);
        double dy = position.getY() + 0.5 - (s.y * 16 + 8);
        double dz = position.getZ() + 0.5 - (s.z * 16 + 8);
        // The extra section margin prevents frequent ownership changes while walking.
        return dx * dx + dy * dy + dz * dz <= (s.radius + 12) * (s.radius + 12);
    }
    private static boolean drawable(Crop crop) {
        try {
            return !crop.quads().isEmpty();
        } catch (RuntimeException unsupported) {
            crop.quads = List.of();
            return false;
        }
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
    public static void refresh() {
        if (settings.world != null && settings.world == Minecraft.getInstance().level)
            dirty(Minecraft.getInstance(), settings);
    }
    static boolean needsGeometry(HarvestConfig c) {
        return c.enabled && (c.plantingAnimation && c.planting || c.growthAnimation && (c.growth || c.boneMeal)
                || c.harvesting && (c.harvestAnimation || c.rightClickHarvestAnimation)
                || c.windStrength > 0 && (c.matureCropSway
                    || c.matureCropParticles && c.matureCropWindParticles && c.particleIntensity > 0));
    }
    public static void tick(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) return;
        HarvestConfig c = HarvestClient.config();
        SECTIONS.entrySet().removeIf(entry -> !minecraft.level.hasChunk(
                SectionPos.x(entry.getKey()), SectionPos.z(entry.getKey())));
        BlockPos pos = minecraft.player.blockPosition();
        Settings next = new Settings(minecraft.level, pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4,
                c.animationDistance, c.performanceMode ? 64 : 128,
                needsGeometry(c));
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
        //#if 26.2
        //| minecraft.level.setSectionRangeDirty(s.x - 1, s.y - 1, s.z - 1, s.x + 1, s.y + 1, s.z + 1);
        //#else
        for (int x = s.x - 1; x <= s.x + 1; x++)
            for (int y = s.y - 1; y <= s.y + 1; y++)
                for (int z = s.z - 1; z <= s.z + 1; z++)
                    minecraft.levelRenderer.setSectionDirty(x, y, z);
        //#endif
    }
    public static void render(Camera camera, Frustum frustum, CropVertices verticesOut, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || settings.world != level || SECTIONS.isEmpty()) return;
        Vec3 eye = camera.getPosition();
        HarvestConfig c = HarvestClient.config();
        double time = (HarvestClient.clock() + partialTick) / 20.0;
        //#if 26.1
        //| Function<BlockState, BakedModel> models = minecraft.getModelManager().getBlockStateModelSet()::get;
        //#else
        Function<BlockState, BakedModel> models = minecraft.getBlockRenderer()::getBlockModel;
        //#endif
        for (Section section : SECTIONS.values()) {
            if (!frustum.isVisible(section.bounds) || !level.hasChunkAt(section.batch.crops.getFirst().position)) continue;
            for (Crop crop : section.batch.crops) {
                BlockPos pos = crop.position;
                BlockState current = level.getBlockState(pos);
                // Ownership belongs to the uploaded mesh position. Draw its live state even
                // while a replacement mesh is pending; never resurrect the harvested model.
                Crop drawn = crop.live(current, models);
                if (drawn == null) continue;
                if (custom(drawn.model) || !drawable(drawn)) continue;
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
                boolean nearby = drawn.complete && CropTraits.dynamic(current)
                        && root.distToCenterSqr(eye) <= c.animationDistance * c.animationDistance;
                double wind = nearby && c.enabled && c.matureCropSway && CropTraits.sways(baseState)
                        ? AnimationMath.wind(time, root.getX(), root.getZ(), c.windStrength, c.windSpeed) : 0;
                double scale = nearby ? PlantAnimations.scale(root.asLong(), HarvestClient.clock() + partialTick) : 1;
                double settle = nearby ? PlantAnimations.sway(root.asLong(), HarvestClient.clock() + partialTick) : 0;
                if (crop.lightTick != HarvestClient.clock()) {
                    //#if 26.2
                    //| crop.light = net.minecraft.util.LightCoordsUtil.getLightCoords(level, pos);
                    //#elif 26.1
                    //| crop.light = net.minecraft.util.LightCoordsUtil.pack(
                        //| Math.max(current.getLightEmission(), level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos)),
                        //| level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos));
                    //#else
                    crop.light = LevelRenderer.getLightColor(level, pos);
                    //#endif
                    crop.lightTick = HarvestClient.clock();
                }
                //#if 1.21.2
                //| Vec3 offset = current.getOffset(pos);
                //#else
                Vec3 offset = current.getOffset(level, pos);
                //#endif
                for (BakedQuad quad : drawn.quads()) {
                    //#if 26.1
                    //| var material = quad.materialInfo();
                    //| var source = material.isTinted() ? minecraft.getBlockColors().getTintSource(current, material.tintIndex()) : null;
                    //| int tint = source == null ? 0xFFFFFF : source.colorInWorld(current, level, pos);
                    //| Direction normal = quad.direction();
                    //#if 26.3
                    //| Direction face = material.shadeDirectionOverride();
                    //| float shade = level.cardinalLighting().byFace(face == null ? normal : face);
                    //#else
                    //| float shade = material.shade() ? level.cardinalLighting().byFace(normal) : 1;
                    //#endif
                    //#elif 1.21.5
                    //| int tint = quad.isTinted() ? minecraft.getBlockColors().getColor(current, level, pos, quad.tintIndex()) : 0xFFFFFF;
                    //| Direction normal = quad.direction();
                    //| float shade = level.getShade(normal, quad.shade());
                    //#else
                    int tint = quad.isTinted() ? minecraft.getBlockColors().getColor(current, level, pos, quad.getTintIndex()) : 0xFFFFFF;
                    Direction normal = quad.getDirection();
                    float shade = level.getShade(normal, quad.isShade());
                    //#endif
                    int color = 0xFF000000 | (int) (((tint >> 16) & 255) * shade) << 16
                            | (int) (((tint >> 8) & 255) * shade) << 8 | (int) ((tint & 255) * shade);
                    for (int v = 0; v < 4; v++) {
                        //#if 1.21.11
                        //| var vertex = quad.position(v);
                        //| float x = vertex.x(), y = vertex.y(), z = vertex.z();
                        //| long uv = quad.packedUV(v);
                        //| float u = net.minecraft.client.model.geom.builders.UVPair.unpackU(uv);
                        //| float texV = net.minecraft.client.model.geom.builders.UVPair.unpackV(uv);
                        //#else
                        //#if 1.21.5
                        //| int[] vertices = quad.vertices();
                        //#else
                        int[] vertices = quad.getVertices();
                        //#endif
                        int base = v * 8;
                        float x = Float.intBitsToFloat(vertices[base]);
                        float y = Float.intBitsToFloat(vertices[base + 1]);
                        float z = Float.intBitsToFloat(vertices[base + 2]);
                        float u = Float.intBitsToFloat(vertices[base + 4]);
                        float texV = Float.intBitsToFloat(vertices[base + 5]);
                        //#endif
                        double height = pos.getY() - root.getY() + y;
                        double bend = AnimationMath.bend(height, wind + settle) / drawn.height;
                        float px = (float) (pos.getX() + x + offset.x + bend - eye.x);
                        float py = (float) (root.getY() + height * scale + offset.y - eye.y);
                        float pz = (float) (pos.getZ() + z + offset.z + bend * 0.55 - eye.z);
                        verticesOut.add(px, py, pz, color, u, texV, crop.light, normal);
                    }
                }
            }
        }
    }
}

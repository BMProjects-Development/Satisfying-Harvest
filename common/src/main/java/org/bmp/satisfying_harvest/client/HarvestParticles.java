package org.bmp.satisfying_harvest.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Uses the vanilla block atlas and terrain blending; no particle registrations or extra textures. */
public final class HarvestParticles {
    private static final List<Particle> ACTIVE = new ArrayList<>();
    private HarvestParticles() {}

    private static final class Fragment extends TerrainParticle {
        private final boolean wind;
        private final boolean crop;
        private final float cropU;
        private final double floor;
        Fragment(ClientLevel level, double x, double y, double z, BlockState state, BlockPos source,
                 boolean wind, double floor, float size) {
            super(level, x, y, z, 0, 0, 0, state, source);
            this.wind = wind; this.floor = floor;
            this.crop = CropTraits.isPlant(state);
            this.cropU = 0.30F + level.random.nextFloat() * 0.20F;
            gravity = wind ? 0 : 0.30F;
            friction = wind ? 0.98F : 0.90F;
            hasPhysics = false;
            quadSize = size * (float) HarvestClient.config().particleSizeMultiplier;
            // Keep the vanilla tint with gentler debris shading.
            rCol *= 1.3F; gCol *= 1.3F; bCol *= 1.3F;
        }
        @Override public void tick() {
            super.tick();
            if (y < floor) { setPos(x, floor, z); yd = 0; xd *= 0.7; zd *= 0.7; }
            if (wind) yd = 0.004 + 0.003 * Math.sin(age * 0.65);
            float t = (float) age / lifetime;
            alpha = Math.clamp((1 - t) / 0.5F, 0, 1);
        }
        @Override public float getQuadSize(float partialTick) {
            float t = Math.clamp((age + partialTick) / lifetime, 0, 1);
            return quadSize * (1 - 0.55F * t * t);
        }
        // Crossed crop sprites contain large transparent areas. Sample the leafy base.
        @Override protected float getU0() { return crop ? sprite.getU(cropU) : super.getU0(); }
        @Override protected float getU1() { return crop ? sprite.getU(cropU + 0.25F) : super.getU1(); }
        @Override protected float getV0() { return crop ? sprite.getV(0.75F) : super.getV0(); }
        @Override protected float getV1() { return crop ? sprite.getV(1) : super.getV1(); }
    }
    public static void tick() { ACTIVE.removeIf(p -> !p.isAlive()); }
    public static int activeCount() { return ACTIVE.size(); }
    public static void clear() { ACTIVE.forEach(Particle::remove); ACTIVE.clear(); }

    public static double soilSurface(ClientLevel level, BlockPos plant) {
        var shape = level.getBlockState(plant.below()).getCollisionShape(level, plant.below());
        return plant.getY() - 1 + (shape.isEmpty() ? 1 : shape.max(Direction.Axis.Y));
    }
    public static void spawn(ClientLevel level, BlockPos pos, BlockState texture, EffectType type, int count) {
        var c = HarvestClient.config();
        count = Math.min(count, Math.max(0, c.maxActiveParticles - ACTIVE.size()));
        RandomSource random = level.random;
        double surface = type == EffectType.TILLING ? pos.getY() + 1 : soilSurface(level, pos);
        int dustCount = type == EffectType.PLANTING && c.plantingDustParticles
                ? c.plantingDirtParticles ? Math.max(1, Math.round(count * 0.64F)) : count : 0;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * (i + random.nextDouble() * 0.5) / Math.max(1, count);
            double radius = 0.06 + random.nextDouble() * 0.17;
            double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
            double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;
            if (i < dustCount) {
                int color = texture.getMapColor(level, pos.below()).col;
                Vector3f tint = new Vector3f(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F);
                Particle p = Minecraft.getInstance().particleEngine.createParticle(
                        new DustParticleOptions(tint, (2.0F + random.nextFloat() * 0.6F) * (float) c.particleSizeMultiplier),
                        x, surface + 0.16, z, 0, 0, 0);
                if (p != null) {
                    p.setColor(tint.x * 1.15F, tint.y * 1.15F, tint.z * 1.15F);
                    p.setParticleSpeed(Math.cos(angle) * 0.04, 0.035 + random.nextDouble() * 0.025, Math.sin(angle) * 0.04);
                    p.setLifetime(7 + random.nextInt(4));
                    ACTIVE.add(p);
                }
                continue;
            }
            if (type == EffectType.BONE_MEAL) {
                // Preserve the existing bone-meal response and vanilla green sprite.
                Particle p = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.HAPPY_VILLAGER,
                        x, pos.getY() + 0.15 + 0.5 * i / Math.max(1, count), z, 0, 0, 0);
                if (p != null) {
                    p.setParticleSpeed(Math.cos(angle) * 0.025, 0.035, Math.sin(angle) * 0.025);
                    p.setLifetime(8 + random.nextInt(3)); p.scale(0.6F * (float) c.particleSizeMultiplier);
                    ACTIVE.add(p);
                }
                continue;
            }
            boolean wind = type == EffectType.WIND;
            boolean cut = type == EffectType.RIGHT_CLICK_HARVEST;
            boolean harvest = type == EffectType.HARVESTING || cut;
            boolean growth = type == EffectType.GROWTH;
            double y = wind ? pos.getY() + 0.65 + random.nextDouble() * 0.25
                    : harvest ? pos.getY() + 0.28 + random.nextDouble() * 0.30
                    : growth ? pos.getY() + 0.16 + random.nextDouble() * 0.35
                    : surface + 0.065;
            float size = wind || growth ? 0.04F + random.nextFloat() * 0.025F
                    : harvest && i % 4 == 0 ? 0.09F + random.nextFloat() * 0.025F
                    : 0.045F + random.nextFloat() * 0.025F;
            Fragment p = new Fragment(level, x, y, z, texture,
                    type == EffectType.PLANTING ? pos.below() : pos, wind, surface + 0.035, size);
            double speed = (harvest ? cut ? 0.055 : 0.10 : growth ? 0.015 : 0.055)
                    * (0.7 + random.nextDouble() * 0.6);
            p.setParticleSpeed(wind ? 0.045 * c.windStrength : Math.cos(angle) * speed,
                    wind ? 0.006 : (harvest ? cut ? 0.065 : 0.09 : growth ? 0.045 : 0.06)
                            + random.nextDouble() * 0.025,
                    wind ? 0.025 * c.windStrength : Math.sin(angle) * speed);
            p.setLifetime(wind ? 22 : harvest ? (cut ? 9 : 11) + random.nextInt(3) : 7 + random.nextInt(4));
            Minecraft.getInstance().particleEngine.add(p);
            ACTIVE.add(p);
        }
    }
}

package org.bmp.satisfying_harvest.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Vanilla atlas fragments with directed velocities, drag and a soft fading tail. */
public final class HarvestParticles {
    private HarvestParticles() {}
    private static final class Fragment extends TerrainParticle {
        Fragment(ClientLevel level, double x, double y, double z, BlockState state, BlockPos pos, boolean wind) {
            super(level, x, y, z, 0, 0, 0, state, pos);
            gravity = wind ? -0.006F : 0.32F;
            friction = wind ? 0.95F : 0.88F;
            hasPhysics = false;
        }
        @Override public void tick() {
            super.tick();
            float t = (float) age / lifetime;
            alpha = Math.clamp((1 - t) / 0.45F, 0, 1);
        }
        @Override public float getQuadSize(float partialTick) {
            float t = Math.clamp((age + partialTick) / lifetime, 0, 1);
            return quadSize * (1 - 0.45F * t * t);
        }
    }
    public static void spawn(ClientLevel level, BlockPos pos, BlockState texture, EffectType type, int count) {
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * (i + random.nextDouble() * 0.25) / Math.max(1, count);
            double radius = 0.1 + random.nextDouble() * 0.16;
            double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
            double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;
            if (type == EffectType.BONE_MEAL || type == EffectType.GROWTH) {
                double y = pos.getY() + 0.15 + 0.5 * i / Math.max(1, count);
                Particle p = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.HAPPY_VILLAGER, x, y, z, 0, 0, 0);
                if (p != null) {
                    p.setParticleSpeed(Math.cos(angle) * 0.025, 0.035, Math.sin(angle) * 0.025);
                    p.setLifetime(8 + random.nextInt(3)); p.scale(type == EffectType.GROWTH ? 0.45F : 0.6F);
                }
            } else {
                boolean wind = type == EffectType.WIND;
                boolean harvest = type == EffectType.HARVESTING;
                double y = pos.getY() + (wind ? 0.85 : type == EffectType.TILLING ? 0.96 : harvest ? 0.4 : 0.035);
                Fragment p = new Fragment(level, x, y, z, texture, pos, wind);
                double speed = harvest ? 0.075 : 0.035;
                p.setParticleSpeed(wind ? 0.035 * HarvestClient.config().windStrength : Math.cos(angle) * speed,
                        wind ? 0.008 + random.nextDouble() * 0.008 : (harvest ? 0.06 : 0.04) + random.nextDouble() * 0.025,
                        wind ? 0.019 * HarvestClient.config().windStrength : Math.sin(angle) * speed);
                p.scale(wind ? 0.22F : harvest ? 0.55F : 0.32F);
                p.setLifetime(wind ? 18 : harvest ? 6 + random.nextInt(4) : 7 + random.nextInt(3));
                Minecraft.getInstance().particleEngine.add(p);
            }
        }
    }
}

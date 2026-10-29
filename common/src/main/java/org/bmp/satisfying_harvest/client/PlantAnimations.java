package org.bmp.satisfying_harvest.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Only short event envelopes allocate state; wind is evaluated directly from time and position. */
public final class PlantAnimations {
    private record Animation(EffectType type, long start, int duration) {}
    private static final Map<Long, Animation> ACTIVE = new HashMap<>();
    private PlantAnimations() {}
    public static void start(BlockPos position, EffectType type, long clock) {
        var c = HarvestClient.config();
        boolean enabled = c.enabled && switch (type) {
            case PLANTING -> c.planting && c.plantingAnimation;
            case GROWTH -> c.growth && c.growthAnimation;
            case BONE_MEAL -> c.boneMeal && c.growthAnimation;
            default -> false;
        };
        long key = position.asLong();
        if (!enabled || ACTIVE.size() >= c.maxActiveEffects && !ACTIVE.containsKey(key)) return;
        Animation previous = ACTIVE.get(key);
        if (previous != null && clock - previous.start < 2 && previous.type == type) return;
        ACTIVE.put(key, new Animation(type, clock, type == EffectType.PLANTING ? 7 : type == EffectType.BONE_MEAL ? 9 : 8));
    }
    public static void tick(long clock) {
        if (!HarvestClient.config().enabled) { clear(); return; }
        ACTIVE.entrySet().removeIf(entry -> clock - entry.getValue().start >= entry.getValue().duration);
    }
    public static double scale(long position, double clock) {
        Animation a = ACTIVE.get(position);
        if (a == null || !enabled(a)) return 1;
        double t = (clock - a.start) / a.duration;
        return a.type == EffectType.PLANTING ? AnimationMath.planting(t) : AnimationMath.growth(t, a.type == EffectType.BONE_MEAL);
    }
    public static double sway(long position, double clock) {
        Animation a = ACTIVE.get(position);
        if (a == null || !enabled(a)) return 0;
        double t = Math.clamp((clock - a.start) / a.duration, 0, 1);
        return 0.045 * Math.sin(t * Math.PI * 3) * Math.sin(t * Math.PI) * (1 - t);
    }
    private static boolean enabled(Animation a) {
        var c = HarvestClient.config();
        return c.enabled && (a.type == EffectType.PLANTING ? c.planting && c.plantingAnimation
                : c.growthAnimation && (a.type == EffectType.BONE_MEAL ? c.boneMeal : c.growth));
    }
    public static void remove(BlockPos position) { ACTIVE.remove(position.asLong()); }
    public static void clear() { ACTIVE.clear(); }
    public static int size() { return ACTIVE.size(); }
}

package org.bmp.satisfying_harvest.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Only short event envelopes allocate state; wind is evaluated directly from time and position. */
public final class PlantAnimations {
    private record Animation(EffectType type, long start, int duration, BlockState cutState) {}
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
        ACTIVE.put(key, new Animation(type, clock, type == EffectType.PLANTING ? 7 : type == EffectType.BONE_MEAL ? 9 : 8, null));
    }
    public static void harvest(BlockPos position, BlockState mature, long start) {
        var c = HarvestClient.config();
        if (!c.enabled || !c.harvesting || !c.rightClickHarvestAnimation
                || ACTIVE.size() >= c.maxActiveEffects && !ACTIVE.containsKey(position.asLong())) return;
        ACTIVE.put(position.asLong(), new Animation(EffectType.RIGHT_CLICK_HARVEST, start, 7, mature));
    }
    public static BlockState visualState(long position, BlockState current, double clock) {
        Animation a = ACTIVE.get(position);
        return a != null && enabled(a) && a.cutState != null && clock - a.start < 2
                && CropTraits.replanted(a.cutState, current) ? a.cutState : current;
    }
    public static void tick(long clock) {
        if (!HarvestClient.config().enabled) { clear(); return; }
        ACTIVE.entrySet().removeIf(entry -> clock - entry.getValue().start >= entry.getValue().duration);
    }
    public static double scale(long position, double clock) {
        Animation a = ACTIVE.get(position);
        if (a == null || !enabled(a)) return 1;
        double t = (clock - a.start) / a.duration;
        if (a.type == EffectType.RIGHT_CLICK_HARVEST) return AnimationMath.harvestScale(t);
        return a.type == EffectType.PLANTING ? AnimationMath.planting(t) : AnimationMath.growth(t, a.type == EffectType.BONE_MEAL);
    }
    public static double sway(long position, double clock) {
        Animation a = ACTIVE.get(position);
        if (a == null || !enabled(a)) return 0;
        double t = Math.clamp((clock - a.start) / a.duration, 0, 1);
        if (a.type == EffectType.RIGHT_CLICK_HARVEST) return AnimationMath.harvestSway(t);
        return 0.045 * Math.sin(t * Math.PI * 3) * Math.sin(t * Math.PI) * (1 - t);
    }
    private static boolean enabled(Animation a) {
        var c = HarvestClient.config();
        return c.enabled && switch (a.type) {
            case PLANTING -> c.planting && c.plantingAnimation;
            case RIGHT_CLICK_HARVEST -> c.harvesting && c.rightClickHarvestAnimation;
            default -> c.growthAnimation && (a.type == EffectType.BONE_MEAL ? c.boneMeal : c.growth);
        };
    }
    public static void remove(BlockPos position) { ACTIVE.remove(position.asLong()); }
    public static void clear() { ACTIVE.clear(); }
    public static int size() { return ACTIVE.size(); }
}

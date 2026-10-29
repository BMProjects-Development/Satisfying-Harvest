package org.bmp.satisfying_harvest.client;

import java.util.HashMap;
import java.util.Map;
import org.bmp.satisfying_harvest.config.HarvestConfig.Intensity;

/** Bounds both burst load and sustained load, and suppresses prediction/packet echoes. */
public final class EffectBudget {
    private record Key(long position, EffectType type) {}
    private final Map<Key, Long> recent = new HashMap<>();
    private final Map<Key, Long> active = new HashMap<>();
    private long tick = Long.MIN_VALUE;
    private long windowStart = Long.MIN_VALUE;
    private int tickParticles;
    private int windowParticles;

    public int claim(long now, long position, EffectType type, int requested, Intensity intensity) {
        return claim(now, position, type, requested, intensity, Integer.MAX_VALUE);
    }

    public int claim(long now, long position, EffectType type, int requested, Intensity intensity, int maxActiveEffects) {
        if (tick != now) {
            if (now < tick) { recent.clear(); active.clear(); }
            tick = now;
            tickParticles = 0;
            recent.entrySet().removeIf(entry -> now - entry.getValue() >= 8);
            active.entrySet().removeIf(entry -> now >= entry.getValue());
        }
        if (windowStart == Long.MIN_VALUE || now < windowStart || now - windowStart >= 20) {
            windowStart = now;
            windowParticles = 0;
        }
        Key key = new Key(position, type == EffectType.GROWTH ? EffectType.BONE_MEAL : type);
        if (recent.containsKey(key) || active.size() >= maxActiveEffects) return 0;
        int allowed = Math.max(0, Math.min(requested, Math.min(intensity.perTick - tickParticles, intensity.perSecond - windowParticles)));
        if (allowed > 0) {
            recent.put(key, now);
            active.put(key, now + (type == EffectType.WIND ? 18 : 10));
            tickParticles += allowed;
            windowParticles += allowed;
        }
        return allowed;
    }
}

package org.bmp.satisfying_harvest.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Consumes confirmed transitions only. Input hints never count as a successful harvest. */
public final class HarvestTracker {
    private static final int LIMIT = 512;
    private static final int REPLANT_TICKS = 8;
    private final Map<BlockPos, Long> uses = new LinkedHashMap<>();
    private final Map<BlockPos, Removal> removals = new LinkedHashMap<>();
    private final Map<BlockPos, Long> completed = new LinkedHashMap<>();
    private record Removal(BlockState state, long tick) {}
    public record Result(BlockPos pos, BlockState texture, EffectType type) {}

    public void use(BlockPos pos, BlockState state, long now) {
        if (!CropTraits.isMature(state)) return;
        if (uses.size() >= 32) uses.remove(uses.keySet().iterator().next());
        uses.put(pos.immutable(), now);
    }
    public void attack() { uses.clear(); }

    /** A null result means the transition belongs to planting/growth or normal destruction. */
    public Result change(BlockPos pos, BlockState before, BlockState after, long now) {
        Long done = completed.get(pos);
        if (done != null && now - done < 8 && (CropTraits.harvested(before, after) || before.isAir()))
            return new Result(pos, before, null);
        Removal pending = removals.remove(pos);
        BlockState source = pending != null && now - pending.tick <= REPLANT_TICKS ? pending.state : before;
        if (CropTraits.replanted(source, after)) {
            if (completed.size() < LIMIT) completed.put(pos.immutable(), now);
            return new Result(pos, source, EffectType.RIGHT_CLICK_HARVEST);
        }
        if (pending != null) {
            // Repeated air packets retain the original deadline; a different block cancels it.
            if (after.isAir()) { removals.put(pos.immutable(), pending); return new Result(pos, source, null); }
            return new Result(pos, source, EffectType.HARVESTING);
        }
        if (after.isAir() && CropTraits.isMature(before) && nearbyUse(pos, now) && removals.size() < LIMIT) {
            removals.put(pos.immutable(), new Removal(before, now));
            return new Result(pos, before, null);
        }
        return null;
    }
    private boolean nearbyUse(BlockPos pos, long now) {
        // Area-harvesting mods can update neighbours without additional input callbacks.
        return uses.entrySet().stream().anyMatch(e -> now - e.getValue() <= 12
                && Math.abs(pos.getY() - e.getKey().getY()) <= 1 && pos.distSqr(e.getKey()) <= 64);
    }
    public List<Result> tick(long now) {
        uses.entrySet().removeIf(e -> now - e.getValue() > 12);
        completed.entrySet().removeIf(e -> now - e.getValue() >= 8);
        List<Result> expired = new ArrayList<>();
        removals.entrySet().removeIf(e -> {
            if (now - e.getValue().tick < REPLANT_TICKS) return false;
            expired.add(new Result(e.getKey(), e.getValue().state, EffectType.HARVESTING));
            return true;
        });
        return expired;
    }
    public void clear() { uses.clear(); removals.clear(); completed.clear(); }
}

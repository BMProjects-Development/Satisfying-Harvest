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
    private record Removal(BlockState state, long tick, int height, BlockPos root) {}
    public record Result(BlockPos pos, BlockPos root, BlockState texture, EffectType type, int height) {}

    public void use(BlockPos pos, BlockState state, long now) {
        if (!CropTraits.isMature(state)) return;
        if (uses.size() >= 32) uses.remove(uses.keySet().iterator().next());
        uses.put(pos.immutable(), now);
    }
    public void attack() { uses.clear(); }

    /** A null result means the transition belongs to planting/growth or normal destruction. */
    public Result change(BlockPos pos, BlockState before, BlockState after, long now) {
        return change(pos, before, after, now, 1);
    }
    public Result change(BlockPos pos, BlockState before, BlockState after, long now, int height) {
        return change(pos, pos, before, after, now, height);
    }
    public Result change(BlockPos pos, BlockPos root, BlockState before, BlockState after, long now, int height) {
        height = Math.clamp(height, 1, PlantStructure.MAX_HEIGHT);
        if (CropTraits.grew(before, after) || before.isAir() && CropTraits.isMature(after))
            completed.remove(pos);
        Long done = completed.get(pos);
        if (done != null && now - done < 8 && CropTraits.harvested(before, after))
            return new Result(pos, root, before, null, height);
        Removal pending = removals.remove(pos);
        BlockState source = pending != null && now - pending.tick <= REPLANT_TICKS ? pending.state : before;
        if (pending != null) {
            root = pending.root;
            height = Math.max(height, pending.height);
            pending = new Removal(pending.state, pending.tick, height, root);
        }
        if (CropTraits.replanted(source, after)) {
            if (completed.size() < LIMIT) completed.put(pos.immutable(), now);
            return new Result(pos, root, source, EffectType.RIGHT_CLICK_HARVEST, height);
        }
        if (pending != null) {
            // Repeated air packets retain the original deadline; a different block cancels it.
            if (after.isAir()) { removals.put(pos.immutable(), pending); return new Result(pos, root, source, null, height); }
            return new Result(pos, root, source, EffectType.HARVESTING, height);
        }
        if (after.isAir() && CropTraits.harvested(before, after) && nearbyUse(root, now) && removals.size() < LIMIT) {
            removals.put(pos.immutable(), new Removal(before, now, height, root.immutable()));
            return new Result(pos, root, before, null, height);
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
            expired.add(new Result(e.getKey(), e.getValue().root, e.getValue().state, EffectType.HARVESTING, e.getValue().height));
            return true;
        });
        return expired;
    }
    public void clear() { uses.clear(); removals.clear(); completed.clear(); }
}

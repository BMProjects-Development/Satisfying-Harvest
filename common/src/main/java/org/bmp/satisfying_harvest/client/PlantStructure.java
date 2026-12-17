package org.bmp.satisfying_harvest.client;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Local, bounded structure queries shared by event detection and vertex transforms. */
public final class PlantStructure {
    public static final int MAX_HEIGHT = 16;
    public record Extent(BlockPos root, int height) {}
    private PlantStructure() {}

    public static boolean hasAttachedStem(BlockGetter level, BlockPos fruit) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockState stem = level.getBlockState(fruit.relative(direction));
            if (CropTraits.isStem(stem) && stem.hasProperty(AttachedStemBlock.FACING)
                    && stem.getValue(AttachedStemBlock.FACING) == direction.getOpposite()) return true;
        }
        return false;
    }

    public static BlockPos root(BlockGetter level, BlockPos pos, BlockState state) {
        return root(level, pos, state, level::getBlockState);
    }
    private static BlockPos root(BlockGetter level, BlockPos pos, BlockState state, Function<BlockPos, BlockState> states) {
        BlockPos root = pos;
        BlockState part = state;
        for (int i = 1; i < MAX_HEIGHT; i++) {
            BlockPos below = root.below();
            if (below.getY() < level.getMinBuildHeight()) break;
            BlockState lower = states.apply(below);
            if (!connected(lower, part)) break;
            root = below;
            part = lower;
        }
        return root.immutable();
    }
    public static int height(BlockGetter level, BlockPos root, BlockState state) {
        return height(level, root, state, level::getBlockState);
    }
    private static int height(BlockGetter level, BlockPos root, BlockState state, Function<BlockPos, BlockState> states) {
        int height = 1;
        BlockState part = states.apply(root);
        if (part.isAir()) part = state;
        while (height < MAX_HEIGHT && root.getY() + height < level.getMinBuildHeight() + level.getHeight()) {
            BlockState next = states.apply(root.above(height));
            if (!connected(part, next)) break;
            part = next;
            height++;
        }
        return height;
    }
    /** Reconstruct the source plant before updates remove its upper parts. */
    public static Extent before(BlockGetter level, BlockPos pos, BlockState before, Function<BlockPos, BlockState> previous) {
        Function<BlockPos, BlockState> states = p -> p.equals(pos) ? before : previous.apply(p);
        BlockPos root = root(level, pos, before, states);
        return new Extent(root, height(level, root, before, states));
    }
    public static BlockPos particleOrigin(BlockGetter level, BlockPos pos, BlockState source, int sourceHeight) {
        BlockState current = level.getBlockState(pos);
        BlockState plant = CropTraits.isPlant(current) ? current : source;
        BlockPos root = root(level, pos, plant);
        int height = Math.clamp(Math.max(sourceHeight, height(level, root, plant)), 1, MAX_HEIGHT);
        return root.above(height - 1);
    }
    private static boolean connected(BlockState lower, BlockState upper) {
        if (!CropTraits.isPlant(lower) || !CropTraits.isPlant(upper)
                || CropTraits.isFruit(lower) || CropTraits.isFruit(upper)
                || lower.getBlock() instanceof CocoaBlock || upper.getBlock() instanceof CocoaBlock) return false;
        if (upper.getBlock().getStateDefinition().getProperty("half") != null && !CropTraits.isUpperHalf(upper)) return false;
        // Adjacent non-solid plant parts can belong to one crop even when the mod
        // uses separate base/top blocks. A declared lower half always starts anew.
        return lower.is(upper.getBlock()) || CropTraits.dynamic(lower) && CropTraits.dynamic(upper);
    }
}

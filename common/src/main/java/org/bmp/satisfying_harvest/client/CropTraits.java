package org.bmp.satisfying_harvest.client;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Explicit adapters: unknown age properties and tags never opt a model into rendering. */
public final class CropTraits {
    public interface Adapter {
        boolean mature(BlockState state);
        default IntegerProperty age() { return null; }
        default boolean dynamic() { return false; }
        default boolean sway() { return dynamic(); }
    }
    private static final Map<Block, Adapter> ADAPTERS = new IdentityHashMap<>();
    static {
        for (Block block : new Block[]{Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS, Blocks.TORCHFLOWER_CROP}) {
            CropBlock crop = (CropBlock) block;
            IntegerProperty age = block == Blocks.BEETROOTS ? BlockStateProperties.AGE_3
                    : block == Blocks.TORCHFLOWER_CROP ? BlockStateProperties.AGE_1 : BlockStateProperties.AGE_7;
            register(block, aged(age, crop.getMaxAge(), true));
        }
        register(Blocks.NETHER_WART, aged(NetherWartBlock.AGE, 3, true));
        register(Blocks.COCOA, aged(CocoaBlock.AGE, 2, true));
        register(Blocks.SWEET_BERRY_BUSH, aged(SweetBerryBushBlock.AGE, 3, true));
        register(Blocks.MELON_STEM, aged(StemBlock.AGE, 7, true));
        register(Blocks.PUMPKIN_STEM, aged(StemBlock.AGE, 7, true));
        register(Blocks.PITCHER_CROP, aged(BlockStateProperties.AGE_4, 4, false));
        for (Block block : new Block[]{Blocks.MELON, Blocks.PUMPKIN, Blocks.TORCHFLOWER}) {
            boolean dynamic = block == Blocks.TORCHFLOWER;
            register(block, new Adapter() {
                public boolean mature(BlockState state) { return true; }
                public boolean dynamic() { return dynamic; }
            });
        }
    }
    private CropTraits() {}

    /** Register during client initialization, before chunk compilation begins. */
    public static void register(Block block, Adapter adapter) { ADAPTERS.put(block, adapter); }

    private static Adapter aged(IntegerProperty age, int maximum, boolean dynamic) {
        return new Adapter() {
            public boolean mature(BlockState state) { return state.getValue(age) == maximum; }
            public IntegerProperty age() { return age; }
            public boolean dynamic() { return dynamic; }
        };
    }
    public static Optional<IntegerProperty> age(BlockState state) {
        Adapter adapter = ADAPTERS.get(state.getBlock());
        return Optional.ofNullable(adapter == null ? null : adapter.age());
    }
    public static boolean isPlant(BlockState state) { return ADAPTERS.containsKey(state.getBlock()); }
    public static boolean dynamic(BlockState state) {
        Adapter adapter = ADAPTERS.get(state.getBlock());
        return adapter != null && adapter.dynamic() && !isUpperHalf(state) && !state.hasBlockEntity();
    }
    public static boolean sways(BlockState state) {
        Adapter adapter = ADAPTERS.get(state.getBlock());
        // Wall-attached pods keep their attachment stable; they receive event animations only.
        return adapter != null && adapter.sway() && !state.is(Blocks.COCOA) && isMature(state);
    }
    public static boolean isUpperHalf(BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }
    public static boolean isMature(BlockState state) {
        Adapter adapter = ADAPTERS.get(state.getBlock());
        return adapter != null && !isUpperHalf(state) && adapter.mature(state);
    }
    public static boolean grew(BlockState before, BlockState after) {
        if (before.is(Blocks.TORCHFLOWER_CROP) && after.is(Blocks.TORCHFLOWER)) return true;
        return before.is(after.getBlock()) && !isUpperHalf(after)
                && age(after).map(property -> after.getValue(property) > before.getValue(property)).orElse(false);
    }
    public static boolean harvested(BlockState before, BlockState after) {
        return isMature(before) && (after.isAir() || (before.is(Blocks.TORCHFLOWER) && after.is(Blocks.TORCHFLOWER_CROP))
                || (before.is(after.getBlock()) && age(before).map(property -> after.getValue(property) < before.getValue(property)).orElse(false)));
    }
    public static boolean replanted(BlockState mature, BlockState after) {
        return !after.isAir() && harvested(mature, after);
    }
}

package org.bmp.satisfying_harvest;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.bmp.satisfying_harvest.client.CropTraits;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import static org.junit.jupiter.api.Assertions.*;

class CropTraitsTest {
    @BeforeAll static void bootstrapVanilla() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void recognizesVanillaMaturityWithoutTreatingYoungCropsAsHarvest() {
        for (var block : new net.minecraft.world.level.block.Block[]{Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS, Blocks.TORCHFLOWER_CROP}) {
            CropBlock crop = (CropBlock) block;
            BlockState young = crop.getStateForAge(0);
            BlockState mature = crop.getStateForAge(crop.getMaxAge());
            assertTrue(CropTraits.isPlant(young));
            assertFalse(CropTraits.harvested(young, Blocks.AIR.defaultBlockState()));
            assertTrue(CropTraits.harvested(mature, Blocks.AIR.defaultBlockState()));
            assertTrue(CropTraits.harvested(mature, young));
            assertTrue(CropTraits.grew(young, mature));
        }
    }

    @Test void handlesWartCocoaBerriesAndFruit() {
        assertTrue(CropTraits.isMature(Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3)));
        assertTrue(CropTraits.isMature(Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.AGE, 2)));
        assertTrue(CropTraits.isMature(Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3)));
        assertTrue(CropTraits.isMature(Blocks.MELON.defaultBlockState()));
        assertTrue(CropTraits.isMature(Blocks.PUMPKIN.defaultBlockState()));
        assertTrue(CropTraits.isMature(Blocks.TORCHFLOWER.defaultBlockState()));
    }

    @Test void ignoresUpperHalfAndUnrelatedBlockChanges() {
        BlockState lower = Blocks.PITCHER_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_4, 4);
        assertTrue(CropTraits.isMature(lower));
        assertTrue(CropTraits.grew(Blocks.PITCHER_CROP.defaultBlockState(), lower));
        BlockState upper = Blocks.PITCHER_CROP.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        assertFalse(CropTraits.isMature(upper));
        assertFalse(CropTraits.isPlant(Blocks.OAK_LEAVES.defaultBlockState()));
        assertFalse(CropTraits.isPlant(Blocks.FIRE.defaultBlockState()));
        assertFalse(CropTraits.isPlant(Blocks.OAK_SAPLING.defaultBlockState()));
        assertFalse(CropTraits.isPlant(Blocks.KELP.defaultBlockState()));
        assertFalse(CropTraits.harvested(Blocks.WHEAT.defaultBlockState(), Blocks.STONE.defaultBlockState()));
    }

    @Test void discoversModdedCropSubclassWithItsOwnAgeAndHarvestThreshold() {
        ModCrop crop = fixture(ModCrop::new);
        var young = crop.getStateForAge(0);
        var mature = crop.getStateForAge(5);
        assertTrue(CropTraits.isPlant(young));
        assertTrue(CropTraits.dynamic(mature));
        assertEquals(ModCrop.AGE, CropTraits.age(mature).orElseThrow());
        assertFalse(CropTraits.isMature(crop.getStateForAge(4)));
        assertTrue(CropTraits.isMature(mature));
        assertTrue(CropTraits.grew(young, mature));
        assertTrue(CropTraits.replanted(mature, young));
        var independent = fixture(FertileCrop::new).defaultBlockState().setValue(Machine.AGE, 6);
        assertTrue(CropTraits.isMature(independent));
        assertTrue(CropTraits.dynamic(independent));
    }

    @Test void discoversEnumGrowthAndBooleanFruitWithoutVanillaAge() {
        EnumPlant plant = fixture(EnumPlant::new);
        var young = plant.defaultBlockState().setValue(EnumPlant.GROWTH, Stage.SPROUT);
        var ripe = young.setValue(EnumPlant.GROWTH, Stage.RIPE);
        assertTrue(CropTraits.dynamic(ripe));
        assertFalse(CropTraits.isMature(young));
        assertTrue(CropTraits.isMature(ripe));
        assertTrue(CropTraits.grew(young, ripe));
        assertTrue(CropTraits.replanted(ripe, young));
        assertFalse(CropTraits.replanted(young.setValue(EnumPlant.GROWTH, Stage.FLOWER), young));
        BerryPlant berries = fixture(BerryPlant::new);
        var empty = berries.defaultBlockState().setValue(BerryPlant.BERRIES, false);
        var full = empty.setValue(BerryPlant.BERRIES, true);
        assertTrue(CropTraits.replanted(full, empty));
        assertFalse(CropTraits.harvested(empty, Blocks.AIR.defaultBlockState()));
        // Vanilla berries are harvestable before reaching the final stage.
        assertTrue(CropTraits.replanted(Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                .setValue(SweetBerryBushBlock.AGE, 2), Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                .setValue(SweetBerryBushBlock.AGE, 1)));
    }

    @Test void tagDiscoveryRespondsToReloadAndDoesNotEnableMachinesByAgeAlone() throws Exception {
        Machine machine = fixture(Machine::new);
        var ripe = machine.defaultBlockState().setValue(Machine.AGE, 6);
        assertFalse(CropTraits.isPlant(ripe));
        var bind = net.minecraft.core.Holder.Reference.class.getDeclaredMethod("bindTags", java.util.Collection.class);
        bind.setAccessible(true);
        bind.invoke(machine.builtInRegistryHolder(), java.util.List.of(CropTraits.CROPS));
        assertTrue(CropTraits.isPlant(ripe));
        assertTrue(CropTraits.isMature(ripe));
        assertTrue(CropTraits.replanted(ripe, ripe.setValue(Machine.AGE, 2)));
        bind.invoke(machine.builtInRegistryHolder(), java.util.List.of(CropTraits.CROPS, CropTraits.STATIC_CROPS));
        assertFalse(CropTraits.dynamic(ripe));
        bind.invoke(machine.builtInRegistryHolder(), java.util.List.of());
        assertFalse(CropTraits.isPlant(ripe));
    }

    @Test void unrelatedBlocksAreNotStagesAndExplicitAdaptersOverrideDiscovery() {
        ModCrop first = fixture(ModCrop::new);
        ModCrop second = fixture(ModCrop::new);
        assertFalse(CropTraits.replanted(first.getStateForAge(5), second.getStateForAge(0)));
        assertFalse(CropTraits.grew(first.getStateForAge(0), second.getStateForAge(5)));
        assertTrue(CropTraits.grew(Blocks.TORCHFLOWER_CROP.defaultBlockState(), Blocks.TORCHFLOWER.defaultBlockState()));
        CropTraits.register(first, new CropTraits.Adapter() {
            public boolean mature(BlockState state) { return false; }
        });
        assertFalse(CropTraits.isMature(first.getStateForAge(5)));
        assertFalse(CropTraits.dynamic(first.defaultBlockState()));
    }

    @Test void fruitStaysStaticWhileBothStemFormsAndPitcherHalvesCanMove() {
        assertFalse(CropTraits.dynamic(Blocks.MELON.defaultBlockState()));
        assertFalse(CropTraits.dynamic(Blocks.PUMPKIN.defaultBlockState()));
        assertTrue(CropTraits.dynamic(Blocks.MELON_STEM.defaultBlockState()));
        assertTrue(CropTraits.dynamic(Blocks.ATTACHED_MELON_STEM.defaultBlockState()));
        assertTrue(CropTraits.dynamic(Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState()));
        var upper = Blocks.PITCHER_CROP.defaultBlockState()
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        assertTrue(CropTraits.dynamic(upper));
        assertFalse(CropTraits.isUpperHalf(CropTraits.lowerHalf(upper)));
        assertTrue(CropTraits.isMature(Blocks.SUGAR_CANE.defaultBlockState()));
        assertFalse(CropTraits.grew(Blocks.SUGAR_CANE.defaultBlockState(), Blocks.SUGAR_CANE.defaultBlockState()
                .setValue(BlockStateProperties.AGE_15, 15)));
    }

    /** Vanilla's test runtime has no loader registration phase. Restore its registry
     * immediately after creating an unregistered fixture; production never unfreezes it. */
    private static <T extends Block> T fixture(java.util.function.Supplier<T> factory) {
        try {
            var registry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
            var frozen = net.minecraft.core.MappedRegistry.class.getDeclaredField("frozen");
            var intrusive = net.minecraft.core.MappedRegistry.class.getDeclaredField("unregisteredIntrusiveHolders");
            frozen.setAccessible(true);
            intrusive.setAccessible(true);
            Object original = intrusive.get(registry);
            boolean wasFrozen = frozen.getBoolean(registry);
            try {
                frozen.setBoolean(registry, false);
                intrusive.set(registry, new java.util.IdentityHashMap<>());
                T block = factory.get();
                var bind = net.minecraft.core.Holder.Reference.class.getDeclaredMethod("bindTags", java.util.Collection.class);
                bind.setAccessible(true);
                bind.invoke(block.builtInRegistryHolder(), java.util.List.of());
                return block;
            } finally {
                intrusive.set(registry, original);
                frozen.setBoolean(registry, wasFrozen);
            }
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static BlockBehaviour.Properties testProperties() {
        var properties = BlockBehaviour.Properties.of();
        //#if 1.21.2
        //| properties.setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK,
                //| net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("satisfyingharvest", "fixture")));
        //#endif
        return properties;
    }

    private static class ModCrop extends CropBlock {
        static final IntegerProperty AGE = IntegerProperty.create("ripening", 0, 9);
        ModCrop() { super(testProperties().noCollission().noOcclusion()); }
        @Override protected IntegerProperty getAgeProperty() { return AGE; }
        @Override public int getMaxAge() { return 5; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AGE); }
    }
    private enum Stage implements StringRepresentable {
        SPROUT, FLOWER, RIPE;
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    private static class EnumPlant extends BushBlock {
        static final EnumProperty<Stage> GROWTH = EnumProperty.create("growth_stage", Stage.class);
        EnumPlant() { super(testProperties().noCollission().noOcclusion()); }
        //#if 1.21.5
        // BushBlock is concrete.
        //#else
        protected MapCodec<? extends BushBlock> codec() { return simpleCodec(p -> new EnumPlant()); }
        //#endif
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(GROWTH); }
    }
    private static class BerryPlant extends BushBlock {
        static final BooleanProperty BERRIES = BooleanProperty.create("berries");
        BerryPlant() { super(testProperties().noCollission().noOcclusion()); }
        //#if 1.21.5
        // BushBlock is concrete.
        //#else
        protected MapCodec<? extends BushBlock> codec() { return simpleCodec(p -> new BerryPlant()); }
        //#endif
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BERRIES); }
    }
    private static class Machine extends Block {
        static final IntegerProperty AGE = IntegerProperty.create("age", 2, 6);
        Machine() { super(testProperties().noOcclusion()); }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AGE); }
    }
    private static class FertileCrop extends Machine implements net.minecraft.world.level.block.BonemealableBlock {
        //#if 26.3
        //| public boolean isValidBonemealTarget(net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos, BlockState state, net.minecraft.world.level.block.BonemealSource source) { return true; }
        //| public boolean isBonemealSuccess(net.minecraft.world.level.Level level, net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos pos, BlockState state, net.minecraft.world.level.block.BonemealSource source) { return true; }
        //| public void performBonemeal(net.minecraft.server.level.ServerLevel level, net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos pos, BlockState state, net.minecraft.world.level.block.BonemealSource source) {
        //#else
        public boolean isValidBonemealTarget(net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos, BlockState state) { return true; }
        public boolean isBonemealSuccess(net.minecraft.world.level.Level level, net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos pos, BlockState state) { return true; }
        public void performBonemeal(net.minecraft.server.level.ServerLevel level, net.minecraft.util.RandomSource random, net.minecraft.core.BlockPos pos, BlockState state) {
        //#endif
            level.setBlock(pos, state.setValue(AGE, Math.min(6, state.getValue(AGE) + 1)), 3);
        }
    }
}

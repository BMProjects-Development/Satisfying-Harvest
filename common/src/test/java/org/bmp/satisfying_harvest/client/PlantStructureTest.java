package org.bmp.satisfying_harvest.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlantStructureTest {
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }

    @Test void plantParticlesUseTopBlockFromEitherHalfAndFromTallerColumns() {
        Scene scene = new Scene();
        BlockPos base = new BlockPos(2, 30, 2);
        var lower = Blocks.PITCHER_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_4, 4);
        var upper = lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        scene.states.put(base, lower); scene.states.put(base.above(), upper);
        assertEquals(base.above(), PlantStructure.particleOrigin(scene, base, lower, 1));
        assertEquals(base.above(), PlantStructure.particleOrigin(scene, base.above(), upper, 1));
        var cane = Blocks.SUGAR_CANE.defaultBlockState();
        for (int i = 0; i < 3; i++) scene.states.put(base.above(i), cane);
        for (int i = 0; i < 3; i++)
            assertEquals(base.above(2), PlantStructure.particleOrigin(scene, base.above(i), cane, 1));
        scene.states.clear(); scene.states.put(base, Blocks.WHEAT.defaultBlockState());
        assertEquals(base, PlantStructure.particleOrigin(scene, base, Blocks.WHEAT.defaultBlockState(), 1));
    }

    @Test void sourceHeightSurvivesEitherPacketOrderAndUpperRemoval() {
        BlockPos base = new BlockPos(2, 30, 2);
        var lower = Blocks.PITCHER_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_4, 4);
        var upper = lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        var young = Blocks.PITCHER_CROP.defaultBlockState();
        for (boolean upperFirst : new boolean[]{false, true}) {
            Scene scene = new Scene();
            scene.states.put(base, lower); scene.states.put(base.above(), upper);
            Map<BlockPos, BlockState> previous = new HashMap<>();
            BlockPos first = upperFirst ? base.above() : base;
            BlockState firstBefore = scene.getBlockState(first);
            var initial = PlantStructure.before(scene, first, firstBefore, scene::getBlockState);
            assertEquals(base, initial.root());
            assertEquals(2, initial.height());
            previous.put(first, firstBefore);
            scene.states.put(first, upperFirst ? Blocks.AIR.defaultBlockState() : young);
            BlockPos second = upperFirst ? base : base.above();
            var remaining = PlantStructure.before(scene, second, scene.getBlockState(second),
                    p -> previous.getOrDefault(p, scene.getBlockState(p)));
            assertEquals(base, remaining.root());
            assertEquals(2, remaining.height());
            scene.states.put(base, young); scene.states.remove(base.above());
            assertEquals(base.above(), PlantStructure.particleOrigin(scene, base, lower, 2));
            assertEquals(base, PlantStructure.particleOrigin(scene, base, young, 1));
            scene.states.clear();
            assertEquals(base.above(), PlantStructure.particleOrigin(scene, base, lower, 2));
        }
    }

    @Test void rememberedParticleHeightRemainsBounded() {
        Scene scene = new Scene();
        BlockPos base = new BlockPos(2, 30, 2);
        assertEquals(base.above(PlantStructure.MAX_HEIGHT - 1), PlantStructure.particleOrigin(scene, base,
                Blocks.WHEAT.defaultBlockState(), Integer.MAX_VALUE));
        assertEquals(base, PlantStructure.particleOrigin(scene, base, Blocks.WHEAT.defaultBlockState(), -1));
    }

    @Test void distinctDynamicBlockPartsShareRootButWallPodsAndFruitsStaySeparate() {
        Scene scene = new Scene();
        BlockPos base = new BlockPos(2, 20, 2);
        var lower = Blocks.WHEAT.defaultBlockState();
        var upper = Blocks.BEETROOTS.defaultBlockState();
        scene.states.put(base, lower);
        scene.states.put(base.above(), upper);
        assertEquals(base, PlantStructure.root(scene, base.above(), upper));
        assertEquals(2, PlantStructure.height(scene, base, lower));
        scene.states.put(base.above(), Blocks.MELON.defaultBlockState());
        assertEquals(base.above(), PlantStructure.root(scene, base.above(), Blocks.MELON.defaultBlockState()));
        var cocoa = Blocks.COCOA.defaultBlockState();
        scene.states.put(base, cocoa); scene.states.put(base.above(), cocoa);
        assertEquals(base.above(), PlantStructure.root(scene, base.above(), cocoa));
        assertEquals(1, PlantStructure.height(scene, base, cocoa));
    }

    @Test void attachedStemIdentifiesAnUnknownFruitOnlyInItsFacingDirection() {
        Scene scene = new Scene();
        BlockPos fruit = new BlockPos(4, 20, 4);
        scene.states.put(fruit.west(), Blocks.ATTACHED_MELON_STEM.defaultBlockState()
                .setValue(net.minecraft.world.level.block.AttachedStemBlock.FACING, Direction.EAST));
        assertTrue(PlantStructure.hasAttachedStem(scene, fruit));
        assertFalse(PlantStructure.hasAttachedStem(scene, fruit.west(2)));
        scene.states.put(fruit.west(), Blocks.MELON_STEM.defaultBlockState());
        assertFalse(PlantStructure.hasAttachedStem(scene, fruit));
    }

    @Test void pitcherHalvesShareRootAcrossSectionBoundaryAndKeepTheirSeamTogether() {
        Scene scene = new Scene();
        BlockPos base = new BlockPos(0, 15, 0);
        var lower = Blocks.PITCHER_CROP.defaultBlockState().setValue(BlockStateProperties.AGE_4, 4);
        var upper = lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        scene.states.put(base, lower);
        scene.states.put(base.above(), upper);
        assertEquals(base, PlantStructure.root(scene, base, lower));
        assertEquals(base, PlantStructure.root(scene, base.above(), upper));
        assertEquals(2, PlantStructure.height(scene, base, lower));
        double bottomTop = base.getY() - base.getY() + 1.0;
        double upperBottom = base.above().getY() - base.getY();
        assertEquals(AnimationMath.bend(bottomTop, .2) / 2, AnimationMath.bend(upperBottom, .2) / 2);
        assertEquals(base.getY() + bottomTop * .88, base.getY() + upperBottom * .88);
        // Removed upper geometry can still resolve the surviving root for its event.
        scene.states.remove(base.above());
        assertEquals(base, PlantStructure.root(scene, base.above(), upper));
        assertEquals(1, PlantStructure.height(scene, base, lower));
    }

    @Test void stackedCropsUseOneRootWithBoundedQueriesAndNeverCrossUnrelatedBlocks() {
        Scene scene = new Scene();
        var cane = Blocks.SUGAR_CANE.defaultBlockState();
        BlockPos base = new BlockPos(2, 40, 2);
        for (int i = 0; i < 32; i++) scene.states.put(base.above(i), cane);
        assertEquals(base, PlantStructure.root(scene, base.above(5), cane));
        assertEquals(PlantStructure.MAX_HEIGHT, PlantStructure.height(scene, base, cane));
        assertEquals(base.above(16), PlantStructure.root(scene, base.above(31), cane));
        scene.states.put(base.above(3), Blocks.STONE.defaultBlockState());
        assertEquals(base.above(4), PlantStructure.root(scene, base.above(5), cane));
        assertEquals(3, PlantStructure.height(scene, base, cane));
    }

    private static class Scene implements BlockGetter {
        final Map<BlockPos, BlockState> states = new HashMap<>();
        public BlockState getBlockState(BlockPos pos) { return states.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public int getHeight() { return 256; }
        public int getMinBuildHeight() { return 0; }
    }
}

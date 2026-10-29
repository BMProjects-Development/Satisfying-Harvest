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
        assertFalse(CropTraits.harvested(Blocks.WHEAT.defaultBlockState(), Blocks.STONE.defaultBlockState()));
    }
}

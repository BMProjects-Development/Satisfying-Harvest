package org.bmp.satisfying_harvest;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.bmp.satisfying_harvest.client.EffectType;
import org.bmp.satisfying_harvest.client.HarvestTracker;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HarvestTrackerTest {
    private static final BlockPos POS = new BlockPos(2, 64, 2);
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }
    private BlockState mature() { return ((CropBlock) Blocks.WHEAT).getStateForAge(7); }
    private BlockState young() { return Blocks.WHEAT.defaultBlockState(); }
    private BlockState air() { return Blocks.AIR.defaultBlockState(); }

    @Test void removalRetainsOriginalHeightForDelayedReplantAndExpiry() {
        HarvestTracker tracker = new HarvestTracker();
        tracker.use(POS, mature(), 0);
        tracker.change(POS, mature(), air(), 1, 2);
        tracker.change(POS, air(), air(), 2, 1);
        var replanted = tracker.change(POS, air(), young(), 4, 1);
        assertEquals(EffectType.RIGHT_CLICK_HARVEST, replanted.type());
        assertEquals(2, replanted.height());
        tracker.clear(); tracker.use(POS, mature(), 10);
        tracker.change(POS, mature(), air(), 11, 3);
        var expired = tracker.tick(19).getFirst();
        assertEquals(EffectType.HARVESTING, expired.type());
        assertEquals(3, expired.height());
    }

    @Test void inputAloneAndYoungCropsNeverConfirmHarvest() {
        HarvestTracker tracker = new HarvestTracker();
        tracker.use(POS, mature(), 0);
        assertTrue(tracker.tick(20).isEmpty());
        tracker.use(POS, young(), 21);
        assertNull(tracker.change(POS, young(), air(), 22));
        assertNull(tracker.change(POS, young(), mature(), 22));
    }
    @Test void immatureRollbackIsNotAHarvest() {
        HarvestTracker tracker = new HarvestTracker();
        var partlyRipe = ((CropBlock) Blocks.WHEAT).getStateForAge(5);
        assertNull(tracker.change(POS, partlyRipe, young(), 1));
        assertNull(tracker.change(POS, partlyRipe, young(), 2));
        assertNull(tracker.change(POS.above(), partlyRipe, air(), 2));
    }
    @Test void canopyResetRetainsItsOwnPositionAndRegrowthRearmsHarvest() {
        HarvestTracker tracker = new HarvestTracker();
        tracker.use(POS, mature(), 0);
        assertNull(tracker.change(POS.above(), POS, mature(), air(), 1, 2).type());
        assertNull(tracker.change(POS, young(), mature(), 2));
        var cut = tracker.change(POS.above(), POS.above(), air(), young(), 3, 1);
        assertEquals(POS, cut.root());
        assertEquals(POS.above(), cut.pos());
        assertEquals(2, cut.height());
        assertEquals(EffectType.RIGHT_CLICK_HARVEST, cut.type());
        assertNull(tracker.change(POS.above(), POS, young(), mature(), 4, 2));
        assertEquals(EffectType.RIGHT_CLICK_HARVEST, tracker.change(POS.above(), POS, mature(), young(), 5, 2).type());
    }
    @Test void confirmedResetWorksWithoutClientModOrLocalClickAndDeduplicatesEchoes() {
        HarvestTracker tracker = new HarvestTracker();
        var result = tracker.change(POS, mature(), young(), 1);
        assertEquals(EffectType.RIGHT_CLICK_HARVEST, result.type());
        assertEquals(mature(), result.texture());
        assertNull(tracker.change(POS, mature(), young(), 2).type());
        assertEquals(EffectType.RIGHT_CLICK_HARVEST, tracker.change(POS, mature(), young(), 10).type());
    }
    @Test void splitRemovalAndAreaReplantProduceOneCutInsteadOfDestructionAndPlanting() {
        HarvestTracker tracker = new HarvestTracker();
        tracker.use(POS, mature(), 0);
        for (BlockPos p : new BlockPos[]{POS, POS.offset(3, 0, 3)}) {
            assertNull(tracker.change(p, mature(), air(), 1).type());
            assertNull(tracker.change(p, air(), air(), 2).type());
            assertEquals(EffectType.RIGHT_CLICK_HARVEST, tracker.change(p, air(), young(), 4).type());
        }
        assertTrue(tracker.tick(20).isEmpty());
    }
    @Test void leftClickAndManualReplantAreNotRightClickHarvest() {
        HarvestTracker tracker = new HarvestTracker();
        tracker.use(POS, mature(), 0);
        tracker.attack();
        assertNull(tracker.change(POS, mature(), air(), 1));
        assertNull(tracker.change(POS, air(), young(), 2));
        tracker.use(POS, mature(), 3);
        assertNull(tracker.change(POS.offset(20, 0, 0), mature(), air(), 4));
    }
    @Test void pendingRemovalExpiresAndWorldResetDiscardsHints() {
        HarvestTracker tracker = new HarvestTracker();
        tracker.use(POS, mature(), 0);
        tracker.change(POS, mature(), air(), 1);
        assertTrue(tracker.tick(8).isEmpty());
        var expired = tracker.tick(9);
        assertEquals(1, expired.size());
        assertEquals(EffectType.HARVESTING, expired.getFirst().type());
        assertNull(tracker.change(POS, air(), young(), 10));
        tracker.use(POS, mature(), 11);
        tracker.clear();
        assertNull(tracker.change(POS, mature(), air(), 12));
    }
    @Test void massResetStaysBoundedAndCanRecoverAfterExpiry() {
        HarvestTracker tracker = new HarvestTracker();
        for (int i = 0; i < 5000; i++)
            assertEquals(EffectType.RIGHT_CLICK_HARVEST, tracker.change(POS.offset(i, 0, 0), mature(), young(), 0).type());
        tracker.tick(8);
        assertEquals(EffectType.RIGHT_CLICK_HARVEST, tracker.change(POS, mature(), young(), 9).type());
    }
}

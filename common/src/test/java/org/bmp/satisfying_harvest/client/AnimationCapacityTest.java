package org.bmp.satisfying_harvest.client;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimationCapacityTest {
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }

    @Test void uploadedMatureBatchImmediatelyDrawsYoungStateThroughoutHarvestAndMeshDelay() {
        var mature = Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7);
        var young = Blocks.WHEAT.defaultBlockState();
        var owned = new CropRenderer.Crop(BlockPos.ZERO, mature, null);
        java.util.concurrent.atomic.AtomicInteger lookups = new java.util.concurrent.atomic.AtomicInteger();
        try {
            PlantAnimations.harvest(BlockPos.ZERO, 2);
            CropRenderer.Crop previous = null;
            for (int tick = 0; tick < 12; tick++) {
                PlantAnimations.tick(tick);
                var live = owned.live(young, state -> { lookups.incrementAndGet(); return null; });
                assertEquals(young, live.state);
                if (previous != null) assertSame(previous, live);
                previous = live;
            }
            assertEquals(1, lookups.get());
            assertNull(owned.live(Blocks.AIR.defaultBlockState(), state -> fail("Air must not load a plant model")));
            assertNull(owned.live(Blocks.STONE.defaultBlockState(), state -> fail("Terrain must not load a plant model")));
            assertSame(owned, owned.live(mature, state -> fail("Rejected prediction must reuse the owned model")));
        } finally { PlantAnimations.clear(); }
    }

    @Test void denseSectionsOnlyTransferBoundedKnownModels() {
        for (int count : new int[]{100, 500, 1152, 10000}) {
            CropRenderer.beginBuild(new CropRenderer.Settings(new Object(), 0, 0, 0, 24, 128, true));
            try {
                for (int i = 0; i < count; i++) {
                    // The collector only stores the model reference; these tests never render it.
                    CropRenderer.capture(Blocks.WHEAT.defaultBlockState(), new BlockPos(i % 16, 0, (i / 16) % 16), null);
                }
                assertEquals(Math.min(count, 128), CropRenderer.batch().crops().size());
            } finally { CropRenderer.endBuild(); }
        }
        CropRenderer.beginBuild(new CropRenderer.Settings(new Object(), 0, 0, 0, 24, 128, true));
        try {
            assertFalse(CropRenderer.capture(Blocks.STONE.defaultBlockState(), BlockPos.ZERO, null));
            assertFalse(CropRenderer.capture(Blocks.WHEAT.defaultBlockState(), new BlockPos(1000, 0, 0), null));
            assertEquals(0, CropRenderer.batch().crops().size());
        } finally { CropRenderer.endBuild(); }
        assertNull(CropRenderer.batch());
    }
    @Test void eventEnvelopesExpireAndRespectGlobalSwitchAndCapacity() {
        var c = HarvestClient.config();
        int limit = c.maxActiveEffects;
        c.maxActiveEffects = 32;
        try {
            for (int i = 0; i < 10000; i++) PlantAnimations.start(new BlockPos(i, 0, 0), EffectType.PLANTING, 0);
            assertEquals(32, PlantAnimations.size());
            PlantAnimations.tick(7);
            assertEquals(0, PlantAnimations.size());
            c.enabled = false;
            PlantAnimations.start(BlockPos.ZERO, EffectType.GROWTH, 8);
            assertEquals(0, PlantAnimations.size());
        } finally { c.enabled = true; c.maxActiveEffects = limit; PlantAnimations.clear(); }
    }
}

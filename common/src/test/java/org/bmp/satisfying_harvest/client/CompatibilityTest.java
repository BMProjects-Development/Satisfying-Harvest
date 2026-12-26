package org.bmp.satisfying_harvest.client;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import org.bmp.satisfying_harvest.config.HarvestConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CompatibilityTest {
    @BeforeAll static void bootstrap() { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }

    @Test void rulesValidateIdsStagesAndOptionalMods() {
        assertTrue(CropRules.parse("[{\"id\":\"absent:grain\"}]").isEmpty());
        for (String invalid : new String[]{"{\"id\":\"BAD\"}", "{\"id\":\"minecraft:air\"}",
                "{\"id\":\"minecraft:wheat\",\"property\":\"unknown\"}",
                "{\"id\":\"minecraft:wheat\",\"mature\":8}",
                "{\"id\":\"minecraft:wheat\",\"wind\":\"false\"}",
                "{\"id\":\"minecraft:wheat\",\"reset\":3,\"mature\":2}"})
            assertThrows(IllegalArgumentException.class, () -> CropRules.parse("[" + invalid + "]"));
    }

    @Test void rulesApplyAtomicallyAndKeepOwnedModelsUntilUpload(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("rules.json");
        var crop = (CropBlock) Blocks.WHEAT;
        var ripe = crop.getStateForAge(5);
        var young = crop.getStateForAge(1);
        var other = Blocks.CARROTS.defaultBlockState();
        var owned = new CropRenderer.Crop(BlockPos.ZERO, ripe, null);
        try {
            Files.writeString(file, """
                    [{"id":"minecraft:wheat","property":"age","mature":5,"reset":1,"wind":false,
                      "base":"minecraft:carrots","replantTo":"minecraft:carrots"},
                     {"id":"minecraft:carrots","animate":false,"harvest":false,"growTo":"minecraft:wheat"}]
                    """);
            CropRules.reload(file);
            assertTrue(CropTraits.linked(other, ripe));
            assertTrue(CropTraits.replanted(ripe, young));
            assertFalse(CropTraits.replanted(ripe, crop.getStateForAge(0)));
            assertTrue(CropTraits.replanted(ripe, other));
            assertTrue(CropTraits.grew(other, young));
            assertFalse(CropTraits.sways(ripe));
            assertFalse(CropTraits.dynamic(other));
            assertFalse(CropTraits.harvested(((CropBlock) Blocks.CARROTS).getStateForAge(7), other));
            Files.writeString(file, "[{}]");
            CropRules.reload(file);
            assertTrue(CropTraits.isMature(ripe));
            Files.writeString(file, "[{\"id\":\"minecraft:wheat\",\"animate\":false}]");
            CropRules.reload(file);
            assertFalse(CropTraits.dynamic(ripe));
            assertSame(owned, owned.live(ripe, state -> fail()));
        } finally {
            Files.deleteIfExists(file);
            CropRules.reload(file);
        }
        assertFalse(CropTraits.isMature(ripe));
    }

    @Test void canopyResetBeatsUnrelatedBaseMetadataAndRemoval() {
        var young = Blocks.WHEAT.defaultBlockState();
        var ripe = ((CropBlock) Blocks.WHEAT).getStateForAge(7);
        int cut = HarvestClient.priority(ripe, young, false);
        assertTrue(cut > HarvestClient.priority(ripe, Blocks.AIR.defaultBlockState(), true));
        assertTrue(cut > HarvestClient.priority(young, ripe, true));
        assertTrue(HarvestClient.priority(ripe, young, true) > cut);
    }

    @Test void isolatedHarvestAndParticleSettingsStillGetGeometry() {
        var c = new HarvestConfig();
        c.plantingAnimation = c.growthAnimation = c.matureCropSway = c.rightClickHarvestAnimation = false;
        c.matureCropParticles = false;
        assertTrue(CropRenderer.needsGeometry(c));
        c.harvestAnimation = false;
        assertFalse(CropRenderer.needsGeometry(c));
        c.matureCropParticles = true;
        assertTrue(CropRenderer.needsGeometry(c));
        c.enabled = false;
        assertFalse(CropRenderer.needsGeometry(c));
    }
}

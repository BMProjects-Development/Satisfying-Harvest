package org.bmp.satisfying_harvest;

import java.nio.file.Files;
import java.nio.file.Path;
import org.bmp.satisfying_harvest.config.HarvestConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HarvestConfigTest {
    @TempDir Path directory;

    @Test void createsDefaultsAndRoundTripsAllOptions() throws Exception {
        Path path = directory.resolve("nested/client.properties");
        HarvestConfig config = HarvestConfig.load(path);
        assertTrue(Files.isRegularFile(path));
        assertTrue(config.enabled && config.planting && config.harvesting && config.boneMeal && config.tilling);
        assertTrue(config.growth);
        config.enabled = config.planting = config.harvesting = config.boneMeal = config.tilling = false;
        config.growth = true;
        config.intensity = HarvestConfig.Intensity.HIGH;
        config.save(path);
        HarvestConfig loaded = HarvestConfig.load(path);
        assertFalse(loaded.enabled || loaded.planting || loaded.harvesting || loaded.boneMeal || loaded.tilling);
        assertTrue(loaded.growth);
        assertEquals(HarvestConfig.Intensity.HIGH, loaded.intensity);
    }

    @Test void invalidValuesFallBackAndUnknownOptionsAreIgnored() throws Exception {
        Path path = directory.resolve("client.properties");
        Files.writeString(path, "enabled=oops\nplanting= FALSE \nintensity=extreme\nfutureOption=true\n");
        HarvestConfig config = HarvestConfig.load(path);
        assertTrue(config.enabled);
        assertFalse(config.planting);
        assertTrue(config.growth);
        assertEquals(HarvestConfig.Intensity.MEDIUM, config.intensity);
    }

    @Test void acceptsCaseInsensitiveIntensity() throws Exception {
        Path path = directory.resolve("client.properties");
        Files.writeString(path, "intensity= low \n");
        assertEquals(HarvestConfig.Intensity.LOW, HarvestConfig.load(path).intensity);
        Files.writeString(path, "intensity=Normal\n");
        assertEquals(HarvestConfig.Intensity.MEDIUM, HarvestConfig.load(path).intensity);
    }
    @Test void particleAndHarvestOptionsPersistAndRespectBounds() throws Exception {
        Path path = directory.resolve("particles.properties");
        HarvestConfig config = new HarvestConfig();
        config.plantingDustParticles = config.plantingDirtParticles = false;
        config.rightClickHarvestAnimation = config.rightClickHarvestParticles = config.matureCropWindParticles = false;
        config.particleSizeMultiplier = 1.4; config.maxActiveParticles = 45; config.maxParticlesPerEvent = 13;
        config.save(path);
        HarvestConfig loaded = HarvestConfig.load(path);
        assertFalse(loaded.plantingDustParticles || loaded.plantingDirtParticles || loaded.rightClickHarvestAnimation
                || loaded.rightClickHarvestParticles || loaded.matureCropWindParticles);
        assertEquals(1.4, loaded.particleSizeMultiplier);
        assertEquals(45, loaded.maxActiveParticles); assertEquals(13, loaded.maxParticlesPerEvent);
        Files.writeString(path, "particleSizeMultiplier=NaN\nmaxActiveParticles=-5\nmaxParticlesPerEvent=500\n");
        loaded = HarvestConfig.load(path);
        assertEquals(1, loaded.particleSizeMultiplier);
        assertEquals(0, loaded.maxActiveParticles); assertEquals(64, loaded.maxParticlesPerEvent);
    }

    @Test void animationOptionsRoundTripAndClampInvalidNumbers() throws Exception {
        Path path = directory.resolve("animations.properties");
        HarvestConfig config = new HarvestConfig();
        config.plantingAnimation = config.growthAnimation = config.harvestAnimation = false;
        config.matureCropSway = config.matureCropParticles = false;
        config.windStrength = 1.8; config.windSpeed = 2.2; config.particleIntensity = 0.5;
        config.animationDistance = 16; config.maxActiveEffects = 42; config.performanceMode = true;
        config.save(path);
        HarvestConfig loaded = HarvestConfig.load(path);
        assertFalse(loaded.plantingAnimation || loaded.growthAnimation || loaded.harvestAnimation || loaded.matureCropSway || loaded.matureCropParticles);
        assertEquals(1.8, loaded.windStrength); assertEquals(2.2, loaded.windSpeed);
        assertEquals(0.5, loaded.particleIntensity); assertEquals(16, loaded.animationDistance);
        assertEquals(42, loaded.maxActiveEffects); assertTrue(loaded.performanceMode);
        Files.writeString(path, "windStrength=NaN\nwindSpeed=Infinity\nparticleIntensity=-5\nanimationDistance=999\nmaxActiveEffects=0\n");
        loaded = HarvestConfig.load(path);
        assertEquals(1, loaded.windStrength); assertEquals(1, loaded.windSpeed);
        assertEquals(0, loaded.particleIntensity); assertEquals(32, loaded.animationDistance);
        assertEquals(8, loaded.maxActiveEffects);
    }
}


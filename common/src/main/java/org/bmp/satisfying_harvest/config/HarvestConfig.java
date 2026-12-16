package org.bmp.satisfying_harvest.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Properties;

/** Small, loader-independent client configuration. */
public final class HarvestConfig {
    public enum Intensity {
        LOW(3, 16, 48), MEDIUM(6, 32, 96), HIGH(9, 48, 144);

        public final int particles;
        public final int perTick;
        public final int perSecond;

        Intensity(int particles, int perTick, int perSecond) {
            this.particles = particles;
            this.perTick = perTick;
            this.perSecond = perSecond;
        }
    }

    public boolean enabled = true;
    public boolean planting = true;
    public boolean harvesting = true;
    public boolean boneMeal = true;
    public boolean tilling = true;
    public boolean growth = true;
    public boolean plantingAnimation = true;
    public boolean growthAnimation = true;
    public boolean harvestAnimation = true;
    public boolean matureCropSway = true;
    public boolean matureCropParticles = true;
    public boolean matureCropWindParticles = true;
    public boolean plantingDustParticles = true;
    public boolean plantingDirtParticles = true;
    public boolean rightClickHarvestAnimation = true;
    public boolean rightClickHarvestParticles = true;
    public double windStrength = 1.0;
    public double windSpeed = 1.0;
    public double particleIntensity = 1.0;
    public double particleSizeMultiplier = 1.0;
    public int maxActiveParticles = 256;
    public int maxParticlesPerEvent = 24;
    public double animationDistance = 24.0;
    public int maxActiveEffects = 128;
    public boolean performanceMode = false;
    public Intensity intensity = Intensity.MEDIUM;

    public static HarvestConfig load(Path path) throws IOException {
        HarvestConfig config = new HarvestConfig();
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
            config.write(path, false);
            return config;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path)) {
            properties.load(reader);
        }
        config.enabled = bool(properties, "enabled", config.enabled);
        config.planting = bool(properties, "planting", config.planting);
        config.harvesting = bool(properties, "harvesting", config.harvesting);
        config.boneMeal = bool(properties, "boneMeal", config.boneMeal);
        config.tilling = bool(properties, "tilling", config.tilling);
        config.growth = bool(properties, "growth", config.growth);
        config.plantingAnimation = bool(properties, "plantingAnimation", true);
        config.growthAnimation = bool(properties, "growthAnimation", true);
        config.harvestAnimation = bool(properties, "harvestAnimation", true);
        config.matureCropSway = bool(properties, "matureCropSway", true);
        config.matureCropParticles = bool(properties, "matureCropParticles", true);
        config.matureCropWindParticles = bool(properties, "matureCropWindParticles", true);
        config.plantingDustParticles = bool(properties, "plantingDustParticles", true);
        config.plantingDirtParticles = bool(properties, "plantingDirtParticles", true);
        config.rightClickHarvestAnimation = bool(properties, "rightClickHarvestAnimation", true);
        config.rightClickHarvestParticles = bool(properties, "rightClickHarvestParticles", true);
        config.performanceMode = bool(properties, "performanceMode", false);
        config.windStrength = number(properties, "windStrength", 1, 0, 2);
        config.windSpeed = number(properties, "windSpeed", 1, 0.1, 3);
        config.particleIntensity = number(properties, "particleIntensity", 1, 0, 2);
        config.particleSizeMultiplier = number(properties, "particleSizeMultiplier", 1, 0.25, 3);
        config.maxActiveParticles = (int) number(properties, "maxActiveParticles", 256, 0, 2048);
        config.maxParticlesPerEvent = (int) number(properties, "maxParticlesPerEvent", 24, 0, 64);
        config.animationDistance = number(properties, "animationDistance", 24, 4, 32);
        config.maxActiveEffects = (int) number(properties, "maxActiveEffects", 128, 8, 512);
        try {
            String value = properties.getProperty("intensity", "NORMAL").trim().toUpperCase(Locale.ROOT);
            config.intensity = Intensity.valueOf(value.equals("NORMAL") ? "MEDIUM" : value);
        } catch (IllegalArgumentException ignored) {
            config.intensity = Intensity.MEDIUM;
        }
        return config;
    }

    private static boolean bool(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key, "").trim();
        if (value.equalsIgnoreCase("true")) return true;
        if (value.equalsIgnoreCase("false")) return false;
        return fallback;
    }

    private static double number(Properties properties, String key, double fallback, double min, double max) {
        try {
            double value = Double.parseDouble(properties.getProperty(key, Double.toString(fallback)).trim());
            return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public void save(Path path) throws IOException {
        write(path, true);
    }

    private void write(Path path, boolean replace) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        Properties properties = new Properties();
        properties.setProperty("enabled", Boolean.toString(enabled));
        properties.setProperty("planting", Boolean.toString(planting));
        properties.setProperty("harvesting", Boolean.toString(harvesting));
        properties.setProperty("boneMeal", Boolean.toString(boneMeal));
        properties.setProperty("tilling", Boolean.toString(tilling));
        properties.setProperty("growth", Boolean.toString(growth));
        properties.setProperty("intensity", intensity == Intensity.MEDIUM ? "NORMAL" : intensity.name());
        properties.setProperty("plantingAnimation", Boolean.toString(plantingAnimation));
        properties.setProperty("growthAnimation", Boolean.toString(growthAnimation));
        properties.setProperty("harvestAnimation", Boolean.toString(harvestAnimation));
        properties.setProperty("matureCropSway", Boolean.toString(matureCropSway));
        properties.setProperty("matureCropParticles", Boolean.toString(matureCropParticles));
        properties.setProperty("matureCropWindParticles", Boolean.toString(matureCropWindParticles));
        properties.setProperty("plantingDustParticles", Boolean.toString(plantingDustParticles));
        properties.setProperty("plantingDirtParticles", Boolean.toString(plantingDirtParticles));
        properties.setProperty("rightClickHarvestAnimation", Boolean.toString(rightClickHarvestAnimation));
        properties.setProperty("rightClickHarvestParticles", Boolean.toString(rightClickHarvestParticles));
        properties.setProperty("windStrength", Double.toString(windStrength));
        properties.setProperty("windSpeed", Double.toString(windSpeed));
        properties.setProperty("particleIntensity", Double.toString(particleIntensity));
        properties.setProperty("particleSizeMultiplier", Double.toString(particleSizeMultiplier));
        properties.setProperty("maxActiveParticles", Integer.toString(maxActiveParticles));
        properties.setProperty("maxParticlesPerEvent", Integer.toString(maxParticlesPerEvent));
        properties.setProperty("animationDistance", Double.toString(animationDistance));
        properties.setProperty("maxActiveEffects", Integer.toString(maxActiveEffects));
        properties.setProperty("performanceMode", Boolean.toString(performanceMode));
        Path temporary = Files.createTempFile(path.toAbsolutePath().getParent(), "satisfyingharvest-", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temporary)) {
                properties.store(writer, "Satisfying Harvest client animations. Intensity: LOW, NORMAL, HIGH (MEDIUM is also accepted).");
            }
            if (replace) Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            else Files.move(temporary, path);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}

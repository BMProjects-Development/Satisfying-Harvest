package org.bmp.satisfying_harvest.mixin;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SodiumTest {
    @Test void unknownAndPrereleaseBuildsKeepStaticTerrain() {
        assertTrue(HarvestMixinPlugin.knownVersion("0.9.4+mc26.4"));
        assertTrue(HarvestMixinPlugin.knownVersion("0.6.13+mc1.21.1"));
        for (String version : new String[]{"", "0.9.5", "0.9.4-beta.2", "0.10.0", "1.0.0"})
            assertFalse(HarvestMixinPlugin.knownVersion(version));
    }
}

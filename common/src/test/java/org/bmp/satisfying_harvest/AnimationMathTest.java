package org.bmp.satisfying_harvest;

import org.bmp.satisfying_harvest.client.AnimationMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimationMathTest {
    @Test void harvestCutsThenRecoversContinuouslyAndKeepsRootsAnchored() {
        assertEquals(1, AnimationMath.harvestScale(0));
        assertEquals(1, AnimationMath.harvestScale(1));
        assertEquals(0, AnimationMath.harvestSway(0));
        assertEquals(0, AnimationMath.harvestSway(1));
        assertEquals(0.2, AnimationMath.harvestSway(2.0 / 7), 1e-9);
        for (int i = 0; i <= 1000; i++) {
            double t = i / 1000.0;
            assertTrue(AnimationMath.harvestScale(t) >= 0.88 && AnimationMath.harvestScale(t) < 1.06);
            assertEquals(0, AnimationMath.bend(0, AnimationMath.harvestSway(t)), 1e-12);
            assertTrue(Math.abs(AnimationMath.harvestSway(t) - AnimationMath.harvestSway(t + 0.0001)) < 0.001);
        }
    }
    @Test void plantingStartsBelowGroundHeightAndSettlesWithSmallOvershoot() {
        assertEquals(0.12, AnimationMath.planting(0), 1e-9);
        assertEquals(1, AnimationMath.planting(1), 1e-9);
        double max = 0;
        for (int i = 0; i <= 1000; i++) max = Math.max(max, AnimationMath.planting(i / 1000.0));
        assertTrue(max > 1.04 && max < 1.1, "Visible but restrained overshoot: " + max);
    }
    @Test void growthReturnsToOriginalGeometryAndBoneMealIsStronger() {
        for (boolean bone : new boolean[]{false, true}) {
            assertEquals(1, AnimationMath.growth(0, bone));
            assertEquals(1, AnimationMath.growth(1, bone));
        }
        assertTrue(AnimationMath.growth(0.2, true) > AnimationMath.growth(0.2, false));
        assertTrue(AnimationMath.growth(0.2, true) > 1.12);
    }
    @Test void windAnchorsRootsVariesByPositionAndStaysContinuousAtLargeCoordinates() {
        for (int x : new int[]{-30000000, -1, 0, 1, 30000000}) {
            for (int i = 0; i < 1000; i++) {
                double wind = AnimationMath.wind(i * 0.01, x, 11, 1, 1);
                assertTrue(Double.isFinite(wind));
                assertTrue(Math.abs(wind) < 0.067);
                assertEquals(0, AnimationMath.bend(0, wind), 1e-9);
                assertEquals(AnimationMath.bend(1, wind) / 4, AnimationMath.bend(0.5, wind), 1e-9);
                assertTrue(Math.abs(wind - AnimationMath.wind(i * 0.01 + 0.001, x, 11, 1, 1)) < 0.001);
            }
        }
        assertNotEquals(AnimationMath.wind(1, 0, 0, 1, 1), AnimationMath.wind(1, 1, 0, 1, 1));
        assertEquals(0, AnimationMath.wind(1, 1, 1, 0, 1), 1e-9);
    }
}

package org.bmp.satisfying_harvest;

import org.bmp.satisfying_harvest.client.EffectBudget;
import org.bmp.satisfying_harvest.client.EffectType;
import org.bmp.satisfying_harvest.config.HarvestConfig.Intensity;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EffectBudgetTest {
    @Test void concurrentEffectsAreBoundedAndCapacityRecovers() {
        EffectBudget budget = new EffectBudget();
        for (int i = 0; i < 8; i++) assertEquals(1, budget.claim(0, i, EffectType.HARVESTING, 1, Intensity.HIGH, 8));
        assertEquals(0, budget.claim(1, 100, EffectType.PLANTING, 1, Intensity.HIGH, 8));
        assertEquals(1, budget.claim(10, 100, EffectType.PLANTING, 1, Intensity.HIGH, 8));
    }
    @Test void boneMealAndAgePacketsCannotDoubleTheGreenEffect() {
        EffectBudget budget = new EffectBudget();
        assertEquals(3, budget.claim(0, 1, EffectType.GROWTH, 3, Intensity.MEDIUM));
        assertEquals(0, budget.claim(1, 1, EffectType.BONE_MEAL, 6, Intensity.MEDIUM));
    }
    @Test void suppressesPacketEchoAndAllowsLaterActions() {
        EffectBudget budget = new EffectBudget();
        assertEquals(6, budget.claim(0, 1, EffectType.HARVESTING, 6, Intensity.MEDIUM));
        assertEquals(0, budget.claim(1, 1, EffectType.HARVESTING, 6, Intensity.MEDIUM));
        assertEquals(0, budget.claim(7, 1, EffectType.HARVESTING, 6, Intensity.MEDIUM));
        assertEquals(6, budget.claim(8, 1, EffectType.HARVESTING, 6, Intensity.MEDIUM));
    }

    @Test void boundsMassHarvestPerTickAndPerSecondAtEveryIntensity() {
        for (Intensity intensity : Intensity.values()) {
            EffectBudget budget = new EffectBudget();
            int total = 0;
            for (int tick = 0; tick < 20; tick++) {
                int frame = 0;
                for (int block = 0; block < 1000; block++) {
                    frame += budget.claim(tick, tick * 1000L + block, EffectType.HARVESTING, intensity.particles, intensity);
                }
                assertTrue(frame <= intensity.perTick);
                total += frame;
            }
            assertEquals(intensity.perSecond, total);
            assertEquals(intensity.particles, budget.claim(20, 50000, EffectType.PLANTING, intensity.particles, intensity));
        }
    }

    @Test void independentPositionsAndKindsShareTheSameBudget() {
        EffectBudget budget = new EffectBudget();
        assertEquals(6, budget.claim(1, 1, EffectType.PLANTING, 6, Intensity.LOW));
        assertEquals(6, budget.claim(1, 1, EffectType.HARVESTING, 6, Intensity.LOW));
        assertEquals(4, budget.claim(1, 2, EffectType.TILLING, 6, Intensity.LOW));
        assertEquals(0, budget.claim(1, 3, EffectType.BONE_MEAL, 6, Intensity.LOW));
    }
}

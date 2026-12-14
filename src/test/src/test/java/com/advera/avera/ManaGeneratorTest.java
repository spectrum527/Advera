package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ManaGeneratorEngine;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.common.mana.ManaGeneratorTickResult;
import org.junit.jupiter.api.Test;

class ManaGeneratorTest {

    @Test
    void fuelFluidAcceptanceRejectsUnstableManaAndHealingHotSpring() {
        assertTrue(ManaGeneratorEngine.isFuelFluid(AveraConstants.INORGANIC_MANA_ID));
        assertTrue(ManaGeneratorEngine.isFuelFluid(AveraConstants.ORGANIC_MANA_ID));
        assertFalse(ManaGeneratorEngine.isFuelFluid(AveraConstants.UNSTABLE_MANA_ID));
        assertFalse(ManaGeneratorEngine.isFuelFluid(AveraConstants.HEALING_HOT_SPRING_ID));
        assertFalse(ManaGeneratorEngine.isFuelFluid("minecraft:lava"));

        assertTrue(ManaGeneratorEngine.isAcceptedInorganicFluid(AveraConstants.INORGANIC_MANA_ID));
        assertFalse(ManaGeneratorEngine.isAcceptedInorganicFluid(AveraConstants.ORGANIC_MANA_ID));
        assertTrue(ManaGeneratorEngine.isAcceptedOrganicFluid(AveraConstants.ORGANIC_MANA_ID));
        assertFalse(ManaGeneratorEngine.isAcceptedOrganicFluid(AveraConstants.UNSTABLE_MANA_ID));
    }

    @Test
    void threeOperatingModesProduceExactRates() {
        ManaGeneratorEngine engine = new ManaGeneratorEngine();

        // Inorganic burst: 2 mB/t -> 640 FE/t
        ManaGeneratorTickResult burst = engine.tick(100, 0, 500_000);
        assertEquals(ManaGeneratorMode.INORGANIC_BURST, burst.mode());
        assertEquals(2, burst.inorganicConsumedMb());
        assertEquals(0, burst.organicConsumedMb());
        assertEquals(640, burst.feGenerated());

        // Organic endurance: 1 mB/t -> 400 FE/t
        ManaGeneratorTickResult endurance = engine.tick(0, 100, 500_000);
        assertEquals(ManaGeneratorMode.ORGANIC_ENDURANCE, endurance.mode());
        assertEquals(0, endurance.inorganicConsumedMb());
        assertEquals(1, endurance.organicConsumedMb());
        assertEquals(400, endurance.feGenerated());

        // Dual resonance: 2 + 1 mB/t -> 1,440 FE/t
        ManaGeneratorTickResult dual = engine.tick(100, 100, 500_000);
        assertEquals(ManaGeneratorMode.DUAL_RESONANCE, dual.mode());
        assertEquals(2, dual.inorganicConsumedMb());
        assertEquals(1, dual.organicConsumedMb());
        assertEquals(1_440, dual.feGenerated());

        // Full FE buffer -> IDLE, zero fluid consumed
        ManaGeneratorTickResult full = engine.tick(100, 100, 0);
        assertEquals(ManaGeneratorMode.IDLE, full.mode());
        assertEquals(0, full.inorganicConsumedMb());
        assertEquals(0, full.organicConsumedMb());
        assertEquals(0, full.feGenerated());
    }

    @Test
    void fractionalLedgerConservesEverySingleFeAcrossNearFullBuffers() {
        ManaGeneratorEngine engine = new ManaGeneratorEngine();
        int inorg = 200;
        int org = 100;
        int totalFe = 0;

        // Arbitrarily throttle free FE space per tick (17, 53, 100, 0, 360, ...)
        int[] budgets = {17, 53, 100, 0, 29, 360, 111, 250};
        int tick = 0;
        while (inorg > 0
                || org > 0
                || engine.getPendingFe() > 0
                || engine.getOrganicHalfMbReserve() > 0) {
            int budget = budgets[tick % budgets.length];
            ManaGeneratorTickResult r = engine.tick(inorg, org, budget);
            inorg -= r.inorganicConsumedMb();
            org -= r.organicConsumedMb();
            totalFe += r.feGenerated();
            assertTrue(inorg >= 0 && org >= 0);
            assertTrue(r.feGenerated() <= budget);
            tick++;
            assertTrue(tick < 10_000, "Simulation must terminate");
        }

        // 200 mB inorg + 100 mB org at 480 FE/mB dual resonance = exact 144,000 FE
        assertEquals(144_000, totalFe);
        assertEquals(0, inorg);
        assertEquals(0, org);
    }

    @Test
    void oddPartialInorganicResonancePairsHalfOrganicWithoutLoss() {
        ManaGeneratorEngine engine = new ManaGeneratorEngine();
        int inorg = 3;
        int org = 2;
        int totalFe = 0;

        // Expected: (2 inorg + 1 org -> 1440) + (1 inorg + 0.5 org -> 720) + (0.5 org -> 200) =
        // 2360
        // FE
        while (inorg > 0
                || org > 0
                || engine.getPendingFe() > 0
                || engine.getOrganicHalfMbReserve() > 0) {
            ManaGeneratorTickResult r = engine.tick(inorg, org, 10_000);
            inorg -= r.inorganicConsumedMb();
            org -= r.organicConsumedMb();
            totalFe += r.feGenerated();
        }
        assertEquals(2_360, totalFe);
    }
}

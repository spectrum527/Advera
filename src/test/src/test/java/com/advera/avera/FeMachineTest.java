package com.advera.avera;

import static org.junit.jupiter.api.Assertions.*;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ManaGeneratorEngine;
import org.junit.jupiter.api.Test;

class FeMachineTest {
    @Test
    void sharedThroughputDoesNotMultiplyProduction() {
        int[] expected = {2048, 8192, 32768, 131072, 524288, 524288};
        for (int count = 0; count < expected.length; count++) {
            assertEquals(
                    expected[count],
                    AveraConstants.transferRate(AveraConstants.GENERATOR_FE_RATE, count));
            assertEquals(1440, new ManaGeneratorEngine().tick(2, 1, expected[count]).feGenerated());
        }
        assertEquals(4096, AveraConstants.inputRate(8, 0));
        assertEquals(32768, AveraConstants.inputRate(512, 0));
        assertEquals(4_000_000_000L, AveraConstants.transferRate(1_000_000_000, 1));
        assertThrows(ArithmeticException.class, () -> AveraConstants.inputRate(Long.MAX_VALUE, 4));
    }

    @Test
    void pendingFuelSurvivesInterruptedDeliveryAndModeChange() {
        var before = new ManaGeneratorEngine();
        var first = before.tick(2, 1, 13);
        assertEquals(13, first.feGenerated());
        assertEquals(1_427, before.getPendingFe());
        var after = new ManaGeneratorEngine();
        after.setPendingFe(before.getPendingFe());
        after.setPendingMode(before.getPendingMode());
        after.setPendingFuelId(before.getPendingFuelId());
        after.setPendingFuelMaxFePerTick(before.getPendingFuelMaxFePerTick());
        assertEquals(0, after.tick(0, 0, 0).feGenerated());
        var rest = after.tick(0, 0, 1440);
        assertEquals(0, rest.inorganicConsumedMb() + rest.organicConsumedMb());
        assertEquals(1_440, first.feGenerated() + rest.feGenerated());
        assertEquals(0, after.getPendingFe());
        assertEquals(400, after.tick(0, 1, 2048).feGenerated());
    }
}

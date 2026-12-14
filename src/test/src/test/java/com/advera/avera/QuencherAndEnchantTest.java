package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.quench.QuenchCost;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.QuencherEngine;
import com.advera.avera.common.quench.RecursionGuard;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class QuencherAndEnchantTest {

    @Test
    void quenchCostsAndStrictSequentialProgressionMatchSpec() {
        QuenchCost lv1 = QuencherEngine.costForCurrentLevel(0).orElseThrow();
        assertEquals(1, lv1.targetLevel());
        assertEquals(2_000, lv1.inorganicMb());
        assertEquals(2_000, lv1.organicMb());
        assertEquals(204_800, lv1.totalFe());
        assertEquals(200, lv1.durationTicks());
        assertEquals(1_024, lv1.fePerTick());

        QuenchCost lv2 = QuencherEngine.costForCurrentLevel(1).orElseThrow();
        assertEquals(2, lv2.targetLevel());
        assertEquals(4_000, lv2.inorganicMb());
        assertEquals(4_000, lv2.organicMb());
        assertEquals(819_200, lv2.totalFe());
        assertEquals(400, lv2.durationTicks());
        assertEquals(2_048, lv2.fePerTick());

        QuenchCost lv3 = QuencherEngine.costForCurrentLevel(2).orElseThrow();
        assertEquals(3, lv3.targetLevel());
        assertEquals(8_000, lv3.inorganicMb());
        assertEquals(8_000, lv3.organicMb());
        assertEquals(2_457_600, lv3.totalFe());
        assertEquals(600, lv3.durationTicks());
        assertEquals(4_096, lv3.fePerTick());

        assertTrue(QuencherEngine.costForCurrentLevel(3).isEmpty());
        assertTrue(QuencherEngine.canAdvanceSequentially(0, 1));
        assertTrue(QuencherEngine.canAdvanceSequentially(1, 2));
        assertTrue(QuencherEngine.canAdvanceSequentially(2, 3));
        assertFalse(QuencherEngine.canAdvanceSequentially(0, 2));
        assertFalse(QuencherEngine.canAdvanceSequentially(0, 3));
        assertFalse(QuencherEngine.canAdvanceSequentially(3, 4));

        // Coexistence: weapon with Decay III can still quench Arcane Strike 0->1->2->3
        assertTrue(QuencherEngine.canQuench(true, 0, 3));
        assertTrue(QuencherEngine.canQuench(true, 2, 3));
        assertFalse(QuencherEngine.canQuench(true, 3, 0));
        assertFalse(QuencherEngine.canQuench(false, 0, 0));
    }

    @Test
    void arcaneStrikeBonusDamageAndDecayWitherAmplifiersMatchSpec() {
        assertEquals(0.0, QuencherEngine.arcaneStrikeBonusDamage(10.0, 0), 1e-9);
        assertEquals(2.0, QuencherEngine.arcaneStrikeBonusDamage(10.0, 1), 1e-9);
        assertEquals(5.0, QuencherEngine.arcaneStrikeBonusDamage(10.0, 2), 1e-9);
        assertEquals(10.0, QuencherEngine.arcaneStrikeBonusDamage(10.0, 3), 1e-9);

        assertEquals(80, QuencherEngine.decayDurationTicks());
        assertEquals(-1, QuencherEngine.decayAmplifier(0));
        assertEquals(0, QuencherEngine.decayAmplifier(1)); // Wither I
        assertEquals(1, QuencherEngine.decayAmplifier(2)); // Wither II
        assertEquals(3, QuencherEngine.decayAmplifier(3)); // Wither IV (skips III)
    }

    @Test
    void quencherEngineCompletesSequentialLevelsAndConsumesExactResources() {
        QuencherEngine engine = new QuencherEngine();
        QuencherEngine.TickResult last = null;
        int totalFe = 0;

        for (int t = 0; t < 200; t++) {
            last =
                    engine.tick(
                            true,
                            QuenchEnchantmentKind.ARCANE_STRIKE,
                            0,
                            3,
                            2_000,
                            2_000,
                            1_000_000);
            totalFe += last.feConsumed();
        }
        assertTrue(last.completed());
        assertEquals(QuenchEnchantmentKind.ARCANE_STRIKE, last.enchantment());
        assertEquals(1, last.newLevel());
        assertEquals(204_800, totalFe);
        assertEquals(2_000, last.inorganicConsumedMb());
        assertEquals(2_000, last.organicConsumedMb());
    }

    @Test
    void recursionGuardBlocksReentrantInvocationAndResetsOnException() {
        RecursionGuard guard = new RecursionGuard();
        AtomicInteger executions = new AtomicInteger();

        assertFalse(guard.isActive());
        boolean ran =
                guard.runGuarded(
                        () -> {
                            assertTrue(guard.isActive());
                            executions.incrementAndGet();
                            boolean nested = guard.runGuarded(executions::incrementAndGet);
                            assertFalse(nested);
                        });
        assertTrue(ran);
        assertEquals(1, executions.get());
        assertFalse(guard.isActive());

        // Exception inside guarded block still cleans up thread-local state
        assertThrows(
                IllegalStateException.class,
                () ->
                        guard.runGuarded(
                                () -> {
                                    throw new IllegalStateException("boom");
                                }));
        assertFalse(guard.isActive());
        assertTrue(guard.tryEnter());
        guard.exit();
        assertFalse(guard.isActive());
    }
}

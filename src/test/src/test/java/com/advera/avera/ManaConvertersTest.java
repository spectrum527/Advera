package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.ConverterTickResult;
import com.advera.avera.common.mana.ManaAmount;
import com.advera.avera.common.mana.ManaKind;
import com.advera.avera.common.mana.SolarConverterEngine;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.common.mana.ThermalConverterEngine.HeatFace;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class ManaConvertersTest {

    @Test
    void manaAmountOperationsAndValidation() {
        ManaAmount a = new ManaAmount(100, 250);
        ManaAmount b = new ManaAmount(50, 50);
        assertEquals(new ManaAmount(150, 300), a.add(b));
        assertEquals(350, a.totalMb());
        assertFalse(a.isEmpty());
        assertTrue(ManaAmount.ZERO.isEmpty());
        assertEquals(ManaKind.MIXED, a.kind());
        assertEquals(ManaKind.INORGANIC, ManaAmount.ofInorganic(100).kind());
        assertEquals(ManaKind.ORGANIC, ManaAmount.ofOrganic(100).kind());

        assertEquals(new ManaAmount(135, 338), a.scale(1.35));
        assertEquals(new ManaAmount(2, 3), ManaAmount.splitHalf(5));
        assertEquals(new ManaAmount(108, 108), ManaAmount.splitHalf(216));

        assertTrue(a.fitsInto(100, 250));
        assertFalse(a.fitsInto(99, 250));
        assertFalse(a.fitsInto(100, 249));
        assertThrows(IllegalArgumentException.class, () -> new ManaAmount(-1, 0));
    }

    @Test
    void solarConverterAlwaysUses1xMultiplierAndPausesOnOutputFull() {
        ConversionInput t5 =
                new ConversionInput(
                        "minecraft:nether_star",
                        1,
                        new ManaAmount(1_000, 1_000),
                        5,
                        10,
                        2.0,
                        "minecraft:glass_bottle");

        SolarConverterEngine engine = new SolarConverterEngine();

        // No sunlight -> pauses without progress
        ConverterTickResult noSun = engine.tick(t5, 1, false, 8_000, 8_000);
        assertEquals(ConverterStatus.NO_ENERGY_SOURCE, noSun.status());
        assertEquals(0, engine.getProgressTicks());

        // Advance 9 ticks under sunlight
        for (int i = 0; i < 9; i++) {
            ConverterTickResult running = engine.tick(t5, 1, true, 8_000, 8_000);
            assertEquals(ConverterStatus.RUNNING, running.status());
            assertFalse(running.completed());
        }
        assertEquals(9, engine.getProgressTicks());

        // Partial output tank full (inorganic ok, organic short by 1 mB) -> pauses without
        // consuming
        ConverterTickResult blocked = engine.tick(t5, 1, true, 1_000, 999);
        assertEquals(ConverterStatus.OUTPUT_FULL, blocked.status());
        assertFalse(blocked.completed());
        assertEquals(0, blocked.inputConsumed());
        assertEquals(9, engine.getProgressTicks());

        // Space clears -> completes at exact 1.0x (NOT 2.0x) and returns remainder
        ConverterTickResult done = engine.tick(t5, 1, true, 1_000, 1_000);
        assertTrue(done.completed());
        assertEquals(new ManaAmount(1_000, 1_000), done.produced());
        assertEquals(1, done.inputConsumed());
        assertEquals("minecraft:glass_bottle", done.remainderItemId());
        assertEquals(0, engine.getProgressTicks());
    }

    @Test
    void thermalTierDefaultMultipliersMatchContract() {
        assertEquals(1.0, ThermalConverterEngine.defaultTierMultiplier(1), 1e-9);
        assertEquals(1.20, ThermalConverterEngine.defaultTierMultiplier(2), 1e-9);
        assertEquals(1.35, ThermalConverterEngine.defaultTierMultiplier(3), 1e-9);
        assertEquals(1.60, ThermalConverterEngine.defaultTierMultiplier(4), 1e-9);
        assertEquals(2.00, ThermalConverterEngine.defaultTierMultiplier(5), 1e-9);

        ConversionInput ghastTear =
                new ConversionInput(
                        "minecraft:ghast_tear", 1, ManaAmount.ofOrganic(250), 3, 200, 0);
        assertEquals(ManaAmount.ofOrganic(338), ghastTear.thermalOutput());
        assertEquals(ManaAmount.ofOrganic(250), ghastTear.solarOutput());
    }

    @Test
    void thermalConverterConsumes1200HuAt100HuPerTickAndNeverWastesHeat() {
        ConversionInput t4 =
                new ConversionInput(
                        "twilightforest:fiery_blood", 1, ManaAmount.ofOrganic(750), 4, 300, 0.0);
        assertEquals(ManaAmount.ofOrganic(1_200), t4.thermalOutput());

        ThermalConverterEngine engine = new ThermalConverterEngine();

        // Idle -> wants 0 HU so adjacent heat generators don't waste fuel
        assertEquals(0, engine.wantHeat(null, 0, 16_000, 16_000));
        assertEquals(0, engine.wantHeat(t4, 0, 16_000, 16_000));

        // Output full -> wants 0 HU and pauses without consuming heat buffer
        engine.receiveHeat(500);
        assertEquals(0, engine.wantHeat(t4, 1, 16_000, 1_199));
        ConverterTickResult blocked = engine.tick(t4, 1, 16_000, 1_199);
        assertEquals(ConverterStatus.OUTPUT_FULL, blocked.status());
        assertEquals(0, blocked.heatConsumed());
        assertEquals(500, engine.getHeatBuffer());

        // Output space available -> wants up to 100 HU/t and completes in 12 ticks (1200 HU)
        assertEquals(100, engine.wantHeat(t4, 1, 16_000, 16_000));
        engine.receiveHeat(10_000);
        assertEquals(ThermalConverterEngine.MAX_HEAT_BUFFER, engine.getHeatBuffer());
        assertEquals(0, engine.wantHeat(t4, 1, 16_000, 16_000));

        int totalHeatUsed = 0;
        ConverterTickResult last = null;
        for (int tick = 1; tick <= 12; tick++) {
            last = engine.tick(t4, 1, 16_000, 16_000);
            totalHeatUsed += last.heatConsumed();
            if (tick < 12) {
                assertFalse(last.completed());
                assertEquals(ConverterStatus.RUNNING, last.status());
            }
        }
        assertTrue(last.completed());
        assertEquals(1_200, totalHeatUsed);
        assertEquals(ManaAmount.ofOrganic(1_200), last.produced());
        assertEquals(1, last.inputConsumed());
        assertNull(last.remainderItemId());
        assertEquals(ThermalConverterEngine.MAX_HEAT_BUFFER - 1_200, engine.getHeatBuffer());
    }

    @Test
    void thermalConverterAcceptsHeatOnlyOnHorizontalNonFrontSides() {
        List<HeatFace> horizontalFacings =
                List.of(HeatFace.NORTH, HeatFace.EAST, HeatFace.SOUTH, HeatFace.WEST);

        for (HeatFace facing : horizontalFacings) {
            List<HeatFace> expectedPorts =
                    List.of(facing.clockWise(), facing.counterClockWise(), facing.opposite());
            assertEquals(expectedPorts, ThermalConverterEngine.heatInputFaces(facing));
            assertEquals(3, EnumSet.copyOf(expectedPorts).size());

            for (HeatFace candidate : HeatFace.values()) {
                boolean expected = candidate.isHorizontal() && candidate != facing;
                assertEquals(
                        expected,
                        ThermalConverterEngine.acceptsHeatFrom(facing, candidate),
                        "facing=" + facing + ", candidate=" + candidate);
            }

            // Explicit rejection of front, top, bottom, and null
            assertFalse(ThermalConverterEngine.acceptsHeatFrom(facing, facing));
            assertFalse(ThermalConverterEngine.acceptsHeatFrom(facing, HeatFace.UP));
            assertFalse(ThermalConverterEngine.acceptsHeatFrom(facing, HeatFace.DOWN));
            assertFalse(ThermalConverterEngine.acceptsHeatFrom(facing, null));
        }

        // Invalid / non-horizontal machine facings yield no heat ports
        for (HeatFace invalidFacing : new HeatFace[] {null, HeatFace.UP, HeatFace.DOWN}) {
            assertTrue(ThermalConverterEngine.heatInputFaces(invalidFacing).isEmpty());
            for (HeatFace candidate : HeatFace.values()) {
                assertFalse(ThermalConverterEngine.acceptsHeatFrom(invalidFacing, candidate));
            }
        }
    }
}

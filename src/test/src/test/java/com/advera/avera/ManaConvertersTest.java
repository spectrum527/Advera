package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterFluidRouting.OutputMode;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.ConverterTickResult;
import com.advera.avera.common.mana.FluidAmount;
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

    /**
     * Regression for BUG-01 &amp; BUG-02: verifies atomic dual-tank fit check &amp; converter
     * conservation at exact-fit, 1 mB short, and near-full (7980/8000, 15980/16000) boundaries,
     * both when the sibling tank is empty and when it holds 1 mB of the other fluid.
     */
    @Test
    void dualTankNearFullAtomicityPreservesInputFluidAndHeat() {
        ConversionInput rottenFlesh =
                new ConversionInput(
                        "minecraft:rotten_flesh", 1, ManaAmount.ofOrganic(50), 1, 200, 0.0);
        ConversionInput blazeRod =
                new ConversionInput(
                        "minecraft:blaze_rod", 1, ManaAmount.ofInorganic(200), 2, 200, 0.0);
        ConversionInput netherStar =
                new ConversionInput(
                        "minecraft:nether_star", 1, new ManaAmount(1_000, 1_000), 5, 200, 2.0);

        // Solar exact fit: 7,950 + 50 == 8,000 (other tank empty) -> completes without loss
        SimDualTank solarExact = new SimDualTank(AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
        solarExact.fill(AveraConstants.ORGANIC_MANA_ID, 7_950);
        SolarConverterEngine solarExactEngine = new SolarConverterEngine();
        ConverterTickResult solarExactRes = null;
        for (int t = 0; t < 200; t++) {
            solarExactRes = solarExactEngine.tick(rottenFlesh, 1, true, solarExact::canFitAll);
        }
        assertTrue(solarExactRes.completed());
        assertEquals(1, solarExactRes.inputConsumed());
        for (FluidAmount fa : solarExactRes.producedFluids()) {
            assertEquals(fa.amountMb(), solarExact.fill(fa.fluidId(), fa.amountMb()));
        }
        assertEquals(8_000, solarExact.amountOf(AveraConstants.ORGANIC_MANA_ID));
        assertEquals(0, solarExact.amountOf(AveraConstants.INORGANIC_MANA_ID));

        // Solar 1 mB short (7,951) and original repro (7,980), with sibling tank empty AND occupied
        for (int prefill : new int[] {7_951, 7_980}) {
            for (int otherMb : new int[] {0, 1}) {
                SimDualTank tanks = new SimDualTank(AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
                tanks.fill(AveraConstants.ORGANIC_MANA_ID, prefill);
                if (otherMb > 0) {
                    tanks.fill(AveraConstants.INORGANIC_MANA_ID, otherMb);
                }
                assertFalse(
                        tanks.canFitAll(rottenFlesh.solarFluidOutputs()),
                        "prefill=" + prefill + ", otherMb=" + otherMb);
                SolarConverterEngine eng = new SolarConverterEngine();
                for (int t = 0; t < 220; t++) {
                    ConverterTickResult res = eng.tick(rottenFlesh, 1, true, tanks::canFitAll);
                    assertEquals(ConverterStatus.OUTPUT_FULL, res.status());
                    assertFalse(res.completed());
                    assertEquals(0, res.inputConsumed());
                }
                assertEquals(prefill, tanks.amountOf(AveraConstants.ORGANIC_MANA_ID));
                assertEquals(otherMb, tanks.amountOf(AveraConstants.INORGANIC_MANA_ID));
            }
        }

        // Thermal exact fit: 15,760 + 240 == 16,000 (other tank empty) -> completes cleanly
        SimDualTank thermalExact = new SimDualTank(AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
        thermalExact.fill(AveraConstants.INORGANIC_MANA_ID, 15_760);
        ThermalConverterEngine thermalExactEngine = new ThermalConverterEngine();
        int pulledTotal = 0;
        ConverterTickResult thermalExactRes = null;
        for (int t = 0; t < 20; t++) {
            int want = thermalExactEngine.wantHeat(blazeRod, 1, thermalExact::canFitAll);
            thermalExactEngine.receiveHeat(want);
            pulledTotal += want;
            thermalExactRes = thermalExactEngine.tick(blazeRod, 1, thermalExact::canFitAll);
            if (thermalExactRes.completed()) {
                break;
            }
        }
        assertTrue(thermalExactRes.completed());
        assertEquals(1_200, pulledTotal);
        for (FluidAmount fa : thermalExactRes.producedFluids()) {
            assertEquals(fa.amountMb(), thermalExact.fill(fa.fluidId(), fa.amountMb()));
        }
        assertEquals(16_000, thermalExact.amountOf(AveraConstants.INORGANIC_MANA_ID));

        // Thermal 1 mB short (15,761) & repro (15,980) for blaze_rod (240 mB) and rotten_flesh
        // (50 mB): must request 0 HU, consume 0 HU, keep input & fluids intact
        for (int prefill : new int[] {15_761, 15_980}) {
            for (int otherMb : new int[] {0, 1}) {
                SimDualTank tanks = new SimDualTank(AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
                tanks.fill(AveraConstants.INORGANIC_MANA_ID, prefill);
                if (otherMb > 0) {
                    tanks.fill(AveraConstants.ORGANIC_MANA_ID, otherMb);
                }
                ThermalConverterEngine eng = new ThermalConverterEngine();
                for (int t = 0; t < 40; t++) {
                    assertEquals(0, eng.wantHeat(blazeRod, 1, tanks::canFitAll));
                    ConverterTickResult res = eng.tick(blazeRod, 1, tanks::canFitAll);
                    assertEquals(ConverterStatus.OUTPUT_FULL, res.status());
                    assertEquals(0, res.inputConsumed());
                    assertEquals(0, res.heatConsumed());
                }
                assertEquals(0, eng.getHeatBuffer());
                assertEquals(0, eng.getHeatProgress());
                assertEquals(prefill, tanks.amountOf(AveraConstants.INORGANIC_MANA_ID));
            }
        }

        // Dual-fluid output (nether_star): inorganic fits, organic 1 mB short -> atomic reject
        SimDualTank mixed = new SimDualTank(AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
        mixed.fill(AveraConstants.INORGANIC_MANA_ID, 7_000);
        mixed.fill(AveraConstants.ORGANIC_MANA_ID, 7_001);
        assertFalse(mixed.canFitAll(netherStar.solarFluidOutputs()));

        // Duplicate fluid entries in output list: 7,960 + 30 + 30 > 8,000 -> atomic reject
        SimDualTank dup = new SimDualTank(AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
        dup.fill(AveraConstants.ORGANIC_MANA_ID, 7_960);
        assertFalse(
                dup.canFitAll(
                        List.of(
                                new FluidAmount(AveraConstants.ORGANIC_MANA_ID, 30),
                                new FluidAmount(AveraConstants.ORGANIC_MANA_ID, 30))));
    }

    @Test
    void converterFluidRoutingDefaultsPackCycleAndTankPredicates() {
        ConverterFluidRouting routing = new ConverterFluidRouting();
        assertTrue(routing.isDefault());
        assertEquals(ConverterFluidRouting.DEFAULT_PACKED, routing.pack());
        for (int face = 0; face < ConverterFluidRouting.FACE_COUNT; face++) {
            assertEquals(OutputMode.BOTH, routing.mode(face));
            assertTrue(routing.allowsAnyOutput(face));
            assertTrue(routing.allowsTank(face, 0));
            assertTrue(routing.allowsTank(face, 1));
            assertFalse(routing.allowsTank(face, 2));
        }

        // Invalid face safety
        assertEquals(OutputMode.NONE, routing.mode(-1));
        assertEquals(OutputMode.NONE, routing.mode(6));
        assertFalse(routing.allowsAnyOutput(-1));
        assertFalse(routing.allowsTank(6, 0));
        assertFalse(routing.setMode(-1, OutputMode.INORGANIC));
        assertFalse(routing.cycleMode(6, 1));
        assertFalse(routing.resetDefaults());

        // Forward cycling: BOTH -> INORGANIC -> ORGANIC -> NONE -> BOTH
        assertTrue(routing.cycleMode(ConverterFluidRouting.FACE_LEFT, 1));
        assertEquals(OutputMode.INORGANIC, routing.mode(ConverterFluidRouting.FACE_LEFT));
        assertTrue(routing.allowsTank(ConverterFluidRouting.FACE_LEFT, 0));
        assertFalse(routing.allowsTank(ConverterFluidRouting.FACE_LEFT, 1));
        assertTrue(routing.allowsAnyOutput(ConverterFluidRouting.FACE_LEFT));

        assertTrue(routing.cycleMode(ConverterFluidRouting.FACE_LEFT, 1));
        assertEquals(OutputMode.ORGANIC, routing.mode(ConverterFluidRouting.FACE_LEFT));
        assertFalse(routing.allowsTank(ConverterFluidRouting.FACE_LEFT, 0));
        assertTrue(routing.allowsTank(ConverterFluidRouting.FACE_LEFT, 1));
        assertTrue(routing.allowsAnyOutput(ConverterFluidRouting.FACE_LEFT));

        assertTrue(routing.cycleMode(ConverterFluidRouting.FACE_LEFT, 1));
        assertEquals(OutputMode.NONE, routing.mode(ConverterFluidRouting.FACE_LEFT));
        assertFalse(routing.allowsTank(ConverterFluidRouting.FACE_LEFT, 0));
        assertFalse(routing.allowsTank(ConverterFluidRouting.FACE_LEFT, 1));
        assertFalse(routing.allowsAnyOutput(ConverterFluidRouting.FACE_LEFT));

        // Backward cycling: NONE -> ORGANIC
        assertTrue(routing.cycleMode(ConverterFluidRouting.FACE_LEFT, -1));
        assertEquals(OutputMode.ORGANIC, routing.mode(ConverterFluidRouting.FACE_LEFT));

        // Configure distinct roles across all 6 faces and verify 12-bit pack/unpack round-trip
        assertTrue(routing.setMode(ConverterFluidRouting.FACE_UP, OutputMode.NONE));
        assertFalse(routing.setMode(ConverterFluidRouting.FACE_DOWN, OutputMode.BOTH));
        assertTrue(routing.setMode(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC));
        assertTrue(routing.setMode(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC));
        assertTrue(routing.setMode(ConverterFluidRouting.FACE_FRONT, OutputMode.NONE));
        assertTrue(routing.setMode(ConverterFluidRouting.FACE_BACK, OutputMode.INORGANIC));
        assertFalse(routing.setMode(ConverterFluidRouting.FACE_BACK, OutputMode.INORGANIC));
        assertFalse(routing.isDefault());

        int packed = routing.pack();
        assertEquals(0, packed & ~ConverterFluidRouting.PACKED_MASK);
        // Dirty upper bits must be stripped on unpack
        ConverterFluidRouting restored = ConverterFluidRouting.fromPacked(packed | 0xFFFFF000);
        assertEquals(routing, restored);
        assertEquals(routing.hashCode(), restored.hashCode());
        assertEquals(routing, routing.copy());

        assertTrue(restored.resetDefaults());
        assertTrue(restored.isDefault());
        assertEquals(ConverterFluidRouting.DEFAULT_PACKED, restored.pack());
    }

    /**
     * Mirrors {@code SimpleManaTank.canFitAll} / {@code fillAcross} single-tank-per-fluid rules.
     */
    private static final class SimDualTank {
        private final int capacity;
        private final String[] ids = {"", ""};
        private final int[] amts = {0, 0};

        private SimDualTank(int capacity) {
            this.capacity = capacity;
        }

        int amountOf(String fluidId) {
            int sum = 0;
            for (int i = 0; i < 2; i++) {
                if (fluidId.equals(ids[i])) {
                    sum += amts[i];
                }
            }
            return sum;
        }

        int fill(String fluidId, int incoming) {
            for (int i = 0; i < 2; i++) {
                if (amts[i] > 0 && fluidId.equals(ids[i])) {
                    int add = Math.min(incoming, capacity - amts[i]);
                    amts[i] += add;
                    return add;
                }
            }
            int preferred = AveraConstants.ORGANIC_MANA_ID.equals(fluidId) ? 1 : 0;
            int[] order = {preferred, 1 - preferred};
            for (int idx : order) {
                if (amts[idx] == 0) {
                    int add = Math.min(incoming, capacity);
                    ids[idx] = fluidId;
                    amts[idx] = add;
                    return add;
                }
            }
            return 0;
        }

        boolean canFitAll(List<FluidAmount> outputs) {
            String[] simIds = {ids[0], ids[1]};
            int[] simAmts = {amts[0], amts[1]};
            for (FluidAmount out : outputs) {
                if (out == null || out.amountMb() <= 0) {
                    continue;
                }
                int placed = -1;
                boolean foundExisting = false;
                for (int i = 0; i < 2; i++) {
                    if (simAmts[i] > 0 && out.fluidId().equals(simIds[i])) {
                        foundExisting = true;
                        if (capacity - simAmts[i] >= out.amountMb()) {
                            simAmts[i] += out.amountMb();
                            placed = i;
                        }
                        break;
                    }
                }
                if (foundExisting && placed < 0) {
                    return false;
                }
                if (placed < 0) {
                    int preferred = AveraConstants.ORGANIC_MANA_ID.equals(out.fluidId()) ? 1 : 0;
                    int[] order = {preferred, 1 - preferred};
                    for (int idx : order) {
                        if (simAmts[idx] == 0 && capacity >= out.amountMb()) {
                            simIds[idx] = out.fluidId();
                            simAmts[idx] = out.amountMb();
                            placed = idx;
                            break;
                        }
                    }
                }
                if (placed < 0) {
                    return false;
                }
            }
            return true;
        }
    }
}

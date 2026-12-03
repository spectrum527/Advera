package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.machine.SimpleManaTank;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Suite 3: Verifies Solar Mana Converter (daylight conversion + OUTPUT_FULL safety) and Thermal
 * Mana Converter (HU pull from adjacent facing Machinera {@code solid_heat_generator}s + T2 1.2x
 * thermal yield bonus).
 */
final class Suite3Converters {

    private static final int Y = QaChecks.FLOOR_Y + 1;
    private static final BlockPos SOLAR_ORGANIC_POS = new BlockPos(6, Y, 24);
    private static final BlockPos SOLAR_INORGANIC_POS = new BlockPos(8, Y, 24);
    private static final BlockPos SOLAR_FULL_POS = new BlockPos(11, Y, 24);
    private static final BlockPos THERMAL_POS = new BlockPos(18, Y, 24);
    private static final BlockPos HEAT_GEN_WEST = new BlockPos(17, Y, 24);
    private static final BlockPos HEAT_GEN_EAST = new BlockPos(19, Y, 24);

    private boolean initialized;
    private int startTick;
    private boolean sawThermalHuPull;

    boolean tick(ServerLevel level, int tick, QaChecks checks) {
        if (!initialized) {
            setup(level, checks);
            initialized = true;
            startTick = tick;
            return false;
        }

        SolarManaConverterBlockEntity solarOrg =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_ORGANIC_POS);
        SolarManaConverterBlockEntity solarInorg =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_INORGANIC_POS);
        SolarManaConverterBlockEntity solarFull =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_FULL_POS);
        ThermalManaConverterBlockEntity thermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_POS);

        if (thermal.lastHeatRate() > 0 || thermal.heatBuffer() > 0 || thermal.heatProgress() > 0) {
            sawThermalHuPull = true;
        }

        boolean solarOrgDone = solarOrg.organicMb() >= 50;
        boolean solarInorgDone = solarInorg.inorganicMb() >= 200;
        boolean thermalDone = thermal.inorganicMb() >= 240;

        if (!(solarOrgDone && solarInorgDone && thermalDone)) {
            if (tick - startTick > 500) {
                throw new AssertionError(
                        "Suite 3 timed out: solarOrg="
                                + solarOrg.organicMb()
                                + " (sun="
                                + solarOrg.sunState()
                                + "), solarInorg="
                                + solarInorg.inorganicMb()
                                + ", thermal="
                                + thermal.inorganicMb()
                                + " (huBuf="
                                + thermal.heatBuffer()
                                + ", huProg="
                                + thermal.heatProgress()
                                + ", lastHu="
                                + thermal.lastHeatRate()
                                + ")");
            }
            return false;
        }

        // Wait at least 30 ticks so solarFull definitely evaluated OUTPUT_FULL without consuming
        if (tick - startTick < 30) {
            return false;
        }

        checks.check(
                "s3.solar.rotten_flesh_organic_yield",
                solarOrg.organicMb() == 50
                        && solarOrg.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).isEmpty(),
                "organicMb=" + solarOrg.organicMb());
        checks.check(
                "s3.solar.blaze_rod_inorganic_yield",
                solarInorg.inorganicMb() == 200
                        && solarInorg.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).isEmpty(),
                "inorganicMb=" + solarInorg.inorganicMb());
        checks.check(
                "s3.thermal.hu_pull_from_mhera_heat_generator",
                sawThermalHuPull,
                "pulledHU=true");
        checks.check(
                "s3.thermal.blaze_rod_tier2_bonus",
                thermal.inorganicMb() == 240
                        && thermal.inorganicMb() > solarInorg.inorganicMb()
                        && thermal.getItem(ThermalManaConverterBlockEntity.SLOT_INPUT).isEmpty(),
                "thermalInorganicMb="
                        + thermal.inorganicMb()
                        + " vs solarInorganicMb="
                        + solarInorg.inorganicMb());
        checks.check(
                "s3.solar.output_full_safety_no_consume",
                solarFull.organicMb() == AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 20
                        && solarFull.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).getCount()
                                == 1,
                "organicMb="
                        + solarFull.organicMb()
                        + ", remainingInput="
                        + solarFull.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).getCount());

        return true;
    }

    private void setup(ServerLevel level, QaChecks checks) {
        QaChecks.placeBlock(
                level, SOLAR_ORGANIC_POS, AveraConstants.SOLAR_MANA_CONVERTER_ID, Direction.SOUTH);
        QaChecks.placeBlock(
                level,
                SOLAR_INORGANIC_POS,
                AveraConstants.SOLAR_MANA_CONVERTER_ID,
                Direction.SOUTH);
        QaChecks.placeBlock(
                level, SOLAR_FULL_POS, AveraConstants.SOLAR_MANA_CONVERTER_ID, Direction.SOUTH);
        QaChecks.placeBlock(
                level, THERMAL_POS, AveraConstants.THERMAL_MANA_CONVERTER_ID, Direction.SOUTH);

        // Two Machinera solid_heat_generators directly facing the thermal converter
        QaChecks.placeBlock(level, HEAT_GEN_WEST, "mhera:solid_heat_generator", Direction.EAST);
        QaChecks.placeBlock(level, HEAT_GEN_EAST, "mhera:solid_heat_generator", Direction.WEST);
        int coalW =
                AveraPlatform.pushItemToNeighbor(
                        level, HEAT_GEN_WEST, Direction.UP, new ItemStack(Items.COAL, 16));
        int coalE =
                AveraPlatform.pushItemToNeighbor(
                        level, HEAT_GEN_EAST, Direction.UP, new ItemStack(Items.COAL, 16));
        checks.check(
                "s3.thermal.heat_generators_fueled",
                coalW > 0 && coalE > 0,
                "coalW=" + coalW + ", coalE=" + coalE);

        SolarManaConverterBlockEntity solarOrg =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_ORGANIC_POS);
        SolarManaConverterBlockEntity solarInorg =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_INORGANIC_POS);
        SolarManaConverterBlockEntity solarFull =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_FULL_POS);
        ThermalManaConverterBlockEntity thermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_POS);

        solarOrg.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));
        solarInorg.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));
        thermal.setItem(
                ThermalManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));

        // Pre-fill solarFull's organicTank to capacity - 20 mB so rotten_flesh (50 mB) triggers
        // OUTPUT_FULL
        prefillTank(
                solarFull,
                "organicTank",
                AveraConstants.ORGANIC_MANA_ID,
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 20);
        solarFull.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));
    }

    private static void prefillTank(
            Object machine, String fieldName, String fluidId, int amountMb) {
        try {
            Field f = machine.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            SimpleManaTank tank = (SimpleManaTank) f.get(machine);
            tank.fill(fluidId, amountMb, false);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Failed to prefill tank " + fieldName, e);
        }
    }
}

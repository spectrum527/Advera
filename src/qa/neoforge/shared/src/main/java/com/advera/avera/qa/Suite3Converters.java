package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterFluidRouting.OutputMode;
import com.advera.avera.machine.ManaCasterBlockEntity;
import com.advera.avera.machine.SimpleManaTank;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.content.UpgradeIds;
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
    static final BlockPos SOLAR_FULL_POS = new BlockPos(11, Y, 24);
    private static final BlockPos THERMAL_POS = new BlockPos(18, Y, 24);
    private static final BlockPos HEAT_GEN_WEST = new BlockPos(17, Y, 24);
    private static final BlockPos HEAT_GEN_EAST = new BlockPos(19, Y, 24);

    // BUG-01 / BUG-02 boundary suite row at Z = 16
    private static final BlockPos SOLAR_EXACT_POS = new BlockPos(6, Y, 16);
    private static final BlockPos SOLAR_ONE_SHORT_POS = new BlockPos(8, Y, 16);
    private static final BlockPos SOLAR_FULL_OCCUPIED_POS = new BlockPos(10, Y, 16);
    private static final BlockPos THERMAL_EXACT_POS = new BlockPos(16, Y, 16);
    private static final BlockPos HEAT_GEN_EXACT = new BlockPos(15, Y, 16);
    private static final BlockPos THERMAL_ONE_SHORT_POS = new BlockPos(22, Y, 16);
    private static final BlockPos HEAT_GEN_ONE_SHORT = new BlockPos(21, Y, 16);
    static final BlockPos THERMAL_FULL_BLAZE_POS = new BlockPos(28, Y, 16);
    private static final BlockPos HEAT_GEN_FULL_BLAZE = new BlockPos(27, Y, 16);
    static final BlockPos THERMAL_FULL_ROTTEN_POS = new BlockPos(34, Y, 16);
    private static final BlockPos HEAT_GEN_FULL_ROTTEN = new BlockPos(33, Y, 16);
    private static final BlockPos THERMAL_FULL_OCCUPIED_POS = new BlockPos(40, Y, 16);
    private static final BlockPos HEAT_GEN_FULL_OCCUPIED = new BlockPos(39, Y, 16);

    // Per-face fluid output routing verification row at Z = 30
    private static final BlockPos SOLAR_ROUTED_POS = new BlockPos(6, Y, 30);
    private static final BlockPos THERMAL_ROUTED_POS = new BlockPos(18, Y, 30);
    private static final BlockPos THERMAL_ROUTED_LEFT_GEN = new BlockPos(17, Y, 30);
    private static final BlockPos THERMAL_ROUTED_RIGHT_GEN = new BlockPos(19, Y, 30);
    private static final BlockPos THERMAL_ROUTED_BACK_GEN = new BlockPos(18, Y, 29);

    private boolean initialized;
    private int startTick;
    private boolean sawThermalHuPull;
    private boolean sawBlockedThermalHuPull;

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
        SolarManaConverterBlockEntity solarExact =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_EXACT_POS);
        SolarManaConverterBlockEntity solarOneShort =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_ONE_SHORT_POS);
        SolarManaConverterBlockEntity solarFullOcc =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_FULL_OCCUPIED_POS);
        ThermalManaConverterBlockEntity thermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_POS);
        ThermalManaConverterBlockEntity thermalExact =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_EXACT_POS);
        ThermalManaConverterBlockEntity thermalOneShort =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_ONE_SHORT_POS);
        ThermalManaConverterBlockEntity thermalFullBlaze =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_FULL_BLAZE_POS);
        ThermalManaConverterBlockEntity thermalFullRotten =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_FULL_ROTTEN_POS);
        ThermalManaConverterBlockEntity thermalFullOcc =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_FULL_OCCUPIED_POS);

        if (thermal.lastHeatRate() > 0 || thermal.heatBuffer() > 0 || thermal.heatProgress() > 0) {
            sawThermalHuPull = true;
        }
        for (ThermalManaConverterBlockEntity blocked :
                new ThermalManaConverterBlockEntity[] {
                    thermalOneShort, thermalFullBlaze, thermalFullRotten, thermalFullOcc
                }) {
            if (blocked.lastHeatRate() > 0
                    || blocked.heatBuffer() > 0
                    || blocked.heatProgress() > 0) {
                sawBlockedThermalHuPull = true;
            }
        }

        boolean solarOrgDone = solarOrg.organicMb() >= 50;
        boolean solarInorgDone = solarInorg.inorganicMb() >= 200;
        boolean solarExactDone =
                solarExact.organicMb() >= AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY;
        boolean thermalDone = thermal.inorganicMb() >= 240;
        boolean thermalExactDone =
                thermalExact.inorganicMb() >= AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY;

        if (!(solarOrgDone && solarInorgDone && solarExactDone && thermalDone && thermalExactDone)) {
            if (tick - startTick > 500) {
                throw new AssertionError(
                        "Suite 3 timed out: solarOrg="
                                + solarOrg.organicMb()
                                + " (sun="
                                + solarOrg.sunState()
                                + "), solarInorg="
                                + solarInorg.inorganicMb()
                                + ", solarExact="
                                + solarExact.organicMb()
                                + ", thermal="
                                + thermal.inorganicMb()
                                + ", thermalExact="
                                + thermalExact.inorganicMb()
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

        // Wait at least 220 ticks so near-full solar/thermal converters pass a full cycle without
        // losing fluid, input, or heat
        if (tick - startTick < 220) {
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
                "s3.solar.exact_fit_fills_to_capacity",
                solarExact.organicMb() == AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY
                        && solarExact.inorganicMb() == 0
                        && solarExact.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).isEmpty(),
                "organicMb=" + solarExact.organicMb() + ", inorganicMb=" + solarExact.inorganicMb());
        checks.check(
                "s3.solar.one_mb_short_no_consume",
                solarOneShort.organicMb() == AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 49
                        && solarOneShort.inorganicMb() == 0
                        && solarOneShort.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).getCount()
                                == 1,
                "organicMb="
                        + solarOneShort.organicMb()
                        + ", remaining="
                        + solarOneShort
                                .getItem(SolarManaConverterBlockEntity.SLOT_INPUT)
                                .getCount());
        checks.check(
                "s3.solar.output_full_safety_no_consume",
                solarFull.organicMb() == AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 20
                        && solarFull.inorganicMb() == 0
                        && solarFull.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).getCount()
                                == 1,
                "organicMb="
                        + solarFull.organicMb()
                        + ", remainingInput="
                        + solarFull.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).getCount());
        checks.check(
                "s3.solar.output_full_occupied_sibling_no_consume",
                solarFullOcc.organicMb() == AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 20
                        && solarFullOcc.inorganicMb() == 1
                        && solarFullOcc.getItem(SolarManaConverterBlockEntity.SLOT_INPUT).getCount()
                                == 1,
                "organicMb="
                        + solarFullOcc.organicMb()
                        + ", inorganicMb="
                        + solarFullOcc.inorganicMb());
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
                "s3.thermal.exact_fit_fills_to_capacity",
                thermalExact.inorganicMb() == AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY
                        && thermalExact.organicMb() == 0
                        && thermalExact.getItem(ThermalManaConverterBlockEntity.SLOT_INPUT).isEmpty(),
                "inorganicMb="
                        + thermalExact.inorganicMb()
                        + ", organicMb="
                        + thermalExact.organicMb());
        checks.check(
                "s3.thermal.one_mb_short_preserves_input_and_hu",
                thermalOneShort.inorganicMb()
                                == AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 239
                        && thermalOneShort.organicMb() == 0
                        && thermalOneShort
                                        .getItem(ThermalManaConverterBlockEntity.SLOT_INPUT)
                                        .getCount()
                                == 1
                        && thermalOneShort.heatBuffer() == 0
                        && thermalOneShort.heatProgress() == 0,
                "inorg="
                        + thermalOneShort.inorganicMb()
                        + ", huBuf="
                        + thermalOneShort.heatBuffer()
                        + ", huProg="
                        + thermalOneShort.heatProgress());
        checks.check(
                "s3.thermal.near_full_blaze_preserves_input_and_hu",
                thermalFullBlaze.inorganicMb()
                                == AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20
                        && thermalFullBlaze.organicMb() == 0
                        && thermalFullBlaze
                                        .getItem(ThermalManaConverterBlockEntity.SLOT_INPUT)
                                        .getCount()
                                == 1
                        && thermalFullBlaze.heatBuffer() == 0
                        && thermalFullBlaze.heatProgress() == 0,
                "inorg="
                        + thermalFullBlaze.inorganicMb()
                        + ", huBuf="
                        + thermalFullBlaze.heatBuffer());
        checks.check(
                "s3.thermal.near_full_rotten_flesh_preserves_input_and_hu",
                thermalFullRotten.organicMb()
                                == AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20
                        && thermalFullRotten.inorganicMb() == 0
                        && thermalFullRotten
                                        .getItem(ThermalManaConverterBlockEntity.SLOT_INPUT)
                                        .getCount()
                                == 1
                        && thermalFullRotten.heatBuffer() == 0
                        && thermalFullRotten.heatProgress() == 0,
                "org="
                        + thermalFullRotten.organicMb()
                        + ", huBuf="
                        + thermalFullRotten.heatBuffer());
        checks.check(
                "s3.thermal.near_full_occupied_sibling_preserves_input_and_hu",
                thermalFullOcc.inorganicMb() == AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20
                        && thermalFullOcc.organicMb() == 1
                        && thermalFullOcc
                                        .getItem(ThermalManaConverterBlockEntity.SLOT_INPUT)
                                        .getCount()
                                == 1
                        && thermalFullOcc.heatBuffer() == 0
                        && thermalFullOcc.heatProgress() == 0,
                "inorg=" + thermalFullOcc.inorganicMb() + ", org=" + thermalFullOcc.organicMb());
        checks.check(
                "s3.thermal.blocked_converters_pulled_zero_hu",
                !sawBlockedThermalHuPull,
                "sawBlockedThermalHuPull=" + sawBlockedThermalHuPull);

        // Verify Solar converter per-face fluid capability routing (facing SOUTH: LEFT=WEST, RIGHT=EAST, BACK=NORTH)
        var solarPullLeftOrg =
                AveraPlatform.pullFluidFromNeighbor(
                        level,
                        SOLAR_ROUTED_POS,
                        Direction.WEST,
                        AveraConstants.ORGANIC_MANA_ID::equals,
                        500);
        var solarPullLeftInorg =
                AveraPlatform.pullFluidFromNeighbor(
                        level,
                        SOLAR_ROUTED_POS,
                        Direction.WEST,
                        AveraConstants.INORGANIC_MANA_ID::equals,
                        500);
        var solarPullRightInorg =
                AveraPlatform.pullFluidFromNeighbor(
                        level,
                        SOLAR_ROUTED_POS,
                        Direction.EAST,
                        AveraConstants.INORGANIC_MANA_ID::equals,
                        500);
        var solarPullRightOrg =
                AveraPlatform.pullFluidFromNeighbor(
                        level,
                        SOLAR_ROUTED_POS,
                        Direction.EAST,
                        AveraConstants.ORGANIC_MANA_ID::equals,
                        500);
        var solarPullBackAny =
                AveraPlatform.pullFluidFromNeighbor(
                        level, SOLAR_ROUTED_POS, Direction.NORTH, id -> true, 500);
        checks.check(
                "s3.solar.face_fluid_routing_separates_fluids",
                solarPullLeftOrg == null
                        && solarPullLeftInorg != null
                        && AveraConstants.INORGANIC_MANA_ID.equals(solarPullLeftInorg.fluidId())
                        && solarPullLeftInorg.amountMb() == 500
                        && solarPullRightInorg == null
                        && solarPullRightOrg != null
                        && AveraConstants.ORGANIC_MANA_ID.equals(solarPullRightOrg.fluidId())
                        && solarPullRightOrg.amountMb() == 500
                        && solarPullBackAny == null,
                "leftInorg="
                        + (solarPullLeftInorg == null ? 0 : solarPullLeftInorg.amountMb())
                        + ", rightOrg="
                        + (solarPullRightOrg == null ? 0 : solarPullRightOrg.amountMb())
                        + ", backAny="
                        + solarPullBackAny);

        // Verify Thermal converter Fluid Ejector Upgrade respects per-face routing
        ManaCasterBlockEntity leftReceiver =
                (ManaCasterBlockEntity) level.getBlockEntity(THERMAL_ROUTED_LEFT_GEN);
        ManaCasterBlockEntity rightReceiver =
                (ManaCasterBlockEntity) level.getBlockEntity(THERMAL_ROUTED_RIGHT_GEN);
        ManaCasterBlockEntity backReceiver =
                (ManaCasterBlockEntity) level.getBlockEntity(THERMAL_ROUTED_BACK_GEN);
        int leftInorg = fluidAmountIn(leftReceiver, AveraConstants.INORGANIC_MANA_ID);
        int leftOrg = fluidAmountIn(leftReceiver, AveraConstants.ORGANIC_MANA_ID);
        int rightInorg = fluidAmountIn(rightReceiver, AveraConstants.INORGANIC_MANA_ID);
        int rightOrg = fluidAmountIn(rightReceiver, AveraConstants.ORGANIC_MANA_ID);
        int backInorg = fluidAmountIn(backReceiver, AveraConstants.INORGANIC_MANA_ID);
        int backOrg = fluidAmountIn(backReceiver, AveraConstants.ORGANIC_MANA_ID);
        checks.check(
                "s3.thermal.face_fluid_routing_ejector_separates_fluids",
                leftReceiver != null
                        && leftInorg == 2_000
                        && leftOrg == 0
                        && rightReceiver != null
                        && rightInorg == 0
                        && rightOrg == 2_000
                        && backReceiver != null
                        && backInorg == 0
                        && backOrg == 0,
                "left="
                        + leftInorg
                        + "/"
                        + leftOrg
                        + ", right="
                        + rightInorg
                        + "/"
                        + rightOrg
                        + ", back="
                        + backInorg
                        + "/"
                        + backOrg);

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
                level, SOLAR_EXACT_POS, AveraConstants.SOLAR_MANA_CONVERTER_ID, Direction.SOUTH);
        QaChecks.placeBlock(
                level,
                SOLAR_ONE_SHORT_POS,
                AveraConstants.SOLAR_MANA_CONVERTER_ID,
                Direction.SOUTH);
        QaChecks.placeBlock(
                level,
                SOLAR_FULL_OCCUPIED_POS,
                AveraConstants.SOLAR_MANA_CONVERTER_ID,
                Direction.SOUTH);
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

        setupThermalWithHeater(level, THERMAL_EXACT_POS, HEAT_GEN_EXACT);
        setupThermalWithHeater(level, THERMAL_ONE_SHORT_POS, HEAT_GEN_ONE_SHORT);
        setupThermalWithHeater(level, THERMAL_FULL_BLAZE_POS, HEAT_GEN_FULL_BLAZE);
        setupThermalWithHeater(level, THERMAL_FULL_ROTTEN_POS, HEAT_GEN_FULL_ROTTEN);
        setupThermalWithHeater(level, THERMAL_FULL_OCCUPIED_POS, HEAT_GEN_FULL_OCCUPIED);

        SolarManaConverterBlockEntity solarOrg =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_ORGANIC_POS);
        SolarManaConverterBlockEntity solarInorg =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_INORGANIC_POS);
        SolarManaConverterBlockEntity solarFull =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_FULL_POS);
        SolarManaConverterBlockEntity solarExact =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_EXACT_POS);
        SolarManaConverterBlockEntity solarOneShort =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_ONE_SHORT_POS);
        SolarManaConverterBlockEntity solarFullOcc =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_FULL_OCCUPIED_POS);
        ThermalManaConverterBlockEntity thermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_POS);
        ThermalManaConverterBlockEntity thermalExact =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_EXACT_POS);
        ThermalManaConverterBlockEntity thermalOneShort =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_ONE_SHORT_POS);
        ThermalManaConverterBlockEntity thermalFullBlaze =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_FULL_BLAZE_POS);
        ThermalManaConverterBlockEntity thermalFullRotten =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_FULL_ROTTEN_POS);
        ThermalManaConverterBlockEntity thermalFullOcc =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_FULL_OCCUPIED_POS);

        solarOrg.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));
        solarInorg.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));
        thermal.setItem(
                ThermalManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));

        // Solar boundaries: exact fit (7,950), 1 mB short (7,951), near-full empty sibling (7,980),
        // near-full occupied sibling (7,980 + 1)
        prefillTank(
                solarExact,
                "organicTank",
                AveraConstants.ORGANIC_MANA_ID,
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 50);
        solarExact.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));

        prefillTank(
                solarOneShort,
                "organicTank",
                AveraConstants.ORGANIC_MANA_ID,
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 49);
        solarOneShort.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));

        prefillTank(
                solarFull,
                "organicTank",
                AveraConstants.ORGANIC_MANA_ID,
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 20);
        solarFull.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));

        prefillTank(
                solarFullOcc,
                "organicTank",
                AveraConstants.ORGANIC_MANA_ID,
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 20);
        prefillTank(solarFullOcc, "inorganicTank", AveraConstants.INORGANIC_MANA_ID, 1);
        solarFullOcc.setItem(
                SolarManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));

        // Thermal boundaries: exact fit (15,760), 1 mB short (15,761), near-full blaze (15,980),
        // near-full rotten flesh (15,980), near-full occupied sibling (15,980 + 1)
        prefillTank(
                thermalExact,
                "inorganicTank",
                AveraConstants.INORGANIC_MANA_ID,
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 240);
        thermalExact.setItem(
                ThermalManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));

        prefillTank(
                thermalOneShort,
                "inorganicTank",
                AveraConstants.INORGANIC_MANA_ID,
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 239);
        thermalOneShort.setItem(
                ThermalManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));

        prefillTank(
                thermalFullBlaze,
                "inorganicTank",
                AveraConstants.INORGANIC_MANA_ID,
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20);
        thermalFullBlaze.setItem(
                ThermalManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));

        prefillTank(
                thermalFullRotten,
                "organicTank",
                AveraConstants.ORGANIC_MANA_ID,
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20);
        thermalFullRotten.setItem(
                ThermalManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.ROTTEN_FLESH, 1));

        prefillTank(
                thermalFullOcc,
                "inorganicTank",
                AveraConstants.INORGANIC_MANA_ID,
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20);
        prefillTank(thermalFullOcc, "organicTank", AveraConstants.ORGANIC_MANA_ID, 1);
        thermalFullOcc.setItem(
                ThermalManaConverterBlockEntity.SLOT_INPUT, new ItemStack(Items.BLAZE_ROD, 1));

        // Per-face fluid output routing verification setups (facing SOUTH: LEFT=WEST, RIGHT=EAST, BACK=NORTH)
        QaChecks.placeBlock(
                level, SOLAR_ROUTED_POS, AveraConstants.SOLAR_MANA_CONVERTER_ID, Direction.SOUTH);
        SolarManaConverterBlockEntity solarRouted =
                (SolarManaConverterBlockEntity) level.getBlockEntity(SOLAR_ROUTED_POS);
        solarRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        solarRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        solarRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);
        prefillTank(solarRouted, "inorganicTank", AveraConstants.INORGANIC_MANA_ID, 1_000);
        prefillTank(solarRouted, "organicTank", AveraConstants.ORGANIC_MANA_ID, 1_000);

        QaChecks.placeBlock(
                level,
                THERMAL_ROUTED_POS,
                AveraConstants.THERMAL_MANA_CONVERTER_ID,
                Direction.SOUTH);
        QaChecks.placeBlock(
                level,
                THERMAL_ROUTED_LEFT_GEN,
                AveraConstants.MANA_CASTER_ID,
                Direction.SOUTH);
        QaChecks.placeBlock(
                level,
                THERMAL_ROUTED_RIGHT_GEN,
                AveraConstants.MANA_CASTER_ID,
                Direction.SOUTH);
        QaChecks.placeBlock(
                level,
                THERMAL_ROUTED_BACK_GEN,
                AveraConstants.MANA_CASTER_ID,
                Direction.SOUTH);
        ThermalManaConverterBlockEntity thermalRouted =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(THERMAL_ROUTED_POS);
        thermalRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        thermalRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        thermalRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);
        thermalRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_UP, OutputMode.NONE);
        thermalRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_DOWN, OutputMode.NONE);
        thermalRouted.setFaceFluidOutput(ConverterFluidRouting.FACE_FRONT, OutputMode.NONE);
        prefillTank(thermalRouted, "inorganicTank", AveraConstants.INORGANIC_MANA_ID, 2_000);
        prefillTank(thermalRouted, "organicTank", AveraConstants.ORGANIC_MANA_ID, 2_000);
        thermalRouted.setItem(
                ThermalManaConverterBlockEntity.SLOT_UPGRADE_START,
                AveraPlatform.itemStack(UpgradeIds.FLUID_EJECTOR, 1));
    }

    private static void setupThermalWithHeater(
            ServerLevel level, BlockPos thermalPos, BlockPos heaterPos) {
        QaChecks.placeBlock(
                level, thermalPos, AveraConstants.THERMAL_MANA_CONVERTER_ID, Direction.SOUTH);
        QaChecks.placeBlock(level, heaterPos, "mhera:solid_heat_generator", Direction.EAST);
        AveraPlatform.pushItemToNeighbor(
                level, heaterPos, Direction.UP, new ItemStack(Items.COAL, 16));
    }

    private static int fluidAmountIn(ManaCasterBlockEntity receiver, String fluidId) {
        if (receiver == null || fluidId == null || fluidId.isEmpty()) {
            return 0;
        }
        int total = 0;
        if (fluidId.equals(receiver.tank0FluidId())) {
            total += receiver.inorganicMb();
        }
        if (fluidId.equals(receiver.tank1FluidId())) {
            total += receiver.organicMb();
        }
        return total;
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

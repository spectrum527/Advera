package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Pure Java state machine for the Thermal Mana Converter ({@code avera:thermal_mana_converter}).
 *
 * <p>Pulls heat from adjacent Machinera heat generators through its three horizontal non-front side
 * ports (left, right, and back — never front, top, or bottom) up to {@value
 * #MAX_HEAT_PULL_PER_TICK} HU/t into an internal {@value #MAX_HEAT_BUFFER} HU buffer, consumes
 * {@link ConversionInput#effectiveHeatCost()} (default {@value #HEAT_PER_OPERATION} HU) per
 * operation, and applies tiered yield bonuses (T1=1.0, T2=1.20, T3=1.35, T4=1.60, T5=2.00).
 */
public final class ThermalConverterEngine {

    /** Platform-neutral 6-way block face used to define thermal heat-port connectivity. */
    public enum HeatFace {
        DOWN(false),
        UP(false),
        NORTH(true),
        SOUTH(true),
        WEST(true),
        EAST(true);

        private final boolean horizontal;

        HeatFace(boolean horizontal) {
            this.horizontal = horizontal;
        }

        public boolean isHorizontal() {
            return horizontal;
        }

        public HeatFace opposite() {
            return switch (this) {
                case DOWN -> UP;
                case UP -> DOWN;
                case NORTH -> SOUTH;
                case SOUTH -> NORTH;
                case WEST -> EAST;
                case EAST -> WEST;
            };
        }

        public HeatFace clockWise() {
            return switch (this) {
                case NORTH -> EAST;
                case EAST -> SOUTH;
                case SOUTH -> WEST;
                case WEST -> NORTH;
                default -> this;
            };
        }

        public HeatFace counterClockWise() {
            return switch (this) {
                case NORTH -> WEST;
                case WEST -> SOUTH;
                case SOUTH -> EAST;
                case EAST -> NORTH;
                default -> this;
            };
        }
    }

    public static final int MAX_HEAT_BUFFER = AveraConstants.THERMAL_HEAT_BUFFER_MAX;
    public static final int MAX_HEAT_PULL_PER_TICK = AveraConstants.THERMAL_MAX_HEAT_PULL_PER_TICK;
    public static final int HEAT_PER_OPERATION = AveraConstants.THERMAL_HEAT_PER_OPERATION;

    public static boolean acceptsHeatFrom(HeatFace machineFacing, HeatFace candidateSide) {
        if (machineFacing == null || candidateSide == null || !machineFacing.isHorizontal()) {
            return false;
        }
        return candidateSide.isHorizontal() && candidateSide != machineFacing;
    }

    public static List<HeatFace> heatInputFaces(HeatFace machineFacing) {
        if (machineFacing == null || !machineFacing.isHorizontal()) {
            return List.of();
        }
        return List.of(
                machineFacing.clockWise(),
                machineFacing.counterClockWise(),
                machineFacing.opposite());
    }

    private int heatBuffer;
    private int heatProgress;
    private int activeHeatTarget = HEAT_PER_OPERATION;
    private String activeItemId;

    public static double defaultTierMultiplier(int tier) {
        return switch (tier) {
            case 1 -> 1.0;
            case 2 -> 1.20;
            case 3 -> 1.35;
            case 4 -> 1.60;
            default -> tier >= 5 ? 2.00 : 1.0;
        };
    }

    /** Computes how many HU the converter should request this tick (legacy dual-tank check). */
    public int wantHeat(
            ConversionInput input,
            int availableInputCount,
            int inorganicFreeMb,
            int organicFreeMb) {
        return wantHeat(
                input,
                availableInputCount,
                outputs ->
                        input != null
                                && input.thermalOutput().fitsInto(inorganicFreeMb, organicFreeMb));
    }

    /**
     * Computes how many HU the converter should request this tick with a generic fluid fit check.
     */
    public int wantHeat(
            ConversionInput input,
            int availableInputCount,
            Predicate<List<FluidAmount>> outputFitsCheck) {
        if (input == null || availableInputCount < input.inputCount()) {
            return 0;
        }
        if (outputFitsCheck == null || !outputFitsCheck.test(input.thermalFluidOutputs())) {
            return 0;
        }
        int headroom = MAX_HEAT_BUFFER - heatBuffer;
        if (headroom <= 0) {
            return 0;
        }
        return Math.min(MAX_HEAT_PULL_PER_TICK, headroom);
    }

    /**
     * Adds pulled heat units into the internal heat buffer, clamped to {@link #MAX_HEAT_BUFFER}.
     */
    public int receiveHeat(int heatUnits) {
        if (heatUnits <= 0) {
            return 0;
        }
        int accepted = Math.min(heatUnits, MAX_HEAT_BUFFER - heatBuffer);
        heatBuffer += accepted;
        return accepted;
    }

    /** Advances the thermal converter by one server tick (legacy dual-tank check). */
    public ConverterTickResult tick(
            ConversionInput input,
            int availableInputCount,
            int inorganicFreeMb,
            int organicFreeMb) {
        return tick(
                input,
                availableInputCount,
                outputs ->
                        input != null
                                && input.thermalOutput().fitsInto(inorganicFreeMb, organicFreeMb));
    }

    /** Advances the thermal converter by one server tick with generic fluid fit check. */
    public ConverterTickResult tick(
            ConversionInput input,
            int availableInputCount,
            Predicate<List<FluidAmount>> outputFitsCheck) {
        if (input == null || availableInputCount < input.inputCount()) {
            resetProgress();
            return ConverterTickResult.idle();
        }

        int heatCost = input.effectiveHeatCost();
        if (!Objects.equals(activeItemId, input.itemId()) || activeHeatTarget != heatCost) {
            heatProgress = 0;
            activeItemId = input.itemId();
            activeHeatTarget = heatCost;
        }

        List<FluidAmount> expectedFluids = input.thermalFluidOutputs();
        if (outputFitsCheck == null || !outputFitsCheck.test(expectedFluids)) {
            return ConverterTickResult.outputFull();
        }

        if (heatBuffer <= 0) {
            return ConverterTickResult.noEnergy();
        }

        int remainingHeatNeeded = Math.max(1, heatCost - heatProgress);
        int draw = Math.min(heatBuffer, Math.min(MAX_HEAT_PULL_PER_TICK, remainingHeatNeeded));
        heatBuffer -= draw;
        heatProgress += draw;

        if (heatProgress >= heatCost) {
            heatProgress = 0;
            return ConverterTickResult.completed(
                    input.thermalOutput(),
                    expectedFluids,
                    input.inputCount(),
                    input.remainderItemId(),
                    draw);
        }
        return ConverterTickResult.running(draw);
    }

    /** Resets active conversion heat progress without discarding stored heat buffer. */
    public void resetProgress() {
        heatProgress = 0;
        activeHeatTarget = HEAT_PER_OPERATION;
        activeItemId = null;
    }

    public int getHeatBuffer() {
        return heatBuffer;
    }

    public void setHeatBuffer(int heatBuffer) {
        this.heatBuffer = Math.max(0, Math.min(MAX_HEAT_BUFFER, heatBuffer));
    }

    public int getHeatProgress() {
        return heatProgress;
    }

    public void setHeatProgress(int heatProgress) {
        this.heatProgress = Math.max(0, heatProgress);
    }

    public int getActiveHeatTarget() {
        return Math.max(1, activeHeatTarget);
    }

    public void setActiveHeatTarget(int activeHeatTarget) {
        this.activeHeatTarget = activeHeatTarget > 0 ? activeHeatTarget : HEAT_PER_OPERATION;
    }

    public double progressRatio() {
        return Math.min(1.0, (double) heatProgress / Math.max(1, activeHeatTarget));
    }

    public String getActiveItemId() {
        return activeItemId;
    }

    public void setActiveItemId(String activeItemId) {
        this.activeItemId = activeItemId;
    }
}

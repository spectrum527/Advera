package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java state machine for the Thermal Mana Converter ({@code avera:thermal_mana_converter}).
 *
 * <p>Pulls heat from adjacent Machinera heat generators through its three horizontal non-front side
 * ports (left, right, and back — never front, top, or bottom) up to {@value
 * #MAX_HEAT_PULL_PER_TICK} HU/t into an internal {@value #MAX_HEAT_BUFFER} HU buffer, consumes
 * {@value #HEAT_PER_OPERATION} HU per operation, and applies tiered yield bonuses (T1=1.0, T2=1.20,
 * T3=1.35, T4=1.60, T5=2.00). Reports {@link #wantHeat(ConversionInput, int, int, int) wantHeat ==
 * 0} whenever idle or output tanks are full so adjacent heat generators never waste fuel.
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

    /**
     * Returns whether the Thermal Mana Converter facing {@code machineFacing} exposes a usable heat
     * input port on {@code candidateSide}.
     *
     * <p>Heat input ports live on the three horizontal non-front side faces (left, right, and
     * back). Front ({@code machineFacing}), top ({@link HeatFace#UP}), and bottom ({@link
     * HeatFace#DOWN}) never accept heat.
     *
     * @param machineFacing horizontal front facing of the converter
     * @param candidateSide world face of the converter being queried
     * @return {@code true} iff {@code candidateSide} is an active side heat-input port
     */
    public static boolean acceptsHeatFrom(HeatFace machineFacing, HeatFace candidateSide) {
        if (machineFacing == null || candidateSide == null || !machineFacing.isHorizontal()) {
            return false;
        }
        return candidateSide.isHorizontal() && candidateSide != machineFacing;
    }

    /**
     * Returns the ordered list of heat-input side faces (left, right, back) for a converter facing
     * {@code machineFacing}, or an empty list if {@code machineFacing} is null or non-horizontal.
     *
     * @param machineFacing horizontal front facing of the converter
     * @return immutable list of accepted side heat-input faces
     */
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
    private String activeItemId;

    /**
     * Returns the default thermal output multiplier for a material tier.
     *
     * @param tier material tier (1..5)
     * @return multiplier ({@code 1.0, 1.20, 1.35, 1.60, 2.00})
     */
    public static double defaultTierMultiplier(int tier) {
        return switch (tier) {
            case 1 -> 1.0;
            case 2 -> 1.20;
            case 3 -> 1.35;
            case 4 -> 1.60;
            default -> tier >= 5 ? 2.00 : 1.0;
        };
    }

    /**
     * Computes how many HU the converter should request from adjacent heat generators this tick.
     *
     * <p>Returns {@code 0} when no valid input is ready or when output tanks cannot fit the full
     * output, preventing adjacent heat generators from burning fuel idly.
     *
     * @param input resolved conversion recipe, or {@code null}
     * @param availableInputCount stack count in the input slot
     * @param inorganicFreeMb free space in inorganic tank (mB)
     * @param organicFreeMb free space in organic tank (mB)
     * @return desired HU pull in {@code [0, MAX_HEAT_PULL_PER_TICK]}
     */
    public int wantHeat(
            ConversionInput input,
            int availableInputCount,
            int inorganicFreeMb,
            int organicFreeMb) {
        if (input == null || availableInputCount < input.inputCount()) {
            return 0;
        }
        if (!input.thermalOutput().fitsInto(inorganicFreeMb, organicFreeMb)) {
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
     *
     * @param heatUnits non-negative HU pulled from adjacent heat sources
     * @return actual HU accepted
     */
    public int receiveHeat(int heatUnits) {
        if (heatUnits <= 0) {
            return 0;
        }
        int accepted = Math.min(heatUnits, MAX_HEAT_BUFFER - heatBuffer);
        heatBuffer += accepted;
        return accepted;
    }

    /**
     * Advances the thermal converter by one server tick.
     *
     * @param input resolved conversion recipe, or {@code null}
     * @param availableInputCount stack count in the input slot
     * @param inorganicFreeMb free space in inorganic tank (mB)
     * @param organicFreeMb free space in organic tank (mB)
     * @return tick outcome describing status, consumed HU, and any completed output
     */
    public ConverterTickResult tick(
            ConversionInput input,
            int availableInputCount,
            int inorganicFreeMb,
            int organicFreeMb) {
        if (input == null || availableInputCount < input.inputCount()) {
            resetProgress();
            return ConverterTickResult.idle();
        }

        if (!Objects.equals(activeItemId, input.itemId())) {
            heatProgress = 0;
            activeItemId = input.itemId();
        }

        ManaAmount expectedOutput = input.thermalOutput();
        if (!expectedOutput.fitsInto(inorganicFreeMb, organicFreeMb)) {
            return ConverterTickResult.outputFull();
        }

        if (heatBuffer <= 0) {
            return ConverterTickResult.noEnergy();
        }

        int remainingHeatNeeded = HEAT_PER_OPERATION - heatProgress;
        int draw = Math.min(heatBuffer, Math.min(MAX_HEAT_PULL_PER_TICK, remainingHeatNeeded));
        heatBuffer -= draw;
        heatProgress += draw;

        if (heatProgress >= HEAT_PER_OPERATION) {
            heatProgress = 0;
            return ConverterTickResult.completed(
                    expectedOutput, input.inputCount(), input.remainderItemId(), draw);
        }
        return ConverterTickResult.running(draw);
    }

    /** Resets active conversion heat progress without discarding stored heat buffer. */
    public void resetProgress() {
        heatProgress = 0;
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
        this.heatProgress = Math.max(0, Math.min(HEAT_PER_OPERATION, heatProgress));
    }

    public double progressRatio() {
        return (double) heatProgress / HEAT_PER_OPERATION;
    }

    public String getActiveItemId() {
        return activeItemId;
    }

    public void setActiveItemId(String activeItemId) {
        this.activeItemId = activeItemId;
    }
}

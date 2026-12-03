package com.advera.avera.common.mana;

/**
 * Outcome of ticking {@link SolarConverterEngine} or {@link ThermalConverterEngine}.
 *
 * @param status operational status on this tick
 * @param completed whether a full conversion completed on this tick
 * @param produced mana fluids produced on completion ({@link ManaAmount#ZERO} otherwise)
 * @param inputConsumed number of input items to consume ({@code 0} unless completed)
 * @param remainderItemId optional remainder item ID to return on completion (nullable)
 * @param heatConsumed heat units consumed from the thermal buffer on this tick ({@code 0} for
 *     solar)
 */
public record ConverterTickResult(
        ConverterStatus status,
        boolean completed,
        ManaAmount produced,
        int inputConsumed,
        String remainderItemId,
        int heatConsumed) {

    public static ConverterTickResult idle() {
        return new ConverterTickResult(ConverterStatus.IDLE, false, ManaAmount.ZERO, 0, null, 0);
    }

    public static ConverterTickResult noEnergy() {
        return new ConverterTickResult(
                ConverterStatus.NO_ENERGY_SOURCE, false, ManaAmount.ZERO, 0, null, 0);
    }

    public static ConverterTickResult outputFull() {
        return new ConverterTickResult(
                ConverterStatus.OUTPUT_FULL, false, ManaAmount.ZERO, 0, null, 0);
    }

    public static ConverterTickResult running(int heatConsumed) {
        return new ConverterTickResult(
                ConverterStatus.RUNNING, false, ManaAmount.ZERO, 0, null, heatConsumed);
    }

    public static ConverterTickResult completed(
            ManaAmount produced, int inputConsumed, String remainderItemId, int heatConsumed) {
        return new ConverterTickResult(
                ConverterStatus.RUNNING,
                true,
                produced,
                inputConsumed,
                remainderItemId,
                heatConsumed);
    }
}

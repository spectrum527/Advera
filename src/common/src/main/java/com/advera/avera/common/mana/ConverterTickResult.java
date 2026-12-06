package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;
import java.util.ArrayList;
import java.util.List;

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
 * @param producedFluids generalized list of fluids produced on completion (empty unless completed)
 */
public record ConverterTickResult(
        ConverterStatus status,
        boolean completed,
        ManaAmount produced,
        int inputConsumed,
        String remainderItemId,
        int heatConsumed,
        List<FluidAmount> producedFluids) {

    public ConverterTickResult {
        produced = produced == null ? ManaAmount.ZERO : produced;
        if (producedFluids == null || producedFluids.isEmpty()) {
            if (completed && !produced.isEmpty()) {
                List<FluidAmount> synthesized = new ArrayList<>(2);
                if (produced.inorganicMb() > 0) {
                    synthesized.add(
                            new FluidAmount(
                                    AveraConstants.INORGANIC_MANA_ID, produced.inorganicMb()));
                }
                if (produced.organicMb() > 0) {
                    synthesized.add(
                            new FluidAmount(AveraConstants.ORGANIC_MANA_ID, produced.organicMb()));
                }
                producedFluids = List.copyOf(synthesized);
            } else {
                producedFluids = List.of();
            }
        } else {
            producedFluids = List.copyOf(producedFluids);
        }
    }

    /** Backwards-compatible 6-argument constructor. */
    public ConverterTickResult(
            ConverterStatus status,
            boolean completed,
            ManaAmount produced,
            int inputConsumed,
            String remainderItemId,
            int heatConsumed) {
        this(status, completed, produced, inputConsumed, remainderItemId, heatConsumed, List.of());
    }

    public static ConverterTickResult idle() {
        return new ConverterTickResult(
                ConverterStatus.IDLE, false, ManaAmount.ZERO, 0, null, 0, List.of());
    }

    public static ConverterTickResult noEnergy() {
        return new ConverterTickResult(
                ConverterStatus.NO_ENERGY_SOURCE, false, ManaAmount.ZERO, 0, null, 0, List.of());
    }

    public static ConverterTickResult outputFull() {
        return new ConverterTickResult(
                ConverterStatus.OUTPUT_FULL, false, ManaAmount.ZERO, 0, null, 0, List.of());
    }

    public static ConverterTickResult running(int heatConsumed) {
        return new ConverterTickResult(
                ConverterStatus.RUNNING, false, ManaAmount.ZERO, 0, null, heatConsumed, List.of());
    }

    public static ConverterTickResult completed(
            ManaAmount produced, int inputConsumed, String remainderItemId, int heatConsumed) {
        return new ConverterTickResult(
                ConverterStatus.RUNNING,
                true,
                produced,
                inputConsumed,
                remainderItemId,
                heatConsumed,
                List.of());
    }

    public static ConverterTickResult completed(
            ManaAmount produced,
            List<FluidAmount> producedFluids,
            int inputConsumed,
            String remainderItemId,
            int heatConsumed) {
        return new ConverterTickResult(
                ConverterStatus.RUNNING,
                true,
                produced,
                inputConsumed,
                remainderItemId,
                heatConsumed,
                producedFluids);
    }
}

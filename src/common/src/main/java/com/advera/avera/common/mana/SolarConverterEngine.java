package com.advera.avera.common.mana;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Pure Java state machine for the Solar Mana Converter ({@code avera:solar_mana_converter}).
 *
 * <p>Always converts at a fixed {@code 1.0x} multiplier regardless of material tier and pauses in
 * {@link ConverterStatus#OUTPUT_FULL} without consuming input when output tanks cannot hold the
 * full output.
 */
public final class SolarConverterEngine {

    private int progressTicks;
    private String activeItemId;

    /** Advances the converter by one server tick using inorganic/organic free tank capacities. */
    public ConverterTickResult tick(
            ConversionInput input,
            int availableInputCount,
            boolean hasSunlight,
            int inorganicFreeMb,
            int organicFreeMb) {
        return tick(
                input,
                availableInputCount,
                hasSunlight,
                outputs -> {
                    if (input == null) {
                        return false;
                    }
                    return input.solarOutput().fitsInto(inorganicFreeMb, organicFreeMb);
                });
    }

    /**
     * Generalized tick supporting custom {@link ConversionInput#fluidOutputs()} via a tank-fit
     * predicate.
     */
    public ConverterTickResult tick(
            ConversionInput input,
            int availableInputCount,
            boolean hasSunlight,
            Predicate<List<FluidAmount>> outputFitsCheck) {
        if (input == null || availableInputCount < input.inputCount()) {
            resetProgress();
            return ConverterTickResult.idle();
        }

        if (!Objects.equals(activeItemId, input.itemId())) {
            progressTicks = 0;
            activeItemId = input.itemId();
        }

        List<FluidAmount> expectedFluids = input.solarFluidOutputs();
        if (outputFitsCheck == null || !outputFitsCheck.test(expectedFluids)) {
            return ConverterTickResult.outputFull();
        }

        if (!hasSunlight) {
            return ConverterTickResult.noEnergy();
        }

        progressTicks++;
        if (progressTicks >= input.baseTicks()) {
            progressTicks = 0;
            return ConverterTickResult.completed(
                    input.solarOutput(),
                    expectedFluids,
                    input.inputCount(),
                    input.remainderItemId(),
                    0);
        }
        return ConverterTickResult.running(0);
    }

    /** Resets active conversion progress. */
    public void resetProgress() {
        progressTicks = 0;
        activeItemId = null;
    }

    public int getProgressTicks() {
        return progressTicks;
    }

    public void setProgressTicks(int progressTicks) {
        this.progressTicks = Math.max(0, progressTicks);
    }

    public String getActiveItemId() {
        return activeItemId;
    }

    public void setActiveItemId(String activeItemId) {
        this.activeItemId = activeItemId;
    }
}

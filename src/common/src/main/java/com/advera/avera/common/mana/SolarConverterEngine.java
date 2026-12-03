package com.advera.avera.common.mana;

import java.util.Objects;

/**
 * Pure Java state machine for the Solar Mana Converter ({@code avera:solar_mana_converter}).
 *
 * <p>Always converts at a fixed {@code 1.0x} multiplier regardless of material tier and pauses in
 * {@link ConverterStatus#OUTPUT_FULL} without consuming input when either output tank cannot hold
 * the full output.
 */
public final class SolarConverterEngine {

    private int progressTicks;
    private String activeItemId;

    /**
     * Advances the converter by one server tick.
     *
     * @param input resolved conversion recipe for the input slot, or {@code null} if invalid
     * @param availableInputCount stack count currently in the input slot
     * @param hasSunlight whether direct sky sunlight is currently available
     * @param inorganicFreeMb remaining free capacity in the inorganic tank (mB)
     * @param organicFreeMb remaining free capacity in the organic tank (mB)
     * @return tick outcome describing status and any completed production
     */
    public ConverterTickResult tick(
            ConversionInput input,
            int availableInputCount,
            boolean hasSunlight,
            int inorganicFreeMb,
            int organicFreeMb) {
        if (input == null || availableInputCount < input.inputCount()) {
            resetProgress();
            return ConverterTickResult.idle();
        }

        if (!Objects.equals(activeItemId, input.itemId())) {
            progressTicks = 0;
            activeItemId = input.itemId();
        }

        ManaAmount expectedOutput = input.solarOutput();
        if (!expectedOutput.fitsInto(inorganicFreeMb, organicFreeMb)) {
            return ConverterTickResult.outputFull();
        }

        if (!hasSunlight) {
            return ConverterTickResult.noEnergy();
        }

        progressTicks++;
        if (progressTicks >= input.baseTicks()) {
            progressTicks = 0;
            return ConverterTickResult.completed(
                    expectedOutput, input.inputCount(), input.remainderItemId(), 0);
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

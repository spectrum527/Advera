package com.advera.avera.common.mana;

import java.util.Objects;

/**
 * Data-driven monster material conversion entry for Solar and Thermal Mana Converters.
 *
 * @param itemId item ID or {@code #tag} reference
 * @param inputCount number of input items consumed per operation
 * @param baseOutput base output at 1.0x multiplier (used directly by Solar Mana Converter)
 * @param tier material tier (1..5)
 * @param baseTicks solar conversion duration in ticks
 * @param thermalBonusMultiplier explicit thermal yield multiplier; when {@code <= 0}, the default
 *     tier multiplier from {@link ThermalConverterEngine#defaultTierMultiplier(int)} is used
 * @param remainderItemId optional container remainder returned upon completion (e.g. glass bottle)
 * @param requiredMod optional mod ID guard
 */
public record ConversionInput(
        String itemId,
        int inputCount,
        ManaAmount baseOutput,
        int tier,
        int baseTicks,
        double thermalBonusMultiplier,
        String remainderItemId,
        String requiredMod) {

    public ConversionInput {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(baseOutput, "baseOutput");
        if (itemId.isBlank()) {
            throw new IllegalArgumentException("itemId must not be blank");
        }
        if (inputCount < 1) {
            throw new IllegalArgumentException("inputCount must be >= 1: " + inputCount);
        }
        if (tier < 1) {
            throw new IllegalArgumentException("tier must be >= 1: " + tier);
        }
        if (baseTicks < 1) {
            throw new IllegalArgumentException("baseTicks must be >= 1: " + baseTicks);
        }
    }

    /** Convenience constructor without remainder or mod guard. */
    public ConversionInput(
            String itemId,
            int inputCount,
            ManaAmount baseOutput,
            int tier,
            int baseTicks,
            double thermalBonusMultiplier) {
        this(itemId, inputCount, baseOutput, tier, baseTicks, thermalBonusMultiplier, null, null);
    }

    /** Convenience constructor with optional remainder and no mod guard. */
    public ConversionInput(
            String itemId,
            int inputCount,
            ManaAmount baseOutput,
            int tier,
            int baseTicks,
            double thermalBonusMultiplier,
            String remainderItemId) {
        this(
                itemId,
                inputCount,
                baseOutput,
                tier,
                baseTicks,
                thermalBonusMultiplier,
                remainderItemId,
                null);
    }

    /**
     * Returns whether {@link #itemId()} is a tag reference prefixed with {@code #}.
     *
     * @return {@code true} if tag reference
     */
    public boolean isTag() {
        return itemId.startsWith("#");
    }

    /**
     * Returns the Solar Mana Converter output (always {@code 1.0x} regardless of tier).
     *
     * @return solar output mana amount
     */
    public ManaAmount solarOutput() {
        return baseOutput;
    }

    /**
     * Returns the effective Thermal Mana Converter multiplier for this entry.
     *
     * @return multiplier ({@code thermalBonusMultiplier} if positive, otherwise tier default)
     */
    public double effectiveThermalMultiplier() {
        return thermalBonusMultiplier > 0.0
                ? thermalBonusMultiplier
                : ThermalConverterEngine.defaultTierMultiplier(tier);
    }

    /**
     * Returns the Thermal Mana Converter output with tier bonus applied.
     *
     * @return scaled thermal output mana amount
     */
    public ManaAmount thermalOutput() {
        return baseOutput.scale(effectiveThermalMultiplier());
    }
}

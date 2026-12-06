package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data-driven monster material conversion entry for Solar and Thermal Mana Converters.
 *
 * <p>Supports legacy {@link ManaAmount} outputs as well as optional generic {@code fluidOutputs}
 * lists and custom thermal {@code heatCost} overrides.
 *
 * @param itemId item ID or {@code #tag} reference
 * @param inputCount number of input items consumed per operation
 * @param baseOutput base inorganic/organic output at 1.0x multiplier
 * @param tier material tier (1..5)
 * @param baseTicks solar conversion duration in ticks
 * @param thermalBonusMultiplier explicit thermal yield multiplier; when {@code <= 0}, the default
 *     tier multiplier from {@link ThermalConverterEngine#defaultTierMultiplier(int)} is used
 * @param remainderItemId optional container remainder returned upon completion (e.g. glass bottle)
 * @param requiredMod optional mod ID guard
 * @param fluidOutputs optional generic fluid output list (when empty, synthesized from {@code
 *     baseOutput})
 * @param heatCost optional Thermal Mana Converter heat cost in HU ({@code <= 0} uses {@link
 *     ThermalConverterEngine#HEAT_PER_OPERATION})
 */
public record ConversionInput(
        String itemId,
        int inputCount,
        ManaAmount baseOutput,
        int tier,
        int baseTicks,
        double thermalBonusMultiplier,
        String remainderItemId,
        String requiredMod,
        List<FluidAmount> fluidOutputs,
        int heatCost) {

    public ConversionInput {
        Objects.requireNonNull(itemId, "itemId");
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
        if (fluidOutputs == null || fluidOutputs.isEmpty()) {
            fluidOutputs = List.of();
            Objects.requireNonNull(baseOutput, "baseOutput");
        } else {
            fluidOutputs =
                    fluidOutputs.stream().filter(fa -> fa != null && fa.amountMb() > 0).toList();
            if (baseOutput == null) {
                int inorg = 0;
                int org = 0;
                for (FluidAmount fa : fluidOutputs) {
                    if (AveraConstants.INORGANIC_MANA_ID.equals(fa.fluidId())) {
                        inorg += fa.amountMb();
                    } else if (AveraConstants.ORGANIC_MANA_ID.equals(fa.fluidId())) {
                        org += fa.amountMb();
                    }
                }
                baseOutput = new ManaAmount(inorg, org);
            }
        }
        if (remainderItemId != null && remainderItemId.isBlank()) {
            remainderItemId = null;
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
        if (heatCost < 0) {
            heatCost = 0;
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
        this(
                itemId,
                inputCount,
                baseOutput,
                tier,
                baseTicks,
                thermalBonusMultiplier,
                null,
                null,
                List.of(),
                0);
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
                null,
                List.of(),
                0);
    }

    /** Backwards-compatible 8-argument constructor. */
    public ConversionInput(
            String itemId,
            int inputCount,
            ManaAmount baseOutput,
            int tier,
            int baseTicks,
            double thermalBonusMultiplier,
            String remainderItemId,
            String requiredMod) {
        this(
                itemId,
                inputCount,
                baseOutput,
                tier,
                baseTicks,
                thermalBonusMultiplier,
                remainderItemId,
                requiredMod,
                List.of(),
                0);
    }

    /** Returns whether {@link #itemId()} is a tag reference prefixed with {@code #}. */
    public boolean isTag() {
        return itemId.startsWith("#");
    }

    /** Returns whether this conversion declares custom generic fluid outputs. */
    public boolean hasCustomFluidOutputs() {
        if (fluidOutputs.isEmpty()) {
            return false;
        }
        for (FluidAmount fa : fluidOutputs) {
            if (!AveraConstants.INORGANIC_MANA_ID.equals(fa.fluidId())
                    && !AveraConstants.ORGANIC_MANA_ID.equals(fa.fluidId())) {
                return true;
            }
        }
        return false;
    }

    /** Returns the Solar Mana Converter output (always {@code 1.0x} regardless of tier). */
    public ManaAmount solarOutput() {
        return baseOutput;
    }

    /** Returns the effective Thermal Mana Converter multiplier for this entry. */
    public double effectiveThermalMultiplier() {
        return thermalBonusMultiplier > 0.0
                ? thermalBonusMultiplier
                : ThermalConverterEngine.defaultTierMultiplier(tier);
    }

    /** Returns the Thermal Mana Converter output with tier bonus applied. */
    public ManaAmount thermalOutput() {
        return baseOutput.scale(effectiveThermalMultiplier());
    }

    /** Returns the effective Thermal heat cost in HU (defaults to 1200 HU). */
    public int effectiveHeatCost() {
        return heatCost > 0 ? heatCost : ThermalConverterEngine.HEAT_PER_OPERATION;
    }

    /** Returns generalized fluid outputs for the Solar Mana Converter (1.0x). */
    public List<FluidAmount> solarFluidOutputs() {
        if (!fluidOutputs.isEmpty()) {
            return fluidOutputs;
        }
        return toFluidList(baseOutput);
    }

    /** Returns generalized fluid outputs for the Thermal Mana Converter (tier-scaled). */
    public List<FluidAmount> thermalFluidOutputs() {
        if (!fluidOutputs.isEmpty()) {
            double mult = effectiveThermalMultiplier();
            List<FluidAmount> scaled = new ArrayList<>(fluidOutputs.size());
            for (FluidAmount fa : fluidOutputs) {
                FluidAmount s = fa.scale(mult);
                if (s.amountMb() > 0) {
                    scaled.add(s);
                }
            }
            return List.copyOf(scaled);
        }
        return toFluidList(thermalOutput());
    }

    private static List<FluidAmount> toFluidList(ManaAmount mana) {
        if (mana == null || mana.isEmpty()) {
            return List.of();
        }
        List<FluidAmount> list = new ArrayList<>(2);
        if (mana.inorganicMb() > 0) {
            list.add(new FluidAmount(AveraConstants.INORGANIC_MANA_ID, mana.inorganicMb()));
        }
        if (mana.organicMb() > 0) {
            list.add(new FluidAmount(AveraConstants.ORGANIC_MANA_ID, mana.organicMb()));
        }
        return List.copyOf(list);
    }
}

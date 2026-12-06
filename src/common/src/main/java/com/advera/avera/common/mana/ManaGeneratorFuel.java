package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;
import java.util.Objects;

/**
 * Data-driven fuel specification for the Mana Fluid Generator ({@code avera:mana_fluid_generator}).
 *
 * <p>Supports both single-fluid fuels ({@code fluidB == null} / {@code rateB == 0}) and dual-fluid
 * resonance fuels ({@code fluidB != null} and {@code rateB > 0}).
 *
 * @param id unique fuel recipe ID (e.g. {@code "avera:dual_resonance"})
 * @param fluidA primary fluid registry ID
 * @param rateA primary fluid consumption rate in mB/t ({@code >= 1})
 * @param fluidB optional secondary resonance fluid registry ID ({@code null} for single-fluid)
 * @param rateB secondary fluid consumption rate in mB/t ({@code 0} for single-fluid, {@code >= 1}
 *     for dual-fluid)
 * @param euPerTick EU generated per tick while burning this fuel ({@code >= 1})
 * @param displayKey localization key for GUI / telemetry / JEI display
 * @param requiredMod optional mod ID guard
 */
public record ManaGeneratorFuel(
        String id,
        String fluidA,
        int rateA,
        String fluidB,
        int rateB,
        int euPerTick,
        String displayKey,
        String requiredMod) {

    public ManaGeneratorFuel {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fluidA, "fluidA");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Fuel id must not be blank");
        }
        if (fluidA.isBlank()) {
            throw new IllegalArgumentException("fluidA must not be blank: " + id);
        }
        if (rateA < 1) {
            throw new IllegalArgumentException("rateA must be >= 1: " + id);
        }
        if (fluidB != null && fluidB.isBlank()) {
            fluidB = null;
        }
        if (fluidB == null) {
            rateB = 0;
        } else {
            if (rateB < 1) {
                throw new IllegalArgumentException("rateB must be >= 1 when fluidB is set: " + id);
            }
            if (fluidA.equals(fluidB)) {
                throw new IllegalArgumentException(
                        "fluidB must differ from fluidA for dual resonance fuel: " + id);
            }
        }
        if (euPerTick < 1) {
            throw new IllegalArgumentException("euPerTick must be >= 1: " + id);
        }
        if (displayKey == null || displayKey.isBlank()) {
            int colon = id.indexOf(':');
            String path = colon >= 0 ? id.substring(colon + 1) : id;
            displayKey = "gui.avera.generator.mode." + path;
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
    }

    /** Convenience factory for a single-fluid generator fuel. */
    public static ManaGeneratorFuel single(
            String id,
            String fluidId,
            int rateMbPerTick,
            int euPerTick,
            String displayKey,
            String requiredMod) {
        return new ManaGeneratorFuel(
                id, fluidId, rateMbPerTick, null, 0, euPerTick, displayKey, requiredMod);
    }

    /** Convenience factory for a dual-fluid resonance generator fuel. */
    public static ManaGeneratorFuel dual(
            String id,
            String fluidA,
            int rateA,
            String fluidB,
            int rateB,
            int euPerTick,
            String displayKey,
            String requiredMod) {
        return new ManaGeneratorFuel(
                id, fluidA, rateA, fluidB, rateB, euPerTick, displayKey, requiredMod);
    }

    /** Returns whether this fuel consumes two distinct fluids in resonance. */
    public boolean isDualFluid() {
        return fluidB != null && rateB > 0;
    }

    /** Returns whether this fuel references the given fluid ID as either primary or secondary. */
    public boolean usesFluid(String fluidId) {
        if (fluidId == null || fluidId.isBlank()) {
            return false;
        }
        return fluidA.equals(fluidId) || (fluidB != null && fluidB.equals(fluidId));
    }

    /** Returns total millibuckets consumed per tick across both channels. */
    public int totalRateMb() {
        return rateA + rateB;
    }

    /** Returns energy density in EU per mB of total consumed fluid. */
    public double euPerMb() {
        return (double) euPerTick / Math.max(1, totalRateMb());
    }

    /**
     * Maps this fuel to a legacy {@link ManaGeneratorMode} for backwards-compatible GUI / API
     * consumers.
     */
    public ManaGeneratorMode toLegacyMode() {
        if (ManaFuelRegistry.DUAL_RESONANCE_ID.equals(id)) {
            return ManaGeneratorMode.DUAL_RESONANCE;
        }
        if (ManaFuelRegistry.INORGANIC_BURST_ID.equals(id)) {
            return ManaGeneratorMode.INORGANIC_BURST;
        }
        if (ManaFuelRegistry.ORGANIC_ENDURANCE_ID.equals(id)) {
            return ManaGeneratorMode.ORGANIC_ENDURANCE;
        }
        if (isDualFluid()) {
            return ManaGeneratorMode.DUAL_RESONANCE;
        }
        if (AveraConstants.ORGANIC_MANA_ID.equals(fluidA)) {
            return ManaGeneratorMode.ORGANIC_ENDURANCE;
        }
        return ManaGeneratorMode.INORGANIC_BURST;
    }

    /** Returns whether this entry is one of the three unmodified built-in Advera mana fuels. */
    public boolean isBuiltInStandardManaFuel() {
        if (ManaFuelRegistry.DUAL_RESONANCE_ID.equals(id)
                && AveraConstants.INORGANIC_MANA_ID.equals(fluidA)
                && rateA == ManaGeneratorEngine.DUAL_INORGANIC_RATE_MB
                && AveraConstants.ORGANIC_MANA_ID.equals(fluidB)
                && rateB == ManaGeneratorEngine.DUAL_ORGANIC_RATE_MB
                && euPerTick == ManaGeneratorEngine.DUAL_EU_PER_TICK) {
            return true;
        }
        if (ManaFuelRegistry.INORGANIC_BURST_ID.equals(id)
                && AveraConstants.INORGANIC_MANA_ID.equals(fluidA)
                && rateA == ManaGeneratorEngine.INORGANIC_RATE_MB
                && !isDualFluid()
                && euPerTick == ManaGeneratorEngine.INORGANIC_EU_PER_TICK) {
            return true;
        }
        return ManaFuelRegistry.ORGANIC_ENDURANCE_ID.equals(id)
                && AveraConstants.ORGANIC_MANA_ID.equals(fluidA)
                && rateA == ManaGeneratorEngine.ORGANIC_RATE_MB
                && !isDualFluid()
                && euPerTick == ManaGeneratorEngine.ORGANIC_EU_PER_TICK;
    }
}

package com.advera.avera.common.mana;

import java.util.Objects;

/**
 * Immutable generic fluid volume pair ({@code fluidId}, {@code amountMb}) used across extensible
 * Advera recipes, generator fuels, converters, fabricators, and executioner yields.
 *
 * @param fluidId full fluid registry ID (e.g. {@code "avera:inorganic_mana"})
 * @param amountMb volume in millibuckets ({@code >= 0})
 */
public record FluidAmount(String fluidId, int amountMb) {

    public FluidAmount {
        Objects.requireNonNull(fluidId, "fluidId");
        if (fluidId.isBlank()) {
            throw new IllegalArgumentException("fluidId must not be blank");
        }
        if (amountMb < 0) {
            throw new IllegalArgumentException("amountMb must be non-negative: " + amountMb);
        }
    }

    /** Returns whether this fluid volume is empty ({@code amountMb == 0}). */
    public boolean isEmpty() {
        return amountMb == 0;
    }

    /** Scales the fluid amount by a non-negative finite multiplier using {@link Math#round}. */
    public FluidAmount scale(double multiplier) {
        if (multiplier < 0.0 || Double.isNaN(multiplier) || Double.isInfinite(multiplier)) {
            throw new IllegalArgumentException("multiplier must be finite and >= 0: " + multiplier);
        }
        return new FluidAmount(fluidId, (int) Math.round(amountMb * multiplier));
    }
}

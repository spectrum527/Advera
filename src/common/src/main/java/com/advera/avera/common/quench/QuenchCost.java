package com.advera.avera.common.quench;

import com.advera.avera.common.mana.ManaAmount;

/**
 * Resource and energy cost for advancing a weapon to a specific quench enchantment tier.
 *
 * @param targetLevel target level ({@code 1}, {@code 2}, or {@code 3})
 * @param inorganicMb required {@code avera:inorganic_mana} in mB
 * @param organicMb required {@code avera:organic_mana} in mB
 * @param totalFe total FE consumed over the full operation
 * @param durationTicks base processing duration in ticks
 */
public record QuenchCost(
        int targetLevel, int inorganicMb, int organicMb, int totalFe, int durationTicks) {

    public QuenchCost {
        if (targetLevel < 1) {
            throw new IllegalArgumentException("targetLevel must be >= 1: " + targetLevel);
        }
        if (inorganicMb < 0 || organicMb < 0 || totalFe < 0 || durationTicks < 1) {
            throw new IllegalArgumentException("Invalid quench cost parameters");
        }
    }

    /** Returns the base FE/t draw ({@code totalFe / durationTicks}). */
    public int fePerTick() {
        return totalFe / durationTicks;
    }

    /** Returns the dual-fluid cost as a {@link ManaAmount}. */
    public ManaAmount fluidCost() {
        return new ManaAmount(inorganicMb, organicMb);
    }
}

package com.advera.avera.common.mana;

/** Operating mode of the Mana Fluid Generator ({@code avera:mana_fluid_generator}). */
public enum ManaGeneratorMode {
    /** No fuel available or internal EU buffer is completely full. */
    IDLE(0),
    /** Burning Inorganic Mana only: 2 mB/t -> 160 EU/t (80 EU/mB). */
    INORGANIC_BURST(160),
    /** Burning Organic Mana only: 1 mB/t -> 100 EU/t (100 EU/mB). */
    ORGANIC_ENDURANCE(100),
    /** Burning Inorganic + Organic Mana together: 2 + 1 mB/t -> 360 EU/t (120 EU/mB). */
    DUAL_RESONANCE(360);

    private final int maxEuPerTick;

    ManaGeneratorMode(int maxEuPerTick) {
        this.maxEuPerTick = maxEuPerTick;
    }

    /**
     * Returns the nominal maximum output rate in EU/t for this mode.
     *
     * @return max EU/t
     */
    public int maxEuPerTick() {
        return maxEuPerTick;
    }
}

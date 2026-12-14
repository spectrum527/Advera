package com.advera.avera.common.mana;

/** Operating mode of the Mana Fluid Generator ({@code avera:mana_fluid_generator}). */
public enum ManaGeneratorMode {
    /** No fuel available or internal FE buffer is completely full. */
    IDLE(0),
    /** Burning Inorganic Mana only: 2 mB/t -> 640 FE/t (320 FE/mB). */
    INORGANIC_BURST(ManaGeneratorEngine.INORGANIC_FE_PER_TICK),
    /** Burning Organic Mana only: 1 mB/t -> 400 FE/t (400 FE/mB). */
    ORGANIC_ENDURANCE(ManaGeneratorEngine.ORGANIC_FE_PER_TICK),
    /** Burning Inorganic + Organic Mana together: 2 + 1 mB/t -> 1,440 FE/t (480 FE/mB). */
    DUAL_RESONANCE(ManaGeneratorEngine.DUAL_FE_PER_TICK);

    private final int maxFePerTick;

    ManaGeneratorMode(int maxFePerTick) {
        this.maxFePerTick = maxFePerTick;
    }

    /**
     * Returns the nominal maximum output rate in FE/t for this mode.
     *
     * @return max FE/t
     */
    public int maxFePerTick() {
        return maxFePerTick;
    }
}

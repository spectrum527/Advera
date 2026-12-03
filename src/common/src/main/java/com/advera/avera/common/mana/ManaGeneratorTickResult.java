package com.advera.avera.common.mana;

/**
 * Outcome of ticking {@link ManaGeneratorEngine} for one server tick.
 *
 * @param mode operating mode for this tick
 * @param inorganicConsumedMb whole millibuckets drained from the inorganic mana tank
 * @param organicConsumedMb whole millibuckets drained from the organic mana tank
 * @param euGenerated EU generated and ready to insert into the internal buffer
 */
public record ManaGeneratorTickResult(
        ManaGeneratorMode mode, int inorganicConsumedMb, int organicConsumedMb, int euGenerated) {

    public static ManaGeneratorTickResult idle() {
        return new ManaGeneratorTickResult(ManaGeneratorMode.IDLE, 0, 0, 0);
    }
}

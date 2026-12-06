package com.advera.avera.common.alchemy;

import java.util.Objects;

/**
 * Data-driven condensation recipe for the Mana Bomb Maker ({@code avera:mana_bomb_maker}).
 *
 * @param id unique recipe ID (e.g. {@code "avera:unstable_mana_bomb"})
 * @param fluidId required input fluid registry ID (default {@code "avera:unstable_mana"})
 * @param fluidMb fluid consumed per craft in mB ({@code >= 1})
 * @param euPerTick base EU/t draw before overclocker scaling ({@code >= 1})
 * @param durationTicks base processing time in ticks before overclocker scaling ({@code >= 1})
 * @param outputItemId produced item registry ID (default {@code "avera:unstable_mana_bomb"})
 * @param outputCount items produced per craft ({@code >= 1})
 * @param requiredMod optional mod ID guard
 */
public record BombMakerRecipe(
        String id,
        String fluidId,
        int fluidMb,
        int euPerTick,
        int durationTicks,
        String outputItemId,
        int outputCount,
        String requiredMod) {

    public BombMakerRecipe {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fluidId, "fluidId");
        Objects.requireNonNull(outputItemId, "outputItemId");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Recipe id must not be blank");
        }
        if (fluidId.isBlank()) {
            throw new IllegalArgumentException("fluidId must not be blank: " + id);
        }
        if (fluidMb < 1) {
            throw new IllegalArgumentException("fluidMb must be >= 1: " + id);
        }
        if (euPerTick < 1) {
            throw new IllegalArgumentException("euPerTick must be >= 1: " + id);
        }
        if (durationTicks < 1) {
            throw new IllegalArgumentException("durationTicks must be >= 1: " + id);
        }
        if (outputItemId.isBlank() || outputCount < 1) {
            throw new IllegalArgumentException("Invalid output for bomb recipe: " + id);
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
    }

    /** Returns base total EU cost ({@code euPerTick * durationTicks}). */
    public int totalEu() {
        return euPerTick * durationTicks;
    }
}

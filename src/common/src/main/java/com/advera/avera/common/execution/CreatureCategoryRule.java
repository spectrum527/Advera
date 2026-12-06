package com.advera.avera.common.execution;

import com.advera.avera.common.mana.FluidAmount;
import java.util.List;
import java.util.Objects;

/**
 * Data-driven creature classification and optional custom fluid yield override from {@code
 * data/*\/avera_data/creature_categories/*.json}.
 *
 * @param entityId entity type registry ID
 * @param category creature mana category
 * @param inorganicWeight inorganic share weight for {@link CreatureCategory#HYBRID} (default 0.5)
 * @param organicWeight organic share weight for {@link CreatureCategory#HYBRID} (default 0.5)
 * @param requiredMod optional mod ID guard
 * @param fluidOutputs optional explicit custom fluid outputs overriding the default mana formula
 *     when non-empty
 * @param yieldMultiplier optional multiplier applied to computed fluid yields ({@code <= 0}
 *     defaults to {@code 1.0})
 */
public record CreatureCategoryRule(
        String entityId,
        CreatureCategory category,
        double inorganicWeight,
        double organicWeight,
        String requiredMod,
        List<FluidAmount> fluidOutputs,
        double yieldMultiplier) {

    public CreatureCategoryRule {
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(category, "category");
        if (entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
        if (inorganicWeight < 0.0 || organicWeight < 0.0) {
            throw new IllegalArgumentException("Hybrid weights must be non-negative");
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
        if (fluidOutputs == null || fluidOutputs.isEmpty()) {
            fluidOutputs = List.of();
        } else {
            fluidOutputs =
                    fluidOutputs.stream().filter(fa -> fa != null && fa.amountMb() > 0).toList();
        }
        if (Double.isNaN(yieldMultiplier)
                || Double.isInfinite(yieldMultiplier)
                || yieldMultiplier <= 0.0) {
            yieldMultiplier = 1.0;
        }
    }

    /** Convenience constructor for non-hybrid rules or equal 50/50 hybrids. */
    public CreatureCategoryRule(String entityId, CreatureCategory category, String requiredMod) {
        this(entityId, category, 0.5, 0.5, requiredMod, List.of(), 1.0);
    }

    /** Backwards-compatible 5-argument constructor. */
    public CreatureCategoryRule(
            String entityId,
            CreatureCategory category,
            double inorganicWeight,
            double organicWeight,
            String requiredMod) {
        this(entityId, category, inorganicWeight, organicWeight, requiredMod, List.of(), 1.0);
    }

    /** Returns whether this rule defines explicit custom fluid outputs. */
    public boolean hasCustomFluidOutputs() {
        return !fluidOutputs.isEmpty();
    }
}

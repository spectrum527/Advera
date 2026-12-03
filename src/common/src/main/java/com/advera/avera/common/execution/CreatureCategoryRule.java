package com.advera.avera.common.execution;

import java.util.Objects;

/**
 * Data-driven creature classification override from {@code
 * data/avera/avera_data/creature_categories/*.json}.
 *
 * @param entityId entity type registry ID
 * @param category creature mana category
 * @param inorganicWeight inorganic share weight for {@link CreatureCategory#HYBRID} (default 0.5)
 * @param organicWeight organic share weight for {@link CreatureCategory#HYBRID} (default 0.5)
 * @param requiredMod optional mod ID guard
 */
public record CreatureCategoryRule(
        String entityId,
        CreatureCategory category,
        double inorganicWeight,
        double organicWeight,
        String requiredMod) {

    public CreatureCategoryRule {
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(category, "category");
        if (entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
        if (inorganicWeight < 0.0 || organicWeight < 0.0) {
            throw new IllegalArgumentException("Hybrid weights must be non-negative");
        }
    }

    /** Convenience constructor for non-hybrid rules or equal 50/50 hybrids. */
    public CreatureCategoryRule(String entityId, CreatureCategory category, String requiredMod) {
        this(entityId, category, 0.5, 0.5, requiredMod);
    }
}

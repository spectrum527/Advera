package com.advera.avera.common.mold;

import java.util.Objects;

/**
 * Data-driven imprinting rule defining whether and how an item can be imprinted in the Mold Press.
 *
 * @param targetItemId target item registry ID
 * @param category casting or assembling mold category
 * @param durabilityKind infinite or fragile artifact durability
 * @param maxUses maximum uses for fragile molds ({@code 0} for infinite)
 * @param clayBalls clay balls required to imprint ({@code 4} default normal, {@code 16} default
 *     fragile)
 * @param requiredMod optional mod ID guard
 */
public record MoldRule(
        String targetItemId,
        MoldCategory category,
        MoldDurabilityKind durabilityKind,
        int maxUses,
        int clayBalls,
        String requiredMod) {

    public MoldRule {
        Objects.requireNonNull(targetItemId, "targetItemId");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(durabilityKind, "durabilityKind");
        if (targetItemId.isBlank()) {
            throw new IllegalArgumentException("targetItemId must not be blank");
        }
        if (durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT && maxUses < 1) {
            throw new IllegalArgumentException("Fragile rule maxUses must be >= 1: " + maxUses);
        }
        if (clayBalls <= 0) {
            clayBalls =
                    durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT
                            ? MoldPressEngine.FRAGILE_CLAY_COST
                            : MoldPressEngine.NORMAL_CLAY_COST;
        }
    }

    /**
     * Emits a clean, freshly imprinted {@link MoldBlueprint} carrying only the target registry ID.
     *
     * @return fresh mold blueprint
     */
    public MoldBlueprint toBlueprint() {
        return durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT
                ? MoldBlueprint.fragile(targetItemId, category, maxUses)
                : MoldBlueprint.infinite(targetItemId, category);
    }
}

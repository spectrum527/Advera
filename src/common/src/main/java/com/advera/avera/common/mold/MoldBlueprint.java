package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure, sanitized blueprint stored on a mold item ({@code avera:mold_blueprint}).
 *
 * <p>Records only the clean registry ID {@code targetItemId}—never enchantments, damage, custom
 * names, or entity UUID NBT/Data Components.
 *
 * @param targetItemId sanitized target item registry ID
 * @param category casting or assembling category
 * @param durabilityKind infinite or fragile artifact
 * @param maxUses maximum uses for fragile molds ({@code 0} for infinite molds)
 * @param remainingUses remaining uses for fragile molds ({@code 0} for infinite molds)
 */
public record MoldBlueprint(
        String targetItemId,
        MoldCategory category,
        MoldDurabilityKind durabilityKind,
        int maxUses,
        int remainingUses) {

    public MoldBlueprint {
        Objects.requireNonNull(targetItemId, "targetItemId");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(durabilityKind, "durabilityKind");
        if (targetItemId.isBlank()) {
            throw new IllegalArgumentException("targetItemId must not be blank");
        }
        if (durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT) {
            if (maxUses < 1) {
                throw new IllegalArgumentException("Fragile mold maxUses must be >= 1: " + maxUses);
            }
            if (remainingUses < 0 || remainingUses > maxUses) {
                throw new IllegalArgumentException(
                        "Fragile mold remainingUses out of range [0,"
                                + maxUses
                                + "]: "
                                + remainingUses);
            }
        } else {
            maxUses = 0;
            remainingUses = 0;
        }
    }

    /** Creates an infinite-use blueprint. */
    public static MoldBlueprint infinite(String targetItemId, MoldCategory category) {
        return new MoldBlueprint(targetItemId, category, MoldDurabilityKind.INFINITE, 0, 0);
    }

    /** Creates a fresh fragile artifact blueprint with full uses remaining. */
    public static MoldBlueprint fragile(String targetItemId, MoldCategory category, int maxUses) {
        return new MoldBlueprint(
                targetItemId, category, MoldDurabilityKind.FRAGILE_ARTIFACT, maxUses, maxUses);
    }

    /** Returns whether this blueprint belongs to a fragile artifact mold. */
    public boolean isFragile() {
        return durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT;
    }

    /**
     * Consumes one fabrication use of this mold.
     *
     * <p>Infinite molds return {@code Optional.of(this)}. Fragile molds decrement {@code
     * remainingUses} by 1 and return {@link Optional#empty()} when uses reach 0 (shattering).
     *
     * @return updated blueprint if still intact, or empty if shattered
     */
    public Optional<MoldBlueprint> consumeUse() {
        if (durabilityKind == MoldDurabilityKind.INFINITE) {
            return Optional.of(this);
        }
        int next = remainingUses - 1;
        if (next <= 0) {
            return Optional.empty();
        }
        return Optional.of(
                new MoldBlueprint(targetItemId, category, durabilityKind, maxUses, next));
    }

    /**
     * Returns the wear fraction in {@code [0.0, 1.0]} ({@code 0.0} = pristine / infinite, {@code
     * 1.0} = depleted).
     *
     * @return damage ratio
     */
    public double damageRatio() {
        if (!isFragile() || maxUses <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, 1.0 - ((double) remainingUses / maxUses)));
    }

    /**
     * Returns the remaining durability fraction in {@code [0.0, 1.0]} ({@code 1.0} = pristine /
     * infinite).
     *
     * @return remaining ratio
     */
    public double remainingRatio() {
        if (!isFragile() || maxUses <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, (double) remainingUses / maxUses));
    }

    /**
     * Resolves the canonical Advera mold item ID corresponding to this blueprint's category and
     * durability kind.
     *
     * @return one of the four {@code avera:*_mold} item IDs
     */
    public String moldItemId() {
        if (isFragile()) {
            return category == MoldCategory.CASTING
                    ? AveraConstants.FRAGILE_CASTING_MOLD_ID
                    : AveraConstants.FRAGILE_ASSEMBLY_MOLD_ID;
        }
        return category == MoldCategory.CASTING
                ? AveraConstants.CASTING_MOLD_ID
                : AveraConstants.ASSEMBLY_MOLD_ID;
    }
}

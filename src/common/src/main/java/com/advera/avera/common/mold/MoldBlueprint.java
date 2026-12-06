package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure, sanitized blueprint stored on a mold item ({@code avera:mold_blueprint}).
 *
 * <p>Records only the clean registry ID {@code targetItemId}—never enchantments, damage, custom
 * names, or entity UUID NBT/Data Components. Supports both legacy {@link MoldCategory} and
 * extensible {@link MoldType} IDs registered in {@link MoldTypeRegistry}.
 *
 * @param targetItemId sanitized target item registry ID
 * @param category legacy casting or assembling category
 * @param durabilityKind infinite or fragile artifact
 * @param maxUses maximum uses for fragile molds ({@code 0} for infinite molds)
 * @param remainingUses remaining uses for fragile molds ({@code 0} for infinite molds)
 * @param moldTypeId extensible mold type ID (defaults to {@code category.serializedName()})
 */
public record MoldBlueprint(
        String targetItemId,
        MoldCategory category,
        MoldDurabilityKind durabilityKind,
        int maxUses,
        int remainingUses,
        String moldTypeId) {

    public MoldBlueprint {
        Objects.requireNonNull(targetItemId, "targetItemId");
        Objects.requireNonNull(durabilityKind, "durabilityKind");
        if (targetItemId.isBlank()) {
            throw new IllegalArgumentException("targetItemId must not be blank");
        }
        if (moldTypeId == null || moldTypeId.isBlank()) {
            Objects.requireNonNull(category, "category");
            moldTypeId = category.serializedName();
        } else {
            moldTypeId = moldTypeId.trim().toLowerCase(Locale.ROOT);
            if (category == null) {
                category =
                        MoldTypeRegistry.findById(moldTypeId)
                                .map(MoldType::toLegacyCategory)
                                .orElse(MoldCategory.ASSEMBLING);
            }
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

    /** Backwards-compatible 5-argument constructor using {@link MoldCategory}. */
    public MoldBlueprint(
            String targetItemId,
            MoldCategory category,
            MoldDurabilityKind durabilityKind,
            int maxUses,
            int remainingUses) {
        this(
                targetItemId,
                category,
                durabilityKind,
                maxUses,
                remainingUses,
                category == null ? null : category.serializedName());
    }

    /** Creates an infinite-use blueprint. */
    public static MoldBlueprint infinite(String targetItemId, MoldCategory category) {
        return new MoldBlueprint(targetItemId, category, MoldDurabilityKind.INFINITE, 0, 0);
    }

    /** Creates an infinite-use blueprint bound to an extensible {@link MoldType} ID. */
    public static MoldBlueprint infiniteForType(String targetItemId, String moldTypeId) {
        MoldCategory cat =
                MoldTypeRegistry.findById(moldTypeId)
                        .map(MoldType::toLegacyCategory)
                        .orElse(MoldCategory.ASSEMBLING);
        return new MoldBlueprint(targetItemId, cat, MoldDurabilityKind.INFINITE, 0, 0, moldTypeId);
    }

    /** Creates a fresh fragile artifact blueprint with full uses remaining. */
    public static MoldBlueprint fragile(String targetItemId, MoldCategory category, int maxUses) {
        return new MoldBlueprint(
                targetItemId, category, MoldDurabilityKind.FRAGILE_ARTIFACT, maxUses, maxUses);
    }

    /** Creates a fresh fragile artifact blueprint bound to an extensible {@link MoldType} ID. */
    public static MoldBlueprint fragileForType(
            String targetItemId, String moldTypeId, int maxUses) {
        MoldCategory cat =
                MoldTypeRegistry.findById(moldTypeId)
                        .map(MoldType::toLegacyCategory)
                        .orElse(MoldCategory.ASSEMBLING);
        return new MoldBlueprint(
                targetItemId,
                cat,
                MoldDurabilityKind.FRAGILE_ARTIFACT,
                maxUses,
                maxUses,
                moldTypeId);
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
                new MoldBlueprint(
                        targetItemId, category, durabilityKind, maxUses, next, moldTypeId));
    }

    /** Returns the wear fraction in {@code [0.0, 1.0]}. */
    public double damageRatio() {
        if (!isFragile() || maxUses <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, 1.0 - ((double) remainingUses / maxUses)));
    }

    /** Returns the remaining durability fraction in {@code [0.0, 1.0]}. */
    public double remainingRatio() {
        if (!isFragile() || maxUses <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, (double) remainingUses / maxUses));
    }

    /** Resolves the mold item registry ID via {@link MoldTypeRegistry} (with built-in fallback). */
    public String moldItemId() {
        Optional<MoldType> type = MoldTypeRegistry.findById(moldTypeId);
        if (type.isPresent()) {
            return type.get().moldItemId(durabilityKind);
        }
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

package com.advera.avera.common.mold;

import java.util.Locale;
import java.util.Objects;

/**
 * Data-driven imprinting rule defining whether and how an item can be imprinted in the Mold Press.
 *
 * <p>Supports optional overrides for custom {@link MoldType} IDs, press consumable item/count,
 * EU/t, and base imprinting duration while keeping 100% compatibility with default clay ball and LV
 * parameters.
 *
 * @param targetItemId target item registry ID
 * @param category legacy casting or assembling mold category
 * @param durabilityKind infinite or fragile artifact durability
 * @param maxUses maximum uses for fragile molds ({@code 0} for infinite)
 * @param clayBalls consumable item count required to imprint ({@code 4} default normal, {@code 16}
 *     default fragile)
 * @param requiredMod optional mod ID guard
 * @param moldTypeId extensible mold type ID (defaults to {@code category.serializedName()})
 * @param consumableItemId optional press consumable item ID override (defaults to {@code
 *     minecraft:clay_ball} or the {@link MoldType}'s default)
 * @param euPerTick optional EU/t override ({@code <= 0} uses {@link
 *     MoldPressEngine#DEFAULT_EU_PER_TICK})
 * @param durationTicks optional duration override in ticks ({@code <= 0} uses {@link
 *     MoldPressEngine#DEFAULT_DURATION_TICKS})
 */
public record MoldRule(
        String targetItemId,
        MoldCategory category,
        MoldDurabilityKind durabilityKind,
        int maxUses,
        int clayBalls,
        String requiredMod,
        String moldTypeId,
        String consumableItemId,
        int euPerTick,
        int durationTicks) {

    public MoldRule {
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
        if (durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT && maxUses < 1) {
            throw new IllegalArgumentException("Fragile rule maxUses must be >= 1: " + maxUses);
        }
        if (clayBalls <= 0) {
            clayBalls =
                    MoldTypeRegistry.findById(moldTypeId)
                            .map(t -> t.defaultConsumableCount(durabilityKind))
                            .orElse(
                                    durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT
                                            ? MoldPressEngine.FRAGILE_CLAY_COST
                                            : MoldPressEngine.NORMAL_CLAY_COST);
        }
        if (consumableItemId != null && consumableItemId.isBlank()) {
            consumableItemId = null;
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
        if (euPerTick < 0) {
            euPerTick = 0;
        }
        if (durationTicks < 0) {
            durationTicks = 0;
        }
    }

    /** Backwards-compatible 6-argument constructor using default clay consumable and LV timing. */
    public MoldRule(
            String targetItemId,
            MoldCategory category,
            MoldDurabilityKind durabilityKind,
            int maxUses,
            int clayBalls,
            String requiredMod) {
        this(
                targetItemId,
                category,
                durabilityKind,
                maxUses,
                clayBalls,
                requiredMod,
                category == null ? null : category.serializedName(),
                null,
                0,
                0);
    }

    /** Returns the resolved press consumable item ID (defaults to {@code minecraft:clay_ball}). */
    public String effectiveConsumableItemId() {
        if (consumableItemId != null && !consumableItemId.isBlank()) {
            return consumableItemId;
        }
        return MoldTypeRegistry.findById(moldTypeId)
                .map(MoldType::defaultConsumableItemId)
                .orElse(MoldType.DEFAULT_CONSUMABLE_ITEM_ID);
    }

    /** Returns the required consumable count (alias of {@link #clayBalls()}). */
    public int effectiveConsumableCount() {
        return clayBalls;
    }

    /**
     * Returns effective EU/t draw (falling back to {@link MoldPressEngine#DEFAULT_EU_PER_TICK}).
     */
    public int effectiveEuPerTick() {
        return euPerTick > 0 ? euPerTick : MoldPressEngine.DEFAULT_EU_PER_TICK;
    }

    /**
     * Returns effective base duration in ticks (falling back to {@link
     * MoldPressEngine#DEFAULT_DURATION_TICKS}).
     */
    public int effectiveDurationTicks() {
        return durationTicks > 0 ? durationTicks : MoldPressEngine.DEFAULT_DURATION_TICKS;
    }

    /**
     * Emits a clean, freshly imprinted {@link MoldBlueprint} carrying only the target registry ID.
     */
    public MoldBlueprint toBlueprint() {
        return durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT
                ? new MoldBlueprint(
                        targetItemId,
                        category,
                        MoldDurabilityKind.FRAGILE_ARTIFACT,
                        maxUses,
                        maxUses,
                        moldTypeId)
                : new MoldBlueprint(
                        targetItemId, category, MoldDurabilityKind.INFINITE, 0, 0, moldTypeId);
    }
}

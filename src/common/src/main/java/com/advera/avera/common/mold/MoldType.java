package com.advera.avera.common.mold;

import java.util.Locale;
import java.util.Objects;

/**
 * Extensible mold category definition decoupling the Mold Press and Fabricators from the closed
 * two-element {@link MoldCategory} enum.
 *
 * <p>Built-in types {@code casting} ({@code avera:mana_caster}) and {@code assembling} ({@code
 * avera:mana_assembler}) are pre-registered in {@link MoldTypeRegistry}. External addons may
 * register additional {@link MoldType} definitions for custom mold items and fabrication machines.
 *
 * @param id unique mold type identifier (e.g. {@code "casting"}, {@code "assembling"}, or {@code
 *     "addon:forging"})
 * @param machinePath target fabricator machine path or ID (e.g. {@code "mana_caster"})
 * @param normalMoldItemId item registry ID for infinite-use molds of this type
 * @param fragileMoldItemId item registry ID for fragile artifact molds of this type
 * @param defaultConsumableItemId default press consumable item ID (e.g. {@code
 *     "minecraft:clay_ball"})
 * @param defaultNormalConsumableCount default consumable count for infinite molds
 * @param defaultFragileConsumableCount default consumable count for fragile molds
 */
public record MoldType(
        String id,
        String machinePath,
        String normalMoldItemId,
        String fragileMoldItemId,
        String defaultConsumableItemId,
        int defaultNormalConsumableCount,
        int defaultFragileConsumableCount) {

    public static final String DEFAULT_CONSUMABLE_ITEM_ID = "minecraft:clay_ball";

    public MoldType {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(machinePath, "machinePath");
        Objects.requireNonNull(normalMoldItemId, "normalMoldItemId");
        Objects.requireNonNull(fragileMoldItemId, "fragileMoldItemId");
        id = id.trim().toLowerCase(Locale.ROOT);
        machinePath = machinePath.trim();
        if (id.isBlank()) {
            throw new IllegalArgumentException("MoldType id must not be blank");
        }
        if (machinePath.isBlank()) {
            throw new IllegalArgumentException("machinePath must not be blank: " + id);
        }
        if (normalMoldItemId.isBlank() || fragileMoldItemId.isBlank()) {
            throw new IllegalArgumentException("Mold item IDs must not be blank: " + id);
        }
        if (defaultConsumableItemId == null || defaultConsumableItemId.isBlank()) {
            defaultConsumableItemId = DEFAULT_CONSUMABLE_ITEM_ID;
        }
        if (defaultNormalConsumableCount < 1) {
            defaultNormalConsumableCount = MoldPressEngine.NORMAL_CLAY_COST;
        }
        if (defaultFragileConsumableCount < 1) {
            defaultFragileConsumableCount = MoldPressEngine.FRAGILE_CLAY_COST;
        }
    }

    /** Convenience constructor using standard clay ball consumable defaults. */
    public MoldType(
            String id, String machinePath, String normalMoldItemId, String fragileMoldItemId) {
        this(
                id,
                machinePath,
                normalMoldItemId,
                fragileMoldItemId,
                DEFAULT_CONSUMABLE_ITEM_ID,
                MoldPressEngine.NORMAL_CLAY_COST,
                MoldPressEngine.FRAGILE_CLAY_COST);
    }

    /** Returns the mold item ID corresponding to {@code durabilityKind}. */
    public String moldItemId(MoldDurabilityKind durabilityKind) {
        return durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT
                ? fragileMoldItemId
                : normalMoldItemId;
    }

    /** Returns the default press consumable count for {@code durabilityKind}. */
    public int defaultConsumableCount(MoldDurabilityKind durabilityKind) {
        return durabilityKind == MoldDurabilityKind.FRAGILE_ARTIFACT
                ? defaultFragileConsumableCount
                : defaultNormalConsumableCount;
    }

    /** Maps to legacy {@link MoldCategory}, falling back to {@link MoldCategory#ASSEMBLING}. */
    public MoldCategory toLegacyCategory() {
        if (MoldCategory.CASTING.serializedName().equals(id)) {
            return MoldCategory.CASTING;
        }
        if (MoldCategory.ASSEMBLING.serializedName().equals(id)) {
            return MoldCategory.ASSEMBLING;
        }
        return MoldCategory.ASSEMBLING;
    }
}

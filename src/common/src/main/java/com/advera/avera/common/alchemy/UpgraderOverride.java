package com.advera.avera.common.alchemy;

import java.util.Objects;

/**
 * Per-enchantment override entry for the Mana Enchantment Upgrader ({@code
 * data/*\/avera_data/upgrader_overrides/*.json}).
 *
 * <p>Allows datapacks and external addons to forbid specific enchantments, override the per-enchant
 * overcap limit, scale upgrade costs (mana, catalyst count, duration), or require a custom catalyst
 * item/tag instead of default lapis dust. Note that built-in quench exclusives ({@code
 * avera:arcane_strike}, {@code avera:decay}) and single-level enchantments can NEVER be
 * un-forbidden by an override.
 *
 * @param enchantmentId full enchantment registry ID (e.g. {@code "minecraft:sharpness"})
 * @param forbidden if {@code true}, unconditionally forbids upgrading this enchantment
 * @param maxOvercap optional per-enchantment overcap override ({@code null} uses global server
 *     config; {@code >= 0} overrides it)
 * @param costMultiplier optional cost scaling multiplier applied to mana, catalyst count, and
 *     duration ({@code <= 0} defaults to {@code 1.0})
 * @param catalystTag optional custom catalyst item or {@code #tag} ID ({@code null}/blank uses
 *     default lapis dust)
 * @param requiredMod optional mod ID guard
 */
public record UpgraderOverride(
        String enchantmentId,
        boolean forbidden,
        Integer maxOvercap,
        double costMultiplier,
        String catalystTag,
        String requiredMod) {

    public UpgraderOverride {
        Objects.requireNonNull(enchantmentId, "enchantmentId");
        if (enchantmentId.isBlank()) {
            throw new IllegalArgumentException("enchantmentId must not be blank");
        }
        if (maxOvercap != null && maxOvercap < 0) {
            throw new IllegalArgumentException("maxOvercap must be >= 0: " + maxOvercap);
        }
        if (Double.isNaN(costMultiplier)
                || Double.isInfinite(costMultiplier)
                || costMultiplier <= 0.0) {
            costMultiplier = 1.0;
        }
        if (catalystTag != null && catalystTag.isBlank()) {
            catalystTag = null;
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
    }

    /** Convenience factory creating a simple forbidden-enchantment override. */
    public static UpgraderOverride forbid(String enchantmentId, String requiredMod) {
        return new UpgraderOverride(enchantmentId, true, null, 1.0, null, requiredMod);
    }

    /** Returns whether this override specifies a custom catalyst tag or item ID. */
    public boolean hasCustomCatalyst() {
        return catalystTag != null && !catalystTag.isBlank();
    }
}

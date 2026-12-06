package com.advera.avera.common.quench;

import com.advera.avera.common.mana.ManaAmount;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Data-driven enchantment quenching recipe for the Mana Quencher ({@code avera:mana_quencher}).
 *
 * <p>Defines sequential tier progression {@code 0 -> 1 -> ... -> maxLevel}, per-level mana fluid
 * costs, total EU costs, base durations, and optional mutually-exclusive enchantment IDs.
 *
 * @param enchantmentId target enchantment registry ID (e.g. {@code "avera:arcane_strike"})
 * @param maxLevel maximum sequential level achievable via quenching ({@code >= 1})
 * @param perLevelManaCosts list of per-level mana costs (index {@code level - 1})
 * @param perLevelEuCosts list of per-level total EU costs (index {@code level - 1})
 * @param perLevelTicks list of per-level base durations in ticks (index {@code level - 1})
 * @param incompatibleEnchantments enchantment IDs that prevent quenching this enchantment when
 *     present on the weapon
 * @param displayNameKey localization key for UI display (defaults to {@code enchantment.<ns>.<p>})
 * @param requiredMod optional mod ID guard
 */
public record QuenchRecipe(
        String enchantmentId,
        int maxLevel,
        List<ManaAmount> perLevelManaCosts,
        List<Integer> perLevelEuCosts,
        List<Integer> perLevelTicks,
        Set<String> incompatibleEnchantments,
        String displayNameKey,
        String requiredMod) {

    public QuenchRecipe {
        Objects.requireNonNull(enchantmentId, "enchantmentId");
        Objects.requireNonNull(perLevelManaCosts, "perLevelManaCosts");
        Objects.requireNonNull(perLevelEuCosts, "perLevelEuCosts");
        Objects.requireNonNull(perLevelTicks, "perLevelTicks");
        if (enchantmentId.isBlank()) {
            throw new IllegalArgumentException("enchantmentId must not be blank");
        }
        if (maxLevel < 1) {
            throw new IllegalArgumentException("maxLevel must be >= 1: " + enchantmentId);
        }
        if (perLevelManaCosts.size() < maxLevel) {
            throw new IllegalArgumentException(
                    "perLevelManaCosts size < maxLevel for " + enchantmentId);
        }
        if (perLevelEuCosts.size() < maxLevel) {
            throw new IllegalArgumentException(
                    "perLevelEuCosts size < maxLevel for " + enchantmentId);
        }
        if (perLevelTicks.size() < maxLevel) {
            throw new IllegalArgumentException(
                    "perLevelTicks size < maxLevel for " + enchantmentId);
        }
        perLevelManaCosts = List.copyOf(perLevelManaCosts.subList(0, maxLevel));
        perLevelEuCosts = List.copyOf(perLevelEuCosts.subList(0, maxLevel));
        perLevelTicks = List.copyOf(perLevelTicks.subList(0, maxLevel));
        for (int i = 0; i < maxLevel; i++) {
            if (perLevelManaCosts.get(i) == null) {
                throw new IllegalArgumentException("Null mana cost at index " + i);
            }
            if (perLevelEuCosts.get(i) == null || perLevelEuCosts.get(i) < 0) {
                throw new IllegalArgumentException("Invalid EU cost at index " + i);
            }
            if (perLevelTicks.get(i) == null || perLevelTicks.get(i) < 1) {
                throw new IllegalArgumentException("Invalid ticks at index " + i);
            }
        }
        Set<String> cleanedIncompat = new LinkedHashSet<>();
        if (incompatibleEnchantments != null) {
            for (String incompat : incompatibleEnchantments) {
                if (incompat != null && !incompat.isBlank()) {
                    cleanedIncompat.add(incompat);
                }
            }
        }
        incompatibleEnchantments = Collections.unmodifiableSet(cleanedIncompat);
        if (displayNameKey == null || displayNameKey.isBlank()) {
            displayNameKey = defaultDisplayNameKey(enchantmentId);
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
    }

    /**
     * Convenience factory for symmetric inorganic/organic mana costs per level (e.g. {@code [2000,
     * 4000, 8000]} means {@code 2000 mB} inorganic + {@code 2000 mB} organic at level 1).
     */
    public static QuenchRecipe symmetric(
            String enchantmentId,
            int maxLevel,
            List<Integer> symmetricManaMbPerLevel,
            List<Integer> perLevelEuCosts,
            List<Integer> perLevelTicks,
            Collection<String> incompatibleEnchantments,
            String displayNameKey,
            String requiredMod) {
        Objects.requireNonNull(symmetricManaMbPerLevel, "symmetricManaMbPerLevel");
        List<ManaAmount> manaCosts = new ArrayList<>(symmetricManaMbPerLevel.size());
        for (Integer mb : symmetricManaMbPerLevel) {
            int amount = mb == null ? 0 : mb;
            manaCosts.add(new ManaAmount(amount, amount));
        }
        Set<String> incompat =
                incompatibleEnchantments == null
                        ? Set.of()
                        : new LinkedHashSet<>(incompatibleEnchantments);
        return new QuenchRecipe(
                enchantmentId,
                maxLevel,
                manaCosts,
                perLevelEuCosts,
                perLevelTicks,
                incompat,
                displayNameKey,
                requiredMod);
    }

    /** Returns the default vanilla-style translation key {@code enchantment.<ns>.<path>}. */
    public static String defaultDisplayNameKey(String enchantmentId) {
        int colon = enchantmentId.indexOf(':');
        if (colon > 0 && colon + 1 < enchantmentId.length()) {
            return "enchantment."
                    + enchantmentId.substring(0, colon)
                    + "."
                    + enchantmentId.substring(colon + 1);
        }
        return "enchantment." + enchantmentId;
    }

    /** Returns the {@link QuenchCost} to advance from {@code currentLevel} to {@code +1}. */
    public Optional<QuenchCost> costForCurrentLevel(int currentLevel) {
        if (currentLevel < 0 || currentLevel >= maxLevel) {
            return Optional.empty();
        }
        return costForTargetLevel(currentLevel + 1);
    }

    /** Returns the {@link QuenchCost} for a 1-based target level in {@code [1, maxLevel]}. */
    public Optional<QuenchCost> costForTargetLevel(int targetLevel) {
        if (targetLevel < 1 || targetLevel > maxLevel) {
            return Optional.empty();
        }
        int idx = targetLevel - 1;
        ManaAmount mana = perLevelManaCosts.get(idx);
        return Optional.of(
                new QuenchCost(
                        targetLevel,
                        mana.inorganicMb(),
                        mana.organicMb(),
                        perLevelEuCosts.get(idx),
                        perLevelTicks.get(idx)));
    }

    /**
     * Checks whether any enchantment ID present on the weapon conflicts with this quench recipe.
     */
    public boolean hasConflictWith(Collection<String> existingEnchantmentIds) {
        if (incompatibleEnchantments.isEmpty()
                || existingEnchantmentIds == null
                || existingEnchantmentIds.isEmpty()) {
            return false;
        }
        for (String existing : existingEnchantmentIds) {
            if (incompatibleEnchantments.contains(existing)) {
                return true;
            }
        }
        return false;
    }

    /** Maps to legacy {@link QuenchEnchantmentKind} if this is one of the two built-ins. */
    public Optional<QuenchEnchantmentKind> toLegacyKind() {
        for (QuenchEnchantmentKind kind : QuenchEnchantmentKind.values()) {
            if (kind.enchantmentId().equals(enchantmentId)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}

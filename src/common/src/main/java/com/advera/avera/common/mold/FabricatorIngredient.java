package com.advera.avera.common.mold;

import java.util.Objects;

/**
 * Ingredient requirement for a Mana Caster or Mana Assembler recipe.
 *
 * @param itemId item ID or {@code #tag} reference
 * @param count required item count ({@code >= 1})
 * @param remainderItemId optional container remainder returned after craft (e.g. {@code
 *     minecraft:glass_bottle})
 */
public record FabricatorIngredient(String itemId, int count, String remainderItemId) {

    public FabricatorIngredient {
        Objects.requireNonNull(itemId, "itemId");
        if (itemId.isBlank()) {
            throw new IllegalArgumentException("itemId must not be blank");
        }
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1: " + count);
        }
    }

    /** Convenience constructor without a remainder item. */
    public FabricatorIngredient(String itemId, int count) {
        this(itemId, count, null);
    }

    /** Returns whether this ingredient matches an item tag ({@code #namespace:path}). */
    public boolean isTag() {
        return itemId.startsWith("#");
    }
}

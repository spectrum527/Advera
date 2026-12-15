package com.advera.avera.common.mold;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.IntUnaryOperator;

/**
 * Assigns a fabricator recipe to its actual input slots. An earlier tag match may be moved to
 * another slot to free the only item satisfying a later requirement.
 */
public final class FabricatorInputs implements ManaFabricatorEngine.IngredientInventory {
    private final int slots;
    private final IntUnaryOperator count;
    private final BiPredicate<Integer, String> matches;
    private int[] reserved;

    /** Both callbacks use zero-based input indices, excluding the mold slot. */
    public FabricatorInputs(
            int slots, IntUnaryOperator count, BiPredicate<Integer, String> matches) {
        this.slots = slots;
        this.count = count;
        this.matches = matches;
    }

    @Override
    public boolean hasAtLeast(String item, int required) {
        for (int i = 0; i < slots && required > 0; i++) {
            if (matches.test(i, item)) required -= count.applyAsInt(i);
        }
        return required <= 0;
    }

    /** Replaces the previous reservation. No inventory is changed on a failed match. */
    @Override
    public boolean canSupply(List<FabricatorIngredient> inputs) {
        reserved = null;
        int[] available = new int[slots];
        int[] used = new int[slots];
        for (int i = 0; i < slots; i++) available[i] = count.applyAsInt(i);
        var assignments = new int[inputs.size()][slots];
        var eligible = new boolean[inputs.size()][slots];
        for (int row = 0; row < inputs.size(); row++) {
            var ingredient = inputs.get(row);
            for (int i = 0; i < slots; i++) {
                eligible[row][i] = available[i] > 0 && matches.test(i, ingredient.itemId());
            }
            int missing = ingredient.count();
            while (missing > 0) {
                int moved =
                        assign(
                                row,
                                missing,
                                eligible,
                                assignments,
                                available,
                                used,
                                new boolean[slots]);
                if (moved == 0) return false;
                missing -= moved;
            }
        }
        reserved = used;
        return true;
    }

    // One augmenting path in the ingredient-to-slot graph. Move counts in bulk instead of
    // expanding potentially large stack counts into individual graph nodes.
    private static int assign(
            int row,
            int amount,
            boolean[][] eligible,
            int[][] assignments,
            int[] available,
            int[] used,
            boolean[] visited) {
        for (int slot = 0; slot < available.length; slot++) {
            if (!eligible[row][slot] || visited[slot]) continue;
            visited[slot] = true;
            int moved = Math.min(amount, available[slot] - used[slot]);
            if (moved == 0) {
                for (int other = 0; other < assignments.length; other++) {
                    if (other == row || assignments[other][slot] == 0) continue;
                    moved =
                            assign(
                                    other,
                                    Math.min(amount, assignments[other][slot]),
                                    eligible,
                                    assignments,
                                    available,
                                    used,
                                    visited);
                    if (moved > 0) {
                        assignments[other][slot] -= moved;
                        used[slot] -= moved;
                        break;
                    }
                }
            }
            if (moved > 0) {
                assignments[row][slot] += moved;
                used[slot] += moved;
                return moved;
            }
        }
        return 0;
    }

    /** Returns how many items to remove from one slot for the last successful match. */
    public int reserved(int slot) {
        if (reserved == null) throw new IllegalStateException("No matching fabricator inputs");
        return reserved[slot];
    }
}

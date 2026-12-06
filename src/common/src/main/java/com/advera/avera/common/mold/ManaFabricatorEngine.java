package com.advera.avera.common.mold;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java state machine shared by the Mana Caster ({@code avera:mana_caster}) and Mana Assembler
 * ({@code avera:mana_assembler}).
 *
 * <p>Supports both mold-required replication recipes and moldless direct recipes (such as Ambrosium
 * Shard Dust, BOSS rematch seals, Aether Victory Medal, and industrial Dragonsteel), validates mold
 * category and target ID, checks dual-fluid availability, consumes EU per tick, and decrements
 * fragile artifact molds upon completion.
 */
public final class ManaFabricatorEngine {

    /** Platform-agnostic view of available item/tag quantities in input slots. */
    @FunctionalInterface
    public interface IngredientInventory {

        /**
         * Returns whether input slots collectively contain at least {@code count} items matching
         * {@code itemOrTagId}.
         *
         * @param itemOrTagId concrete item ID or {@code #tag}
         * @param count required count
         * @return {@code true} if satisfied
         */
        boolean hasAtLeast(String itemOrTagId, int count);

        /** Wraps a simple item-count map for testing or exact-ID lookups. */
        static IngredientInventory fromMap(Map<String, Integer> counts) {
            return (itemOrTagId, count) ->
                    counts != null && counts.getOrDefault(itemOrTagId, 0) >= count;
        }
    }

    /** Operational status on a given tick. */
    public enum Status {
        IDLE,
        NO_POWER,
        OUTPUT_BLOCKED,
        RUNNING
    }

    /** Outcome of advancing {@link ManaFabricatorEngine} by one tick. */
    public record TickResult(
            Status status,
            boolean completed,
            String recipeId,
            int euConsumed,
            int inorganicConsumedMb,
            int organicConsumedMb,
            boolean moldConsumed,
            Optional<MoldBlueprint> updatedMold,
            boolean moldShattered,
            String outputItemId,
            int outputCount,
            List<FabricatorIngredient> consumedIngredients) {

        public static TickResult idle() {
            return new TickResult(
                    Status.IDLE,
                    false,
                    null,
                    0,
                    0,
                    0,
                    false,
                    Optional.empty(),
                    false,
                    null,
                    0,
                    List.of());
        }

        public static TickResult outputBlocked(String recipeId) {
            return new TickResult(
                    Status.OUTPUT_BLOCKED,
                    false,
                    recipeId,
                    0,
                    0,
                    0,
                    false,
                    Optional.empty(),
                    false,
                    null,
                    0,
                    List.of());
        }

        public static TickResult noPower(String recipeId) {
            return new TickResult(
                    Status.NO_POWER,
                    false,
                    recipeId,
                    0,
                    0,
                    0,
                    false,
                    Optional.empty(),
                    false,
                    null,
                    0,
                    List.of());
        }

        public static TickResult running(String recipeId, int euConsumed) {
            return new TickResult(
                    Status.RUNNING,
                    false,
                    recipeId,
                    euConsumed,
                    0,
                    0,
                    false,
                    Optional.empty(),
                    false,
                    null,
                    0,
                    List.of());
        }
    }

    private final String machinePath;
    private int progressTicks;
    private String activeRecipeId;

    /**
     * Creates an engine bound to either {@code mana_caster} or {@code mana_assembler}.
     *
     * @param machinePath machine registry path
     */
    public ManaFabricatorEngine(String machinePath) {
        Objects.requireNonNull(machinePath, "machinePath");
        this.machinePath = machinePath;
    }

    /**
     * Finds the first matching recipe for the current mold, input inventory, and dual-fluid tanks.
     *
     * <p>When a mold is inserted, mold-requiring recipes matching that mold are checked before
     * moldless recipes so an intentional mold takes precedence.
     *
     * @param candidates active recipes for this machine
     * @param insertedMold currently inserted mold blueprint, or {@code null}
     * @param inventory input slot inventory predicate
     * @param availableInorganicMb available inorganic mana (mB)
     * @param availableOrganicMb available organic mana (mB)
     * @return first matching recipe, if any
     */
    public Optional<FabricatorRecipe> findMatchingRecipe(
            List<FabricatorRecipe> candidates,
            MoldBlueprint insertedMold,
            IngredientInventory inventory,
            int availableInorganicMb,
            int availableOrganicMb) {
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        if (insertedMold != null) {
            for (FabricatorRecipe recipe : candidates) {
                if (recipe.requiresMold()
                        && matches(
                                recipe,
                                insertedMold,
                                inventory,
                                availableInorganicMb,
                                availableOrganicMb)) {
                    return Optional.of(recipe);
                }
            }
        }
        for (FabricatorRecipe recipe : candidates) {
            if (!recipe.requiresMold()
                    && matches(
                            recipe,
                            insertedMold,
                            inventory,
                            availableInorganicMb,
                            availableOrganicMb)) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    /**
     * Checks whether a single recipe's machine, mold, ingredients, and dual-fluid requirements are
     * satisfied.
     *
     * @param recipe candidate recipe
     * @param insertedMold inserted mold blueprint, or {@code null}
     * @param inventory input slot inventory predicate
     * @param availableInorganicMb available inorganic mana (mB)
     * @param availableOrganicMb available organic mana (mB)
     * @return {@code true} if all preconditions hold
     */
    public boolean matches(
            FabricatorRecipe recipe,
            MoldBlueprint insertedMold,
            IngredientInventory inventory,
            int availableInorganicMb,
            int availableOrganicMb) {
        if (recipe == null || !machinePath.equals(recipe.machine())) {
            return false;
        }
        if (!recipe.matchesMold(insertedMold)) {
            return false;
        }
        if (availableInorganicMb < recipe.inorganicMb()
                || availableOrganicMb < recipe.organicMb()) {
            return false;
        }
        if (inventory == null) {
            return recipe.inputs().isEmpty();
        }
        for (FabricatorIngredient ingredient : recipe.inputs()) {
            if (!inventory.hasAtLeast(ingredient.itemId(), ingredient.count())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether the output slot can accept a recipe's output stack.
     *
     * @param currentOutputItemId current item ID in output slot, or {@code null}/blank if empty
     * @param currentOutputCount current stack count in output slot
     * @param maxStackSize max stack size for the output item
     * @param recipe recipe to produce
     * @return {@code true} if output fits
     */
    public static boolean canAcceptOutput(
            String currentOutputItemId,
            int currentOutputCount,
            int maxStackSize,
            FabricatorRecipe recipe) {
        if (recipe == null) {
            return false;
        }
        if (currentOutputItemId == null
                || currentOutputItemId.isBlank()
                || currentOutputCount <= 0) {
            return recipe.outputCount() <= Math.max(1, maxStackSize);
        }
        return currentOutputItemId.equals(recipe.outputItemId())
                && currentOutputCount + recipe.outputCount() <= maxStackSize;
    }

    /**
     * Advances the fabricator by one server tick.
     *
     * @param matchedRecipe matched recipe for current inputs/mold/fluids, or {@code null}
     * @param insertedMold currently inserted mold blueprint, or {@code null}
     * @param outputCompatible whether the output slot can receive {@code matchedRecipe}'s output
     * @param availableEu current EU stored in the machine buffer
     * @param euPerTick effective EU/t (with upgrades applied); {@code <= 0} uses recipe default
     * @param durationTicks effective duration in ticks (with upgrades applied); {@code <= 0} uses
     *     recipe default
     * @return tick outcome
     */
    public TickResult tick(
            FabricatorRecipe matchedRecipe,
            MoldBlueprint insertedMold,
            boolean outputCompatible,
            int availableEu,
            int euPerTick,
            int durationTicks) {
        if (matchedRecipe == null || !matchedRecipe.matchesMold(insertedMold)) {
            resetProgress();
            return TickResult.idle();
        }
        if (!Objects.equals(activeRecipeId, matchedRecipe.id())) {
            progressTicks = 0;
            activeRecipeId = matchedRecipe.id();
        }
        if (!outputCompatible) {
            return TickResult.outputBlocked(matchedRecipe.id());
        }

        int effectiveEu = euPerTick > 0 ? euPerTick : matchedRecipe.energyPerTick();
        int effectiveDuration = durationTicks > 0 ? durationTicks : matchedRecipe.durationTicks();
        if (availableEu < effectiveEu) {
            return TickResult.noPower(matchedRecipe.id());
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            boolean moldUsed = matchedRecipe.requiresMold() && insertedMold != null;
            Optional<MoldBlueprint> updatedMold =
                    moldUsed ? insertedMold.consumeUse() : Optional.ofNullable(insertedMold);
            boolean shattered = moldUsed && insertedMold.isFragile() && updatedMold.isEmpty();

            return new TickResult(
                    Status.RUNNING,
                    true,
                    matchedRecipe.id(),
                    effectiveEu,
                    matchedRecipe.inorganicMb(),
                    matchedRecipe.organicMb(),
                    moldUsed,
                    updatedMold,
                    shattered,
                    matchedRecipe.outputItemId(),
                    matchedRecipe.outputCount(),
                    matchedRecipe.inputs());
        }
        return TickResult.running(matchedRecipe.id(), effectiveEu);
    }

    /** Convenience tick overload using the recipe's base EU/t and duration. */
    public TickResult tick(
            FabricatorRecipe matchedRecipe,
            MoldBlueprint insertedMold,
            boolean outputCompatible,
            int availableEu) {
        return tick(matchedRecipe, insertedMold, outputCompatible, availableEu, 0, 0);
    }

    public void resetProgress() {
        progressTicks = 0;
        activeRecipeId = null;
    }

    public String getMachinePath() {
        return machinePath;
    }

    public int getProgressTicks() {
        return progressTicks;
    }

    public void setProgressTicks(int progressTicks) {
        this.progressTicks = Math.max(0, progressTicks);
    }

    public String getActiveRecipeId() {
        return activeRecipeId;
    }

    public void setActiveRecipeId(String activeRecipeId) {
        this.activeRecipeId = activeRecipeId;
    }
}

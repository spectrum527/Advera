package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.FluidAmount;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java state machine shared by the Mana Caster ({@code avera:mana_caster}), Mana Assembler
 * ({@code avera:mana_assembler}), and any custom addon fabricator machine.
 *
 * <p>Supports mold-required replication recipes, moldless direct recipes, legacy dual-mana fluid
 * requirements, and generic {@link FluidAmount} inputs via {@link FluidInventory}.
 */
public final class ManaFabricatorEngine {

    /** Platform-agnostic view of available item/tag quantities in input slots. */
    @FunctionalInterface
    public interface IngredientInventory {

        boolean hasAtLeast(String itemOrTagId, int count);

        /**
         * Counts identical requirements together for callers without access to individual slots.
         */
        default boolean canSupply(List<FabricatorIngredient> inputs) {
            var needed = new java.util.LinkedHashMap<String, Long>();
            for (var ingredient : inputs)
                needed.merge(ingredient.itemId(), (long) ingredient.count(), Long::sum);
            for (var entry : needed.entrySet()) {
                long count = entry.getValue();
                if (count > Integer.MAX_VALUE || !hasAtLeast(entry.getKey(), (int) count))
                    return false;
            }
            return true;
        }

        static IngredientInventory fromMap(Map<String, Integer> counts) {
            return (itemOrTagId, count) ->
                    counts != null && counts.getOrDefault(itemOrTagId, 0) >= count;
        }
    }

    /** Platform-agnostic view of available fluid volumes across machine tanks. */
    @FunctionalInterface
    public interface FluidInventory {

        boolean hasFluidAtLeast(String fluidId, int amountMb);

        static FluidInventory fromMap(Map<String, Integer> fluidAmounts) {
            return (fluidId, amountMb) ->
                    amountMb <= 0
                            || (fluidAmounts != null
                                    && fluidAmounts.getOrDefault(fluidId, 0) >= amountMb);
        }

        static FluidInventory fromManaTanks(int availableInorganicMb, int availableOrganicMb) {
            return (fluidId, amountMb) -> {
                if (amountMb <= 0) {
                    return true;
                }
                if (AveraConstants.INORGANIC_MANA_ID.equals(fluidId)) {
                    return availableInorganicMb >= amountMb;
                }
                if (AveraConstants.ORGANIC_MANA_ID.equals(fluidId)) {
                    return availableOrganicMb >= amountMb;
                }
                return false;
            };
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
            int feConsumed,
            int inorganicConsumedMb,
            int organicConsumedMb,
            boolean moldConsumed,
            Optional<MoldBlueprint> updatedMold,
            boolean moldShattered,
            String outputItemId,
            int outputCount,
            List<FabricatorIngredient> consumedIngredients,
            List<FluidAmount> consumedFluids) {

        public TickResult {
            consumedIngredients =
                    consumedIngredients == null ? List.of() : List.copyOf(consumedIngredients);
            consumedFluids = consumedFluids == null ? List.of() : List.copyOf(consumedFluids);
        }

        /** Backwards-compatible 12-argument constructor. */
        public TickResult(
                Status status,
                boolean completed,
                String recipeId,
                int feConsumed,
                int inorganicConsumedMb,
                int organicConsumedMb,
                boolean moldConsumed,
                Optional<MoldBlueprint> updatedMold,
                boolean moldShattered,
                String outputItemId,
                int outputCount,
                List<FabricatorIngredient> consumedIngredients) {
            this(
                    status,
                    completed,
                    recipeId,
                    feConsumed,
                    inorganicConsumedMb,
                    organicConsumedMb,
                    moldConsumed,
                    updatedMold,
                    moldShattered,
                    outputItemId,
                    outputCount,
                    consumedIngredients,
                    List.of());
        }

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
                    List.of(),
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
                    List.of(),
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
                    List.of(),
                    List.of());
        }

        public static TickResult running(String recipeId, int feConsumed) {
            return new TickResult(
                    Status.RUNNING,
                    false,
                    recipeId,
                    feConsumed,
                    0,
                    0,
                    false,
                    Optional.empty(),
                    false,
                    null,
                    0,
                    List.of(),
                    List.of());
        }
    }

    private final String machinePath;
    private int progressTicks;
    private String activeRecipeId;

    public ManaFabricatorEngine(String machinePath) {
        Objects.requireNonNull(machinePath, "machinePath");
        this.machinePath = machinePath;
    }

    /** Finds the first matching recipe using dual inorganic/organic tank volumes. */
    public Optional<FabricatorRecipe> findMatchingRecipe(
            List<FabricatorRecipe> candidates,
            MoldBlueprint insertedMold,
            IngredientInventory inventory,
            int availableInorganicMb,
            int availableOrganicMb) {
        return findMatchingRecipe(
                candidates,
                insertedMold,
                inventory,
                FluidInventory.fromManaTanks(availableInorganicMb, availableOrganicMb));
    }

    /** Finds the first matching recipe using a generic {@link FluidInventory}. */
    public Optional<FabricatorRecipe> findMatchingRecipe(
            List<FabricatorRecipe> candidates,
            MoldBlueprint insertedMold,
            IngredientInventory inventory,
            FluidInventory fluidInventory) {
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        if (insertedMold != null) {
            for (FabricatorRecipe recipe : candidates) {
                if (recipe.requiresMold()
                        && matches(recipe, insertedMold, inventory, fluidInventory)) {
                    return Optional.of(recipe);
                }
            }
        }
        for (FabricatorRecipe recipe : candidates) {
            if (!recipe.requiresMold()
                    && matches(recipe, insertedMold, inventory, fluidInventory)) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    /** Checks whether a single recipe matches using dual inorganic/organic tank volumes. */
    public boolean matches(
            FabricatorRecipe recipe,
            MoldBlueprint insertedMold,
            IngredientInventory inventory,
            int availableInorganicMb,
            int availableOrganicMb) {
        return matches(
                recipe,
                insertedMold,
                inventory,
                FluidInventory.fromManaTanks(availableInorganicMb, availableOrganicMb));
    }

    /** Checks whether a single recipe matches using a generic {@link FluidInventory}. */
    public boolean matches(
            FabricatorRecipe recipe,
            MoldBlueprint insertedMold,
            IngredientInventory inventory,
            FluidInventory fluidInventory) {
        if (recipe == null || !machinePath.equals(recipe.machine())) {
            return false;
        }
        if (!recipe.matchesMold(insertedMold)) {
            return false;
        }
        List<FluidAmount> requiredFluids = recipe.effectiveFluidInputs();
        if (!requiredFluids.isEmpty()) {
            if (fluidInventory == null) {
                return false;
            }
            for (FluidAmount req : requiredFluids) {
                if (!fluidInventory.hasFluidAtLeast(req.fluidId(), req.amountMb())) {
                    return false;
                }
            }
        }
        if (inventory == null) {
            return recipe.inputs().isEmpty();
        }
        return inventory.canSupply(recipe.inputs());
    }

    /** Checks whether the output slot can accept a recipe's output stack. */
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

    /** Advances the fabricator by one server tick. */
    public TickResult tick(
            FabricatorRecipe matchedRecipe,
            MoldBlueprint insertedMold,
            boolean outputCompatible,
            int availableFe,
            int fePerTick,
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

        int effectiveFe = fePerTick > 0 ? fePerTick : matchedRecipe.energyPerTick();
        int effectiveDuration = durationTicks > 0 ? durationTicks : matchedRecipe.durationTicks();
        if (availableFe < effectiveFe) {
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
                    effectiveFe,
                    matchedRecipe.inorganicMb(),
                    matchedRecipe.organicMb(),
                    moldUsed,
                    updatedMold,
                    shattered,
                    matchedRecipe.outputItemId(),
                    matchedRecipe.outputCount(),
                    matchedRecipe.inputs(),
                    matchedRecipe.effectiveFluidInputs());
        }
        return TickResult.running(matchedRecipe.id(), effectiveFe);
    }

    /** Convenience tick overload using the recipe's base FE/t and duration. */
    public TickResult tick(
            FabricatorRecipe matchedRecipe,
            MoldBlueprint insertedMold,
            boolean outputCompatible,
            int availableFe) {
        return tick(matchedRecipe, insertedMold, outputCompatible, availableFe, 0, 0);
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

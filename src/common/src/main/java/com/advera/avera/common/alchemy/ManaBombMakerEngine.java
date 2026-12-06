package com.advera.avera.common.alchemy;

import java.util.Objects;

/**
 * Pure Java state machine for the Mana Bomb Maker ({@code avera:mana_bomb_maker}).
 *
 * <p>By default condenses {@value #FLUID_COST_MB} mB of {@code avera:unstable_mana} at {@value
 * #BASE_EU_PER_TICK} EU/t for {@value #BASE_DURATION_TICKS} ticks ({@value #BASE_TOTAL_EU} EU) into
 * {@code 1x avera:unstable_mana_bomb} (max stack {@value #BOMB_MAX_STACK}), and supports any
 * additional data-driven or programmatically registered {@link BombMakerRecipe} in {@link
 * BombMakerRecipeRegistry}.
 */
public final class ManaBombMakerEngine {

    public static final int FLUID_COST_MB = 10;
    public static final int BASE_EU_PER_TICK = 2;
    public static final int BASE_DURATION_TICKS = 100;
    public static final int BASE_TOTAL_EU = BASE_EU_PER_TICK * BASE_DURATION_TICKS;
    public static final int BOMB_MAX_STACK = 16;

    /** Operational status on a given tick. */
    public enum Status {
        IDLE,
        OUTPUT_FULL,
        NO_POWER,
        RUNNING
    }

    /** Legacy outcome of ticking {@link ManaBombMakerEngine} with the default bomb recipe. */
    public record TickResult(
            Status status,
            boolean completed,
            int euConsumed,
            int unstableManaConsumedMb,
            int bombsProduced) {

        public static TickResult idle() {
            return new TickResult(Status.IDLE, false, 0, 0, 0);
        }

        public static TickResult outputFull() {
            return new TickResult(Status.OUTPUT_FULL, false, 0, 0, 0);
        }

        public static TickResult noPower() {
            return new TickResult(Status.NO_POWER, false, 0, 0, 0);
        }

        public static TickResult running(int euConsumed) {
            return new TickResult(Status.RUNNING, false, euConsumed, 0, 0);
        }

        public static TickResult completed(int euConsumed) {
            return new TickResult(Status.RUNNING, true, euConsumed, FLUID_COST_MB, 1);
        }
    }

    /** Generalized tick outcome supporting arbitrary {@link BombMakerRecipe} entries. */
    public record RecipeTickResult(
            Status status,
            boolean completed,
            String recipeId,
            int euConsumed,
            String consumedFluidId,
            int consumedFluidMb,
            String outputItemId,
            int outputCount) {

        public static RecipeTickResult idle() {
            return new RecipeTickResult(Status.IDLE, false, null, 0, null, 0, null, 0);
        }

        public static RecipeTickResult outputFull(String recipeId) {
            return new RecipeTickResult(Status.OUTPUT_FULL, false, recipeId, 0, null, 0, null, 0);
        }

        public static RecipeTickResult noPower(String recipeId) {
            return new RecipeTickResult(Status.NO_POWER, false, recipeId, 0, null, 0, null, 0);
        }

        public static RecipeTickResult running(String recipeId, int euConsumed) {
            return new RecipeTickResult(
                    Status.RUNNING, false, recipeId, euConsumed, null, 0, null, 0);
        }

        public static RecipeTickResult completed(BombMakerRecipe recipe, int euConsumed) {
            return new RecipeTickResult(
                    Status.RUNNING,
                    true,
                    recipe.id(),
                    euConsumed,
                    recipe.fluidId(),
                    recipe.fluidMb(),
                    recipe.outputItemId(),
                    recipe.outputCount());
        }
    }

    private int progressTicks;
    private String activeRecipeId;

    /**
     * Checks whether a fluid ID is accepted by the Mana Bomb Maker input tank according to {@link
     * BombMakerRecipeRegistry}.
     *
     * @param fluidId full fluid registry ID
     * @return {@code true} if accepted by at least one registered recipe
     */
    public static boolean isAcceptedFluid(String fluidId) {
        return BombMakerRecipeRegistry.isAcceptedFluid(fluidId);
    }

    /**
     * Computes effective crafting duration in ticks for the default recipe with overclocker scaling
     * ({@code 0.7^n}).
     */
    public static int effectiveDurationTicks(int overclockerCount) {
        return effectiveDurationTicks(BASE_DURATION_TICKS, overclockerCount);
    }

    /** Computes effective crafting duration in ticks for any recipe with overclocker scaling. */
    public static int effectiveDurationTicks(int baseDurationTicks, int overclockerCount) {
        int base = Math.max(1, baseDurationTicks);
        int n = Math.max(0, overclockerCount);
        return Math.max(1, (int) Math.round(base * Math.pow(0.7, n)));
    }

    /**
     * Computes effective EU/t draw for the default recipe with overclocker scaling ({@code 1.6^n}).
     */
    public static int effectiveEuPerTick(int overclockerCount) {
        return effectiveEuPerTick(BASE_EU_PER_TICK, overclockerCount);
    }

    /** Computes effective EU/t draw for any recipe with overclocker scaling. */
    public static int effectiveEuPerTick(int baseEuPerTick, int overclockerCount) {
        int base = Math.max(1, baseEuPerTick);
        int n = Math.max(0, overclockerCount);
        return Math.max(1, (int) Math.round(base * Math.pow(1.6, n)));
    }

    /** Advances the Mana Bomb Maker by one tick for any {@link BombMakerRecipe}. */
    public RecipeTickResult tickRecipeWithParameters(
            BombMakerRecipe recipe,
            int availableFluidMb,
            int availableEu,
            boolean canAcceptOutput,
            int euPerTick,
            int durationTicks) {
        if (recipe == null || availableFluidMb < recipe.fluidMb()) {
            resetProgress();
            return RecipeTickResult.idle();
        }
        if (!Objects.equals(activeRecipeId, recipe.id())) {
            progressTicks = 0;
            activeRecipeId = recipe.id();
        }
        if (!canAcceptOutput) {
            return RecipeTickResult.outputFull(recipe.id());
        }

        int effectiveEu = euPerTick > 0 ? euPerTick : recipe.euPerTick();
        int effectiveDuration = durationTicks > 0 ? durationTicks : recipe.durationTicks();
        if (availableEu < effectiveEu) {
            return RecipeTickResult.noPower(recipe.id());
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return RecipeTickResult.completed(recipe, effectiveEu);
        }
        return RecipeTickResult.running(recipe.id(), effectiveEu);
    }

    /** Convenience recipe tick applying standard overclocker scaling to {@code recipe}. */
    public RecipeTickResult tickRecipe(
            BombMakerRecipe recipe,
            int availableFluidMb,
            int availableEu,
            boolean canAcceptOutput,
            int overclockerCount) {
        if (recipe == null) {
            resetProgress();
            return RecipeTickResult.idle();
        }
        return tickRecipeWithParameters(
                recipe,
                availableFluidMb,
                availableEu,
                canAcceptOutput,
                effectiveEuPerTick(recipe.euPerTick(), overclockerCount),
                effectiveDurationTicks(recipe.durationTicks(), overclockerCount));
    }

    /** Legacy tick using explicit EU/t and duration values for the default bomb recipe. */
    public TickResult tickWithParameters(
            int availableUnstableManaMb,
            int availableEu,
            int currentOutputCount,
            int euPerTick,
            int durationTicks) {
        if (availableUnstableManaMb < FLUID_COST_MB) {
            progressTicks = 0;
            return TickResult.idle();
        }
        if (currentOutputCount >= BOMB_MAX_STACK) {
            return TickResult.outputFull();
        }

        int effectiveEu = Math.max(1, euPerTick);
        int effectiveDuration = Math.max(1, durationTicks);
        if (availableEu < effectiveEu) {
            return TickResult.noPower();
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return TickResult.completed(effectiveEu);
        }
        return TickResult.running(effectiveEu);
    }

    /** Legacy tick using overclocker count scaling for the default bomb recipe. */
    public TickResult tick(
            int availableUnstableManaMb,
            int availableEu,
            int currentOutputCount,
            int overclockerCount) {
        return tickWithParameters(
                availableUnstableManaMb,
                availableEu,
                currentOutputCount,
                effectiveEuPerTick(overclockerCount),
                effectiveDurationTicks(overclockerCount));
    }

    public void resetProgress() {
        progressTicks = 0;
        activeRecipeId = null;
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

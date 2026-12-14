package com.advera.avera.common.quench;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java state machine and combat formulas for the Mana Quencher ({@code avera:mana_quencher})
 * and its sequential weapon enchantments (built-in {@code avera:arcane_strike}, {@code
 * avera:decay}, plus any custom {@link QuenchRecipe} in {@link QuenchRecipeRegistry}).
 *
 * <p>Enforces strict sequential progression {@code 0 -> 1 -> ... -> maxLevel}, checks recipe-level
 * enchantment incompatibilities, computes Arcane Strike magic bonus damage ({@code 20% / 50% /
 * 100%}), and maps Decay levels 1/2/3 to 4-second ({@code 80t}) Wither amplifiers {@code 0 / 1 / 3}
 * (I / II / IV).
 */
public final class QuencherEngine {

    public static final int MAX_LEVEL = 3;
    public static final int DECAY_DURATION_TICKS = 80;

    public static final QuenchCost COST_LV1 = new QuenchCost(1, 2_000, 2_000, 204_800, 200);
    public static final QuenchCost COST_LV2 = new QuenchCost(2, 4_000, 4_000, 819_200, 400);
    public static final QuenchCost COST_LV3 = new QuenchCost(3, 8_000, 8_000, 2_457_600, 600);

    /** Operational status on a given tick. */
    public enum Status {
        IDLE,
        INSUFFICIENT_FLUID,
        NO_POWER,
        RUNNING
    }

    /** Legacy outcome of ticking {@link QuencherEngine} with {@link QuenchEnchantmentKind}. */
    public record TickResult(
            Status status,
            boolean completed,
            QuenchEnchantmentKind enchantment,
            int newLevel,
            int feConsumed,
            int inorganicConsumedMb,
            int organicConsumedMb) {

        public static TickResult idle() {
            return new TickResult(Status.IDLE, false, null, 0, 0, 0, 0);
        }

        public static TickResult insufficientFluid(QuenchEnchantmentKind kind) {
            return new TickResult(Status.INSUFFICIENT_FLUID, false, kind, 0, 0, 0, 0);
        }

        public static TickResult noPower(QuenchEnchantmentKind kind) {
            return new TickResult(Status.NO_POWER, false, kind, 0, 0, 0, 0);
        }

        public static TickResult running(QuenchEnchantmentKind kind, int feConsumed) {
            return new TickResult(Status.RUNNING, false, kind, 0, feConsumed, 0, 0);
        }

        public static TickResult completed(
                QuenchEnchantmentKind kind,
                int newLevel,
                int feConsumed,
                int inorganicMb,
                int organicMb) {
            return new TickResult(
                    Status.RUNNING, true, kind, newLevel, feConsumed, inorganicMb, organicMb);
        }
    }

    /** Generalized outcome of ticking {@link QuencherEngine} with any {@link QuenchRecipe}. */
    public record RecipeTickResult(
            Status status,
            boolean completed,
            String enchantmentId,
            int newLevel,
            int feConsumed,
            int inorganicConsumedMb,
            int organicConsumedMb) {

        public static RecipeTickResult idle() {
            return new RecipeTickResult(Status.IDLE, false, null, 0, 0, 0, 0);
        }

        public static RecipeTickResult insufficientFluid(String enchantmentId) {
            return new RecipeTickResult(
                    Status.INSUFFICIENT_FLUID, false, enchantmentId, 0, 0, 0, 0);
        }

        public static RecipeTickResult noPower(String enchantmentId) {
            return new RecipeTickResult(Status.NO_POWER, false, enchantmentId, 0, 0, 0, 0);
        }

        public static RecipeTickResult running(String enchantmentId, int feConsumed) {
            return new RecipeTickResult(Status.RUNNING, false, enchantmentId, 0, feConsumed, 0, 0);
        }

        public static RecipeTickResult completed(
                String enchantmentId,
                int newLevel,
                int feConsumed,
                int inorganicMb,
                int organicMb) {
            return new RecipeTickResult(
                    Status.RUNNING,
                    true,
                    enchantmentId,
                    newLevel,
                    feConsumed,
                    inorganicMb,
                    organicMb);
        }
    }

    private int progressTicks;
    private QuenchEnchantmentKind activeKind;
    private String activeEnchantmentId;
    private int activeTargetLevel;

    /**
     * Returns the built-in cost to advance from {@code currentLevel} to {@code currentLevel + 1}.
     */
    public static Optional<QuenchCost> costForCurrentLevel(int currentLevel) {
        return switch (currentLevel) {
            case 0 -> Optional.of(COST_LV1);
            case 1 -> Optional.of(COST_LV2);
            case 2 -> Optional.of(COST_LV3);
            default -> Optional.empty();
        };
    }

    /**
     * Returns the built-in cost for a specific target level ({@code 1}, {@code 2}, or {@code 3}).
     */
    public static Optional<QuenchCost> costForTargetLevel(int targetLevel) {
        return switch (targetLevel) {
            case 1 -> Optional.of(COST_LV1);
            case 2 -> Optional.of(COST_LV2);
            case 3 -> Optional.of(COST_LV3);
            default -> Optional.empty();
        };
    }

    /** Checks sequential progression for built-in 3-level quench enchantments. */
    public static boolean canAdvanceSequentially(int currentLevel, int targetLevel) {
        return canAdvanceSequentially(currentLevel, targetLevel, MAX_LEVEL);
    }

    /** Checks strict sequential progression {@code 0 -> 1 -> ... -> maxLevel}. */
    public static boolean canAdvanceSequentially(int currentLevel, int targetLevel, int maxLevel) {
        return currentLevel >= 0 && currentLevel < maxLevel && targetLevel == currentLevel + 1;
    }

    /**
     * Checks whether a weapon can be quenched with one of the built-in quench enchantments (which
     * may coexist at any levels 0..3).
     */
    public static boolean canQuench(
            boolean isEligibleWeapon, int currentSelectedLevel, int currentOtherLevel) {
        return isEligibleWeapon
                && currentSelectedLevel >= 0
                && currentSelectedLevel < MAX_LEVEL
                && currentOtherLevel >= 0;
    }

    /**
     * Checks whether a weapon can be quenched with the given {@link QuenchRecipe}, enforcing
     * sequential level bounds and {@link QuenchRecipe#incompatibleEnchantments()}.
     */
    public static boolean canQuench(
            boolean isEligibleWeapon,
            QuenchRecipe recipe,
            int currentLevel,
            Collection<String> existingEnchantmentIds) {
        if (!isEligibleWeapon || recipe == null) {
            return false;
        }
        if (currentLevel < 0 || currentLevel >= recipe.maxLevel()) {
            return false;
        }
        return !recipe.hasConflictWith(existingEnchantmentIds);
    }

    /**
     * Returns the bonus magic damage multiplier for Arcane Strike level 1/2/3 ({@code 0.20 / 0.50 /
     * 1.00}).
     */
    public static double arcaneStrikeMultiplier(int level) {
        return switch (level) {
            case 1 -> 0.20;
            case 2 -> 0.50;
            default -> level >= 3 ? 1.00 : 0.0;
        };
    }

    /** Computes bonus Arcane Strike magic damage for a melee or sweep hit. */
    public static double arcaneStrikeBonusDamage(double originalDamage, int level) {
        if (originalDamage <= 0.0 || level <= 0) {
            return 0.0;
        }
        return originalDamage * arcaneStrikeMultiplier(level);
    }

    /**
     * Returns the fixed Wither duration in ticks applied by Decay ({@value #DECAY_DURATION_TICKS}).
     */
    public static int decayDurationTicks() {
        return DECAY_DURATION_TICKS;
    }

    /**
     * Maps Decay level 1 / 2 / 3 to Minecraft Wither effect amplifier {@code 0 / 1 / 3} (Wither I /
     * II / IV, intentionally skipping III).
     */
    public static int decayAmplifier(int level) {
        return switch (level) {
            case 1 -> 0;
            case 2 -> 1;
            default -> level >= 3 ? 3 : -1;
        };
    }

    /** Advances the Mana Quencher by one server tick for any registered {@link QuenchRecipe}. */
    public RecipeTickResult tickRecipe(
            boolean isEligibleWeapon,
            QuenchRecipe recipe,
            int currentLevel,
            Collection<String> existingEnchantmentIds,
            int availableInorganicMb,
            int availableOrganicMb,
            int availableFe,
            int fePerTickOverride,
            int durationTicksOverride) {
        if (recipe == null
                || !canQuench(isEligibleWeapon, recipe, currentLevel, existingEnchantmentIds)) {
            resetProgress();
            return RecipeTickResult.idle();
        }

        Optional<QuenchCost> maybeCost = recipe.costForCurrentLevel(currentLevel);
        if (maybeCost.isEmpty()) {
            resetProgress();
            return RecipeTickResult.idle();
        }
        QuenchCost cost = maybeCost.get();

        if (!Objects.equals(activeEnchantmentId, recipe.enchantmentId())
                || activeTargetLevel != cost.targetLevel()) {
            progressTicks = 0;
            activeEnchantmentId = recipe.enchantmentId();
            activeKind = recipe.toLegacyKind().orElse(null);
            activeTargetLevel = cost.targetLevel();
        }

        if (availableInorganicMb < cost.inorganicMb() || availableOrganicMb < cost.organicMb()) {
            return RecipeTickResult.insufficientFluid(recipe.enchantmentId());
        }

        int effectiveFePerTick = fePerTickOverride > 0 ? fePerTickOverride : cost.fePerTick();
        int effectiveDuration =
                durationTicksOverride > 0 ? durationTicksOverride : cost.durationTicks();
        if (availableFe < effectiveFePerTick) {
            return RecipeTickResult.noPower(recipe.enchantmentId());
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return RecipeTickResult.completed(
                    recipe.enchantmentId(),
                    cost.targetLevel(),
                    effectiveFePerTick,
                    cost.inorganicMb(),
                    cost.organicMb());
        }
        return RecipeTickResult.running(recipe.enchantmentId(), effectiveFePerTick);
    }

    /** Convenience overload using recipe default FE/t and duration. */
    public RecipeTickResult tickRecipe(
            boolean isEligibleWeapon,
            QuenchRecipe recipe,
            int currentLevel,
            Collection<String> existingEnchantmentIds,
            int availableInorganicMb,
            int availableOrganicMb,
            int availableFe) {
        return tickRecipe(
                isEligibleWeapon,
                recipe,
                currentLevel,
                existingEnchantmentIds,
                availableInorganicMb,
                availableOrganicMb,
                availableFe,
                0,
                0);
    }

    /** Legacy tick method for {@link QuenchEnchantmentKind}. */
    public TickResult tick(
            boolean isEligibleWeapon,
            QuenchEnchantmentKind selectedKind,
            int currentSelectedLevel,
            int currentOtherLevel,
            int availableInorganicMb,
            int availableOrganicMb,
            int availableFe,
            int fePerTickOverride,
            int durationTicksOverride) {
        if (selectedKind == null
                || !canQuench(isEligibleWeapon, currentSelectedLevel, currentOtherLevel)) {
            resetProgress();
            return TickResult.idle();
        }

        Optional<QuenchCost> maybeCost = costForCurrentLevel(currentSelectedLevel);
        if (maybeCost.isEmpty()) {
            resetProgress();
            return TickResult.idle();
        }
        QuenchCost cost = maybeCost.get();

        if (activeKind != selectedKind
                || !Objects.equals(activeEnchantmentId, selectedKind.enchantmentId())
                || activeTargetLevel != cost.targetLevel()) {
            progressTicks = 0;
            activeKind = selectedKind;
            activeEnchantmentId = selectedKind.enchantmentId();
            activeTargetLevel = cost.targetLevel();
        }

        if (availableInorganicMb < cost.inorganicMb() || availableOrganicMb < cost.organicMb()) {
            return TickResult.insufficientFluid(selectedKind);
        }

        int effectiveFePerTick = fePerTickOverride > 0 ? fePerTickOverride : cost.fePerTick();
        int effectiveDuration =
                durationTicksOverride > 0 ? durationTicksOverride : cost.durationTicks();
        if (availableFe < effectiveFePerTick) {
            return TickResult.noPower(selectedKind);
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return TickResult.completed(
                    selectedKind,
                    cost.targetLevel(),
                    effectiveFePerTick,
                    cost.inorganicMb(),
                    cost.organicMb());
        }
        return TickResult.running(selectedKind, effectiveFePerTick);
    }

    /** Convenience tick overload using base EV tier cost parameters. */
    public TickResult tick(
            boolean isEligibleWeapon,
            QuenchEnchantmentKind selectedKind,
            int currentSelectedLevel,
            int currentOtherLevel,
            int availableInorganicMb,
            int availableOrganicMb,
            int availableFe) {
        return tick(
                isEligibleWeapon,
                selectedKind,
                currentSelectedLevel,
                currentOtherLevel,
                availableInorganicMb,
                availableOrganicMb,
                availableFe,
                0,
                0);
    }

    public void resetProgress() {
        progressTicks = 0;
        activeKind = null;
        activeEnchantmentId = null;
        activeTargetLevel = 0;
    }

    public int getProgressTicks() {
        return progressTicks;
    }

    public void setProgressTicks(int progressTicks) {
        this.progressTicks = Math.max(0, progressTicks);
    }

    public QuenchEnchantmentKind getActiveKind() {
        return activeKind;
    }

    public void setActiveKind(QuenchEnchantmentKind activeKind) {
        this.activeKind = activeKind;
        if (activeKind != null) {
            this.activeEnchantmentId = activeKind.enchantmentId();
        }
    }

    public String getActiveEnchantmentId() {
        return activeEnchantmentId;
    }

    public void setActiveEnchantmentId(String activeEnchantmentId) {
        this.activeEnchantmentId = activeEnchantmentId;
        this.activeKind = null;
        if (activeEnchantmentId != null) {
            for (QuenchEnchantmentKind kind : QuenchEnchantmentKind.values()) {
                if (kind.enchantmentId().equals(activeEnchantmentId)) {
                    this.activeKind = kind;
                    break;
                }
            }
        }
    }

    public int getActiveTargetLevel() {
        return activeTargetLevel;
    }

    public void setActiveTargetLevel(int activeTargetLevel) {
        this.activeTargetLevel = Math.max(0, activeTargetLevel);
    }
}

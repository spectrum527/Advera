package com.advera.avera.common.quench;

import java.util.Optional;

/**
 * Pure Java state machine and combat formulas for the Mana Quencher ({@code avera:mana_quencher})
 * and its two exclusive weapon enchantments ({@code avera:arcane_strike}, {@code avera:decay}).
 *
 * <p>Enforces strict sequential progression {@code 0 -> 1 -> 2 -> 3}, allows both enchantments to
 * coexist on the same weapon, computes Arcane Strike magic bonus damage ({@code 20% / 50% / 100%}),
 * and maps Decay levels 1/2/3 to 4-second ({@code 80t}) Wither amplifiers {@code 0 / 1 / 3} (I / II
 * / IV).
 */
public final class QuencherEngine {

    public static final int MAX_LEVEL = 3;
    public static final int DECAY_DURATION_TICKS = 80;

    public static final QuenchCost COST_LV1 = new QuenchCost(1, 2_000, 2_000, 51_200, 200);
    public static final QuenchCost COST_LV2 = new QuenchCost(2, 4_000, 4_000, 204_800, 400);
    public static final QuenchCost COST_LV3 = new QuenchCost(3, 8_000, 8_000, 614_400, 600);

    /** Operational status on a given tick. */
    public enum Status {
        IDLE,
        INSUFFICIENT_FLUID,
        NO_POWER,
        RUNNING
    }

    /** Outcome of ticking {@link QuencherEngine}. */
    public record TickResult(
            Status status,
            boolean completed,
            QuenchEnchantmentKind enchantment,
            int newLevel,
            int euConsumed,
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

        public static TickResult running(QuenchEnchantmentKind kind, int euConsumed) {
            return new TickResult(Status.RUNNING, false, kind, 0, euConsumed, 0, 0);
        }

        public static TickResult completed(
                QuenchEnchantmentKind kind,
                int newLevel,
                int euConsumed,
                int inorganicMb,
                int organicMb) {
            return new TickResult(
                    Status.RUNNING, true, kind, newLevel, euConsumed, inorganicMb, organicMb);
        }
    }

    private int progressTicks;
    private QuenchEnchantmentKind activeKind;
    private int activeTargetLevel;

    /**
     * Returns the cost to advance from {@code currentLevel} to {@code currentLevel + 1}.
     *
     * @param currentLevel current enchantment level ({@code 0}, {@code 1}, or {@code 2})
     * @return next-tier {@link QuenchCost}, or empty if already maxed or invalid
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
     * Returns the cost for a specific target level ({@code 1}, {@code 2}, or {@code 3}).
     *
     * @param targetLevel desired level
     * @return {@link QuenchCost}, or empty if out of range
     */
    public static Optional<QuenchCost> costForTargetLevel(int targetLevel) {
        return switch (targetLevel) {
            case 1 -> Optional.of(COST_LV1);
            case 2 -> Optional.of(COST_LV2);
            case 3 -> Optional.of(COST_LV3);
            default -> Optional.empty();
        };
    }

    /**
     * Checks whether a weapon can advance strictly sequentially from {@code currentLevel} to {@code
     * targetLevel} ({@code 0->1->2->3}).
     *
     * @param currentLevel current level on the weapon
     * @param targetLevel requested target level
     * @return {@code true} only if {@code currentLevel in [0, 2]} and {@code targetLevel ==
     *     currentLevel + 1}
     */
    public static boolean canAdvanceSequentially(int currentLevel, int targetLevel) {
        return currentLevel >= 0 && currentLevel < MAX_LEVEL && targetLevel == currentLevel + 1;
    }

    /**
     * Checks whether a weapon can be quenched with the selected enchantment. Both {@code
     * arcane_strike} and {@code decay} may coexist at any levels (0..3).
     *
     * @param isEligibleWeapon whether item matches {@code #avera:enchantable/quench_weapon}
     * @param currentSelectedLevel current level of the selected quench enchantment
     * @param currentOtherLevel current level of the other quench enchantment (always compatible)
     * @return {@code true} if quenching is allowed
     */
    public static boolean canQuench(
            boolean isEligibleWeapon, int currentSelectedLevel, int currentOtherLevel) {
        return isEligibleWeapon
                && currentSelectedLevel >= 0
                && currentSelectedLevel < MAX_LEVEL
                && currentOtherLevel >= 0;
    }

    /**
     * Returns the bonus magic damage multiplier for Arcane Strike level 1/2/3 ({@code 0.20 / 0.50 /
     * 1.00}).
     *
     * @param level enchantment level
     * @return multiplier ({@code 0.0} if {@code level <= 0})
     */
    public static double arcaneStrikeMultiplier(int level) {
        return switch (level) {
            case 1 -> 0.20;
            case 2 -> 0.50;
            default -> level >= 3 ? 1.00 : 0.0;
        };
    }

    /**
     * Computes bonus Arcane Strike magic damage for a melee or sweep hit.
     *
     * @param originalDamage melee hit damage before bonus
     * @param level Arcane Strike level (1..3)
     * @return bonus damage ({@code 0.0} when level or originalDamage is non-positive)
     */
    public static double arcaneStrikeBonusDamage(double originalDamage, int level) {
        if (originalDamage <= 0.0 || level <= 0) {
            return 0.0;
        }
        return originalDamage * arcaneStrikeMultiplier(level);
    }

    /**
     * Returns the fixed Wither duration in ticks applied by Decay ({@value #DECAY_DURATION_TICKS}
     * ticks = 4 seconds).
     *
     * @return {@code 80}
     */
    public static int decayDurationTicks() {
        return DECAY_DURATION_TICKS;
    }

    /**
     * Maps Decay level 1 / 2 / 3 to Minecraft Wither effect amplifier {@code 0 / 1 / 3} (Wither I /
     * II / IV, intentionally skipping III).
     *
     * @param level Decay enchantment level
     * @return Wither amplifier ({@code -1} if {@code level <= 0})
     */
    public static int decayAmplifier(int level) {
        return switch (level) {
            case 1 -> 0;
            case 2 -> 1;
            default -> level >= 3 ? 3 : -1;
        };
    }

    /**
     * Advances the Mana Quencher by one server tick.
     *
     * @param isEligibleWeapon whether weapon slot contains an eligible weapon
     * @param selectedKind GUI-selected target enchantment
     * @param currentSelectedLevel current level of {@code selectedKind} on the weapon
     * @param currentOtherLevel current level of the coexisting quench enchantment
     * @param availableInorganicMb available inorganic mana in mB
     * @param availableOrganicMb available organic mana in mB
     * @param availableEu stored EU in the machine buffer
     * @param euPerTickOverride optional upgraded EU/t ({@code <= 0} uses tier default)
     * @param durationTicksOverride optional upgraded duration ({@code <= 0} uses tier default)
     * @return tick outcome
     */
    public TickResult tick(
            boolean isEligibleWeapon,
            QuenchEnchantmentKind selectedKind,
            int currentSelectedLevel,
            int currentOtherLevel,
            int availableInorganicMb,
            int availableOrganicMb,
            int availableEu,
            int euPerTickOverride,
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

        if (activeKind != selectedKind || activeTargetLevel != cost.targetLevel()) {
            progressTicks = 0;
            activeKind = selectedKind;
            activeTargetLevel = cost.targetLevel();
        }

        if (availableInorganicMb < cost.inorganicMb() || availableOrganicMb < cost.organicMb()) {
            return TickResult.insufficientFluid(selectedKind);
        }

        int effectiveEuPerTick = euPerTickOverride > 0 ? euPerTickOverride : cost.euPerTick();
        int effectiveDuration =
                durationTicksOverride > 0 ? durationTicksOverride : cost.durationTicks();
        if (availableEu < effectiveEuPerTick) {
            return TickResult.noPower(selectedKind);
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return TickResult.completed(
                    selectedKind,
                    cost.targetLevel(),
                    effectiveEuPerTick,
                    cost.inorganicMb(),
                    cost.organicMb());
        }
        return TickResult.running(selectedKind, effectiveEuPerTick);
    }

    /** Convenience tick overload using base EV tier cost parameters. */
    public TickResult tick(
            boolean isEligibleWeapon,
            QuenchEnchantmentKind selectedKind,
            int currentSelectedLevel,
            int currentOtherLevel,
            int availableInorganicMb,
            int availableOrganicMb,
            int availableEu) {
        return tick(
                isEligibleWeapon,
                selectedKind,
                currentSelectedLevel,
                currentOtherLevel,
                availableInorganicMb,
                availableOrganicMb,
                availableEu,
                0,
                0);
    }

    public void resetProgress() {
        progressTicks = 0;
        activeKind = null;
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
    }

    public int getActiveTargetLevel() {
        return activeTargetLevel;
    }

    public void setActiveTargetLevel(int activeTargetLevel) {
        this.activeTargetLevel = Math.max(0, Math.min(MAX_LEVEL, activeTargetLevel));
    }
}

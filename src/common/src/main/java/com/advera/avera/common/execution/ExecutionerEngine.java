package com.advera.avera.common.execution;

import com.advera.avera.common.config.AveraConfigDefaults;
import com.advera.avera.common.mana.ManaAmount;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Pure Java domain engine for the High-Voltage Executioner ({@code
 * avera:high_voltage_executioner}).
 *
 * <p>Enforces target safety exemptions (players, tamed/owned companions, armor stands, blacklisted
 * entities), pulse interval scaling, energy pricing for {@link ExecutionMode#LOOT_DROP} ({@code 64
 * * 2^L}) vs {@link ExecutionMode#FLUID_HARVEST} (fixed {@code 64 EU}), and the kill-time nonlinear
 * fluid harvest formula bounded in {@code [40, 2500] mB}.
 */
public final class ExecutionerEngine {

    public static final int BASE_PULSE_INTERVAL_TICKS = 10;
    public static final int MIN_PULSE_INTERVAL_TICKS = 2;
    public static final int MAX_TARGETS_PER_PULSE = 8;
    public static final double DEFAULT_BASE_DAMAGE = AveraConfigDefaults.EXECUTIONER_BASE_DAMAGE;
    public static final int BASE_STRIKE_EU = 64;
    public static final int MAX_LOOTING_LEVEL = 3;

    public static final int MIN_FLUID_YIELD_MB = 40;
    public static final int MAX_FLUID_YIELD_MB = 2_500;
    public static final double HEALTH_CAP = 600.0;
    public static final double HEALTH_EXPONENT = 0.72;
    public static final double HEALTH_COEFFICIENT = 25.0;

    /**
     * Planned strike batch for one pulse of the Executioner.
     *
     * @param selectedTargets non-excluded targets chosen for this pulse (at most {@value
     *     #MAX_TARGETS_PER_PULSE})
     * @param totalEuRequired total EU to consume for all selected targets
     * @param euPerTarget EU per target strike
     * @param damagePerTarget damage applied to each target via standard hurt pipeline
     */
    public record PulsePlan(
            List<ExecutionTarget> selectedTargets,
            int totalEuRequired,
            int euPerTarget,
            double damagePerTarget) {}

    private ExecutionerEngine() {}

    /**
     * Computes the pulse interval in ticks given the installed overclocker count.
     *
     * <p>Formula: {@code max(2, round(10 * 0.7^overclockerCount))}.
     *
     * @param overclockerCount non-negative count of overclocker upgrades
     * @return pulse interval in ticks ({@code >= 2})
     */
    public static int pulseIntervalTicks(int overclockerCount) {
        int n = Math.max(0, overclockerCount);
        int computed = (int) Math.round(BASE_PULSE_INTERVAL_TICKS * Math.pow(0.7, n));
        return Math.max(MIN_PULSE_INTERVAL_TICKS, computed);
    }

    /**
     * Clamps looting slider level into {@code [0, 3]}.
     *
     * @param lootingLevel requested looting level
     * @return clamped looting level
     */
    public static int clampLootingLevel(int lootingLevel) {
        return Math.max(0, Math.min(MAX_LOOTING_LEVEL, lootingLevel));
    }

    /**
     * Computes EU cost per target per pulse strike.
     *
     * <p>In {@link ExecutionMode#LOOT_DROP}, cost is {@code 64 * 2^L} ({@code 64, 128, 256, 512}).
     * In {@link ExecutionMode#FLUID_HARVEST}, cost is always {@code 64} ({@code L = 0}).
     *
     * @param mode operating mode
     * @param lootingLevel configured looting level (ignored in fluid harvest mode)
     * @return EU per target per strike
     */
    public static int strikeEnergyPerTarget(ExecutionMode mode, int lootingLevel) {
        if (mode == ExecutionMode.FLUID_HARVEST) {
            return BASE_STRIKE_EU;
        }
        return BASE_STRIKE_EU * (1 << clampLootingLevel(lootingLevel));
    }

    /**
     * Evaluates the effective {@link CreatureCategory} of a target after safety exemptions.
     *
     * <p>Players, tamed/owned animals, armor stands, and blacklisted entities always resolve to
     * {@link CreatureCategory#EXCLUDED}.
     *
     * @param target candidate entity snapshot
     * @param blacklist entity IDs in {@code #avera:executioner_blacklist} (nullable)
     * @return effective creature category
     */
    public static CreatureCategory classifyTarget(ExecutionTarget target, Set<String> blacklist) {
        if (target == null) {
            return CreatureCategory.EXCLUDED;
        }
        if (target.isPlayer() || target.isTamedOrOwned() || target.isArmorStand()) {
            return CreatureCategory.EXCLUDED;
        }
        if (blacklist != null && blacklist.contains(target.entityId())) {
            return CreatureCategory.EXCLUDED;
        }
        return target.category();
    }

    /**
     * Returns whether a target is exempt from Executioner damage and fluid harvesting.
     *
     * @param target candidate entity
     * @param blacklist blacklisted entity IDs
     * @return {@code true} if excluded
     */
    public static boolean isExcluded(ExecutionTarget target, Set<String> blacklist) {
        return classifyTarget(target, blacklist) == CreatureCategory.EXCLUDED;
    }

    /**
     * Computes total mana fluid yield (mB) for a kill using the nonlinear max-health formula:
     * {@code min(2500, max(40, round(25.0 * pow(min(maxHealth, 600.0), 0.72))))}.
     *
     * @param maxHealth target entity maximum health
     * @return total yield in millibuckets within {@code [40, 2500]}
     */
    public static int computeTotalFluidYieldMb(double maxHealth) {
        double clampedHealth = Math.min(Math.max(0.0, maxHealth), HEALTH_CAP);
        int raw = (int) Math.round(HEALTH_COEFFICIENT * Math.pow(clampedHealth, HEALTH_EXPONENT));
        return Math.min(MAX_FLUID_YIELD_MB, Math.max(MIN_FLUID_YIELD_MB, raw));
    }

    /**
     * Computes the exact Inorganic/Organic fluid yield produced when the Executioner kills {@code
     * target} in {@link ExecutionMode#FLUID_HARVEST} mode.
     *
     * <p>Must be called strictly on kill (never per damage tick). Applies {@code
     * playerCreatedIronGolemMultiplier} when {@code target.isPlayerCreatedIronGolem()} is true.
     * Default equal-weight hybrids split {@code floor(V/2)} inorganic + {@code ceil(V/2)} organic.
     *
     * @param target killed target
     * @param blacklist blacklisted entity IDs (nullable)
     * @param playerCreatedIronGolemMultiplier multiplier for player-built iron golems (default 0.5)
     * @return produced {@link ManaAmount} ({@link ManaAmount#ZERO} if excluded or 0 yield)
     */
    public static ManaAmount computeKillFluidYield(
            ExecutionTarget target,
            Set<String> blacklist,
            double playerCreatedIronGolemMultiplier) {
        CreatureCategory effective = classifyTarget(target, blacklist);
        if (effective == CreatureCategory.EXCLUDED) {
            return ManaAmount.ZERO;
        }

        int total = computeTotalFluidYieldMb(target.maxHealth());
        if (target.isPlayerCreatedIronGolem()) {
            double mult = Math.max(0.0, playerCreatedIronGolemMultiplier);
            total = (int) Math.round(total * mult);
            if (total <= 0) {
                return ManaAmount.ZERO;
            }
        }

        return switch (effective) {
            case ORGANIC -> ManaAmount.ofOrganic(total);
            case INORGANIC -> ManaAmount.ofInorganic(total);
            case HYBRID -> splitHybrid(total, target.inorganicWeight(), target.organicWeight());
            case EXCLUDED -> ManaAmount.ZERO;
        };
    }

    /** Convenience overload using default {@code playerCreatedIronGolemMultiplier = 0.5}. */
    public static ManaAmount computeKillFluidYield(ExecutionTarget target, Set<String> blacklist) {
        return computeKillFluidYield(
                target, blacklist, AveraConfigDefaults.PLAYER_CREATED_IRON_GOLEM_MULTIPLIER);
    }

    private static ManaAmount splitHybrid(int total, double inorganicWeight, double organicWeight) {
        double wIn = Math.max(0.0, inorganicWeight);
        double wOrg = Math.max(0.0, organicWeight);
        double sum = wIn + wOrg;
        if (sum <= 0.0 || Math.abs(wIn - wOrg) < 1e-9) {
            return ManaAmount.splitHalf(total);
        }
        int inorg = (int) Math.round(total * (wIn / sum));
        inorg = Math.max(0, Math.min(total, inorg));
        int org = total - inorg;
        return new ManaAmount(inorg, org);
    }

    /**
     * Plans a single Executioner pulse across candidate entities in the 3x3x2 volume, enforcing
     * exclusions, max 8 targets per pulse, and available EU budget.
     *
     * @param candidates entities inside the 3x3x2 volume
     * @param blacklist blacklisted entity IDs (nullable)
     * @param mode operating mode
     * @param lootingLevel looting level (0..3, only affects LOOT_DROP)
     * @param availableEu current EU stored in machine buffer
     * @param baseDamage base damage per pulse per target (default 8.0)
     * @return immutable pulse plan
     */
    public static PulsePlan planPulse(
            List<ExecutionTarget> candidates,
            Set<String> blacklist,
            ExecutionMode mode,
            int lootingLevel,
            int availableEu,
            double baseDamage) {
        int euPerTarget = strikeEnergyPerTarget(mode, lootingLevel);
        double damage = Math.max(0.0, baseDamage);
        if (candidates == null || candidates.isEmpty() || availableEu < euPerTarget) {
            return new PulsePlan(List.of(), 0, euPerTarget, damage);
        }

        List<ExecutionTarget> selected = new ArrayList<>(MAX_TARGETS_PER_PULSE);
        int remainingEu = availableEu;
        for (ExecutionTarget candidate : candidates) {
            if (selected.size() >= MAX_TARGETS_PER_PULSE) {
                break;
            }
            if (isExcluded(candidate, blacklist)) {
                continue;
            }
            if (remainingEu < euPerTarget) {
                break;
            }
            selected.add(candidate);
            remainingEu -= euPerTarget;
        }
        return new PulsePlan(
                List.copyOf(selected), selected.size() * euPerTarget, euPerTarget, damage);
    }
}

package com.advera.avera.common.execution;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.config.AveraConfigDefaults;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaAmount;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Pure Java domain engine for the High-Voltage Executioner ({@code
 * avera:high_voltage_executioner}).
 *
 * <p>Enforces target safety exemptions (players, tamed/owned companions, armor stands, blacklisted
 * entities), pulse interval scaling, energy pricing for {@link ExecutionMode#LOOT_DROP} ({@code 256
 * * 2^L}) vs {@link ExecutionMode#FLUID_HARVEST} (fixed {@code 256 FE}), kill-time nonlinear fluid
 * harvest bounded in {@code [40, 2500] mB}, and extensible per-creature custom fluid outputs and
 * yield multipliers.
 */
public final class ExecutionerEngine {

    public static final int BASE_PULSE_INTERVAL_TICKS = 10;
    public static final int MIN_PULSE_INTERVAL_TICKS = 2;
    public static final int MAX_TARGETS_PER_PULSE = 8;
    public static final double DEFAULT_BASE_DAMAGE = AveraConfigDefaults.EXECUTIONER_BASE_DAMAGE;
    public static final int BASE_STRIKE_FE = 256;
    public static final int MAX_LOOTING_LEVEL = 3;

    public static final int MIN_FLUID_YIELD_MB = 40;
    public static final int MAX_FLUID_YIELD_MB = 2_500;
    public static final double HEALTH_CAP = 600.0;
    public static final double HEALTH_EXPONENT = 0.72;
    public static final double HEALTH_COEFFICIENT = 25.0;

    /** Planned strike batch for one pulse of the Executioner. */
    public record PulsePlan(
            List<ExecutionTarget> selectedTargets,
            int totalFeRequired,
            int fePerTarget,
            double damagePerTarget) {}

    private ExecutionerEngine() {}

    /** Computes the pulse interval in ticks: {@code max(2, round(10 * 0.7^overclockerCount))}. */
    public static int pulseIntervalTicks(int overclockerCount) {
        int n = Math.max(0, overclockerCount);
        int computed = (int) Math.round(BASE_PULSE_INTERVAL_TICKS * Math.pow(0.7, n));
        return Math.max(MIN_PULSE_INTERVAL_TICKS, computed);
    }

    /** Clamps looting slider level into {@code [0, 3]}. */
    public static int clampLootingLevel(int lootingLevel) {
        return Math.max(0, Math.min(MAX_LOOTING_LEVEL, lootingLevel));
    }

    /** Computes FE cost per target per pulse strike. */
    public static int strikeEnergyPerTarget(ExecutionMode mode, int lootingLevel) {
        if (mode == ExecutionMode.FLUID_HARVEST) {
            return BASE_STRIKE_FE;
        }
        return BASE_STRIKE_FE * (1 << clampLootingLevel(lootingLevel));
    }

    /** Evaluates the effective {@link CreatureCategory} of a target after safety exemptions. */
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

    /** Returns whether a target is exempt from Executioner damage and fluid harvesting. */
    public static boolean isExcluded(ExecutionTarget target, Set<String> blacklist) {
        return classifyTarget(target, blacklist) == CreatureCategory.EXCLUDED;
    }

    /**
     * Computes total mana fluid yield (mB) for a kill using the nonlinear max-health formula:
     * {@code min(2500, max(40, round(25.0 * pow(min(maxHealth, 600.0), 0.72))))}.
     */
    public static int computeTotalFluidYieldMb(double maxHealth) {
        double clampedHealth = Math.min(Math.max(0.0, maxHealth), HEALTH_CAP);
        int raw = (int) Math.round(HEALTH_COEFFICIENT * Math.pow(clampedHealth, HEALTH_EXPONENT));
        return Math.min(MAX_FLUID_YIELD_MB, Math.max(MIN_FLUID_YIELD_MB, raw));
    }

    /**
     * Computes the Inorganic/Organic {@link ManaAmount} yield produced when killing {@code target}
     * in {@link ExecutionMode#FLUID_HARVEST} mode. Applies both {@code yieldMultiplier} and {@code
     * playerCreatedIronGolemMultiplier}.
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
        double multiplier = target.yieldMultiplier();
        if (target.isPlayerCreatedIronGolem()) {
            multiplier *= Math.max(0.0, playerCreatedIronGolemMultiplier);
        }
        if (Math.abs(multiplier - 1.0) > 1e-9) {
            total = (int) Math.round(total * Math.max(0.0, multiplier));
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

    /**
     * Computes the generalized list of {@link FluidAmount} outputs produced when killing {@code
     * target} in {@link ExecutionMode#FLUID_HARVEST} mode.
     *
     * <p>When {@link ExecutionTarget#customFluidOutputs()} is non-empty, scales each custom fluid
     * entry by {@code yieldMultiplier} (and {@code playerCreatedIronGolemMultiplier} if applicable)
     * instead of emitting default inorganic/organic mana. Otherwise converts {@link
     * #computeKillFluidYield} to {@link FluidAmount} entries.
     */
    public static List<FluidAmount> computeKillFluids(
            ExecutionTarget target,
            Set<String> blacklist,
            double playerCreatedIronGolemMultiplier) {
        CreatureCategory effective = classifyTarget(target, blacklist);
        if (effective == CreatureCategory.EXCLUDED) {
            return List.of();
        }
        if (!target.customFluidOutputs().isEmpty()) {
            double multiplier = target.yieldMultiplier();
            if (target.isPlayerCreatedIronGolem()) {
                multiplier *= Math.max(0.0, playerCreatedIronGolemMultiplier);
            }
            if (multiplier <= 0.0) {
                return List.of();
            }
            List<FluidAmount> result = new ArrayList<>(target.customFluidOutputs().size());
            for (FluidAmount fa : target.customFluidOutputs()) {
                FluidAmount scaled = Math.abs(multiplier - 1.0) > 1e-9 ? fa.scale(multiplier) : fa;
                if (scaled.amountMb() > 0) {
                    result.add(scaled);
                }
            }
            return List.copyOf(result);
        }

        ManaAmount mana =
                computeKillFluidYield(target, blacklist, playerCreatedIronGolemMultiplier);
        if (mana.isEmpty()) {
            return List.of();
        }
        List<FluidAmount> result = new ArrayList<>(2);
        if (mana.inorganicMb() > 0) {
            result.add(new FluidAmount(AveraConstants.INORGANIC_MANA_ID, mana.inorganicMb()));
        }
        if (mana.organicMb() > 0) {
            result.add(new FluidAmount(AveraConstants.ORGANIC_MANA_ID, mana.organicMb()));
        }
        return List.copyOf(result);
    }

    /** Convenience overload using default {@code playerCreatedIronGolemMultiplier = 0.5}. */
    public static List<FluidAmount> computeKillFluids(
            ExecutionTarget target, Set<String> blacklist) {
        return computeKillFluids(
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

    /** Plans a single Executioner pulse across candidate entities in the 3x3x2 volume. */
    public static PulsePlan planPulse(
            List<ExecutionTarget> candidates,
            Set<String> blacklist,
            ExecutionMode mode,
            int lootingLevel,
            int availableFe,
            double baseDamage) {
        int fePerTarget = strikeEnergyPerTarget(mode, lootingLevel);
        double damage = Math.max(0.0, baseDamage);
        if (candidates == null || candidates.isEmpty() || availableFe < fePerTarget) {
            return new PulsePlan(List.of(), 0, fePerTarget, damage);
        }

        List<ExecutionTarget> selected = new ArrayList<>(MAX_TARGETS_PER_PULSE);
        int remainingFe = availableFe;
        for (ExecutionTarget candidate : candidates) {
            if (selected.size() >= MAX_TARGETS_PER_PULSE) {
                break;
            }
            if (isExcluded(candidate, blacklist)) {
                continue;
            }
            if (remainingFe < fePerTarget) {
                break;
            }
            selected.add(candidate);
            remainingFe -= fePerTarget;
        }
        return new PulsePlan(
                List.copyOf(selected), selected.size() * fePerTarget, fePerTarget, damage);
    }
}

package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.WipBlacklist;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java state machine for the Mold Press ({@code avera:mold_press}).
 *
 * <p>Validates template targets against blacklist and mold rules, checks clay ball counts ({@value
 * #NORMAL_CLAY_COST} normal, {@value #FRAGILE_CLAY_COST} fragile), NEVER consumes the original
 * template item, and strips all enchantments/damage/NBT/Data Components by emitting a pure {@link
 * MoldBlueprint} containing only {@code targetItemId}.
 */
public final class MoldPressEngine {

    public static final int DEFAULT_EU_PER_TICK = AveraConstants.MOLD_PRESS_EU_PER_TICK;
    public static final int DEFAULT_DURATION_TICKS = AveraConstants.MOLD_PRESS_DURATION_TICKS;
    public static final int NORMAL_CLAY_COST = 4;
    public static final int FRAGILE_CLAY_COST = 16;

    public static final String DENY_EMPTY = "empty_target";
    public static final String DENY_BLACKLISTED = "blacklisted";
    public static final String DENY_NO_RULE = "no_rule";
    public static final String DENY_INSUFFICIENT_CLAY = "insufficient_clay";

    /** Operational status of the Mold Press on a tick. */
    public enum Status {
        IDLE,
        OUTPUT_BLOCKED,
        NO_POWER,
        RUNNING
    }

    /** Result of validating whether a template item can be imprinted. */
    public record ValidationResult(
            boolean allowed, String denyReason, MoldRule rule, int requiredClayBalls) {

        public static ValidationResult allow(MoldRule rule) {
            return new ValidationResult(true, "", rule, requiredClayFor(rule));
        }

        public static ValidationResult deny(String reason, MoldRule rule, int requiredClay) {
            return new ValidationResult(false, reason, rule, requiredClay);
        }
    }

    /** Result of advancing {@link MoldPressEngine} by one tick. */
    public record TickResult(
            Status status,
            boolean completed,
            MoldBlueprint producedBlueprint,
            int clayConsumed,
            int euConsumed,
            boolean originalItemConsumed) {

        public static TickResult idle() {
            return new TickResult(Status.IDLE, false, null, 0, 0, false);
        }

        public static TickResult outputBlocked() {
            return new TickResult(Status.OUTPUT_BLOCKED, false, null, 0, 0, false);
        }

        public static TickResult noPower() {
            return new TickResult(Status.NO_POWER, false, null, 0, 0, false);
        }

        public static TickResult running(int euConsumed) {
            return new TickResult(Status.RUNNING, false, null, 0, euConsumed, false);
        }

        public static TickResult completed(
                MoldBlueprint blueprint, int clayConsumed, int euConsumed) {
            return new TickResult(Status.RUNNING, true, blueprint, clayConsumed, euConsumed, false);
        }
    }

    private int progressTicks;
    private String activeTargetItemId;

    /**
     * Computes clay balls required for a mold rule.
     *
     * @param rule mold rule
     * @return clay ball count ({@code 4} for normal, {@code 16} for fragile unless overridden)
     */
    public static int requiredClayFor(MoldRule rule) {
        if (rule == null) {
            return 0;
        }
        if (rule.clayBalls() > 0) {
            return rule.clayBalls();
        }
        return rule.durabilityKind() == MoldDurabilityKind.FRAGILE_ARTIFACT
                ? FRAGILE_CLAY_COST
                : NORMAL_CLAY_COST;
    }

    /**
     * Validates whether {@code targetItemId} can be imprinted with the given clay count, rule set,
     * and blacklist.
     *
     * @param targetItemId item ID in the template slot
     * @param availableClayBalls clay ball count in the clay slot
     * @param rules catalog of active mold rules keyed by target item ID
     * @param extraBlacklist additional blacklisted item IDs (e.g. {@code #avera:mold_blacklist})
     * @param enableDragonEggReplication whether dragon egg rules are enabled in config
     * @return validation result
     */
    public static ValidationResult validate(
            String targetItemId,
            int availableClayBalls,
            Map<String, MoldRule> rules,
            Set<String> extraBlacklist,
            boolean enableDragonEggReplication) {
        if (targetItemId == null || targetItemId.isBlank()) {
            return ValidationResult.deny(DENY_EMPTY, null, 0);
        }
        if (WipBlacklist.isBlockedTarget(targetItemId, enableDragonEggReplication)
                || (extraBlacklist != null && extraBlacklist.contains(targetItemId))) {
            return ValidationResult.deny(DENY_BLACKLISTED, null, 0);
        }
        MoldRule rule = rules != null ? rules.get(targetItemId) : null;
        if (rule == null) {
            return ValidationResult.deny(DENY_NO_RULE, null, 0);
        }
        int requiredClay = requiredClayFor(rule);
        if (availableClayBalls < requiredClay) {
            return ValidationResult.deny(DENY_INSUFFICIENT_CLAY, rule, requiredClay);
        }
        return ValidationResult.allow(rule);
    }

    /** Convenience validation overload using default {@code enableDragonEggReplication = false}. */
    public static ValidationResult validate(
            String targetItemId,
            int availableClayBalls,
            Map<String, MoldRule> rules,
            Set<String> extraBlacklist) {
        return validate(targetItemId, availableClayBalls, rules, extraBlacklist, false);
    }

    /**
     * Emits a completely sanitized {@link MoldBlueprint} carrying only the target item registry ID.
     *
     * <p>All enchantments, durability damage, custom display names, and custom NBT/Data Components
     * of the original template item are strictly excluded by design.
     *
     * @param rule validated mold rule
     * @return clean mold blueprint
     */
    public static MoldBlueprint imprint(MoldRule rule) {
        Objects.requireNonNull(rule, "rule");
        return rule.toBlueprint();
    }

    /**
     * Advances the Mold Press by one tick.
     *
     * @param validation pre-computed validation for current template & clay slots
     * @param outputSlotEmpty whether the output mold slot is empty
     * @param availableEu current EU stored in the machine buffer
     * @param euPerTick effective EU/t (after upgrades)
     * @param durationTicks effective duration in ticks (after upgrades)
     * @return tick outcome (guaranteed {@code originalItemConsumed == false})
     */
    public TickResult tick(
            ValidationResult validation,
            boolean outputSlotEmpty,
            int availableEu,
            int euPerTick,
            int durationTicks) {
        if (validation == null || !validation.allowed() || validation.rule() == null) {
            resetProgress();
            return TickResult.idle();
        }
        if (!outputSlotEmpty) {
            return TickResult.outputBlocked();
        }

        MoldRule rule = validation.rule();
        if (!Objects.equals(activeTargetItemId, rule.targetItemId())) {
            progressTicks = 0;
            activeTargetItemId = rule.targetItemId();
        }

        int effectiveEu = Math.max(0, euPerTick);
        int effectiveDuration = Math.max(1, durationTicks);
        if (availableEu < effectiveEu) {
            return TickResult.noPower();
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return TickResult.completed(imprint(rule), validation.requiredClayBalls(), effectiveEu);
        }
        return TickResult.running(effectiveEu);
    }

    /** Convenience tick overload using base LV parameters (16 EU/t, 200 ticks). */
    public TickResult tick(ValidationResult validation, boolean outputSlotEmpty, int availableEu) {
        return tick(
                validation,
                outputSlotEmpty,
                availableEu,
                DEFAULT_EU_PER_TICK,
                DEFAULT_DURATION_TICKS);
    }

    public void resetProgress() {
        progressTicks = 0;
        activeTargetItemId = null;
    }

    public int getProgressTicks() {
        return progressTicks;
    }

    public void setProgressTicks(int progressTicks) {
        this.progressTicks = Math.max(0, progressTicks);
    }

    public String getActiveTargetItemId() {
        return activeTargetItemId;
    }

    public void setActiveTargetItemId(String activeTargetItemId) {
        this.activeTargetItemId = activeTargetItemId;
    }
}

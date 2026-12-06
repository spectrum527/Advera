package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.WipBlacklist;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java state machine for the Mold Press ({@code avera:mold_press}).
 *
 * <p>Validates template targets against blacklist and mold rules, checks press consumable item
 * &amp; counts ({@value #NORMAL_CLAY_COST} normal clay, {@value #FRAGILE_CLAY_COST} fragile clay by
 * default, or custom {@link MoldRule#effectiveConsumableItemId()}), NEVER consumes the original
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
    public static final String DENY_WRONG_CONSUMABLE = "wrong_consumable";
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

        /** Returns the required consumable item ID for this validation result. */
        public String requiredConsumableItemId() {
            return rule != null
                    ? rule.effectiveConsumableItemId()
                    : MoldType.DEFAULT_CONSUMABLE_ITEM_ID;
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

    /** Computes consumable count required for a mold rule. */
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
     * Validates whether {@code targetItemId} can be imprinted with the given consumable item ID and
     * stack count, rule set, blacklist, and dragon-egg config toggle.
     */
    public static ValidationResult validate(
            String targetItemId,
            String consumableItemId,
            int availableConsumableCount,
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
        int requiredCount = requiredClayFor(rule);
        String expectedConsumable = rule.effectiveConsumableItemId();
        if (consumableItemId != null
                && !consumableItemId.isBlank()
                && !expectedConsumable.equals(consumableItemId)) {
            return ValidationResult.deny(DENY_WRONG_CONSUMABLE, rule, requiredCount);
        }
        if (availableConsumableCount < requiredCount) {
            return ValidationResult.deny(DENY_INSUFFICIENT_CLAY, rule, requiredCount);
        }
        return ValidationResult.allow(rule);
    }

    /**
     * Backwards-compatible validation overload assuming the consumable slot holds clay balls (or
     * whatever consumable the rule requires).
     */
    public static ValidationResult validate(
            String targetItemId,
            int availableClayBalls,
            Map<String, MoldRule> rules,
            Set<String> extraBlacklist,
            boolean enableDragonEggReplication) {
        return validate(
                targetItemId,
                null,
                availableClayBalls,
                rules,
                extraBlacklist,
                enableDragonEggReplication);
    }

    /** Convenience validation overload using default {@code enableDragonEggReplication = false}. */
    public static ValidationResult validate(
            String targetItemId,
            int availableClayBalls,
            Map<String, MoldRule> rules,
            Set<String> extraBlacklist) {
        return validate(targetItemId, availableClayBalls, rules, extraBlacklist, false);
    }

    /** Emits a completely sanitized {@link MoldBlueprint} carrying only the target registry ID. */
    public static MoldBlueprint imprint(MoldRule rule) {
        Objects.requireNonNull(rule, "rule");
        return rule.toBlueprint();
    }

    /** Advances the Mold Press by one tick. */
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

        int effectiveEu = euPerTick > 0 ? euPerTick : rule.effectiveEuPerTick();
        int effectiveDuration = durationTicks > 0 ? durationTicks : rule.effectiveDurationTicks();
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

    /** Convenience tick overload using the rule's effective EU/t and duration. */
    public TickResult tick(ValidationResult validation, boolean outputSlotEmpty, int availableEu) {
        int eu =
                validation != null && validation.rule() != null
                        ? validation.rule().effectiveEuPerTick()
                        : DEFAULT_EU_PER_TICK;
        int dur =
                validation != null && validation.rule() != null
                        ? validation.rule().effectiveDurationTicks()
                        : DEFAULT_DURATION_TICKS;
        return tick(validation, outputSlotEmpty, availableEu, eu, dur);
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

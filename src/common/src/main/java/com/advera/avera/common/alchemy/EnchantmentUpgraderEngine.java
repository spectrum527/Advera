package com.advera.avera.common.alchemy;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.config.AveraConfigDefaults;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java pricing, eligibility, and tick state machine for the Mana Enchantment Upgrader ({@code
 * avera:mana_enchantment_upgrader}).
 *
 * <p>Allows multi-level enchantments on gear or enchanted books to exceed their vanilla cap up to
 * {@code min(globalHardCap, vanillaMaxLevel + maxOvercapLevels)}, while unconditionally forbidding
 * {@code avera:arcane_strike}, {@code avera:decay}, configured forbidden enchantments, and any
 * single-level enchantment ({@code vanillaMaxLevel <= 1}).
 */
public final class EnchantmentUpgraderEngine {

    public static final Set<String> ALWAYS_FORBIDDEN =
            Set.of(AveraConstants.ARCANE_STRIKE_ID, AveraConstants.DECAY_ID);

    public static final String DENY_INVALID_LEVEL = "invalid_level";
    public static final String DENY_FORBIDDEN = "forbidden";
    public static final String DENY_SINGLE_LEVEL = "single_level";
    public static final String DENY_AT_CAP = "at_cap";

    public static final int IN_CAP_UNSTABLE_MANA_MB = 500;
    public static final int IN_CAP_LAPIS_DUST = 4;
    public static final int IN_CAP_EU_PER_TICK = 128;
    public static final int IN_CAP_DURATION_TICKS = 250;

    public static final int OVERCAP_BASE_MANA_MB = 1_000;
    public static final int OVERCAP_BASE_LAPIS_DUST = 4;
    public static final int OVERCAP_EU_PER_TICK = 256;
    public static final int OVERCAP_BASE_DURATION_TICKS = 250;

    /**
     * Eligibility and cost quote for upgrading one enchantment by +1 level.
     *
     * @param enchantId full enchantment registry ID
     * @param currentLevel current enchantment level on the item/book
     * @param targetLevel proposed next level ({@code currentLevel + 1} when allowed)
     * @param unstableManaMb required {@code avera:unstable_mana} in mB
     * @param lapisDust required {@code mhera:lapis_dust} count
     * @param energyPerTick base EU/t draw
     * @param durationTicks base processing time in ticks
     * @param allowed whether this upgrade is permitted
     * @param denyReason machine-readable reason code when {@code allowed == false}, empty otherwise
     */
    public record UpgradeQuote(
            String enchantId,
            int currentLevel,
            int targetLevel,
            int unstableManaMb,
            int lapisDust,
            int energyPerTick,
            int durationTicks,
            boolean allowed,
            String denyReason) {

        /** Returns total EU cost ({@code energyPerTick * durationTicks}). */
        public int totalEu() {
            return energyPerTick * durationTicks;
        }
    }

    /** Operational status on a given tick. */
    public enum Status {
        IDLE,
        INSUFFICIENT_RESOURCES,
        NO_POWER,
        RUNNING
    }

    /** Outcome of ticking {@link EnchantmentUpgraderEngine}. */
    public record TickResult(
            Status status,
            boolean completed,
            String enchantId,
            int newLevel,
            int euConsumed,
            int unstableManaConsumedMb,
            int lapisDustConsumed) {

        public static TickResult idle() {
            return new TickResult(Status.IDLE, false, null, 0, 0, 0, 0);
        }

        public static TickResult insufficientResources(String enchantId) {
            return new TickResult(Status.INSUFFICIENT_RESOURCES, false, enchantId, 0, 0, 0, 0);
        }

        public static TickResult noPower(String enchantId) {
            return new TickResult(Status.NO_POWER, false, enchantId, 0, 0, 0, 0);
        }

        public static TickResult running(String enchantId, int euConsumed) {
            return new TickResult(Status.RUNNING, false, enchantId, 0, euConsumed, 0, 0);
        }

        public static TickResult completed(
                String enchantId, int newLevel, int euConsumed, int unstableManaMb, int lapisDust) {
            return new TickResult(
                    Status.RUNNING,
                    true,
                    enchantId,
                    newLevel,
                    euConsumed,
                    unstableManaMb,
                    lapisDust);
        }
    }

    private int progressTicks;
    private String activeEnchantId;
    private int activeTargetLevel;

    /**
     * Checks whether an enchantment ID is forbidden by built-in rules or an extra forbidden set.
     *
     * @param enchantId enchantment registry ID
     * @param extraForbiddenIds optional additional forbidden IDs (e.g. from tag/config)
     * @return {@code true} if forbidden
     */
    public static boolean isForbidden(String enchantId, Set<String> extraForbiddenIds) {
        if (enchantId == null || enchantId.isBlank()) {
            return true;
        }
        return ALWAYS_FORBIDDEN.contains(enchantId)
                || (extraForbiddenIds != null && extraForbiddenIds.contains(enchantId));
    }

    /**
     * Computes the effective maximum level allowed for an enchantment.
     *
     * @param vanillaMaxLevel enchantment's vanilla maximum level
     * @param maxOvercapLevels configured maximum overcap levels above vanilla cap (default 3)
     * @param globalHardCap configured global maximum ceiling (default 10)
     * @return effective cap ({@code min(globalHardCap, vanillaMaxLevel + maxOvercapLevels)} for
     *     multi-level enchantments)
     */
    public static int effectiveMaxLevel(
            int vanillaMaxLevel, int maxOvercapLevels, int globalHardCap) {
        if (vanillaMaxLevel <= 1) {
            return vanillaMaxLevel;
        }
        int softCap = vanillaMaxLevel + Math.max(0, maxOvercapLevels);
        return Math.min(Math.max(1, globalHardCap), softCap);
    }

    /**
     * Produces an {@link UpgradeQuote} for upgrading an enchantment by +1 level.
     *
     * @param enchantId full enchantment registry ID
     * @param currentLevel current level on item/book
     * @param vanillaMaxLevel enchantment's vanilla max level
     * @param extraForbiddenIds optional tag/config forbidden enchantment IDs
     * @param maxOvercapLevels max overcap above vanilla cap (default 3)
     * @param globalHardCap global level cap (default 10)
     * @return upgrade quote with exact costs or deny reason
     */
    public static UpgradeQuote quote(
            String enchantId,
            int currentLevel,
            int vanillaMaxLevel,
            Set<String> extraForbiddenIds,
            int maxOvercapLevels,
            int globalHardCap) {
        if (enchantId == null || enchantId.isBlank() || currentLevel < 1) {
            return denied(enchantId == null ? "" : enchantId, currentLevel, DENY_INVALID_LEVEL);
        }
        if (isForbidden(enchantId, extraForbiddenIds)) {
            return denied(enchantId, currentLevel, DENY_FORBIDDEN);
        }
        if (vanillaMaxLevel <= 1) {
            return denied(enchantId, currentLevel, DENY_SINGLE_LEVEL);
        }

        int cap = effectiveMaxLevel(vanillaMaxLevel, maxOvercapLevels, globalHardCap);
        int targetLevel = currentLevel + 1;
        if (targetLevel > cap) {
            return denied(enchantId, currentLevel, DENY_AT_CAP);
        }

        int k = Math.max(0, targetLevel - vanillaMaxLevel);
        if (k == 0) {
            return new UpgradeQuote(
                    enchantId,
                    currentLevel,
                    targetLevel,
                    IN_CAP_UNSTABLE_MANA_MB,
                    IN_CAP_LAPIS_DUST,
                    IN_CAP_EU_PER_TICK,
                    IN_CAP_DURATION_TICKS,
                    true,
                    "");
        }

        int shift = Math.min(k - 1, 20);
        int factor = 1 << shift;
        return new UpgradeQuote(
                enchantId,
                currentLevel,
                targetLevel,
                OVERCAP_BASE_MANA_MB * factor,
                OVERCAP_BASE_LAPIS_DUST * factor,
                OVERCAP_EU_PER_TICK,
                OVERCAP_BASE_DURATION_TICKS * factor,
                true,
                "");
    }

    /** Convenience overload using default config caps ({@code maxOvercap=3, globalHardCap=10}). */
    public static UpgradeQuote quote(
            String enchantId,
            int currentLevel,
            int vanillaMaxLevel,
            Set<String> extraForbiddenIds) {
        return quote(
                enchantId,
                currentLevel,
                vanillaMaxLevel,
                extraForbiddenIds,
                AveraConfigDefaults.ENCHANT_UPGRADER_MAX_OVERCAP,
                AveraConfigDefaults.ENCHANT_UPGRADER_GLOBAL_HARD_CAP);
    }

    private static UpgradeQuote denied(String enchantId, int currentLevel, String reason) {
        return new UpgradeQuote(enchantId, currentLevel, currentLevel, 0, 0, 0, 0, false, reason);
    }

    /**
     * Advances an active upgrade operation by one server tick.
     *
     * @param quote active selected upgrade quote, or {@code null} if idle
     * @param availableUnstableManaMb current {@code avera:unstable_mana} in tank (mB)
     * @param availableLapisDust current lapis dust count in reagent slot
     * @param availableEu current EU stored in machine buffer
     * @param euPerTickOverride optional upgraded EU/t ({@code <= 0} uses quote default)
     * @param durationTicksOverride optional upgraded duration ({@code <= 0} uses quote default)
     * @return tick outcome
     */
    public TickResult tick(
            UpgradeQuote quote,
            int availableUnstableManaMb,
            int availableLapisDust,
            int availableEu,
            int euPerTickOverride,
            int durationTicksOverride) {
        if (quote == null || !quote.allowed()) {
            resetProgress();
            return TickResult.idle();
        }
        if (!Objects.equals(activeEnchantId, quote.enchantId())
                || activeTargetLevel != quote.targetLevel()) {
            progressTicks = 0;
            activeEnchantId = quote.enchantId();
            activeTargetLevel = quote.targetLevel();
        }

        if (availableUnstableManaMb < quote.unstableManaMb()
                || availableLapisDust < quote.lapisDust()) {
            return TickResult.insufficientResources(quote.enchantId());
        }

        int effectiveEu = euPerTickOverride > 0 ? euPerTickOverride : quote.energyPerTick();
        int effectiveDuration =
                durationTicksOverride > 0 ? durationTicksOverride : quote.durationTicks();
        if (availableEu < effectiveEu) {
            return TickResult.noPower(quote.enchantId());
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return TickResult.completed(
                    quote.enchantId(),
                    quote.targetLevel(),
                    effectiveEu,
                    quote.unstableManaMb(),
                    quote.lapisDust());
        }
        return TickResult.running(quote.enchantId(), effectiveEu);
    }

    /** Convenience tick overload using quote default EU/t and duration. */
    public TickResult tick(
            UpgradeQuote quote,
            int availableUnstableManaMb,
            int availableLapisDust,
            int availableEu) {
        return tick(quote, availableUnstableManaMb, availableLapisDust, availableEu, 0, 0);
    }

    public void resetProgress() {
        progressTicks = 0;
        activeEnchantId = null;
        activeTargetLevel = 0;
    }

    public int getProgressTicks() {
        return progressTicks;
    }

    public void setProgressTicks(int progressTicks) {
        this.progressTicks = Math.max(0, progressTicks);
    }

    public String getActiveEnchantId() {
        return activeEnchantId;
    }

    public void setActiveEnchantId(String activeEnchantId) {
        this.activeEnchantId = activeEnchantId;
    }

    public int getActiveTargetLevel() {
        return activeTargetLevel;
    }

    public void setActiveTargetLevel(int activeTargetLevel) {
        this.activeTargetLevel = Math.max(0, activeTargetLevel);
    }
}

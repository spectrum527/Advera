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
 * {@code avera:arcane_strike}, {@code avera:decay}, configured/tagged/overridden forbidden
 * enchantments, and any single-level enchantment ({@code vanillaMaxLevel <= 1}). Consults {@link
 * UpgraderOverrideRegistry} for per-enchantment {@code forbidden}, {@code maxOvercap}, {@code
 * costMultiplier}, and {@code catalystTag} overrides.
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
    public static final int IN_CAP_FE_PER_TICK = 512;
    public static final int IN_CAP_DURATION_TICKS = 250;

    public static final int OVERCAP_BASE_MANA_MB = 1_000;
    public static final int OVERCAP_BASE_LAPIS_DUST = 4;
    public static final int OVERCAP_FE_PER_TICK = 1_024;
    public static final int OVERCAP_BASE_DURATION_TICKS = 250;

    /**
     * Eligibility and cost quote for upgrading one enchantment by +1 level.
     *
     * @param enchantId full enchantment registry ID
     * @param currentLevel current enchantment level on the item/book
     * @param targetLevel proposed next level ({@code currentLevel + 1} when allowed)
     * @param unstableManaMb required {@code avera:unstable_mana} in mB
     * @param lapisDust required catalyst count (lapis dust or custom {@code catalystTag})
     * @param energyPerTick base FE/t draw
     * @param durationTicks base processing time in ticks
     * @param allowed whether this upgrade is permitted
     * @param denyReason machine-readable reason code when {@code allowed == false}, empty otherwise
     * @param catalystTag optional custom catalyst item or {@code #tag} override (nullable for
     *     default lapis dust)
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
            String denyReason,
            String catalystTag) {

        public UpgradeQuote {
            if (catalystTag != null && catalystTag.isBlank()) {
                catalystTag = null;
            }
        }

        /** Backwards-compatible 9-argument constructor using default lapis dust catalyst. */
        public UpgradeQuote(
                String enchantId,
                int currentLevel,
                int targetLevel,
                int unstableManaMb,
                int lapisDust,
                int energyPerTick,
                int durationTicks,
                boolean allowed,
                String denyReason) {
            this(
                    enchantId,
                    currentLevel,
                    targetLevel,
                    unstableManaMb,
                    lapisDust,
                    energyPerTick,
                    durationTicks,
                    allowed,
                    denyReason,
                    null);
        }

        /** Returns total FE cost ({@code energyPerTick * durationTicks}). */
        public int totalFe() {
            return energyPerTick * durationTicks;
        }

        /** Returns whether this quote requires a custom catalyst instead of default lapis dust. */
        public boolean hasCustomCatalyst() {
            return catalystTag != null && !catalystTag.isBlank();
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
            int feConsumed,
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

        public static TickResult running(String enchantId, int feConsumed) {
            return new TickResult(Status.RUNNING, false, enchantId, 0, feConsumed, 0, 0);
        }

        public static TickResult completed(
                String enchantId, int newLevel, int feConsumed, int unstableManaMb, int lapisDust) {
            return new TickResult(
                    Status.RUNNING,
                    true,
                    enchantId,
                    newLevel,
                    feConsumed,
                    unstableManaMb,
                    lapisDust);
        }
    }

    private int progressTicks;
    private String activeEnchantId;
    private int activeTargetLevel;

    /**
     * Checks whether an enchantment ID is forbidden by built-in rules, extra forbidden set, or
     * registered {@link UpgraderOverrideRegistry} rules.
     */
    public static boolean isForbidden(String enchantId, Set<String> extraForbiddenIds) {
        return isForbidden(
                enchantId,
                extraForbiddenIds,
                UpgraderOverrideRegistry.find(enchantId).orElse(null));
    }

    /** Checks whether an enchantment ID is forbidden considering an explicit override. */
    public static boolean isForbidden(
            String enchantId, Set<String> extraForbiddenIds, UpgraderOverride override) {
        if (enchantId == null || enchantId.isBlank()) {
            return true;
        }
        if (ALWAYS_FORBIDDEN.contains(enchantId)) {
            return true;
        }
        if (extraForbiddenIds != null && extraForbiddenIds.contains(enchantId)) {
            return true;
        }
        return override != null && override.forbidden();
    }

    /** Computes the effective maximum level allowed for an enchantment. */
    public static int effectiveMaxLevel(
            int vanillaMaxLevel, int maxOvercapLevels, int globalHardCap) {
        if (vanillaMaxLevel <= 1) {
            return vanillaMaxLevel;
        }
        int softCap = vanillaMaxLevel + Math.max(0, maxOvercapLevels);
        return Math.min(Math.max(1, globalHardCap), softCap);
    }

    /**
     * Produces an {@link UpgradeQuote} using an explicit {@link UpgraderOverride} (nullable).
     * Built-in quench exclusives ({@code avera:arcane_strike}, {@code avera:decay}) and
     * single-level enchantments ({@code vanillaMaxLevel <= 1}) are ALWAYS denied regardless of any
     * override.
     */
    public static UpgradeQuote quote(
            String enchantId,
            int currentLevel,
            int vanillaMaxLevel,
            Set<String> extraForbiddenIds,
            int maxOvercapLevels,
            int globalHardCap,
            UpgraderOverride override) {
        if (enchantId == null || enchantId.isBlank() || currentLevel < 1) {
            return denied(enchantId == null ? "" : enchantId, currentLevel, DENY_INVALID_LEVEL);
        }
        if (isForbidden(enchantId, extraForbiddenIds, override)) {
            return denied(enchantId, currentLevel, DENY_FORBIDDEN);
        }
        if (vanillaMaxLevel <= 1) {
            return denied(enchantId, currentLevel, DENY_SINGLE_LEVEL);
        }

        int effectiveOvercap =
                override != null && override.maxOvercap() != null
                        ? override.maxOvercap()
                        : maxOvercapLevels;
        int cap = effectiveMaxLevel(vanillaMaxLevel, effectiveOvercap, globalHardCap);
        int targetLevel = currentLevel + 1;
        if (targetLevel > cap) {
            return denied(enchantId, currentLevel, DENY_AT_CAP);
        }

        double costMult = override != null ? override.costMultiplier() : 1.0;
        String catalystTag = override != null ? override.catalystTag() : null;

        int k = Math.max(0, targetLevel - vanillaMaxLevel);
        int baseMana;
        int baseCatalyst;
        int fePerTick;
        int baseDuration;
        if (k == 0) {
            baseMana = IN_CAP_UNSTABLE_MANA_MB;
            baseCatalyst = IN_CAP_LAPIS_DUST;
            fePerTick = IN_CAP_FE_PER_TICK;
            baseDuration = IN_CAP_DURATION_TICKS;
        } else {
            int shift = Math.min(k - 1, 20);
            int factor = 1 << shift;
            baseMana = OVERCAP_BASE_MANA_MB * factor;
            baseCatalyst = OVERCAP_BASE_LAPIS_DUST * factor;
            fePerTick = OVERCAP_FE_PER_TICK;
            baseDuration = OVERCAP_BASE_DURATION_TICKS * factor;
        }

        int finalMana = scaleCost(baseMana, costMult);
        int finalCatalyst = scaleCost(baseCatalyst, costMult);
        int finalDuration = scaleCost(baseDuration, costMult);

        return new UpgradeQuote(
                enchantId,
                currentLevel,
                targetLevel,
                finalMana,
                finalCatalyst,
                fePerTick,
                finalDuration,
                true,
                "",
                catalystTag);
    }

    private static int scaleCost(int base, double multiplier) {
        if (Math.abs(multiplier - 1.0) < 1e-9) {
            return base;
        }
        return Math.max(1, (int) Math.round(base * multiplier));
    }

    /**
     * Produces an {@link UpgradeQuote} consulting {@link UpgraderOverrideRegistry} automatically.
     */
    public static UpgradeQuote quote(
            String enchantId,
            int currentLevel,
            int vanillaMaxLevel,
            Set<String> extraForbiddenIds,
            int maxOvercapLevels,
            int globalHardCap) {
        return quote(
                enchantId,
                currentLevel,
                vanillaMaxLevel,
                extraForbiddenIds,
                maxOvercapLevels,
                globalHardCap,
                UpgraderOverrideRegistry.find(enchantId).orElse(null));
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
        return new UpgradeQuote(
                enchantId, currentLevel, currentLevel, 0, 0, 0, 0, false, reason, null);
    }

    /** Advances an active upgrade operation by one server tick. */
    public TickResult tick(
            UpgradeQuote quote,
            int availableUnstableManaMb,
            int availableLapisDust,
            int availableFe,
            int fePerTickOverride,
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

        int effectiveFe = fePerTickOverride > 0 ? fePerTickOverride : quote.energyPerTick();
        int effectiveDuration =
                durationTicksOverride > 0 ? durationTicksOverride : quote.durationTicks();
        if (availableFe < effectiveFe) {
            return TickResult.noPower(quote.enchantId());
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return TickResult.completed(
                    quote.enchantId(),
                    quote.targetLevel(),
                    effectiveFe,
                    quote.unstableManaMb(),
                    quote.lapisDust());
        }
        return TickResult.running(quote.enchantId(), effectiveFe);
    }

    /** Convenience tick overload using quote default FE/t and duration. */
    public TickResult tick(
            UpgradeQuote quote,
            int availableUnstableManaMb,
            int availableLapisDust,
            int availableFe) {
        return tick(quote, availableUnstableManaMb, availableLapisDust, availableFe, 0, 0);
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

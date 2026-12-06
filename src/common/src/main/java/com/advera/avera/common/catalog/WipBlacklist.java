package com.advera.avera.common.catalog;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Unimplemented WIP content blacklist and configurable target guards (e.g. dragon egg replication,
 * Aether dungeon key recasting), with extensible {@link Policy} hooks for external addons.
 */
public final class WipBlacklist {

    /** Policy evaluation outcome returned by an external {@link Policy}. */
    public enum Decision {
        /** Defer to subsequent policies and built-in rules. */
        DEFAULT,
        /** Explicitly allow this registry ID even if built-in rules would block it. */
        ALLOW,
        /** Explicitly block this registry ID. */
        BLOCK
    }

    /**
     * Extensible policy hook allowing external addons to augment or override WIP/target filtering.
     */
    @FunctionalInterface
    public interface Policy {

        /**
         * Evaluates whether {@code id} should be blocked or explicitly allowed.
         *
         * @param id item or entity registry ID
         * @param enableDragonEggReplication current server config flag (meaningful for mold target
         *     checks)
         * @return {@link Decision#ALLOW}, {@link Decision#BLOCK}, or {@link Decision#DEFAULT}
         */
        Decision evaluate(String id, boolean enableDragonEggReplication);
    }

    /**
     * Six unimplemented WIP IDs from Twilight Forest and Ice and Fire that must never enter default
     * conversions, mold rules, fabricator recipes, or creature categories.
     */
    public static final Set<String> DEFAULT_WIP_IDS =
            Set.of(
                    "twilightforest:cube_of_annihilation",
                    "twilightforest:harbinger_cube",
                    "twilightforest:roving_cube",
                    "twilightforest:adherent",
                    "iceandfire:dread_queen",
                    "iceandfire:black_frost");

    public static final Set<String> AETHER_DUNGEON_KEY_IDS =
            Set.of(
                    "aether:bronze_dungeon_key",
                    "aether:silver_dungeon_key",
                    "aether:gold_dungeon_key");

    private static final String IAF_DRAGON_EGG_PREFIX = "iceandfire:dragonegg_";
    private static final CopyOnWriteArrayList<Policy> POLICIES = new CopyOnWriteArrayList<>();

    private WipBlacklist() {}

    /** Registers a custom {@link Policy} hook evaluated before built-in blacklist rules. */
    public static void registerPolicy(Policy policy) {
        Objects.requireNonNull(policy, "policy");
        POLICIES.addIfAbsent(policy);
    }

    /** Removes a previously registered {@link Policy}. */
    public static void unregisterPolicy(Policy policy) {
        if (policy != null) {
            POLICIES.remove(policy);
        }
    }

    /** Returns an immutable snapshot of all registered {@link Policy} hooks. */
    public static List<Policy> policies() {
        return List.copyOf(POLICIES);
    }

    /** Clears all registered custom {@link Policy} hooks (restoring pure default behavior). */
    public static void clearPolicies() {
        POLICIES.clear();
    }

    private static Decision evaluatePolicies(String id, boolean enableDragonEggReplication) {
        if (POLICIES.isEmpty()) {
            return Decision.DEFAULT;
        }
        for (Policy policy : POLICIES) {
            Decision decision = policy.evaluate(id, enableDragonEggReplication);
            if (decision != null && decision != Decision.DEFAULT) {
                return decision;
            }
        }
        return Decision.DEFAULT;
    }

    /**
     * Checks whether a registry ID is blocked as unimplemented WIP content (respecting registered
     * {@link Policy} hooks).
     *
     * @param id item or entity registry ID
     * @return {@code true} if blocked
     */
    public static boolean isWipBlocked(String id) {
        if (id == null) {
            return false;
        }
        Decision decision = evaluatePolicies(id, false);
        if (decision == Decision.ALLOW) {
            return false;
        }
        if (decision == Decision.BLOCK) {
            return true;
        }
        return DEFAULT_WIP_IDS.contains(id);
    }

    /**
     * Checks whether an item ID is an Ice and Fire dragon egg ({@code iceandfire:dragonegg_*}).
     *
     * @param itemId item registry ID
     * @return {@code true} if dragon egg
     */
    public static boolean isDragonEgg(String itemId) {
        return itemId != null && itemId.startsWith(IAF_DRAGON_EGG_PREFIX);
    }

    /**
     * Checks whether an item ID is blocked from mold imprinting / replication under the given
     * config toggle and registered {@link Policy} hooks.
     *
     * @param itemId item registry ID
     * @param enableDragonEggReplication server config toggle for dragon egg replication
     * @return {@code true} if blocked
     */
    public static boolean isBlockedTarget(String itemId, boolean enableDragonEggReplication) {
        if (itemId == null) {
            return false;
        }
        Decision decision = evaluatePolicies(itemId, enableDragonEggReplication);
        if (decision == Decision.ALLOW) {
            return false;
        }
        if (decision == Decision.BLOCK) {
            return true;
        }
        if (DEFAULT_WIP_IDS.contains(itemId)) {
            return true;
        }
        return !enableDragonEggReplication && isDragonEgg(itemId);
    }

    /**
     * Checks whether an item ID is one of the three Aether dungeon keys.
     *
     * @param itemId item registry ID
     * @return {@code true} if an Aether dungeon key
     */
    public static boolean isAetherDungeonKey(String itemId) {
        return itemId != null && AETHER_DUNGEON_KEY_IDS.contains(itemId);
    }
}

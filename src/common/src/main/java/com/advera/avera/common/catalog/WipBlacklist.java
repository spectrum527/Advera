package com.advera.avera.common.catalog;

import java.util.Set;

/**
 * Unimplemented WIP content blacklist and configurable target guards (e.g. dragon egg replication,
 * Aether dungeon key recasting).
 */
public final class WipBlacklist {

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

    private WipBlacklist() {}

    /**
     * Checks whether a registry ID is unconditionally blocked as unimplemented WIP content.
     *
     * @param id item or entity registry ID
     * @return {@code true} if blocked
     */
    public static boolean isWipBlocked(String id) {
        return id != null && DEFAULT_WIP_IDS.contains(id);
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
     * config toggle.
     *
     * @param itemId item registry ID
     * @param enableDragonEggReplication server config toggle for dragon egg replication
     * @return {@code true} if blocked
     */
    public static boolean isBlockedTarget(String itemId, boolean enableDragonEggReplication) {
        if (isWipBlocked(itemId)) {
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

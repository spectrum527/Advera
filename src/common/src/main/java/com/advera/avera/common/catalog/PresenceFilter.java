package com.advera.avera.common.catalog;

/**
 * Platform-agnostic runtime registry and mod-presence probe used by {@link RecipeCatalogPruner} to
 * silently drop entries for absent optional adventure mods or version-specific items.
 */
public interface PresenceFilter {

    /**
     * Returns whether a mod with the given ID is currently loaded.
     *
     * @param modId mod ID (e.g. {@code "twilightforest"}, {@code "aether"})
     * @return {@code true} if loaded
     */
    boolean isModLoaded(String modId);

    /**
     * Returns whether an item with the given full registry ID exists in the item registry.
     *
     * @param itemId full item ID (e.g. {@code "minecraft:turtle_scute"})
     * @return {@code true} if registered
     */
    boolean itemExists(String itemId);

    /**
     * Returns whether an entity type with the given full registry ID exists in the entity registry.
     *
     * @param entityId full entity ID (e.g. {@code "cataclysm:ignis"})
     * @return {@code true} if registered
     */
    boolean entityExists(String entityId);

    /**
     * Returns whether an item tag (without leading {@code #}) resolves to at least one entry.
     * Defaults to {@code true} so callers without tag-bound registries during early load still keep
     * tag entries whose {@code required_mod} is loaded.
     *
     * @param tagId tag ID without leading {@code #} (e.g. {@code "avera:iaf_dragon_scales"})
     * @return {@code true} if tag has entries
     */
    default boolean tagHasEntries(String tagId) {
        return true;
    }
}

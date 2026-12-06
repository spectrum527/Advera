package com.advera.avera.common.alchemy;

import com.advera.avera.common.catalog.PresenceFilter;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe layered registry of {@link UpgraderOverride} rules for the Mana Enchantment Upgrader
 * ({@code data/*\/avera_data/upgrader_overrides/*.json}).
 */
public final class UpgraderOverrideRegistry {

    private static final Object LOCK = new Object();
    private static final Map<String, UpgraderOverride> PROGRAMMATIC = new LinkedHashMap<>();
    private static final Map<String, UpgraderOverride> DATAPACK = new LinkedHashMap<>();
    private static volatile PresenceFilter activeFilter;
    private static volatile Map<String, UpgraderOverride> snapshot = Map.of();

    private UpgraderOverrideRegistry() {}

    /** Registers a programmatic override persisted across datapack reloads. */
    public static void registerProgrammatic(UpgraderOverride override) {
        Objects.requireNonNull(override, "override");
        synchronized (LOCK) {
            PROGRAMMATIC.put(override.enchantmentId(), override);
            rebuildLocked();
        }
    }

    /** Returns an immutable snapshot of programmatic overrides. */
    public static List<UpgraderOverride> programmaticEntries() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC.values());
        }
    }

    /** Replaces the datapack layer after reload. */
    public static void replaceDatapack(
            Collection<UpgraderOverride> datapackOverrides, PresenceFilter filter) {
        synchronized (LOCK) {
            DATAPACK.clear();
            if (datapackOverrides != null) {
                for (UpgraderOverride override : datapackOverrides) {
                    if (override != null) {
                        DATAPACK.put(override.enchantmentId(), override);
                    }
                }
            }
            activeFilter = filter;
            rebuildLocked();
        }
    }

    /** Replaces the datapack layer keeping the active filter. */
    public static void replaceDatapack(Collection<UpgraderOverride> datapackOverrides) {
        replaceDatapack(datapackOverrides, activeFilter);
    }

    /** Clears all programmatic and datapack overrides. */
    public static void resetToDefaults() {
        synchronized (LOCK) {
            PROGRAMMATIC.clear();
            DATAPACK.clear();
            activeFilter = null;
            snapshot = Map.of();
        }
    }

    /** Returns all active overrides keyed by enchantment ID. */
    public static Map<String, UpgraderOverride> all() {
        return snapshot;
    }

    /** Looks up an override for {@code enchantmentId}. */
    public static Optional<UpgraderOverride> find(String enchantmentId) {
        if (enchantmentId == null || enchantmentId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.get(enchantmentId));
    }

    private static void rebuildLocked() {
        Map<String, UpgraderOverride> merged = new LinkedHashMap<>();
        for (UpgraderOverride override : PROGRAMMATIC.values()) {
            if (override != null && passesFilter(override, activeFilter)) {
                merged.put(override.enchantmentId(), override);
            }
        }
        for (UpgraderOverride override : DATAPACK.values()) {
            if (override != null && passesFilter(override, activeFilter)) {
                merged.put(override.enchantmentId(), override);
            }
        }
        snapshot = Collections.unmodifiableMap(merged);
    }

    private static boolean passesFilter(UpgraderOverride override, PresenceFilter filter) {
        if (filter == null) {
            return true;
        }
        if (override.requiredMod() != null
                && !override.requiredMod().isBlank()
                && !filter.isModLoaded(override.requiredMod())) {
            return false;
        }
        return filter.enchantmentExists(override.enchantmentId());
    }
}

package com.advera.avera.common.execution;

import java.util.Locale;

/** Biological/elemental mana classification for entities targeted by the Executioner. */
public enum CreatureCategory {
    /** Yields 100% Organic Mana fluid. */
    ORGANIC,
    /** Yields 100% Inorganic Mana fluid. */
    INORGANIC,
    /** Yields mixed Inorganic + Organic Mana fluid (default 50%/50% or custom JSON weights). */
    HYBRID,
    /** Exempt from Executioner targeting and fluid harvest (players, tamed pets, blacklisted). */
    EXCLUDED;

    /**
     * Parses a serialized creature category name.
     *
     * @param name category name (case-insensitive)
     * @return matching {@link CreatureCategory}
     */
    public static CreatureCategory fromName(String name) {
        if (name == null) {
            return EXCLUDED;
        }
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "organic" -> ORGANIC;
            case "inorganic" -> INORGANIC;
            case "hybrid" -> HYBRID;
            case "excluded" -> EXCLUDED;
            default -> throw new IllegalArgumentException("Unknown creature category: " + name);
        };
    }
}

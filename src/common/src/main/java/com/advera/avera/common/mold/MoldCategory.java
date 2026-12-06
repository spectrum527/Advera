package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import java.util.Locale;

/** Target fabrication machine category for a mold. */
public enum MoldCategory {
    CASTING("casting", AveraConstants.MANA_CASTER_PATH),
    ASSEMBLING("assembling", AveraConstants.MANA_ASSEMBLER_PATH);

    private final String serializedName;
    private final String machinePath;

    MoldCategory(String serializedName, String machinePath) {
        this.serializedName = serializedName;
        this.machinePath = machinePath;
    }

    public String serializedName() {
        return serializedName;
    }

    public String machinePath() {
        return machinePath;
    }

    /** Resolves this legacy enum value to its corresponding built-in {@link MoldType}. */
    public MoldType toMoldType() {
        return MoldTypeRegistry.fromCategory(this);
    }

    /**
     * Parses a serialized mold category name ({@code "casting"} or {@code "assembling"}).
     *
     * @param name serialized name
     * @return matching {@link MoldCategory}
     */
    public static MoldCategory fromName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Mold category must not be null");
        }
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "casting", "mana_caster" -> CASTING;
            case "assembling", "mana_assembler" -> ASSEMBLING;
            default -> throw new IllegalArgumentException("Unknown mold category: " + name);
        };
    }
}

package com.advera.avera.common.mold;

import java.util.Locale;

/** Durability behavior of a mold blueprint. */
public enum MoldDurabilityKind {
    /** Reusable without wear ({@code casting_mold} / {@code assembly_mold}). */
    INFINITE("infinite"),
    /** Finite-use artifact mold that shatters at 0 uses ({@code fragile_*_mold}). */
    FRAGILE_ARTIFACT("fragile_artifact");

    private final String serializedName;

    MoldDurabilityKind(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    /**
     * Parses a serialized durability kind ({@code "infinite"} or {@code "fragile_artifact"}).
     *
     * @param name serialized name
     * @return matching {@link MoldDurabilityKind}
     */
    public static MoldDurabilityKind fromName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Mold durability kind must not be null");
        }
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "infinite" -> INFINITE;
            case "fragile_artifact", "fragile" -> FRAGILE_ARTIFACT;
            default -> throw new IllegalArgumentException("Unknown mold durability kind: " + name);
        };
    }
}

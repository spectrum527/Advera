package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe registry of {@link MoldType} definitions, pre-populated with {@link #CASTING} and
 * {@link #ASSEMBLING}.
 */
public final class MoldTypeRegistry {

    public static final MoldType CASTING =
            new MoldType(
                    MoldCategory.CASTING.serializedName(),
                    AveraConstants.MANA_CASTER_PATH,
                    AveraConstants.CASTING_MOLD_ID,
                    AveraConstants.FRAGILE_CASTING_MOLD_ID);

    public static final MoldType ASSEMBLING =
            new MoldType(
                    MoldCategory.ASSEMBLING.serializedName(),
                    AveraConstants.MANA_ASSEMBLER_PATH,
                    AveraConstants.ASSEMBLY_MOLD_ID,
                    AveraConstants.FRAGILE_ASSEMBLY_MOLD_ID);

    private static final List<MoldType> DEFAULTS = List.of(CASTING, ASSEMBLING);

    private static final Object LOCK = new Object();
    private static final Map<String, MoldType> PROGRAMMATIC = new LinkedHashMap<>();
    private static volatile Snapshot snapshot = buildSnapshot(List.of());

    private record Snapshot(
            Map<String, MoldType> byId,
            Map<String, MoldType> byMachinePath,
            List<MoldType> ordered) {}

    private MoldTypeRegistry() {}

    /** Returns built-in default mold types ({@code casting} and {@code assembling}). */
    public static List<MoldType> defaults() {
        return DEFAULTS;
    }

    /** Registers a custom {@link MoldType} persisted across reloads. */
    public static void registerProgrammatic(MoldType moldType) {
        Objects.requireNonNull(moldType, "moldType");
        synchronized (LOCK) {
            PROGRAMMATIC.put(moldType.id(), moldType);
            snapshot = buildSnapshot(PROGRAMMATIC.values());
        }
    }

    /** Returns all active mold types in registration order. */
    public static List<MoldType> all() {
        return snapshot.ordered();
    }

    /** Looks up a mold type by ID or machine path alias (case-insensitive). */
    public static Optional<MoldType> findById(String idOrMachine) {
        if (idOrMachine == null || idOrMachine.isBlank()) {
            return Optional.empty();
        }
        String key = idOrMachine.trim().toLowerCase(Locale.ROOT);
        MoldType byId = snapshot.byId().get(key);
        if (byId != null) {
            return Optional.of(byId);
        }
        return Optional.ofNullable(snapshot.byMachinePath().get(key));
    }

    /** Looks up a mold type by target fabricator machine path. */
    public static Optional<MoldType> findByMachinePath(String machinePath) {
        if (machinePath == null || machinePath.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                snapshot.byMachinePath().get(machinePath.trim().toLowerCase(Locale.ROOT)));
    }

    /** Resolves a {@link MoldCategory} to its built-in {@link MoldType}. */
    public static MoldType fromCategory(MoldCategory category) {
        return category == MoldCategory.CASTING ? CASTING : ASSEMBLING;
    }

    /** Clears programmatic mold types, restoring built-in defaults only. */
    public static void resetToDefaults() {
        synchronized (LOCK) {
            PROGRAMMATIC.clear();
            snapshot = buildSnapshot(List.of());
        }
    }

    private static Snapshot buildSnapshot(java.util.Collection<MoldType> programmatic) {
        Map<String, MoldType> byId = new LinkedHashMap<>();
        Map<String, MoldType> byMachine = new LinkedHashMap<>();
        for (MoldType type : DEFAULTS) {
            byId.put(type.id(), type);
            byMachine.put(type.machinePath().toLowerCase(Locale.ROOT), type);
        }
        for (MoldType type : programmatic) {
            if (type != null) {
                byId.put(type.id(), type);
                byMachine.put(type.machinePath().toLowerCase(Locale.ROOT), type);
            }
        }
        return new Snapshot(
                Collections.unmodifiableMap(byId),
                Collections.unmodifiableMap(byMachine),
                List.copyOf(byId.values()));
    }
}

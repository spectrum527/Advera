package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.PresenceFilter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Thread-safe layered registry of {@link ManaGeneratorFuel} recipes for the Mana Fluid Generator.
 *
 * <p>Precedence order (highest wins on matching {@code id}):
 *
 * <ol>
 *   <li>Datapack JSON entries ({@code data/*\/avera_data/generator_fuels/*.json})
 *   <li>Programmatic addon registrations ({@link #registerProgrammatic(ManaGeneratorFuel)}) —
 *       persisted across datapack reloads
 *   <li>Built-in defaults (Inorganic Burst, Organic Endurance, Dual Resonance)
 * </ol>
 */
public final class ManaFuelRegistry {

    public static final String DUAL_RESONANCE_ID = AveraConstants.id("dual_resonance");
    public static final String INORGANIC_BURST_ID = AveraConstants.id("inorganic_burst");
    public static final String ORGANIC_ENDURANCE_ID = AveraConstants.id("organic_endurance");

    public static final ManaGeneratorFuel BUILTIN_DUAL_RESONANCE =
            ManaGeneratorFuel.dual(
                    DUAL_RESONANCE_ID,
                    AveraConstants.INORGANIC_MANA_ID,
                    ManaGeneratorEngine.DUAL_INORGANIC_RATE_MB,
                    AveraConstants.ORGANIC_MANA_ID,
                    ManaGeneratorEngine.DUAL_ORGANIC_RATE_MB,
                    ManaGeneratorEngine.DUAL_EU_PER_TICK,
                    "gui.avera.generator.mode.dual_resonance",
                    null);

    public static final ManaGeneratorFuel BUILTIN_INORGANIC_BURST =
            ManaGeneratorFuel.single(
                    INORGANIC_BURST_ID,
                    AveraConstants.INORGANIC_MANA_ID,
                    ManaGeneratorEngine.INORGANIC_RATE_MB,
                    ManaGeneratorEngine.INORGANIC_EU_PER_TICK,
                    "gui.avera.generator.mode.inorganic_burst",
                    null);

    public static final ManaGeneratorFuel BUILTIN_ORGANIC_ENDURANCE =
            ManaGeneratorFuel.single(
                    ORGANIC_ENDURANCE_ID,
                    AveraConstants.ORGANIC_MANA_ID,
                    ManaGeneratorEngine.ORGANIC_RATE_MB,
                    ManaGeneratorEngine.ORGANIC_EU_PER_TICK,
                    "gui.avera.generator.mode.organic_endurance",
                    null);

    private static final List<ManaGeneratorFuel> DEFAULTS =
            List.of(BUILTIN_DUAL_RESONANCE, BUILTIN_INORGANIC_BURST, BUILTIN_ORGANIC_ENDURANCE);

    /** Priority ordering: dual-fluid fuels first, then highest EU/t first. */
    private static final Comparator<ManaGeneratorFuel> PRIORITY_ORDER =
            Comparator.comparing(ManaGeneratorFuel::isDualFluid)
                    .reversed()
                    .thenComparing(
                            Comparator.comparingInt(ManaGeneratorFuel::euPerTick).reversed());

    private static final Object LOCK = new Object();
    private static final Map<String, ManaGeneratorFuel> PROGRAMMATIC = new LinkedHashMap<>();
    private static final Map<String, ManaGeneratorFuel> DATAPACK = new LinkedHashMap<>();
    private static volatile PresenceFilter activeFilter;
    private static volatile Snapshot snapshot = buildSnapshot(List.of(), List.of(), null);

    private record Snapshot(
            Map<String, ManaGeneratorFuel> byId,
            List<ManaGeneratorFuel> ordered,
            Set<String> acceptedFluidIds,
            boolean standardBuiltInOnly) {}

    private ManaFuelRegistry() {}

    /** Returns the built-in default fuel definitions. */
    public static List<ManaGeneratorFuel> defaults() {
        return DEFAULTS;
    }

    /**
     * Registers a programmatic fuel that survives datapack reloads unless overridden by a datapack
     * entry with the same ID.
     */
    public static void registerProgrammatic(ManaGeneratorFuel fuel) {
        Objects.requireNonNull(fuel, "fuel");
        synchronized (LOCK) {
            PROGRAMMATIC.put(fuel.id(), fuel);
            rebuildLocked();
        }
    }

    /** Returns an immutable snapshot of all programmatic registrations. */
    public static List<ManaGeneratorFuel> programmaticEntries() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC.values());
        }
    }

    /**
     * Replaces the datapack layer after a reload (preserving built-in defaults and programmatic
     * entries) and optionally filters programmatic entries with {@code filter}.
     */
    public static void replaceDatapack(
            Collection<ManaGeneratorFuel> datapackFuels, PresenceFilter filter) {
        synchronized (LOCK) {
            DATAPACK.clear();
            if (datapackFuels != null) {
                for (ManaGeneratorFuel fuel : datapackFuels) {
                    if (fuel != null) {
                        DATAPACK.put(fuel.id(), fuel);
                    }
                }
            }
            activeFilter = filter;
            rebuildLocked();
        }
    }

    /** Replaces the datapack layer without changing the presence filter. */
    public static void replaceDatapack(Collection<ManaGeneratorFuel> datapackFuels) {
        replaceDatapack(datapackFuels, activeFilter);
    }

    /** Clears all programmatic and datapack entries, restoring pure built-in defaults. */
    public static void resetToDefaults() {
        synchronized (LOCK) {
            PROGRAMMATIC.clear();
            DATAPACK.clear();
            activeFilter = null;
            rebuildLocked();
        }
    }

    /** Returns all active fuels ordered by combustion priority (dual first, highest EU/t first). */
    public static List<ManaGeneratorFuel> all() {
        return snapshot.ordered();
    }

    /** Looks up an active fuel by its ID. */
    public static Optional<ManaGeneratorFuel> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.byId().get(id));
    }

    /** Looks up an active fuel by its 0-based index in {@link #all()}. */
    public static Optional<ManaGeneratorFuel> byIndex(int index) {
        List<ManaGeneratorFuel> ordered = snapshot.ordered();
        if (index < 0 || index >= ordered.size()) {
            return Optional.empty();
        }
        return Optional.of(ordered.get(index));
    }

    /** Returns the 0-based index of {@code fuelId} in {@link #all()}, or {@code -1} if absent. */
    public static int indexOf(String fuelId) {
        if (fuelId == null || fuelId.isBlank()) {
            return -1;
        }
        List<ManaGeneratorFuel> ordered = snapshot.ordered();
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).id().equals(fuelId)) {
                return i;
            }
        }
        return -1;
    }

    /** Returns all fluid IDs accepted by at least one active fuel recipe. */
    public static Set<String> acceptedFluidIds() {
        return snapshot.acceptedFluidIds();
    }

    /** Returns whether {@code fluidId} is burnable in at least one active fuel recipe. */
    public static boolean isRegisteredFuelFluid(String fluidId) {
        return fluidId != null && snapshot.acceptedFluidIds().contains(fluidId);
    }

    /**
     * Returns whether the active registry consists strictly of the three unmodified built-in Advera
     * mana fuels.
     */
    public static boolean isStandardBuiltInOnly() {
        return snapshot.standardBuiltInOnly();
    }

    /**
     * Finds the highest-priority active fuel satisfied by the supplied fluid inventory map.
     *
     * @param availableFluids fluid ID -> mB currently available
     * @return highest-priority runnable fuel, if any
     */
    public static Optional<ManaGeneratorFuel> findBestMatch(Map<String, Integer> availableFluids) {
        return findBestMatch(availableFluids, snapshot.ordered());
    }

    /** Finds the highest-priority fuel in {@code fuels} satisfied by {@code availableFluids}. */
    public static Optional<ManaGeneratorFuel> findBestMatch(
            Map<String, Integer> availableFluids, List<ManaGeneratorFuel> fuels) {
        if (availableFluids == null || availableFluids.isEmpty() || fuels == null) {
            return Optional.empty();
        }
        ManaGeneratorFuel best = null;
        for (ManaGeneratorFuel fuel : fuels) {
            if (fuel == null) {
                continue;
            }
            int availA = availableFluids.getOrDefault(fuel.fluidA(), 0);
            if (availA < fuel.rateA()) {
                continue;
            }
            if (fuel.isDualFluid()) {
                int availB = availableFluids.getOrDefault(fuel.fluidB(), 0);
                if (availB < fuel.rateB()) {
                    continue;
                }
            }
            if (best == null || PRIORITY_ORDER.compare(fuel, best) < 0) {
                best = fuel;
            }
        }
        return Optional.ofNullable(best);
    }

    private static void rebuildLocked() {
        snapshot = buildSnapshot(PROGRAMMATIC.values(), DATAPACK.values(), activeFilter);
    }

    private static Snapshot buildSnapshot(
            Collection<ManaGeneratorFuel> programmatic,
            Collection<ManaGeneratorFuel> datapack,
            PresenceFilter filter) {
        Map<String, ManaGeneratorFuel> merged = new LinkedHashMap<>();
        for (ManaGeneratorFuel fuel : DEFAULTS) {
            merged.put(fuel.id(), fuel);
        }
        for (ManaGeneratorFuel fuel : programmatic) {
            if (fuel != null && passesFilter(fuel, filter)) {
                merged.put(fuel.id(), fuel);
            }
        }
        for (ManaGeneratorFuel fuel : datapack) {
            if (fuel != null && passesFilter(fuel, filter)) {
                merged.put(fuel.id(), fuel);
            }
        }

        List<ManaGeneratorFuel> ordered = new ArrayList<>(merged.values());
        ordered.sort(PRIORITY_ORDER);

        Set<String> fluids = new LinkedHashSet<>();
        boolean allStandard = merged.size() == DEFAULTS.size();
        for (ManaGeneratorFuel fuel : ordered) {
            fluids.add(fuel.fluidA());
            if (fuel.isDualFluid()) {
                fluids.add(fuel.fluidB());
            }
            if (!fuel.isBuiltInStandardManaFuel()) {
                allStandard = false;
            }
        }

        return new Snapshot(
                Collections.unmodifiableMap(merged),
                Collections.unmodifiableList(ordered),
                Collections.unmodifiableSet(fluids),
                allStandard);
    }

    private static boolean passesFilter(ManaGeneratorFuel fuel, PresenceFilter filter) {
        if (filter == null) {
            return true;
        }
        if (fuel.requiredMod() != null
                && !fuel.requiredMod().isBlank()
                && !filter.isModLoaded(fuel.requiredMod())) {
            return false;
        }
        if (!filter.fluidExists(fuel.fluidA())) {
            return false;
        }
        return !fuel.isDualFluid() || filter.fluidExists(fuel.fluidB());
    }
}

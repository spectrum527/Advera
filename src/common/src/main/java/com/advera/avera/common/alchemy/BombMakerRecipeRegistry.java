package com.advera.avera.common.alchemy;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.PresenceFilter;
import com.advera.avera.common.catalog.WipBlacklist;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Thread-safe layered registry of {@link BombMakerRecipe} entries for the Mana Bomb Maker.
 *
 * <p>Pre-populated with the built-in {@code avera:unstable_mana_bomb} recipe ({@code 10 mB
 * avera:unstable_mana + 2 EU/t * 100t -> 1x avera:unstable_mana_bomb}). Supports programmatic
 * registrations (persisted across reloads) and datapack overrides ({@code
 * data/*\/avera_data/bomb_maker_recipes/*.json}).
 */
public final class BombMakerRecipeRegistry {

    public static final String UNSTABLE_MANA_BOMB_RECIPE_ID = AveraConstants.UNSTABLE_MANA_BOMB_ID;
    public static final String HEALING_SPRING_BOMB_RECIPE_ID =
            AveraConstants.HEALING_SPRING_BOMB_ID;

    public static final BombMakerRecipe BUILTIN_UNSTABLE_MANA_BOMB =
            new BombMakerRecipe(
                    UNSTABLE_MANA_BOMB_RECIPE_ID,
                    AveraConstants.UNSTABLE_MANA_ID,
                    ManaBombMakerEngine.FLUID_COST_MB,
                    ManaBombMakerEngine.BASE_EU_PER_TICK,
                    ManaBombMakerEngine.BASE_DURATION_TICKS,
                    AveraConstants.UNSTABLE_MANA_BOMB_ID,
                    1,
                    null);

    public static final BombMakerRecipe BUILTIN_HEALING_SPRING_BOMB =
            new BombMakerRecipe(
                    HEALING_SPRING_BOMB_RECIPE_ID,
                    AveraConstants.HEALING_HOT_SPRING_ID,
                    AveraConstants.HEALING_BOMB_FLUID_COST_MB,
                    AveraConstants.HEALING_BOMB_EU_PER_TICK,
                    AveraConstants.HEALING_BOMB_DURATION_TICKS,
                    AveraConstants.HEALING_SPRING_BOMB_ID,
                    1,
                    null);

    private static final List<BombMakerRecipe> DEFAULTS =
            List.of(BUILTIN_UNSTABLE_MANA_BOMB, BUILTIN_HEALING_SPRING_BOMB);

    private static final Object LOCK = new Object();
    private static final Map<String, BombMakerRecipe> PROGRAMMATIC = new LinkedHashMap<>();
    private static final Map<String, BombMakerRecipe> DATAPACK = new LinkedHashMap<>();
    private static volatile PresenceFilter activeFilter;
    private static volatile Snapshot snapshot = buildSnapshot(List.of(), List.of(), null);

    private record Snapshot(
            Map<String, BombMakerRecipe> byId,
            List<BombMakerRecipe> ordered,
            Set<String> acceptedFluidIds) {}

    private BombMakerRecipeRegistry() {}

    /** Returns built-in default bomb maker recipes. */
    public static List<BombMakerRecipe> defaults() {
        return DEFAULTS;
    }

    /** Registers a programmatic bomb maker recipe persisted across datapack reloads. */
    public static void registerProgrammatic(BombMakerRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
        synchronized (LOCK) {
            PROGRAMMATIC.put(recipe.id(), recipe);
            rebuildLocked();
        }
    }

    /** Returns an immutable snapshot of programmatic registrations. */
    public static List<BombMakerRecipe> programmaticEntries() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC.values());
        }
    }

    /** Replaces the datapack layer after reload. */
    public static void replaceDatapack(
            Collection<BombMakerRecipe> datapackRecipes, PresenceFilter filter) {
        synchronized (LOCK) {
            DATAPACK.clear();
            if (datapackRecipes != null) {
                for (BombMakerRecipe recipe : datapackRecipes) {
                    if (recipe != null) {
                        DATAPACK.put(recipe.id(), recipe);
                    }
                }
            }
            activeFilter = filter;
            rebuildLocked();
        }
    }

    /** Replaces the datapack layer keeping the active filter. */
    public static void replaceDatapack(Collection<BombMakerRecipe> datapackRecipes) {
        replaceDatapack(datapackRecipes, activeFilter);
    }

    /** Clears programmatic and datapack entries, restoring built-in defaults. */
    public static void resetToDefaults() {
        synchronized (LOCK) {
            PROGRAMMATIC.clear();
            DATAPACK.clear();
            activeFilter = null;
            rebuildLocked();
        }
    }

    /** Returns all active bomb maker recipes in registration order. */
    public static List<BombMakerRecipe> all() {
        return snapshot.ordered();
    }

    /** Looks up a recipe by ID. */
    public static Optional<BombMakerRecipe> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.byId().get(id));
    }

    /** Returns all input fluid IDs accepted by at least one active bomb maker recipe. */
    public static Set<String> acceptedFluidIds() {
        return snapshot.acceptedFluidIds();
    }

    /** Returns whether {@code fluidId} is accepted by at least one active bomb maker recipe. */
    public static boolean isAcceptedFluid(String fluidId) {
        return fluidId != null && snapshot.acceptedFluidIds().contains(fluidId);
    }

    /**
     * Finds the first matching recipe for {@code fluidId} with at least {@code availableMb} mB
     * available.
     */
    public static Optional<BombMakerRecipe> findMatch(String fluidId, int availableMb) {
        if (fluidId == null || fluidId.isBlank() || availableMb <= 0) {
            return Optional.empty();
        }
        for (BombMakerRecipe recipe : snapshot.ordered()) {
            if (recipe.fluidId().equals(fluidId) && availableMb >= recipe.fluidMb()) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    /** Finds the first active recipe accepting {@code fluidId}, regardless of current volume. */
    public static Optional<BombMakerRecipe> findFirstForFluid(String fluidId) {
        if (fluidId == null || fluidId.isBlank()) {
            return Optional.empty();
        }
        for (BombMakerRecipe recipe : snapshot.ordered()) {
            if (recipe.fluidId().equals(fluidId)) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    private static void rebuildLocked() {
        snapshot = buildSnapshot(PROGRAMMATIC.values(), DATAPACK.values(), activeFilter);
    }

    private static Snapshot buildSnapshot(
            Collection<BombMakerRecipe> programmatic,
            Collection<BombMakerRecipe> datapack,
            PresenceFilter filter) {
        Map<String, BombMakerRecipe> merged = new LinkedHashMap<>();
        for (BombMakerRecipe recipe : DEFAULTS) {
            merged.put(recipe.id(), recipe);
        }
        for (BombMakerRecipe recipe : programmatic) {
            if (recipe != null && passesFilter(recipe, filter)) {
                merged.put(recipe.id(), recipe);
            }
        }
        for (BombMakerRecipe recipe : datapack) {
            if (recipe != null && passesFilter(recipe, filter)) {
                merged.put(recipe.id(), recipe);
            }
        }

        List<BombMakerRecipe> ordered = List.copyOf(merged.values());
        Set<String> fluids = new LinkedHashSet<>();
        for (BombMakerRecipe recipe : ordered) {
            fluids.add(recipe.fluidId());
        }
        return new Snapshot(
                Collections.unmodifiableMap(merged), ordered, Collections.unmodifiableSet(fluids));
    }

    private static boolean passesFilter(BombMakerRecipe recipe, PresenceFilter filter) {
        if (filter == null) {
            return true;
        }
        if (recipe.requiredMod() != null
                && !recipe.requiredMod().isBlank()
                && !filter.isModLoaded(recipe.requiredMod())) {
            return false;
        }
        if (WipBlacklist.isWipBlocked(recipe.outputItemId())) {
            return false;
        }
        return filter.fluidExists(recipe.fluidId()) && filter.itemExists(recipe.outputItemId());
    }
}

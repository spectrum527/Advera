package com.advera.avera.common.quench;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.PresenceFilter;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Thread-safe layered registry of {@link QuenchRecipe} entries for the Mana Quencher.
 *
 * <p>Pre-populated with {@code avera:arcane_strike} and {@code avera:decay} (exact built-in costs),
 * preserving programmatic registrations across datapack reloads while allowing datapacks ({@code
 * data/*\/avera_data/quench_recipes/*.json}) to add or override recipes.
 */
public final class QuenchRecipeRegistry {

    public static final QuenchRecipe BUILTIN_ARCANE_STRIKE =
            QuenchRecipe.symmetric(
                    AveraConstants.ARCANE_STRIKE_ID,
                    QuencherEngine.MAX_LEVEL,
                    List.of(2_000, 4_000, 8_000),
                    List.of(204_800, 819_200, 2_457_600),
                    List.of(200, 400, 600),
                    Set.of(),
                    "enchantment.avera.arcane_strike",
                    null);

    public static final QuenchRecipe BUILTIN_DECAY =
            QuenchRecipe.symmetric(
                    AveraConstants.DECAY_ID,
                    QuencherEngine.MAX_LEVEL,
                    List.of(2_000, 4_000, 8_000),
                    List.of(204_800, 819_200, 2_457_600),
                    List.of(200, 400, 600),
                    Set.of(),
                    "enchantment.avera.decay",
                    null);

    private static final List<QuenchRecipe> DEFAULTS =
            List.of(BUILTIN_ARCANE_STRIKE, BUILTIN_DECAY);

    private static final Object LOCK = new Object();
    private static final Map<String, QuenchRecipe> PROGRAMMATIC = new LinkedHashMap<>();
    private static final Map<String, QuenchRecipe> DATAPACK = new LinkedHashMap<>();
    private static volatile PresenceFilter activeFilter;
    private static volatile Snapshot snapshot = buildSnapshot(List.of(), List.of(), null);

    private record Snapshot(Map<String, QuenchRecipe> byId, List<QuenchRecipe> ordered) {}

    private QuenchRecipeRegistry() {}

    /** Returns the two built-in quench recipes ({@code arcane_strike} and {@code decay}). */
    public static List<QuenchRecipe> defaults() {
        return DEFAULTS;
    }

    /** Registers a programmatic quench recipe persisted across datapack reloads. */
    public static void registerProgrammatic(QuenchRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
        synchronized (LOCK) {
            PROGRAMMATIC.put(recipe.enchantmentId(), recipe);
            rebuildLocked();
        }
    }

    /** Returns an immutable list of programmatic registrations. */
    public static List<QuenchRecipe> programmaticEntries() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC.values());
        }
    }

    /** Replaces the datapack layer after a reload. */
    public static void replaceDatapack(
            Collection<QuenchRecipe> datapackRecipes, PresenceFilter filter) {
        synchronized (LOCK) {
            DATAPACK.clear();
            if (datapackRecipes != null) {
                for (QuenchRecipe recipe : datapackRecipes) {
                    if (recipe != null) {
                        DATAPACK.put(recipe.enchantmentId(), recipe);
                    }
                }
            }
            activeFilter = filter;
            rebuildLocked();
        }
    }

    /** Replaces the datapack layer keeping the active filter. */
    public static void replaceDatapack(Collection<QuenchRecipe> datapackRecipes) {
        replaceDatapack(datapackRecipes, activeFilter);
    }

    /** Clears programmatic and datapack entries, restoring pure built-in defaults. */
    public static void resetToDefaults() {
        synchronized (LOCK) {
            PROGRAMMATIC.clear();
            DATAPACK.clear();
            activeFilter = null;
            rebuildLocked();
        }
    }

    /** Returns all active quench recipes in registration order. */
    public static List<QuenchRecipe> all() {
        return snapshot.ordered();
    }

    /** Looks up an active quench recipe by enchantment registry ID. */
    public static Optional<QuenchRecipe> findByEnchantmentId(String enchantmentId) {
        if (enchantmentId == null || enchantmentId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.byId().get(enchantmentId));
    }

    /** Returns the recipe at {@code index}, or the first recipe if out of bounds and non-empty. */
    public static Optional<QuenchRecipe> byIndex(int index) {
        List<QuenchRecipe> ordered = snapshot.ordered();
        if (ordered.isEmpty()) {
            return Optional.empty();
        }
        if (index < 0 || index >= ordered.size()) {
            return Optional.of(ordered.get(0));
        }
        return Optional.of(ordered.get(index));
    }

    /** Returns the 0-based index of {@code enchantmentId} in {@link #all()}, or {@code -1}. */
    public static int indexOf(String enchantmentId) {
        if (enchantmentId == null || enchantmentId.isBlank()) {
            return -1;
        }
        List<QuenchRecipe> ordered = snapshot.ordered();
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).enchantmentId().equals(enchantmentId)) {
                return i;
            }
        }
        return -1;
    }

    /** Returns the next registered quench recipe after {@code currentEnchantmentId} (wrapping). */
    public static Optional<QuenchRecipe> nextAfter(String currentEnchantmentId) {
        List<QuenchRecipe> ordered = snapshot.ordered();
        if (ordered.isEmpty()) {
            return Optional.empty();
        }
        int idx = indexOf(currentEnchantmentId);
        int next = idx < 0 ? 0 : (idx + 1) % ordered.size();
        return Optional.of(ordered.get(next));
    }

    /** Returns the default first recipe (usually {@code avera:arcane_strike}). */
    public static QuenchRecipe defaultRecipe() {
        List<QuenchRecipe> ordered = snapshot.ordered();
        return ordered.isEmpty() ? BUILTIN_ARCANE_STRIKE : ordered.get(0);
    }

    private static void rebuildLocked() {
        snapshot = buildSnapshot(PROGRAMMATIC.values(), DATAPACK.values(), activeFilter);
    }

    private static Snapshot buildSnapshot(
            Collection<QuenchRecipe> programmatic,
            Collection<QuenchRecipe> datapack,
            PresenceFilter filter) {
        Map<String, QuenchRecipe> merged = new LinkedHashMap<>();
        for (QuenchRecipe recipe : DEFAULTS) {
            merged.put(recipe.enchantmentId(), recipe);
        }
        for (QuenchRecipe recipe : programmatic) {
            if (recipe != null && passesFilter(recipe, filter)) {
                merged.put(recipe.enchantmentId(), recipe);
            }
        }
        for (QuenchRecipe recipe : datapack) {
            if (recipe != null && passesFilter(recipe, filter)) {
                merged.put(recipe.enchantmentId(), recipe);
            }
        }
        return new Snapshot(Collections.unmodifiableMap(merged), List.copyOf(merged.values()));
    }

    private static boolean passesFilter(QuenchRecipe recipe, PresenceFilter filter) {
        if (filter == null) {
            return true;
        }
        if (recipe.requiredMod() != null
                && !recipe.requiredMod().isBlank()
                && !filter.isModLoaded(recipe.requiredMod())) {
            return false;
        }
        return filter.enchantmentExists(recipe.enchantmentId());
    }
}

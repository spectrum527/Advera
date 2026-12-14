package com.advera.avera.api;

import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.alchemy.UpgraderOverrideRegistry;
import com.advera.avera.common.catalog.AveraCatalog;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.catalog.WipBlacklist;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.mold.MoldType;
import com.advera.avera.common.mold.MoldTypeRegistry;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Public Java API entry point for Advera ({@code avera}).
 *
 * <p>Provides:
 *
 * <ul>
 *   <li>Automatic {@link ServiceLoader} discovery of {@link AveraExtensionProvider} SPI plugins
 *   <li>Programmatic registration of recipes, fuels, quench enchantments, bomb recipes, mold types,
 *       upgrader overrides, BOSS seals, and gameplay hooks — all persisted across datapack reloads
 *   <li>Read-only access to the active pruned {@link AveraCatalog} and extensible registries
 * </ul>
 *
 * <p>Safe to call from pure Java (zero Minecraft or mod-loader dependencies).
 */
public final class AveraApi {
    /** Semantic version of the public Advera API. Electric costs use FE in version 4. */
    public static final String API_VERSION = "4.0.0";

    private static final Object LOCK = new Object();
    private static final Set<String> REGISTERED_PROVIDER_IDS = new LinkedHashSet<>();
    private static final List<AveraExtensionProvider> PROVIDERS = new ArrayList<>();

    private static final List<CreatureCategoryRule> PROGRAMMATIC_CREATURES = new ArrayList<>();
    private static final List<ConversionInput> PROGRAMMATIC_CONVERSIONS = new ArrayList<>();
    private static final List<MoldRule> PROGRAMMATIC_MOLD_RULES = new ArrayList<>();
    private static final List<FabricatorRecipe> PROGRAMMATIC_FABRICATOR_RECIPES = new ArrayList<>();
    private static final List<MheraInjectionRecipe> PROGRAMMATIC_MHERA_INJECTIONS =
            new ArrayList<>();

    private static final CopyOnWriteArrayList<ExecutionerHook> EXECUTIONER_HOOKS =
            new CopyOnWriteArrayList<>();

    private static volatile AveraCatalog activeCatalog = AveraCatalog.EMPTY;

    private static final AveraCatalogRegistry SHARED_REGISTRY =
            new AveraCatalogRegistry() {
                @Override
                public void addCreatureCategory(CreatureCategoryRule rule) {
                    registerCreatureCategory(rule);
                }

                @Override
                public void addManaConversion(ConversionInput conversion) {
                    registerManaConversion(conversion);
                }

                @Override
                public void addMoldRule(MoldRule rule) {
                    registerMoldRule(rule);
                }

                @Override
                public void addFabricatorRecipe(FabricatorRecipe recipe) {
                    registerFabricatorRecipe(recipe);
                }

                @Override
                public void addMheraInjection(MheraInjectionRecipe recipe) {
                    registerMheraInjection(recipe);
                }

                @Override
                public void addGeneratorFuel(ManaGeneratorFuel fuel) {
                    registerGeneratorFuel(fuel);
                }

                @Override
                public void addQuenchRecipe(QuenchRecipe recipe) {
                    registerQuenchRecipe(recipe);
                }

                @Override
                public void addBombMakerRecipe(BombMakerRecipe recipe) {
                    registerBombMakerRecipe(recipe);
                }

                @Override
                public void addMoldType(MoldType moldType) {
                    registerMoldType(moldType);
                }

                @Override
                public void addUpgraderOverride(UpgraderOverride override) {
                    registerUpgraderOverride(override);
                }

                @Override
                public void addBossSeal(BossSealDefinition definition) {
                    registerBossSeal(definition);
                }

                @Override
                public void addExecutionerHook(ExecutionerHook hook) {
                    registerExecutionerHook(hook);
                }

                @Override
                public void addBossSpawnHook(BossSpawnHook hook) {
                    registerBossSpawnHook(hook);
                }

                @Override
                public void addFluidContactEffect(String fluidId, FluidContactEffect effect) {
                    registerFluidContactEffect(fluidId, effect);
                }

                @Override
                public void addWipBlacklistPolicy(WipBlacklist.Policy policy) {
                    registerWipBlacklistPolicy(policy);
                }
            };

    private AveraApi() {}

    /**
     * Discovers and invokes all {@link AveraExtensionProvider} implementations visible on {@code
     * AveraApi}'s classloader (and context classloader if distinct). Safe to invoke multiple times;
     * each provider ID is invoked at most once.
     *
     * @return number of newly registered providers
     */
    public static int discoverProviders() {
        int added = discoverProviders(AveraApi.class.getClassLoader());
        ClassLoader ctx = Thread.currentThread().getContextClassLoader();
        if (ctx != null && ctx != AveraApi.class.getClassLoader()) {
            added += discoverProviders(ctx);
        }
        return added;
    }

    /**
     * Discovers and invokes all {@link AveraExtensionProvider} implementations visible to {@code
     * classLoader}.
     *
     * @param classLoader classloader to probe via {@link ServiceLoader}
     * @return number of newly registered providers
     */
    public static int discoverProviders(ClassLoader classLoader) {
        Objects.requireNonNull(classLoader, "classLoader");
        int count = 0;
        ServiceLoader<AveraExtensionProvider> loader =
                ServiceLoader.load(AveraExtensionProvider.class, classLoader);
        for (AveraExtensionProvider provider : loader) {
            if (registerProvider(provider)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Registers and immediately invokes an {@link AveraExtensionProvider}. Duplicate provider IDs
     * are ignored.
     *
     * @param provider extension provider
     * @return {@code true} if newly registered, {@code false} if already registered
     */
    public static boolean registerProvider(AveraExtensionProvider provider) {
        Objects.requireNonNull(provider, "provider");
        String id = provider.providerId();
        if (id == null || id.isBlank()) {
            id = provider.getClass().getName();
        }
        synchronized (LOCK) {
            if (!REGISTERED_PROVIDER_IDS.add(id)) {
                return false;
            }
            PROVIDERS.add(provider);
        }
        provider.register(SHARED_REGISTRY);
        return true;
    }

    /** Returns an immutable list of all registered {@link AveraExtensionProvider} instances. */
    public static List<AveraExtensionProvider> providers() {
        synchronized (LOCK) {
            return List.copyOf(PROVIDERS);
        }
    }

    /** Returns the shared {@link AveraCatalogRegistry} facade. */
    public static AveraCatalogRegistry registry() {
        return SHARED_REGISTRY;
    }

    // -------------------------------------------------------------------------
    // Active pruned catalog snapshot
    // -------------------------------------------------------------------------

    /** Returns the currently active pruned runtime {@link AveraCatalog}. */
    public static AveraCatalog activeCatalog() {
        return activeCatalog;
    }

    /** Updates the active pruned runtime catalog (called by platform data loaders on reload). */
    public static void setActiveCatalog(AveraCatalog catalog) {
        activeCatalog = catalog == null ? AveraCatalog.EMPTY : catalog;
    }

    // -------------------------------------------------------------------------
    // Programmatic catalog table registrations (persisted across reloads)
    // -------------------------------------------------------------------------

    public static void registerCreatureCategory(CreatureCategoryRule rule) {
        Objects.requireNonNull(rule, "rule");
        synchronized (LOCK) {
            PROGRAMMATIC_CREATURES.add(rule);
        }
    }

    public static void registerManaConversion(ConversionInput conversion) {
        Objects.requireNonNull(conversion, "conversion");
        synchronized (LOCK) {
            PROGRAMMATIC_CONVERSIONS.add(conversion);
        }
    }

    public static void registerMoldRule(MoldRule rule) {
        Objects.requireNonNull(rule, "rule");
        synchronized (LOCK) {
            PROGRAMMATIC_MOLD_RULES.add(rule);
        }
    }

    public static void registerFabricatorRecipe(FabricatorRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
        synchronized (LOCK) {
            PROGRAMMATIC_FABRICATOR_RECIPES.add(recipe);
        }
    }

    public static void registerMheraInjection(MheraInjectionRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe");
        synchronized (LOCK) {
            PROGRAMMATIC_MHERA_INJECTIONS.add(recipe);
        }
    }

    public static List<CreatureCategoryRule> programmaticCreatureCategories() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC_CREATURES);
        }
    }

    public static List<ConversionInput> programmaticManaConversions() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC_CONVERSIONS);
        }
    }

    public static List<MoldRule> programmaticMoldRules() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC_MOLD_RULES);
        }
    }

    public static List<FabricatorRecipe> programmaticFabricatorRecipes() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC_FABRICATOR_RECIPES);
        }
    }

    public static List<MheraInjectionRecipe> programmaticMheraInjections() {
        synchronized (LOCK) {
            return List.copyOf(PROGRAMMATIC_MHERA_INJECTIONS);
        }
    }

    // -------------------------------------------------------------------------
    // Layered registry registrations (persisted across reloads)
    // -------------------------------------------------------------------------

    public static void registerGeneratorFuel(ManaGeneratorFuel fuel) {
        ManaFuelRegistry.registerProgrammatic(fuel);
    }

    public static void registerQuenchRecipe(QuenchRecipe recipe) {
        QuenchRecipeRegistry.registerProgrammatic(recipe);
    }

    public static void registerBombMakerRecipe(BombMakerRecipe recipe) {
        BombMakerRecipeRegistry.registerProgrammatic(recipe);
    }

    public static void registerMoldType(MoldType moldType) {
        MoldTypeRegistry.registerProgrammatic(moldType);
    }

    public static void registerUpgraderOverride(UpgraderOverride override) {
        UpgraderOverrideRegistry.registerProgrammatic(override);
    }

    public static void registerBossSeal(BossSealDefinition definition) {
        BossSealRegistry.registerSeal(definition);
    }

    // -------------------------------------------------------------------------
    // Gameplay hooks
    // -------------------------------------------------------------------------

    public static void registerExecutionerHook(ExecutionerHook hook) {
        Objects.requireNonNull(hook, "hook");
        EXECUTIONER_HOOKS.addIfAbsent(hook);
    }

    public static List<ExecutionerHook> executionerHooks() {
        return List.copyOf(EXECUTIONER_HOOKS);
    }

    /** Evaluates all {@link ExecutionerHook#canExecute} hooks; returns {@code false} if vetoed. */
    public static boolean allowExecution(ExecutionerHook.ExecutionerContext context) {
        for (ExecutionerHook hook : EXECUTIONER_HOOKS) {
            if (!hook.canExecute(context)) {
                return false;
            }
        }
        return true;
    }

    /** Applies all {@link ExecutionerHook#modifyFluidYield} hooks sequentially. */
    public static List<FluidAmount> applyExecutionerFluidHooks(
            ExecutionerHook.ExecutionerContext context, List<FluidAmount> baseFluids) {
        List<FluidAmount> current = baseFluids == null ? List.of() : List.copyOf(baseFluids);
        for (ExecutionerHook hook : EXECUTIONER_HOOKS) {
            List<FluidAmount> modified = hook.modifyFluidYield(context, current);
            if (modified != null) {
                current = List.copyOf(modified);
            }
        }
        return current;
    }

    /** Notifies all {@link ExecutionerHook#onPostKill} hooks. */
    public static void fireExecutionerPostKill(
            ExecutionerHook.ExecutionerContext context, List<FluidAmount> producedFluids) {
        List<FluidAmount> safeFluids =
                producedFluids == null ? List.of() : List.copyOf(producedFluids);
        for (ExecutionerHook hook : EXECUTIONER_HOOKS) {
            hook.onPostKill(context, safeFluids);
        }
    }

    public static void registerBossSpawnHook(BossSpawnHook hook) {
        BossSealRegistry.registerHook(hook);
    }

    public static void registerFluidContactEffect(String fluidId, FluidContactEffect effect) {
        FluidContactEffectRegistry.register(fluidId, effect);
    }

    public static void registerWipBlacklistPolicy(WipBlacklist.Policy policy) {
        WipBlacklist.registerPolicy(policy);
    }

    /**
     * Resets all programmatic registrations, registries, hooks, policies, and the active catalog to
     * built-in defaults. Intended strictly for isolated unit testing.
     */
    public static void resetForTesting() {
        synchronized (LOCK) {
            REGISTERED_PROVIDER_IDS.clear();
            PROVIDERS.clear();
            PROGRAMMATIC_CREATURES.clear();
            PROGRAMMATIC_CONVERSIONS.clear();
            PROGRAMMATIC_MOLD_RULES.clear();
            PROGRAMMATIC_FABRICATOR_RECIPES.clear();
            PROGRAMMATIC_MHERA_INJECTIONS.clear();
        }
        EXECUTIONER_HOOKS.clear();
        activeCatalog = AveraCatalog.EMPTY;
        ManaFuelRegistry.resetToDefaults();
        QuenchRecipeRegistry.resetToDefaults();
        BombMakerRecipeRegistry.resetToDefaults();
        MoldTypeRegistry.resetToDefaults();
        UpgraderOverrideRegistry.resetToDefaults();
        BossSealRegistry.resetToDefaults();
        FluidContactEffectRegistry.clear();
        WipBlacklist.clearPolicies();
    }
}

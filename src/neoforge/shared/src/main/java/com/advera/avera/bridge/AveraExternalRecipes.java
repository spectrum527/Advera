package com.advera.avera.bridge;

import com.advera.avera.AveraConfig;
import com.advera.avera.api.AveraApi;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.alchemy.UpgraderOverrideRegistry;
import com.advera.avera.common.catalog.AveraCatalog;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.catalog.PresenceFilter;
import com.advera.avera.common.catalog.RecipeCatalogPruner;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.platform.AveraPlatform;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopIngredient;
import com.machinera.mhera.industrial.WorkshopOutput;
import com.machinera.mhera.industrial.WorkshopRecipe;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import com.machinera.mhera.logistics.CellFamily;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runtime registry bridging Advera's named fluid cells and pruned data-driven catalogs into
 * Machinera &gt;= 4.0.0's public {@link CellFamily}, {@link ProcessingMachine}, and {@link
 * WorkshopRecipeRegistry} APIs (zero Mixins).
 */
public final class AveraExternalRecipes {

    private static final Logger LOG = LoggerFactory.getLogger(AveraExternalRecipes.class);

    private static final Map<String, String> CELL_TO_FLUID = new LinkedHashMap<>();
    private static final Map<String, String> FLUID_TO_CELL = new LinkedHashMap<>();

    static {
        for (var fluid : AveraConstants.ALL_FLUIDS) {
            CELL_TO_FLUID.put(fluid.cellId(), fluid.id());
            FLUID_TO_CELL.put(fluid.id(), fluid.cellId());
        }
    }

    private static final AtomicInteger REVISION = new AtomicInteger(1);
    private static volatile AveraCatalog activeCatalog = AveraCatalog.EMPTY;
    private static volatile boolean defaultsLoaded;

    private AveraExternalRecipes() {}

    // ---- Named Cell Bridge (all 4 Advera cells belong to CellFamily.UNIVERSAL) ----

    public static boolean isNamedCell(String itemId) {
        return itemId != null && CELL_TO_FLUID.containsKey(itemId);
    }

    public static String fluidForNamedCell(String cellId) {
        return cellId == null ? null : CELL_TO_FLUID.get(cellId);
    }

    public static String namedCellForFluid(String fluidId) {
        return fluidId == null ? null : FLUID_TO_CELL.get(fluidId);
    }

    public static Set<String> namedCellItemIds() {
        return Collections.unmodifiableSet(CELL_TO_FLUID.keySet());
    }

    // ---- Active Pruned Catalog ----

    public static int revision() {
        ensureDefaultsLoaded();
        return REVISION.get();
    }

    public static AveraCatalog catalog() {
        ensureDefaultsLoaded();
        return activeCatalog;
    }

    public static void applyCatalog(AveraCatalog catalog) {
        activeCatalog = catalog != null ? catalog : AveraCatalog.EMPTY;
        AveraApi.setActiveCatalog(activeCatalog);
        syncMheraDynamicRecipes(activeCatalog);
        defaultsLoaded = true;
        REVISION.incrementAndGet();
    }

    public static PresenceFilter livePresenceFilter() {
        return livePresenceFilter(id -> true, AveraPlatform::itemTagHasEntries);
    }

    static PresenceFilter livePresenceFilter(
            Predicate<String> enchantments, Predicate<String> itemTags) {
        return new PresenceFilter() {
            @Override
            public void invalidInjection(MheraInjectionRecipe recipe) {
                reportInvalidInjection(recipe);
            }

            @Override
            public boolean enchantmentExists(String id) {
                return enchantments.test(id);
            }

            @Override
            public boolean isModLoaded(String modId) {
                return AveraPlatform.isModLoaded(modId);
            }

            @Override
            public boolean itemExists(String itemId) {
                return AveraPlatform.itemExists(itemId);
            }

            @Override
            public boolean entityExists(String entityId) {
                return AveraPlatform.entityExists(entityId);
            }

            @Override
            public boolean tagHasEntries(String tagId) {
                return itemTags.test(tagId);
            }

            @Override
            public boolean fluidExists(String fluidId) {
                return AveraPlatform.fluidExists(fluidId);
            }
        };
    }

    /**
     * Loads bundled {@code data/*\/avera_data/**} defaults across all loaded mods before world
     * load.
     */
    public static synchronized void ensureDefaultsLoaded() {
        if (defaultsLoaded) {
            return;
        }
        defaultsLoaded = true;
        try {
            loadBundledDefaults();
        } catch (Exception ex) {
            LOG.warn("Failed to preload bundled Advera data defaults: {}", ex.getMessage());
        }
    }

    private static void loadBundledDefaults() {
        var rawCreatures =
                new ArrayList<CreatureCategoryRule>(AveraApi.programmaticCreatureCategories());
        var rawConversions = new ArrayList<ConversionInput>(AveraApi.programmaticManaConversions());
        var rawMolds = new ArrayList<MoldRule>(AveraApi.programmaticMoldRules());
        var rawFabricators =
                new ArrayList<FabricatorRecipe>(AveraApi.programmaticFabricatorRecipes());
        var rawInjections =
                new ArrayList<MheraInjectionRecipe>(AveraApi.programmaticMheraInjections());
        var rawFuels = new ArrayList<ManaGeneratorFuel>();
        var rawQuench = new ArrayList<QuenchRecipe>();
        var rawBombs = new ArrayList<BombMakerRecipe>();
        var rawOverrides = new ArrayList<UpgraderOverride>();

        scanAllLoadedMods(
                "creature_categories",
                (id, json) -> {
                    var rule = AveraDataLoader.parseCreatureCategory(id, json);
                    if (rule != null) rawCreatures.add(rule);
                });
        scanAllLoadedMods(
                "mana_conversions",
                (id, json) -> {
                    var conv = AveraDataLoader.parseManaConversion(id, json);
                    if (conv != null) rawConversions.add(conv);
                });
        scanAllLoadedMods(
                "mold_rules",
                (id, json) -> {
                    var rule = AveraDataLoader.parseMoldRule(id, json);
                    if (rule != null) rawMolds.add(rule);
                });
        scanAllLoadedMods(
                "fabricator_recipes",
                (id, json) -> {
                    var recipe = AveraDataLoader.parseFabricatorRecipe(id, json);
                    if (recipe != null) rawFabricators.add(recipe);
                });
        scanAllLoadedMods(
                "mhera_injections",
                (id, json) -> {
                    var inj = AveraDataLoader.parseMheraInjection(id, json);
                    if (inj != null) rawInjections.add(inj);
                });
        scanAllLoadedMods(
                "generator_fuels",
                (id, json) -> {
                    var fuel = AveraDataLoader.parseGeneratorFuel(id, json);
                    if (fuel != null) rawFuels.add(fuel);
                });
        scanAllLoadedMods(
                "quench_recipes",
                (id, json) -> {
                    var recipe = AveraDataLoader.parseQuenchRecipe(id, json);
                    if (recipe != null) rawQuench.add(recipe);
                });
        scanAllLoadedMods(
                "bomb_maker_recipes",
                (id, json) -> {
                    var recipe = AveraDataLoader.parseBombMakerRecipe(id, json);
                    if (recipe != null) rawBombs.add(recipe);
                });
        scanAllLoadedMods(
                "upgrader_overrides",
                (id, json) -> {
                    var override = AveraDataLoader.parseUpgraderOverride(id, json);
                    if (override != null) rawOverrides.add(override);
                });

        // Always guarantee aether:ambrosium_shard -> 2x divine_crystal_dust (pruned if aether is
        // absent) and vanilla shulker_shell -> 2x mhera:obsidian_dust macerator injections even if
        // bundled resource enumeration is unavailable in an exotic classloader.
        boolean hasAmbrosiumMaceration =
                rawInjections.stream()
                        .anyMatch(
                                r ->
                                        "macerator".equals(r.machine())
                                                && AveraConstants.AETHER_AMBROSIUM_SHARD_ID.equals(
                                                        r.inputItemId()));
        if (!hasAmbrosiumMaceration) {
            rawInjections.add(
                    new MheraInjectionRecipe(
                            "avera:mac_aether_ambrosium_shard",
                            "macerator",
                            AveraConstants.AETHER_AMBROSIUM_SHARD_ID,
                            1,
                            List.of(
                                    new MheraInjectionRecipe.OutputStack(
                                            AveraConstants.DIVINE_CRYSTAL_DUST_ID, 2)),
                            0,
                            "aether"));
        }
        boolean hasShulkerMaceration =
                rawInjections.stream()
                        .anyMatch(
                                r ->
                                        "macerator".equals(r.machine())
                                                && "minecraft:shulker_shell"
                                                        .equals(r.inputItemId()));
        if (!hasShulkerMaceration) {
            rawInjections.add(
                    new MheraInjectionRecipe(
                            "avera:mac_shulker_shell",
                            "macerator",
                            "minecraft:shulker_shell",
                            1,
                            List.of(new MheraInjectionRecipe.OutputStack("mhera:obsidian_dust", 2)),
                            0,
                            null));
        }

        PresenceFilter filter = livePresenceFilter();
        var result =
                RecipeCatalogPruner.pruneAll(
                        rawCreatures,
                        rawConversions,
                        rawMolds,
                        rawFabricators,
                        rawInjections,
                        filter,
                        AveraConfig.enableDragonEggReplication(),
                        AveraConfig.enableAetherKeyRecasting());

        ManaFuelRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneGeneratorFuels(rawFuels, filter), filter);
        QuenchRecipeRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneQuenchRecipes(rawQuench, filter), filter);
        BombMakerRecipeRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneBombMakerRecipes(rawBombs, filter), filter);
        UpgraderOverrideRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneUpgraderOverrides(rawOverrides, filter), filter);

        activeCatalog = result.catalog();
        AveraApi.setActiveCatalog(activeCatalog);
        syncMheraDynamicRecipes(activeCatalog);
        REVISION.incrementAndGet();
        LOG.debug(
                "Preloaded Advera default catalog: kept {}/{} entries ({} skipped)",
                result.totalKept(),
                result.totalEvaluated(),
                result.totalSkipped());
    }

    private static void reportInvalidInjection(MheraInjectionRecipe recipe) {
        LOG.warn(
                "Skipping {} for {}. This processor accepts one output, found {}",
                recipe.id(),
                recipe.machine(),
                recipe.outputs().size());
    }

    private static void syncMheraDynamicRecipes(AveraCatalog catalog) {
        ProcessingMachine.clearDynamicRecipes(AveraConstants.MOD_ID);
        WorkshopRecipeRegistry.clearDynamicRecipes(AveraConstants.MOD_ID);
        if (catalog == null || catalog.mheraInjections().isEmpty()) {
            return;
        }
        Map<String, List<ProcessingMachine.Recipe>> processingByMachine = new LinkedHashMap<>();
        Map<String, List<WorkshopRecipe>> workshopByMachine = new LinkedHashMap<>();
        for (MheraInjectionRecipe entry : catalog.mheraInjections()) {
            if (entry.outputs().isEmpty()) {
                continue;
            }
            String machine = entry.machine();
            if (!entry.validOutputCount()) {
                reportInvalidInjection(entry);
                continue;
            }
            if (entry.singleOutputMachine()) {
                var out = entry.outputs().get(0);
                processingByMachine
                        .computeIfAbsent(machine, k -> new ArrayList<>())
                        .add(
                                new ProcessingMachine.Recipe(
                                        entry.inputItemId(),
                                        entry.inputCount(),
                                        out.itemId(),
                                        out.count()));
            } else {
                var outputs =
                        entry.outputs().stream()
                                .map(o -> new WorkshopOutput(o.itemId(), o.count()))
                                .toList();
                Map<String, Integer> reqs =
                        entry.requiredHeat() > 0 ? Map.of("heat", entry.requiredHeat()) : Map.of();
                workshopByMachine
                        .computeIfAbsent(machine, k -> new ArrayList<>())
                        .add(
                                new WorkshopRecipe(
                                        entry.id(),
                                        List.of(
                                                new WorkshopIngredient(
                                                        entry.inputItemId(), entry.inputCount())),
                                        outputs,
                                        reqs));
            }
        }
        for (var e : processingByMachine.entrySet()) {
            ProcessingMachine.replaceDynamicRecipes(
                    AveraConstants.MOD_ID, e.getKey(), e.getValue());
        }
        for (var e : workshopByMachine.entrySet()) {
            WorkshopRecipeRegistry.replaceDynamicRecipes(
                    AveraConstants.MOD_ID, e.getKey(), e.getValue());
        }
    }

    @FunctionalInterface
    private interface JsonEntryConsumer {
        void accept(String id, String json);
    }

    private static void scanAllLoadedMods(String category, JsonEntryConsumer consumer) {
        Set<String> seen = new LinkedHashSet<>();
        ClassLoader cl = AveraExternalRecipes.class.getClassLoader();
        if (cl != null) {
            loadCategoryFromManifest(
                    cl,
                    category,
                    (id, json) -> {
                        if (seen.add(id)) {
                            consumer.accept(id, json);
                        }
                    });
        }
        AveraPlatform.scanAllModAveraData(
                category,
                (id, json) -> {
                    if (seen.add(id)) {
                        consumer.accept(id, json);
                    }
                });
    }

    private static boolean loadCategoryFromManifest(
            ClassLoader cl, String category, JsonEntryConsumer consumer) {
        try (InputStream manifestStream =
                cl.getResourceAsStream("data/avera/avera_data_manifest.json")) {
            if (manifestStream == null) {
                return false;
            }
            String manifestText = new String(manifestStream.readAllBytes(), StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(manifestText);
            if (!parsed.isJsonObject()) {
                return false;
            }
            JsonObject root = parsed.getAsJsonObject();
            if (!root.has(category) || !root.get(category).isJsonArray()) {
                return false;
            }
            int loaded = 0;
            for (JsonElement el : root.getAsJsonArray(category)) {
                String stem = el.getAsString();
                if (stem == null || stem.isBlank()) {
                    continue;
                }
                String path = "data/avera/avera_data/" + category + "/" + stem + ".json";
                try (InputStream entryStream = cl.getResourceAsStream(path)) {
                    if (entryStream == null) {
                        continue;
                    }
                    String json = new String(entryStream.readAllBytes(), StandardCharsets.UTF_8);
                    consumer.accept("avera:" + stem, json);
                    loaded++;
                }
            }
            return loaded > 0;
        } catch (Exception ex) {
            LOG.debug("Manifest load failed for {}: {}", category, ex.getMessage());
            return false;
        }
    }

    // ---- Dynamic Injection Query Helpers ----

    public static MheraInjectionRecipe findProcessing(
            String machine, String inputId, Predicate<String> matchesTag) {
        var list = catalog().mheraInjectionsFor(machine);
        for (var recipe : list) {
            if (recipe.outputs().isEmpty()) {
                continue;
            }
            if (!recipe.isTagInput()) {
                if (recipe.inputItemId().equals(inputId)) {
                    return recipe;
                }
            } else if (matchesTag != null) {
                String tagName = recipe.inputItemId().substring(1);
                if (matchesTag.test(tagName)) {
                    return recipe;
                }
            }
        }
        return null;
    }

    public static List<MheraInjectionRecipe> processingRecipesFor(String machine) {
        return catalog().mheraInjectionsFor(machine);
    }

    public static List<MheraInjectionRecipe> centrifugeRecipes() {
        return catalog().mheraInjectionsFor("centrifuge");
    }

    public static CreatureCategory resolveDefaultCategory(String entityId) {
        return catalog()
                .findCreatureRule(entityId)
                .map(CreatureCategoryRule::category)
                .orElse(null);
    }
}

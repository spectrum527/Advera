package com.advera.avera.bridge;

import com.advera.avera.AveraConfig;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.AveraCatalog;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.catalog.PresenceFilter;
import com.advera.avera.common.catalog.RecipeCatalogPruner;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.platform.AveraPlatform;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.jar.JarEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runtime registry bridging Advera's named fluid cells and pruned data-driven catalogs into
 * Machinera's CellFamily, TransportPlatform, ProcessingRecipes, and WorkshopRecipes.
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
        defaultsLoaded = true;
        REVISION.incrementAndGet();
    }

    public static PresenceFilter livePresenceFilter() {
        return new PresenceFilter() {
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
                return AveraPlatform.itemTagHasEntries(tagId);
            }
        };
    }

    /** Loads bundled {@code data/avera/avera_data/**} defaults once before world load. */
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
        var rawCreatures = new ArrayList<CreatureCategoryRule>();
        var rawConversions = new ArrayList<ConversionInput>();
        var rawMolds = new ArrayList<MoldRule>();
        var rawFabricators = new ArrayList<FabricatorRecipe>();
        var rawInjections = new ArrayList<MheraInjectionRecipe>();

        scanBundledDirectory(
                "data/avera/avera_data/creature_categories",
                (id, json) -> {
                    var rule = AveraDataLoader.parseCreatureCategory(id, json);
                    if (rule != null) rawCreatures.add(rule);
                });
        scanBundledDirectory(
                "data/avera/avera_data/mana_conversions",
                (id, json) -> {
                    var conv = AveraDataLoader.parseManaConversion(id, json);
                    if (conv != null) rawConversions.add(conv);
                });
        scanBundledDirectory(
                "data/avera/avera_data/mold_rules",
                (id, json) -> {
                    var rule = AveraDataLoader.parseMoldRule(id, json);
                    if (rule != null) rawMolds.add(rule);
                });
        scanBundledDirectory(
                "data/avera/avera_data/fabricator_recipes",
                (id, json) -> {
                    var recipe = AveraDataLoader.parseFabricatorRecipe(id, json);
                    if (recipe != null) rawFabricators.add(recipe);
                });
        scanBundledDirectory(
                "data/avera/avera_data/mhera_injections",
                (id, json) -> {
                    var inj = AveraDataLoader.parseMheraInjection(id, json);
                    if (inj != null) rawInjections.add(inj);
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

        var result =
                RecipeCatalogPruner.pruneAll(
                        rawCreatures,
                        rawConversions,
                        rawMolds,
                        rawFabricators,
                        rawInjections,
                        livePresenceFilter(),
                        AveraConfig.enableDragonEggReplication(),
                        AveraConfig.enableAetherKeyRecasting());
        activeCatalog = result.catalog();
        REVISION.incrementAndGet();
        LOG.debug(
                "Preloaded Advera default catalog: kept {}/{} entries ({} skipped)",
                result.totalKept(),
                result.totalEvaluated(),
                result.totalSkipped());
    }

    @FunctionalInterface
    private interface JsonEntryConsumer {
        void accept(String id, String json);
    }

    private static void scanBundledDirectory(String resourceDir, JsonEntryConsumer consumer) {
        ClassLoader cl = AveraExternalRecipes.class.getClassLoader();
        if (cl == null) {
            return;
        }
        String dataPrefix = "data/avera/avera_data/";
        if (resourceDir.startsWith(dataPrefix)) {
            String category = resourceDir.substring(dataPrefix.length());
            if (loadCategoryFromManifest(cl, category, consumer)) {
                return;
            }
        }
        try {
            var urls = cl.getResources(resourceDir);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                String protocol = url.getProtocol();
                if ("file".equals(protocol)) {
                    Path dir = Path.of(url.toURI());
                    if (Files.isDirectory(dir)) {
                        try (var stream = Files.list(dir)) {
                            for (Path p : stream.toList()) {
                                String name = p.getFileName().toString();
                                if (name.endsWith(".json")) {
                                    String stem = name.substring(0, name.length() - 5);
                                    consumer.accept(
                                            "avera:" + stem,
                                            Files.readString(p, StandardCharsets.UTF_8));
                                }
                            }
                        }
                    }
                } else if ("jar".equals(protocol)) {
                    JarURLConnection conn = (JarURLConnection) url.openConnection();
                    String prefix = resourceDir.endsWith("/") ? resourceDir : resourceDir + "/";
                    try (var jar = conn.getJarFile()) {
                        var entries = jar.entries();
                        while (entries.hasMoreElements()) {
                            JarEntry entry = entries.nextElement();
                            String name = entry.getName();
                            if (!entry.isDirectory()
                                    && name.startsWith(prefix)
                                    && name.endsWith(".json")) {
                                String rel = name.substring(prefix.length());
                                String stem = rel.substring(0, rel.length() - 5);
                                try (var in = jar.getInputStream(entry);
                                        var reader =
                                                new InputStreamReader(in, StandardCharsets.UTF_8)) {
                                    StringBuilder sb = new StringBuilder();
                                    char[] buf = new char[1024];
                                    int read;
                                    while ((read = reader.read(buf)) >= 0) {
                                        sb.append(buf, 0, read);
                                    }
                                    consumer.accept("avera:" + stem, sb.toString());
                                }
                            }
                        }
                    }
                } else if ("union".equals(protocol)) {
                    // ModLauncher/NeoForge SecureJar union filesystem URL
                    try {
                        Path dir = Path.of(URI.create(url.toString()));
                        if (Files.isDirectory(dir)) {
                            try (var stream = Files.list(dir)) {
                                for (Path p : stream.toList()) {
                                    String name = p.getFileName().toString();
                                    if (name.endsWith(".json")) {
                                        String stem = name.substring(0, name.length() - 5);
                                        consumer.accept(
                                                "avera:" + stem,
                                                Files.readString(p, StandardCharsets.UTF_8));
                                    }
                                }
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        } catch (Exception ex) {
            LOG.debug("Skipping bundled scan of {}: {}", resourceDir, ex.getMessage());
        }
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

    // ---- Helpers for ProcessingRecipesMixin & WorkshopRecipesMixin ----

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

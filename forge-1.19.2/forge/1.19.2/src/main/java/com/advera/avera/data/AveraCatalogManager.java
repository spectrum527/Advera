package com.advera.avera.data;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.AveraCatalog;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.catalog.PresenceFilter;
import com.advera.avera.common.catalog.RecipeCatalogPruner;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ManaAmount;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.config.AveraConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads, parses, and prunes all five {@code data/avera/avera_data/*} tables via Forge's datapack
 * reload pipeline and also bootstraps bundled defaults at startup so JEI/EMI/Wikiera/Mixins have a
 * pruned catalog before entering a world.
 */
public final class AveraCatalogManager {

    private static final Logger LOG = LoggerFactory.getLogger(AveraCatalogManager.class);
    private static final Gson GSON = new GsonBuilder().create();
    private static final String DATA_ROOT = "avera_data";

    private static final AtomicLong REVISION = new AtomicLong(1L);
    private static volatile AveraCatalog activeCatalog = AveraCatalog.EMPTY;
    private static volatile RawTables lastRawTables = RawTables.EMPTY;

    private AveraCatalogManager() {}

    public static AveraCatalog catalog() {
        return activeCatalog;
    }

    public static long revision() {
        return REVISION.get();
    }

    /** Creates the reload listener registered on {@code AddReloadListenerEvent}. */
    public static SimpleJsonResourceReloadListener createReloadListener() {
        return new ReloadListener();
    }

    /**
     * Loads bundled {@code data/avera/avera_data/**} JSONs directly from the mod container at
     * startup and prunes them against the active Forge registries.
     */
    public static void loadBundledDefaults() {
        try {
            var modFileInfo = ModList.get().getModFileById(AveraConstants.MOD_ID);
            if (modFileInfo == null) {
                return;
            }
            Path root =
                    modFileInfo.getFile().findResource("data", AveraConstants.MOD_ID, DATA_ROOT);
            if (!Files.isDirectory(root)) {
                LOG.debug("Bundled avera_data directory not found at {}", root);
                return;
            }
            Map<ResourceLocation, JsonElement> entries = new LinkedHashMap<>();
            try (Stream<Path> walk = Files.walk(root)) {
                walk.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .forEach(
                                file -> {
                                    String rel =
                                            root.relativize(file).toString().replace('\\', '/');
                                    String pathNoExt = rel.substring(0, rel.length() - 5);
                                    try {
                                        String content =
                                                Files.readString(file, StandardCharsets.UTF_8);
                                        JsonElement parsed = JsonParser.parseString(content);
                                        entries.put(
                                                new ResourceLocation(
                                                        AveraConstants.MOD_ID, pathNoExt),
                                                parsed);
                                    } catch (Exception ex) {
                                        LOG.debug(
                                                "Skipped malformed bundled avera_data file {}: {}",
                                                rel,
                                                ex.getMessage());
                                    }
                                });
            }
            applyJsonMap(entries, false);
        } catch (IOException ex) {
            LOG.warn("Failed to scan bundled avera_data defaults: {}", ex.getMessage());
        }
    }

    /** Re-prunes the most recently loaded raw tables (e.g. after config reload). */
    public static void repruneCurrent(boolean checkTags) {
        RawTables raw = lastRawTables;
        if (raw == RawTables.EMPTY) {
            return;
        }
        applyRaw(raw, checkTags);
    }

    /**
     * Resolves a conversion input for a concrete stack (exact item match first, then tag match).
     */
    public static Optional<ConversionInput> findConversion(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        AveraCatalog cat = activeCatalog;
        String id = AveraBridgePlatform.itemId(stack);
        Optional<ConversionInput> direct = cat.findConversionByItem(id);
        if (direct.isPresent()) {
            return direct;
        }
        for (ConversionInput tagged : cat.tagManaConversions()) {
            if (AveraBridgePlatform.hasItemTag(stack, tagged.itemId())) {
                return Optional.of(tagged);
            }
        }
        return Optional.empty();
    }

    private static void applyJsonMap(
            Map<ResourceLocation, JsonElement> entries, boolean checkTags) {
        List<CreatureCategoryRule> creatures = new ArrayList<>();
        List<ConversionInput> conversions = new ArrayList<>();
        List<MoldRule> molds = new ArrayList<>();
        List<FabricatorRecipe> fabricators = new ArrayList<>();
        List<MheraInjectionRecipe> injections = new ArrayList<>();

        for (Map.Entry<ResourceLocation, JsonElement> entry : entries.entrySet()) {
            ResourceLocation key = entry.getKey();
            JsonElement element = entry.getValue();
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();
            String path = key.getPath();
            try {
                if (path.startsWith("creature_categories/")) {
                    parseCreatureRule(obj).ifPresent(creatures::add);
                } else if (path.startsWith("mana_conversions/")) {
                    parseConversion(obj).ifPresent(conversions::add);
                } else if (path.startsWith("mold_rules/")) {
                    parseMoldRule(obj).ifPresent(molds::add);
                } else if (path.startsWith("fabricator_recipes/")) {
                    parseFabricator(key.toString(), obj).ifPresent(fabricators::add);
                } else if (path.startsWith("mhera_injections/")) {
                    parseInjection(key.toString(), obj).ifPresent(injections::add);
                }
            } catch (Exception ex) {
                LOG.debug("Skipped avera_data entry {}: {}", key, ex.getMessage());
            }
        }

        RawTables raw = new RawTables(creatures, conversions, molds, fabricators, injections);
        lastRawTables = raw;
        applyRaw(raw, checkTags);
    }

    private static void applyRaw(RawTables raw, boolean checkTags) {
        PresenceFilter filter = createPresenceFilter(checkTags);
        RecipeCatalogPruner.PruneResult result =
                RecipeCatalogPruner.pruneAll(
                        raw.creatures,
                        raw.conversions,
                        raw.molds,
                        raw.fabricators,
                        raw.injections,
                        filter,
                        AveraConfig.enableDragonEggReplication(),
                        AveraConfig.enableAetherKeyRecasting());
        activeCatalog = result.catalog();
        REVISION.incrementAndGet();
        LOG.debug(
                "Pruned avera_data catalog (rev {}): kept {}/{} entries (skipped {})",
                REVISION.get(),
                result.totalKept(),
                result.totalEvaluated(),
                result.totalSkipped());
    }

    private static PresenceFilter createPresenceFilter(boolean checkTags) {
        return new PresenceFilter() {
            @Override
            public boolean isModLoaded(String modId) {
                return ModList.get().isLoaded(modId);
            }

            @Override
            public boolean itemExists(String itemId) {
                ResourceLocation key = ResourceLocation.tryParse(itemId);
                return key != null && ForgeRegistries.ITEMS.containsKey(key);
            }

            @Override
            public boolean entityExists(String entityId) {
                ResourceLocation key = ResourceLocation.tryParse(entityId);
                return key != null && ForgeRegistries.ENTITY_TYPES.containsKey(key);
            }

            @Override
            public boolean tagHasEntries(String tagId) {
                if (!checkTags) {
                    return true;
                }
                List<ItemStack> stacks = AveraBridgePlatform.allItemsInTag(tagId, 1);
                return !stacks.isEmpty();
            }
        };
    }

    private static Optional<CreatureCategoryRule> parseCreatureRule(JsonObject obj) {
        String entity = getString(obj, "entity", "");
        String catRaw = getString(obj, "category", "");
        if (entity.isBlank() || catRaw.isBlank()) {
            return Optional.empty();
        }
        CreatureCategory category =
                CreatureCategory.valueOf(catRaw.trim().toUpperCase(Locale.ROOT));
        double inorgW = getDouble(obj, "inorganic_weight", 0.5);
        double orgW = getDouble(obj, "organic_weight", 0.5);
        String requiredMod = getNullableString(obj, "required_mod");
        return Optional.of(new CreatureCategoryRule(entity, category, inorgW, orgW, requiredMod));
    }

    private static Optional<ConversionInput> parseConversion(JsonObject obj) {
        String input = getString(obj, "input", "");
        if (input.isBlank()) {
            return Optional.empty();
        }
        int count = getInt(obj, "count", 1);
        int tier = getInt(obj, "tier", 1);
        int inorg = getInt(obj, "inorganic_mb", 0);
        int org = getInt(obj, "organic_mb", 0);
        int baseTicks = getInt(obj, "base_ticks", 200);
        double mult = getDouble(obj, "thermal_bonus_multiplier", 0.0);
        String remainder = getNullableString(obj, "remainder");
        String requiredMod = getNullableString(obj, "required_mod");
        return Optional.of(
                new ConversionInput(
                        input,
                        count,
                        new ManaAmount(inorg, org),
                        tier,
                        baseTicks,
                        mult,
                        remainder,
                        requiredMod));
    }

    private static Optional<MoldRule> parseMoldRule(JsonObject obj) {
        String target = getString(obj, "target", "");
        String catRaw = getString(obj, "category", "");
        if (target.isBlank() || catRaw.isBlank()) {
            return Optional.empty();
        }
        MoldCategory category = MoldCategory.fromName(catRaw);
        MoldDurabilityKind kind =
                MoldDurabilityKind.fromName(getString(obj, "durability_kind", "infinite"));
        int maxUses = getInt(obj, "max_uses", 0);
        int clay = getInt(obj, "clay_balls", 0);
        String requiredMod = getNullableString(obj, "required_mod");
        return Optional.of(new MoldRule(target, category, kind, maxUses, clay, requiredMod));
    }

    private static Optional<FabricatorRecipe> parseFabricator(String id, JsonObject obj) {
        String machine = getString(obj, "machine", "");
        if (machine.isBlank() || !obj.has("output") || !obj.get("output").isJsonObject()) {
            return Optional.empty();
        }
        boolean requiresMold = getBoolean(obj, "requires_mold", false);
        String moldTarget = getNullableString(obj, "mold_target");
        List<FabricatorIngredient> inputs = new ArrayList<>();
        if (obj.has("inputs") && obj.get("inputs").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("inputs");
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) {
                    continue;
                }
                JsonObject inObj = el.getAsJsonObject();
                String item = getString(inObj, "item", "");
                if (item.isBlank()) {
                    String tag = getString(inObj, "tag", "");
                    if (!tag.isBlank()) {
                        item = tag.startsWith("#") ? tag : "#" + tag;
                    }
                }
                if (item.isBlank()) {
                    continue;
                }
                int count = getInt(inObj, "count", 1);
                String remainder = getNullableString(inObj, "remainder");
                inputs.add(new FabricatorIngredient(item, count, remainder));
            }
        }
        int inorg = getInt(obj, "inorganic_mb", 0);
        int org = getInt(obj, "organic_mb", 0);
        int euPerTick = getInt(obj, "energy_per_tick", 64);
        int duration = getInt(obj, "duration_ticks", 200);
        JsonObject outObj = obj.getAsJsonObject("output");
        String outItem = getString(outObj, "item", "");
        int outCount = getInt(outObj, "count", 1);
        if (outItem.isBlank()) {
            return Optional.empty();
        }
        String requiredMod = getNullableString(obj, "required_mod");
        return Optional.of(
                new FabricatorRecipe(
                        id,
                        machine,
                        requiresMold,
                        moldTarget,
                        inputs,
                        inorg,
                        org,
                        euPerTick,
                        duration,
                        outItem,
                        outCount,
                        requiredMod));
    }

    private static Optional<MheraInjectionRecipe> parseInjection(String id, JsonObject obj) {
        String machine = getString(obj, "machine", "");
        if (machine.isBlank()
                || !obj.has("input")
                || !obj.get("input").isJsonObject()
                || !obj.has("outputs")
                || !obj.get("outputs").isJsonArray()) {
            return Optional.empty();
        }
        JsonObject inObj = obj.getAsJsonObject("input");
        String inItem = getString(inObj, "item", "");
        if (inItem.isBlank()) {
            String tag = getString(inObj, "tag", "");
            if (!tag.isBlank()) {
                inItem = tag.startsWith("#") ? tag : "#" + tag;
            }
        }
        int inCount = getInt(inObj, "count", 1);
        List<MheraInjectionRecipe.OutputStack> outputs = new ArrayList<>();
        for (JsonElement el : obj.getAsJsonArray("outputs")) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject outObj = el.getAsJsonObject();
            String item = getString(outObj, "item", "");
            int count = getInt(outObj, "count", 1);
            if (!item.isBlank() && count > 0) {
                outputs.add(new MheraInjectionRecipe.OutputStack(item, count));
            }
        }
        if (inItem.isBlank() || outputs.isEmpty()) {
            return Optional.empty();
        }
        int heat = 0;
        if (obj.has("requirements") && obj.get("requirements").isJsonObject()) {
            heat = getInt(obj.getAsJsonObject("requirements"), "heat", 0);
        }
        String requiredMod = getNullableString(obj, "required_mod");
        return Optional.of(
                new MheraInjectionRecipe(id, machine, inItem, inCount, outputs, heat, requiredMod));
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsString();
    }

    private static String getNullableString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        String value = obj.get(key).getAsString();
        return value.isBlank() ? null : value;
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsInt();
    }

    private static double getDouble(JsonObject obj, String key, double fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsDouble();
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsBoolean();
    }

    private record RawTables(
            List<CreatureCategoryRule> creatures,
            List<ConversionInput> conversions,
            List<MoldRule> molds,
            List<FabricatorRecipe> fabricators,
            List<MheraInjectionRecipe> injections) {
        static final RawTables EMPTY =
                new RawTables(List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private static final class ReloadListener extends SimpleJsonResourceReloadListener {

        ReloadListener() {
            super(GSON, DATA_ROOT);
        }

        @Override
        protected void apply(
                Map<ResourceLocation, JsonElement> entries,
                ResourceManager manager,
                ProfilerFiller profiler) {
            if (!entries.isEmpty()) {
                applyJsonMap(entries, false);
            }
        }
    }
}

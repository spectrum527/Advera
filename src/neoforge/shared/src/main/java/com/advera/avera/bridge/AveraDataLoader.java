package com.advera.avera.bridge;

import com.advera.avera.AveraConfig;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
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
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Datapack reload listener loading {@code data/avera/avera_data/*} JSON catalogs and pruning them
 * through {@link RecipeCatalogPruner} against live loaded mods and registries.
 */
public final class AveraDataLoader implements ResourceManagerReloadListener {

    private static final Logger LOG = LoggerFactory.getLogger(AveraDataLoader.class);

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        var rawCreatures = new ArrayList<CreatureCategoryRule>();
        var rawConversions = new ArrayList<ConversionInput>();
        var rawMolds = new ArrayList<MoldRule>();
        var rawFabricators = new ArrayList<FabricatorRecipe>();
        var rawInjections = new ArrayList<MheraInjectionRecipe>();

        loadFolder(
                manager,
                "avera_data/creature_categories",
                (id, json) -> {
                    var parsed = parseCreatureCategory(id, json);
                    if (parsed != null) rawCreatures.add(parsed);
                });
        loadFolder(
                manager,
                "avera_data/mana_conversions",
                (id, json) -> {
                    var parsed = parseManaConversion(id, json);
                    if (parsed != null) rawConversions.add(parsed);
                });
        loadFolder(
                manager,
                "avera_data/mold_rules",
                (id, json) -> {
                    var parsed = parseMoldRule(id, json);
                    if (parsed != null) rawMolds.add(parsed);
                });
        loadFolder(
                manager,
                "avera_data/fabricator_recipes",
                (id, json) -> {
                    var parsed = parseFabricatorRecipe(id, json);
                    if (parsed != null) rawFabricators.add(parsed);
                });
        loadFolder(
                manager,
                "avera_data/mhera_injections",
                (id, json) -> {
                    var parsed = parseMheraInjection(id, json);
                    if (parsed != null) rawInjections.add(parsed);
                });

        var result =
                RecipeCatalogPruner.pruneAll(
                        rawCreatures,
                        rawConversions,
                        rawMolds,
                        rawFabricators,
                        rawInjections,
                        AveraExternalRecipes.livePresenceFilter(),
                        AveraConfig.enableDragonEggReplication(),
                        AveraConfig.enableAetherKeyRecasting());
        AveraExternalRecipes.applyCatalog(result.catalog());
        LOG.info(
                "Loaded Advera datapack catalog: {} active entries ({} skipped out of {})",
                result.totalKept(),
                result.totalSkipped(),
                result.totalEvaluated());
    }

    @FunctionalInterface
    private interface EntryParser {
        void parse(String id, String json);
    }

    private static void loadFolder(ResourceManager manager, String folder, EntryParser parser) {
        var resources = manager.listResources(folder, id -> id.getPath().endsWith(".json"));
        for (var entry : resources.entrySet()) {
            var loc = entry.getKey();
            String path = loc.getPath();
            String stem = path.substring(0, path.length() - ".json".length());
            String id = loc.getNamespace() + ":" + stem;
            try (var stream = entry.getValue().open()) {
                String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                parser.parse(id, json);
            } catch (IOException | RuntimeException ex) {
                LOG.debug("Skipping invalid Advera data entry {}: {}", id, ex.getMessage());
            }
        }
    }

    public static CreatureCategoryRule parseCreatureCategory(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String entity = getString(obj, "entity", "");
        String catRaw = getString(obj, "category", "").toLowerCase(Locale.ROOT);
        CreatureCategory cat =
                switch (catRaw) {
                    case "organic" -> CreatureCategory.ORGANIC;
                    case "inorganic" -> CreatureCategory.INORGANIC;
                    case "hybrid" -> CreatureCategory.HYBRID;
                    case "excluded" -> CreatureCategory.EXCLUDED;
                    default -> null;
                };
        if (entity.isBlank() || cat == null) return null;
        double iw =
                getDouble(obj, "inorganic_weight", cat == CreatureCategory.INORGANIC ? 1.0 : 0.5);
        double ow = getDouble(obj, "organic_weight", cat == CreatureCategory.ORGANIC ? 1.0 : 0.5);
        String reqMod = getNullableString(obj, "required_mod");
        return new CreatureCategoryRule(entity, cat, iw, ow, reqMod);
    }

    public static ConversionInput parseManaConversion(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String input = getString(obj, "input", "");
        if (input.isBlank()) return null;
        int count = getInt(obj, "count", 1);
        int tier = getInt(obj, "tier", 1);
        int inorg = getInt(obj, "inorganic_mb", 0);
        int org = getInt(obj, "organic_mb", 0);
        int baseTicks = getInt(obj, "base_ticks", 200);
        double mult = getDouble(obj, "thermal_bonus_multiplier", 0.0);
        String remainder = getNullableString(obj, "remainder");
        String reqMod = getNullableString(obj, "required_mod");
        return new ConversionInput(
                input, count, new ManaAmount(inorg, org), tier, baseTicks, mult, remainder, reqMod);
    }

    public static MoldRule parseMoldRule(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String target = getString(obj, "target", "");
        if (target.isBlank()) return null;
        MoldCategory cat =
                "assembling".equalsIgnoreCase(getString(obj, "category", "casting"))
                        ? MoldCategory.ASSEMBLING
                        : MoldCategory.CASTING;
        MoldDurabilityKind kind =
                "fragile_artifact".equalsIgnoreCase(getString(obj, "durability_kind", "infinite"))
                        ? MoldDurabilityKind.FRAGILE_ARTIFACT
                        : MoldDurabilityKind.INFINITE;
        int maxUses = getInt(obj, "max_uses", 0);
        int clay = getInt(obj, "clay_balls", 0);
        String reqMod = getNullableString(obj, "required_mod");
        return new MoldRule(target, cat, kind, maxUses, clay, reqMod);
    }

    public static FabricatorRecipe parseFabricatorRecipe(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String machine = getString(obj, "machine", "");
        if (machine.isBlank()) return null;
        boolean requiresMold = getBoolean(obj, "requires_mold", false);
        String moldTarget = getNullableString(obj, "mold_target");
        int inorg = getInt(obj, "inorganic_mb", 0);
        int org = getInt(obj, "organic_mb", 0);
        int euTick = getInt(obj, "energy_per_tick", 64);
        int ticks = getInt(obj, "duration_ticks", 200);
        String reqMod = getNullableString(obj, "required_mod");

        var inputs = new ArrayList<FabricatorIngredient>();
        if (obj.has("inputs") && obj.get("inputs").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("inputs");
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject io = el.getAsJsonObject();
                String item = getString(io, "item", "");
                int count = getInt(io, "count", 1);
                String rem = getNullableString(io, "remainder");
                if (!item.isBlank()) {
                    inputs.add(new FabricatorIngredient(item, count, rem));
                }
            }
        }

        if (!obj.has("output") || !obj.get("output").isJsonObject()) return null;
        JsonObject outObj = obj.getAsJsonObject("output");
        String outItem = getString(outObj, "item", "");
        int outCount = getInt(outObj, "count", 1);
        if (outItem.isBlank()) return null;

        return new FabricatorRecipe(
                id,
                machine,
                requiresMold,
                moldTarget,
                inputs,
                inorg,
                org,
                euTick,
                ticks,
                outItem,
                outCount,
                reqMod);
    }

    public static MheraInjectionRecipe parseMheraInjection(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String machine = getString(obj, "machine", "");
        if (machine.isBlank() || !obj.has("input") || !obj.get("input").isJsonObject()) return null;
        JsonObject inObj = obj.getAsJsonObject("input");
        String inItem = getString(inObj, "item", "");
        int inCount = getInt(inObj, "count", 1);
        if (inItem.isBlank()) return null;

        var outputs = new ArrayList<MheraInjectionRecipe.OutputStack>();
        if (obj.has("outputs") && obj.get("outputs").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("outputs")) {
                if (!el.isJsonObject()) continue;
                JsonObject oo = el.getAsJsonObject();
                String outItem = getString(oo, "item", "");
                int outCount = getInt(oo, "count", 1);
                if (!outItem.isBlank()) {
                    outputs.add(new MheraInjectionRecipe.OutputStack(outItem, outCount));
                }
            }
        }
        if (outputs.isEmpty()) return null;

        int heat = 0;
        if (obj.has("requirements") && obj.get("requirements").isJsonObject()) {
            heat = getInt(obj.getAsJsonObject("requirements"), "heat", 0);
        }
        String reqMod = getNullableString(obj, "required_mod");
        return new MheraInjectionRecipe(id, machine, inItem, inCount, outputs, heat, reqMod);
    }

    private static JsonObject parseObject(String json) {
        if (json == null || json.isBlank()) return null;
        JsonElement el = JsonParser.parseString(json);
        return el.isJsonObject() ? el.getAsJsonObject() : null;
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : fallback;
    }

    private static String getNullableString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) return null;
        String s = obj.get(key).getAsString();
        return s.isBlank() ? null : s;
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsInt() : fallback;
    }

    private static double getDouble(JsonObject obj, String key, double fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsDouble() : fallback;
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsBoolean() : fallback;
    }
}

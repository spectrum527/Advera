package com.advera.avera.bridge;

import com.advera.avera.AveraConfig;
import com.advera.avera.api.AveraApi;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.alchemy.UpgraderOverrideRegistry;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.catalog.PresenceFilter;
import com.advera.avera.common.catalog.RecipeCatalogPruner;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaAmount;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.mold.MoldType;
import com.advera.avera.common.mold.MoldTypeRegistry;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.platform.AveraPlatform;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Datapack reload listener loading {@code data/*\/avera_data/*} JSON catalogs across all loaded
 * mods and datapacks, merging with programmatic {@link AveraApi} registrations, and pruning through
 * {@link RecipeCatalogPruner}.
 */
public final class AveraDataLoader implements ResourceManagerReloadListener {

    private static final Logger LOG = LoggerFactory.getLogger(AveraDataLoader.class);

    private final Predicate<String> enchantments;
    private final Predicate<String> itemTags;

    /** Preserves early loading by callers without a live world registry. */
    public AveraDataLoader() {
        this(id -> true, AveraPlatform::itemTagHasEntries);
    }

    /** Use the snapshot being loaded before tags are bound to the live registries. */
    public AveraDataLoader(Predicate<String> enchantments, Predicate<String> itemTags) {
        this.enchantments = enchantments;
        this.itemTags = itemTags;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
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
        loadFolder(
                manager,
                "avera_data/generator_fuels",
                (id, json) -> {
                    var parsed =
                            parseGeneratorFuel(shortId(id, "avera_data/generator_fuels/"), json);
                    if (parsed != null) rawFuels.add(parsed);
                });
        loadFolder(
                manager,
                "avera_data/quench_recipes",
                (id, json) -> {
                    var parsed = parseQuenchRecipe(shortId(id, "avera_data/quench_recipes/"), json);
                    if (parsed != null) rawQuench.add(parsed);
                });
        loadFolder(
                manager,
                "avera_data/bomb_maker_recipes",
                (id, json) -> {
                    var parsed =
                            parseBombMakerRecipe(
                                    shortId(id, "avera_data/bomb_maker_recipes/"), json);
                    if (parsed != null) rawBombs.add(parsed);
                });
        loadFolder(
                manager,
                "avera_data/upgrader_overrides",
                (id, json) -> {
                    var parsed =
                            parseUpgraderOverride(
                                    shortId(id, "avera_data/upgrader_overrides/"), json);
                    if (parsed != null) rawOverrides.add(parsed);
                });

        PresenceFilter filter = AveraExternalRecipes.livePresenceFilter(enchantments, itemTags);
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

        // Long-lived addon registries must not retain the reload event or its tag context.
        PresenceFilter runtime =
                AveraExternalRecipes.livePresenceFilter(
                        enchantments, AveraPlatform::itemTagHasEntries);
        ManaFuelRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneGeneratorFuels(rawFuels, filter), runtime);
        QuenchRecipeRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneQuenchRecipes(rawQuench, filter), runtime);
        BombMakerRecipeRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneBombMakerRecipes(rawBombs, filter), runtime);
        UpgraderOverrideRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneUpgraderOverrides(rawOverrides, filter), runtime);

        AveraExternalRecipes.applyCatalog(result.catalog());
        LOG.info(
                "Loaded Advera datapack catalog: {} active entries ({} skipped out of {}), "
                        + "fuels={}, quench={}, bombs={}, upgraderOverrides={}",
                result.totalKept(),
                result.totalSkipped(),
                result.totalEvaluated(),
                ManaFuelRegistry.all().size(),
                QuenchRecipeRegistry.all().size(),
                BombMakerRecipeRegistry.all().size(),
                UpgraderOverrideRegistry.all().size());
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

    private static String shortId(String fullId, String folderPrefix) {
        int colon = fullId.indexOf(':');
        if (colon < 0) {
            return fullId;
        }
        String ns = fullId.substring(0, colon);
        String path = fullId.substring(colon + 1);
        if (path.startsWith(folderPrefix)) {
            path = path.substring(folderPrefix.length());
        }
        return ns + ":" + path;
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
        List<FluidAmount> fluidOutputs = parseFluidList(obj, "fluid_outputs");
        double yieldMult = getDouble(obj, "yield_multiplier", 1.0);
        return new CreatureCategoryRule(entity, cat, iw, ow, reqMod, fluidOutputs, yieldMult);
    }

    public static ConversionInput parseManaConversion(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String input = parseItemOrTagField(obj, "input", "tag");
        if (input.isBlank()) return null;
        int count = getInt(obj, "count", 1);
        int tier = getInt(obj, "tier", 1);
        int inorg = getInt(obj, "inorganic_mb", 0);
        int org = getInt(obj, "organic_mb", 0);
        int baseTicks = getInt(obj, "base_ticks", 200);
        double mult = getDouble(obj, "thermal_bonus_multiplier", 0.0);
        String remainder = getNullableString(obj, "remainder");
        String reqMod = getNullableString(obj, "required_mod");
        List<FluidAmount> fluidOutputs = parseFluidList(obj, "fluid_outputs");
        int heatCost = getInt(obj, "heat_cost", 0);
        return new ConversionInput(
                input,
                count,
                new ManaAmount(inorg, org),
                tier,
                baseTicks,
                mult,
                remainder,
                reqMod,
                fluidOutputs,
                heatCost);
    }

    public static MoldRule parseMoldRule(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String target = getString(obj, "target", "");
        if (target.isBlank()) return null;
        String typeRaw = getString(obj, "mold_type", getString(obj, "category", "casting"));
        MoldCategory cat =
                MoldTypeRegistry.findById(typeRaw)
                        .map(MoldType::toLegacyCategory)
                        .orElse(
                                "assembling".equalsIgnoreCase(typeRaw)
                                        ? MoldCategory.ASSEMBLING
                                        : MoldCategory.CASTING);
        MoldDurabilityKind kind =
                "fragile_artifact".equalsIgnoreCase(getString(obj, "durability_kind", "infinite"))
                        ? MoldDurabilityKind.FRAGILE_ARTIFACT
                        : MoldDurabilityKind.INFINITE;
        int maxUses = getInt(obj, "max_uses", 0);
        int consumableCount = getInt(obj, "consumable_count", getInt(obj, "clay_balls", 0));
        String consumableItem = getNullableString(obj, "consumable_item");
        rejectLegacyEnergy(obj);
        int feTick = getInt(obj, "fe_per_tick", 0);
        int durationTicks = getInt(obj, "duration_ticks", 0);
        String reqMod = getNullableString(obj, "required_mod");
        return new MoldRule(
                target,
                cat,
                kind,
                maxUses,
                consumableCount,
                reqMod,
                typeRaw,
                consumableItem,
                feTick,
                durationTicks);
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
        rejectLegacyEnergy(obj);
        int feTick = getInt(obj, "fe_per_tick", 256);
        int ticks = getInt(obj, "duration_ticks", 200);
        String reqMod = getNullableString(obj, "required_mod");

        var inputs = new ArrayList<FabricatorIngredient>();
        if (obj.has("inputs") && obj.get("inputs").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("inputs");
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject io = el.getAsJsonObject();
                String item = parseItemOrTagField(io, "item", "tag");
                int count = getInt(io, "count", 1);
                String rem = getNullableString(io, "remainder");
                if (!item.isBlank()) {
                    inputs.add(new FabricatorIngredient(item, count, rem));
                }
            }
        }

        List<FluidAmount> fluidInputs = parseFluidList(obj, "fluid_inputs");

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
                feTick,
                ticks,
                outItem,
                outCount,
                reqMod,
                fluidInputs);
    }

    public static MheraInjectionRecipe parseMheraInjection(String id, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String machine = getString(obj, "machine", "");
        if (machine.isBlank() || !obj.has("input") || !obj.get("input").isJsonObject()) return null;
        JsonObject inObj = obj.getAsJsonObject("input");
        String inItem = parseItemOrTagField(inObj, "item", "tag");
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

    public static ManaGeneratorFuel parseGeneratorFuel(String fallbackId, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String fuelId = getString(obj, "id", fallbackId);
        String fluidA = getString(obj, "fluid_a", "");
        int rateA = getInt(obj, "rate_a", 0);
        String fluidB = getNullableString(obj, "fluid_b");
        int rateB = getInt(obj, "rate_b", 0);
        rejectLegacyEnergy(obj);
        int fePerTick = getInt(obj, "fe_per_tick", 0);
        String displayKey = getNullableString(obj, "display_key");
        String reqMod = getNullableString(obj, "required_mod");
        if (fuelId.isBlank() || fluidA.isBlank() || rateA < 1 || fePerTick < 1) {
            return null;
        }
        return new ManaGeneratorFuel(
                fuelId, fluidA, rateA, fluidB, rateB, fePerTick, displayKey, reqMod);
    }

    public static QuenchRecipe parseQuenchRecipe(String fallbackId, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String enchantId = getString(obj, "enchantment_id", fallbackId);
        int maxLevel = getInt(obj, "max_level", 0);
        if (enchantId.isBlank() || maxLevel < 1) {
            return null;
        }
        List<ManaAmount> manaCosts = new ArrayList<>();
        if (obj.has("per_level_mana_costs") && obj.get("per_level_mana_costs").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("per_level_mana_costs")) {
                if (el.isJsonPrimitive()) {
                    int amt = el.getAsInt();
                    manaCosts.add(new ManaAmount(amt, amt));
                } else if (el.isJsonObject()) {
                    JsonObject mo = el.getAsJsonObject();
                    manaCosts.add(
                            new ManaAmount(
                                    getInt(mo, "inorganic_mb", 0), getInt(mo, "organic_mb", 0)));
                }
            }
        }
        rejectLegacyEnergy(obj);
        List<Integer> feCosts = parseIntList(obj, "per_level_fe_costs");
        List<Integer> ticks = parseIntList(obj, "per_level_ticks");
        if (manaCosts.size() < maxLevel || feCosts.size() < maxLevel || ticks.size() < maxLevel) {
            return null;
        }
        Set<String> incompat = new LinkedHashSet<>();
        if (obj.has("incompatible_enchantments")
                && obj.get("incompatible_enchantments").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("incompatible_enchantments")) {
                if (el.isJsonPrimitive()) {
                    String s = el.getAsString();
                    if (!s.isBlank()) incompat.add(s);
                }
            }
        }
        String displayNameKey = getNullableString(obj, "display_name_key");
        String reqMod = getNullableString(obj, "required_mod");
        return new QuenchRecipe(
                enchantId, maxLevel, manaCosts, feCosts, ticks, incompat, displayNameKey, reqMod);
    }

    public static BombMakerRecipe parseBombMakerRecipe(String fallbackId, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String recipeId = getString(obj, "id", fallbackId);
        String fluidId = getString(obj, "fluid_id", getString(obj, "fluid", ""));
        int fluidMb = getInt(obj, "fluid_mb", getInt(obj, "amount", 0));
        rejectLegacyEnergy(obj);
        int fePerTick = getInt(obj, "fe_per_tick", 8);
        int durationTicks = getInt(obj, "duration_ticks", 100);
        String outItem = getString(obj, "output_item", "");
        int outCount = getInt(obj, "output_count", 1);
        if (obj.has("output") && obj.get("output").isJsonObject()) {
            JsonObject outObj = obj.getAsJsonObject("output");
            outItem = getString(outObj, "item", outItem);
            outCount = getInt(outObj, "count", outCount);
        }
        String reqMod = getNullableString(obj, "required_mod");
        if (recipeId.isBlank() || fluidId.isBlank() || fluidMb < 1 || outItem.isBlank()) {
            return null;
        }
        return new BombMakerRecipe(
                recipeId, fluidId, fluidMb, fePerTick, durationTicks, outItem, outCount, reqMod);
    }

    public static UpgraderOverride parseUpgraderOverride(String fallbackId, String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        String enchantId =
                getString(obj, "enchantment_id", getString(obj, "enchantment", fallbackId));
        if (enchantId.isBlank()) return null;
        boolean forbidden = getBoolean(obj, "forbidden", false);
        Integer maxOvercap =
                obj.has("max_overcap") && !obj.get("max_overcap").isJsonNull()
                        ? obj.get("max_overcap").getAsInt()
                        : null;
        double costMult = getDouble(obj, "cost_multiplier", 1.0);
        String catalystTag = getNullableString(obj, "catalyst_tag");
        String reqMod = getNullableString(obj, "required_mod");
        return new UpgraderOverride(
                enchantId, forbidden, maxOvercap, costMult, catalystTag, reqMod);
    }

    private static String parseItemOrTagField(JsonObject obj, String itemKey, String tagKey) {
        if (obj.has(itemKey) && !obj.get(itemKey).isJsonNull()) {
            JsonElement el = obj.get(itemKey);
            if (el.isJsonPrimitive()) {
                String val = el.getAsString();
                if (!val.isBlank()) {
                    return val;
                }
            } else if (el.isJsonObject()) {
                JsonObject nested = el.getAsJsonObject();
                String nestedItem = getString(nested, "item", "");
                if (!nestedItem.isBlank()) {
                    return nestedItem;
                }
                String nestedTag = getString(nested, "tag", "");
                if (!nestedTag.isBlank()) {
                    return nestedTag.startsWith("#") ? nestedTag : "#" + nestedTag;
                }
            }
        }
        String tag = getString(obj, tagKey, "");
        if (!tag.isBlank()) {
            return tag.startsWith("#") ? tag : "#" + tag;
        }
        return "";
    }

    private static List<FluidAmount> parseFluidList(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return List.of();
        }
        List<FluidAmount> list = new ArrayList<>();
        for (JsonElement el : obj.getAsJsonArray(key)) {
            if (!el.isJsonObject()) continue;
            JsonObject fo = el.getAsJsonObject();
            String fluidId = getString(fo, "fluid", getString(fo, "fluid_id", ""));
            int amount = getInt(fo, "amount", getInt(fo, "amount_mb", 0));
            if (!fluidId.isBlank() && amount > 0) {
                list.add(new FluidAmount(fluidId, amount));
            }
        }
        return list;
    }

    private static List<Integer> parseIntList(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return List.of();
        }
        List<Integer> list = new ArrayList<>();
        for (JsonElement el : obj.getAsJsonArray(key)) {
            if (el.isJsonPrimitive()) {
                list.add(el.getAsInt());
            }
        }
        return list;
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

    private static void rejectLegacyEnergy(JsonObject obj) {
        if (obj.has("eu_per_tick") || obj.has("energy_per_tick") || obj.has("per_level_eu_costs")) {
            throw new IllegalArgumentException(
                    "Convert the 3.x recipe to fe_per_tick or per_level_fe_costs before reloading");
        }
    }
}

package com.advera.avera.data;

import com.advera.avera.api.AveraApi;
import com.advera.avera.bridge.AveraBridgePlatform;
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
import com.advera.avera.config.AveraConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopIngredient;
import com.machinera.mhera.industrial.WorkshopOutput;
import com.machinera.mhera.industrial.WorkshopRecipe;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
 * Loads, parses, and prunes all {@code data/*\/avera_data/*} tables across all loaded mods and
 * datapacks via Forge's reload pipeline, merges programmatic {@link AveraApi} registrations, pushes
 * dynamic Machinera processing/workshop recipes via Machinera &gt;= 4.0.0's public APIs, and
 * bootstraps bundled defaults at startup so JEI/EMI/Wikiera have a pruned catalog before entering a
 * world.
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
     * Scans {@code data/<any_namespace>/avera_data/**} JSONs across ALL loaded mods at startup and
     * prunes them against the active Forge registries.
     */
    public static void loadBundledDefaults() {
        Map<ResourceLocation, JsonElement> entries = new LinkedHashMap<>();
        for (var modFileInfo : ModList.get().getModFiles()) {
            try {
                Path dataRoot = modFileInfo.getFile().findResource("data");
                if (dataRoot == null || !Files.isDirectory(dataRoot)) {
                    continue;
                }
                try (Stream<Path> namespaces = Files.list(dataRoot)) {
                    for (Path nsDir : namespaces.toList()) {
                        if (!Files.isDirectory(nsDir)) {
                            continue;
                        }
                        String ns = nsDir.getFileName().toString();
                        Path averaRoot = nsDir.resolve(DATA_ROOT);
                        if (!Files.isDirectory(averaRoot)) {
                            continue;
                        }
                        try (Stream<Path> walk = Files.walk(averaRoot)) {
                            walk.filter(Files::isRegularFile)
                                    .filter(p -> p.getFileName().toString().endsWith(".json"))
                                    .sorted()
                                    .forEach(
                                            file -> {
                                                String rel =
                                                        averaRoot
                                                                .relativize(file)
                                                                .toString()
                                                                .replace('\\', '/');
                                                String pathNoExt =
                                                        rel.substring(0, rel.length() - 5);
                                                try {
                                                    String content =
                                                            Files.readString(
                                                                    file, StandardCharsets.UTF_8);
                                                    JsonElement parsed =
                                                            JsonParser.parseString(content);
                                                    entries.put(
                                                            new ResourceLocation(ns, pathNoExt),
                                                            parsed);
                                                } catch (Exception ex) {
                                                    LOG.debug(
                                                            "Skipped malformed bundled avera_data"
                                                                    + " file {}:{}: {}",
                                                            ns,
                                                            rel,
                                                            ex.getMessage());
                                                }
                                            });
                        }
                    }
                }
            } catch (IOException | RuntimeException ex) {
                LOG.debug(
                        "Skipping mod file {} during avera_data preload: {}",
                        modFileInfo.moduleName(),
                        ex.getMessage());
            }
        }
        applyJsonMap(entries, false);
    }

    /** Re-prunes the most recently loaded raw tables (e.g. after config reload). */
    public static void repruneCurrent(boolean checkTags) {
        RawTables raw = lastRawTables;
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
        List<ManaGeneratorFuel> fuels = new ArrayList<>();
        List<QuenchRecipe> quenchRecipes = new ArrayList<>();
        List<BombMakerRecipe> bombRecipes = new ArrayList<>();
        List<UpgraderOverride> upgraderOverrides = new ArrayList<>();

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
                } else if (path.startsWith("generator_fuels/")) {
                    parseGeneratorFuel(shortId(key, "generator_fuels/"), obj).ifPresent(fuels::add);
                } else if (path.startsWith("quench_recipes/")) {
                    parseQuenchRecipe(shortId(key, "quench_recipes/"), obj)
                            .ifPresent(quenchRecipes::add);
                } else if (path.startsWith("bomb_maker_recipes/")) {
                    parseBombMakerRecipe(shortId(key, "bomb_maker_recipes/"), obj)
                            .ifPresent(bombRecipes::add);
                } else if (path.startsWith("upgrader_overrides/")) {
                    parseUpgraderOverride(shortId(key, "upgrader_overrides/"), obj)
                            .ifPresent(upgraderOverrides::add);
                }
            } catch (Exception ex) {
                LOG.debug("Skipped avera_data entry {}: {}", key, ex.getMessage());
            }
        }

        RawTables raw =
                new RawTables(
                        creatures,
                        conversions,
                        molds,
                        fabricators,
                        injections,
                        fuels,
                        quenchRecipes,
                        bombRecipes,
                        upgraderOverrides);
        lastRawTables = raw;
        applyRaw(raw, checkTags);
    }

    private static String shortId(ResourceLocation key, String prefix) {
        String p = key.getPath();
        if (p.startsWith(prefix)) {
            p = p.substring(prefix.length());
        }
        return key.getNamespace() + ":" + p;
    }

    private static void applyRaw(RawTables raw, boolean checkTags) {
        PresenceFilter filter = createPresenceFilter(checkTags);

        List<CreatureCategoryRule> allCreatures =
                new ArrayList<>(AveraApi.programmaticCreatureCategories());
        allCreatures.addAll(raw.creatures);

        List<ConversionInput> allConversions =
                new ArrayList<>(AveraApi.programmaticManaConversions());
        allConversions.addAll(raw.conversions);

        List<MoldRule> allMolds = new ArrayList<>(AveraApi.programmaticMoldRules());
        allMolds.addAll(raw.molds);

        List<FabricatorRecipe> allFabricators =
                new ArrayList<>(AveraApi.programmaticFabricatorRecipes());
        allFabricators.addAll(raw.fabricators);

        List<MheraInjectionRecipe> allInjections =
                new ArrayList<>(AveraApi.programmaticMheraInjections());
        allInjections.addAll(raw.injections);

        RecipeCatalogPruner.PruneResult result =
                RecipeCatalogPruner.pruneAll(
                        allCreatures,
                        allConversions,
                        allMolds,
                        allFabricators,
                        allInjections,
                        filter,
                        AveraConfig.enableDragonEggReplication(),
                        AveraConfig.enableAetherKeyRecasting());

        ManaFuelRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneGeneratorFuels(raw.fuels, filter), filter);
        QuenchRecipeRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneQuenchRecipes(raw.quenchRecipes, filter), filter);
        BombMakerRecipeRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneBombMakerRecipes(raw.bombRecipes, filter), filter);
        UpgraderOverrideRegistry.replaceDatapack(
                RecipeCatalogPruner.pruneUpgraderOverrides(raw.upgraderOverrides, filter), filter);

        activeCatalog = result.catalog();
        AveraApi.setActiveCatalog(activeCatalog);
        syncMheraDynamicRecipes(activeCatalog);
        REVISION.incrementAndGet();
        LOG.debug(
                "Pruned avera_data catalog (rev {}): kept {}/{} entries (skipped {}), "
                        + "fuels={}, quench={}, bombs={}, upgraderOverrides={}",
                REVISION.get(),
                result.totalKept(),
                result.totalEvaluated(),
                result.totalSkipped(),
                ManaFuelRegistry.all().size(),
                QuenchRecipeRegistry.all().size(),
                BombMakerRecipeRegistry.all().size(),
                UpgraderOverrideRegistry.all().size());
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

    private static PresenceFilter createPresenceFilter(boolean checkTags) {
        return new PresenceFilter() {
            @Override
            public void invalidInjection(MheraInjectionRecipe recipe) {
                reportInvalidInjection(recipe);
            }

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
            public boolean fluidExists(String fluidId) {
                return AveraBridgePlatform.fluidExists(fluidId);
            }

            @Override
            public boolean enchantmentExists(String enchantmentId) {
                return AveraBridgePlatform.findEnchantment(enchantmentId) != null;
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
        List<FluidAmount> fluidOutputs = parseFluidList(obj, "fluid_outputs");
        double yieldMult = getDouble(obj, "yield_multiplier", 1.0);
        return Optional.of(
                new CreatureCategoryRule(
                        entity, category, inorgW, orgW, requiredMod, fluidOutputs, yieldMult));
    }

    private static Optional<ConversionInput> parseConversion(JsonObject obj) {
        String input = parseItemOrTagField(obj, "input", "tag");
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
        List<FluidAmount> fluidOutputs = parseFluidList(obj, "fluid_outputs");
        int heatCost = getInt(obj, "heat_cost", 0);
        return Optional.of(
                new ConversionInput(
                        input,
                        count,
                        new ManaAmount(inorg, org),
                        tier,
                        baseTicks,
                        mult,
                        remainder,
                        requiredMod,
                        fluidOutputs,
                        heatCost));
    }

    private static Optional<MoldRule> parseMoldRule(JsonObject obj) {
        String target = getString(obj, "target", "");
        String typeRaw = getString(obj, "mold_type", getString(obj, "category", ""));
        if (target.isBlank() || typeRaw.isBlank()) {
            return Optional.empty();
        }
        MoldCategory category =
                MoldTypeRegistry.findById(typeRaw)
                        .map(MoldType::toLegacyCategory)
                        .orElseGet(
                                () ->
                                        "assembling".equalsIgnoreCase(typeRaw)
                                                ? MoldCategory.ASSEMBLING
                                                : MoldCategory.CASTING);
        MoldDurabilityKind kind =
                MoldDurabilityKind.fromName(getString(obj, "durability_kind", "infinite"));
        int maxUses = getInt(obj, "max_uses", 0);
        int consumableCount = getInt(obj, "consumable_count", getInt(obj, "clay_balls", 0));
        String consumableItem = getNullableString(obj, "consumable_item");
        rejectLegacyEnergy(obj);
        int feTick = getInt(obj, "fe_per_tick", 0);
        int durationTicks = getInt(obj, "duration_ticks", 0);
        String requiredMod = getNullableString(obj, "required_mod");
        return Optional.of(
                new MoldRule(
                        target,
                        category,
                        kind,
                        maxUses,
                        consumableCount,
                        requiredMod,
                        typeRaw,
                        consumableItem,
                        feTick,
                        durationTicks));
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
                String item = parseItemOrTagField(inObj, "item", "tag");
                if (item.isBlank()) {
                    continue;
                }
                int count = getInt(inObj, "count", 1);
                String remainder = getNullableString(inObj, "remainder");
                inputs.add(new FabricatorIngredient(item, count, remainder));
            }
        }
        List<FluidAmount> fluidInputs = parseFluidList(obj, "fluid_inputs");
        int inorg = getInt(obj, "inorganic_mb", 0);
        int org = getInt(obj, "organic_mb", 0);
        rejectLegacyEnergy(obj);
        int fePerTick = getInt(obj, "fe_per_tick", 256);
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
                        fePerTick,
                        duration,
                        outItem,
                        outCount,
                        requiredMod,
                        fluidInputs));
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
        String inItem = parseItemOrTagField(inObj, "item", "tag");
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

    private static Optional<ManaGeneratorFuel> parseGeneratorFuel(
            String fallbackId, JsonObject obj) {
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
            return Optional.empty();
        }
        return Optional.of(
                new ManaGeneratorFuel(
                        fuelId, fluidA, rateA, fluidB, rateB, fePerTick, displayKey, reqMod));
    }

    private static Optional<QuenchRecipe> parseQuenchRecipe(String fallbackId, JsonObject obj) {
        String enchantId = getString(obj, "enchantment_id", fallbackId);
        int maxLevel = getInt(obj, "max_level", 0);
        if (enchantId.isBlank() || maxLevel < 1) {
            return Optional.empty();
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
            return Optional.empty();
        }
        Set<String> incompat = new LinkedHashSet<>();
        if (obj.has("incompatible_enchantments")
                && obj.get("incompatible_enchantments").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("incompatible_enchantments")) {
                if (el.isJsonPrimitive()) {
                    String s = el.getAsString();
                    if (!s.isBlank()) {
                        incompat.add(s);
                    }
                }
            }
        }
        String displayNameKey = getNullableString(obj, "display_name_key");
        String reqMod = getNullableString(obj, "required_mod");
        return Optional.of(
                new QuenchRecipe(
                        enchantId,
                        maxLevel,
                        manaCosts,
                        feCosts,
                        ticks,
                        incompat,
                        displayNameKey,
                        reqMod));
    }

    private static Optional<BombMakerRecipe> parseBombMakerRecipe(
            String fallbackId, JsonObject obj) {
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
            return Optional.empty();
        }
        return Optional.of(
                new BombMakerRecipe(
                        recipeId,
                        fluidId,
                        fluidMb,
                        fePerTick,
                        durationTicks,
                        outItem,
                        outCount,
                        reqMod));
    }

    private static Optional<UpgraderOverride> parseUpgraderOverride(
            String fallbackId, JsonObject obj) {
        String enchantId =
                getString(obj, "enchantment_id", getString(obj, "enchantment", fallbackId));
        if (enchantId.isBlank()) {
            return Optional.empty();
        }
        boolean forbidden = getBoolean(obj, "forbidden", false);
        Integer maxOvercap =
                obj.has("max_overcap") && !obj.get("max_overcap").isJsonNull()
                        ? obj.get("max_overcap").getAsInt()
                        : null;
        double costMult = getDouble(obj, "cost_multiplier", 1.0);
        String catalystTag = getNullableString(obj, "catalyst_tag");
        String reqMod = getNullableString(obj, "required_mod");
        return Optional.of(
                new UpgraderOverride(
                        enchantId, forbidden, maxOvercap, costMult, catalystTag, reqMod));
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
            List<MheraInjectionRecipe> injections,
            List<ManaGeneratorFuel> fuels,
            List<QuenchRecipe> quenchRecipes,
            List<BombMakerRecipe> bombRecipes,
            List<UpgraderOverride> upgraderOverrides) {
        static final RawTables EMPTY =
                new RawTables(
                        List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                        List.of(), List.of());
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
            } else {
                repruneCurrent(false);
            }
        }
    }

    private static void rejectLegacyEnergy(JsonObject obj) {
        if (obj.has("eu_per_tick") || obj.has("energy_per_tick") || obj.has("per_level_eu_costs")) {
            throw new IllegalArgumentException(
                    "Convert the 3.x recipe to fe_per_tick or per_level_fe_costs before reloading");
        }
    }
}

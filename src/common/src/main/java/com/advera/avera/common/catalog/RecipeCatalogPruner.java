package com.advera.avera.common.catalog;

import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.quench.QuenchRecipe;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Silent runtime pruner for Advera's data-driven tables ({@code data/*\/avera_data/**}).
 *
 * <p>Drops any entry whose {@code requiredMod} is not loaded, whose referenced item/entity/fluid/
 * enchantment/tag is absent from the active registry, or whose ID is blocked by {@link
 * WipBlacklist} or disabled by server config toggles ({@code enableDragonEggReplication}, {@code
 * enableAetherKeyRecasting}).
 */
public final class RecipeCatalogPruner {

    /**
     * Aggregated pruning outcome including kept/skipped statistics for DEBUG diagnostics.
     *
     * @param catalog pruned immutable catalog
     * @param totalEvaluated total raw entries evaluated across all catalog tables
     * @param totalKept entries retained in {@code catalog}
     * @param totalSkipped entries silently dropped
     */
    public record PruneResult(
            AveraCatalog catalog, int totalEvaluated, int totalKept, int totalSkipped) {}

    private RecipeCatalogPruner() {}

    /** Prunes creature category overrides by mod presence, entity/fluid existence, and WIP list. */
    public static Map<String, CreatureCategoryRule> pruneCreatureCategories(
            Collection<CreatureCategoryRule> raw, PresenceFilter filter) {
        Objects.requireNonNull(filter, "filter");
        Map<String, CreatureCategoryRule> kept = new LinkedHashMap<>();
        if (raw == null) {
            return kept;
        }
        for (CreatureCategoryRule rule : raw) {
            if (rule == null) {
                continue;
            }
            if (!isModRequirementMet(rule.requiredMod(), filter)) {
                continue;
            }
            if (WipBlacklist.isWipBlocked(rule.entityId())
                    || !filter.entityExists(rule.entityId())) {
                continue;
            }
            if (!allFluidsAvailable(rule.fluidOutputs(), filter)) {
                continue;
            }
            kept.put(rule.entityId(), rule);
        }
        return kept;
    }

    /**
     * Prunes monster material mana conversions by mod presence, input/remainder/fluid existence,
     * and WIP blacklist.
     */
    public static List<ConversionInput> pruneManaConversions(
            Collection<ConversionInput> raw, PresenceFilter filter) {
        Objects.requireNonNull(filter, "filter");
        List<ConversionInput> kept = new ArrayList<>();
        if (raw == null) {
            return kept;
        }
        for (ConversionInput entry : raw) {
            if (entry == null) {
                continue;
            }
            if (!isModRequirementMet(entry.requiredMod(), filter)) {
                continue;
            }
            if (!isItemOrTagAvailable(entry.itemId(), filter)) {
                continue;
            }
            if (entry.remainderItemId() != null
                    && !entry.remainderItemId().isBlank()
                    && !isConcreteItemAvailable(entry.remainderItemId(), filter)) {
                continue;
            }
            if (!allFluidsAvailable(entry.fluidOutputs(), filter)) {
                continue;
            }
            kept.add(entry);
        }
        return kept;
    }

    /**
     * Prunes Mold Press rules by mod presence, target &amp; consumable item existence, WIP
     * blacklist, and dragon egg config toggle.
     */
    public static Map<String, MoldRule> pruneMoldRules(
            Collection<MoldRule> raw, PresenceFilter filter, boolean enableDragonEggReplication) {
        Objects.requireNonNull(filter, "filter");
        Map<String, MoldRule> kept = new LinkedHashMap<>();
        if (raw == null) {
            return kept;
        }
        for (MoldRule rule : raw) {
            if (rule == null) {
                continue;
            }
            if (!isModRequirementMet(rule.requiredMod(), filter)) {
                continue;
            }
            if (WipBlacklist.isBlockedTarget(rule.targetItemId(), enableDragonEggReplication)) {
                continue;
            }
            if (!filter.itemExists(rule.targetItemId())) {
                continue;
            }
            if (rule.consumableItemId() != null
                    && !rule.consumableItemId().isBlank()
                    && !isConcreteItemAvailable(rule.consumableItemId(), filter)) {
                continue;
            }
            kept.put(rule.targetItemId(), rule);
        }
        return kept;
    }

    /**
     * Prunes Mana Caster, Mana Assembler, and custom fabricator recipes by mod presence,
     * input/output/mold/fluid existence, WIP blacklist, dragon egg toggle, and Aether key toggle.
     */
    public static List<FabricatorRecipe> pruneFabricatorRecipes(
            Collection<FabricatorRecipe> raw,
            PresenceFilter filter,
            boolean enableDragonEggReplication,
            boolean enableAetherKeyRecasting) {
        Objects.requireNonNull(filter, "filter");
        List<FabricatorRecipe> kept = new ArrayList<>();
        if (raw == null) {
            return kept;
        }
        for (FabricatorRecipe recipe : raw) {
            if (recipe == null) {
                continue;
            }
            if (!isModRequirementMet(recipe.requiredMod(), filter)) {
                continue;
            }
            if (WipBlacklist.isBlockedTarget(recipe.outputItemId(), enableDragonEggReplication)) {
                continue;
            }
            if (!enableAetherKeyRecasting
                    && WipBlacklist.isAetherDungeonKey(recipe.outputItemId())) {
                continue;
            }
            if (!filter.itemExists(recipe.outputItemId())) {
                continue;
            }
            if (recipe.requiresMold()) {
                if (WipBlacklist.isBlockedTarget(recipe.moldTarget(), enableDragonEggReplication)
                        || !filter.itemExists(recipe.moldTarget())) {
                    continue;
                }
            }
            if (!allIngredientsAvailable(recipe.inputs(), filter)) {
                continue;
            }
            if (!allFluidsAvailable(recipe.fluidInputs(), filter)) {
                continue;
            }
            kept.add(recipe);
        }
        return kept;
    }

    /**
     * Prunes Machinera processing/workshop injection recipes by mod presence, input/output
     * existence, and WIP blacklist.
     */
    public static List<MheraInjectionRecipe> pruneMheraInjections(
            Collection<MheraInjectionRecipe> raw, PresenceFilter filter) {
        Objects.requireNonNull(filter, "filter");
        List<MheraInjectionRecipe> kept = new ArrayList<>();
        if (raw == null) {
            return kept;
        }
        for (MheraInjectionRecipe recipe : raw) {
            if (recipe == null) {
                continue;
            }
            if (!isModRequirementMet(recipe.requiredMod(), filter)) {
                continue;
            }
            if (!recipe.validOutputCount()) {
                filter.invalidInjection(recipe);
                continue;
            }
            if (!isItemOrTagAvailable(recipe.inputItemId(), filter)) {
                continue;
            }
            boolean outputsOk = true;
            for (MheraInjectionRecipe.OutputStack out : recipe.outputs()) {
                if (!isConcreteItemAvailable(out.itemId(), filter)) {
                    outputsOk = false;
                    break;
                }
            }
            if (!outputsOk) {
                continue;
            }
            kept.add(recipe);
        }
        return kept;
    }

    /** Prunes Mana Fluid Generator fuel recipes by mod presence and fluid existence. */
    public static List<ManaGeneratorFuel> pruneGeneratorFuels(
            Collection<ManaGeneratorFuel> raw, PresenceFilter filter) {
        Objects.requireNonNull(filter, "filter");
        List<ManaGeneratorFuel> kept = new ArrayList<>();
        if (raw == null) {
            return kept;
        }
        for (ManaGeneratorFuel fuel : raw) {
            if (fuel == null) {
                continue;
            }
            if (!isModRequirementMet(fuel.requiredMod(), filter)) {
                continue;
            }
            if (!filter.fluidExists(fuel.fluidA())) {
                continue;
            }
            if (fuel.isDualFluid() && !filter.fluidExists(fuel.fluidB())) {
                continue;
            }
            kept.add(fuel);
        }
        return kept;
    }

    /** Prunes Mana Quencher recipes by mod presence and enchantment existence. */
    public static List<QuenchRecipe> pruneQuenchRecipes(
            Collection<QuenchRecipe> raw, PresenceFilter filter) {
        Objects.requireNonNull(filter, "filter");
        List<QuenchRecipe> kept = new ArrayList<>();
        if (raw == null) {
            return kept;
        }
        for (QuenchRecipe recipe : raw) {
            if (recipe == null) {
                continue;
            }
            if (!isModRequirementMet(recipe.requiredMod(), filter)) {
                continue;
            }
            if (!filter.enchantmentExists(recipe.enchantmentId())) {
                continue;
            }
            kept.add(recipe);
        }
        return kept;
    }

    /** Prunes Mana Bomb Maker recipes by mod presence, fluid/output existence, and WIP list. */
    public static List<BombMakerRecipe> pruneBombMakerRecipes(
            Collection<BombMakerRecipe> raw, PresenceFilter filter) {
        Objects.requireNonNull(filter, "filter");
        List<BombMakerRecipe> kept = new ArrayList<>();
        if (raw == null) {
            return kept;
        }
        for (BombMakerRecipe recipe : raw) {
            if (recipe == null) {
                continue;
            }
            if (!isModRequirementMet(recipe.requiredMod(), filter)) {
                continue;
            }
            if (!filter.fluidExists(recipe.fluidId())) {
                continue;
            }
            if (!isConcreteItemAvailable(recipe.outputItemId(), filter)) {
                continue;
            }
            kept.add(recipe);
        }
        return kept;
    }

    /** Prunes Enchantment Upgrader overrides by mod presence, enchantment, and catalyst. */
    public static List<UpgraderOverride> pruneUpgraderOverrides(
            Collection<UpgraderOverride> raw, PresenceFilter filter) {
        Objects.requireNonNull(filter, "filter");
        List<UpgraderOverride> kept = new ArrayList<>();
        if (raw == null) {
            return kept;
        }
        for (UpgraderOverride override : raw) {
            if (override == null) {
                continue;
            }
            if (!isModRequirementMet(override.requiredMod(), filter)) {
                continue;
            }
            if (!filter.enchantmentExists(override.enchantmentId())) {
                continue;
            }
            if (override.hasCustomCatalyst()
                    && !isItemOrTagAvailable(override.catalystTag(), filter)) {
                continue;
            }
            kept.add(override);
        }
        return kept;
    }

    /**
     * Prunes all five data-driven tables and builds a consolidated immutable {@link AveraCatalog}.
     */
    public static PruneResult pruneAll(
            Collection<CreatureCategoryRule> rawCreatures,
            Collection<ConversionInput> rawConversions,
            Collection<MoldRule> rawMoldRules,
            Collection<FabricatorRecipe> rawFabricatorRecipes,
            Collection<MheraInjectionRecipe> rawMheraInjections,
            PresenceFilter filter,
            boolean enableDragonEggReplication,
            boolean enableAetherKeyRecasting) {
        int evaluated =
                sizeOf(rawCreatures)
                        + sizeOf(rawConversions)
                        + sizeOf(rawMoldRules)
                        + sizeOf(rawFabricatorRecipes)
                        + sizeOf(rawMheraInjections);

        Map<String, CreatureCategoryRule> creatures = pruneCreatureCategories(rawCreatures, filter);
        List<ConversionInput> conversions = pruneManaConversions(rawConversions, filter);
        Map<String, ConversionInput> conversionsByItem = new LinkedHashMap<>();
        List<ConversionInput> tagConversions = new ArrayList<>();
        for (ConversionInput conversion : conversions) {
            if (conversion.isTag()) {
                tagConversions.add(conversion);
            } else {
                conversionsByItem.put(conversion.itemId(), conversion);
            }
        }
        Map<String, MoldRule> molds =
                pruneMoldRules(rawMoldRules, filter, enableDragonEggReplication);
        List<FabricatorRecipe> fabricatorRecipes =
                pruneFabricatorRecipes(
                        rawFabricatorRecipes,
                        filter,
                        enableDragonEggReplication,
                        enableAetherKeyRecasting);
        List<MheraInjectionRecipe> injections = pruneMheraInjections(rawMheraInjections, filter);

        AveraCatalog catalog =
                new AveraCatalog(
                        creatures,
                        conversionsByItem,
                        tagConversions,
                        molds,
                        fabricatorRecipes,
                        injections);
        int kept =
                creatures.size()
                        + conversionsByItem.size()
                        + tagConversions.size()
                        + molds.size()
                        + fabricatorRecipes.size()
                        + injections.size();
        return new PruneResult(catalog, evaluated, kept, Math.max(0, evaluated - kept));
    }

    private static boolean isModRequirementMet(String requiredMod, PresenceFilter filter) {
        if (requiredMod == null || requiredMod.isBlank()) {
            return true;
        }
        return filter.isModLoaded(requiredMod);
    }

    private static boolean isConcreteItemAvailable(String itemId, PresenceFilter filter) {
        if (itemId == null || itemId.isBlank()) {
            return false;
        }
        return !WipBlacklist.isWipBlocked(itemId) && filter.itemExists(itemId);
    }

    private static boolean isItemOrTagAvailable(String itemOrTagId, PresenceFilter filter) {
        if (itemOrTagId == null || itemOrTagId.isBlank()) {
            return false;
        }
        if (itemOrTagId.startsWith("#")) {
            String tagId = itemOrTagId.substring(1);
            return !tagId.isBlank() && filter.tagHasEntries(tagId);
        }
        return isConcreteItemAvailable(itemOrTagId, filter);
    }

    private static boolean allFluidsAvailable(List<FluidAmount> fluids, PresenceFilter filter) {
        if (fluids == null || fluids.isEmpty()) {
            return true;
        }
        for (FluidAmount fa : fluids) {
            if (fa != null && !filter.fluidExists(fa.fluidId())) {
                return false;
            }
        }
        return true;
    }

    private static boolean allIngredientsAvailable(
            List<FabricatorIngredient> ingredients, PresenceFilter filter) {
        for (FabricatorIngredient ingredient : ingredients) {
            if (!isItemOrTagAvailable(ingredient.itemId(), filter)) {
                return false;
            }
            if (ingredient.remainderItemId() != null
                    && !ingredient.remainderItemId().isBlank()
                    && !isConcreteItemAvailable(ingredient.remainderItemId(), filter)) {
                return false;
            }
        }
        return true;
    }

    private static int sizeOf(Collection<?> collection) {
        return collection == null ? 0 : collection.size();
    }
}

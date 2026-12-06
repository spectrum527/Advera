package com.advera.avera.common.catalog;

import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.alchemy.UpgraderOverrideRegistry;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable runtime catalog holding all pruned Advera data-driven tables after {@link
 * RecipeCatalogPruner} filtering.
 */
public final class AveraCatalog {

    public static final AveraCatalog EMPTY =
            new AveraCatalog(Map.of(), Map.of(), List.of(), Map.of(), List.of(), List.of());

    private final Map<String, CreatureCategoryRule> creatureCategories;
    private final Map<String, ConversionInput> manaConversionsByItem;
    private final List<ConversionInput> tagManaConversions;
    private final Map<String, MoldRule> moldRules;
    private final List<FabricatorRecipe> fabricatorRecipes;
    private final List<MheraInjectionRecipe> mheraInjections;

    public AveraCatalog(
            Map<String, CreatureCategoryRule> creatureCategories,
            Map<String, ConversionInput> manaConversionsByItem,
            List<ConversionInput> tagManaConversions,
            Map<String, MoldRule> moldRules,
            List<FabricatorRecipe> fabricatorRecipes,
            List<MheraInjectionRecipe> mheraInjections) {
        this.creatureCategories =
                Collections.unmodifiableMap(new LinkedHashMap<>(creatureCategories));
        this.manaConversionsByItem =
                Collections.unmodifiableMap(new LinkedHashMap<>(manaConversionsByItem));
        this.tagManaConversions = List.copyOf(tagManaConversions);
        this.moldRules = Collections.unmodifiableMap(new LinkedHashMap<>(moldRules));
        this.fabricatorRecipes = List.copyOf(fabricatorRecipes);
        this.mheraInjections = List.copyOf(mheraInjections);
    }

    public Map<String, CreatureCategoryRule> creatureCategories() {
        return creatureCategories;
    }

    public Map<String, ConversionInput> manaConversionsByItem() {
        return manaConversionsByItem;
    }

    public List<ConversionInput> tagManaConversions() {
        return tagManaConversions;
    }

    /** Returns all active mana conversions (both exact-item and tag-based). */
    public List<ConversionInput> allManaConversions() {
        List<ConversionInput> all =
                new ArrayList<>(manaConversionsByItem.size() + tagManaConversions.size());
        all.addAll(manaConversionsByItem.values());
        all.addAll(tagManaConversions);
        return Collections.unmodifiableList(all);
    }

    public Map<String, MoldRule> moldRules() {
        return moldRules;
    }

    public List<FabricatorRecipe> fabricatorRecipes() {
        return fabricatorRecipes;
    }

    public List<MheraInjectionRecipe> mheraInjections() {
        return mheraInjections;
    }

    /** Convenience accessor returning the active {@link ManaFuelRegistry} entries. */
    public List<ManaGeneratorFuel> generatorFuels() {
        return ManaFuelRegistry.all();
    }

    /** Convenience accessor returning the active {@link QuenchRecipeRegistry} entries. */
    public List<QuenchRecipe> quenchRecipes() {
        return QuenchRecipeRegistry.all();
    }

    /** Convenience accessor returning the active {@link BombMakerRecipeRegistry} entries. */
    public List<BombMakerRecipe> bombMakerRecipes() {
        return BombMakerRecipeRegistry.all();
    }

    /** Convenience accessor returning the active {@link UpgraderOverrideRegistry} map. */
    public Map<String, UpgraderOverride> upgraderOverrides() {
        return UpgraderOverrideRegistry.all();
    }

    public Optional<CreatureCategoryRule> findCreatureRule(String entityId) {
        return Optional.ofNullable(creatureCategories.get(entityId));
    }

    public Optional<ConversionInput> findConversionByItem(String itemId) {
        return Optional.ofNullable(manaConversionsByItem.get(itemId));
    }

    public Optional<MoldRule> findMoldRule(String targetItemId) {
        return Optional.ofNullable(moldRules.get(targetItemId));
    }

    /**
     * Filters fabricator recipes for a specific machine ({@code mana_caster} / {@code
     * mana_assembler} / custom).
     */
    public List<FabricatorRecipe> fabricatorRecipesFor(String machinePath) {
        return fabricatorRecipes.stream()
                .filter(recipe -> recipe.machine().equals(machinePath))
                .toList();
    }

    /** Filters Machinera injection recipes for a specific machine type. */
    public List<MheraInjectionRecipe> mheraInjectionsFor(String machineType) {
        return mheraInjections.stream()
                .filter(recipe -> recipe.machine().equals(machineType))
                .toList();
    }
}

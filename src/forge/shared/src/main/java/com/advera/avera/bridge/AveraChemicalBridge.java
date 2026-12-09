package com.advera.avera.bridge;

import com.advera.avera.common.alchemy.AveraChemicalRecipes;
import com.advera.avera.common.alchemy.AveraChemicalRecipes.ChemicalRecipeSpec;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipe.FluidAmount;
import com.machinera.mhera.content.ChemicalReactionRecipe.ItemIngredient;
import com.machinera.mhera.content.ChemicalReactionRecipe.ItemOutput;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.HeatTier;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Registers Advera's two official Chemical Reaction Pool recipes directly through Machinera v2.2.0+
 * public API {@link ChemicalReactionRecipes#registerAddon(List)} without any Mixin.
 */
public final class AveraChemicalBridge {

    private static final Logger LOG = LoggerFactory.getLogger(AveraChemicalBridge.class);

    private AveraChemicalBridge() {}

    public static void registerAddonRecipes() {
        List<ChemicalRecipeSpec> specs = AveraChemicalRecipes.all(true);
        List<ChemicalReactionRecipe> mapped = new ArrayList<>(specs.size());
        for (ChemicalRecipeSpec spec : specs) {
            List<FluidAmount> fluidIn =
                    spec.fluidInputs().stream()
                            .map(f -> new FluidAmount(f.fluidId(), f.amountMb()))
                            .toList();
            List<ItemIngredient> itemIn =
                    spec.itemInputs().stream()
                            .map(i -> new ItemIngredient(i.prefixedId(), i.count()))
                            .toList();
            List<FluidAmount> fluidOut =
                    spec.fluidOutputs().stream()
                            .map(f -> new FluidAmount(f.fluidId(), f.amountMb()))
                            .toList();
            List<ItemOutput> itemOut =
                    spec.itemOutputs().stream()
                            .map(o -> new ItemOutput(o.itemOrTagId(), o.count()))
                            .toList();
            mapped.add(
                    new ChemicalReactionRecipe(
                            spec.id(),
                            fluidIn,
                            itemIn,
                            fluidOut,
                            itemOut,
                            spec.durationTicks(),
                            spec.energyPerTick(),
                            List.of(),
                            HeatTier.byId(spec.heatTier())));
        }
        ChemicalReactionRecipes.registerAddon(mapped);
        LOG.info(
                "Registered {} Advera recipes with Machinera Chemical Reaction Pool",
                mapped.size());
    }
}

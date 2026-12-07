package com.advera.avera.compat.wikiera;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.catalog.AveraCatalog;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.data.AveraCatalogManager;
import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Optional Wikiera Java SPI provider supplying Advera's dynamic machine recipes (conversions,
 * generator fuels, molding, casting, assembling, bomb making, and Machinera injections) to
 * Wikiera's recipe viewer.
 */
public final class AveraRecipeProvider implements EraRecipeProvider {

    @Override
    public String id() {
        return "avera:machines";
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForOutput(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return List.of();
        }
        List<WikiMachineRecipe> out = new ArrayList<>();
        for (WikiMachineRecipe recipe : allRecipes()) {
            if (recipe.produces(itemId)) {
                out.add(recipe);
            }
        }
        return out;
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForInput(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return List.of();
        }
        List<WikiMachineRecipe> out = new ArrayList<>();
        for (WikiMachineRecipe recipe : allRecipes()) {
            if (recipe.consumes(itemId)) {
                out.add(recipe);
            }
        }
        return out;
    }

    private List<WikiMachineRecipe> allRecipes() {
        AveraCatalog catalog = AveraCatalogManager.catalog();
        List<WikiMachineRecipe> list = new ArrayList<>();

        for (ConversionInput conv : catalog.allManaConversions()) {
            if (conv.isTag()) {
                continue;
            }
            String fluidOut = formatFluids(conv.solarFluidOutputs());
            list.add(
                    new WikiMachineRecipe(
                            AveraConstants.SOLAR_MANA_CONVERTER_ID,
                            "Solar Mana Converter",
                            List.of(WikiItemStack.of(conv.itemId(), conv.inputCount())),
                            List.of(),
                            0,
                            conv.baseTicks(),
                            "",
                            fluidOut,
                            WikiBlock.ProgressStyle.EXTRACT));
        }

        for (ManaGeneratorFuel fuel : ManaFuelRegistry.all()) {
            String fluidIn =
                    fuel.isDualFluid()
                            ? fuel.rateA()
                                    + " mB/t "
                                    + friendlyFluidName(fuel.fluidA())
                                    + " + "
                                    + fuel.rateB()
                                    + " mB/t "
                                    + friendlyFluidName(fuel.fluidB())
                            : fuel.rateA() + " mB/t " + friendlyFluidName(fuel.fluidA());
            list.add(
                    new WikiMachineRecipe(
                            AveraConstants.MANA_FLUID_GENERATOR_ID,
                            "Mana Fluid Generator",
                            List.of(),
                            List.of(),
                            fuel.euPerTick(),
                            1,
                            fluidIn,
                            fuel.euPerTick() + " EU/t",
                            WikiBlock.ProgressStyle.SMELT));
        }

        for (MoldRule rule : catalog.moldRules().values()) {
            String moldItem = rule.toBlueprint().moldItemId();
            int eu = rule.euPerTick() > 0 ? rule.euPerTick() : MoldPressEngine.DEFAULT_EU_PER_TICK;
            int ticks =
                    rule.durationTicks() > 0
                            ? rule.durationTicks()
                            : MoldPressEngine.DEFAULT_DURATION_TICKS;
            list.add(
                    new WikiMachineRecipe(
                            AveraConstants.MOLD_PRESS_ID,
                            "Mold Press",
                            List.of(
                                    WikiItemStack.of(
                                            rule.effectiveConsumableItemId(),
                                            MoldPressEngine.requiredClayFor(rule)),
                                    WikiItemStack.of(rule.targetItemId(), 1)),
                            List.of(WikiItemStack.of(moldItem, 1)),
                            eu,
                            ticks,
                            "",
                            "",
                            WikiBlock.ProgressStyle.COMPRESS));
        }

        for (FabricatorRecipe recipe : catalog.fabricatorRecipes()) {
            boolean caster = AveraConstants.MANA_CASTER_PATH.equals(recipe.machine());
            String machineId =
                    caster ? AveraConstants.MANA_CASTER_ID : AveraConstants.MANA_ASSEMBLER_ID;
            String machineName = caster ? "Mana Caster" : "Mana Assembler";
            List<WikiItemStack> inputs = new ArrayList<>();
            for (FabricatorIngredient ing : recipe.inputs()) {
                if (!ing.isTag()) {
                    inputs.add(WikiItemStack.of(ing.itemId(), ing.count()));
                }
            }
            list.add(
                    new WikiMachineRecipe(
                            machineId,
                            machineName,
                            inputs,
                            List.of(WikiItemStack.of(recipe.outputItemId(), recipe.outputCount())),
                            recipe.energyPerTick(),
                            recipe.durationTicks(),
                            formatFluids(recipe.effectiveFluidInputs()),
                            "",
                            caster
                                    ? WikiBlock.ProgressStyle.SMELT
                                    : WikiBlock.ProgressStyle.ARROW));
        }

        for (BombMakerRecipe recipe : BombMakerRecipeRegistry.all()) {
            list.add(
                    new WikiMachineRecipe(
                            AveraConstants.MANA_BOMB_MAKER_ID,
                            "Mana Bomb Maker",
                            List.of(),
                            List.of(WikiItemStack.of(recipe.outputItemId(), recipe.outputCount())),
                            recipe.euPerTick(),
                            recipe.durationTicks(),
                            recipe.fluidMb() + " mB " + friendlyFluidName(recipe.fluidId()),
                            "",
                            WikiBlock.ProgressStyle.COMPRESS));
        }

        for (MheraInjectionRecipe inj : catalog.mheraInjections()) {
            if (inj.isTagInput()) {
                continue;
            }
            String mheraMachineId =
                    "centrifuge".equals(inj.machine())
                            ? "mhera:thermal_centrifuge"
                            : "mhera:" + inj.machine();
            WikiBlock.ProgressStyle style =
                    switch (inj.machine()) {
                        case "macerator" -> WikiBlock.ProgressStyle.MACERATE;
                        case "compressor" -> WikiBlock.ProgressStyle.COMPRESS;
                        case "extractor" -> WikiBlock.ProgressStyle.EXTRACT;
                        default -> WikiBlock.ProgressStyle.ARROW;
                    };
            List<WikiItemStack> outputs =
                    inj.outputs().stream()
                            .map(o -> WikiItemStack.of(o.itemId(), o.count()))
                            .toList();
            list.add(
                    new WikiMachineRecipe(
                            mheraMachineId,
                            inj.machine(),
                            List.of(WikiItemStack.of(inj.inputItemId(), inj.inputCount())),
                            outputs,
                            2,
                            300,
                            "",
                            "",
                            style));
        }

        return list;
    }

    private static String formatFluids(List<FluidAmount> fluids) {
        if (fluids == null || fluids.isEmpty()) {
            return "";
        }
        return fluids.stream()
                .map(fa -> fa.amountMb() + " mB " + friendlyFluidName(fa.fluidId()))
                .collect(Collectors.joining(" + "));
    }

    private static String friendlyFluidName(String fluidId) {
        if (AveraConstants.INORGANIC_MANA_ID.equals(fluidId)) {
            return "Inorganic Mana";
        }
        if (AveraConstants.ORGANIC_MANA_ID.equals(fluidId)) {
            return "Organic Mana";
        }
        if (AveraConstants.UNSTABLE_MANA_ID.equals(fluidId)) {
            return "Unstable Mana";
        }
        if (AveraConstants.HEALING_HOT_SPRING_ID.equals(fluidId)) {
            return "Healing Hot Spring";
        }
        return fluidId == null ? "" : fluidId;
    }
}

package com.advera.avera.compat.wikiera;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
import com.advera.avera.common.catalog.AveraCatalog;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.mana.ConversionInput;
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

/**
 * Optional Wikiera Java SPI provider supplying Advera's dynamic machine recipes (conversions,
 * molding, casting, assembling, bomb making, and Machinera injections) to Wikiera's recipe viewer.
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
            var solar = conv.solarOutput();
            String fluidOut = formatDualMana(solar.inorganicMb(), solar.organicMb());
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

        for (MoldRule rule : catalog.moldRules().values()) {
            String moldItem = rule.toBlueprint().moldItemId();
            list.add(
                    new WikiMachineRecipe(
                            AveraConstants.MOLD_PRESS_ID,
                            "Mold Press",
                            List.of(
                                    WikiItemStack.of(
                                            "minecraft:clay_ball",
                                            MoldPressEngine.requiredClayFor(rule)),
                                    WikiItemStack.of(rule.targetItemId(), 1)),
                            List.of(WikiItemStack.of(moldItem, 1)),
                            MoldPressEngine.DEFAULT_EU_PER_TICK,
                            MoldPressEngine.DEFAULT_DURATION_TICKS,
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
                            formatDualMana(recipe.inorganicMb(), recipe.organicMb()),
                            "",
                            caster
                                    ? WikiBlock.ProgressStyle.SMELT
                                    : WikiBlock.ProgressStyle.ARROW));
        }

        list.add(
                new WikiMachineRecipe(
                        AveraConstants.MANA_BOMB_MAKER_ID,
                        "Mana Bomb Maker",
                        List.of(),
                        List.of(WikiItemStack.of(AveraConstants.UNSTABLE_MANA_BOMB_ID, 1)),
                        ManaBombMakerEngine.BASE_EU_PER_TICK,
                        ManaBombMakerEngine.BASE_DURATION_TICKS,
                        ManaBombMakerEngine.FLUID_COST_MB + " mB Unstable Mana",
                        "",
                        WikiBlock.ProgressStyle.COMPRESS));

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

    private static String formatDualMana(int inorgMb, int orgMb) {
        if (inorgMb > 0 && orgMb > 0) {
            return inorgMb + " mB Inorganic + " + orgMb + " mB Organic";
        }
        if (inorgMb > 0) {
            return inorgMb + " mB Inorganic Mana";
        }
        if (orgMb > 0) {
            return orgMb + " mB Organic Mana";
        }
        return "";
    }
}

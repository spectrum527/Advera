package com.advera.avera.compat.wikiera;

import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import java.util.ArrayList;
import java.util.List;

/**
 * Wikiera {@link EraRecipeProvider} Java SPI exposing Advera's pruned machine recipes (Mana
 * Converters, Mold Press, Mana Caster, Mana Assembler, Mana Bomb Maker, and Machinera injections).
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
        String norm = itemId.trim();
        var results = new ArrayList<WikiMachineRecipe>();

        // 1. Mana Caster & Mana Assembler
        for (FabricatorRecipe recipe : AveraExternalRecipes.catalog().fabricatorRecipes()) {
            if (recipe.outputItemId().equalsIgnoreCase(norm)) {
                results.add(toFabricatorWikiRecipe(recipe));
            }
        }

        // 2. Mold Press
        for (MoldRule rule : AveraExternalRecipes.catalog().moldRules().values()) {
            String moldId = rule.toBlueprint().moldItemId();
            if (moldId.equalsIgnoreCase(norm)) {
                results.add(toMoldWikiRecipe(rule));
            }
        }

        // 3. Mana Bomb Maker
        if (AveraConstants.UNSTABLE_MANA_BOMB_ID.equalsIgnoreCase(norm)) {
            results.add(bombMakerWikiRecipe());
        }

        // 4. Machinera Injections
        for (var inj : AveraExternalRecipes.catalog().mheraInjections()) {
            boolean produces =
                    inj.outputs().stream().anyMatch(o -> o.itemId().equalsIgnoreCase(norm));
            if (produces) {
                results.add(toInjectionWikiRecipe(inj));
            }
        }

        return results;
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForInput(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return List.of();
        }
        String norm = itemId.trim();
        var results = new ArrayList<WikiMachineRecipe>();

        // 1. Mana Conversions
        var convOpt = AveraExternalRecipes.catalog().findConversionByItem(norm);
        if (convOpt.isPresent()) {
            results.add(toConversionWikiRecipe(convOpt.get()));
        }

        // 2. Mold Press (template or clay ball)
        var moldOpt = AveraExternalRecipes.catalog().findMoldRule(norm);
        if (moldOpt.isPresent()) {
            results.add(toMoldWikiRecipe(moldOpt.get()));
        }

        // 3. Fabricators
        for (FabricatorRecipe recipe : AveraExternalRecipes.catalog().fabricatorRecipes()) {
            boolean uses =
                    recipe.inputs().stream().anyMatch(i -> i.itemId().equalsIgnoreCase(norm))
                            || (recipe.requiresMold()
                                    && norm.equalsIgnoreCase(recipe.moldTarget()));
            if (uses) {
                results.add(toFabricatorWikiRecipe(recipe));
            }
        }

        // 4. Machinera Injections
        for (var inj : AveraExternalRecipes.catalog().mheraInjections()) {
            if (inj.inputItemId().equalsIgnoreCase(norm)) {
                results.add(toInjectionWikiRecipe(inj));
            }
        }

        return results;
    }

    private static WikiMachineRecipe toConversionWikiRecipe(ConversionInput conv) {
        var solar = conv.solarOutput();
        String outFluid = formatManaPair(solar.inorganicMb(), solar.organicMb());
        return new WikiMachineRecipe(
                AveraConstants.SOLAR_MANA_CONVERTER_ID,
                "Solar / Thermal Mana Converter",
                List.of(WikiItemStack.of(conv.itemId(), conv.inputCount())),
                List.of(),
                0,
                conv.baseTicks(),
                "",
                outFluid,
                WikiBlock.ProgressStyle.EXTRACT);
    }

    private static WikiMachineRecipe toMoldWikiRecipe(MoldRule rule) {
        int clay = MoldPressEngine.requiredClayFor(rule);
        return new WikiMachineRecipe(
                AveraConstants.MOLD_PRESS_ID,
                "Mold Press",
                List.of(
                        WikiItemStack.of("minecraft:clay_ball", clay),
                        WikiItemStack.of(rule.targetItemId(), 1)),
                List.of(WikiItemStack.of(rule.toBlueprint().moldItemId(), 1)),
                MoldPressEngine.DEFAULT_EU_PER_TICK,
                MoldPressEngine.DEFAULT_DURATION_TICKS,
                "",
                "",
                WikiBlock.ProgressStyle.COMPRESS);
    }

    private static WikiMachineRecipe toFabricatorWikiRecipe(FabricatorRecipe recipe) {
        var inputs = new ArrayList<WikiItemStack>();
        for (FabricatorIngredient ing : recipe.inputs()) {
            inputs.add(WikiItemStack.of(ing.itemId(), ing.count()));
        }
        boolean caster = AveraConstants.MANA_CASTER_PATH.equals(recipe.machine());
        return new WikiMachineRecipe(
                caster ? AveraConstants.MANA_CASTER_ID : AveraConstants.MANA_ASSEMBLER_ID,
                caster ? "Mana Caster" : "Mana Assembler",
                inputs,
                List.of(WikiItemStack.of(recipe.outputItemId(), recipe.outputCount())),
                recipe.energyPerTick(),
                recipe.durationTicks(),
                formatManaPair(recipe.inorganicMb(), recipe.organicMb()),
                "",
                caster ? WikiBlock.ProgressStyle.SMELT : WikiBlock.ProgressStyle.ARROW);
    }

    private static WikiMachineRecipe bombMakerWikiRecipe() {
        return new WikiMachineRecipe(
                AveraConstants.MANA_BOMB_MAKER_ID,
                "Mana Bomb Maker",
                List.of(),
                List.of(WikiItemStack.of(AveraConstants.UNSTABLE_MANA_BOMB_ID, 1)),
                ManaBombMakerEngine.BASE_EU_PER_TICK,
                ManaBombMakerEngine.BASE_DURATION_TICKS,
                ManaBombMakerEngine.FLUID_COST_MB + " mB Unstable Mana",
                "",
                WikiBlock.ProgressStyle.COMPRESS);
    }

    private static WikiMachineRecipe toInjectionWikiRecipe(
            com.advera.avera.common.catalog.MheraInjectionRecipe inj) {
        String machineId =
                switch (inj.machine()) {
                    case "macerator" -> "mhera:macerator";
                    case "extractor" -> "mhera:extractor";
                    case "compressor" -> "mhera:compressor";
                    case "centrifuge" -> "mhera:thermal_centrifuge";
                    default -> "mhera:" + inj.machine();
                };
        WikiBlock.ProgressStyle style =
                switch (inj.machine()) {
                    case "macerator" -> WikiBlock.ProgressStyle.MACERATE;
                    case "extractor" -> WikiBlock.ProgressStyle.EXTRACT;
                    case "compressor" -> WikiBlock.ProgressStyle.COMPRESS;
                    default -> WikiBlock.ProgressStyle.ARROW;
                };
        var outputs =
                inj.outputs().stream().map(o -> WikiItemStack.of(o.itemId(), o.count())).toList();
        return new WikiMachineRecipe(
                machineId,
                "Machinera " + inj.machine(),
                List.of(WikiItemStack.of(inj.inputItemId(), inj.inputCount())),
                outputs,
                2,
                300,
                "",
                "",
                style);
    }

    private static String formatManaPair(int inorg, int org) {
        if (inorg > 0 && org > 0) {
            return inorg + " mB Inorganic + " + org + " mB Organic";
        }
        if (inorg > 0) {
            return inorg + " mB Inorganic Mana";
        }
        if (org > 0) {
            return org + " mB Organic Mana";
        }
        return "";
    }
}

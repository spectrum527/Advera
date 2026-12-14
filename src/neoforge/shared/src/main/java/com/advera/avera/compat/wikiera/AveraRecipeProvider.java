package com.advera.avera.compat.wikiera;

import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.quench.QuenchCost;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.platform.AveraPlatform;
import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Wikiera {@link EraRecipeProvider} Java SPI exposing Advera's pruned machine recipes (Mana
 * Converters, Mana Fluid Generator, Mold Press, Mana Caster, Mana Assembler, Mana Bomb Maker, and
 * Machinera injections).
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

        // 3. Mana Bomb Maker (dynamic registry)
        for (BombMakerRecipe bomb : BombMakerRecipeRegistry.all()) {
            if (bomb.outputItemId().equalsIgnoreCase(norm)) {
                results.add(toBombMakerWikiRecipe(bomb));
            }
        }

        // 4. Machinera Injections
        for (var inj : AveraExternalRecipes.catalog().mheraInjections()) {
            boolean produces =
                    inj.outputs().stream().anyMatch(o -> o.itemId().equalsIgnoreCase(norm));
            if (produces) {
                results.add(toInjectionWikiRecipe(inj));
            }
        }

        // 5. Mana Quencher (by machine ID or enchantment ID)
        for (QuenchRecipe qr : QuenchRecipeRegistry.all()) {
            if (AveraConstants.MANA_QUENCHER_ID.equalsIgnoreCase(norm)
                    || qr.enchantmentId().equalsIgnoreCase(norm)) {
                appendQuenchRecipes(results, qr, "minecraft:diamond_sword");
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

        // 2. Mana Fluid Generator (matching fluid ID or named cell)
        String fluidId = AveraExternalRecipes.fluidForNamedCell(norm);
        String lookupFluid = fluidId != null ? fluidId : norm;
        for (ManaGeneratorFuel fuel : ManaFuelRegistry.all()) {
            if (fuel.usesFluid(lookupFluid)) {
                results.add(toGeneratorFuelWikiRecipe(fuel));
            }
        }

        // 3. Mold Press (template)
        var moldOpt = AveraExternalRecipes.catalog().findMoldRule(norm);
        if (moldOpt.isPresent()) {
            results.add(toMoldWikiRecipe(moldOpt.get()));
        }

        // 4. Fabricators
        for (FabricatorRecipe recipe : AveraExternalRecipes.catalog().fabricatorRecipes()) {
            boolean uses =
                    recipe.inputs().stream().anyMatch(i -> i.itemId().equalsIgnoreCase(norm))
                            || (recipe.requiresMold()
                                    && norm.equalsIgnoreCase(recipe.moldTarget()));
            if (uses) {
                results.add(toFabricatorWikiRecipe(recipe));
            }
        }

        // 5. Machinera Injections
        for (var inj : AveraExternalRecipes.catalog().mheraInjections()) {
            if (inj.inputItemId().equalsIgnoreCase(norm)) {
                results.add(toInjectionWikiRecipe(inj));
            }
        }

        // 6. Mana Bomb Maker (matching fluid ID or named cell)
        for (BombMakerRecipe bomb : BombMakerRecipeRegistry.all()) {
            if (bomb.fluidId().equalsIgnoreCase(lookupFluid)) {
                results.add(toBombMakerWikiRecipe(bomb));
            }
        }

        // 7. Mana Quencher (eligible quench weapons, mana cells/fluids, or quencher machine)
        var probeStack = AveraPlatform.itemStack(norm, 1);
        boolean isQuenchWeapon =
                !probeStack.isEmpty()
                        && AveraPlatform.hasItemTag(probeStack, "#avera:enchantable/quench_weapon");
        boolean isQuenchFluid =
                AveraConstants.INORGANIC_MANA_ID.equalsIgnoreCase(lookupFluid)
                        || AveraConstants.ORGANIC_MANA_ID.equalsIgnoreCase(lookupFluid)
                        || AveraConstants.MANA_QUENCHER_ID.equalsIgnoreCase(norm);
        if (isQuenchWeapon || isQuenchFluid) {
            String weaponId = isQuenchWeapon ? norm : "minecraft:diamond_sword";
            for (QuenchRecipe qr : QuenchRecipeRegistry.all()) {
                appendQuenchRecipes(results, qr, weaponId);
            }
        }

        return results;
    }

    private static WikiMachineRecipe toConversionWikiRecipe(ConversionInput conv) {
        String outFluid = formatFluidList(conv.solarFluidOutputs());
        return new WikiMachineRecipe(
                AveraConstants.SOLAR_MANA_CONVERTER_ID,
                "Solar / Thermal Mana Converter",
                List.of(WikiItemStack.of(conv.itemId(), conv.inputCount())),
                List.of(),
                0,
                conv.baseTicks(),
                "",
                outFluid,
                WikiBlock.ProgressStyle.EXTRACT,
                "HU");
    }

    private static WikiMachineRecipe toGeneratorFuelWikiRecipe(ManaGeneratorFuel fuel) {
        String inFluid =
                fuel.isDualFluid()
                        ? fuel.rateA()
                                + " mB/t "
                                + fuel.fluidA()
                                + " + "
                                + fuel.rateB()
                                + " mB/t "
                                + fuel.fluidB()
                        : fuel.rateA() + " mB/t " + fuel.fluidA();
        return new WikiMachineRecipe(
                AveraConstants.MANA_FLUID_GENERATOR_ID,
                "Mana Fluid Generator",
                List.of(),
                List.of(),
                fuel.fePerTick(),
                1,
                inFluid,
                fuel.fePerTick() + " FE/t",
                WikiBlock.ProgressStyle.ARROW,
                "FE");
    }

    private static WikiMachineRecipe toMoldWikiRecipe(MoldRule rule) {
        int consumableCount = MoldPressEngine.requiredClayFor(rule);
        return new WikiMachineRecipe(
                AveraConstants.MOLD_PRESS_ID,
                "Mold Press",
                List.of(
                        WikiItemStack.of(rule.effectiveConsumableItemId(), consumableCount),
                        WikiItemStack.of(rule.targetItemId(), 1)),
                List.of(WikiItemStack.of(rule.toBlueprint().moldItemId(), 1)),
                rule.effectiveFePerTick(),
                rule.effectiveDurationTicks(),
                "",
                "",
                WikiBlock.ProgressStyle.COMPRESS,
                "FE");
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
                formatFluidList(recipe.effectiveFluidInputs()),
                "",
                caster ? WikiBlock.ProgressStyle.SMELT : WikiBlock.ProgressStyle.ARROW,
                "FE");
    }

    private static WikiMachineRecipe toBombMakerWikiRecipe(BombMakerRecipe recipe) {
        return new WikiMachineRecipe(
                AveraConstants.MANA_BOMB_MAKER_ID,
                "Mana Bomb Maker",
                List.of(),
                List.of(WikiItemStack.of(recipe.outputItemId(), recipe.outputCount())),
                recipe.fePerTick(),
                recipe.durationTicks(),
                recipe.fluidMb() + " mB " + friendlyFluidName(recipe.fluidId()),
                "",
                WikiBlock.ProgressStyle.COMPRESS,
                "FE");
    }

    private static void appendQuenchRecipes(
            List<WikiMachineRecipe> out, QuenchRecipe recipe, String weaponItemId) {
        for (int lvl = 1; lvl <= recipe.maxLevel(); lvl++) {
            var costOpt = recipe.costForTargetLevel(lvl);
            if (costOpt.isEmpty()) {
                continue;
            }
            QuenchCost cost = costOpt.get();
            var fluids = new ArrayList<FluidAmount>(2);
            if (cost.inorganicMb() > 0) {
                fluids.add(new FluidAmount(AveraConstants.INORGANIC_MANA_ID, cost.inorganicMb()));
            }
            if (cost.organicMb() > 0) {
                fluids.add(new FluidAmount(AveraConstants.ORGANIC_MANA_ID, cost.organicMb()));
            }
            int fePerTick = cost.totalFe() / Math.max(1, cost.durationTicks());
            out.add(
                    new WikiMachineRecipe(
                            AveraConstants.MANA_QUENCHER_ID,
                            "Mana Quencher",
                            List.of(WikiItemStack.of(weaponItemId, 1)),
                            List.of(WikiItemStack.of(weaponItemId, 1)),
                            fePerTick,
                            cost.durationTicks(),
                            formatFluidList(fluids),
                            recipe.enchantmentId() + " Lv." + lvl,
                            WikiBlock.ProgressStyle.ARROW,
                            "FE"));
        }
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
                inj.machine().equals("centrifuge") ? 192 : 8,
                inj.machine().equals("centrifuge") ? 500 : 300,
                "",
                "",
                style,
                "FE");
    }

    private static String formatFluidList(List<FluidAmount> fluids) {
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
        return fluidId;
    }
}

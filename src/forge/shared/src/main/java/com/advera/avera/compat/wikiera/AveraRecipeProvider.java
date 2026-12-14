package com.advera.avera.compat.wikiera;

import com.advera.avera.bridge.AveraBridgePlatform;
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
import com.advera.avera.common.quench.QuenchCost;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.data.AveraCatalogManager;
import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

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
        String norm = itemId.trim();
        List<WikiMachineRecipe> out = new ArrayList<>();
        for (WikiMachineRecipe recipe : allRecipes()) {
            if (recipe.produces(norm)) {
                out.add(recipe);
            }
        }
        for (QuenchRecipe qr : QuenchRecipeRegistry.all()) {
            if (AveraConstants.MANA_QUENCHER_ID.equalsIgnoreCase(norm)
                    || qr.enchantmentId().equalsIgnoreCase(norm)) {
                appendQuenchRecipes(out, qr, "minecraft:diamond_sword");
            }
        }
        return out;
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForInput(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return List.of();
        }
        String norm = itemId.trim();
        List<WikiMachineRecipe> out = new ArrayList<>();
        for (WikiMachineRecipe recipe : allRecipes()) {
            if (recipe.consumes(norm)) {
                out.add(recipe);
            }
        }
        String lookupFluid = fluidForNamedCell(norm);
        if (lookupFluid == null) {
            lookupFluid = norm;
        }
        for (ManaGeneratorFuel fuel : ManaFuelRegistry.all()) {
            if (fuel.usesFluid(lookupFluid)) {
                out.add(toGeneratorFuelWikiRecipe(fuel));
            }
        }
        for (BombMakerRecipe bomb : BombMakerRecipeRegistry.all()) {
            if (bomb.fluidId().equalsIgnoreCase(lookupFluid)) {
                out.add(toBombMakerWikiRecipe(bomb));
            }
        }
        Item probeItem = AveraBridgePlatform.findItem(norm);
        boolean isQuenchWeapon =
                probeItem != null
                        && new ItemStack(probeItem).is(AveraBridgePlatform.QUENCH_WEAPON_TAG);
        boolean isQuenchFluid =
                AveraConstants.INORGANIC_MANA_ID.equalsIgnoreCase(lookupFluid)
                        || AveraConstants.ORGANIC_MANA_ID.equalsIgnoreCase(lookupFluid)
                        || AveraConstants.MANA_QUENCHER_ID.equalsIgnoreCase(norm);
        if (isQuenchWeapon || isQuenchFluid) {
            String weaponId = isQuenchWeapon ? norm : "minecraft:diamond_sword";
            for (QuenchRecipe qr : QuenchRecipeRegistry.all()) {
                appendQuenchRecipes(out, qr, weaponId);
            }
        }
        return out;
    }

    private static String fluidForNamedCell(String itemId) {
        for (var fluid : AveraConstants.ALL_FLUIDS) {
            if (fluid.cellId().equalsIgnoreCase(itemId)
                    || fluid.bucketId().equalsIgnoreCase(itemId)) {
                return fluid.id();
            }
        }
        return null;
    }

    private static WikiMachineRecipe toGeneratorFuelWikiRecipe(ManaGeneratorFuel fuel) {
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
        return new WikiMachineRecipe(
                AveraConstants.MANA_FLUID_GENERATOR_ID,
                "Mana Fluid Generator",
                List.of(),
                List.of(),
                fuel.fePerTick(),
                1,
                fluidIn,
                fuel.fePerTick() + " FE/t",
                WikiBlock.ProgressStyle.SMELT,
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
            List<FluidAmount> fluids = new ArrayList<>(2);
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
                            formatFluids(fluids),
                            recipe.enchantmentId() + " Lv." + lvl,
                            WikiBlock.ProgressStyle.ARROW,
                            "FE"));
        }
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
                            WikiBlock.ProgressStyle.EXTRACT,
                            "HU"));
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
                            fuel.fePerTick(),
                            1,
                            fluidIn,
                            fuel.fePerTick() + " FE/t",
                            WikiBlock.ProgressStyle.SMELT,
                            "FE"));
        }

        for (MoldRule rule : catalog.moldRules().values()) {
            String moldItem = rule.toBlueprint().moldItemId();
            int fe = rule.fePerTick() > 0 ? rule.fePerTick() : MoldPressEngine.DEFAULT_FE_PER_TICK;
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
                            fe,
                            ticks,
                            "",
                            "",
                            WikiBlock.ProgressStyle.COMPRESS,
                            "FE"));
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
                            caster ? WikiBlock.ProgressStyle.SMELT : WikiBlock.ProgressStyle.ARROW,
                            "FE"));
        }

        for (BombMakerRecipe recipe : BombMakerRecipeRegistry.all()) {
            list.add(
                    new WikiMachineRecipe(
                            AveraConstants.MANA_BOMB_MAKER_ID,
                            "Mana Bomb Maker",
                            List.of(),
                            List.of(WikiItemStack.of(recipe.outputItemId(), recipe.outputCount())),
                            recipe.fePerTick(),
                            recipe.durationTicks(),
                            recipe.fluidMb() + " mB " + friendlyFluidName(recipe.fluidId()),
                            "",
                            WikiBlock.ProgressStyle.COMPRESS,
                            "FE"));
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
                            inj.machine().equals("centrifuge") ? 192 : 8,
                            inj.machine().equals("centrifuge") ? 500 : 300,
                            "",
                            "",
                            style,
                            "FE"));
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

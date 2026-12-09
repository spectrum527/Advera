package com.advera.avera.compat;

import com.advera.avera.AveraRegistries;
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
import com.advera.avera.fluid.AveraFluids;
import com.advera.avera.item.MoldItem;
import com.advera.avera.platform.AveraPlatform;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** Shared recipe DTO builders for JEI and EMI reading live pruned {@link AveraExternalRecipes}. */
public final class AveraCompatRecipes {

    private AveraCompatRecipes() {}

    public record FluidRequirement(Fluid fluid, int amountMb) {}

    public record ConversionEntry(
            String id,
            List<ItemStack> inputs,
            List<FluidRequirement> solarFluids,
            List<FluidRequirement> thermalFluids,
            int tier,
            int baseTicks) {}

    public record GeneratorFuelEntry(
            String id,
            Fluid fluidA,
            int rateA,
            Fluid fluidB,
            int rateB,
            int euPerTick,
            String displayKey) {
        public boolean isDual() {
            return fluidB != null && fluidB != Fluids.EMPTY && rateB > 0;
        }
    }

    public record MoldEntry(
            String id, ItemStack clay, ItemStack template, ItemStack moldOutput, boolean fragile) {}

    public record FabricatorEntry(
            String id,
            String machine,
            ItemStack mold,
            List<List<ItemStack>> inputSlots,
            int inorganicMb,
            int organicMb,
            List<FluidRequirement> fluidInputs,
            int euPerTick,
            int durationTicks,
            ItemStack output) {}

    public record BombEntry(
            String id,
            Fluid fluid,
            int fluidMb,
            int euPerTick,
            int durationTicks,
            ItemStack output) {}

    public record QuenchEntry(
            String id,
            String enchantmentId,
            String displayNameKey,
            int level,
            List<ItemStack> eligibleWeapons,
            int inorganicMb,
            int organicMb,
            int totalEu,
            int durationTicks) {}

    public static List<ConversionEntry> conversionEntries() {
        var result = new ArrayList<ConversionEntry>();
        int idx = 0;
        for (ConversionInput conv : AveraExternalRecipes.catalog().allManaConversions()) {
            List<ItemStack> stacks = resolveIngredientStacks(conv.itemId(), conv.inputCount());
            if (stacks.isEmpty()) continue;
            var solarFluids = resolveFluidRequirements(conv.solarFluidOutputs());
            if (solarFluids.isEmpty()) continue;
            var thermalFluids = resolveFluidRequirements(conv.thermalFluidOutputs());
            result.add(
                    new ConversionEntry(
                            "conv_" + (idx++),
                            stacks,
                            solarFluids,
                            thermalFluids.isEmpty() ? solarFluids : thermalFluids,
                            conv.tier(),
                            conv.baseTicks()));
        }
        return result;
    }

    private static List<FluidRequirement> resolveFluidRequirements(List<FluidAmount> amounts) {
        if (amounts == null || amounts.isEmpty()) {
            return List.of();
        }
        var list = new ArrayList<FluidRequirement>(amounts.size());
        for (FluidAmount fa : amounts) {
            Fluid fl = AveraPlatform.findFluid(fa.fluidId());
            if (fl != Fluids.EMPTY && fa.amountMb() > 0) {
                list.add(new FluidRequirement(fl, fa.amountMb()));
            }
        }
        return List.copyOf(list);
    }

    public static List<GeneratorFuelEntry> generatorFuelEntries() {
        var result = new ArrayList<GeneratorFuelEntry>();
        for (ManaGeneratorFuel fuel : ManaFuelRegistry.all()) {
            Fluid fA = AveraPlatform.findFluid(fuel.fluidA());
            if (fA == Fluids.EMPTY) {
                continue;
            }
            Fluid fB = Fluids.EMPTY;
            if (fuel.isDualFluid()) {
                fB = AveraPlatform.findFluid(fuel.fluidB());
                if (fB == Fluids.EMPTY) {
                    continue;
                }
            }
            result.add(
                    new GeneratorFuelEntry(
                            fuel.id(),
                            fA,
                            fuel.rateA(),
                            fB,
                            fuel.rateB(),
                            fuel.euPerTick(),
                            fuel.displayKey()));
        }
        return result;
    }

    public static List<MoldEntry> moldEntries() {
        var result = new ArrayList<MoldEntry>();
        int idx = 0;
        for (MoldRule rule : AveraExternalRecipes.catalog().moldRules().values()) {
            ItemStack template = AveraPlatform.itemStack(rule.targetItemId(), 1);
            if (template.isEmpty()) continue;
            int consumableCount = MoldPressEngine.requiredClayFor(rule);
            ItemStack consumable =
                    AveraPlatform.itemStack(rule.effectiveConsumableItemId(), consumableCount);
            if (consumable.isEmpty()) {
                consumable = new ItemStack(Items.CLAY_BALL, consumableCount);
            }
            ItemStack moldOut = MoldItem.createMoldStack(rule.toBlueprint());
            if (moldOut.isEmpty()) continue;
            result.add(
                    new MoldEntry(
                            "mold_" + (idx++),
                            consumable,
                            template,
                            moldOut,
                            rule.toBlueprint().isFragile()));
        }
        return result;
    }

    public static List<FabricatorEntry> fabricatorEntries(String machinePath) {
        var result = new ArrayList<FabricatorEntry>();
        for (FabricatorRecipe recipe :
                AveraExternalRecipes.catalog().fabricatorRecipesFor(machinePath)) {
            ItemStack out = AveraPlatform.itemStack(recipe.outputItemId(), recipe.outputCount());
            if (out.isEmpty()) continue;
            ItemStack moldStack = ItemStack.EMPTY;
            if (recipe.requiresMold()) {
                var ruleOpt = AveraExternalRecipes.catalog().findMoldRule(recipe.moldTarget());
                if (ruleOpt.isPresent()) {
                    moldStack = MoldItem.createMoldStack(ruleOpt.get().toBlueprint());
                }
            }
            var inputSlots = new ArrayList<List<ItemStack>>();
            boolean valid = true;
            for (FabricatorIngredient ing : recipe.inputs()) {
                List<ItemStack> choices = resolveIngredientStacks(ing.itemId(), ing.count());
                if (choices.isEmpty()) {
                    valid = false;
                    break;
                }
                inputSlots.add(choices);
            }
            if (!valid) continue;
            var fluidReqs = new ArrayList<FluidRequirement>();
            for (FluidAmount fa : recipe.effectiveFluidInputs()) {
                Fluid fl = AveraPlatform.findFluid(fa.fluidId());
                if (fl != Fluids.EMPTY && fa.amountMb() > 0) {
                    fluidReqs.add(new FluidRequirement(fl, fa.amountMb()));
                }
            }
            result.add(
                    new FabricatorEntry(
                            recipe.id(),
                            machinePath,
                            moldStack,
                            inputSlots,
                            recipe.inorganicMb(),
                            recipe.organicMb(),
                            List.copyOf(fluidReqs),
                            recipe.energyPerTick(),
                            recipe.durationTicks(),
                            out));
        }
        return result;
    }

    public static List<BombEntry> bombEntries() {
        var result = new ArrayList<BombEntry>();
        for (BombMakerRecipe recipe : BombMakerRecipeRegistry.all()) {
            Fluid fluid = AveraPlatform.findFluid(recipe.fluidId());
            ItemStack out = AveraPlatform.itemStack(recipe.outputItemId(), recipe.outputCount());
            if (fluid == Fluids.EMPTY || out.isEmpty()) {
                continue;
            }
            result.add(
                    new BombEntry(
                            recipe.id(),
                            fluid,
                            recipe.fluidMb(),
                            recipe.euPerTick(),
                            recipe.durationTicks(),
                            out));
        }
        return result;
    }

    public static List<QuenchEntry> quenchEntries() {
        List<ItemStack> weapons = resolveIngredientStacks("#avera:enchantable/quench_weapon", 1);
        if (weapons.isEmpty()) {
            weapons =
                    List.of(
                            new ItemStack(Items.DIAMOND_SWORD),
                            new ItemStack(Items.NETHERITE_SWORD));
        }
        var result = new ArrayList<QuenchEntry>();
        for (QuenchRecipe recipe : QuenchRecipeRegistry.all()) {
            for (int lvl = 1; lvl <= recipe.maxLevel(); lvl++) {
                var costOpt = recipe.costForTargetLevel(lvl);
                if (costOpt.isEmpty()) {
                    continue;
                }
                QuenchCost cost = costOpt.get();
                result.add(
                        new QuenchEntry(
                                recipe.enchantmentId() + "_lv" + lvl,
                                recipe.enchantmentId(),
                                recipe.displayNameKey(),
                                lvl,
                                weapons,
                                cost.inorganicMb(),
                                cost.organicMb(),
                                cost.totalEu(),
                                cost.durationTicks()));
            }
        }
        return result;
    }

    private static List<ItemStack> resolveIngredientStacks(String itemOrTag, int count) {
        if (itemOrTag == null || itemOrTag.isBlank()) {
            return List.of();
        }
        if (itemOrTag.startsWith("#")) {
            var examples = AveraPlatform.resolveTagExamples(itemOrTag);
            var sized = new ArrayList<ItemStack>(examples.size());
            for (ItemStack s : examples) {
                ItemStack copy = s.copy();
                copy.setCount(count);
                sized.add(copy);
            }
            return sized;
        }
        ItemStack stack = AveraPlatform.itemStack(itemOrTag, count);
        return stack.isEmpty() ? List.of() : List.of(stack);
    }

    public static Fluid inorganicFluid() {
        return AveraFluids.INORGANIC_MANA_SOURCE.get();
    }

    public static Fluid organicFluid() {
        return AveraFluids.ORGANIC_MANA_SOURCE.get();
    }

    public static String formatFluidList(List<FluidRequirement> fluids) {
        if (fluids == null || fluids.isEmpty()) {
            return "0 mB";
        }
        return fluids.stream()
                        .map(f -> Integer.toString(f.amountMb()))
                        .collect(Collectors.joining(" / "))
                + " mB";
    }

    public static String formatFluidPair(int inorg, int org) {
        if (inorg > 0 && org > 0) {
            return inorg + " / " + org + " mB";
        }
        if (inorg > 0) {
            return inorg + " mB";
        }
        return org + " mB";
    }

    public static ItemStack machineIcon(String path) {
        return switch (path) {
            case AveraConstants.MANA_FLUID_GENERATOR_PATH ->
                    new ItemStack(AveraRegistries.MANA_FLUID_GENERATOR.get());
            case AveraConstants.MANA_CASTER_PATH ->
                    new ItemStack(AveraRegistries.MANA_CASTER.get());
            case AveraConstants.MANA_ASSEMBLER_PATH ->
                    new ItemStack(AveraRegistries.MANA_ASSEMBLER.get());
            case AveraConstants.MOLD_PRESS_PATH -> new ItemStack(AveraRegistries.MOLD_PRESS.get());
            case AveraConstants.MANA_QUENCHER_PATH ->
                    new ItemStack(AveraRegistries.MANA_QUENCHER.get());
            case AveraConstants.MANA_BOMB_MAKER_PATH ->
                    new ItemStack(AveraRegistries.MANA_BOMB_MAKER.get());
            default -> new ItemStack(AveraRegistries.SOLAR_MANA_CONVERTER.get());
        };
    }
}

package com.advera.avera.compat;

import com.advera.avera.AveraRegistries;
import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.fluid.AveraFluids;
import com.advera.avera.item.MoldItem;
import com.advera.avera.platform.AveraPlatform;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;

/** Shared recipe DTO builders for JEI and EMI reading live pruned {@link AveraExternalRecipes}. */
public final class AveraCompatRecipes {

    private AveraCompatRecipes() {}

    public record ConversionEntry(
            String id,
            List<ItemStack> inputs,
            int inorganicSolarMb,
            int organicSolarMb,
            int inorganicThermalMb,
            int organicThermalMb,
            int tier,
            int baseTicks) {}

    public record MoldEntry(
            String id, ItemStack clay, ItemStack template, ItemStack moldOutput, boolean fragile) {}

    public record FabricatorEntry(
            String id,
            String machine,
            ItemStack mold,
            List<List<ItemStack>> inputSlots,
            int inorganicMb,
            int organicMb,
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

    public static List<ConversionEntry> conversionEntries() {
        var result = new ArrayList<ConversionEntry>();
        int idx = 0;
        for (ConversionInput conv : AveraExternalRecipes.catalog().allManaConversions()) {
            List<ItemStack> stacks = resolveIngredientStacks(conv.itemId(), conv.inputCount());
            if (stacks.isEmpty()) continue;
            var solar = conv.solarOutput();
            var thermal = conv.thermalOutput();
            result.add(
                    new ConversionEntry(
                            "conv_" + (idx++),
                            stacks,
                            solar.inorganicMb(),
                            solar.organicMb(),
                            thermal.inorganicMb(),
                            thermal.organicMb(),
                            conv.tier(),
                            conv.baseTicks()));
        }
        return result;
    }

    public static List<MoldEntry> moldEntries() {
        var result = new ArrayList<MoldEntry>();
        int idx = 0;
        for (MoldRule rule : AveraExternalRecipes.catalog().moldRules().values()) {
            ItemStack template = AveraPlatform.itemStack(rule.targetItemId(), 1);
            if (template.isEmpty()) continue;
            int clayCount = MoldPressEngine.requiredClayFor(rule);
            ItemStack moldOut = MoldItem.createMoldStack(rule.toBlueprint());
            if (moldOut.isEmpty()) continue;
            result.add(
                    new MoldEntry(
                            "mold_" + (idx++),
                            new ItemStack(Items.CLAY_BALL, clayCount),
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
            result.add(
                    new FabricatorEntry(
                            recipe.id(),
                            machinePath,
                            moldStack,
                            inputSlots,
                            recipe.inorganicMb(),
                            recipe.organicMb(),
                            recipe.energyPerTick(),
                            recipe.durationTicks(),
                            out));
        }
        return result;
    }

    public static List<BombEntry> bombEntries() {
        return List.of(
                new BombEntry(
                        "avera:unstable_mana_bomb",
                        AveraFluids.UNSTABLE_MANA_SOURCE.get(),
                        ManaBombMakerEngine.FLUID_COST_MB,
                        ManaBombMakerEngine.BASE_EU_PER_TICK,
                        ManaBombMakerEngine.BASE_DURATION_TICKS,
                        new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get(), 1)));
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
            case AveraConstants.MANA_CASTER_PATH ->
                    new ItemStack(AveraRegistries.MANA_CASTER.get());
            case AveraConstants.MANA_ASSEMBLER_PATH ->
                    new ItemStack(AveraRegistries.MANA_ASSEMBLER.get());
            case AveraConstants.MOLD_PRESS_PATH -> new ItemStack(AveraRegistries.MOLD_PRESS.get());
            case AveraConstants.MANA_BOMB_MAKER_PATH ->
                    new ItemStack(AveraRegistries.MANA_BOMB_MAKER.get());
            default -> new ItemStack(AveraRegistries.SOLAR_MANA_CONVERTER.get());
        };
    }
}

package com.advera.avera.compat.emi;

import com.advera.avera.bridge.AveraBridgePlatform;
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
import com.advera.avera.data.AveraCatalogManager;
import com.advera.avera.item.MoldItem;
import com.advera.avera.registry.AveraRegistries;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** Optional EMI plugin for Advera on Forge 1.19.2. */
@EmiEntrypoint
public final class AveraEmiPlugin implements EmiPlugin {

    @Override
    public void register(EmiRegistry registry) {
        EmiRecipeCategory convCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mana_conversion"),
                        EmiStack.of(AveraRegistries.THERMAL_MANA_CONVERTER_ITEM.get()));
        EmiRecipeCategory genCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mana_fluid_generator"),
                        EmiStack.of(AveraRegistries.MANA_FLUID_GENERATOR_ITEM.get()));
        EmiRecipeCategory moldCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mold_press"),
                        EmiStack.of(AveraRegistries.MOLD_PRESS_ITEM.get()));
        EmiRecipeCategory casterCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mana_caster"),
                        EmiStack.of(AveraRegistries.MANA_CASTER_ITEM.get()));
        EmiRecipeCategory assemblerCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mana_assembler"),
                        EmiStack.of(AveraRegistries.MANA_ASSEMBLER_ITEM.get()));
        EmiRecipeCategory bombCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mana_bomb_maker"),
                        EmiStack.of(AveraRegistries.MANA_BOMB_MAKER_ITEM.get()));
        EmiRecipeCategory quenchCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mana_quencher"),
                        EmiStack.of(AveraRegistries.MANA_QUENCHER_ITEM.get()));

        registry.addCategory(convCat);
        registry.addWorkstation(
                convCat, EmiStack.of(AveraRegistries.SOLAR_MANA_CONVERTER_ITEM.get()));
        registry.addWorkstation(
                convCat, EmiStack.of(AveraRegistries.THERMAL_MANA_CONVERTER_ITEM.get()));

        registry.addCategory(genCat);
        registry.addWorkstation(
                genCat, EmiStack.of(AveraRegistries.MANA_FLUID_GENERATOR_ITEM.get()));

        registry.addCategory(moldCat);
        registry.addWorkstation(moldCat, EmiStack.of(AveraRegistries.MOLD_PRESS_ITEM.get()));

        registry.addCategory(casterCat);
        registry.addWorkstation(casterCat, EmiStack.of(AveraRegistries.MANA_CASTER_ITEM.get()));

        registry.addCategory(assemblerCat);
        registry.addWorkstation(
                assemblerCat, EmiStack.of(AveraRegistries.MANA_ASSEMBLER_ITEM.get()));

        registry.addCategory(bombCat);
        registry.addWorkstation(bombCat, EmiStack.of(AveraRegistries.MANA_BOMB_MAKER_ITEM.get()));

        registry.addCategory(quenchCat);
        registry.addWorkstation(quenchCat, EmiStack.of(AveraRegistries.MANA_QUENCHER_ITEM.get()));

        var catalog = AveraCatalogManager.catalog();
        int idx = 0;
        for (ConversionInput conv : catalog.allManaConversions()) {
            List<ItemStack> stacks =
                    AveraBridgePlatform.resolveItemOrTagStacks(conv.itemId(), conv.inputCount());
            if (!stacks.isEmpty()) {
                registry.addRecipe(
                        new ConversionEmiRecipe(
                                convCat,
                                AveraBridgePlatform.rl("emi/mana_conversion/" + (idx++)),
                                toIngredient(stacks),
                                conv));
            }
        }

        idx = 0;
        for (ManaGeneratorFuel fuel : ManaFuelRegistry.all()) {
            Fluid fA = AveraBridgePlatform.findFluid(fuel.fluidA());
            if (fA != Fluids.EMPTY) {
                registry.addRecipe(
                        new GeneratorFuelEmiRecipe(
                                genCat,
                                AveraBridgePlatform.rl("emi/mana_fluid_generator/" + (idx++)),
                                fuel));
            }
        }

        idx = 0;
        for (MoldRule rule : catalog.moldRules().values()) {
            Item target = AveraBridgePlatform.findItem(rule.targetItemId());
            if (target != null) {
                registry.addRecipe(
                        new MoldPressEmiRecipe(
                                moldCat,
                                AveraBridgePlatform.rl("emi/mold_press/" + (idx++)),
                                rule,
                                target));
            }
        }

        idx = 0;
        for (FabricatorRecipe recipe : catalog.fabricatorRecipes()) {
            EmiRecipeCategory cat =
                    AveraConstants.MANA_CASTER_PATH.equals(recipe.machine())
                            ? casterCat
                            : assemblerCat;
            Item outItem = AveraBridgePlatform.findItem(recipe.outputItemId());
            if (outItem != null) {
                registry.addRecipe(
                        new FabricatorEmiRecipe(
                                cat,
                                AveraBridgePlatform.rl("emi/fabricator/" + (idx++)),
                                recipe,
                                outItem));
            }
        }

        idx = 0;
        for (BombMakerRecipe recipe : BombMakerRecipeRegistry.all()) {
            Fluid fluid = AveraBridgePlatform.findFluid(recipe.fluidId());
            Item outItem = AveraBridgePlatform.findItem(recipe.outputItemId());
            if (fluid != Fluids.EMPTY && outItem != null) {
                registry.addRecipe(
                        new BombEmiRecipe(
                                bombCat,
                                AveraBridgePlatform.rl("emi/mana_bomb_maker/" + (idx++)),
                                recipe,
                                fluid,
                                outItem));
            }
        }

        List<ItemStack> quenchWeapons =
                AveraBridgePlatform.allItemsInTag("#avera:enchantable/quench_weapon", 1);
        if (quenchWeapons.isEmpty()) {
            quenchWeapons =
                    List.of(
                            new ItemStack(Items.DIAMOND_SWORD),
                            new ItemStack(Items.NETHERITE_SWORD));
        }
        EmiIngredient weaponIngredient = toIngredient(quenchWeapons);
        idx = 0;
        for (QuenchRecipe qr : QuenchRecipeRegistry.all()) {
            for (int lvl = 1; lvl <= qr.maxLevel(); lvl++) {
                var costOpt = qr.costForTargetLevel(lvl);
                if (costOpt.isEmpty()) {
                    continue;
                }
                registry.addRecipe(
                        new QuenchEmiRecipe(
                                quenchCat,
                                AveraBridgePlatform.rl("emi/mana_quencher/" + (idx++)),
                                qr,
                                lvl,
                                costOpt.get(),
                                weaponIngredient,
                                quenchWeapons.get(0)));
            }
        }
    }

    private static EmiIngredient toIngredient(List<ItemStack> stacks) {
        if (stacks.size() == 1) {
            return EmiStack.of(stacks.get(0));
        }
        return EmiIngredient.of(Ingredient.of(stacks.toArray(ItemStack[]::new)));
    }

    private static final class ConversionEmiRecipe extends BasicEmiRecipe {
        private final ConversionInput conv;

        ConversionEmiRecipe(
                EmiRecipeCategory cat,
                ResourceLocation id,
                EmiIngredient input,
                ConversionInput conv) {
            super(cat, id, 150, 38);
            this.conv = conv;
            this.inputs.add(input);
            for (FluidAmount fa : conv.solarFluidOutputs()) {
                Fluid fluid = AveraBridgePlatform.findFluid(fa.fluidId());
                if (fluid != Fluids.EMPTY) {
                    this.outputs.add(EmiStack.of(fluid, fa.amountMb()));
                }
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 8, 10);
            widgets.addText(Component.literal("T" + conv.tier()), 36, 15, 0xFF334455, false);
            int x = 104;
            for (EmiStack out : outputs) {
                widgets.addSlot(out, x, 10).recipeContext(this);
                x += 20;
            }
        }
    }

    private static final class GeneratorFuelEmiRecipe extends BasicEmiRecipe {
        private final int euPerTick;

        GeneratorFuelEmiRecipe(EmiRecipeCategory cat, ResourceLocation id, ManaGeneratorFuel fuel) {
            super(cat, id, 146, 38);
            this.euPerTick = fuel.euPerTick();
            Fluid fA = AveraBridgePlatform.findFluid(fuel.fluidA());
            if (fA != Fluids.EMPTY) {
                this.inputs.add(EmiStack.of(fA, fuel.rateA()));
            }
            if (fuel.isDualFluid()) {
                Fluid fB = AveraBridgePlatform.findFluid(fuel.fluidB());
                if (fB != Fluids.EMPTY) {
                    this.inputs.add(EmiStack.of(fB, fuel.rateB()));
                }
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int x = 8;
            for (EmiIngredient in : inputs) {
                widgets.addSlot(in, x, 10);
                x += 22;
            }
            widgets.addText(Component.literal(euPerTick + " EU/t"), 58, 15, 0xFF334455, false);
        }
    }

    private static final class MoldPressEmiRecipe extends BasicEmiRecipe {
        MoldPressEmiRecipe(EmiRecipeCategory cat, ResourceLocation id, MoldRule rule, Item target) {
            super(cat, id, 146, 38);
            Item consumable = AveraBridgePlatform.findItem(rule.effectiveConsumableItemId());
            if (consumable == null) {
                consumable = Items.CLAY_BALL;
            }
            this.inputs.add(
                    EmiStack.of(new ItemStack(consumable, MoldPressEngine.requiredClayFor(rule))));
            this.catalysts.add(EmiStack.of(target));
            this.outputs.add(EmiStack.of(MoldItem.createStack(rule.toBlueprint())));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 8, 10);
            widgets.addSlot(catalysts.get(0), 30, 10).catalyst(true);
            widgets.addSlot(outputs.get(0), 118, 10).recipeContext(this);
        }
    }

    private static final class FabricatorEmiRecipe extends BasicEmiRecipe {
        private final int totalEu;

        FabricatorEmiRecipe(
                EmiRecipeCategory cat, ResourceLocation id, FabricatorRecipe recipe, Item outItem) {
            super(cat, id, 160, 44);
            this.totalEu = recipe.totalEu();
            for (FabricatorIngredient ing : recipe.inputs()) {
                List<ItemStack> stacks =
                        AveraBridgePlatform.resolveItemOrTagStacks(ing.itemId(), ing.count());
                if (!stacks.isEmpty()) {
                    this.inputs.add(toIngredient(stacks));
                }
            }
            for (FluidAmount fa : recipe.effectiveFluidInputs()) {
                Fluid fluid = AveraBridgePlatform.findFluid(fa.fluidId());
                if (fluid != Fluids.EMPTY) {
                    this.inputs.add(EmiStack.of(fluid, fa.amountMb()));
                }
            }
            this.outputs.add(EmiStack.of(new ItemStack(outItem, recipe.outputCount())));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int x = 6;
            for (EmiIngredient in : inputs) {
                widgets.addSlot(in, x, 14);
                x += 19;
            }
            widgets.addText(Component.literal(totalEu + " EU"), 6, 2, 0xFF334455, false);
            widgets.addSlot(outputs.get(0), 134, 14).recipeContext(this);
        }
    }

    private static final class BombEmiRecipe extends BasicEmiRecipe {
        private final int totalEu;

        BombEmiRecipe(
                EmiRecipeCategory cat,
                ResourceLocation id,
                BombMakerRecipe recipe,
                Fluid fluid,
                Item outItem) {
            super(cat, id, 136, 36);
            this.totalEu = recipe.totalEu();
            this.inputs.add(EmiStack.of(fluid, recipe.fluidMb()));
            this.outputs.add(EmiStack.of(new ItemStack(outItem, recipe.outputCount())));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 10, 9);
            widgets.addText(Component.literal(totalEu + " EU"), 40, 14, 0xFF334455, false);
            widgets.addSlot(outputs.get(0), 108, 9).recipeContext(this);
        }
    }

    private static final class QuenchEmiRecipe extends BasicEmiRecipe {
        private final QuenchRecipe recipe;
        private final int level;
        private final QuenchCost cost;
        private final EmiIngredient weaponIngredient;

        QuenchEmiRecipe(
                EmiRecipeCategory cat,
                ResourceLocation id,
                QuenchRecipe recipe,
                int level,
                QuenchCost cost,
                EmiIngredient weaponIngredient,
                ItemStack representativeOutput) {
            super(cat, id, 168, 52);
            this.recipe = recipe;
            this.level = level;
            this.cost = cost;
            this.weaponIngredient = weaponIngredient;
            this.inputs.add(weaponIngredient);
            if (cost.inorganicMb() > 0) {
                Fluid f = AveraBridgePlatform.findFluid(AveraConstants.INORGANIC_MANA_ID);
                if (f != Fluids.EMPTY) {
                    this.inputs.add(EmiStack.of(f, cost.inorganicMb()));
                }
            }
            if (cost.organicMb() > 0) {
                Fluid f = AveraBridgePlatform.findFluid(AveraConstants.ORGANIC_MANA_ID);
                if (f != Fluids.EMPTY) {
                    this.inputs.add(EmiStack.of(f, cost.organicMb()));
                }
            }
            this.outputs.add(EmiStack.of(representativeOutput));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int x = 6;
            for (EmiIngredient in : inputs) {
                widgets.addSlot(in, x, 6);
                x += 20;
            }
            widgets.addSlot(weaponIngredient, 134, 6).recipeContext(this);
            Component label =
                    Component.translatable(recipe.displayNameKey())
                            .append(Component.literal(" "))
                            .append(Component.translatable("jei.avera.quench.level", level));
            widgets.addText(label, 6, 28, 0xFF3A1E7A, false);
            widgets.addText(
                    Component.literal(cost.totalEu() + " EU | " + cost.durationTicks() + "t"),
                    6,
                    40,
                    0xFF334455,
                    false);
        }
    }
}

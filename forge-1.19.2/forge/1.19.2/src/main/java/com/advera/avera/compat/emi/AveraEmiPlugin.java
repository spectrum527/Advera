package com.advera.avera.compat.emi;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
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

/** Optional EMI plugin for Advera on Forge 1.19.2. */
@EmiEntrypoint
public final class AveraEmiPlugin implements EmiPlugin {

    @Override
    public void register(EmiRegistry registry) {
        EmiRecipeCategory convCat =
                new EmiRecipeCategory(
                        AveraBridgePlatform.rl("mana_conversion"),
                        EmiStack.of(AveraRegistries.THERMAL_MANA_CONVERTER_ITEM.get()));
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

        registry.addCategory(convCat);
        registry.addWorkstation(
                convCat, EmiStack.of(AveraRegistries.SOLAR_MANA_CONVERTER_ITEM.get()));
        registry.addWorkstation(
                convCat, EmiStack.of(AveraRegistries.THERMAL_MANA_CONVERTER_ITEM.get()));

        registry.addCategory(moldCat);
        registry.addWorkstation(moldCat, EmiStack.of(AveraRegistries.MOLD_PRESS_ITEM.get()));

        registry.addCategory(casterCat);
        registry.addWorkstation(casterCat, EmiStack.of(AveraRegistries.MANA_CASTER_ITEM.get()));

        registry.addCategory(assemblerCat);
        registry.addWorkstation(
                assemblerCat, EmiStack.of(AveraRegistries.MANA_ASSEMBLER_ITEM.get()));

        registry.addCategory(bombCat);
        registry.addWorkstation(bombCat, EmiStack.of(AveraRegistries.MANA_BOMB_MAKER_ITEM.get()));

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

        registry.addRecipe(
                new BombEmiRecipe(
                        bombCat, AveraBridgePlatform.rl("emi/mana_bomb_maker/unstable_mana_bomb")));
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
            var out = conv.solarOutput();
            if (out.inorganicMb() > 0) {
                this.outputs.add(
                        EmiStack.of(AveraRegistries.INORGANIC_MANA.get(), out.inorganicMb()));
            }
            if (out.organicMb() > 0) {
                this.outputs.add(EmiStack.of(AveraRegistries.ORGANIC_MANA.get(), out.organicMb()));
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

    private static final class MoldPressEmiRecipe extends BasicEmiRecipe {
        MoldPressEmiRecipe(EmiRecipeCategory cat, ResourceLocation id, MoldRule rule, Item target) {
            super(cat, id, 146, 38);
            this.inputs.add(
                    EmiStack.of(
                            new ItemStack(Items.CLAY_BALL, MoldPressEngine.requiredClayFor(rule))));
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
            if (recipe.inorganicMb() > 0) {
                this.inputs.add(
                        EmiStack.of(AveraRegistries.INORGANIC_MANA.get(), recipe.inorganicMb()));
            }
            if (recipe.organicMb() > 0) {
                this.inputs.add(
                        EmiStack.of(AveraRegistries.ORGANIC_MANA.get(), recipe.organicMb()));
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
        BombEmiRecipe(EmiRecipeCategory cat, ResourceLocation id) {
            super(cat, id, 136, 36);
            this.inputs.add(
                    EmiStack.of(
                            AveraRegistries.UNSTABLE_MANA.get(),
                            ManaBombMakerEngine.FLUID_COST_MB));
            this.outputs.add(EmiStack.of(AveraRegistries.UNSTABLE_MANA_BOMB.get()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 10, 9);
            widgets.addText(
                    Component.literal(ManaBombMakerEngine.BASE_TOTAL_EU + " EU"),
                    40,
                    14,
                    0xFF334455,
                    false);
            widgets.addSlot(outputs.get(0), 108, 9).recipeContext(this);
        }
    }
}

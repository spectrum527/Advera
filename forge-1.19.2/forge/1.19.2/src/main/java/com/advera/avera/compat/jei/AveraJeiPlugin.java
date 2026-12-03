package com.advera.avera.compat.jei;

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
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fluids.FluidStack;

/** Optional JEI plugin for Advera on Forge 1.19.2. */
@JeiPlugin
public final class AveraJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID = AveraBridgePlatform.rl("jei_plugin");

    public static final RecipeType<ConversionInput> CONVERSION_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_conversion", ConversionInput.class);
    public static final RecipeType<MoldRule> MOLD_PRESS_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mold_press", MoldRule.class);
    public static final RecipeType<FabricatorRecipe> CASTER_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_caster", FabricatorRecipe.class);
    public static final RecipeType<FabricatorRecipe> ASSEMBLER_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_assembler", FabricatorRecipe.class);
    public static final RecipeType<BombRecipeEntry> BOMB_MAKER_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_bomb_maker", BombRecipeEntry.class);

    public record BombRecipeEntry(FluidStack inputFluid, ItemStack output, int totalEu) {}

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ConversionCategory(gui),
                new MoldPressCategory(gui),
                new FabricatorCategory(
                        gui,
                        CASTER_TYPE,
                        "jei.avera.mana_caster",
                        new ItemStack(AveraRegistries.MANA_CASTER_ITEM.get())),
                new FabricatorCategory(
                        gui,
                        ASSEMBLER_TYPE,
                        "jei.avera.mana_assembler",
                        new ItemStack(AveraRegistries.MANA_ASSEMBLER_ITEM.get())),
                new BombMakerCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var catalog = AveraCatalogManager.catalog();
        registration.addRecipes(CONVERSION_TYPE, catalog.allManaConversions());
        registration.addRecipes(MOLD_PRESS_TYPE, List.copyOf(catalog.moldRules().values()));
        registration.addRecipes(
                CASTER_TYPE, catalog.fabricatorRecipesFor(AveraConstants.MANA_CASTER_PATH));
        registration.addRecipes(
                ASSEMBLER_TYPE, catalog.fabricatorRecipesFor(AveraConstants.MANA_ASSEMBLER_PATH));
        registration.addRecipes(
                BOMB_MAKER_TYPE,
                List.of(
                        new BombRecipeEntry(
                                new FluidStack(
                                        AveraRegistries.UNSTABLE_MANA.get(),
                                        ManaBombMakerEngine.FLUID_COST_MB),
                                new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get()),
                                ManaBombMakerEngine.BASE_TOTAL_EU)));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.SOLAR_MANA_CONVERTER_ITEM.get()), CONVERSION_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.THERMAL_MANA_CONVERTER_ITEM.get()), CONVERSION_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MOLD_PRESS_ITEM.get()), MOLD_PRESS_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_CASTER_ITEM.get()), CASTER_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_ASSEMBLER_ITEM.get()), ASSEMBLER_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_BOMB_MAKER_ITEM.get()), BOMB_MAKER_TYPE);
    }

    private static final class ConversionCategory implements IRecipeCategory<ConversionInput> {
        private final IDrawable bg;
        private final IDrawable icon;

        ConversionCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(156, 44);
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.THERMAL_MANA_CONVERTER_ITEM.get()));
        }

        @Override
        public RecipeType<ConversionInput> getRecipeType() {
            return CONVERSION_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_conversion");
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder, ConversionInput recipe, IFocusGroup focuses) {
            List<ItemStack> inputs =
                    AveraBridgePlatform.resolveItemOrTagStacks(
                            recipe.itemId(), recipe.inputCount());
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 14).addItemStacks(inputs);
            var solar = recipe.solarOutput();
            if (solar.inorganicMb() > 0) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 108, 14)
                        .addIngredient(
                                ForgeTypes.FLUID_STACK,
                                new FluidStack(
                                        AveraRegistries.INORGANIC_MANA.get(), solar.inorganicMb()))
                        .setFluidRenderer(Math.max(100, solar.inorganicMb()), false, 16, 16);
            }
            if (solar.organicMb() > 0) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 130, 14)
                        .addIngredient(
                                ForgeTypes.FLUID_STACK,
                                new FluidStack(
                                        AveraRegistries.ORGANIC_MANA.get(), solar.organicMb()))
                        .setFluidRenderer(Math.max(100, solar.organicMb()), false, 16, 16);
            }
        }

        @Override
        public void draw(
                ConversionInput recipe,
                IRecipeSlotsView slotsView,
                PoseStack poseStack,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            String info =
                    "T" + recipe.tier() + " (" + recipe.effectiveThermalMultiplier() + "x HU)";
            font.draw(poseStack, info, 36, 18, 0xFF334455);
        }
    }

    private static final class MoldPressCategory implements IRecipeCategory<MoldRule> {
        private final IDrawable bg;
        private final IDrawable icon;

        MoldPressCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(150, 44);
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.MOLD_PRESS_ITEM.get()));
        }

        @Override
        public RecipeType<MoldRule> getRecipeType() {
            return MOLD_PRESS_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mold_press");
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MoldRule rule, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 14)
                    .addItemStack(
                            new ItemStack(Items.CLAY_BALL, MoldPressEngine.requiredClayFor(rule)));
            Item target = AveraBridgePlatform.findItem(rule.targetItemId());
            if (target != null) {
                builder.addSlot(RecipeIngredientRole.CATALYST, 34, 14)
                        .addItemStack(new ItemStack(target));
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 118, 14)
                    .addItemStack(MoldItem.createStack(rule.toBlueprint()));
        }
    }

    private static final class FabricatorCategory implements IRecipeCategory<FabricatorRecipe> {
        private final RecipeType<FabricatorRecipe> type;
        private final String titleKey;
        private final IDrawable bg;
        private final IDrawable icon;

        FabricatorCategory(
                IGuiHelper gui,
                RecipeType<FabricatorRecipe> type,
                String titleKey,
                ItemStack iconStack) {
            this.type = type;
            this.titleKey = titleKey;
            this.bg = gui.createBlankDrawable(164, 52);
            this.icon = gui.createDrawableItemStack(iconStack);
        }

        @Override
        public RecipeType<FabricatorRecipe> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return Component.translatable(titleKey);
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder, FabricatorRecipe recipe, IFocusGroup focuses) {
            if (recipe.inorganicMb() > 0) {
                builder.addSlot(RecipeIngredientRole.INPUT, 6, 8)
                        .addIngredient(
                                ForgeTypes.FLUID_STACK,
                                new FluidStack(
                                        AveraRegistries.INORGANIC_MANA.get(), recipe.inorganicMb()))
                        .setFluidRenderer(Math.max(100, recipe.inorganicMb()), false, 16, 16);
            }
            if (recipe.organicMb() > 0) {
                builder.addSlot(RecipeIngredientRole.INPUT, 6, 28)
                        .addIngredient(
                                ForgeTypes.FLUID_STACK,
                                new FluidStack(
                                        AveraRegistries.ORGANIC_MANA.get(), recipe.organicMb()))
                        .setFluidRenderer(Math.max(100, recipe.organicMb()), false, 16, 16);
            }
            int x = 32;
            for (FabricatorIngredient ing : recipe.inputs()) {
                builder.addSlot(RecipeIngredientRole.INPUT, x, 18)
                        .addItemStacks(
                                AveraBridgePlatform.resolveItemOrTagStacks(
                                        ing.itemId(), ing.count()));
                x += 18;
            }
            Item outItem = AveraBridgePlatform.findItem(recipe.outputItemId());
            if (outItem != null) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 138, 18)
                        .addItemStack(new ItemStack(outItem, recipe.outputCount()));
            }
        }

        @Override
        public void draw(
                FabricatorRecipe recipe,
                IRecipeSlotsView slotsView,
                PoseStack poseStack,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            font.draw(poseStack, recipe.totalEu() + " EU", 32, 4, 0xFF334455);
        }
    }

    private static final class BombMakerCategory implements IRecipeCategory<BombRecipeEntry> {
        private final IDrawable bg;
        private final IDrawable icon;

        BombMakerCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(140, 40);
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.MANA_BOMB_MAKER_ITEM.get()));
        }

        @Override
        public RecipeType<BombRecipeEntry> getRecipeType() {
            return BOMB_MAKER_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_bomb_maker");
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder, BombRecipeEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 12, 12)
                    .addIngredient(ForgeTypes.FLUID_STACK, recipe.inputFluid())
                    .setFluidRenderer(100, false, 16, 16);
            builder.addSlot(RecipeIngredientRole.OUTPUT, 110, 12).addItemStack(recipe.output());
        }

        @Override
        public void draw(
                BombRecipeEntry recipe,
                IRecipeSlotsView slotsView,
                PoseStack poseStack,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            font.draw(poseStack, recipe.totalEu() + " EU", 44, 16, 0xFF334455);
        }
    }
}

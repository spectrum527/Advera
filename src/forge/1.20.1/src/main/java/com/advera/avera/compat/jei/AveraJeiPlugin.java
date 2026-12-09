package com.advera.avera.compat.jei;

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
import java.util.ArrayList;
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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fluids.FluidStack;

/** Optional JEI plugin for Advera on Forge 1.20.1. */
@JeiPlugin
public final class AveraJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID = AveraBridgePlatform.rl("jei_plugin");

    public static final RecipeType<ConversionInput> CONVERSION_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_conversion", ConversionInput.class);
    public static final RecipeType<ManaGeneratorFuel> GENERATOR_FUEL_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID, "mana_fluid_generator", ManaGeneratorFuel.class);
    public static final RecipeType<MoldRule> MOLD_PRESS_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mold_press", MoldRule.class);
    public static final RecipeType<FabricatorRecipe> CASTER_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_caster", FabricatorRecipe.class);
    public static final RecipeType<FabricatorRecipe> ASSEMBLER_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_assembler", FabricatorRecipe.class);
    public static final RecipeType<BombRecipeEntry> BOMB_MAKER_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_bomb_maker", BombRecipeEntry.class);
    public static final RecipeType<QuenchRecipeEntry> QUENCH_TYPE =
            RecipeType.create(AveraConstants.MOD_ID, "mana_quencher", QuenchRecipeEntry.class);

    public record BombRecipeEntry(FluidStack inputFluid, ItemStack output, int totalEu) {}

    public record QuenchRecipeEntry(
            String enchantmentId,
            String displayNameKey,
            int level,
            List<ItemStack> weapons,
            int inorganicMb,
            int organicMb,
            int totalEu,
            int durationTicks) {}

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ConversionCategory(gui),
                new GeneratorFuelCategory(gui),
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
                new BombMakerCategory(gui),
                new QuenchCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var catalog = AveraCatalogManager.catalog();
        registration.addRecipes(CONVERSION_TYPE, catalog.allManaConversions());
        registration.addRecipes(GENERATOR_FUEL_TYPE, ManaFuelRegistry.all());
        registration.addRecipes(MOLD_PRESS_TYPE, List.copyOf(catalog.moldRules().values()));
        registration.addRecipes(
                CASTER_TYPE, catalog.fabricatorRecipesFor(AveraConstants.MANA_CASTER_PATH));
        registration.addRecipes(
                ASSEMBLER_TYPE, catalog.fabricatorRecipesFor(AveraConstants.MANA_ASSEMBLER_PATH));

        List<BombRecipeEntry> bombEntries = new ArrayList<>();
        for (BombMakerRecipe recipe : BombMakerRecipeRegistry.all()) {
            FluidStack fluid = AveraBridgePlatform.fluidStack(recipe.fluidId(), recipe.fluidMb());
            Item outItem = AveraBridgePlatform.findItem(recipe.outputItemId());
            if (!fluid.isEmpty() && outItem != null) {
                bombEntries.add(
                        new BombRecipeEntry(
                                fluid,
                                new ItemStack(outItem, recipe.outputCount()),
                                recipe.totalEu()));
            }
        }
        registration.addRecipes(BOMB_MAKER_TYPE, bombEntries);

        List<ItemStack> quenchWeapons =
                AveraBridgePlatform.allItemsInTag("#avera:enchantable/quench_weapon", 1);
        if (quenchWeapons.isEmpty()) {
            quenchWeapons =
                    List.of(
                            new ItemStack(Items.DIAMOND_SWORD),
                            new ItemStack(Items.NETHERITE_SWORD));
        }
        List<QuenchRecipeEntry> quenchEntries = new ArrayList<>();
        for (QuenchRecipe qr : QuenchRecipeRegistry.all()) {
            for (int lvl = 1; lvl <= qr.maxLevel(); lvl++) {
                var costOpt = qr.costForTargetLevel(lvl);
                if (costOpt.isEmpty()) {
                    continue;
                }
                QuenchCost cost = costOpt.get();
                quenchEntries.add(
                        new QuenchRecipeEntry(
                                qr.enchantmentId(),
                                qr.displayNameKey(),
                                lvl,
                                quenchWeapons,
                                cost.inorganicMb(),
                                cost.organicMb(),
                                cost.totalEu(),
                                cost.durationTicks()));
            }
        }
        registration.addRecipes(QUENCH_TYPE, quenchEntries);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.SOLAR_MANA_CONVERTER_ITEM.get()), CONVERSION_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.THERMAL_MANA_CONVERTER_ITEM.get()), CONVERSION_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_FLUID_GENERATOR_ITEM.get()),
                GENERATOR_FUEL_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MOLD_PRESS_ITEM.get()), MOLD_PRESS_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_CASTER_ITEM.get()), CASTER_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_ASSEMBLER_ITEM.get()), ASSEMBLER_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_BOMB_MAKER_ITEM.get()), BOMB_MAKER_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_QUENCHER_ITEM.get()), QUENCH_TYPE);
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
            int x = 108;
            for (FluidAmount fa : recipe.solarFluidOutputs()) {
                FluidStack fs = AveraBridgePlatform.fluidStack(fa.fluidId(), fa.amountMb());
                if (!fs.isEmpty()) {
                    builder.addSlot(RecipeIngredientRole.OUTPUT, x, 14)
                            .addIngredient(ForgeTypes.FLUID_STACK, fs)
                            .setFluidRenderer(Math.max(100, fa.amountMb()), false, 16, 16);
                    x += 22;
                }
            }
        }

        @Override
        public void draw(
                ConversionInput recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            String info =
                    "T" + recipe.tier() + " (" + recipe.effectiveThermalMultiplier() + "x HU)";
            guiGraphics.drawString(font, info, 36, 18, 0xFF334455, false);
        }
    }

    private static final class GeneratorFuelCategory implements IRecipeCategory<ManaGeneratorFuel> {
        private final IDrawable bg;
        private final IDrawable icon;

        GeneratorFuelCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(150, 44);
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.MANA_FLUID_GENERATOR_ITEM.get()));
        }

        @Override
        public RecipeType<ManaGeneratorFuel> getRecipeType() {
            return GENERATOR_FUEL_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_fluid_generator");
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
                IRecipeLayoutBuilder builder, ManaGeneratorFuel fuel, IFocusGroup focuses) {
            FluidStack fsA = AveraBridgePlatform.fluidStack(fuel.fluidA(), fuel.rateA());
            if (!fsA.isEmpty()) {
                builder.addSlot(RecipeIngredientRole.INPUT, 10, 14)
                        .addIngredient(ForgeTypes.FLUID_STACK, fsA)
                        .setFluidRenderer(Math.max(10, fuel.rateA()), false, 16, 16);
            }
            if (fuel.isDualFluid()) {
                FluidStack fsB = AveraBridgePlatform.fluidStack(fuel.fluidB(), fuel.rateB());
                if (!fsB.isEmpty()) {
                    builder.addSlot(RecipeIngredientRole.INPUT, 32, 14)
                            .addIngredient(ForgeTypes.FLUID_STACK, fsB)
                            .setFluidRenderer(Math.max(10, fuel.rateB()), false, 16, 16);
                }
            }
        }

        @Override
        public void draw(
                ManaGeneratorFuel fuel,
                IRecipeSlotsView slotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            guiGraphics.drawString(font, fuel.euPerTick() + " EU/t", 60, 18, 0xFF334455, false);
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
            Item consumable = AveraBridgePlatform.findItem(rule.effectiveConsumableItemId());
            if (consumable == null) {
                consumable = Items.CLAY_BALL;
            }
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 14)
                    .addItemStack(new ItemStack(consumable, MoldPressEngine.requiredClayFor(rule)));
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
            int fy = 8;
            for (FluidAmount fa : recipe.effectiveFluidInputs()) {
                FluidStack fs = AveraBridgePlatform.fluidStack(fa.fluidId(), fa.amountMb());
                if (!fs.isEmpty()) {
                    builder.addSlot(RecipeIngredientRole.INPUT, 6, fy)
                            .addIngredient(ForgeTypes.FLUID_STACK, fs)
                            .setFluidRenderer(Math.max(100, fa.amountMb()), false, 16, 16);
                    fy += 20;
                }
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
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            guiGraphics.drawString(font, recipe.totalEu() + " EU", 32, 4, 0xFF334455, false);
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
                    .setFluidRenderer(
                            Math.max(100, recipe.inputFluid().getAmount()), false, 16, 16);
            builder.addSlot(RecipeIngredientRole.OUTPUT, 110, 12).addItemStack(recipe.output());
        }

        @Override
        public void draw(
                BombRecipeEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            guiGraphics.drawString(font, recipe.totalEu() + " EU", 44, 16, 0xFF334455, false);
        }
    }

    private static final class QuenchCategory implements IRecipeCategory<QuenchRecipeEntry> {
        private final IDrawable bg;
        private final IDrawable icon;

        QuenchCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(168, 54);
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.MANA_QUENCHER_ITEM.get()));
        }

        @Override
        public RecipeType<QuenchRecipeEntry> getRecipeType() {
            return QUENCH_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_quencher");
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
                IRecipeLayoutBuilder builder, QuenchRecipeEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 6).addItemStacks(recipe.weapons());
            int fx = 30;
            if (recipe.inorganicMb() > 0) {
                FluidStack fs =
                        AveraBridgePlatform.fluidStack(
                                AveraConstants.INORGANIC_MANA_ID, recipe.inorganicMb());
                if (!fs.isEmpty()) {
                    builder.addSlot(RecipeIngredientRole.INPUT, fx, 6)
                            .addIngredient(ForgeTypes.FLUID_STACK, fs)
                            .setFluidRenderer(Math.max(100, recipe.inorganicMb()), false, 16, 16);
                    fx += 20;
                }
            }
            if (recipe.organicMb() > 0) {
                FluidStack fs =
                        AveraBridgePlatform.fluidStack(
                                AveraConstants.ORGANIC_MANA_ID, recipe.organicMb());
                if (!fs.isEmpty()) {
                    builder.addSlot(RecipeIngredientRole.INPUT, fx, 6)
                            .addIngredient(ForgeTypes.FLUID_STACK, fs)
                            .setFluidRenderer(Math.max(100, recipe.organicMb()), false, 16, 16);
                }
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 134, 6).addItemStacks(recipe.weapons());
        }

        @Override
        public void draw(
                QuenchRecipeEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics guiGraphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component label =
                    Component.translatable(recipe.displayNameKey())
                            .append(Component.literal(" "))
                            .append(
                                    Component.translatable(
                                            "jei.avera.quench.level", recipe.level()));
            guiGraphics.drawString(font, label, 8, 28, 0xFF3A1E7A, false);
            String info = recipe.totalEu() + " EU | " + recipe.durationTicks() + "t";
            guiGraphics.drawString(font, info, 8, 40, 0xFF334455, false);
        }
    }
}

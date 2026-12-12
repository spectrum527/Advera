package com.advera.avera.compat.jei;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.compat.AveraCompatRecipes;
import com.advera.avera.gui.AveraGuiHelper;
import com.advera.avera.gui.ManaAssemblerScreen;
import com.advera.avera.gui.ManaBombMakerScreen;
import com.advera.avera.gui.ManaCasterScreen;
import com.advera.avera.gui.ManaFluidGeneratorScreen;
import com.advera.avera.gui.ManaQuencherScreen;
import com.advera.avera.gui.MoldPressScreen;
import com.advera.avera.gui.SolarManaConverterScreen;
import com.advera.avera.gui.ThermalManaConverterScreen;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** NeoForge 1.21.1 JEI plugin exposing Advera's dynamic pruned machine recipes. */
@JeiPlugin
public final class AveraJeiPlugin implements IModPlugin {

    private static final ResourceLocation PLUGIN_UID = rl("jei_plugin");
    private static final ResourceLocation TEX_SOLAR = rl("textures/gui/solar_mana_converter.png");
    private static final ResourceLocation TEX_MOLD = rl("textures/gui/mold_press.png");
    private static final ResourceLocation TEX_CASTER = rl("textures/gui/mana_caster.png");
    private static final ResourceLocation TEX_ASSEMBLER = rl("textures/gui/mana_assembler.png");
    private static final ResourceLocation TEX_QUENCHER = rl("textures/gui/mana_quencher.png");
    private static final ResourceLocation TEX_BOMB = rl("textures/gui/mana_bomb_maker.png");

    public static final RecipeType<AveraCompatRecipes.ConversionEntry> CONVERSION_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID,
                    "mana_conversion",
                    AveraCompatRecipes.ConversionEntry.class);

    public static final RecipeType<AveraCompatRecipes.MoldEntry> MOLD_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID, "mold_press", AveraCompatRecipes.MoldEntry.class);

    public static final RecipeType<AveraCompatRecipes.FabricatorEntry> CASTER_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID, "mana_caster", AveraCompatRecipes.FabricatorEntry.class);

    public static final RecipeType<AveraCompatRecipes.FabricatorEntry> ASSEMBLER_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID,
                    "mana_assembler",
                    AveraCompatRecipes.FabricatorEntry.class);

    public static final RecipeType<AveraCompatRecipes.BombEntry> BOMB_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID, "mana_bomb_maker", AveraCompatRecipes.BombEntry.class);

    public static final RecipeType<AveraCompatRecipes.GeneratorFuelEntry> GENERATOR_FUEL_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID,
                    "mana_fluid_generator",
                    AveraCompatRecipes.GeneratorFuelEntry.class);

    public static final RecipeType<AveraCompatRecipes.QuenchEntry> QUENCH_TYPE =
            RecipeType.create(
                    AveraConstants.MOD_ID, "mana_quencher", AveraCompatRecipes.QuenchEntry.class);

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ConversionCategory(gui),
                new GeneratorFuelCategory(gui),
                new MoldCategory(gui),
                new FabricatorCategory(
                        gui,
                        CASTER_TYPE,
                        Component.translatable("jei.avera.mana_caster"),
                        new ItemStack(AveraRegistries.MANA_CASTER.get()),
                        TEX_CASTER),
                new FabricatorCategory(
                        gui,
                        ASSEMBLER_TYPE,
                        Component.translatable("jei.avera.mana_assembler"),
                        new ItemStack(AveraRegistries.MANA_ASSEMBLER.get()),
                        TEX_ASSEMBLER),
                new BombCategory(gui),
                new QuenchCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(CONVERSION_TYPE, AveraCompatRecipes.conversionEntries());
        registration.addRecipes(GENERATOR_FUEL_TYPE, AveraCompatRecipes.generatorFuelEntries());
        registration.addRecipes(MOLD_TYPE, AveraCompatRecipes.moldEntries());
        registration.addRecipes(
                CASTER_TYPE, AveraCompatRecipes.fabricatorEntries(AveraConstants.MANA_CASTER_PATH));
        registration.addRecipes(
                ASSEMBLER_TYPE,
                AveraCompatRecipes.fabricatorEntries(AveraConstants.MANA_ASSEMBLER_PATH));
        registration.addRecipes(BOMB_TYPE, AveraCompatRecipes.bombEntries());
        registration.addRecipes(QUENCH_TYPE, AveraCompatRecipes.quenchEntries());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.SOLAR_MANA_CONVERTER.get()), CONVERSION_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.THERMAL_MANA_CONVERTER.get()), CONVERSION_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_FLUID_GENERATOR.get()), GENERATOR_FUEL_TYPE);
        registration.addRecipeCatalyst(new ItemStack(AveraRegistries.MOLD_PRESS.get()), MOLD_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_CASTER.get()), CASTER_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_ASSEMBLER.get()), ASSEMBLER_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_BOMB_MAKER.get()), BOMB_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AveraRegistries.MANA_QUENCHER.get()), QUENCH_TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // Coordinates aligned to assets-gen/gui_coordinates.json
        registration.addRecipeClickArea(
                SolarManaConverterScreen.class, 32, 34, 24, 15, CONVERSION_TYPE);
        registration.addRecipeClickArea(
                ThermalManaConverterScreen.class, 41, 34, 24, 15, CONVERSION_TYPE);
        registration.addRecipeClickArea(
                ManaFluidGeneratorScreen.class, 62, 20, 48, 30, GENERATOR_FUEL_TYPE);
        registration.addRecipeClickArea(MoldPressScreen.class, 62, 38, 24, 15, MOLD_TYPE);
        registration.addRecipeClickArea(ManaCasterScreen.class, 84, 22, 24, 15, CASTER_TYPE);
        registration.addRecipeClickArea(ManaAssemblerScreen.class, 82, 22, 24, 15, ASSEMBLER_TYPE);
        registration.addRecipeClickArea(ManaBombMakerScreen.class, 62, 39, 24, 15, BOMB_TYPE);
        registration.addRecipeClickArea(ManaQuencherScreen.class, 98, 46, 24, 15, QUENCH_TYPE);
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(AveraConstants.MOD_ID, path);
    }

    private static final class ConversionCategory
            implements IRecipeCategory<AveraCompatRecipes.ConversionEntry> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 56;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;
        private final IDrawableAnimated arrowFill;

        ConversionCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.SOLAR_MANA_CONVERTER.get()));
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
            this.arrowFill =
                    gui.drawableBuilder(TEX_SOLAR, 178, 0, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(80, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<AveraCompatRecipes.ConversionEntry> getRecipeType() {
            return CONVERSION_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_conversion");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                AveraCompatRecipes.ConversionEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 12, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStacks(recipe.inputs());
            int outX = 76;
            for (AveraCompatRecipes.FluidRequirement freq : recipe.solarFluids()) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, outX, 8)
                        .setBackground(slotBg, -1, -1)
                        .addIngredient(
                                NeoForgeTypes.FLUID_STACK,
                                new FluidStack(freq.fluid(), freq.amountMb()))
                        .setFluidRenderer(Math.max(100, freq.amountMb()), false, 16, 16);
                outX += 24;
            }
        }

        @Override
        public void draw(
                AveraCompatRecipes.ConversionEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 40, 9);
            arrowFill.draw(graphics, 40, 9);
            Font font = Minecraft.getInstance().font;
            String solarLine =
                    "T"
                            + recipe.tier()
                            + " | Solar: "
                            + AveraCompatRecipes.formatFluidList(recipe.solarFluids());
            String thermalLine =
                    "Thermal: "
                            + AveraCompatRecipes.formatFluidList(recipe.thermalFluids())
                            + " ("
                            + recipe.baseTicks()
                            + "t)";
            graphics.drawString(font, solarLine, 8, 32, 0xFF283240, false);
            graphics.drawString(font, thermalLine, 8, 44, 0xFF5A3820, false);
        }
    }

    private static final class MoldCategory
            implements IRecipeCategory<AveraCompatRecipes.MoldEntry> {
        private static final int WIDTH = 160;
        private static final int HEIGHT = 48;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;
        private final IDrawableAnimated arrowFill;

        MoldCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(new ItemStack(AveraRegistries.MOLD_PRESS.get()));
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
            this.arrowFill =
                    gui.drawableBuilder(TEX_MOLD, 178, 0, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(80, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<AveraCompatRecipes.MoldEntry> getRecipeType() {
            return MOLD_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mold_press");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                AveraCompatRecipes.MoldEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.clay());
            builder.addSlot(RecipeIngredientRole.CATALYST, 34, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.template());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 98, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.moldOutput());
        }

        @Override
        public void draw(
                AveraCompatRecipes.MoldEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 62, 9);
            arrowFill.draw(graphics, 62, 9);
            Font font = Minecraft.getInstance().font;
            String note = recipe.fragile() ? "Fragile (3x) | Template kept" : "Template kept";
            graphics.drawString(font, note, 8, 34, 0xFF334455, false);
        }
    }

    private static final class FabricatorCategory
            implements IRecipeCategory<AveraCompatRecipes.FabricatorEntry> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 68;

        private final RecipeType<AveraCompatRecipes.FabricatorEntry> type;
        private final Component title;
        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;
        private final IDrawableAnimated arrowFill;

        FabricatorCategory(
                IGuiHelper gui,
                RecipeType<AveraCompatRecipes.FabricatorEntry> type,
                Component title,
                ItemStack iconStack,
                ResourceLocation tex) {
            this.type = type;
            this.title = title;
            this.icon = gui.createDrawableItemStack(iconStack);
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
            this.arrowFill =
                    gui.drawableBuilder(tex, 178, 0, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(80, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<AveraCompatRecipes.FabricatorEntry> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return title;
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                AveraCompatRecipes.FabricatorEntry recipe,
                IFocusGroup focuses) {
            int fx = 6;
            for (AveraCompatRecipes.FluidRequirement freq : recipe.fluidInputs()) {
                builder.addSlot(RecipeIngredientRole.INPUT, fx, 6)
                        .setBackground(slotBg, -1, -1)
                        .addIngredient(
                                NeoForgeTypes.FLUID_STACK,
                                new FluidStack(freq.fluid(), freq.amountMb()))
                        .setFluidRenderer(Math.max(100, freq.amountMb()), false, 16, 16);
                fx += 20;
            }
            if (!recipe.mold().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.CATALYST, 56, 6)
                        .setBackground(slotBg, -1, -1)
                        .addItemStack(recipe.mold());
            }
            List<List<ItemStack>> inputs = recipe.inputSlots();
            for (int i = 0; i < Math.min(4, inputs.size()); i++) {
                builder.addSlot(RecipeIngredientRole.INPUT, 6 + i * 20, 32)
                        .setBackground(slotBg, -1, -1)
                        .addItemStacks(inputs.get(i));
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 140, 18)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.output());
        }

        @Override
        public void draw(
                AveraCompatRecipes.FabricatorEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 102, 18);
            arrowFill.draw(graphics, 102, 18);
            Font font = Minecraft.getInstance().font;
            long totalEu = (long) recipe.euPerTick() * recipe.durationTicks();
            String info =
                    AveraGuiHelper.formatInt(totalEu)
                            + " EU ("
                            + recipe.euPerTick()
                            + " EU/t, "
                            + recipe.durationTicks()
                            + "t)";
            graphics.drawString(font, info, 6, 55, 0xFF283240, false);
        }
    }

    private static final class BombCategory
            implements IRecipeCategory<AveraCompatRecipes.BombEntry> {
        private static final int WIDTH = 160;
        private static final int HEIGHT = 48;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;
        private final IDrawableAnimated arrowFill;

        BombCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.MANA_BOMB_MAKER.get()));
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
            this.arrowFill =
                    gui.drawableBuilder(TEX_BOMB, 178, 0, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(80, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<AveraCompatRecipes.BombEntry> getRecipeType() {
            return BOMB_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_bomb_maker");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                AveraCompatRecipes.BombEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 18, 8)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.fluid(), recipe.fluidMb()))
                    .setFluidRenderer(Math.max(100, recipe.fluidMb()), false, 16, 16);
            builder.addSlot(RecipeIngredientRole.OUTPUT, 92, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.output());
        }

        @Override
        public void draw(
                AveraCompatRecipes.BombEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 52, 9);
            arrowFill.draw(graphics, 52, 9);
            Font font = Minecraft.getInstance().font;
            String info =
                    recipe.fluidMb()
                            + " mB | "
                            + recipe.euPerTick()
                            + " EU/t ("
                            + recipe.durationTicks()
                            + "t)";
            graphics.drawString(font, info, 8, 34, 0xFF283240, false);
        }
    }

    private static final class GeneratorFuelCategory
            implements IRecipeCategory<AveraCompatRecipes.GeneratorFuelEntry> {
        private static final int WIDTH = 160;
        private static final int HEIGHT = 48;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;

        GeneratorFuelCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(AveraRegistries.MANA_FLUID_GENERATOR.get()));
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<AveraCompatRecipes.GeneratorFuelEntry> getRecipeType() {
            return GENERATOR_FUEL_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_fluid_generator");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                AveraCompatRecipes.GeneratorFuelEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 8)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.fluidA(), recipe.rateA() * 100))
                    .setFluidRenderer(Math.max(100, recipe.rateA() * 100), false, 16, 16);
            if (recipe.isDual()) {
                builder.addSlot(RecipeIngredientRole.INPUT, 34, 8)
                        .setBackground(slotBg, -1, -1)
                        .addIngredient(
                                NeoForgeTypes.FLUID_STACK,
                                new FluidStack(recipe.fluidB(), recipe.rateB() * 100))
                        .setFluidRenderer(Math.max(100, recipe.rateB() * 100), false, 16, 16);
            }
        }

        @Override
        public void draw(
                AveraCompatRecipes.GeneratorFuelEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 62, 9);
            Font font = Minecraft.getInstance().font;
            String rate =
                    recipe.isDual()
                            ? recipe.rateA() + "+" + recipe.rateB() + " mB/t"
                            : recipe.rateA() + " mB/t";
            graphics.drawString(font, recipe.euPerTick() + " EU/t", 92, 12, 0xFF1A5A2A, false);
            graphics.drawString(font, rate, 8, 34, 0xFF283240, false);
        }
    }

    private static final class QuenchCategory
            implements IRecipeCategory<AveraCompatRecipes.QuenchEntry> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 58;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;
        private final IDrawableAnimated arrowFill;

        QuenchCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(new ItemStack(AveraRegistries.MANA_QUENCHER.get()));
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
            this.arrowFill =
                    gui.drawableBuilder(TEX_QUENCHER, 178, 0, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(80, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<AveraCompatRecipes.QuenchEntry> getRecipeType() {
            return QUENCH_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.avera.mana_quencher");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                AveraCompatRecipes.QuenchEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStacks(recipe.eligibleWeapons());
            int fx = 30;
            if (recipe.inorganicMb() > 0) {
                builder.addSlot(RecipeIngredientRole.INPUT, fx, 8)
                        .setBackground(slotBg, -1, -1)
                        .addIngredient(
                                NeoForgeTypes.FLUID_STACK,
                                new FluidStack(
                                        AveraCompatRecipes.inorganicFluid(), recipe.inorganicMb()))
                        .setFluidRenderer(Math.max(100, recipe.inorganicMb()), false, 16, 16);
                fx += 20;
            }
            if (recipe.organicMb() > 0) {
                builder.addSlot(RecipeIngredientRole.INPUT, fx, 8)
                        .setBackground(slotBg, -1, -1)
                        .addIngredient(
                                NeoForgeTypes.FLUID_STACK,
                                new FluidStack(
                                        AveraCompatRecipes.organicFluid(), recipe.organicMb()))
                        .setFluidRenderer(Math.max(100, recipe.organicMb()), false, 16, 16);
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 108, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStacks(recipe.eligibleWeapons());
        }

        @Override
        public void draw(
                AveraCompatRecipes.QuenchEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 76, 9);
            arrowFill.draw(graphics, 76, 9);
            Font font = Minecraft.getInstance().font;
            Component label =
                    Component.translatable(recipe.displayNameKey())
                            .append(Component.literal(" "))
                            .append(
                                    Component.translatable(
                                            "jei.avera.quench.level", recipe.level()));
            graphics.drawString(font, label, 8, 32, 0xFF3A1E7A, false);
            String costLine =
                    AveraGuiHelper.formatInt(recipe.totalEu())
                            + " EU | "
                            + recipe.durationTicks()
                            + "t | "
                            + AveraCompatRecipes.formatFluidPair(
                                    recipe.inorganicMb(), recipe.organicMb());
            graphics.drawString(font, costLine, 8, 44, 0xFF283240, false);
        }
    }
}

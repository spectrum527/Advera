package com.advera.avera.compat.emi;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.compat.AveraCompatRecipes;
import com.advera.avera.gui.AveraGuiHelper;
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
import net.minecraft.world.item.ItemStack;

/** NeoForge 1.21.1 EMI plugin exposing Advera's dynamic pruned machine recipes. */
@EmiEntrypoint
public final class AveraEmiPlugin implements EmiPlugin {

    @Override
    public void register(EmiRegistry registry) {
        EmiRecipeCategory convCategory =
                category(
                        "mana_conversion",
                        "jei.avera.mana_conversion",
                        new ItemStack(AveraRegistries.SOLAR_MANA_CONVERTER.get()));
        EmiRecipeCategory moldCategory =
                category(
                        "mold_press",
                        "jei.avera.mold_press",
                        new ItemStack(AveraRegistries.MOLD_PRESS.get()));
        EmiRecipeCategory casterCategory =
                category(
                        "mana_caster",
                        "jei.avera.mana_caster",
                        new ItemStack(AveraRegistries.MANA_CASTER.get()));
        EmiRecipeCategory assemblerCategory =
                category(
                        "mana_assembler",
                        "jei.avera.mana_assembler",
                        new ItemStack(AveraRegistries.MANA_ASSEMBLER.get()));
        EmiRecipeCategory bombCategory =
                category(
                        "mana_bomb_maker",
                        "jei.avera.mana_bomb_maker",
                        new ItemStack(AveraRegistries.MANA_BOMB_MAKER.get()));
        EmiRecipeCategory genFuelCategory =
                category(
                        "mana_fluid_generator",
                        "jei.avera.mana_fluid_generator",
                        new ItemStack(AveraRegistries.MANA_FLUID_GENERATOR.get()));
        EmiRecipeCategory quenchCategory =
                category(
                        "mana_quencher",
                        "jei.avera.mana_quencher",
                        new ItemStack(AveraRegistries.MANA_QUENCHER.get()));

        registry.addCategory(convCategory);
        registry.addWorkstation(
                convCategory, EmiStack.of(AveraRegistries.SOLAR_MANA_CONVERTER.get()));
        registry.addWorkstation(
                convCategory, EmiStack.of(AveraRegistries.THERMAL_MANA_CONVERTER.get()));

        registry.addCategory(genFuelCategory);
        registry.addWorkstation(
                genFuelCategory, EmiStack.of(AveraRegistries.MANA_FLUID_GENERATOR.get()));

        registry.addCategory(moldCategory);
        registry.addWorkstation(moldCategory, EmiStack.of(AveraRegistries.MOLD_PRESS.get()));

        registry.addCategory(casterCategory);
        registry.addWorkstation(casterCategory, EmiStack.of(AveraRegistries.MANA_CASTER.get()));

        registry.addCategory(assemblerCategory);
        registry.addWorkstation(
                assemblerCategory, EmiStack.of(AveraRegistries.MANA_ASSEMBLER.get()));

        registry.addCategory(bombCategory);
        registry.addWorkstation(bombCategory, EmiStack.of(AveraRegistries.MANA_BOMB_MAKER.get()));

        registry.addCategory(quenchCategory);
        registry.addWorkstation(quenchCategory, EmiStack.of(AveraRegistries.MANA_QUENCHER.get()));

        for (AveraCompatRecipes.ConversionEntry entry : AveraCompatRecipes.conversionEntries()) {
            registry.addRecipe(new ConversionEmiRecipe(convCategory, entry));
        }
        for (AveraCompatRecipes.GeneratorFuelEntry entry :
                AveraCompatRecipes.generatorFuelEntries()) {
            registry.addRecipe(new GeneratorFuelEmiRecipe(genFuelCategory, entry));
        }
        for (AveraCompatRecipes.MoldEntry entry : AveraCompatRecipes.moldEntries()) {
            registry.addRecipe(new MoldEmiRecipe(moldCategory, entry));
        }
        for (AveraCompatRecipes.FabricatorEntry entry :
                AveraCompatRecipes.fabricatorEntries(AveraConstants.MANA_CASTER_PATH)) {
            registry.addRecipe(new FabricatorEmiRecipe(casterCategory, entry));
        }
        for (AveraCompatRecipes.FabricatorEntry entry :
                AveraCompatRecipes.fabricatorEntries(AveraConstants.MANA_ASSEMBLER_PATH)) {
            registry.addRecipe(new FabricatorEmiRecipe(assemblerCategory, entry));
        }
        for (AveraCompatRecipes.BombEntry entry : AveraCompatRecipes.bombEntries()) {
            registry.addRecipe(new BombEmiRecipe(bombCategory, entry));
        }
        for (AveraCompatRecipes.QuenchEntry entry : AveraCompatRecipes.quenchEntries()) {
            registry.addRecipe(new QuenchEmiRecipe(quenchCategory, entry));
        }
    }

    private static EmiRecipeCategory category(String path, String langKey, ItemStack icon) {
        return new EmiRecipeCategory(rl(path), EmiStack.of(icon)) {
            @Override
            public Component getName() {
                return Component.translatable(langKey);
            }
        };
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(AveraConstants.MOD_ID, path);
    }

    private static ResourceLocation syntheticId(String raw) {
        String clean = raw.replace(':', '_').replaceAll("[^a-z0-9/._-]", "_");
        return rl("/" + clean);
    }

    private static EmiIngredient itemChoices(List<ItemStack> stacks) {
        if (stacks.size() == 1) {
            return EmiStack.of(stacks.get(0));
        }
        return EmiIngredient.of(stacks.stream().map(EmiStack::of).toList());
    }

    private static final class ConversionEmiRecipe extends BasicEmiRecipe {
        private final AveraCompatRecipes.ConversionEntry entry;

        ConversionEmiRecipe(EmiRecipeCategory category, AveraCompatRecipes.ConversionEntry entry) {
            super(category, syntheticId(entry.id()), 172, 54);
            this.entry = entry;
            this.inputs.add(itemChoices(entry.inputs()));
            for (AveraCompatRecipes.FluidRequirement freq : entry.solarFluids()) {
                this.outputs.add(EmiStack.of(freq.fluid(), freq.amountMb()));
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 10, 6);
            widgets.addFillingArrow(36, 6, entry.baseTicks() * 50);
            int x = 68;
            for (EmiStack out : outputs) {
                widgets.addTank(out, x, 6, 18, 18, Math.max(100, (int) out.getAmount()))
                        .recipeContext(this);
                x += 22;
            }
            widgets.addText(
                    Component.literal(
                            "T"
                                    + entry.tier()
                                    + " Solar: "
                                    + AveraCompatRecipes.formatFluidList(entry.solarFluids())),
                    8,
                    30,
                    0xFF283240,
                    false);
            widgets.addText(
                    Component.literal(
                            "Thermal: "
                                    + AveraCompatRecipes.formatFluidList(entry.thermalFluids())
                                    + " ("
                                    + entry.baseTicks()
                                    + "t)"),
                    8,
                    42,
                    0xFF5A3820,
                    false);
        }
    }

    private static final class MoldEmiRecipe extends BasicEmiRecipe {
        private final AveraCompatRecipes.MoldEntry entry;

        MoldEmiRecipe(EmiRecipeCategory category, AveraCompatRecipes.MoldEntry entry) {
            super(category, syntheticId(entry.id()), 156, 46);
            this.entry = entry;
            this.inputs.add(EmiStack.of(entry.clay()));
            this.catalysts.add(EmiStack.of(entry.template()));
            this.outputs.add(EmiStack.of(entry.moldOutput()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 10, 6);
            widgets.addSlot(catalysts.get(0), 34, 6).catalyst(true);
            widgets.addFillingArrow(60, 6, 3000);
            widgets.addSlot(outputs.get(0), 92, 6).recipeContext(this);
            widgets.addText(
                    Component.literal(
                            entry.fragile() ? "Fragile (3x) | Template kept" : "Template kept"),
                    8,
                    32,
                    0xFF334455,
                    false);
        }
    }

    private static final class FabricatorEmiRecipe extends BasicEmiRecipe {
        private final AveraCompatRecipes.FabricatorEntry entry;
        private final List<EmiStack> fluidStacks;
        private final int itemInputStart;

        FabricatorEmiRecipe(EmiRecipeCategory category, AveraCompatRecipes.FabricatorEntry entry) {
            super(category, syntheticId(entry.machine() + "_" + entry.id()), 172, 66);
            this.entry = entry;
            var fl = new java.util.ArrayList<EmiStack>(entry.fluidInputs().size());
            for (AveraCompatRecipes.FluidRequirement freq : entry.fluidInputs()) {
                EmiStack es = EmiStack.of(freq.fluid(), freq.amountMb());
                fl.add(es);
                this.inputs.add(es);
            }
            this.fluidStacks = List.copyOf(fl);
            this.itemInputStart = this.inputs.size();
            for (List<ItemStack> slot : entry.inputSlots()) {
                this.inputs.add(itemChoices(slot));
            }
            if (!entry.mold().isEmpty()) {
                this.catalysts.add(EmiStack.of(entry.mold()));
            }
            this.outputs.add(EmiStack.of(entry.output()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int fx = 6;
            for (EmiStack fluid : fluidStacks) {
                widgets.addTank(fluid, fx, 4, 18, 18, Math.max(100, (int) fluid.getAmount()));
                fx += 20;
            }
            if (!catalysts.isEmpty()) {
                widgets.addSlot(catalysts.get(0), 54, 4).catalyst(true);
            }
            int itemCount = inputs.size() - itemInputStart;
            for (int i = 0; i < Math.min(4, itemCount); i++) {
                widgets.addSlot(inputs.get(itemInputStart + i), 6 + i * 20, 30);
            }
            widgets.addFillingArrow(96, 16, Math.max(500, entry.durationTicks() * 50));
            widgets.addSlot(outputs.get(0), 132, 16).recipeContext(this);
            long totalEu = (long) entry.euPerTick() * entry.durationTicks();
            widgets.addText(
                    Component.literal(
                            AveraGuiHelper.formatInt(totalEu)
                                    + " EU ("
                                    + entry.euPerTick()
                                    + " EU/t, "
                                    + entry.durationTicks()
                                    + "t)"),
                    6,
                    54,
                    0xFF283240,
                    false);
        }
    }

    private static final class BombEmiRecipe extends BasicEmiRecipe {
        private final AveraCompatRecipes.BombEntry entry;

        BombEmiRecipe(EmiRecipeCategory category, AveraCompatRecipes.BombEntry entry) {
            super(category, syntheticId(entry.id()), 156, 46);
            this.entry = entry;
            this.inputs.add(EmiStack.of(entry.fluid(), entry.fluidMb()));
            this.outputs.add(EmiStack.of(entry.output()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addTank(inputs.get(0), 14, 6, 18, 18, Math.max(100, entry.fluidMb()));
            widgets.addFillingArrow(46, 6, entry.durationTicks() * 50);
            widgets.addSlot(outputs.get(0), 82, 6).recipeContext(this);
            widgets.addText(
                    Component.literal(
                            entry.fluidMb()
                                    + " mB | "
                                    + entry.euPerTick()
                                    + " EU/t ("
                                    + entry.durationTicks()
                                    + "t)"),
                    8,
                    32,
                    0xFF283240,
                    false);
        }
    }

    private static final class GeneratorFuelEmiRecipe extends BasicEmiRecipe {
        private final AveraCompatRecipes.GeneratorFuelEntry entry;

        GeneratorFuelEmiRecipe(
                EmiRecipeCategory category, AveraCompatRecipes.GeneratorFuelEntry entry) {
            super(category, syntheticId("gen_" + entry.id()), 156, 46);
            this.entry = entry;
            this.inputs.add(EmiStack.of(entry.fluidA(), entry.rateA() * 100L));
            if (entry.isDual()) {
                this.inputs.add(EmiStack.of(entry.fluidB(), entry.rateB() * 100L));
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addTank(inputs.get(0), 8, 6, 18, 18, Math.max(100, entry.rateA() * 100));
            if (inputs.size() > 1) {
                widgets.addTank(inputs.get(1), 32, 6, 18, 18, Math.max(100, entry.rateB() * 100));
            }
            widgets.addFillingArrow(58, 6, 2000);
            widgets.addText(
                    Component.literal(entry.euPerTick() + " EU/t"), 88, 10, 0xFF1A5A2A, false);
            String rate =
                    entry.isDual()
                            ? entry.rateA() + "+" + entry.rateB() + " mB/t"
                            : entry.rateA() + " mB/t";
            widgets.addText(Component.literal(rate), 8, 32, 0xFF283240, false);
        }
    }

    private static final class QuenchEmiRecipe extends BasicEmiRecipe {
        private final AveraCompatRecipes.QuenchEntry entry;
        private final EmiIngredient weaponIngredient;
        private final List<EmiStack> fluidStacks;

        QuenchEmiRecipe(EmiRecipeCategory category, AveraCompatRecipes.QuenchEntry entry) {
            super(category, syntheticId("quench_" + entry.id()), 172, 56);
            this.entry = entry;
            this.weaponIngredient = itemChoices(entry.eligibleWeapons());
            this.inputs.add(this.weaponIngredient);
            var fluids = new java.util.ArrayList<EmiStack>(2);
            if (entry.inorganicMb() > 0) {
                EmiStack es = EmiStack.of(AveraCompatRecipes.inorganicFluid(), entry.inorganicMb());
                fluids.add(es);
                this.inputs.add(es);
            }
            if (entry.organicMb() > 0) {
                EmiStack es = EmiStack.of(AveraCompatRecipes.organicFluid(), entry.organicMb());
                fluids.add(es);
                this.inputs.add(es);
            }
            this.fluidStacks = List.copyOf(fluids);
            if (!entry.eligibleWeapons().isEmpty()) {
                this.outputs.add(EmiStack.of(entry.eligibleWeapons().get(0)));
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(weaponIngredient, 6, 6);
            int fx = 28;
            for (EmiStack fl : fluidStacks) {
                widgets.addTank(fl, fx, 6, 18, 18, Math.max(100, (int) fl.getAmount()));
                fx += 20;
            }
            widgets.addFillingArrow(72, 6, Math.max(500, entry.durationTicks() * 50));
            if (!outputs.isEmpty()) {
                widgets.addSlot(weaponIngredient, 102, 6).recipeContext(this);
            }
            Component label =
                    Component.translatable(entry.displayNameKey())
                            .append(Component.literal(" "))
                            .append(
                                    Component.translatable(
                                            "jei.avera.quench.level", entry.level()));
            widgets.addText(label, 6, 30, 0xFF3A1E7A, false);
            widgets.addText(
                    Component.literal(
                            AveraGuiHelper.formatInt(entry.totalEu())
                                    + " EU | "
                                    + entry.durationTicks()
                                    + "t | "
                                    + AveraCompatRecipes.formatFluidPair(
                                            entry.inorganicMb(), entry.organicMb())),
                    6,
                    42,
                    0xFF283240,
                    false);
        }
    }
}

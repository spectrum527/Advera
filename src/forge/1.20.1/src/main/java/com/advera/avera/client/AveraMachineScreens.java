package com.advera.avera.client;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.machine.ManaAssemblerMenu;
import com.advera.avera.machine.ManaBombMakerMenu;
import com.advera.avera.machine.ManaCasterMenu;
import com.advera.avera.machine.ManaFluidGeneratorMenu;
import com.advera.avera.machine.MoldPressMenu;
import com.advera.avera.machine.SolarManaConverterMenu;
import com.advera.avera.machine.ThermalManaConverterMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Client GUI screens for the 7 non-button Advera machines on Forge 1.20.1, matching {@code
 * gui_coordinates.json}.
 */
public final class AveraMachineScreens {

    private AveraMachineScreens() {}

    public static final class SolarConverterScreen
            extends AveraMachineScreen<SolarManaConverterMenu> {

        public SolarConverterScreen(SolarManaConverterMenu menu, Inventory inv, Component title) {
            super(menu, inv, title, AveraConstants.SOLAR_MANA_CONVERTER_PATH, 176, 166);
        }

        @Override
        protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
            drawBasePanel(gg);
            drawDynamicFluidTank(
                    gg,
                    61,
                    22,
                    12,
                    50,
                    206,
                    0,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
            drawDynamicFluidTank(
                    gg,
                    79,
                    22,
                    12,
                    50,
                    206,
                    0,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
            drawHorizontalBar(gg, 32, 34, 24, 15, 178, 0, menu.progress(), menu.maxProgress());
            gg.blit(texture, leftPos + 13, topPos + 49, 178, menu.hasSunlight() ? 18 : 50, 14, 14);
            drawConverterRouting(
                    gg,
                    ConverterRoutingLayout.SOLAR_ORIGIN_X,
                    ConverterRoutingLayout.SOLAR_ORIGIN_Y,
                    menu.fluidRouting(),
                    mouseX,
                    mouseY);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (ConverterRoutingLayout.handleClick(
                    menu.blockEntity().getBlockPos(),
                    ConverterRoutingLayout.SOLAR_ORIGIN_X,
                    ConverterRoutingLayout.SOLAR_ORIGIN_Y,
                    (int) Math.floor(mouseX - leftPos),
                    (int) Math.floor(mouseY - topPos),
                    button)) {
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
            if (renderConverterRoutingTooltip(
                    gg,
                    ConverterRoutingLayout.SOLAR_ORIGIN_X,
                    ConverterRoutingLayout.SOLAR_ORIGIN_Y,
                    menu.fluidRouting(),
                    menu.facing(),
                    menu.tank0FluidId(),
                    menu.inorganicMb(),
                    menu.tank1FluidId(),
                    menu.organicMb(),
                    AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                    mouseX,
                    mouseY)) {
                return;
            }
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    59,
                    20,
                    16,
                    54,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    77,
                    20,
                    16,
                    54,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
            if (isHoveringBox(13, 49, 14, 14, mouseX, mouseY)) {
                gg.renderTooltip(
                        font,
                        Component.translatable(
                                menu.hasSunlight() ? "gui.avera.sun.lit" : "gui.avera.sun.blocked"),
                        mouseX,
                        mouseY);
            }
        }
    }

    public static final class ThermalConverterScreen
            extends AveraMachineScreen<ThermalManaConverterMenu> {

        public ThermalConverterScreen(
                ThermalManaConverterMenu menu, Inventory inv, Component title) {
            super(menu, inv, title, AveraConstants.THERMAL_MANA_CONVERTER_PATH, 176, 166);
        }

        @Override
        protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
            drawBasePanel(gg);
            drawVerticalBar(
                    gg,
                    9,
                    22,
                    8,
                    50,
                    178,
                    18,
                    menu.heatBuffer(),
                    ThermalConverterEngine.MAX_HEAT_BUFFER);
            drawDynamicFluidTank(
                    gg,
                    69,
                    22,
                    12,
                    50,
                    208,
                    0,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
            drawDynamicFluidTank(
                    gg,
                    87,
                    22,
                    12,
                    50,
                    208,
                    0,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
            drawHorizontalBar(gg, 41, 34, 24, 15, 178, 0, menu.progress(), menu.maxProgress());
            gg.blit(texture, leftPos + 23, topPos + 49, 190, menu.heatRate() > 0 ? 18 : 34, 14, 14);
            drawConverterRouting(
                    gg,
                    ConverterRoutingLayout.THERMAL_ORIGIN_X,
                    ConverterRoutingLayout.THERMAL_ORIGIN_Y,
                    menu.fluidRouting(),
                    mouseX,
                    mouseY);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (ConverterRoutingLayout.handleClick(
                    menu.blockEntity().getBlockPos(),
                    ConverterRoutingLayout.THERMAL_ORIGIN_X,
                    ConverterRoutingLayout.THERMAL_ORIGIN_Y,
                    (int) Math.floor(mouseX - leftPos),
                    (int) Math.floor(mouseY - topPos),
                    button)) {
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
            if (renderConverterRoutingTooltip(
                    gg,
                    ConverterRoutingLayout.THERMAL_ORIGIN_X,
                    ConverterRoutingLayout.THERMAL_ORIGIN_Y,
                    menu.fluidRouting(),
                    menu.facing(),
                    menu.tank0FluidId(),
                    menu.inorganicMb(),
                    menu.tank1FluidId(),
                    menu.organicMb(),
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                    mouseX,
                    mouseY)) {
                return;
            }
            if (isHoveringBox(7, 20, 12, 54, mouseX, mouseY)) {
                gg.renderTooltip(
                        font,
                        Component.translatable(
                                "gui.avera.heat",
                                menu.heatBuffer(),
                                ThermalConverterEngine.MAX_HEAT_BUFFER),
                        mouseX,
                        mouseY);
            }
            if (isHoveringBox(23, 49, 14, 14, mouseX, mouseY)) {
                gg.renderTooltip(
                        font,
                        Component.translatable("gui.avera.heat_rate", menu.heatRate()),
                        mouseX,
                        mouseY);
            }
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    67,
                    20,
                    16,
                    54,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    85,
                    20,
                    16,
                    54,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
        }
    }

    public static final class ManaGeneratorScreen
            extends AveraMachineScreen<ManaFluidGeneratorMenu> {

        public ManaGeneratorScreen(ManaFluidGeneratorMenu menu, Inventory inv, Component title) {
            super(menu, inv, title, AveraConstants.MANA_FLUID_GENERATOR_PATH, 176, 166);
        }

        @Override
        protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
            drawBasePanel(gg);
            drawDynamicFluidTank(
                    gg,
                    14,
                    22,
                    16,
                    50,
                    208,
                    32,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.GENERATOR_TANK_CAPACITY);
            drawDynamicFluidTank(
                    gg,
                    38,
                    22,
                    16,
                    50,
                    208,
                    32,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.GENERATOR_TANK_CAPACITY);
            drawHorizontalBar(gg, 64, 58, 44, 10, 178, 0, menu.storedEu(), menu.maxEu());
            int iconU =
                    switch (menu.mode()) {
                        case IDLE -> 178;
                        case INORGANIC_BURST -> 194;
                        case ORGANIC_ENDURANCE -> 210;
                        case DUAL_RESONANCE -> 226;
                    };
            gg.blit(texture, leftPos + 79, topPos + 28, iconU, 14, 14, 14);
            if (menu.storedEu() > 0) {
                gg.blit(texture, leftPos + 120, topPos + 22, 178, 32, 14, 14);
            }
        }

        @Override
        protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    12,
                    20,
                    20,
                    54,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.GENERATOR_TANK_CAPACITY);
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    36,
                    20,
                    20,
                    54,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.GENERATOR_TANK_CAPACITY);
            renderEnergyTooltip(gg, mouseX, mouseY, 62, 56, 48, 14, menu.storedEu(), menu.maxEu());
            if (isHoveringBox(62, 20, 48, 30, mouseX, mouseY)) {
                var activeFuel = menu.activeFuel();
                Component tip;
                if (activeFuel.isPresent()) {
                    tip =
                            Component.translatable(
                                    activeFuel.get().displayKey(), activeFuel.get().euPerTick());
                } else {
                    String modeKey =
                            switch (menu.mode()) {
                                case IDLE -> "gui.avera.generator.idle";
                                case INORGANIC_BURST -> "gui.avera.generator.inorganic";
                                case ORGANIC_ENDURANCE -> "gui.avera.generator.organic";
                                case DUAL_RESONANCE -> "gui.avera.generator.resonance";
                            };
                    tip = Component.translatable(modeKey);
                }
                gg.renderTooltip(font, tip, mouseX, mouseY);
            }
        }
    }

    public static final class MoldPressScreen extends AveraMachineScreen<MoldPressMenu> {

        public MoldPressScreen(MoldPressMenu menu, Inventory inv, Component title) {
            super(menu, inv, title, AveraConstants.MOLD_PRESS_PATH, 176, 166);
        }

        @Override
        protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
            drawBasePanel(gg);
            drawVerticalBar(gg, 12, 22, 10, 50, 178, 18, menu.storedEu(), menu.maxEu());
            drawHorizontalBar(gg, 62, 38, 24, 15, 178, 0, menu.progress(), menu.maxProgress());
        }

        @Override
        protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
            renderEnergyTooltip(gg, mouseX, mouseY, 10, 20, 14, 54, menu.storedEu(), menu.maxEu());
        }
    }

    public static final class ManaCasterScreen extends AveraMachineScreen<ManaCasterMenu> {

        public ManaCasterScreen(ManaCasterMenu menu, Inventory inv, Component title) {
            super(menu, inv, title, AveraConstants.MANA_CASTER_PATH, 176, 166);
        }

        @Override
        protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
            drawBasePanel(gg);
            drawVerticalBar(gg, 10, 22, 8, 50, 178, 18, menu.storedEu(), menu.maxEu());
            drawDynamicFluidTank(
                    gg,
                    24,
                    22,
                    12,
                    50,
                    190,
                    18,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
            drawDynamicFluidTank(
                    gg,
                    42,
                    22,
                    12,
                    50,
                    190,
                    18,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
            drawHorizontalBar(gg, 84, 22, 24, 15, 178, 0, menu.progress(), menu.maxProgress());
        }

        @Override
        protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
            renderEnergyTooltip(gg, mouseX, mouseY, 8, 20, 12, 54, menu.storedEu(), menu.maxEu());
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    22,
                    20,
                    16,
                    54,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    40,
                    20,
                    16,
                    54,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
        }
    }

    public static final class ManaAssemblerScreen extends AveraMachineScreen<ManaAssemblerMenu> {

        public ManaAssemblerScreen(ManaAssemblerMenu menu, Inventory inv, Component title) {
            super(menu, inv, title, AveraConstants.MANA_ASSEMBLER_PATH, 176, 166);
        }

        @Override
        protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
            drawBasePanel(gg);
            drawVerticalBar(gg, 10, 22, 8, 50, 178, 18, menu.storedEu(), menu.maxEu());
            drawDynamicFluidTank(
                    gg,
                    24,
                    22,
                    12,
                    50,
                    190,
                    18,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
            drawDynamicFluidTank(
                    gg,
                    42,
                    22,
                    12,
                    50,
                    190,
                    18,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
            drawHorizontalBar(gg, 82, 22, 24, 15, 178, 0, menu.progress(), menu.maxProgress());
        }

        @Override
        protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
            renderEnergyTooltip(gg, mouseX, mouseY, 8, 20, 12, 54, menu.storedEu(), menu.maxEu());
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    22,
                    20,
                    16,
                    54,
                    menu.tank0FluidId(),
                    AveraConstants.INORGANIC_MANA_PROPS,
                    menu.inorganicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    40,
                    20,
                    16,
                    54,
                    menu.tank1FluidId(),
                    AveraConstants.ORGANIC_MANA_PROPS,
                    menu.organicMb(),
                    AveraConstants.FABRICATOR_TANK_CAPACITY);
        }
    }

    public static final class ManaBombMakerScreen extends AveraMachineScreen<ManaBombMakerMenu> {

        public ManaBombMakerScreen(ManaBombMakerMenu menu, Inventory inv, Component title) {
            super(menu, inv, title, AveraConstants.MANA_BOMB_MAKER_PATH, 176, 166);
        }

        @Override
        protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
            drawBasePanel(gg);
            drawVerticalBar(gg, 12, 22, 10, 50, 178, 18, menu.storedEu(), menu.maxEu());
            drawDynamicFluidTank(
                    gg,
                    34,
                    22,
                    16,
                    50,
                    192,
                    18,
                    menu.tankFluidId(),
                    AveraConstants.UNSTABLE_MANA_PROPS,
                    menu.unstableMb(),
                    AveraConstants.BOMB_MAKER_TANK_CAPACITY);
            drawHorizontalBar(gg, 62, 39, 24, 15, 178, 0, menu.progress(), menu.maxProgress());
        }

        @Override
        protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
            renderEnergyTooltip(gg, mouseX, mouseY, 10, 20, 14, 54, menu.storedEu(), menu.maxEu());
            renderDynamicTankTooltip(
                    gg,
                    mouseX,
                    mouseY,
                    32,
                    20,
                    20,
                    54,
                    menu.tankFluidId(),
                    AveraConstants.UNSTABLE_MANA_PROPS,
                    menu.unstableMb(),
                    AveraConstants.BOMB_MAKER_TANK_CAPACITY);
        }
    }
}

package com.advera.avera.gui;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraScreenBase;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Screen for {@code avera:thermal_mana_converter}. */
public final class ThermalManaConverterScreen extends AveraScreenBase<ThermalManaConverterMenu> {

    private static final String TEX = "textures/gui/thermal_mana_converter.png";
    private static final int ROUTING_X = 103;
    private static final int ROUTING_Y = 23;

    public ThermalManaConverterScreen(
            ThermalManaConverterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);

        // HU bar [9, 22, 8, 50]
        AveraGuiHelper.drawVerticalBar(
                canvas,
                TEX,
                menu.heatBuffer(),
                ThermalConverterEngine.MAX_HEAT_BUFFER,
                9,
                22,
                8,
                50,
                178,
                18);

        // Flame indicator [23, 49, 14, 14]
        canvas.blit(TEX, 23, 49, 190, menu.lastHeatRate() > 0 ? 18 : 34, 14, 14);

        // Progress arrow [41, 34, 24, 15]
        AveraGuiHelper.drawHorizontalBar(
                canvas,
                TEX,
                menu.heatProgress(),
                ThermalConverterEngine.HEAT_PER_OPERATION,
                41,
                34,
                24,
                15,
                178,
                0);

        // Dual 16B tanks
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                menu.tank0FluidId(),
                menu.inorganicMb(),
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                69,
                22,
                12,
                50,
                208,
                0);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                menu.tank1FluidId(),
                menu.organicMb(),
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                87,
                22,
                12,
                50,
                208,
                0);

        ConverterFluidRoutingWidget.draw(
                canvas, ROUTING_X, ROUTING_Y, menu.fluidRouting(), relMouseX, relMouseY);
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected boolean handleMouseClick(int relX, int relY, int button) {
        return ConverterFluidRoutingWidget.handleClick(
                menu.machinePos(), ROUTING_X, ROUTING_Y, relX, relY, button);
    }

    @Override
    protected void drawTooltips(
            AveraCanvas canvas, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (ConverterFluidRoutingWidget.renderTooltips(
                canvas,
                ROUTING_X,
                ROUTING_Y,
                menu.fluidRouting(),
                menu.facing(),
                menu.tank0FluidId(),
                menu.inorganicMb(),
                menu.tank1FluidId(),
                menu.organicMb(),
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                relMouseX,
                relMouseY,
                screenX,
                screenY)) {
            return;
        }
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 7, 20, 12, 54)) {
            canvas.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.avera.heat",
                                    AveraGuiHelper.formatInt(menu.heatBuffer()),
                                    AveraGuiHelper.formatInt(
                                            ThermalConverterEngine.MAX_HEAT_BUFFER)),
                            Component.translatable(
                                    "gui.avera.heat_rate",
                                    AveraGuiHelper.formatInt(menu.lastHeatRate()))),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 23, 49, 14, 14)) {
            canvas.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.avera.heat_rate",
                                    AveraGuiHelper.formatInt(menu.lastHeatRate()))),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 67, 20, 16, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            menu.tank0FluidId(),
                            menu.inorganicMb(),
                            AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 85, 20, 16, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            menu.tank1FluidId(),
                            menu.organicMb(),
                            AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        }
    }
}

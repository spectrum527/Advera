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

    public ThermalManaConverterScreen(
            ThermalManaConverterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);

        // HU bar [12, 22, 10, 50]
        AveraGuiHelper.drawVerticalBar(
                canvas,
                TEX,
                menu.heatBuffer(),
                ThermalConverterEngine.MAX_HEAT_BUFFER,
                12,
                22,
                10,
                50,
                178,
                18);

        // Flame indicator [30, 50, 14, 14]
        canvas.blit(TEX, 30, 50, 192, menu.lastHeatRate() > 0 ? 18 : 34, 14, 14);

        // Progress arrow [52, 34, 24, 15]
        AveraGuiHelper.drawHorizontalBar(
                canvas,
                TEX,
                menu.heatProgress(),
                ThermalConverterEngine.HEAT_PER_OPERATION,
                52,
                34,
                24,
                15,
                178,
                0);

        // Dual 16B tanks
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.INORGANIC_MANA_ID,
                menu.inorganicMb(),
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                84,
                22,
                16,
                50,
                208,
                0);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.ORGANIC_MANA_ID,
                menu.organicMb(),
                AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                110,
                22,
                16,
                50,
                208,
                0);
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected void drawTooltips(
            AveraCanvas canvas, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 10, 20, 14, 54)) {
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
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 30, 50, 14, 14)) {
            canvas.renderTooltip(
                    List.of(
                            Component.translatable(
                                    "gui.avera.heat_rate",
                                    AveraGuiHelper.formatInt(menu.lastHeatRate()))),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 82, 20, 20, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.INORGANIC_MANA_ID,
                            menu.inorganicMb(),
                            AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 108, 20, 20, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.ORGANIC_MANA_ID,
                            menu.organicMb(),
                            AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        }
    }
}

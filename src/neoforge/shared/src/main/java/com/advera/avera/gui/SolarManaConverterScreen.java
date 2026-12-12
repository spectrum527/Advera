package com.advera.avera.gui;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraScreenBase;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Screen for {@code avera:solar_mana_converter}. */
public final class SolarManaConverterScreen extends AveraScreenBase<SolarManaConverterMenu> {

    private static final String TEX = "textures/gui/solar_mana_converter.png";
    private static final int ROUTING_X = 120;
    private static final int ROUTING_Y = 23;

    public SolarManaConverterScreen(SolarManaConverterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);

        // Sun indicator [13, 49, 14, 14]
        int sun = menu.sunState();
        int sunV = sun == 1 ? 18 : (sun == 2 ? 50 : 34);
        canvas.blit(TEX, 13, 49, 178, sunV, 14, 14);

        // Progress arrow [32, 34, 24, 15]
        AveraGuiHelper.drawHorizontalBar(
                canvas, TEX, menu.progressTicks(), menu.totalTicks(), 32, 34, 24, 15, 178, 0);

        // Dual 8B tanks
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                menu.tank0FluidId(),
                menu.inorganicMb(),
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                61,
                22,
                12,
                50,
                206,
                0);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                menu.tank1FluidId(),
                menu.organicMb(),
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                79,
                22,
                12,
                50,
                206,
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
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                relMouseX,
                relMouseY,
                screenX,
                screenY)) {
            return;
        }
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 59, 20, 16, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            menu.tank0FluidId(),
                            menu.inorganicMb(),
                            AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 77, 20, 16, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            menu.tank1FluidId(),
                            menu.organicMb(),
                            AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 13, 49, 14, 14)) {
            canvas.renderTooltip(
                    List.of(
                            Component.translatable(
                                    menu.sunState() == 1
                                            ? "gui.avera.sun.lit"
                                            : "gui.avera.sun.blocked")),
                    screenX,
                    screenY);
        }
    }
}

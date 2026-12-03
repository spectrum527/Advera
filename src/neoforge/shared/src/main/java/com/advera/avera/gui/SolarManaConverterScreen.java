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

    public SolarManaConverterScreen(SolarManaConverterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);

        // Sun indicator [26, 48, 14, 14]
        int sun = menu.sunState();
        int sunV = sun == 1 ? 18 : (sun == 2 ? 50 : 34);
        canvas.blit(TEX, 26, 48, 178, sunV, 14, 14);

        // Progress arrow [50, 34, 24, 15]
        AveraGuiHelper.drawHorizontalBar(
                canvas, TEX, menu.progressTicks(), menu.totalTicks(), 50, 34, 24, 15, 178, 0);

        // Dual 8B tanks
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.INORGANIC_MANA_ID,
                menu.inorganicMb(),
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                84,
                22,
                16,
                50,
                206,
                0);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.ORGANIC_MANA_ID,
                menu.organicMb(),
                AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                110,
                22,
                16,
                50,
                206,
                0);
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected void drawTooltips(
            AveraCanvas canvas, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 82, 20, 20, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.INORGANIC_MANA_ID,
                            menu.inorganicMb(),
                            AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 108, 20, 20, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.ORGANIC_MANA_ID,
                            menu.organicMb(),
                            AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 26, 48, 14, 14)) {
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

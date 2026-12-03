package com.advera.avera.gui;

import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraScreenBase;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Screen for {@code avera:mold_press}. */
public final class MoldPressScreen extends AveraScreenBase<MoldPressMenu> {

    private static final String TEX = "textures/gui/mold_press.png";

    public MoldPressScreen(MoldPressMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);
        AveraGuiHelper.drawVerticalBar(
                canvas, TEX, menu.storedEu(), menu.euCapacity(), 12, 22, 10, 50, 178, 18);
        AveraGuiHelper.drawHorizontalBar(
                canvas, TEX, menu.progressTicks(), menu.totalTicks(), 62, 38, 24, 15, 178, 0);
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
                    AveraGuiHelper.energyTooltip(menu.storedEu(), menu.euCapacity()),
                    screenX,
                    screenY);
        }
    }
}

package com.advera.avera.gui;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraScreenBase;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Screen for {@code avera:mana_assembler}. */
public final class ManaAssemblerScreen extends AveraScreenBase<ManaAssemblerMenu> {

    private static final String TEX = "textures/gui/mana_assembler.png";

    public ManaAssemblerScreen(ManaAssemblerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);
        AveraGuiHelper.drawVerticalBar(
                canvas, TEX, menu.storedEu(), menu.euCapacity(), 10, 22, 8, 50, 178, 18);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.INORGANIC_MANA_ID,
                menu.inorganicMb(),
                AveraConstants.FABRICATOR_TANK_CAPACITY,
                24,
                22,
                12,
                50,
                190,
                18);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.ORGANIC_MANA_ID,
                menu.organicMb(),
                AveraConstants.FABRICATOR_TANK_CAPACITY,
                42,
                22,
                12,
                50,
                190,
                18);
        AveraGuiHelper.drawHorizontalBar(
                canvas, TEX, menu.progressTicks(), menu.totalTicks(), 82, 22, 24, 15, 178, 0);
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected void drawTooltips(
            AveraCanvas canvas, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 8, 20, 12, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.energyTooltip(menu.storedEu(), menu.euCapacity()),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 22, 20, 16, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.INORGANIC_MANA_ID,
                            menu.inorganicMb(),
                            AveraConstants.FABRICATOR_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 40, 20, 16, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.ORGANIC_MANA_ID,
                            menu.organicMb(),
                            AveraConstants.FABRICATOR_TANK_CAPACITY),
                    screenX,
                    screenY);
        }
    }
}

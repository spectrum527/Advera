package com.advera.avera.client;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.machine.ManaQuencherMenu;
import com.advera.avera.network.AveraNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Interactive GUI screen for {@code avera:mana_quencher} on Forge 1.20.1, matching {@code
 * gui_coordinates.json}.
 */
public final class ManaQuencherScreen extends AveraMachineScreen<ManaQuencherMenu> {

    private static final int TOGGLE_X = 70;
    private static final int TOGGLE_Y = 20;
    private static final int TOGGLE_W = 58;
    private static final int TOGGLE_H = 16;

    public ManaQuencherScreen(ManaQuencherMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, AveraConstants.MANA_QUENCHER_PATH, 176, 166);
    }

    @Override
    protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
        drawBasePanel(gg);
        drawVerticalBar(gg, 10, 22, 8, 50, 178, 18, menu.storedEu(), menu.maxEu());
        drawFluidTank(
                gg,
                26,
                22,
                14,
                50,
                190,
                18,
                AveraConstants.INORGANIC_MANA_PROPS,
                menu.inorganicMb(),
                AveraConstants.QUENCHER_TANK_CAPACITY);
        drawFluidTank(
                gg,
                48,
                22,
                14,
                50,
                190,
                18,
                AveraConstants.ORGANIC_MANA_PROPS,
                menu.organicMb(),
                AveraConstants.QUENCHER_TANK_CAPACITY);
        drawHorizontalBar(gg, 98, 46, 24, 15, 178, 0, menu.progress(), menu.maxProgress());

        QuenchRecipe recipe = menu.targetRecipe();
        boolean isDecay = AveraConstants.DECAY_ID.equals(recipe.enchantmentId());
        gg.blit(
                texture,
                leftPos + TOGGLE_X,
                topPos + TOGGLE_Y,
                178,
                isDecay ? 90 : 72,
                TOGGLE_W,
                TOGGLE_H);
        Component label = Component.translatable(recipe.displayNameKey());
        String trimmed = font.plainSubstrByWidth(label.getString(), TOGGLE_W - 6);
        int tw = font.width(trimmed);
        gg.drawString(
                font,
                trimmed,
                leftPos + TOGGLE_X + (TOGGLE_W - tw) / 2,
                topPos + TOGGLE_Y + 4,
                0xFFFFFF,
                false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0
                && isHoveringBox(
                        TOGGLE_X, TOGGLE_Y, TOGGLE_W, TOGGLE_H, (int) mouseX, (int) mouseY)) {
            AveraNetwork.sendToServer(
                    new AveraNetwork.QuencherTogglePacket(menu.blockEntity().getBlockPos()));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderCustomTooltips(GuiGraphics gg, int mouseX, int mouseY) {
        renderEnergyTooltip(gg, mouseX, mouseY, 8, 20, 12, 54, menu.storedEu(), menu.maxEu());
        renderTankTooltip(
                gg,
                mouseX,
                mouseY,
                24,
                20,
                18,
                54,
                AveraConstants.INORGANIC_MANA_PROPS,
                menu.inorganicMb(),
                AveraConstants.QUENCHER_TANK_CAPACITY);
        renderTankTooltip(
                gg,
                mouseX,
                mouseY,
                46,
                20,
                18,
                54,
                AveraConstants.ORGANIC_MANA_PROPS,
                menu.organicMb(),
                AveraConstants.QUENCHER_TANK_CAPACITY);
        if (isHoveringBox(TOGGLE_X, TOGGLE_Y, TOGGLE_W, TOGGLE_H, mouseX, mouseY)) {
            QuenchRecipe recipe = menu.targetRecipe();
            Component tip;
            if (AveraConstants.ARCANE_STRIKE_ID.equals(recipe.enchantmentId())) {
                tip = Component.translatable("gui.avera.quencher.target.arcane_strike");
            } else if (AveraConstants.DECAY_ID.equals(recipe.enchantmentId())) {
                tip = Component.translatable("gui.avera.quencher.target.decay");
            } else {
                tip =
                        Component.translatable(
                                "gui.avera.quencher.target",
                                Component.translatable(recipe.displayNameKey()));
            }
            gg.renderTooltip(font, tip, mouseX, mouseY);
        }
    }
}

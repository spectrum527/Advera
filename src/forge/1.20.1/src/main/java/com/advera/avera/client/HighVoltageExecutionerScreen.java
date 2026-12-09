package com.advera.avera.client;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.machine.HighVoltageExecutionerMenu;
import com.advera.avera.network.AveraNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Interactive GUI screen for {@code avera:high_voltage_executioner} on Forge 1.20.1, matching
 * {@code gui_coordinates.json}.
 */
public final class HighVoltageExecutionerScreen
        extends AveraMachineScreen<HighVoltageExecutionerMenu> {

    private static final int MODE_X = 118;
    private static final int MODE_Y = 17;
    private static final int MODE_W = 52;
    private static final int MODE_H = 12;

    private static final int[] LOOT_X = {118, 131, 144, 157};
    private static final int LOOT_Y = 31;
    private static final int LOOT_W = 12;
    private static final int LOOT_H = 10;

    public HighVoltageExecutionerScreen(
            HighVoltageExecutionerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH, 176, 166);
    }

    @Override
    protected void renderBg(GuiGraphics gg, float partialTick, int mouseX, int mouseY) {
        drawBasePanel(gg);
        drawVerticalBar(gg, 10, 22, 8, 50, 178, 0, menu.storedEu(), menu.maxEu());
        drawDynamicFluidTank(
                gg,
                24,
                22,
                12,
                50,
                190,
                0,
                menu.tank0FluidId(),
                AveraConstants.INORGANIC_MANA_PROPS,
                menu.inorganicMb(),
                AveraConstants.EXECUTIONER_TANK_CAPACITY);
        drawDynamicFluidTank(
                gg,
                42,
                22,
                12,
                50,
                190,
                0,
                menu.tank1FluidId(),
                AveraConstants.ORGANIC_MANA_PROPS,
                menu.organicMb(),
                AveraConstants.EXECUTIONER_TANK_CAPACITY);

        boolean isFluid = menu.mode() == ExecutionMode.FLUID_HARVEST;
        gg.blit(texture, leftPos + MODE_X, topPos + MODE_Y, 178, isFluid ? 68 : 54, MODE_W, MODE_H);

        int activeLooting = menu.lootingLevel();
        for (int lv = 0; lv < 4; lv++) {
            boolean on = !isFluid && lv == activeLooting;
            gg.blit(
                    texture,
                    leftPos + LOOT_X[lv],
                    topPos + LOOT_Y,
                    on ? 192 : 178,
                    82,
                    LOOT_W,
                    LOOT_H);
            gg.drawString(
                    font,
                    Integer.toString(lv),
                    leftPos + LOOT_X[lv] + 3,
                    topPos + LOOT_Y + 1,
                    on ? 0xFFFFFF : 0xB0C4D4,
                    false);
        }

        Component modeLabel =
                Component.translatable(
                        isFluid
                                ? "gui.avera.executioner.mode.fluid"
                                : "gui.avera.executioner.mode.loot");
        int tw = font.width(modeLabel);
        gg.drawString(
                font,
                modeLabel,
                leftPos + MODE_X + (MODE_W - tw) / 2,
                topPos + MODE_Y + 2,
                0xFFFFFF,
                false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int mx = (int) mouseX;
            int my = (int) mouseY;
            if (isHoveringBox(MODE_X, MODE_Y, MODE_W, MODE_H, mx, my)) {
                AveraNetwork.sendToServer(
                        new AveraNetwork.ExecutionerActionPacket(
                                menu.blockEntity().getBlockPos(), true, -1));
                return true;
            }
            for (int lv = 0; lv < 4; lv++) {
                if (isHoveringBox(LOOT_X[lv], LOOT_Y, LOOT_W, LOOT_H, mx, my)) {
                    AveraNetwork.sendToServer(
                            new AveraNetwork.ExecutionerActionPacket(
                                    menu.blockEntity().getBlockPos(), false, lv));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
                AveraConstants.EXECUTIONER_TANK_CAPACITY);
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
                AveraConstants.EXECUTIONER_TANK_CAPACITY);
        for (int lv = 0; lv < 4; lv++) {
            if (isHoveringBox(LOOT_X[lv], LOOT_Y, LOOT_W, LOOT_H, mouseX, mouseY)) {
                int eu = ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.LOOT_DROP, lv);
                gg.renderTooltip(
                        font,
                        Component.translatable("gui.avera.executioner.looting", lv, eu),
                        mouseX,
                        mouseY);
            }
        }
    }
}

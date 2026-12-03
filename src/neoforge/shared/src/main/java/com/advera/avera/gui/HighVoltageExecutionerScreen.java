package com.advera.avera.gui;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.network.AveraMachineActionPayload;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraClientPlatform;
import com.advera.avera.platform.AveraScreenBase;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Interactive screen for {@code avera:high_voltage_executioner}. */
public final class HighVoltageExecutionerScreen
        extends AveraScreenBase<HighVoltageExecutionerMenu> {

    private static final String TEX = "textures/gui/high_voltage_executioner.png";
    private static final int[] LOOTING_BTN_X = {118, 131, 144, 157};

    public HighVoltageExecutionerScreen(
            HighVoltageExecutionerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);

        AveraGuiHelper.drawVerticalBar(
                canvas, TEX, menu.storedEu(), menu.euCapacity(), 10, 22, 8, 50, 178, 0);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.INORGANIC_MANA_ID,
                menu.inorganicMb(),
                AveraConstants.EXECUTIONER_TANK_CAPACITY,
                24,
                22,
                12,
                50,
                190,
                0);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.ORGANIC_MANA_ID,
                menu.organicMb(),
                AveraConstants.EXECUTIONER_TANK_CAPACITY,
                42,
                22,
                12,
                50,
                190,
                0);

        // Mode toggle button [118, 17, 52, 12]
        boolean fluidMode = menu.mode() == ExecutionMode.FLUID_HARVEST;
        canvas.blit(TEX, 118, 17, 178, fluidMode ? 68 : 54, 52, 12);
        canvas.drawCenteredText(
                Component.translatable(
                        fluidMode
                                ? "gui.avera.executioner.mode.fluid"
                                : "gui.avera.executioner.mode.loot"),
                144,
                19,
                0xFFFFFFFF);

        // Looting 0..3 buttons [118/131/144/157, 31, 12, 10]
        int curLooting = menu.lootingLevel();
        for (int lvl = 0; lvl <= 3; lvl++) {
            boolean active = !fluidMode && curLooting == lvl;
            canvas.blit(TEX, LOOTING_BTN_X[lvl], 31, active ? 192 : 178, 82, 12, 10);
            canvas.drawCenteredText(
                    Integer.toString(lvl),
                    LOOTING_BTN_X[lvl] + 6,
                    32,
                    active ? 0xFFFFFFFF : 0xFFCCD6E0);
        }
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected boolean handleMouseClick(int relX, int relY, int button) {
        if (button != 0) {
            return false;
        }
        if (AveraGuiHelper.hitBox(relX, relY, 118, 17, 52, 12)) {
            AveraClientPlatform.sendToServer(
                    new AveraMachineActionPayload(
                            menu.machinePos(),
                            AveraMachineActionPayload.ACTION_EXECUTIONER_TOGGLE_MODE,
                            0,
                            ""));
            return true;
        }
        for (int lvl = 0; lvl <= 3; lvl++) {
            if (AveraGuiHelper.hitBox(relX, relY, LOOTING_BTN_X[lvl], 31, 12, 10)) {
                AveraClientPlatform.sendToServer(
                        new AveraMachineActionPayload(
                                menu.machinePos(),
                                AveraMachineActionPayload.ACTION_EXECUTIONER_SET_LOOTING,
                                lvl,
                                ""));
                return true;
            }
        }
        return false;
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
                            AveraConstants.EXECUTIONER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 40, 20, 16, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.ORGANIC_MANA_ID,
                            menu.organicMb(),
                            AveraConstants.EXECUTIONER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else {
            for (int lvl = 0; lvl <= 3; lvl++) {
                if (AveraGuiHelper.hitBox(relMouseX, relMouseY, LOOTING_BTN_X[lvl], 31, 12, 10)) {
                    int euCost =
                            ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.LOOT_DROP, lvl);
                    canvas.renderTooltip(
                            List.of(
                                    Component.translatable(
                                            "gui.avera.executioner.looting", lvl, euCost)),
                            screenX,
                            screenY);
                    return;
                }
            }
        }
    }
}

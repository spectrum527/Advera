package com.advera.avera.gui;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.network.AveraMachineActionPayload;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraClientPlatform;
import com.advera.avera.platform.AveraScreenBase;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Interactive screen for {@code avera:mana_quencher}. */
public final class ManaQuencherScreen extends AveraScreenBase<ManaQuencherMenu> {

    private static final String TEX = "textures/gui/mana_quencher.png";

    public ManaQuencherScreen(ManaQuencherMenu menu, Inventory inv, Component title) {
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
                AveraConstants.QUENCHER_TANK_CAPACITY,
                26,
                22,
                14,
                50,
                190,
                18);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                AveraConstants.ORGANIC_MANA_ID,
                menu.organicMb(),
                AveraConstants.QUENCHER_TANK_CAPACITY,
                48,
                22,
                14,
                50,
                190,
                18);

        // Target selector button [70, 20, 58, 16] cycling all registered QuenchRecipe entries
        QuenchRecipe recipe = menu.targetRecipe();
        boolean altStyle = (menu.targetRecipeIndex() % 2) == 1;
        canvas.blit(TEX, 70, 20, 178, altStyle ? 90 : 72, 58, 16);
        Component btnLabel;
        if (AveraConstants.ARCANE_STRIKE_ID.equals(recipe.enchantmentId())) {
            btnLabel = Component.translatable("gui.avera.quencher.target.arcane_strike");
        } else if (AveraConstants.DECAY_ID.equals(recipe.enchantmentId())) {
            btnLabel = Component.translatable("gui.avera.quencher.target.decay");
        } else {
            btnLabel =
                    Component.translatable(
                            "gui.avera.quencher.target",
                            Component.translatable(recipe.displayNameKey()));
        }
        canvas.drawCenteredText(btnLabel, 99, 24, 0xFFFFFFFF);

        // Progress bar [98, 46, 24, 15]
        AveraGuiHelper.drawHorizontalBar(
                canvas, TEX, menu.progressTicks(), menu.totalTicks(), 98, 46, 24, 15, 178, 0);
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected boolean handleMouseClick(int relX, int relY, int button) {
        if (button == 0 && AveraGuiHelper.hitBox(relX, relY, 70, 20, 58, 16)) {
            AveraClientPlatform.sendToServer(
                    new AveraMachineActionPayload(
                            menu.machinePos(),
                            AveraMachineActionPayload.ACTION_QUENCHER_TOGGLE_TARGET,
                            0,
                            ""));
            return true;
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
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 24, 20, 18, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.INORGANIC_MANA_ID,
                            menu.inorganicMb(),
                            AveraConstants.QUENCHER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 46, 20, 18, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            AveraConstants.ORGANIC_MANA_ID,
                            menu.organicMb(),
                            AveraConstants.QUENCHER_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 70, 20, 58, 16)) {
            QuenchRecipe recipe = menu.targetRecipe();
            Component desc;
            if (AveraConstants.ARCANE_STRIKE_ID.equals(recipe.enchantmentId())) {
                desc = Component.translatable("enchantment.avera.arcane_strike.desc");
            } else if (AveraConstants.DECAY_ID.equals(recipe.enchantmentId())) {
                desc = Component.translatable("enchantment.avera.decay.desc");
            } else {
                desc =
                        Component.translatable(recipe.displayNameKey())
                                .append(Component.literal(" (Max Lv." + recipe.maxLevel() + ")"));
            }
            canvas.renderTooltip(List.of(desc), screenX, screenY);
        }
    }
}

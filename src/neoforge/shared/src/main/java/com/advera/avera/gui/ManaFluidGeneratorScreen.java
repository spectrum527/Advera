package com.advera.avera.gui;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraScreenBase;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Screen for {@code avera:mana_fluid_generator}. */
public final class ManaFluidGeneratorScreen extends AveraScreenBase<ManaFluidGeneratorMenu> {

    private static final String TEX = "textures/gui/mana_fluid_generator.png";

    public ManaFluidGeneratorScreen(ManaFluidGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166);
    }

    @Override
    protected void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.blit(TEX, 0, 0, 0, 0, 176, 166);

        // Dual 16B dynamic fuel tanks
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                menu.tank0FluidId(),
                menu.inorganicMb(),
                AveraConstants.GENERATOR_TANK_CAPACITY,
                14,
                22,
                16,
                50,
                208,
                32);
        AveraGuiHelper.drawFluidTank(
                canvas,
                TEX,
                menu.tank1FluidId(),
                menu.organicMb(),
                AveraConstants.GENERATOR_TANK_CAPACITY,
                38,
                22,
                16,
                50,
                208,
                32);

        // Horizontal EU bar [64, 58, 44, 10]
        AveraGuiHelper.drawHorizontalBar(
                canvas, TEX, menu.storedEu(), menu.euCapacity(), 64, 58, 44, 10, 178, 0);

        // Resonance mode icon [79, 28, 14, 14]
        int modeU =
                switch (menu.mode()) {
                    case IDLE -> 178;
                    case INORGANIC_BURST -> 194;
                    case ORGANIC_ENDURANCE -> 210;
                    case DUAL_RESONANCE -> 226;
                };
        canvas.blit(TEX, 79, 28, modeU, 14, 14, 14);

        // Charge bolt indicator [120, 22, 14, 14]
        if (menu.storedEu() > 0) {
            canvas.blit(TEX, 120, 22, 178, 32, 14, 14);
        }
    }

    @Override
    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {
        canvas.drawCenteredText(title, 88, 6, 0xFF3A4450);
    }

    @Override
    protected void drawTooltips(
            AveraCanvas canvas, int relMouseX, int relMouseY, int screenX, int screenY) {
        if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 12, 20, 20, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            menu.tank0FluidId(),
                            menu.inorganicMb(),
                            AveraConstants.GENERATOR_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 36, 20, 20, 54)) {
            canvas.renderTooltip(
                    AveraGuiHelper.fluidTooltip(
                            menu.tank1FluidId(),
                            menu.organicMb(),
                            AveraConstants.GENERATOR_TANK_CAPACITY),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 62, 56, 48, 14)) {
            canvas.renderTooltip(
                    AveraGuiHelper.energyTooltip(menu.storedEu(), menu.euCapacity()),
                    screenX,
                    screenY);
        } else if (AveraGuiHelper.hitBox(relMouseX, relMouseY, 62, 20, 48, 30)) {
            Component line =
                    menu.activeFuel()
                            .map(fuel -> (Component) Component.translatable(fuel.displayKey()))
                            .orElseGet(
                                    () -> {
                                        String key =
                                                switch (menu.mode()) {
                                                    case IDLE -> "gui.avera.generator.idle";
                                                    case INORGANIC_BURST ->
                                                            "gui.avera.generator.inorganic";
                                                    case ORGANIC_ENDURANCE ->
                                                            "gui.avera.generator.organic";
                                                    case DUAL_RESONANCE ->
                                                            "gui.avera.generator.resonance";
                                                };
                                        return Component.translatable(key);
                                    });
            canvas.renderTooltip(List.of(line), screenX, screenY);
        }
    }
}

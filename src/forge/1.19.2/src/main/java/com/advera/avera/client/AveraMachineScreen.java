package com.advera.avera.client;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.machine.AveraBaseMachineMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;

/** Shared Forge 1.19.2 GUI screen helpers for bars, tanks, progress arrows, and hover tooltips. */
public abstract class AveraMachineScreen<M extends AveraBaseMachineMenu<?>>
        extends AbstractContainerScreen<M> {

    protected final ResourceLocation texture;

    protected AveraMachineScreen(
            M menu,
            Inventory playerInv,
            Component title,
            String textureName,
            int panelWidth,
            int panelHeight) {
        super(menu, playerInv, title);
        this.texture = AveraBridgePlatform.rl("textures/gui/" + textureName + ".png");
        this.imageWidth = panelWidth;
        this.imageHeight = panelHeight;
        this.inventoryLabelY = panelHeight - 94;
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        renderBackground(poseStack);
        super.render(poseStack, mouseX, mouseY, partialTick);
        renderTooltip(poseStack, mouseX, mouseY);
        renderCustomTooltips(poseStack, mouseX, mouseY);
    }

    protected void renderCustomTooltips(PoseStack poseStack, int mouseX, int mouseY) {}

    protected void bindPanelTexture() {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, texture);
    }

    protected void drawBasePanel(PoseStack poseStack) {
        bindPanelTexture();
        blit(poseStack, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    }

    protected void drawVerticalBar(
            PoseStack poseStack, int x, int y, int w, int h, int u, int v, int current, int max) {
        if (current <= 0 || max <= 0) {
            return;
        }
        int filled = Math.min(h, Math.max(1, (int) Math.round(((double) current / max) * h)));
        int dy = h - filled;
        bindPanelTexture();
        blit(poseStack, leftPos + x, topPos + y + dy, u, v + dy, w, filled);
    }

    protected void drawHorizontalBar(
            PoseStack poseStack, int x, int y, int w, int h, int u, int v, int current, int max) {
        if (current <= 0 || max <= 0) {
            return;
        }
        int filled = Math.min(w, Math.max(1, (int) Math.round(((double) current / max) * w)));
        bindPanelTexture();
        blit(poseStack, leftPos + x, topPos + y, u, v, filled, h);
    }

    protected void drawFluidTank(
            PoseStack poseStack,
            int x,
            int y,
            int w,
            int h,
            int overlayU,
            int overlayV,
            FluidProperties fluidProps,
            int amountMb,
            int capacityMb) {
        if (amountMb > 0 && capacityMb > 0) {
            int filled =
                    Math.min(
                            h, Math.max(1, (int) Math.round(((double) amountMb / capacityMb) * h)));
            int fillTop = topPos + y + (h - filled);
            fill(
                    poseStack,
                    leftPos + x,
                    fillTop,
                    leftPos + x + w,
                    topPos + y + h,
                    fluidProps.argbColor());
        }
        bindPanelTexture();
        blit(poseStack, leftPos + x, topPos + y, overlayU, overlayV, w, h);
    }

    protected void drawDynamicFluidTank(
            PoseStack poseStack,
            int x,
            int y,
            int w,
            int h,
            int overlayU,
            int overlayV,
            String fluidId,
            FluidProperties fallbackProps,
            int amountMb,
            int capacityMb) {
        if (amountMb > 0 && capacityMb > 0) {
            int filled =
                    Math.min(
                            h, Math.max(1, (int) Math.round(((double) amountMb / capacityMb) * h)));
            int fillTop = topPos + y + (h - filled);
            fill(
                    poseStack,
                    leftPos + x,
                    fillTop,
                    leftPos + x + w,
                    topPos + y + h,
                    resolveFluidColor(fluidId, fallbackProps));
        }
        bindPanelTexture();
        blit(poseStack, leftPos + x, topPos + y, overlayU, overlayV, w, h);
    }

    protected void renderDynamicTankTooltip(
            PoseStack poseStack,
            int mouseX,
            int mouseY,
            int relX,
            int relY,
            int w,
            int h,
            String fluidId,
            FluidProperties fallbackProps,
            int amountMb,
            int capacityMb) {
        if (!isHoveringBox(relX, relY, w, h, mouseX, mouseY)) {
            return;
        }
        Component line =
                amountMb > 0
                        ? Component.translatable(
                                "gui.avera.fluid",
                                resolveFluidName(fluidId, fallbackProps),
                                amountMb,
                                capacityMb)
                        : Component.translatable("gui.avera.fluid.empty", capacityMb);
        renderTooltip(poseStack, line, mouseX, mouseY);
    }

    private static int resolveFluidColor(String fluidId, FluidProperties fallback) {
        if (AveraConstants.INORGANIC_MANA_ID.equals(fluidId)) {
            return AveraConstants.INORGANIC_MANA_PROPS.argbColor();
        }
        if (AveraConstants.ORGANIC_MANA_ID.equals(fluidId)) {
            return AveraConstants.ORGANIC_MANA_PROPS.argbColor();
        }
        if (AveraConstants.UNSTABLE_MANA_ID.equals(fluidId)) {
            return AveraConstants.UNSTABLE_MANA_PROPS.argbColor();
        }
        if (AveraConstants.HEALING_HOT_SPRING_ID.equals(fluidId)) {
            return AveraConstants.HEALING_HOT_SPRING_PROPS.argbColor();
        }
        if (fluidId != null && !fluidId.isBlank()) {
            Fluid f = AveraBridgePlatform.findFluid(fluidId);
            if (f != Fluids.EMPTY) {
                int tint = IClientFluidTypeExtensions.of(f).getTintColor();
                if (tint != 0 && tint != -1) {
                    return (tint & 0xFF000000) == 0 ? (0xFF000000 | tint) : tint;
                }
            }
        }
        return fallback.argbColor();
    }

    private static Component resolveFluidName(String fluidId, FluidProperties fallback) {
        if (fluidId != null && !fluidId.isBlank()) {
            Fluid f = AveraBridgePlatform.findFluid(fluidId);
            if (f != Fluids.EMPTY) {
                return f.getFluidType().getDescription(new FluidStack(f, 1));
            }
            return Component.literal(fluidId);
        }
        return Component.translatable("fluid.avera." + fallback.path());
    }

    protected boolean isHoveringBox(int relX, int relY, int w, int h, int mouseX, int mouseY) {
        int gx = leftPos + relX;
        int gy = topPos + relY;
        return mouseX >= gx && mouseX < gx + w && mouseY >= gy && mouseY < gy + h;
    }

    protected void renderTankTooltip(
            PoseStack poseStack,
            int mouseX,
            int mouseY,
            int relX,
            int relY,
            int w,
            int h,
            FluidProperties fluidProps,
            int amountMb,
            int capacityMb) {
        if (!isHoveringBox(relX, relY, w, h, mouseX, mouseY)) {
            return;
        }
        Component line =
                amountMb > 0
                        ? Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera." + fluidProps.path()),
                                amountMb,
                                capacityMb)
                        : Component.translatable("gui.avera.fluid.empty", capacityMb);
        renderTooltip(poseStack, line, mouseX, mouseY);
    }

    protected void renderEnergyTooltip(
            PoseStack poseStack,
            int mouseX,
            int mouseY,
            int relX,
            int relY,
            int w,
            int h,
            int stored,
            int max) {
        if (isHoveringBox(relX, relY, w, h, mouseX, mouseY)) {
            renderTooltip(
                    poseStack,
                    Component.translatable("gui.avera.energy", stored, max),
                    mouseX,
                    mouseY);
        }
    }
}

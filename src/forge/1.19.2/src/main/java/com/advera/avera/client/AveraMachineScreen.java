package com.advera.avera.client;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterFluidRouting.OutputMode;
import com.advera.avera.machine.AveraBaseMachineMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.Direction;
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

    protected void drawConverterRouting(
            PoseStack ps,
            int originX,
            int originY,
            ConverterFluidRouting routing,
            int mouseX,
            int mouseY) {
        int relMouseX = mouseX - leftPos;
        int relMouseY = mouseY - topPos;
        int size = ConverterRoutingLayout.CELL_SIZE;
        for (int face = 0; face < ConverterFluidRouting.FACE_COUNT; face++) {
            int bx = originX + ConverterRoutingLayout.FACE_DX[face];
            int by = originY + ConverterRoutingLayout.FACE_DY[face];
            boolean hovered = ConverterRoutingLayout.hitCell(relMouseX, relMouseY, bx, by);
            drawRoutingFaceButton(
                    ps, leftPos + bx, topPos + by, size, face, routing.mode(face), hovered);
        }
        int rx = originX + ConverterRoutingLayout.RESET_DX;
        int ry = originY + ConverterRoutingLayout.RESET_DY;
        boolean resetHovered = ConverterRoutingLayout.hitCell(relMouseX, relMouseY, rx, ry);
        drawRoutingResetButton(
                ps, leftPos + rx, topPos + ry, size, routing.isDefault(), resetHovered);
    }

    private void drawRoutingFaceButton(
            PoseStack ps, int x0, int y0, int size, int face, OutputMode mode, boolean hovered) {
        int x1 = x0 + size;
        int y1 = y0 + size;
        boolean disabled = mode == OutputMode.NONE;

        fill(ps, x0, y0, x1, y1, hovered ? 0xFFDCE4EC : 0xFF181D24);
        if (disabled) {
            fill(ps, x0 + 1, y0 + 1, x1 - 1, y1 - 1, hovered ? 0xFF3B4452 : 0xFF2B333E);
            fill(ps, x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0xFF20262F);
            fill(ps, x0 + 1, y0 + 1, x0 + 2, y1 - 1, 0xFF20262F);
            fill(ps, x0 + 1, y1 - 2, x1 - 1, y1 - 1, 0xFF495363);
            fill(ps, x1 - 2, y0 + 1, x1 - 1, y1 - 1, 0xFF495363);
        } else {
            int faceCol = hovered ? 0xFFBECAD6 : 0xFFA6B3C0;
            int hi = hovered ? 0xFFEEF4FA : 0xFFDCE4EC;
            int sh = hovered ? 0xFF6B7A8C : 0xFF5A6675;
            fill(ps, x0 + 1, y0 + 1, x1 - 1, y1 - 1, faceCol);
            fill(ps, x0 + 1, y0 + 1, x1 - 1, y0 + 2, hi);
            fill(ps, x0 + 1, y0 + 1, x0 + 2, y1 - 1, hi);
            fill(ps, x0 + 1, y1 - 2, x1 - 1, y1 - 1, sh);
            fill(ps, x1 - 2, y0 + 1, x1 - 1, y1 - 1, sh);
            if (mode == OutputMode.INORGANIC) {
                fill(ps, x0 + 1, y0 + 1, x1 - 1, y0 + 3, ConverterRoutingLayout.COLOR_INORGANIC);
            } else if (mode == OutputMode.ORGANIC) {
                fill(ps, x0 + 1, y0 + 1, x1 - 1, y0 + 3, ConverterRoutingLayout.COLOR_ORGANIC);
            } else {
                int midX = x0 + size / 2;
                fill(ps, x0 + 1, y0 + 1, midX, y0 + 3, ConverterRoutingLayout.COLOR_INORGANIC);
                fill(ps, midX, y0 + 1, x1 - 1, y0 + 3, ConverterRoutingLayout.COLOR_ORGANIC);
            }
        }
        Component label = ConverterRoutingLayout.shortFaceLabel(face);
        int tx = x0 + size / 2 + 1 - font.width(label) / 2;
        font.draw(
                ps,
                label,
                tx,
                y0 + 4,
                disabled
                        ? ConverterRoutingLayout.COLOR_DISABLED_TEXT
                        : ConverterRoutingLayout.COLOR_DARK_TEXT);
    }

    private void drawRoutingResetButton(
            PoseStack ps, int x0, int y0, int size, boolean isDefault, boolean hovered) {
        int x1 = x0 + size;
        int y1 = y0 + size;
        fill(ps, x0, y0, x1, y1, hovered ? 0xFFDCE4EC : 0xFF181D24);
        int faceCol = hovered ? 0xFFBECAD6 : isDefault ? 0xFF8F9AA6 : 0xFFA6B3C0;
        int hi = hovered ? 0xFFEEF4FA : 0xFFDCE4EC;
        int sh = hovered ? 0xFF6B7A8C : 0xFF5A6675;
        fill(ps, x0 + 1, y0 + 1, x1 - 1, y1 - 1, faceCol);
        fill(ps, x0 + 1, y0 + 1, x1 - 1, y0 + 2, hi);
        fill(ps, x0 + 1, y0 + 1, x0 + 2, y1 - 1, hi);
        fill(ps, x0 + 1, y1 - 2, x1 - 1, y1 - 1, sh);
        fill(ps, x1 - 2, y0 + 1, x1 - 1, y1 - 1, sh);

        int glyphColor = isDefault ? 0xFF4E5B6B : ConverterRoutingLayout.COLOR_DARK_TEXT;
        int gx = x0 + 4;
        int gy = y0 + 4;
        for (int r = 0; r < ConverterRoutingLayout.RESET_GLYPH.length; r++) {
            int bits = ConverterRoutingLayout.RESET_GLYPH[r];
            for (int c = 0; c < 7; c++) {
                if (((bits >>> (6 - c)) & 1) != 0) {
                    fill(ps, gx + c, gy + r, gx + c + 1, gy + r + 1, glyphColor);
                }
            }
        }
    }

    protected boolean renderConverterRoutingTooltip(
            PoseStack ps,
            int originX,
            int originY,
            ConverterFluidRouting routing,
            Direction facing,
            String tank0FluidId,
            int tank0Mb,
            String tank1FluidId,
            int tank1Mb,
            int tankCapacityMb,
            int mouseX,
            int mouseY) {
        List<Component> lines =
                ConverterRoutingLayout.tooltipAt(
                        originX,
                        originY,
                        routing,
                        facing,
                        tank0FluidId,
                        tank0Mb,
                        tank1FluidId,
                        tank1Mb,
                        tankCapacityMb,
                        mouseX - leftPos,
                        mouseY - topPos);
        if (lines != null && !lines.isEmpty()) {
            renderComponentTooltip(ps, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }
}

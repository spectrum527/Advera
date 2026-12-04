package com.advera.avera.platform;

import com.advera.avera.common.AveraConstants;
import com.machinera.mhera.gui.DeviceScreen;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** NeoForge 26.x container screen base bridging GuiGraphicsExtractor to AveraCanvas. */
public abstract class AveraScreenBase<M extends AbstractContainerMenu> extends DeviceScreen<M> {

    private static final Map<String, Identifier> TEXTURE_CACHE = new HashMap<>();

    protected AveraScreenBase(M menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    protected abstract void drawBackground(AveraCanvas canvas, int relMouseX, int relMouseY);

    protected void drawLabels(AveraCanvas canvas, int relMouseX, int relMouseY) {}

    protected void drawTooltips(
            AveraCanvas canvas, int relMouseX, int relMouseY, int screenX, int screenY) {}

    protected boolean handleMouseClick(int relX, int relY, int button) {
        return false;
    }

    protected boolean handleMouseScroll(int relX, int relY, double scrollY) {
        return false;
    }

    @Override
    public void extractContents(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawBackground(canvas(graphics, leftPos, topPos), mouseX - leftPos, mouseY - topPos);
        super.extractContents(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawLabels(canvas(graphics, 0, 0), mouseX - leftPos, mouseY - topPos);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (menu.getCarried().isEmpty() && (hoveredSlot == null || !hoveredSlot.hasItem())) {
            drawTooltips(
                    canvas(graphics, leftPos, topPos),
                    mouseX - leftPos,
                    mouseY - topPos,
                    mouseX,
                    mouseY);
        }
    }

    @Override
    protected boolean panelMouseClicked(MouseButtonEvent event, boolean twice) {
        int relX = (int) Math.floor(event.x() - leftPos);
        int relY = (int) Math.floor(event.y() - topPos);
        if (handleMouseClick(relX, relY, event.button())) {
            return true;
        }
        return super.panelMouseClicked(event, twice);
    }

    @Override
    protected boolean panelMouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        int relX = (int) Math.floor(mouseX - leftPos);
        int relY = (int) Math.floor(mouseY - topPos);
        if (handleMouseScroll(relX, relY, dy)) {
            return true;
        }
        return super.panelMouseScrolled(mouseX, mouseY, dx, dy);
    }

    private static Identifier texture(String path) {
        return TEXTURE_CACHE.computeIfAbsent(
                path, key -> Identifier.fromNamespaceAndPath(AveraConstants.MOD_ID, key));
    }

    private AveraCanvas canvas(GuiGraphicsExtractor graphics, int originX, int originY) {
        return new AveraCanvas() {
            @Override
            public void blit(
                    String texturePath,
                    int x,
                    int y,
                    int u,
                    int v,
                    int width,
                    int height,
                    int textureWidth,
                    int textureHeight) {
                if (width <= 0 || height <= 0) {
                    return;
                }
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        texture(texturePath),
                        originX + x,
                        originY + y,
                        (float) u,
                        (float) v,
                        width,
                        height,
                        textureWidth,
                        textureHeight);
            }

            @Override
            public void fill(int x1, int y1, int x2, int y2, int argb) {
                graphics.fill(originX + x1, originY + y1, originX + x2, originY + y2, argb);
            }

            @Override
            public void drawFluid(int fluidRegistryId, int x, int y, int width, int height) {
                if (fluidRegistryId <= 0 || width <= 0 || height <= 0) {
                    return;
                }
                var fluid = BuiltInRegistries.FLUID.byId(fluidRegistryId);
                if (fluid == null) {
                    return;
                }
                var state = fluid.defaultFluidState();
                var model =
                        Minecraft.getInstance()
                                .getModelManager()
                                .getFluidStateModelSet()
                                .get(state);
                var still = model.stillMaterial();
                if (still == null) {
                    return;
                }
                var tint = model.fluidTintSource();
                int color = tint == null ? -1 : tint.color(state);
                if ((color & 0xFF000000) == 0 && color != 0) {
                    color |= 0xFF000000;
                }
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        still.sprite(),
                        originX + x,
                        originY + y,
                        width,
                        height,
                        color);
            }

            @Override
            public void drawText(Component text, int x, int y, int argb, boolean shadow) {
                graphics.text(font, text, originX + x, originY + y, argb, shadow);
            }

            @Override
            public void drawText(String text, int x, int y, int argb, boolean shadow) {
                graphics.text(font, text, originX + x, originY + y, argb, shadow);
            }

            @Override
            public void drawCenteredText(Component text, int centerX, int y, int argb) {
                graphics.text(
                        font,
                        text,
                        originX + centerX - font.width(text) / 2,
                        originY + y,
                        argb,
                        false);
            }

            @Override
            public void drawCenteredText(String text, int centerX, int y, int argb) {
                graphics.text(
                        font,
                        text,
                        originX + centerX - font.width(text) / 2,
                        originY + y,
                        argb,
                        false);
            }

            @Override
            public int textWidth(Component text) {
                return font.width(text);
            }

            @Override
            public int textWidth(String text) {
                return font.width(text);
            }

            @Override
            public void renderTooltip(List<Component> lines, int screenX, int screenY) {
                if (lines != null && !lines.isEmpty()) {
                    graphics.setComponentTooltipForNextFrame(font, lines, screenX, screenY);
                }
            }
        };
    }
}

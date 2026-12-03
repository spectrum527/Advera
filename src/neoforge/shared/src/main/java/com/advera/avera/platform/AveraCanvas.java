package com.advera.avera.platform;

import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Version-independent GUI drawing surface bridging MC 1.21.1 GuiGraphics and MC 26.x
 * GuiGraphicsExtractor.
 */
public interface AveraCanvas {
    void blit(
            String texturePath,
            int x,
            int y,
            int u,
            int v,
            int width,
            int height,
            int textureWidth,
            int textureHeight);

    default void blit(String texturePath, int x, int y, int u, int v, int width, int height) {
        blit(texturePath, x, y, u, v, width, height, 256, 256);
    }

    void fill(int x1, int y1, int x2, int y2, int argb);

    void drawFluid(int fluidRegistryId, int x, int y, int width, int height);

    void drawText(Component text, int x, int y, int argb, boolean shadow);

    void drawText(String text, int x, int y, int argb, boolean shadow);

    void drawCenteredText(Component text, int centerX, int y, int argb);

    void drawCenteredText(String text, int centerX, int y, int argb);

    int textWidth(Component text);

    int textWidth(String text);

    void renderTooltip(List<Component> lines, int screenX, int screenY);
}

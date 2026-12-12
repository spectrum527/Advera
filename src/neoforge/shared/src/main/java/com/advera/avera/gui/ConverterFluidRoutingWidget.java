package com.advera.avera.gui;

import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterFluidRouting.OutputMode;
import com.advera.avera.network.AveraMachineActionPayload;
import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraClientPlatform;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * Shared 6-face relative fluid output routing control widget for {@link SolarManaConverterScreen}
 * and {@link ThermalManaConverterScreen}.
 *
 * <p>Renders an unfolded cube ({@code 3x3} grid of {@code 15x15} bevel buttons with {@code 1px}
 * spacing) plus a reset button in the bottom-left cell, aligned with {@code gui_coordinates.json}.
 */
final class ConverterFluidRoutingWidget {

    static final int CELL_SIZE = 15;
    static final int CELL_STEP = 16;

    // Offsets relative to the 3x3 widget origin, indexed by ConverterFluidRouting face 0..5.
    private static final int[] FACE_DX = {
        CELL_STEP, // 0 = UP (col 1, row 0)
        CELL_STEP, // 1 = DOWN (col 1, row 2)
        0, // 2 = LEFT (col 0, row 1)
        CELL_STEP * 2, // 3 = RIGHT (col 2, row 1)
        CELL_STEP, // 4 = FRONT (col 1, row 1)
        CELL_STEP * 2 // 5 = BACK (col 2, row 2)
    };
    private static final int[] FACE_DY = {
        0, // 0 = UP
        CELL_STEP * 2, // 1 = DOWN
        CELL_STEP, // 2 = LEFT
        CELL_STEP, // 3 = RIGHT
        CELL_STEP, // 4 = FRONT
        CELL_STEP * 2 // 5 = BACK
    };
    private static final int RESET_DX = 0;
    private static final int RESET_DY = CELL_STEP * 2;

    private static final String[] FACE_KEYS = {"up", "down", "left", "right", "front", "back"};

    private static final int COLOR_INORGANIC = 0xFF58C4E8;
    private static final int COLOR_ORGANIC = 0xFF38D478;
    private static final int COLOR_DARK_TEXT = 0xFF26303C;
    private static final int COLOR_DISABLED_TEXT = 0xFF8C97A6;

    // 7x7 clockwise reset arrow glyph centered inside the 15x15 reset button.
    private static final int[] RESET_GLYPH = {
        0b0011100, 0b0100010, 0b1000111, 0b1000010, 0b1000000, 0b0100010, 0b0011100
    };

    private ConverterFluidRoutingWidget() {}

    static void draw(
            AveraCanvas canvas,
            int originX,
            int originY,
            ConverterFluidRouting routing,
            int relMouseX,
            int relMouseY) {
        for (int face = 0; face < ConverterFluidRouting.FACE_COUNT; face++) {
            int x0 = originX + FACE_DX[face];
            int y0 = originY + FACE_DY[face];
            boolean hovered =
                    AveraGuiHelper.hitBox(relMouseX, relMouseY, x0, y0, CELL_SIZE, CELL_SIZE);
            drawFaceButton(canvas, x0, y0, face, routing.mode(face), hovered);
        }
        int rx = originX + RESET_DX;
        int ry = originY + RESET_DY;
        boolean resetHovered =
                AveraGuiHelper.hitBox(relMouseX, relMouseY, rx, ry, CELL_SIZE, CELL_SIZE);
        drawResetButton(canvas, rx, ry, routing.isDefault(), resetHovered);
    }

    static boolean handleClick(
            BlockPos machinePos, int originX, int originY, int relX, int relY, int button) {
        if (button != 0 && button != 1) {
            return false;
        }
        for (int face = 0; face < ConverterFluidRouting.FACE_COUNT; face++) {
            int x0 = originX + FACE_DX[face];
            int y0 = originY + FACE_DY[face];
            if (AveraGuiHelper.hitBox(relX, relY, x0, y0, CELL_SIZE, CELL_SIZE)) {
                int delta = button == 1 ? -1 : 1;
                AveraClientPlatform.sendToServer(
                        new AveraMachineActionPayload(
                                machinePos,
                                AveraMachineActionPayload.ACTION_CONVERTER_CYCLE_FACE,
                                AveraMachineActionPayload.packFaceCycleArg(face, delta),
                                ""));
                return true;
            }
        }
        if (button == 0
                && AveraGuiHelper.hitBox(
                        relX, relY, originX + RESET_DX, originY + RESET_DY, CELL_SIZE, CELL_SIZE)) {
            AveraClientPlatform.sendToServer(
                    new AveraMachineActionPayload(
                            machinePos,
                            AveraMachineActionPayload.ACTION_CONVERTER_RESET_ROUTING,
                            0,
                            ""));
            return true;
        }
        return false;
    }

    static boolean renderTooltips(
            AveraCanvas canvas,
            int originX,
            int originY,
            ConverterFluidRouting routing,
            Direction facing,
            String tank0FluidId,
            int tank0Mb,
            String tank1FluidId,
            int tank1Mb,
            int tankCapacityMb,
            int relMouseX,
            int relMouseY,
            int screenX,
            int screenY) {
        for (int face = 0; face < ConverterFluidRouting.FACE_COUNT; face++) {
            int x0 = originX + FACE_DX[face];
            int y0 = originY + FACE_DY[face];
            if (AveraGuiHelper.hitBox(relMouseX, relMouseY, x0, y0, CELL_SIZE, CELL_SIZE)) {
                canvas.renderTooltip(
                        faceTooltip(
                                routing,
                                facing,
                                face,
                                tank0FluidId,
                                tank0Mb,
                                tank1FluidId,
                                tank1Mb,
                                tankCapacityMb),
                        screenX,
                        screenY);
                return true;
            }
        }
        if (AveraGuiHelper.hitBox(
                relMouseX,
                relMouseY,
                originX + RESET_DX,
                originY + RESET_DY,
                CELL_SIZE,
                CELL_SIZE)) {
            canvas.renderTooltip(
                    List.of(
                            Component.translatable("gui.avera.routing.reset")
                                    .withStyle(ChatFormatting.WHITE),
                            Component.translatable("gui.avera.routing.reset_hint")
                                    .withStyle(ChatFormatting.GRAY)),
                    screenX,
                    screenY);
            return true;
        }
        return false;
    }

    private static void drawFaceButton(
            AveraCanvas canvas, int x0, int y0, int face, OutputMode mode, boolean hovered) {
        int x1 = x0 + CELL_SIZE;
        int y1 = y0 + CELL_SIZE;
        boolean disabled = mode == OutputMode.NONE;

        canvas.fill(x0, y0, x1, y1, hovered ? 0xFFDCE4EC : 0xFF181D24);
        if (disabled) {
            canvas.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, hovered ? 0xFF3B4452 : 0xFF2B333E);
            canvas.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0xFF20262F);
            canvas.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, 0xFF20262F);
            canvas.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, 0xFF495363);
            canvas.fill(x1 - 2, y0 + 1, x1 - 1, y1 - 1, 0xFF495363);
        } else {
            int faceCol = hovered ? 0xFFBECAD6 : 0xFFA6B3C0;
            int hi = hovered ? 0xFFEEF4FA : 0xFFDCE4EC;
            int sh = hovered ? 0xFF6B7A8C : 0xFF5A6675;
            canvas.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, faceCol);
            canvas.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, hi);
            canvas.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, hi);
            canvas.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, sh);
            canvas.fill(x1 - 2, y0 + 1, x1 - 1, y1 - 1, sh);

            if (mode == OutputMode.INORGANIC) {
                canvas.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 3, COLOR_INORGANIC);
            } else if (mode == OutputMode.ORGANIC) {
                canvas.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 3, COLOR_ORGANIC);
            } else {
                int midX = x0 + CELL_SIZE / 2;
                canvas.fill(x0 + 1, y0 + 1, midX, y0 + 3, COLOR_INORGANIC);
                canvas.fill(midX, y0 + 1, x1 - 1, y0 + 3, COLOR_ORGANIC);
            }
        }

        Component label = Component.translatable("gui.avera.routing.short." + FACE_KEYS[face]);
        canvas.drawCenteredText(
                label,
                x0 + CELL_SIZE / 2 + 1,
                y0 + 4,
                disabled ? COLOR_DISABLED_TEXT : COLOR_DARK_TEXT);
    }

    private static void drawResetButton(
            AveraCanvas canvas, int x0, int y0, boolean isDefault, boolean hovered) {
        int x1 = x0 + CELL_SIZE;
        int y1 = y0 + CELL_SIZE;
        canvas.fill(x0, y0, x1, y1, hovered ? 0xFFDCE4EC : 0xFF181D24);
        int faceCol = hovered ? 0xFFBECAD6 : isDefault ? 0xFF8F9AA6 : 0xFFA6B3C0;
        int hi = hovered ? 0xFFEEF4FA : 0xFFDCE4EC;
        int sh = hovered ? 0xFF6B7A8C : 0xFF5A6675;
        canvas.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, faceCol);
        canvas.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, hi);
        canvas.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, hi);
        canvas.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, sh);
        canvas.fill(x1 - 2, y0 + 1, x1 - 1, y1 - 1, sh);

        int glyphColor = isDefault ? 0xFF4E5B6B : COLOR_DARK_TEXT;
        int gx = x0 + 4;
        int gy = y0 + 4;
        for (int r = 0; r < RESET_GLYPH.length; r++) {
            int rowBits = RESET_GLYPH[r];
            for (int c = 0; c < 7; c++) {
                if (((rowBits >>> (6 - c)) & 1) != 0) {
                    canvas.fill(gx + c, gy + r, gx + c + 1, gy + r + 1, glyphColor);
                }
            }
        }
    }

    private static List<Component> faceTooltip(
            ConverterFluidRouting routing,
            Direction facing,
            int face,
            String tank0FluidId,
            int tank0Mb,
            String tank1FluidId,
            int tank1Mb,
            int tankCapacityMb) {
        List<Component> lines = new ArrayList<>(4);
        Direction worldSide = MachineAccess.worldSide(facing, face);
        lines.add(
                Component.translatable(
                                "gui.avera.routing.face",
                                Component.translatable(
                                        "gui.avera.routing.relative." + FACE_KEYS[face]),
                                Component.translatable(
                                        "gui.avera.routing.world." + worldSide.getSerializedName()))
                        .withStyle(ChatFormatting.WHITE));

        OutputMode mode = routing.mode(face);
        lines.add(
                Component.translatable(
                                "gui.avera.routing.mode_line",
                                Component.translatable(modeKey(mode)))
                        .withStyle(modeStyle(mode)));

        if (mode == OutputMode.INORGANIC) {
            lines.add(tankLine(tank0FluidId, tank0Mb, tankCapacityMb));
        } else if (mode == OutputMode.ORGANIC) {
            lines.add(tankLine(tank1FluidId, tank1Mb, tankCapacityMb));
        }

        lines.add(
                Component.translatable("gui.avera.routing.hint_cycle")
                        .withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private static Component tankLine(String fluidId, int amountMb, int capacityMb) {
        if (amountMb <= 0) {
            return Component.translatable(
                            "gui.avera.fluid.empty", AveraGuiHelper.formatInt(capacityMb))
                    .withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable(
                        "gui.avera.fluid",
                        AveraPlatform.fluidDisplayName(fluidId),
                        AveraGuiHelper.formatInt(amountMb),
                        AveraGuiHelper.formatInt(capacityMb))
                .withStyle(ChatFormatting.GRAY);
    }

    private static String modeKey(OutputMode mode) {
        return switch (mode) {
            case BOTH -> "gui.avera.routing.mode.both";
            case INORGANIC -> "gui.avera.routing.mode.inorganic";
            case ORGANIC -> "gui.avera.routing.mode.organic";
            case NONE -> "gui.avera.routing.mode.none";
        };
    }

    private static ChatFormatting modeStyle(OutputMode mode) {
        return switch (mode) {
            case BOTH -> ChatFormatting.YELLOW;
            case INORGANIC -> ChatFormatting.AQUA;
            case ORGANIC -> ChatFormatting.GREEN;
            case NONE -> ChatFormatting.DARK_GRAY;
        };
    }
}

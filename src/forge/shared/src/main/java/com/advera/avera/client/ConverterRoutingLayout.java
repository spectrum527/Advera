package com.advera.avera.client;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterFluidRouting.OutputMode;
import com.advera.avera.network.AveraNetwork;
import com.machinera.mhera.access.MachineAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * Shared 6-face fluid output routing geometry, click dispatch, and tooltip builder used by Forge
 * 1.19.2 and Forge 1.20.1 converter screens.
 */
public final class ConverterRoutingLayout {

    public static final int SOLAR_ORIGIN_X = 120;
    public static final int SOLAR_ORIGIN_Y = 23;
    public static final int THERMAL_ORIGIN_X = 103;
    public static final int THERMAL_ORIGIN_Y = 23;

    public static final int CELL_SIZE = 15;
    public static final int CELL_STEP = 16;

    public static final int[] FACE_DX = {
        CELL_STEP, // 0 = UP
        CELL_STEP, // 1 = DOWN
        0, // 2 = LEFT
        CELL_STEP * 2, // 3 = RIGHT
        CELL_STEP, // 4 = FRONT
        CELL_STEP * 2 // 5 = BACK
    };
    public static final int[] FACE_DY = {
        0, // 0 = UP
        CELL_STEP * 2, // 1 = DOWN
        CELL_STEP, // 2 = LEFT
        CELL_STEP, // 3 = RIGHT
        CELL_STEP, // 4 = FRONT
        CELL_STEP * 2 // 5 = BACK
    };
    public static final int RESET_DX = 0;
    public static final int RESET_DY = CELL_STEP * 2;

    public static final String[] FACE_KEYS = {"up", "down", "left", "right", "front", "back"};

    public static final int COLOR_INORGANIC = 0xFF58C4E8;
    public static final int COLOR_ORGANIC = 0xFF38D478;
    public static final int COLOR_DARK_TEXT = 0xFF26303C;
    public static final int COLOR_DISABLED_TEXT = 0xFF8C97A6;

    public static final int[] RESET_GLYPH = {
        0b0011100, 0b0100010, 0b1000111, 0b1000010, 0b1000000, 0b0100010, 0b0011100
    };

    private ConverterRoutingLayout() {}

    public static boolean hitCell(int relX, int relY, int x0, int y0) {
        return relX >= x0 && relX < x0 + CELL_SIZE && relY >= y0 && relY < y0 + CELL_SIZE;
    }

    public static boolean handleClick(
            BlockPos pos, int originX, int originY, int relX, int relY, int button) {
        if (pos == null || (button != 0 && button != 1)) {
            return false;
        }
        for (int face = 0; face < ConverterFluidRouting.FACE_COUNT; face++) {
            int x0 = originX + FACE_DX[face];
            int y0 = originY + FACE_DY[face];
            if (hitCell(relX, relY, x0, y0)) {
                int delta = button == 1 ? -1 : 1;
                AveraNetwork.sendToServer(
                        new AveraNetwork.ConverterRoutingPacket(pos, face, delta));
                return true;
            }
        }
        if (button == 0 && hitCell(relX, relY, originX + RESET_DX, originY + RESET_DY)) {
            AveraNetwork.sendToServer(AveraNetwork.ConverterRoutingPacket.reset(pos));
            return true;
        }
        return false;
    }

    public static @Nullable List<Component> tooltipAt(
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
            int relMouseY) {
        for (int face = 0; face < ConverterFluidRouting.FACE_COUNT; face++) {
            int x0 = originX + FACE_DX[face];
            int y0 = originY + FACE_DY[face];
            if (hitCell(relMouseX, relMouseY, x0, y0)) {
                return faceTooltip(
                        routing,
                        facing,
                        face,
                        tank0FluidId,
                        tank0Mb,
                        tank1FluidId,
                        tank1Mb,
                        tankCapacityMb);
            }
        }
        if (hitCell(relMouseX, relMouseY, originX + RESET_DX, originY + RESET_DY)) {
            return List.of(
                    Component.translatable("gui.avera.routing.reset")
                            .withStyle(ChatFormatting.WHITE),
                    Component.translatable("gui.avera.routing.reset_hint")
                            .withStyle(ChatFormatting.GRAY));
        }
        return null;
    }

    public static Component shortFaceLabel(int face) {
        return Component.translatable("gui.avera.routing.short." + FACE_KEYS[face]);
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
            lines.add(
                    tankLine(
                            tank0FluidId,
                            AveraConstants.INORGANIC_MANA_PROPS,
                            tank0Mb,
                            tankCapacityMb));
        } else if (mode == OutputMode.ORGANIC) {
            lines.add(
                    tankLine(
                            tank1FluidId,
                            AveraConstants.ORGANIC_MANA_PROPS,
                            tank1Mb,
                            tankCapacityMb));
        }

        lines.add(
                Component.translatable("gui.avera.routing.hint_cycle")
                        .withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private static Component tankLine(
            String fluidId, FluidProperties fallback, int amountMb, int capacityMb) {
        if (amountMb <= 0) {
            return Component.translatable("gui.avera.fluid.empty", capacityMb)
                    .withStyle(ChatFormatting.GRAY);
        }
        Component name;
        if (fluidId != null && !fluidId.isBlank()) {
            Fluid f = AveraBridgePlatform.findFluid(fluidId);
            name =
                    f != Fluids.EMPTY
                            ? f.getFluidType().getDescription(new FluidStack(f, 1))
                            : Component.literal(fluidId);
        } else {
            name = Component.translatable("fluid.avera." + fallback.path());
        }
        return Component.translatable("gui.avera.fluid", name, amountMb, capacityMb)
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

package com.advera.avera.bridge;

import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.common.mana.ThermalConverterEngine.HeatFace;
import com.advera.avera.mixin.WorkshopNodeHeatAccessor;
import com.machinera.mhera.industrial.WorkshopNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Safely pulls heat units (HU) from adjacent Machinera heat generators connected to a converter's
 * horizontal side heat-input ports (left, right, and back — never front, top, or bottom) via {@link
 * WorkshopNodeHeatAccessor}, pre-checking {@link BlockStateProperties#FACING} so heat generators
 * never waste fuel when not facing the consumer.
 */
public final class AveraHeatPuller {

    private AveraHeatPuller() {}

    /**
     * Returns whether a converter facing {@code machineFacing} exposes a heat-input port on {@code
     * side}, delegating to {@link ThermalConverterEngine#acceptsHeatFrom(HeatFace, HeatFace)}.
     *
     * @param machineFacing horizontal front facing of the converter
     * @param side candidate world face of the converter
     * @return {@code true} iff {@code side} is an accepted horizontal side heat-input port
     */
    public static boolean acceptsHeatSide(Direction machineFacing, Direction side) {
        return ThermalConverterEngine.acceptsHeatFrom(toHeatFace(machineFacing), toHeatFace(side));
    }

    /**
     * Pulls up to {@code maxHu} from adjacent Machinera heat generators facing {@code pos} through
     * the converter's accepted side heat-input ports.
     *
     * @param level server level
     * @param pos consumer machine position
     * @param machineFacing horizontal front facing of the converter
     * @param maxHu maximum HU requested this tick
     * @return total HU pulled
     */
    public static int pullFromNeighbors(
            ServerLevel level, BlockPos pos, Direction machineFacing, int maxHu) {
        if (level == null
                || pos == null
                || machineFacing == null
                || !machineFacing.getAxis().isHorizontal()
                || maxHu <= 0) {
            return 0;
        }
        int remaining = maxHu;
        int pulledTotal = 0;
        for (HeatFace port : ThermalConverterEngine.heatInputFaces(toHeatFace(machineFacing))) {
            if (remaining <= 0) {
                break;
            }
            Direction side = toDirection(port);
            BlockPos neighborPos = pos.relative(side);
            if (!level.hasChunkAt(neighborPos)) {
                continue;
            }
            BlockState neighborState = level.getBlockState(neighborPos);
            Direction expectedFacing = side.getOpposite();
            if (!isFacingTowards(neighborState, expectedFacing)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(neighborPos);
            if (be instanceof WorkshopNode && be instanceof WorkshopNodeHeatAccessor accessor) {
                int pulled = accessor.avera$pullHeat(level, expectedFacing, remaining);
                if (pulled > 0) {
                    pulledTotal += pulled;
                    remaining -= pulled;
                }
            }
        }
        return pulledTotal;
    }

    private static boolean isFacingTowards(BlockState state, Direction expectedFacing) {
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.getValue(BlockStateProperties.FACING) == expectedFacing;
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING) == expectedFacing;
        }
        return false;
    }

    private static HeatFace toHeatFace(Direction dir) {
        if (dir == null) {
            return null;
        }
        return switch (dir) {
            case DOWN -> HeatFace.DOWN;
            case UP -> HeatFace.UP;
            case NORTH -> HeatFace.NORTH;
            case SOUTH -> HeatFace.SOUTH;
            case WEST -> HeatFace.WEST;
            case EAST -> HeatFace.EAST;
        };
    }

    private static Direction toDirection(HeatFace face) {
        return switch (face) {
            case DOWN -> Direction.DOWN;
            case UP -> Direction.UP;
            case NORTH -> Direction.NORTH;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
            case EAST -> Direction.EAST;
        };
    }
}

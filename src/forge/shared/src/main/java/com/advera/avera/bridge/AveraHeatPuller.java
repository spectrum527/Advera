package com.advera.avera.bridge;

import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.common.mana.ThermalConverterEngine.HeatFace;
import com.machinera.mhera.power.WorldHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * Safely pulls heat units (HU) from adjacent Machinera or third-party {@code WorldHeatSource}
 * blocks connected to a converter's horizontal side heat-input ports (left, right, and back — never
 * front, top, or bottom) via Machinera &gt;= 3.0.0's public {@link WorldHeat#pull} API.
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
     * Pulls up to {@code maxHu} from adjacent heat sources facing {@code pos} through the
     * converter's accepted side heat-input ports.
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
            int pulled = WorldHeat.pull(level, pos, toDirection(port), remaining);
            if (pulled > 0) {
                pulledTotal += pulled;
                remaining -= pulled;
            }
        }
        return pulledTotal;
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

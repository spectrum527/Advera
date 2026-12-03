package com.advera.avera.bridge;

import com.advera.avera.mixin.WorkshopNodeHeatAccessor;
import com.machinera.mhera.industrial.WorkshopNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Safely pulls heat units (HU) from adjacent Machinera heat generators via {@link
 * WorkshopNodeHeatAccessor}, pre-checking {@link BlockStateProperties#FACING} so heat generators
 * never waste fuel when not facing the consumer.
 */
public final class AveraHeatPuller {

    private AveraHeatPuller() {}

    /**
     * Pulls up to {@code maxHu} from adjacent Machinera heat generators facing {@code pos}.
     *
     * @param level server level
     * @param pos consumer machine position
     * @param maxHu maximum HU requested this tick
     * @return total HU pulled
     */
    public static int pullFromNeighbors(ServerLevel level, BlockPos pos, int maxHu) {
        if (level == null || pos == null || maxHu <= 0) {
            return 0;
        }
        int remaining = maxHu;
        int pulledTotal = 0;
        for (Direction side : Direction.values()) {
            if (remaining <= 0) {
                break;
            }
            BlockPos neighborPos = pos.relative(side);
            if (!level.hasChunkAt(neighborPos)) {
                continue;
            }
            BlockState neighborState = level.getBlockState(neighborPos);
            Direction expectedFacing = side.getOpposite();
            if (!isFacingTowards(neighborState, expectedFacing)) {
                continue;
            }
            var be = level.getBlockEntity(neighborPos);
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
}

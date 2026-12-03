package com.advera.avera.bridge;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Marker interface for Advera blocks that visually and electrically connect to Machinera cables.
 */
public interface AveraPowerConnectable {

    /** Returns whether this block state accepts a cable connection on the given side. */
    boolean averaAcceptsCable(BlockState state, Direction side);
}

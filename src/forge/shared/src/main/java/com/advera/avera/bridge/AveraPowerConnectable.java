package com.advera.avera.bridge;

import com.machinera.mhera.power.CableConnectable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Marker interface for Advera blocks that visually and electrically connect to Machinera cables via
 * Machinera &gt;= 3.0.0's public {@link CableConnectable} contract.
 */
public interface AveraPowerConnectable extends CableConnectable {

    /** Returns whether this block state accepts a cable connection on the given side. */
    boolean averaAcceptsCable(BlockState state, Direction side);

    @Override
    default boolean connectsCable(BlockState state, Direction side) {
        return averaAcceptsCable(state, side);
    }
}

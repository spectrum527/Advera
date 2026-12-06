package com.advera.avera.platform;

import com.machinera.mhera.power.CableConnectable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Marker interface for Advera blocks that connect visually to Machinera EU cables via Machinera
 * &gt;= 3.0.0's public {@link CableConnectable} contract.
 */
public interface AveraPowerConnectable extends CableConnectable {

    boolean averaAcceptsCable(BlockState state, Direction side);

    @Override
    default boolean connectsCable(BlockState state, Direction side) {
        return averaAcceptsCable(state, side);
    }
}

package com.advera.avera.platform;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Marker interface for Advera blocks that connect visually to Machinera EU cables. */
public interface AveraPowerConnectable {

    boolean averaAcceptsCable(BlockState state, Direction side);
}

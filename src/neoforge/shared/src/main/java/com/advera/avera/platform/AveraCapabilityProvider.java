package com.advera.avera.platform;

import com.machinera.mhera.access.ProcessingSlots;
import net.minecraft.core.Direction;

/** Implemented by Advera BlockEntities that expose item and/or fluid capabilities. */
public interface AveraCapabilityProvider {

    ProcessingSlots itemCapabilitySlots(Direction side);

    AveraFluidTankView fluidCapabilityTank(Direction side);

    default boolean usesMachineAccess() {
        return true;
    }
}

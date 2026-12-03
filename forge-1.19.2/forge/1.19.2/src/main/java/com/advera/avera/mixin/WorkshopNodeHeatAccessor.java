package com.advera.avera.mixin;

import com.machinera.mhera.industrial.WorkshopNode;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Package-crossing invoker on Machinera's {@link WorkshopNode#pullHeat(ServerLevel, Direction,
 * int)} so Thermal Mana Converters can pull HU from adjacent Machinera heat generators.
 */
@Mixin(value = WorkshopNode.class, remap = false)
public interface WorkshopNodeHeatAccessor {

    @Invoker("pullHeat")
    int avera$pullHeat(ServerLevel level, Direction side, int maximum);
}

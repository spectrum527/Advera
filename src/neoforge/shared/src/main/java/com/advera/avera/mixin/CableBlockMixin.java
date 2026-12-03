package com.advera.avera.mixin;

import com.advera.avera.platform.AveraPowerConnectable;
import com.machinera.mhera.gameplay.CableBlock;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Connects Machinera cables visually to Advera power-connectable machines on placement. */
@Mixin(value = CableBlock.class, remap = false)
public abstract class CableBlockMixin {

    @Shadow @Final private static Map<Direction, BooleanProperty> CONNECTIONS;

    @Inject(method = "updateConnection", at = @At("RETURN"), cancellable = true)
    private void avera$connectPowerBlock(
            BlockState state,
            Direction side,
            BlockState neighbor,
            CallbackInfoReturnable<BlockState> cir) {
        if (neighbor.getBlock() instanceof AveraPowerConnectable connectable
                && connectable.averaAcceptsCable(neighbor, side.getOpposite())) {
            cir.setReturnValue(cir.getReturnValue().setValue(CONNECTIONS.get(side), true));
        }
    }
}

package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraPowerConnectable;
import com.machinera.mhera.forge.content.CableBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Connects Machinera Forge 1.19.2 cables visually on first placement frame to Advera power blocks.
 */
@Mixin(value = CableBlock.class, remap = false)
public abstract class CableBlockMixin {

    @Inject(method = "connects", at = @At("RETURN"), cancellable = true)
    private void avera$connectPowerBlock(
            BlockState state, BlockState neighbor, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()
                && neighbor.getBlock() instanceof AveraPowerConnectable connectable
                && connectable.averaAcceptsCable(neighbor, null)) {
            cir.setReturnValue(true);
        }
    }
}

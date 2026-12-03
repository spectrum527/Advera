package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.logistics.TransportPlatform;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents Machinera's canning machines from accepting filled {@code mhera:fluid_cell} or Advera
 * named fluid cells as empty container inputs.
 */
@Mixin(targets = "com.machinera.mhera.industrial.WorkshopPlans", remap = false)
public final class WorkshopPlansMixin {

    @Inject(method = "matches", at = @At("RETURN"), cancellable = true)
    private static void avera$guardFilledFluidCellsInCanning(
            ItemStack item, @Coerce Object expected, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || item == null || item.isEmpty()) {
            return;
        }
        String id = AveraPlatform.itemId(item);
        if ("mhera:fluid_cell".equals(id) && TransportPlatform.cellContainsFluid(item)) {
            cir.setReturnValue(false);
        } else if (AveraExternalRecipes.isNamedCell(id)
                && TransportPlatform.cellContainsFluid(item)) {
            cir.setReturnValue(false);
        }
    }
}

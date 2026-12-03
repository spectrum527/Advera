package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraCellHelper;
import com.machinera.mhera.logistics.TransportPlatform;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Guards Machinera's {@code WorkshopPlans#matches} so filled {@code mhera:fluid_cell} or Advera
 * named fluid cells cannot be mistakenly consumed as empty containers in canning recipes.
 */
@Mixin(targets = "com.machinera.mhera.industrial.WorkshopPlans", remap = false)
public final class WorkshopPlansMixin {

    @Inject(method = "matches", at = @At("RETURN"), cancellable = true)
    private static void avera$protectFilledFluidCellsInCanning(
            ItemStack item, @Coerce Object expected, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || item == null || item.isEmpty()) {
            return;
        }
        String id = AveraBridgePlatform.itemId(item);
        if ("mhera:fluid_cell".equals(id) && TransportPlatform.cellContainsFluid(item)) {
            cir.setReturnValue(false);
        } else if (AveraCellHelper.isNamedCell(id)
                && !AveraCellHelper.readContents(item).isEmpty()) {
            cir.setReturnValue(false);
        }
    }
}

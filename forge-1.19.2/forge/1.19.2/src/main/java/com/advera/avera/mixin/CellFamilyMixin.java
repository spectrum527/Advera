package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraCellHelper;
import com.machinera.mhera.logistics.CellFamily;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Registers all 4 Advera named fluid cells into Machinera's {@link CellFamily#UNIVERSAL} family so
 * filling {@code mhera:fluid_cell} to 1000 mB retypes automatically to stack-64 named cells.
 */
@Mixin(value = CellFamily.class, remap = false)
public abstract class CellFamilyMixin {

    @Inject(method = "itemPath", at = @At("HEAD"), cancellable = true)
    private static void avera$preserveNamedCellId(String id, CallbackInfoReturnable<String> cir) {
        if (AveraCellHelper.isNamedCell(id)) {
            cir.setReturnValue(id);
        }
    }

    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void avera$resolveNamedCellFamily(
            String path, CallbackInfoReturnable<CellFamily> cir) {
        if (AveraCellHelper.isNamedCell(path)) {
            cir.setReturnValue(CellFamily.UNIVERSAL);
        }
    }

    @Inject(method = "resultingPath", at = @At("HEAD"), cancellable = true)
    private void avera$resolveNamedCellPath(
            String liquid, int amount, CallbackInfoReturnable<String> cir) {
        if (amount == CellFamily.CAPACITY && (Object) this == CellFamily.UNIVERSAL) {
            String cellId = AveraCellHelper.namedCellForFluid(liquid);
            if (cellId != null) {
                cir.setReturnValue(cellId);
            }
        }
    }
}

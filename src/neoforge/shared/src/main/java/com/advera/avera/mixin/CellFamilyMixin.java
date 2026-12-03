package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraExternalRecipes;
import com.machinera.mhera.logistics.CellFamily;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates all four Advera named fluid cells into Machinera's {@link CellFamily#UNIVERSAL} family
 * so {@code mhera:fluid_cell} auto-retypes to stack-64 Advera named cells at 1000 mB.
 */
@Mixin(value = CellFamily.class, remap = false)
public abstract class CellFamilyMixin {

    @Inject(method = "itemPath", at = @At("HEAD"), cancellable = true)
    private static void avera$preserveExternalCellId(
            String id, CallbackInfoReturnable<String> cir) {
        if (AveraExternalRecipes.isNamedCell(id)) {
            cir.setReturnValue(id);
        }
    }

    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void avera$resolveExternalCellFamily(
            String path, CallbackInfoReturnable<CellFamily> cir) {
        if (AveraExternalRecipes.isNamedCell(path)) {
            cir.setReturnValue(CellFamily.UNIVERSAL);
        }
    }

    @Inject(method = "resultingPath", at = @At("HEAD"), cancellable = true)
    private void avera$resolveExternalNamedCellPath(
            String liquid, int amount, CallbackInfoReturnable<String> cir) {
        if ((Object) this == CellFamily.UNIVERSAL && amount == CellFamily.CAPACITY) {
            String cellId = AveraExternalRecipes.namedCellForFluid(liquid);
            if (cellId != null) {
                cir.setReturnValue(cellId);
            }
        }
    }
}

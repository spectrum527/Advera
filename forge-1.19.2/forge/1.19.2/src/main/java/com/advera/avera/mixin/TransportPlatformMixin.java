package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraCellHelper;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import com.machinera.mhera.logistics.TransportPlatform;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates Advera's 4 named fluid cells with Machinera Forge 1.19.2's {@link TransportPlatform}
 * container helpers.
 */
@Mixin(value = TransportPlatform.class, remap = false)
public final class TransportPlatformMixin {

    @Shadow
    private static CellFamily.Contents measure(FluidStack fluid) {
        throw new AssertionError();
    }

    @Inject(method = "cellContents", at = @At("HEAD"), cancellable = true)
    private static void avera$cellContentsForNamedCell(
            ItemStack cell, CallbackInfoReturnable<CellFamily.Contents> cir) {
        if (!cell.isEmpty()
                && !(cell.getItem() instanceof CellItem)
                && AveraCellHelper.isNamedCell(AveraBridgePlatform.itemId(cell))) {
            cir.setReturnValue(measure(AveraCellHelper.readContents(cell)));
        }
    }

    @Inject(method = "emptyCellRemainder", at = @At("HEAD"), cancellable = true)
    private static void avera$emptyRemainderForNamedCell(
            ItemStack cell, CallbackInfoReturnable<ItemStack> cir) {
        if (!cell.isEmpty()
                && !(cell.getItem() instanceof CellItem)
                && AveraCellHelper.isNamedCell(AveraBridgePlatform.itemId(cell))) {
            ItemStack single = AveraBridgePlatform.copyWithCount(cell, 1);
            cir.setReturnValue(AveraCellHelper.withContents(single, FluidStack.EMPTY));
        }
    }
}

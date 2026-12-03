package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraCellHelper;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates Advera's 4 named fluid cells with Machinera Forge 1.19.2's {@link CellItem} for
 * bidirectional conversion with {@code mhera:fluid_cell}.
 */
@Mixin(value = CellItem.class, remap = false)
public final class CellItemMixin {

    @Inject(method = "path", at = @At("HEAD"), cancellable = true)
    private static void avera$namedCellPath(ItemStack stack, CallbackInfoReturnable<String> cir) {
        if (!(stack.getItem() instanceof CellItem)) {
            String id = AveraBridgePlatform.itemId(stack);
            if (AveraCellHelper.isNamedCell(id)) {
                cir.setReturnValue(id);
            }
        }
    }

    @Inject(method = "contents", at = @At("RETURN"), cancellable = true)
    private static void avera$readNamedCellFluid(
            ItemStack stack, CallbackInfoReturnable<FluidStack> cir) {
        if (!cir.getReturnValue().isEmpty()) {
            return;
        }
        String fluidId = AveraCellHelper.fluidForNamedCell(AveraBridgePlatform.itemId(stack));
        if (fluidId != null) {
            cir.setReturnValue(AveraBridgePlatform.fluidStack(fluidId, CellFamily.CAPACITY));
        }
    }

    @Inject(method = "withContents", at = @At("RETURN"))
    private static void avera$stripRedundantNamedCellNbt(
            ItemStack stack, FluidStack fluid, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result.isEmpty()
                || fluid.isEmpty()
                || fluid.hasTag()
                || fluid.getAmount() != CellFamily.CAPACITY) {
            return;
        }
        String expectedFluid =
                AveraCellHelper.fluidForNamedCell(AveraBridgePlatform.itemId(result));
        if (expectedFluid != null && expectedFluid.equals(AveraBridgePlatform.fluidId(fluid))) {
            if (result.getTag() != null) {
                result.removeTagKey("Fluid");
            }
        }
    }

    @Inject(method = "retype", at = @At("HEAD"), cancellable = true)
    private static void avera$retypeNamedCell(
            ItemStack stack, String target, CallbackInfoReturnable<ItemStack> cir) {
        if (target == null || target.indexOf(':') < 0) {
            return;
        }
        CompoundTag saved = stack.save(new CompoundTag());
        saved.putString("id", target);
        saved.putByte("Count", (byte) 1);
        cir.setReturnValue(ItemStack.of(saved));
    }
}

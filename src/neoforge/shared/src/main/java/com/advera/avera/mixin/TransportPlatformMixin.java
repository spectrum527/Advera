package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.industrial.WorkshopPlatform;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import com.machinera.mhera.logistics.TransportPlatform;
import java.util.Arrays;
import java.util.LinkedHashSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates Advera's four named fluid cells with Machinera's {@link TransportPlatform} across all
 * 6 hooks: {@code readCellFluid}, {@code withCellContents}, {@code retype}, {@code cells}, {@code
 * cellContents}, and {@code emptyCellRemainder}.
 */
@Mixin(value = TransportPlatform.class, remap = false)
public final class TransportPlatformMixin {

    @Shadow
    private static FluidStack readCellFluid(ItemStack stack) {
        throw new AssertionError();
    }

    @Shadow
    private static ItemStack withCellContents(ItemStack stack, FluidStack fluid) {
        throw new AssertionError();
    }

    @Shadow
    private static String itemId(ItemStack stack) {
        throw new AssertionError();
    }

    @Shadow
    private static String fluidId(FluidStack fluid) {
        throw new AssertionError();
    }

    @Shadow
    private static CellFamily.Contents measure(FluidStack fluid) {
        throw new AssertionError();
    }

    @Inject(method = "cellContents", at = @At("HEAD"), cancellable = true)
    private static void avera$cellContentsForExternalNamedCell(
            ItemStack cell, CallbackInfoReturnable<CellFamily.Contents> cir) {
        if (!cell.isEmpty()
                && !(cell.getItem() instanceof CellItem)
                && AveraExternalRecipes.isNamedCell(itemId(cell))) {
            cir.setReturnValue(measure(readCellFluid(cell)));
        }
    }

    @Inject(method = "emptyCellRemainder", at = @At("HEAD"), cancellable = true)
    private static void avera$emptyRemainderForExternalNamedCell(
            ItemStack cell, CallbackInfoReturnable<ItemStack> cir) {
        if (!cell.isEmpty()
                && !(cell.getItem() instanceof CellItem)
                && AveraExternalRecipes.isNamedCell(itemId(cell))) {
            cir.setReturnValue(withCellContents(cell.copyWithCount(1), FluidStack.EMPTY));
        }
    }

    @Inject(method = "readCellFluid", at = @At("RETURN"), cancellable = true)
    private static void avera$readExternalNamedCellFluid(
            ItemStack stack, CallbackInfoReturnable<FluidStack> cir) {
        if (!cir.getReturnValue().isEmpty()) {
            return;
        }
        String fluid = AveraExternalRecipes.fluidForNamedCell(itemId(stack));
        if (fluid != null) {
            cir.setReturnValue(WorkshopPlatform.fluid(fluid, CellFamily.CAPACITY));
        }
    }

    @Inject(method = "withCellContents", at = @At("RETURN"))
    private static void avera$stripRedundantCellFluidComponent(
            ItemStack stack, FluidStack fluid, CallbackInfoReturnable<ItemStack> cir) {
        var result = cir.getReturnValue();
        if (result.isEmpty()
                || fluid.isEmpty()
                || !fluid.getComponentsPatch().isEmpty()
                || fluid.getAmount() != CellFamily.CAPACITY) {
            return;
        }
        String expectedFluid = AveraExternalRecipes.fluidForNamedCell(itemId(result));
        if (expectedFluid != null && expectedFluid.equals(fluidId(fluid))) {
            result.remove(TransportPlatform.cellFluidComponent());
        }
    }

    @Inject(method = "retype", at = @At("HEAD"), cancellable = true)
    private static void avera$retypeToExternalNamedCell(
            ItemStack stack, String target, CallbackInfoReturnable<ItemStack> cir) {
        if (target == null || !target.startsWith("avera:")) {
            return;
        }
        Item external = AveraPlatform.findItem(target);
        if (external != null) {
            var replacement = new ItemStack(external);
            replacement.applyComponents(stack.getComponentsPatch());
            cir.setReturnValue(replacement);
        } else {
            cir.setReturnValue(stack.copy());
        }
    }

    @Inject(method = "cells", at = @At("RETURN"), cancellable = true)
    private static void avera$attachCapabilitiesToExternalCells(
            CallbackInfoReturnable<Item[]> cir) {
        var extraIds = AveraExternalRecipes.namedCellItemIds();
        if (extraIds.isEmpty()) {
            return;
        }
        var combined = new LinkedHashSet<>(Arrays.asList(cir.getReturnValue()));
        boolean changed = false;
        for (String id : extraIds) {
            Item item = AveraPlatform.findItem(id);
            if (item != null && combined.add(item)) {
                changed = true;
            }
        }
        if (changed) {
            cir.setReturnValue(combined.toArray(Item[]::new));
        }
    }
}

package com.advera.avera.mixin;

import com.machinera.mhera.logistics.TransportPlatform;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes Machinera's package-private {@link TransportPlatform} cell helpers so Advera can register
 * fluid item capabilities for its four named cells directly in its own {@code
 * RegisterCapabilitiesEvent} listener without colliding with other mods mixing into {@code
 * TransportPlatform#cells()}.
 */
@Mixin(value = TransportPlatform.class, remap = false)
public interface TransportPlatformAccessor {

    @Invoker("readCellFluid")
    static FluidStack avera$readCellFluid(ItemStack stack) {
        throw new AssertionError();
    }

    @Invoker("withCellContents")
    static ItemStack avera$withCellContents(ItemStack stack, FluidStack fluid) {
        throw new AssertionError();
    }

    @Invoker("cellAdmits")
    static boolean avera$cellAdmits(ItemStack stack, FluidStack fluid) {
        throw new AssertionError();
    }
}

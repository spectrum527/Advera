package com.advera.avera.machine;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;

/**
 * Dual-tank {@link IFluidHandler} wrapper exposing Tank 0 (Inorganic Mana) and Tank 1 (Organic
 * Mana) with configurable external fill/drain permissions.
 */
public final class AveraDualTankHandler implements IFluidHandler {

    private final FluidTank inorganicTank;
    private final FluidTank organicTank;
    private final boolean allowFill;
    private final boolean allowDrain;

    public AveraDualTankHandler(
            FluidTank inorganicTank, FluidTank organicTank, boolean allowFill, boolean allowDrain) {
        this.inorganicTank = inorganicTank;
        this.organicTank = organicTank;
        this.allowFill = allowFill;
        this.allowDrain = allowDrain;
    }

    @Override
    public int getTanks() {
        return 2;
    }

    @Override
    public @NotNull FluidStack getFluidInTank(int tank) {
        return tank == 0 ? inorganicTank.getFluid() : organicTank.getFluid();
    }

    @Override
    public int getTankCapacity(int tank) {
        return tank == 0 ? inorganicTank.getCapacity() : organicTank.getCapacity();
    }

    @Override
    public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
        return tank == 0 ? inorganicTank.isFluidValid(stack) : organicTank.isFluidValid(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (!allowFill || resource == null || resource.isEmpty()) {
            return 0;
        }
        if (inorganicTank.isFluidValid(resource)) {
            return inorganicTank.fill(resource, action);
        }
        if (organicTank.isFluidValid(resource)) {
            return organicTank.fill(resource, action);
        }
        return 0;
    }

    @Override
    public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
        if (!allowDrain || resource == null || resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        if (!inorganicTank.isEmpty() && inorganicTank.getFluid().isFluidEqual(resource)) {
            return inorganicTank.drain(resource, action);
        }
        if (!organicTank.isEmpty() && organicTank.getFluid().isFluidEqual(resource)) {
            return organicTank.drain(resource, action);
        }
        return FluidStack.EMPTY;
    }

    @Override
    public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
        if (!allowDrain || maxDrain <= 0) {
            return FluidStack.EMPTY;
        }
        if (!inorganicTank.isEmpty()) {
            return inorganicTank.drain(maxDrain, action);
        }
        if (!organicTank.isEmpty()) {
            return organicTank.drain(maxDrain, action);
        }
        return FluidStack.EMPTY;
    }
}

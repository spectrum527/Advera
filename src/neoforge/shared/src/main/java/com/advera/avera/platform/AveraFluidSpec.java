package com.advera.avera.platform;

import java.util.function.Supplier;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;

/** Metadata for cross-version client fluid extension/model registration. */
public record AveraFluidSpec(
        String path,
        String stillTexturePath,
        String flowTexturePath,
        int density,
        int viscosity,
        int temperature,
        int lightLevel,
        int tintArgb,
        Supplier<? extends FluidType> fluidType,
        Supplier<? extends Fluid> sourceFluid,
        Supplier<? extends Fluid> flowingFluid) {}

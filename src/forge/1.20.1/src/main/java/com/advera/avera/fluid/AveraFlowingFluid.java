package com.advera.avera.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.ForgeFlowingFluid;

/**
 * Forge 1.20.1 {@link ForgeFlowingFluid} subclass explicitly overriding {@code canConvertToSource}
 * to {@code false} so none of Advera's 4 fluids can ever form 2x2 infinite water sources.
 */
public final class AveraFlowingFluid {

    private AveraFlowingFluid() {}

    public static final class Source extends ForgeFlowingFluid.Source {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean canConvertToSource(Level level) {
            return false;
        }

        @Override
        public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
            return false;
        }
    }

    public static final class Flowing extends ForgeFlowingFluid.Flowing {
        public Flowing(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean canConvertToSource(Level level) {
            return false;
        }

        @Override
        public boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
            return false;
        }
    }
}

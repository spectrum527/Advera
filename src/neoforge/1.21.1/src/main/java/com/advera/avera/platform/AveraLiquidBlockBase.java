package com.advera.avera.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/** NeoForge 1.21.1 LiquidBlock base bridging entityInside. */
public class AveraLiquidBlockBase extends LiquidBlock {

    public AveraLiquidBlockBase(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    protected void onEntityInsideFluid(
            BlockState state, Level level, BlockPos pos, Entity entity) {}

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        onEntityInsideFluid(state, level, pos, entity);
    }
}

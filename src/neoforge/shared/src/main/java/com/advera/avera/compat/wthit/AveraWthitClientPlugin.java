package com.advera.avera.compat.wthit;

import com.advera.avera.compat.AveraCompatTelemetry;
import com.advera.avera.compat.CompatTagView;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;

/** Shared WTHIT client plugin rendering Advera machine telemetry. */
public final class AveraWthitClientPlugin implements IWailaClientPlugin {

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(BlockProvider.INSTANCE, Block.class);
    }

    private enum BlockProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getData().raw();
            if (data == null || data.isEmpty()) {
                return;
            }
            AveraCompatTelemetry.appendClientLines(CompatTagView.of(data), tooltip::addLine);
        }
    }
}

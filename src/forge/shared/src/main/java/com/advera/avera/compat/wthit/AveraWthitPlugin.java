package com.advera.avera.compat.wthit;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.compat.AveraCompatTelemetry;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional WTHIT plugin for all {@link AveraTelemetryProvider} machines on Forge 1.19.2. */
public final class AveraWthitPlugin implements IWailaCommonPlugin, IWailaClientPlugin {

    @Override
    public void register(ICommonRegistrar registrar) {
        registrar.blockData(ServerDataProvider.INSTANCE, BlockEntity.class);
    }

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(ClientComponentProvider.INSTANCE, Block.class);
    }

    private enum ServerDataProvider implements IDataProvider<BlockEntity> {
        INSTANCE;

        @Override
        public void appendData(
                IDataWriter data, IServerAccessor<BlockEntity> accessor, IPluginConfig config) {
            AveraCompatTelemetry.writeServerData(data.raw(), accessor.getTarget());
        }
    }

    private enum ClientComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            AveraCompatTelemetry.appendClientLines(accessor.getData().raw(), tooltip::addLine);
        }
    }
}

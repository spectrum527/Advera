package com.advera.avera.compat.wthit;

import com.advera.avera.compat.AveraCompatTelemetry;
import com.advera.avera.machine.AveraMachineBlockEntityBase;
import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Shared WTHIT common plugin syncing server telemetry for all Advera machines. */
public final class AveraWthitCommonPlugin implements IWailaCommonPlugin {

    @Override
    public void register(ICommonRegistrar registrar) {
        registrar.blockData(BlockData.INSTANCE, AveraMachineBlockEntityBase.class);
    }

    private enum BlockData implements IDataProvider<BlockEntity> {
        INSTANCE;

        @Override
        public void appendData(
                IDataWriter data, IServerAccessor<BlockEntity> accessor, IPluginConfig config) {
            BlockEntity be = accessor.getTarget();
            if (be != null) {
                AveraCompatTelemetry.writeServerData(data.raw(), be);
            }
        }
    }
}

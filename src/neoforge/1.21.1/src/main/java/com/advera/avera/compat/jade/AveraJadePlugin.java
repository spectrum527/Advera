package com.advera.avera.compat.jade;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.compat.AveraCompatTelemetry;
import com.advera.avera.compat.CompatTagView;
import com.advera.avera.machine.AveraMachineBlock;
import com.advera.avera.machine.AveraMachineBlockEntityBase;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** NeoForge 1.21.1 Jade ({@code @WailaPlugin}) integration for Advera machines. */
@WailaPlugin
public final class AveraJadePlugin implements IWailaPlugin {

    public static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(AveraConstants.MOD_ID, "machine_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(
                ServerProvider.INSTANCE, AveraMachineBlockEntityBase.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(ClientProvider.INSTANCE, AveraMachineBlock.class);
    }

    private enum ServerProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            AveraCompatTelemetry.writeServerData(tag, accessor.getBlockEntity());
        }
    }

    private enum ClientProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data == null || data.isEmpty()) {
                return;
            }
            AveraCompatTelemetry.appendClientLines(CompatTagView.of(data), tooltip::add);
        }
    }
}

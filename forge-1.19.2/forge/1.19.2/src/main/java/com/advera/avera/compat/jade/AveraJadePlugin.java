package com.advera.avera.compat.jade;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.machine.AbstractManaFabricatorBlockEntity;
import com.advera.avera.machine.AveraBaseMachineBlockEntity;
import com.advera.avera.machine.AveraMachineBlock;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.ManaBombMakerBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Optional Jade WAILA plugin for all 10 Advera machines on Forge 1.19.2. */
@WailaPlugin
public final class AveraJadePlugin implements IWailaPlugin {

    public static final ResourceLocation UID = AveraBridgePlatform.rl("machine_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(
                new ServerProvider(), AveraBaseMachineBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new ClientProvider(), AveraMachineBlock.class);
    }

    private static final class ServerProvider implements IServerDataProvider<BlockEntity> {
        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(
                CompoundTag tag,
                ServerPlayer player,
                Level level,
                BlockEntity be,
                boolean showDetails) {
            if (!(be instanceof AveraBaseMachineBlockEntity machine)) {
                return;
            }
            if (machine.euCapacity() > 0) {
                tag.putLong("Eu", (long) Math.floor(machine.storedEu()));
                tag.putLong("EuMax", (long) Math.floor(machine.euCapacity()));
            }
            if (machine instanceof SolarManaConverterBlockEntity solar) {
                tag.putInt("Inorg", solar.inorganicTank().getFluidAmount());
                tag.putInt("Org", solar.organicTank().getFluidAmount());
                tag.putInt("TankCap", AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
            } else if (machine instanceof ThermalManaConverterBlockEntity thermal) {
                tag.putInt("Hu", thermal.engine().getHeatBuffer());
                tag.putInt("HuMax", ThermalConverterEngine.MAX_HEAT_BUFFER);
                tag.putInt("Inorg", thermal.inorganicTank().getFluidAmount());
                tag.putInt("Org", thermal.organicTank().getFluidAmount());
                tag.putInt("TankCap", AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
            } else if (machine instanceof ManaFluidGeneratorBlockEntity gen) {
                tag.putInt("Inorg", gen.inorganicTank().getFluidAmount());
                tag.putInt("Org", gen.organicTank().getFluidAmount());
                tag.putInt("TankCap", AveraConstants.GENERATOR_TANK_CAPACITY);
            } else if (machine instanceof AbstractManaFabricatorBlockEntity fab) {
                tag.putInt("Inorg", fab.inorganicTank().getFluidAmount());
                tag.putInt("Org", fab.organicTank().getFluidAmount());
                tag.putInt("TankCap", AveraConstants.FABRICATOR_TANK_CAPACITY);
            } else if (machine instanceof HighVoltageExecutionerBlockEntity exec) {
                tag.putInt("Inorg", exec.inorganicTank().getFluidAmount());
                tag.putInt("Org", exec.organicTank().getFluidAmount());
                tag.putInt("TankCap", AveraConstants.EXECUTIONER_TANK_CAPACITY);
            } else if (machine instanceof ManaQuencherBlockEntity quench) {
                tag.putInt("Inorg", quench.inorganicTank().getFluidAmount());
                tag.putInt("Org", quench.organicTank().getFluidAmount());
                tag.putInt("TankCap", AveraConstants.QUENCHER_TANK_CAPACITY);
            } else if (machine instanceof ManaBombMakerBlockEntity bomb) {
                tag.putInt("Unstable", bomb.unstableTank().getFluidAmount());
                tag.putInt("UnstableCap", AveraConstants.BOMB_MAKER_TANK_CAPACITY);
            } else if (machine instanceof ManaEnchantmentUpgraderBlockEntity upgrader) {
                tag.putInt("Unstable", upgrader.unstableTank().getFluidAmount());
                tag.putInt("UnstableCap", AveraConstants.UPGRADER_TANK_CAPACITY);
            }
        }
    }

    private static final class ClientProvider implements IBlockComponentProvider {
        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag tag = accessor.getServerData();
            if (tag.contains("EuMax")) {
                tooltip.add(
                        Component.translatable(
                                "gui.avera.energy", tag.getLong("Eu"), tag.getLong("EuMax")));
            }
            if (tag.contains("HuMax")) {
                tooltip.add(
                        Component.translatable(
                                "gui.avera.heat", tag.getInt("Hu"), tag.getInt("HuMax")));
            }
            if (tag.contains("TankCap")) {
                int cap = tag.getInt("TankCap");
                tooltip.add(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.inorganic_mana"),
                                tag.getInt("Inorg"),
                                cap));
                tooltip.add(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.organic_mana"),
                                tag.getInt("Org"),
                                cap));
            }
            if (tag.contains("UnstableCap")) {
                tooltip.add(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.unstable_mana"),
                                tag.getInt("Unstable"),
                                tag.getInt("UnstableCap")));
            }
        }
    }
}

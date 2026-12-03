package com.advera.avera.compat.wthit;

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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional WTHIT plugin for all 10 Advera machines on Forge 1.19.2. */
public final class AveraWthitPlugin implements IWailaCommonPlugin, IWailaClientPlugin {

    @Override
    public void register(ICommonRegistrar registrar) {
        registrar.blockData(ServerDataProvider.INSTANCE, AveraBaseMachineBlockEntity.class);
    }

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(ClientComponentProvider.INSTANCE, AveraMachineBlock.class);
    }

    private enum ServerDataProvider implements IDataProvider<BlockEntity> {
        INSTANCE;

        @Override
        public void appendData(
                IDataWriter data, IServerAccessor<BlockEntity> accessor, IPluginConfig config) {
            BlockEntity be = accessor.getTarget();
            if (!(be instanceof AveraBaseMachineBlockEntity machine)) {
                return;
            }
            CompoundTag tag = data.raw();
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

    private enum ClientComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            CompoundTag tag = accessor.getData().raw();
            if (tag == null || tag.isEmpty()) {
                return;
            }
            if (tag.contains("EuMax")) {
                tooltip.addLine(
                        Component.translatable(
                                "gui.avera.energy", tag.getLong("Eu"), tag.getLong("EuMax")));
            }
            if (tag.contains("HuMax")) {
                tooltip.addLine(
                        Component.translatable(
                                "gui.avera.heat", tag.getInt("Hu"), tag.getInt("HuMax")));
            }
            if (tag.contains("TankCap")) {
                int cap = tag.getInt("TankCap");
                tooltip.addLine(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.inorganic_mana"),
                                tag.getInt("Inorg"),
                                cap));
                tooltip.addLine(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.organic_mana"),
                                tag.getInt("Org"),
                                cap));
            }
            if (tag.contains("UnstableCap")) {
                tooltip.addLine(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.unstable_mana"),
                                tag.getInt("Unstable"),
                                tag.getInt("UnstableCap")));
            }
        }
    }
}

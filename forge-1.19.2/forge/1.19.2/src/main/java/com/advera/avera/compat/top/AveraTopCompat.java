package com.advera.avera.compat.top;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.machine.AbstractManaFabricatorBlockEntity;
import com.advera.avera.machine.AveraBaseMachineBlockEntity;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.ManaBombMakerBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import java.util.function.Function;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.InterModComms;

/** Optional The One Probe (TOP) integration for all 10 Advera machines on Forge 1.19.2. */
public final class AveraTopCompat {

    private AveraTopCompat() {}

    public static void enqueueImc() {
        InterModComms.sendTo("theoneprobe", "getTheOneProbe", Registrar::new);
    }

    public static final class Registrar implements Function<ITheOneProbe, Void> {
        @Override
        public Void apply(ITheOneProbe probe) {
            probe.registerProvider(new Provider());
            return null;
        }
    }

    private static final class Provider implements IProbeInfoProvider {
        private static final ResourceLocation ID = AveraBridgePlatform.rl("top_machine_info");

        @Override
        public ResourceLocation getID() {
            return ID;
        }

        @Override
        public void addProbeInfo(
                ProbeMode mode,
                IProbeInfo info,
                Player player,
                Level level,
                BlockState state,
                IProbeHitData hitData) {
            BlockEntity be = level.getBlockEntity(hitData.getPos());
            if (!(be instanceof AveraBaseMachineBlockEntity machine)) {
                return;
            }
            if (machine.euCapacity() > 0) {
                info.mcText(
                        Component.translatable(
                                "gui.avera.energy",
                                (long) Math.floor(machine.storedEu()),
                                (long) Math.floor(machine.euCapacity())));
            }
            if (machine instanceof SolarManaConverterBlockEntity solar) {
                addDualTanks(
                        info,
                        solar.inorganicTank().getFluidAmount(),
                        solar.organicTank().getFluidAmount(),
                        AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY);
            } else if (machine instanceof ThermalManaConverterBlockEntity thermal) {
                info.mcText(
                        Component.translatable(
                                "gui.avera.heat",
                                thermal.engine().getHeatBuffer(),
                                ThermalConverterEngine.MAX_HEAT_BUFFER));
                addDualTanks(
                        info,
                        thermal.inorganicTank().getFluidAmount(),
                        thermal.organicTank().getFluidAmount(),
                        AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY);
            } else if (machine instanceof ManaFluidGeneratorBlockEntity gen) {
                addDualTanks(
                        info,
                        gen.inorganicTank().getFluidAmount(),
                        gen.organicTank().getFluidAmount(),
                        AveraConstants.GENERATOR_TANK_CAPACITY);
            } else if (machine instanceof AbstractManaFabricatorBlockEntity fab) {
                addDualTanks(
                        info,
                        fab.inorganicTank().getFluidAmount(),
                        fab.organicTank().getFluidAmount(),
                        AveraConstants.FABRICATOR_TANK_CAPACITY);
            } else if (machine instanceof HighVoltageExecutionerBlockEntity exec) {
                addDualTanks(
                        info,
                        exec.inorganicTank().getFluidAmount(),
                        exec.organicTank().getFluidAmount(),
                        AveraConstants.EXECUTIONER_TANK_CAPACITY);
            } else if (machine instanceof ManaQuencherBlockEntity quench) {
                addDualTanks(
                        info,
                        quench.inorganicTank().getFluidAmount(),
                        quench.organicTank().getFluidAmount(),
                        AveraConstants.QUENCHER_TANK_CAPACITY);
            } else if (machine instanceof ManaBombMakerBlockEntity bomb) {
                info.mcText(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.unstable_mana"),
                                bomb.unstableTank().getFluidAmount(),
                                AveraConstants.BOMB_MAKER_TANK_CAPACITY));
            } else if (machine instanceof ManaEnchantmentUpgraderBlockEntity upgrader) {
                info.mcText(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.translatable("fluid.avera.unstable_mana"),
                                upgrader.unstableTank().getFluidAmount(),
                                AveraConstants.UPGRADER_TANK_CAPACITY));
            }
        }

        private static void addDualTanks(IProbeInfo info, int inorg, int org, int cap) {
            info.mcText(
                    Component.translatable(
                            "gui.avera.fluid",
                            Component.translatable("fluid.avera.inorganic_mana"),
                            inorg,
                            cap));
            info.mcText(
                    Component.translatable(
                            "gui.avera.fluid",
                            Component.translatable("fluid.avera.organic_mana"),
                            org,
                            cap));
        }
    }
}

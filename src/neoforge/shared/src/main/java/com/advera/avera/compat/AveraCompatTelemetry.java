package com.advera.avera.compat;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.gui.AveraGuiHelper;
import com.advera.avera.machine.AveraMachineBlockEntityBase;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.power.EuBuffer;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Shared telemetry serialization and formatting for Jade, WTHIT, and The One Probe. */
public final class AveraCompatTelemetry {

    private AveraCompatTelemetry() {}

    public interface TagView {
        boolean contains(String key);

        int getInt(String key, int fallback);

        String getString(String key, String fallback);
    }

    public static void writeServerData(CompoundTag tag, BlockEntity be) {
        if (!(be instanceof AveraMachineBlockEntityBase machine)) {
            return;
        }
        tag.putBoolean("avera_machine", true);
        if (be instanceof EuBuffer euBuffer) {
            var reading = euBuffer.bufferedEu();
            tag.putInt("avera_eu", (int) Math.floor(reading.stored()));
            tag.putInt("avera_eu_cap", (int) Math.floor(reading.capacity()));
        }
        if (be instanceof ThermalManaConverterBlockEntity thermal) {
            tag.putInt("avera_hu", thermal.heatBuffer());
            tag.putInt("avera_hu_rate", thermal.lastHeatRate());
        }
        if (be instanceof ManaFluidGeneratorBlockEntity gen) {
            tag.putString("avera_gen_mode", gen.activeMode().name());
        }
        if (be instanceof HighVoltageExecutionerBlockEntity exec) {
            tag.putString("avera_exec_mode", exec.mode().name());
            tag.putInt("avera_exec_looting", exec.lootingLevel());
        }
        if (be instanceof ManaQuencherBlockEntity quencher) {
            tag.putString("avera_quench_target", quencher.targetKind().name());
        }

        var fluids = machine.fluidContents();
        tag.putInt("avera_tanks", fluids.size());
        for (int i = 0; i < fluids.size(); i++) {
            FluidContents fc = fluids.get(i);
            tag.putString("avera_t_name_" + i, fc.name() == null ? "" : fc.name().getString());
            tag.putInt("avera_t_amt_" + i, fc.amount());
            tag.putInt("avera_t_cap_" + i, fc.capacity());
        }
    }

    public static void appendClientLines(TagView view, Consumer<Component> sink) {
        if (!view.contains("avera_machine")) {
            return;
        }
        if (view.contains("avera_eu_cap")) {
            sink.accept(
                    Component.translatable(
                            "gui.avera.energy",
                            AveraGuiHelper.formatInt(view.getInt("avera_eu", 0)),
                            AveraGuiHelper.formatInt(view.getInt("avera_eu_cap", 0))));
        }
        if (view.contains("avera_hu")) {
            sink.accept(
                    Component.translatable(
                            "gui.avera.heat",
                            AveraGuiHelper.formatInt(view.getInt("avera_hu", 0)),
                            AveraGuiHelper.formatInt(ThermalConverterEngine.MAX_HEAT_BUFFER)));
        }
        if (view.contains("avera_gen_mode")) {
            String mode = view.getString("avera_gen_mode", "IDLE");
            String key =
                    switch (mode) {
                        case "INORGANIC_BURST" -> "gui.avera.generator.inorganic";
                        case "ORGANIC_ENDURANCE" -> "gui.avera.generator.organic";
                        case "DUAL_RESONANCE" -> "gui.avera.generator.resonance";
                        default -> "gui.avera.generator.idle";
                    };
            sink.accept(Component.translatable(key));
        }
        if (view.contains("avera_exec_mode")) {
            boolean fluid =
                    ExecutionMode.FLUID_HARVEST
                            .name()
                            .equals(view.getString("avera_exec_mode", ""));
            sink.accept(
                    Component.translatable(
                            fluid
                                    ? "gui.avera.executioner.mode.fluid"
                                    : "gui.avera.executioner.mode.loot"));
        }
        if (view.contains("avera_quench_target")) {
            boolean decay = "DECAY".equals(view.getString("avera_quench_target", ""));
            sink.accept(
                    Component.translatable(
                            decay
                                    ? "gui.avera.quencher.target.decay"
                                    : "gui.avera.quencher.target.arcane_strike"));
        }
        int tanks = view.getInt("avera_tanks", 0);
        for (int i = 0; i < tanks; i++) {
            int amt = view.getInt("avera_t_amt_" + i, 0);
            int cap = view.getInt("avera_t_cap_" + i, 0);
            String name = view.getString("avera_t_name_" + i, "");
            if (amt > 0 && !name.isEmpty()) {
                sink.accept(
                        Component.translatable(
                                "gui.avera.fluid",
                                Component.literal(name),
                                AveraGuiHelper.formatInt(amt),
                                AveraGuiHelper.formatInt(cap)));
            } else if (cap > 0) {
                sink.accept(
                        Component.translatable(
                                "gui.avera.fluid.empty", AveraGuiHelper.formatInt(cap)));
            }
        }
    }

    public static void appendServerLines(BlockEntity be, Consumer<Component> sink) {
        if (!(be instanceof AveraMachineBlockEntityBase machine)) {
            return;
        }
        if (be instanceof EuBuffer euBuffer) {
            var reading = euBuffer.bufferedEu();
            sink.accept(
                    Component.translatable(
                            "gui.avera.energy",
                            AveraGuiHelper.formatInt((int) Math.floor(reading.stored())),
                            AveraGuiHelper.formatInt((int) Math.floor(reading.capacity()))));
        }
        if (be instanceof ThermalManaConverterBlockEntity thermal) {
            sink.accept(
                    Component.translatable(
                            "gui.avera.heat",
                            AveraGuiHelper.formatInt(thermal.heatBuffer()),
                            AveraGuiHelper.formatInt(ThermalConverterEngine.MAX_HEAT_BUFFER)));
        }
        for (FluidContents fc : machine.fluidContents()) {
            if (fc.amount() > 0 && fc.name() != null) {
                sink.accept(
                        Component.translatable(
                                "gui.avera.fluid",
                                fc.name(),
                                AveraGuiHelper.formatInt(fc.amount()),
                                AveraGuiHelper.formatInt(fc.capacity())));
            } else if (fc.capacity() > 0) {
                sink.accept(
                        Component.translatable(
                                "gui.avera.fluid.empty", AveraGuiHelper.formatInt(fc.capacity())));
            }
        }
    }

    public static String modId() {
        return AveraConstants.MOD_ID;
    }
}

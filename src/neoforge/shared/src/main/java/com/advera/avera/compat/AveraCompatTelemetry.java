package com.advera.avera.compat;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.gui.AveraGuiHelper;
import com.machinera.mhera.logistics.FluidContentsProvider;
import com.machinera.mhera.power.EuBuffer;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Shared telemetry serialization and formatting for Jade, WTHIT, and The One Probe, driven
 * polymorphically by {@link AveraTelemetryProvider} with zero machine {@code instanceof} chains.
 */
public final class AveraCompatTelemetry {

    private AveraCompatTelemetry() {}

    public interface TagView {
        boolean contains(String key);

        int getInt(String key, int fallback);

        String getString(String key, String fallback);
    }

    private static boolean handledByMachineraEnergy(BlockEntity be) {
        return be instanceof EuBuffer buf && buf.bufferedEu().capacity() > 0.0;
    }

    private static boolean handledByMachineraFluids(BlockEntity be) {
        return be instanceof FluidContentsProvider;
    }

    public static void writeServerData(CompoundTag tag, BlockEntity be) {
        if (!(be instanceof AveraTelemetryProvider provider)) {
            return;
        }
        AveraTelemetryProvider.TelemetryData data = provider.snapshotAveraTelemetry();
        tag.putBoolean("avera_machine", true);
        if (data.hasEnergy() && !handledByMachineraEnergy(be)) {
            tag.putInt("avera_eu", (int) Math.min(Integer.MAX_VALUE, data.storedEu()));
            tag.putInt("avera_eu_cap", (int) Math.min(Integer.MAX_VALUE, data.capacityEu()));
        }
        if (data.hasHeat()) {
            tag.putInt("avera_hu", data.heatBuffer());
            tag.putInt("avera_hu_max", data.maxHeatBuffer());
        }

        var lines = data.statusLines();
        tag.putInt("avera_status_cnt", lines.size());
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            tag.putString("avera_st_k_" + i, line.translationKey());
            tag.putInt("avera_st_tr_" + i, line.argsAreTranslationKeys() ? 1 : 0);
            tag.putInt("avera_st_ac_" + i, line.args().size());
            for (int j = 0; j < line.args().size(); j++) {
                tag.putString("avera_st_a_" + i + "_" + j, line.args().get(j));
            }
        }

        if (!handledByMachineraFluids(be)) {
            var tanks = data.tanks();
            tag.putInt("avera_tanks", tanks.size());
            for (int i = 0; i < tanks.size(); i++) {
                var t = tanks.get(i);
                tag.putString("avera_t_name_" + i, t.displayName());
                tag.putInt("avera_t_amt_" + i, t.amountMb());
                tag.putInt("avera_t_cap_" + i, t.capacityMb());
            }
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
            int maxHu = view.getInt("avera_hu_max", AveraConstants.THERMAL_HEAT_BUFFER_MAX);
            sink.accept(
                    Component.translatable(
                            "gui.avera.heat",
                            AveraGuiHelper.formatInt(view.getInt("avera_hu", 0)),
                            AveraGuiHelper.formatInt(maxHu)));
        }

        int statusCount = view.getInt("avera_status_cnt", 0);
        for (int i = 0; i < statusCount; i++) {
            String key = view.getString("avera_st_k_" + i, "");
            if (key.isEmpty()) {
                continue;
            }
            boolean translateArgs = view.getInt("avera_st_tr_" + i, 0) != 0;
            int argCount = view.getInt("avera_st_ac_" + i, 0);
            if (argCount <= 0) {
                sink.accept(Component.translatable(key));
            } else {
                Object[] args = new Object[argCount];
                for (int j = 0; j < argCount; j++) {
                    String raw = view.getString("avera_st_a_" + i + "_" + j, "");
                    args[j] = translateArgs ? Component.translatable(raw) : raw;
                }
                sink.accept(Component.translatable(key, args));
            }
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
        if (!(be instanceof AveraTelemetryProvider provider)) {
            return;
        }
        AveraTelemetryProvider.TelemetryData data = provider.snapshotAveraTelemetry();
        if (data.hasEnergy() && !handledByMachineraEnergy(be)) {
            sink.accept(
                    Component.translatable(
                            "gui.avera.energy",
                            AveraGuiHelper.formatInt(data.storedEu()),
                            AveraGuiHelper.formatInt(data.capacityEu())));
        }
        if (data.hasHeat()) {
            sink.accept(
                    Component.translatable(
                            "gui.avera.heat",
                            AveraGuiHelper.formatInt(data.heatBuffer()),
                            AveraGuiHelper.formatInt(data.maxHeatBuffer())));
        }
        for (var line : data.statusLines()) {
            if (line.args().isEmpty()) {
                sink.accept(Component.translatable(line.translationKey()));
            } else {
                Object[] args = new Object[line.args().size()];
                for (int j = 0; j < line.args().size(); j++) {
                    String raw = line.args().get(j);
                    args[j] = line.argsAreTranslationKeys() ? Component.translatable(raw) : raw;
                }
                sink.accept(Component.translatable(line.translationKey(), args));
            }
        }
        if (!handledByMachineraFluids(be)) {
            for (var t : data.tanks()) {
                if (t.amountMb() > 0 && !t.displayName().isEmpty()) {
                    sink.accept(
                            Component.translatable(
                                    "gui.avera.fluid",
                                    Component.literal(t.displayName()),
                                    AveraGuiHelper.formatInt(t.amountMb()),
                                    AveraGuiHelper.formatInt(t.capacityMb())));
                } else if (t.capacityMb() > 0) {
                    sink.accept(
                            Component.translatable(
                                    "gui.avera.fluid.empty",
                                    AveraGuiHelper.formatInt(t.capacityMb())));
                }
            }
        }
    }

    public static String modId() {
        return AveraConstants.MOD_ID;
    }
}

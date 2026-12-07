package com.advera.avera.compat.top;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.compat.AveraCompatTelemetry;
import java.util.function.Function;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.InterModComms;

/**
 * Optional The One Probe (TOP) integration for all {@link AveraTelemetryProvider} machines on Forge
 * 1.19.2.
 */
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
            AveraCompatTelemetry.appendServerLines(
                    level.getBlockEntity(hitData.getPos()), info::mcText);
        }
    }
}

package com.advera.avera.compat.top;

import com.advera.avera.compat.AveraCompatTelemetry;
import java.util.function.Function;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.InterModComms;

/** Shared The One Probe (TOP) integration for Advera. */
public final class AveraTopCompat {

    private AveraTopCompat() {}

    public static void enqueue() {
        InterModComms.sendTo(
                "theoneprobe",
                "getTheOneProbe",
                () -> (Function<ITheOneProbe, Void>) AveraTopCompat::register);
    }

    private static Void register(ITheOneProbe probe) {
        probe.registerProvider(new AveraTopBlockProvider());
        return null;
    }

    public abstract static class BaseProvider implements IProbeInfoProvider {
        @Override
        public void addProbeInfo(
                ProbeMode mode,
                IProbeInfo info,
                Player player,
                Level level,
                BlockState state,
                IProbeHitData hitData) {
            var pos = hitData.getPos();
            if (!(level instanceof ServerLevel) || !level.hasChunkAt(pos)) {
                return;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) {
                AveraCompatTelemetry.appendServerLines(be, info::text);
            }
        }
    }
}

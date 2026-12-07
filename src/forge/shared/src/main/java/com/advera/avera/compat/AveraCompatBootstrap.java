package com.advera.avera.compat;

import com.advera.avera.compat.top.AveraTopCompat;
import net.minecraftforge.fml.ModList;

/** Isolated bootstrapper keeping all optional mod compatibility hooks inside {@code compat/}. */
public final class AveraCompatBootstrap {

    private AveraCompatBootstrap() {}

    public static void enqueueImc() {
        if (ModList.get().isLoaded("theoneprobe")) {
            AveraTopCompat.enqueueImc();
        }
    }
}

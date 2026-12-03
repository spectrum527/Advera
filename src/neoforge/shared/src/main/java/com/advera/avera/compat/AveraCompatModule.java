package com.advera.avera.compat;

import com.advera.avera.platform.AveraPlatform;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;

/**
 * Isolated optional-mod compatibility bootstrapper invoked reflectively by {@code Advera}.
 *
 * <p>JEI ({@code @JeiPlugin}), EMI ({@code @EmiEntrypoint}), Jade ({@code @WailaPlugin}), WTHIT
 * ({@code wthit_plugins.json}), and Wikiera ({@code META-INF/services}) are auto-discovered only
 * when present; TOP uses safe IMC guarded by {@code ModList.isLoaded("theoneprobe")}.
 */
public final class AveraCompatModule {

    private AveraCompatModule() {}

    public static void install(IEventBus modBus, IEventBus gameBus, Dist dist) {
        if (AveraPlatform.isModLoaded("theoneprobe")) {
            modBus.addListener(
                    InterModEnqueueEvent.class,
                    event -> com.advera.avera.compat.top.AveraTopCompat.enqueue());
        }
    }
}

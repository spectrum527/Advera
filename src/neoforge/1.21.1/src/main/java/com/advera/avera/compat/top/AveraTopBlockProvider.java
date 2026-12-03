package com.advera.avera.compat.top;

import com.advera.avera.common.AveraConstants;
import net.minecraft.resources.ResourceLocation;

/** NeoForge 1.21.1 The One Probe provider returning a {@link ResourceLocation} ID. */
final class AveraTopBlockProvider extends AveraTopCompat.BaseProvider {

    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(AveraConstants.MOD_ID, "machine_info");

    @Override
    public ResourceLocation getID() {
        return ID;
    }
}

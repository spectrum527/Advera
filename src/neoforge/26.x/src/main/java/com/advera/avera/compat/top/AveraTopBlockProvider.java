package com.advera.avera.compat.top;

import com.advera.avera.common.AveraConstants;
import net.minecraft.resources.Identifier;

/** NeoForge 26.x The One Probe provider returning an {@link Identifier} ID. */
final class AveraTopBlockProvider extends AveraTopCompat.BaseProvider {

    private static final Identifier ID =
            Identifier.fromNamespaceAndPath(AveraConstants.MOD_ID, "machine_info");

    @Override
    public Identifier getID() {
        return ID;
    }
}

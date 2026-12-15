package com.advera.avera.network;

import com.advera.avera.common.mana.ManaFuelUpdate;
import com.advera.avera.gui.ManaFluidGeneratorMenu;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Optional fuel payload for one open generator menu. */
public record FuelSync(ManaFuelUpdate update) implements CustomPacketPayload {
    public static final Type<FuelSync> TYPE = AveraPlatform.payloadType("active_fuel");
    public static final StreamCodec<RegistryFriendlyByteBuf, FuelSync> CODEC =
            StreamCodec.of(
                    (buf, msg) -> buf.writeByteArray(msg.update().encode()),
                    buf ->
                            new FuelSync(
                                    ManaFuelUpdate.decode(
                                            buf.readByteArray(ManaFuelUpdate.MAX_BYTES))));

    @Override
    public Type<FuelSync> type() {
        return TYPE;
    }

    /** Only update the menu on this connection. */
    public static void handle(FuelSync message, IPayloadContext context) {
        if (context.player().containerMenu instanceof ManaFluidGeneratorMenu menu) {
            menu.receiveFuel(message.update());
        }
    }

    /** Older clients keep the original menu data. */
    public static void send(ServerPlayer player, ManaFuelUpdate update) {
        if (player.connection != null
                && player.connection.getConnection().isConnected()
                && player.connection.hasChannel(TYPE))
            PacketDistributor.sendToPlayer(player, new FuelSync(update));
    }
}

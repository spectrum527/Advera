package com.advera.avera.network;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.common.mana.ManaFuelUpdate;
import com.advera.avera.machine.ManaFluidGeneratorMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Optional clientbound fuel details, independent of the existing machine controls. */
public final class FuelSync {
    private static final SimpleChannel CHANNEL =
            NetworkRegistry.newSimpleChannel(
                    AveraBridgePlatform.rl("active_fuel"),
                    () -> "1",
                    NetworkRegistry.acceptMissingOr("1"),
                    NetworkRegistry.acceptMissingOr("1"));

    private FuelSync() {}

    static void register() {
        CHANNEL.messageBuilder(ManaFuelUpdate.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((update, buf) -> buf.writeByteArray(update.encode()))
                .decoder(buf -> ManaFuelUpdate.decode(buf.readByteArray(ManaFuelUpdate.MAX_BYTES)))
                .consumerMainThread((update, ctx) -> Client.apply(update))
                .add();
    }

    private static final class Client {
        static void apply(ManaFuelUpdate update) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            if (player != null && player.containerMenu instanceof ManaFluidGeneratorMenu menu) {
                menu.receiveFuel(update);
            }
        }
    }

    /** Leave clients predating this channel on their original menu data. */
    public static void send(ServerPlayer player, ManaFuelUpdate update) {
        if (player.connection == null) return;
        var connection = AveraForgeCompat.connection(player);
        if (connection != null && connection.isConnected() && CHANNEL.isRemotePresent(connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), update);
        }
    }
}

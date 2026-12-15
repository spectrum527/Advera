package com.advera.avera.network;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Forge 1.19.2 {@link SimpleChannel} networking for interactive Advera machine GUIs. */
public final class AveraNetwork {

    private static final String PROTOCOL_VERSION = "4";

    public static final SimpleChannel CHANNEL =
            NetworkRegistry.newSimpleChannel(
                    AveraBridgePlatform.rl("main"),
                    () -> PROTOCOL_VERSION,
                    PROTOCOL_VERSION::equals,
                    PROTOCOL_VERSION::equals);

    private static boolean registered;

    private AveraNetwork() {}

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        FuelSync.register();
        int id = 0;
        CHANNEL.messageBuilder(ExecutionerActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ExecutionerActionPacket::encode)
                .decoder(ExecutionerActionPacket::decode)
                .consumerMainThread(ExecutionerActionPacket::handle)
                .add();
        CHANNEL.messageBuilder(QuencherTogglePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(QuencherTogglePacket::encode)
                .decoder(QuencherTogglePacket::decode)
                .consumerMainThread(QuencherTogglePacket::handle)
                .add();
        CHANNEL.messageBuilder(UpgraderActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(UpgraderActionPacket::encode)
                .decoder(UpgraderActionPacket::decode)
                .consumerMainThread(UpgraderActionPacket::handle)
                .add();
        CHANNEL.messageBuilder(QuencherSelectPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(QuencherSelectPacket::encode)
                .decoder(QuencherSelectPacket::decode)
                .consumerMainThread(QuencherSelectPacket::handle)
                .add();
        CHANNEL.messageBuilder(ConverterRoutingPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ConverterRoutingPacket::encode)
                .decoder(ConverterRoutingPacket::decode)
                .consumerMainThread(ConverterRoutingPacket::handle)
                .add();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    private static boolean canAccess(ServerPlayer player, BlockPos pos) {
        return player != null
                && AveraForgeCompat.level(player).isLoaded(pos)
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                        <= 64.0;
    }

    public record ExecutionerActionPacket(BlockPos pos, boolean toggleMode, int lootingLevel) {

        static void encode(ExecutionerActionPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeBoolean(msg.toggleMode);
            buf.writeVarInt(msg.lootingLevel);
        }

        static ExecutionerActionPacket decode(FriendlyByteBuf buf) {
            return new ExecutionerActionPacket(
                    buf.readBlockPos(), buf.readBoolean(), buf.readVarInt());
        }

        static void handle(ExecutionerActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (!canAccess(player, msg.pos)) {
                return;
            }
            BlockEntity be = AveraForgeCompat.level(player).getBlockEntity(msg.pos);
            if (be instanceof HighVoltageExecutionerBlockEntity exec) {
                if (msg.toggleMode) {
                    exec.toggleMode();
                }
                if (msg.lootingLevel >= 0) {
                    exec.setLootingLevel(msg.lootingLevel);
                }
            }
        }
    }

    public record QuencherTogglePacket(BlockPos pos) {

        static void encode(QuencherTogglePacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
        }

        static QuencherTogglePacket decode(FriendlyByteBuf buf) {
            return new QuencherTogglePacket(buf.readBlockPos());
        }

        static void handle(QuencherTogglePacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (!canAccess(player, msg.pos)) {
                return;
            }
            BlockEntity be = AveraForgeCompat.level(player).getBlockEntity(msg.pos);
            if (be instanceof ManaQuencherBlockEntity quencher) {
                quencher.cycleTargetRecipe();
            }
        }
    }

    public record QuencherSelectPacket(BlockPos pos, String enchantId) {

        static void encode(QuencherSelectPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeUtf(msg.enchantId == null ? "" : msg.enchantId, 128);
        }

        static QuencherSelectPacket decode(FriendlyByteBuf buf) {
            return new QuencherSelectPacket(buf.readBlockPos(), buf.readUtf(128));
        }

        static void handle(QuencherSelectPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (!canAccess(player, msg.pos)) {
                return;
            }
            BlockEntity be = AveraForgeCompat.level(player).getBlockEntity(msg.pos);
            if (be instanceof ManaQuencherBlockEntity quencher) {
                quencher.selectTargetEnchantment(msg.enchantId);
            }
        }
    }

    public record UpgraderActionPacket(BlockPos pos, int action, String enchantId) {

        public static final int ACTION_SELECT = 0;
        public static final int ACTION_START = 1;

        static void encode(UpgraderActionPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeVarInt(msg.action);
            buf.writeUtf(msg.enchantId == null ? "" : msg.enchantId, 128);
        }

        static UpgraderActionPacket decode(FriendlyByteBuf buf) {
            return new UpgraderActionPacket(buf.readBlockPos(), buf.readVarInt(), buf.readUtf(128));
        }

        static void handle(UpgraderActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (!canAccess(player, msg.pos)) {
                return;
            }
            BlockEntity be = AveraForgeCompat.level(player).getBlockEntity(msg.pos);
            if (be instanceof ManaEnchantmentUpgraderBlockEntity upgrader) {
                if (msg.action == ACTION_SELECT) {
                    upgrader.selectEnchantment(msg.enchantId);
                } else if (msg.action == ACTION_START) {
                    upgrader.requestStartUpgrade(msg.enchantId);
                }
            }
        }
    }

    public record ConverterRoutingPacket(BlockPos pos, int face, int delta) {

        public static ConverterRoutingPacket reset(BlockPos pos) {
            return new ConverterRoutingPacket(pos, -1, 0);
        }

        static void encode(ConverterRoutingPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeVarInt(msg.face);
            buf.writeVarInt(msg.delta);
        }

        static ConverterRoutingPacket decode(FriendlyByteBuf buf) {
            return new ConverterRoutingPacket(
                    buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
        }

        static void handle(ConverterRoutingPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (!canAccess(player, msg.pos) || player.isSpectator()) {
                return;
            }
            var level = AveraForgeCompat.level(player);
            if (!level.mayInteract(player, msg.pos)) {
                return;
            }
            BlockEntity be = level.getBlockEntity(msg.pos);
            if (be instanceof SolarManaConverterBlockEntity solar) {
                if (msg.face < 0) {
                    solar.resetFluidRouting();
                } else {
                    solar.cycleFaceFluidOutput(msg.face, msg.delta < 0 ? -1 : 1);
                }
            } else if (be instanceof ThermalManaConverterBlockEntity thermal) {
                if (msg.face < 0) {
                    thermal.resetFluidRouting();
                } else {
                    thermal.cycleFaceFluidOutput(msg.face, msg.delta < 0 ? -1 : 1);
                }
            }
        }
    }
}

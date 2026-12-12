package com.advera.avera.network;

import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serverbound C2S payload for interactive Advera machine GUI controls:
 *
 * <ul>
 *   <li>{@link #ACTION_EXECUTIONER_TOGGLE_MODE}
 *   <li>{@link #ACTION_EXECUTIONER_SET_LOOTING} (arg = 0..3)
 *   <li>{@link #ACTION_QUENCHER_TOGGLE_TARGET}
 *   <li>{@link #ACTION_UPGRADER_SELECT} (stringArg = enchantmentId)
 *   <li>{@link #ACTION_UPGRADER_START} (stringArg = enchantmentId)
 * </ul>
 */
public record AveraMachineActionPayload(BlockPos pos, int action, int intArg, String stringArg)
        implements CustomPacketPayload {

    public static final int ACTION_EXECUTIONER_TOGGLE_MODE = 1;
    public static final int ACTION_EXECUTIONER_SET_LOOTING = 2;
    public static final int ACTION_QUENCHER_TOGGLE_TARGET = 3;
    public static final int ACTION_UPGRADER_SELECT = 4;
    public static final int ACTION_UPGRADER_START = 5;
    public static final int ACTION_QUENCHER_SELECT_TARGET = 6;
    public static final int ACTION_CONVERTER_CYCLE_FACE = 7;
    public static final int ACTION_CONVERTER_RESET_ROUTING = 8;

    public static int packFaceCycleArg(int relativeFace, int delta) {
        return (relativeFace & 0x7) | (delta < 0 ? 0x10 : 0);
    }

    public static final CustomPacketPayload.Type<AveraMachineActionPayload> TYPE =
            AveraPlatform.payloadType("machine_action");

    public static final StreamCodec<RegistryFriendlyByteBuf, AveraMachineActionPayload> CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC,
                    AveraMachineActionPayload::pos,
                    ByteBufCodecs.VAR_INT,
                    AveraMachineActionPayload::action,
                    ByteBufCodecs.VAR_INT,
                    AveraMachineActionPayload::intArg,
                    ByteBufCodecs.STRING_UTF8,
                    AveraMachineActionPayload::stringArg,
                    AveraMachineActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AveraMachineActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        var level = player.level();
        if (!level.hasChunkAt(payload.pos())
                || player.distanceToSqr(
                                payload.pos().getX() + 0.5,
                                payload.pos().getY() + 0.5,
                                payload.pos().getZ() + 0.5)
                        > 64.0) {
            return;
        }
        var be = level.getBlockEntity(payload.pos());
        switch (payload.action()) {
            case ACTION_EXECUTIONER_TOGGLE_MODE -> {
                if (be instanceof HighVoltageExecutionerBlockEntity exec) {
                    exec.toggleMode();
                }
            }
            case ACTION_EXECUTIONER_SET_LOOTING -> {
                if (be instanceof HighVoltageExecutionerBlockEntity exec) {
                    exec.setLootingLevel(payload.intArg());
                }
            }
            case ACTION_QUENCHER_TOGGLE_TARGET -> {
                if (be instanceof ManaQuencherBlockEntity quencher) {
                    quencher.toggleTargetKind();
                }
            }
            case ACTION_QUENCHER_SELECT_TARGET -> {
                if (be instanceof ManaQuencherBlockEntity quencher) {
                    quencher.selectTargetEnchantment(payload.stringArg());
                }
            }
            case ACTION_UPGRADER_SELECT -> {
                if (be instanceof ManaEnchantmentUpgraderBlockEntity upgrader) {
                    upgrader.selectEnchantment(payload.stringArg());
                }
            }
            case ACTION_UPGRADER_START -> {
                if (be instanceof ManaEnchantmentUpgraderBlockEntity upgrader) {
                    upgrader.startUpgrade(payload.stringArg());
                }
            }
            case ACTION_CONVERTER_CYCLE_FACE -> {
                if (player.isSpectator() || !level.mayInteract(player, payload.pos())) {
                    return;
                }
                int face = payload.intArg() & 0x7;
                int delta = (payload.intArg() & 0x10) != 0 ? -1 : 1;
                if (be instanceof SolarManaConverterBlockEntity solar) {
                    solar.cycleFaceFluidOutput(face, delta);
                } else if (be instanceof ThermalManaConverterBlockEntity thermal) {
                    thermal.cycleFaceFluidOutput(face, delta);
                }
            }
            case ACTION_CONVERTER_RESET_ROUTING -> {
                if (player.isSpectator() || !level.mayInteract(player, payload.pos())) {
                    return;
                }
                if (be instanceof SolarManaConverterBlockEntity solar) {
                    solar.resetFluidRouting();
                } else if (be instanceof ThermalManaConverterBlockEntity thermal) {
                    thermal.resetFluidRouting();
                }
            }
            default -> {}
        }
    }
}

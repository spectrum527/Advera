package com.advera.avera.entity;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** Forge 1.20.1 concrete thrown Unstable Mana Bomb entity ({@code avera:unstable_mana_bomb}). */
public class UnstableManaBombEntity extends AbstractUnstableManaBombEntity {

    public UnstableManaBombEntity(EntityType<? extends UnstableManaBombEntity> type, Level level) {
        super(type, level);
    }

    public UnstableManaBombEntity(Level level, LivingEntity shooter) {
        super(level, shooter);
    }

    public UnstableManaBombEntity(Level level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}

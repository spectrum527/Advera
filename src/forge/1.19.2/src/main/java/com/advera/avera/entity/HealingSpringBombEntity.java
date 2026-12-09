package com.advera.avera.entity;

import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** Forge 1.19.2 concrete thrown Healing Spring Bomb entity ({@code avera:healing_spring_bomb}). */
public class HealingSpringBombEntity extends AbstractHealingSpringBombEntity {

    public HealingSpringBombEntity(
            EntityType<? extends HealingSpringBombEntity> type, Level level) {
        super(type, level);
    }

    public HealingSpringBombEntity(Level level, LivingEntity shooter) {
        super(level, shooter);
    }

    public HealingSpringBombEntity(Level level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}

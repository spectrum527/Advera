package com.advera.avera.platform;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** NeoForge 1.21.1 ThrowableItemProjectile base. */
public abstract class AveraProjectileBase extends ThrowableItemProjectile {

    protected AveraProjectileBase(EntityType<? extends AveraProjectileBase> type, Level level) {
        super(type, level);
    }

    protected AveraProjectileBase(
            EntityType<? extends AveraProjectileBase> type,
            LivingEntity shooter,
            Level level,
            ItemStack item) {
        super(type, shooter, level);
        if (item != null && !item.isEmpty()) {
            setItem(item);
        }
    }

    protected AveraProjectileBase(
            EntityType<? extends AveraProjectileBase> type,
            double x,
            double y,
            double z,
            Level level,
            ItemStack item) {
        super(type, x, y, z, level);
        if (item != null && !item.isEmpty()) {
            setItem(item);
        }
    }
}

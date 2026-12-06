package com.advera.avera.entity;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.combat.AveraDamageSources;
import com.advera.avera.common.alchemy.BombFalloffMath;
import com.advera.avera.config.AveraConfig;
import com.advera.avera.registry.AveraRegistries;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Thrown Unstable Mana Bomb entity ({@code avera:unstable_mana_bomb}).
 *
 * <p>Detonates on block or entity impact with ZERO block destruction and ZERO fire, dealing
 * armor-bypassing magic falloff damage ({@code 30 -> 6} across radius {@code 4.0}), sparing tamed
 * pets and armor stands while remaining able to hurt the thrower.
 */
public class UnstableManaBombEntity extends ThrowableItemProjectile {

    public UnstableManaBombEntity(EntityType<? extends UnstableManaBombEntity> type, Level level) {
        super(type, level);
    }

    public UnstableManaBombEntity(Level level, LivingEntity shooter) {
        super(AveraRegistries.UNSTABLE_MANA_BOMB_ENTITY.get(), shooter, level);
    }

    public UnstableManaBombEntity(Level level, double x, double y, double z) {
        super(AveraRegistries.UNSTABLE_MANA_BOMB_ENTITY.get(), x, y, z, level);
    }

    @Override
    protected Item getDefaultItem() {
        return AveraRegistries.UNSTABLE_MANA_BOMB.get();
    }

    @Override
    protected void onHit(HitResult hitResult) {
        super.onHit(hitResult);
        if (!level.isClientSide) {
            detonate(hitResult.getLocation());
            discard();
        }
    }

    private void detonate(Vec3 center) {
        double radius = AveraConfig.bombRadius();
        double centerDamage = AveraConfig.bombCenterDamage();
        Entity owner = getOwner();
        DamageSource source = AveraDamageSources.unstableManaExplosion(this, owner);

        AABB box =
                new AABB(
                        center.x - radius,
                        center.y - radius,
                        center.z - radius,
                        center.x + radius,
                        center.y + radius,
                        center.z + radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box);
        for (LivingEntity target : targets) {
            if (!target.isAlive() || target.isSpectator()) {
                continue;
            }
            boolean isTamedOrOwned =
                    (target instanceof TamableAnimal tamable && tamable.isTame())
                            || (target instanceof OwnableEntity ownable
                                    && ownable.getOwnerUUID() != null);
            boolean isArmorStand = target instanceof ArmorStand;
            boolean isBombImmune = target.getType().is(AveraBridgePlatform.BOMB_IMMUNE_TAG);
            if (!BombFalloffMath.shouldDamageEntity(isTamedOrOwned, isArmorStand, isBombImmune)) {
                continue;
            }
            double dist =
                    target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).distanceTo(center);
            double damage = BombFalloffMath.damageAtDistance(dist, centerDamage, radius);
            if (damage > 0.0) {
                target.hurt(source, (float) damage);
            }
        }

        level.playSound(
                null,
                center.x,
                center.y,
                center.z,
                SoundEvents.GENERIC_EXPLODE,
                SoundSource.HOSTILE,
                1.2F,
                1.25F);
        if (level instanceof ServerLevel server) {
            server.sendParticles(
                    ParticleTypes.EXPLOSION_EMITTER,
                    center.x,
                    center.y,
                    center.z,
                    1,
                    0.0,
                    0.0,
                    0.0,
                    0.0);
            server.sendParticles(
                    ParticleTypes.DRAGON_BREATH,
                    center.x,
                    center.y,
                    center.z,
                    48,
                    radius * 0.45,
                    radius * 0.35,
                    radius * 0.45,
                    0.08);
            server.sendParticles(
                    ParticleTypes.WITCH,
                    center.x,
                    center.y,
                    center.z,
                    32,
                    radius * 0.4,
                    radius * 0.3,
                    radius * 0.4,
                    0.05);
        }
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}

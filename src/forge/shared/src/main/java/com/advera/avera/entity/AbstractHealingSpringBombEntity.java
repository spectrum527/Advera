package com.advera.avera.entity;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.common.alchemy.HealingSpringBombMath;
import com.advera.avera.registry.AveraRegistries;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shared base logic for thrown Healing Spring Bomb entities ({@code avera:healing_spring_bomb}).
 *
 * <p>Bursts on block or entity impact with ZERO block damage: within a 4-block radius, extinguishes
 * fire, cleanses Poison and Wither, heals 4 HP immediately, and grants 3 seconds of Regeneration
 * II. Strictly excludes hostile {@link Enemy} mobs, {@link ArmorStand}s, and entities in {@code
 * #avera:healing_spring_blacklist}.
 */
public abstract class AbstractHealingSpringBombEntity extends ThrowableItemProjectile {

    protected AbstractHealingSpringBombEntity(
            EntityType<? extends AbstractHealingSpringBombEntity> type, Level level) {
        super(type, level);
    }

    protected AbstractHealingSpringBombEntity(Level level, LivingEntity shooter) {
        super(AveraRegistries.HEALING_SPRING_BOMB_ENTITY.get(), shooter, level);
    }

    protected AbstractHealingSpringBombEntity(Level level, double x, double y, double z) {
        super(AveraRegistries.HEALING_SPRING_BOMB_ENTITY.get(), x, y, z, level);
    }

    @Override
    protected Item getDefaultItem() {
        return AveraRegistries.HEALING_SPRING_BOMB.get();
    }

    @Override
    protected void onHit(HitResult hitResult) {
        super.onHit(hitResult);
        Level lvl = AveraForgeCompat.level(this);
        if (!lvl.isClientSide) {
            detonate(lvl, hitResult.getLocation());
            discard();
        }
    }

    private void detonate(Level lvl, Vec3 center) {
        double radius = HealingSpringBombMath.DEFAULT_RADIUS;
        AABB box =
                new AABB(
                        center.x - radius,
                        center.y - radius,
                        center.z - radius,
                        center.x + radius,
                        center.y + radius,
                        center.z + radius);
        List<LivingEntity> targets = lvl.getEntitiesOfClass(LivingEntity.class, box);
        for (LivingEntity target : targets) {
            if (!target.isAlive() || target.isSpectator()) {
                continue;
            }
            boolean isEnemy = target instanceof Enemy;
            boolean isHealingBlacklisted =
                    target.getType().is(AveraBridgePlatform.HEALING_SPRING_BLACKLIST_TAG);
            boolean isArmorStand = target instanceof ArmorStand;
            double dist =
                    target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).distanceTo(center);
            if (!HealingSpringBombMath.shouldHealEntity(
                    isEnemy, isHealingBlacklisted, isArmorStand, dist, radius)) {
                continue;
            }
            if (target.isOnFire()) {
                target.clearFire();
            }
            target.removeEffect(MobEffects.POISON);
            target.removeEffect(MobEffects.WITHER);
            target.heal(HealingSpringBombMath.INSTANT_HEAL_AMOUNT);
            target.addEffect(
                    new MobEffectInstance(
                            MobEffects.REGENERATION,
                            HealingSpringBombMath.REGEN_DURATION_TICKS,
                            HealingSpringBombMath.REGEN_AMPLIFIER,
                            true,
                            true));
        }

        lvl.playSound(
                null,
                center.x,
                center.y,
                center.z,
                SoundEvents.SPLASH_POTION_BREAK,
                SoundSource.PLAYERS,
                1.0F,
                1.05F);
        if (lvl instanceof ServerLevel server) {
            server.sendParticles(
                    ParticleTypes.CLOUD,
                    center.x,
                    center.y + 0.25,
                    center.z,
                    36,
                    radius * 0.45,
                    0.55,
                    radius * 0.45,
                    0.04);
            server.sendParticles(
                    ParticleTypes.SPLASH,
                    center.x,
                    center.y + 0.15,
                    center.z,
                    40,
                    radius * 0.5,
                    0.45,
                    radius * 0.5,
                    0.08);
            server.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER,
                    center.x,
                    center.y + 0.5,
                    center.z,
                    20,
                    radius * 0.45,
                    0.6,
                    radius * 0.45,
                    0.02);
        }
    }
}

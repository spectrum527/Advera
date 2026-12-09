package com.advera.avera.item;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.alchemy.HealingSpringBombMath;
import com.advera.avera.platform.AveraPlatform;
import com.advera.avera.platform.AveraProjectileBase;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Thrown Healing Spring Bomb projectile ({@code avera:healing_spring_bomb}).
 *
 * <p>Bursts on block or entity impact with ZERO block damage: within a 4-block radius, extinguishes
 * fire, cleanses Poison and Wither, heals 4 HP immediately, and grants 3 seconds of Regeneration
 * II. Strictly excludes hostile {@link Enemy} mobs, {@link ArmorStand}s, and entities in {@code
 * #avera:healing_spring_blacklist}.
 */
public class HealingSpringBombEntity extends AveraProjectileBase {

    public HealingSpringBombEntity(
            EntityType<? extends HealingSpringBombEntity> type, Level level) {
        super(type, level);
    }

    public HealingSpringBombEntity(
            EntityType<? extends HealingSpringBombEntity> type,
            LivingEntity shooter,
            Level level,
            ItemStack item) {
        super(type, shooter, level, item);
    }

    public HealingSpringBombEntity(
            EntityType<? extends HealingSpringBombEntity> type,
            double x,
            double y,
            double z,
            Level level,
            ItemStack item) {
        super(type, x, y, z, level, item);
    }

    @Override
    protected Item getDefaultItem() {
        return AveraRegistries.HEALING_SPRING_BOMB.get();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server && !isRemoved()) {
            detonate(server, result.getLocation());
            discard();
        }
    }

    private void detonate(ServerLevel server, Vec3 center) {
        double radius = HealingSpringBombMath.DEFAULT_RADIUS;

        server.playSound(
                null,
                center.x,
                center.y,
                center.z,
                SoundEvents.SPLASH_POTION_BREAK,
                SoundSource.PLAYERS,
                1.0F,
                1.05F);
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

        AABB box = new AABB(center, center).inflate(radius);
        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!target.isAlive() || target.isSpectator()) {
                continue;
            }
            boolean isEnemy = target instanceof Enemy;
            boolean isHealingBlacklisted =
                    AveraPlatform.hasEntityTag(target, "avera:healing_spring_blacklist");
            boolean isArmorStand = target instanceof ArmorStand;
            double distance =
                    target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).distanceTo(center);
            if (!HealingSpringBombMath.shouldHealEntity(
                    isEnemy, isHealingBlacklisted, isArmorStand, distance, radius)) {
                continue;
            }
            if (target.isOnFire()) {
                target.extinguishFire();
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
    }
}

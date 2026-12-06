package com.advera.avera.item;

import com.advera.avera.AveraConfig;
import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombFalloffMath;
import com.advera.avera.platform.AveraPlatform;
import com.advera.avera.platform.AveraProjectileBase;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Thrown Unstable Mana Bomb projectile ({@code avera:unstable_mana_bomb}).
 *
 * <p>Detonates cleanly on block or entity impact with ZERO block destruction or fire, dealing
 * smooth 30->6 armor-bypassing magic damage ({@code avera:unstable_mana_explosion}) across a
 * 4-block radius. Exempts tamed/owned companions and armor stands; DOES NOT exempt the thrower.
 */
public class UnstableManaBombEntity extends AveraProjectileBase {

    public UnstableManaBombEntity(EntityType<? extends UnstableManaBombEntity> type, Level level) {
        super(type, level);
    }

    public UnstableManaBombEntity(
            EntityType<? extends UnstableManaBombEntity> type,
            LivingEntity shooter,
            Level level,
            ItemStack item) {
        super(type, shooter, level, item);
    }

    public UnstableManaBombEntity(
            EntityType<? extends UnstableManaBombEntity> type,
            double x,
            double y,
            double z,
            Level level,
            ItemStack item) {
        super(type, x, y, z, level, item);
    }

    @Override
    protected Item getDefaultItem() {
        return AveraRegistries.UNSTABLE_MANA_BOMB.get();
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
        double radius = AveraConfig.bombRadius();
        double centerDamage = AveraConfig.bombCenterDamage();

        server.playSound(
                null,
                center.x,
                center.y,
                center.z,
                SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.PLAYERS,
                1.2F,
                1.35F);
        server.sendParticles(
                ParticleTypes.EXPLOSION, center.x, center.y, center.z, 6, 0.6, 0.6, 0.6, 0.05);
        server.sendParticles(
                ParticleTypes.PORTAL,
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
                36,
                radius * 0.5,
                radius * 0.4,
                radius * 0.5,
                0.05);

        AABB box = new AABB(center, center).inflate(radius);
        var source =
                AveraPlatform.damageSource(
                        server, AveraConstants.DAMAGE_UNSTABLE_MANA_EXPLOSION_ID, this, getOwner());

        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!target.isAlive() || target.isSpectator()) {
                continue;
            }
            boolean isTamedOrOwned = AveraPlatform.isTamedOrOwned(target);
            boolean isArmorStand = target instanceof ArmorStand;
            boolean isBombImmune = AveraPlatform.hasEntityTag(target, "avera:bomb_immune");
            if (!BombFalloffMath.shouldDamageEntity(isTamedOrOwned, isArmorStand, isBombImmune)) {
                continue;
            }
            double distance =
                    target.position().add(0, target.getBbHeight() * 0.5, 0).distanceTo(center);
            double damage = BombFalloffMath.damageAtDistance(distance, centerDamage, radius);
            if (damage > 0.0) {
                AveraPlatform.hurtEntity(target, server, source, (float) damage);
            }
        }
    }
}

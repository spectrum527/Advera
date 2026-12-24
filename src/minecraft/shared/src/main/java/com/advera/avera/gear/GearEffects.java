package com.advera.avera.gear;

import com.advera.avera.common.gear.RadiantGear;
import com.advera.avera.common.quench.RecursionGuard;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.phys.*;

/** Shared hit effects. The arcane bonus must not start another chain of weapon effects. */
final class GearEffects {
    static void damage(
            LivingEntity target,
            LivingEntity attacker,
            float amount,
            boolean arrow,
            Consumer<Float> magic) {
        if (target == attacker || amount <= 0 || RecursionGuard.ARCANE_STRIKE.isActive()) return;
        if (Gear.fullSuit(target))
            attacker.addEffect(
                    new MobEffectInstance(MobEffects.WEAKNESS, RadiantGear.WEAKNESS_TICKS, 0));
        float bonus = RadiantGear.magicDamage(amount);
        if (!arrow || bonus <= 0 || !target.isAlive()) return;
        RecursionGuard.ARCANE_STRIKE.runGuarded(
                () -> {
                    int ticks = target.invulnerableTime;
                    target.invulnerableTime = 0;
                    try {
                        magic.accept(bonus);
                    } finally {
                        target.invulnerableTime = ticks;
                    }
                });
    }

    /**
     * Retain vanilla target rules. Supply lightning only when weather or cover would suppress it.
     */
    static void lightning(ServerLevel level, Entity owner, HitResult hit) {
        var pos =
                hit instanceof EntityHitResult entity
                        ? entity.getEntity().blockPosition()
                        : hit instanceof BlockHitResult block
                                        && level.getBlockState(block.getBlockPos()).getBlock()
                                                instanceof LightningRodBlock
                                ? block.getBlockPos()
                                : null;
        if (pos == null || level.isThundering() && level.canSeeSky(pos)) return;
        var bolt = GearRegistration.bolt(level);
        if (bolt == null) return;
        var location = Vec3.atBottomCenterOf(pos);
        bolt.setPos(location.x, location.y, location.z);
        if (owner instanceof ServerPlayer player) bolt.setCause(player);
        level.addFreshEntity(bolt);
    }
}

package com.advera.avera.combat;

import com.advera.avera.common.AveraConstants;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Factory for Advera's armor-bypassing magic {@link DamageSource} instances and combat-trigger
 * classification on Forge 1.19.2.
 */
public final class AveraDamageSources {

    public static final String ARCANE_STRIKE_ID = "avera.arcane_strike";
    public static final String UNSTABLE_MANA_BURN_ID = "avera.unstable_mana_burn";
    public static final String UNSTABLE_MANA_EXPLOSION_ID = "avera.unstable_mana_explosion";

    private AveraDamageSources() {}

    public static DamageSource arcaneStrike(Level level, @Nullable LivingEntity attacker) {
        DamageSource source =
                attacker != null
                        ? new EntityDamageSource(ARCANE_STRIKE_ID, attacker)
                        : new DamageSource(ARCANE_STRIKE_ID);
        return source.bypassArmor().setMagic();
    }

    public static DamageSource unstableManaBurn(Level level) {
        return new DamageSource(UNSTABLE_MANA_BURN_ID).bypassArmor().setMagic();
    }

    /** Resolves a Forge 1.19.2 {@link DamageSource} by registry-style damage type ID. */
    public static DamageSource byId(Level level, @Nullable String damageTypeId) {
        if (damageTypeId == null || damageTypeId.isBlank()) {
            return unstableManaBurn(level);
        }
        if (AveraConstants.DAMAGE_UNSTABLE_MANA_BURN_ID.equals(damageTypeId)) {
            return unstableManaBurn(level);
        }
        if (AveraConstants.DAMAGE_ARCANE_STRIKE_ID.equals(damageTypeId)) {
            return arcaneStrike(level, null);
        }
        if (AveraConstants.DAMAGE_UNSTABLE_MANA_EXPLOSION_ID.equals(damageTypeId)) {
            return unstableManaExplosion(level, null, null);
        }
        String msgId = damageTypeId.replace(':', '.');
        return new DamageSource(msgId).bypassArmor().setMagic();
    }

    public static DamageSource unstableManaExplosion(
            Level level, @Nullable Entity projectile, @Nullable Entity owner) {
        DamageSource source;
        if (projectile != null) {
            source = new IndirectEntityDamageSource(UNSTABLE_MANA_EXPLOSION_ID, projectile, owner);
        } else if (owner != null) {
            source = new EntityDamageSource(UNSTABLE_MANA_EXPLOSION_ID, owner);
        } else {
            source = new DamageSource(UNSTABLE_MANA_EXPLOSION_ID);
        }
        return source.bypassArmor().setMagic();
    }

    public static DamageSource playerAttack(ServerLevel server, Player fakePlayer) {
        return DamageSource.playerAttack(fakePlayer);
    }

    public static boolean shouldSkipQuenchTrigger(DamageSource source) {
        return ARCANE_STRIKE_ID.equals(source.getMsgId())
                || source.isProjectile()
                || source.isMagic()
                || source.isExplosion()
                || source.isFire();
    }
}

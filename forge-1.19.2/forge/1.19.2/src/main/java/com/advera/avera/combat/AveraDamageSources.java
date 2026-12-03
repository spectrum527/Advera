package com.advera.avera.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Factory for Advera's three armor-bypassing magic {@link DamageSource} instances on Forge 1.19.2.
 */
public final class AveraDamageSources {

    public static final String ARCANE_STRIKE_ID = "avera.arcane_strike";
    public static final String UNSTABLE_MANA_BURN_ID = "avera.unstable_mana_burn";
    public static final String UNSTABLE_MANA_EXPLOSION_ID = "avera.unstable_mana_explosion";

    private AveraDamageSources() {}

    public static DamageSource arcaneStrike(@Nullable LivingEntity attacker) {
        DamageSource source =
                attacker != null
                        ? new EntityDamageSource(ARCANE_STRIKE_ID, attacker)
                        : new DamageSource(ARCANE_STRIKE_ID);
        return source.bypassArmor().setMagic();
    }

    public static DamageSource unstableManaBurn() {
        return new DamageSource(UNSTABLE_MANA_BURN_ID).bypassArmor().setMagic();
    }

    public static DamageSource unstableManaExplosion(
            @Nullable Entity projectile, @Nullable Entity owner) {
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
}

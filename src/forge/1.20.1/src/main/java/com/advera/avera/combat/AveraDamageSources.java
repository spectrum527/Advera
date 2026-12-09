package com.advera.avera.combat;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.AveraConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Factory for Advera's data-driven armor-bypassing magic {@link DamageSource} instances and
 * combat-trigger classification on Forge 1.20.1 (using {@code data/avera/damage_type/*.json} and
 * {@link DamageTypeTags}).
 */
public final class AveraDamageSources {

    public static final ResourceKey<DamageType> ARCANE_STRIKE =
            ResourceKey.create(
                    Registries.DAMAGE_TYPE,
                    AveraBridgePlatform.rl(AveraConstants.DAMAGE_ARCANE_STRIKE_PATH));
    public static final ResourceKey<DamageType> UNSTABLE_MANA_BURN =
            ResourceKey.create(
                    Registries.DAMAGE_TYPE,
                    AveraBridgePlatform.rl(AveraConstants.DAMAGE_UNSTABLE_MANA_BURN_PATH));
    public static final ResourceKey<DamageType> UNSTABLE_MANA_EXPLOSION =
            ResourceKey.create(
                    Registries.DAMAGE_TYPE,
                    AveraBridgePlatform.rl(AveraConstants.DAMAGE_UNSTABLE_MANA_EXPLOSION_PATH));

    private AveraDamageSources() {}

    public static DamageSource arcaneStrike(Level level, @Nullable LivingEntity attacker) {
        return create(level, ARCANE_STRIKE, attacker, attacker);
    }

    public static DamageSource unstableManaBurn(Level level) {
        return create(level, UNSTABLE_MANA_BURN, null, null);
    }

    /** Resolves a data-driven {@link DamageSource} by registry ID (fallback: unstableManaBurn). */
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
        ResourceLocation parsed = ResourceLocation.tryParse(damageTypeId);
        if (parsed != null) {
            return create(level, ResourceKey.create(Registries.DAMAGE_TYPE, parsed), null, null);
        }
        return unstableManaBurn(level);
    }

    public static DamageSource unstableManaExplosion(
            Level level, @Nullable Entity projectile, @Nullable Entity owner) {
        return create(level, UNSTABLE_MANA_EXPLOSION, projectile, owner);
    }

    public static DamageSource playerAttack(ServerLevel server, Player fakePlayer) {
        return server.damageSources().playerAttack(fakePlayer);
    }

    public static boolean shouldSkipQuenchTrigger(DamageSource source) {
        return source.is(ARCANE_STRIKE)
                || source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.WITCH_RESISTANT_TO)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.IS_FIRE);
    }

    private static DamageSource create(
            Level level,
            ResourceKey<DamageType> key,
            @Nullable Entity direct,
            @Nullable Entity causing) {
        var regOpt = level.registryAccess().registry(Registries.DAMAGE_TYPE);
        if (regOpt.isPresent()) {
            var holderOpt = regOpt.get().getHolder(key);
            if (holderOpt.isPresent()) {
                if (direct != null || causing != null) {
                    return new DamageSource(holderOpt.get(), direct, causing);
                }
                return new DamageSource(holderOpt.get());
            }
        }
        return level.damageSources().magic();
    }
}

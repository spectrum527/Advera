package com.advera.avera.fluid;

import com.advera.avera.api.FluidContactEffect;
import com.advera.avera.api.FluidContactEffectRegistry;
import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.combat.AveraCombatEvents;
import com.advera.avera.combat.AveraDamageSources;
import com.advera.avera.common.AveraConstants;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * World fluid block for Advera's four fluids, implementing extensible {@link
 * FluidContactEffectRegistry} hooks, volatile burn on {@code avera:unstable_mana}, and non-hostile
 * regeneration/cleanse/steam on {@code avera:healing_hot_spring} (respecting {@code
 * #avera:healing_spring_blacklist}).
 */
public class AveraFluidBlock extends LiquidBlock {

    public enum ContactKind {
        NONE,
        UNSTABLE_MANA,
        HEALING_HOT_SPRING
    }

    private final ContactKind contactKind;

    public AveraFluidBlock(
            Supplier<? extends FlowingFluid> fluid,
            Properties properties,
            ContactKind contactKind) {
        super(fluid, properties);
        this.contactKind = contactKind;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (level.isClientSide) {
            return;
        }
        if (contactKind == ContactKind.HEALING_HOT_SPRING && entity.isOnFire()) {
            entity.clearFire();
        }
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
            return;
        }
        boolean isEnemy = living instanceof Enemy;
        boolean isHealingBlacklisted =
                living.getType().is(AveraBridgePlatform.HEALING_SPRING_BLACKLIST_TAG);
        String fluidId = AveraBridgePlatform.fluidId(getFluid());

        var outcomes =
                FluidContactEffectRegistry.evaluate(
                        new FluidContactEffect.FluidContactContext(
                                fluidId,
                                AveraBridgePlatform.entityId(living.getType()),
                                living instanceof Player,
                                isEnemy,
                                AveraBridgePlatform.isTamedOrOwned(living),
                                isHealingBlacklisted,
                                living.tickCount,
                                living,
                                level));
        boolean cancelDefault = false;
        for (var outcome : outcomes) {
            if (outcome.cancelDefault()) {
                cancelDefault = true;
            }
            if (outcome.damageAmount() > 0.0f) {
                var src = AveraDamageSources.byId(level, outcome.damageTypeId());
                AveraCombatEvents.runWithoutKnockback(
                        living, () -> living.hurt(src, outcome.damageAmount()));
            }
            if (outcome.healAmount() > 0.0f) {
                living.heal(outcome.healAmount());
            }
            for (var eff : outcome.statusEffects()) {
                AveraBridgePlatform.applyStatusEffect(
                        living,
                        eff.effectId(),
                        eff.durationTicks(),
                        eff.amplifier(),
                        eff.ambient(),
                        eff.visible());
            }
        }
        if (cancelDefault || contactKind == ContactKind.NONE) {
            return;
        }

        if (contactKind == ContactKind.UNSTABLE_MANA) {
            if (living.tickCount % AveraConstants.UNSTABLE_MANA_BURN_INTERVAL_TICKS == 0) {
                AveraCombatEvents.runWithoutKnockback(
                        living,
                        () ->
                                living.hurt(
                                        AveraDamageSources.unstableManaBurn(level),
                                        AveraConstants.UNSTABLE_MANA_BURN_DAMAGE));
            }
        } else if (contactKind == ContactKind.HEALING_HOT_SPRING) {
            // NEVER heal hostile mobs or entities in #avera:healing_spring_blacklist.
            if (isEnemy || isHealingBlacklisted) {
                return;
            }
            if (living.tickCount % AveraConstants.HEALING_SPRING_INTERVAL_TICKS == 0) {
                living.heal(AveraConstants.HEALING_SPRING_HEAL_AMOUNT);
                living.addEffect(
                        new MobEffectInstance(
                                MobEffects.REGENERATION,
                                AveraConstants.HEALING_SPRING_REGEN_DURATION_TICKS,
                                AveraConstants.HEALING_SPRING_REGEN_AMPLIFIER,
                                true,
                                true));
                living.removeEffect(MobEffects.POISON);
                living.removeEffect(MobEffects.WITHER);
                if (level instanceof ServerLevel server) {
                    server.sendParticles(
                            ParticleTypes.CLOUD,
                            living.getX(),
                            living.getY() + 0.8,
                            living.getZ(),
                            3,
                            0.3,
                            0.2,
                            0.3,
                            0.02);
                }
            }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (contactKind == ContactKind.HEALING_HOT_SPRING && random.nextInt(3) == 0) {
            double x = pos.getX() + random.nextDouble();
            double y = pos.getY() + 0.9;
            double z = pos.getZ() + random.nextDouble();
            level.addParticle(ParticleTypes.CLOUD, x, y, z, 0.0, 0.04, 0.0);
        } else if (contactKind == ContactKind.UNSTABLE_MANA && random.nextInt(5) == 0) {
            double x = pos.getX() + random.nextDouble();
            double y = pos.getY() + 0.9;
            double z = pos.getZ() + random.nextDouble();
            level.addParticle(ParticleTypes.WITCH, x, y, z, 0.0, 0.03, 0.0);
        }
    }
}

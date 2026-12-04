package com.advera.avera.combat;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.quench.QuencherEngine;
import com.advera.avera.common.quench.RecursionGuard;
import com.advera.avera.item.MoldItem;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

/**
 * Combat and anvil event hooks for Advera:
 *
 * <ul>
 *   <li>{@code avera:arcane_strike}: re-entrancy-guarded armor-bypassing magic bonus damage (20% /
 *       50% / 100%) preserving and zeroing {@code invulnerableTime} across main and sweep hits.
 *   <li>{@code avera:decay}: 80-tick Wither I / II / IV (amplifier 0 / 1 / 3) on main and sweep
 *       hits.
 *   <li>High-Voltage Executioner loot collection ({@link ExecutionMode#LOOT_DROP}) and drop/XP
 *       suppression ({@link ExecutionMode#FLUID_HARVEST}).
 *   <li>Anvil lock preventing fragile/infinite molds from being repaired or enchanted.
 * </ul>
 */
public final class AveraCombatEvents {

    public record ActiveExecution(HighVoltageExecutionerBlockEntity machine, ExecutionMode mode) {}

    private static final Map<UUID, ActiveExecution> ACTIVE_EXECUTIONS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> SUPPRESS_KNOCKBACK =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    private AveraCombatEvents() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(AveraCombatEvents::onLivingDamagePost);
        gameBus.addListener(AveraCombatEvents::onLivingKnockBack);
        gameBus.addListener(AveraCombatEvents::onLivingDrops);
        gameBus.addListener(AveraCombatEvents::onLivingXpDrop);
        gameBus.addListener(AveraCombatEvents::onAnvilUpdate);
    }

    /**
     * Executes a damage call with knockback completely suppressed and the target's velocity vector
     * preserved unchanged (used by High-Voltage Executioner strikes and Unstable Mana burns).
     */
    public static void runWithoutKnockback(LivingEntity target, Runnable damageAction) {
        Vec3 savedMotion = target.getDeltaMovement();
        boolean savedHurtMarked = target.hurtMarked;
        boolean prev = SUPPRESS_KNOCKBACK.get();
        SUPPRESS_KNOCKBACK.set(Boolean.TRUE);
        try {
            damageAction.run();
        } finally {
            SUPPRESS_KNOCKBACK.set(prev);
            target.setDeltaMovement(savedMotion);
            target.hurtMarked = savedHurtMarked;
        }
    }

    private static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (SUPPRESS_KNOCKBACK.get()) {
            event.setStrength(0.0F);
            event.setCanceled(true);
        }
    }

    public static void beginExecutionStrike(
            UUID entityUuid, HighVoltageExecutionerBlockEntity machine, ExecutionMode mode) {
        if (entityUuid != null && machine != null) {
            ACTIVE_EXECUTIONS.put(entityUuid, new ActiveExecution(machine, mode));
        }
    }

    public static void endExecutionStrike(UUID entityUuid) {
        if (entityUuid != null) {
            ACTIVE_EXECUTIONS.remove(entityUuid);
        }
    }

    private static void onLivingDamagePost(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel server)) {
            return;
        }
        var source = event.getSource();
        if (!(source.getEntity() instanceof LivingEntity attacker)) {
            return;
        }
        // Only trigger on melee & sweep attacks (direct entity is attacker), never on arcane_strike
        // itself
        if (source.getDirectEntity() != attacker) {
            return;
        }
        if (source.typeHolder()
                .unwrapKey()
                .map(k -> k.toString().contains(AveraConstants.DAMAGE_ARCANE_STRIKE_PATH))
                .orElse(false)) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty()) {
            return;
        }

        // 1. Decay (Wither I / II / IV -> amplifier 0 / 1 / 3 for 80 ticks)
        int decayLevel = AveraPlatform.enchantmentLevel(server, weapon, AveraConstants.DECAY_ID);
        if (decayLevel > 0) {
            int amp = QuencherEngine.decayAmplifier(decayLevel);
            if (amp >= 0) {
                target.addEffect(
                        new MobEffectInstance(
                                MobEffects.WITHER, QuencherEngine.decayDurationTicks(), amp));
            }
        }

        // 2. Arcane Strike (re-entrancy guarded, saves & zeroes invulnerableTime)
        int arcaneLevel =
                AveraPlatform.enchantmentLevel(server, weapon, AveraConstants.ARCANE_STRIKE_ID);
        if (arcaneLevel > 0 && target.isAlive()) {
            double bonus =
                    QuencherEngine.arcaneStrikeBonusDamage(event.getOriginalDamage(), arcaneLevel);
            if (bonus > 0.0) {
                RecursionGuard.ARCANE_STRIKE.runGuarded(
                        () -> {
                            int savedInvuln = target.invulnerableTime;
                            target.invulnerableTime = 0;
                            try {
                                var arcaneSource =
                                        AveraPlatform.damageSource(
                                                server,
                                                AveraConstants.DAMAGE_ARCANE_STRIKE_ID,
                                                attacker,
                                                attacker);
                                AveraPlatform.hurtEntity(
                                        target, server, arcaneSource, (float) bonus);
                            } finally {
                                target.invulnerableTime = savedInvuln;
                            }
                        });
            }
        }
    }

    private static void onLivingDrops(LivingDropsEvent event) {
        ActiveExecution ctx = ACTIVE_EXECUTIONS.get(event.getEntity().getUUID());
        if (ctx == null) {
            return;
        }
        if (ctx.mode() == ExecutionMode.FLUID_HARVEST) {
            event.getDrops().clear();
            event.setCanceled(true);
            return;
        }
        if (ctx.mode() == ExecutionMode.LOOT_DROP) {
            var iter = event.getDrops().iterator();
            while (iter.hasNext()) {
                var dropEntity = iter.next();
                ItemStack remainder = ctx.machine().insertLoot(dropEntity.getItem());
                if (remainder.isEmpty()) {
                    iter.remove();
                } else {
                    dropEntity.setItem(remainder);
                }
            }
        }
    }

    private static void onLivingXpDrop(LivingExperienceDropEvent event) {
        ActiveExecution ctx = ACTIVE_EXECUTIONS.get(event.getEntity().getUUID());
        if (ctx != null && ctx.mode() == ExecutionMode.FLUID_HARVEST) {
            event.setDroppedExperience(0);
            event.setCanceled(true);
        }
    }

    private static void onAnvilUpdate(AnvilUpdateEvent event) {
        if (event.getLeft().getItem() instanceof MoldItem
                || event.getRight().getItem() instanceof MoldItem) {
            event.setOutput(ItemStack.EMPTY);
            event.setCanceled(true);
        }
    }
}

package com.advera.avera.combat;

import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.bridge.AveraWrenchHelper;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.quench.QuencherEngine;
import com.advera.avera.common.quench.RecursionGuard;
import com.advera.avera.item.MoldItem;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.registry.AveraRegistries;
import java.util.Iterator;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Forge event handlers for:
 *
 * <ul>
 *   <li>Arcane Strike & Decay exclusive weapon enchantments (main + sweep attacks)
 *   <li>Mold anvil repair/enchant denial
 *   <li>High-Voltage Executioner fluid-harvest drop/XP suppression & loot-drop capture
 *   <li>Third-party wrench compatibility on Advera machines
 * </ul>
 */
public final class AveraCombatEvents {

    private static final ThreadLocal<Boolean> SUPPRESS_KNOCKBACK =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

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

    @SubscribeEvent
    public void onLivingKnockBack(LivingKnockBackEvent event) {
        if (SUPPRESS_KNOCKBACK.get()) {
            event.setStrength(0.0F);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        LivingEntity target = event.getEntity();
        Level targetLevel = AveraForgeCompat.level(target);
        if (targetLevel.isClientSide) {
            return;
        }
        DamageSource source = event.getSource();
        if (AveraDamageSources.shouldSkipQuenchTrigger(source)) {
            return;
        }
        if (!(source.getDirectEntity() instanceof LivingEntity attacker)) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty()) {
            return;
        }

        int decayLevel =
                EnchantmentHelper.getItemEnchantmentLevel(AveraRegistries.DECAY.get(), weapon);
        if (decayLevel > 0) {
            int amp = QuencherEngine.decayAmplifier(decayLevel);
            if (amp >= 0) {
                target.addEffect(
                        new MobEffectInstance(
                                MobEffects.WITHER, QuencherEngine.decayDurationTicks(), amp));
            }
        }

        int arcaneLevel =
                EnchantmentHelper.getItemEnchantmentLevel(
                        AveraRegistries.ARCANE_STRIKE.get(), weapon);
        if (arcaneLevel > 0 && !RecursionGuard.ARCANE_STRIKE.isActive()) {
            float bonus =
                    (float) QuencherEngine.arcaneStrikeBonusDamage(event.getAmount(), arcaneLevel);
            if (bonus > 0.0F) {
                RecursionGuard.ARCANE_STRIKE.runGuarded(
                        () -> {
                            int savedInvuln = target.invulnerableTime;
                            target.invulnerableTime = 0;
                            try {
                                target.hurt(
                                        AveraDamageSources.arcaneStrike(targetLevel, attacker),
                                        bonus);
                            } finally {
                                target.invulnerableTime = savedInvuln;
                            }
                        });
            }
        }
    }

    @SubscribeEvent
    public void onAnvilUpdate(AnvilUpdateEvent event) {
        if (event.getLeft().getItem() instanceof MoldItem
                || event.getRight().getItem() instanceof MoldItem) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        Level level = AveraForgeCompat.level(entity);
        if (level.isClientSide) {
            return;
        }
        ExecutionerKillTracker.KillRecord rec =
                ExecutionerKillTracker.lookup(entity.getUUID(), level.getGameTime());
        if (rec == null) {
            return;
        }
        if (rec.mode() == ExecutionMode.FLUID_HARVEST) {
            event.getDrops().clear();
            event.setCanceled(true);
            return;
        }
        HighVoltageExecutionerBlockEntity exec =
                ExecutionerKillTracker.resolveExecutioner(level, rec);
        if (exec != null) {
            Iterator<ItemEntity> it = event.getDrops().iterator();
            while (it.hasNext()) {
                ItemEntity drop = it.next();
                ItemStack remainder = exec.insertLootDrop(drop.getItem());
                if (remainder.isEmpty()) {
                    it.remove();
                } else {
                    drop.setItem(remainder);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingExperienceDrop(LivingExperienceDropEvent event) {
        LivingEntity entity = event.getEntity();
        Level level = AveraForgeCompat.level(entity);
        if (level.isClientSide) {
            return;
        }
        ExecutionerKillTracker.KillRecord rec =
                ExecutionerKillTracker.lookup(entity.getUUID(), level.getGameTime());
        if (rec != null && rec.mode() == ExecutionMode.FLUID_HARVEST) {
            event.setDroppedExperience(0);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        var pos = event.getPos();
        var state = level.getBlockState(pos);
        if (AveraWrenchHelper.tryHandleThirdPartyWrench(
                state.getBlock(),
                state,
                level,
                pos,
                event.getEntity(),
                event.getHand(),
                event.getFace())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        }
    }
}

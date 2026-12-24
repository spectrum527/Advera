package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.combat.AveraDamageSources;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Forge arrows lack a weapon stack. Record the launcher during the actual vanilla firing call. */
public final class GearEvents {
    static final String ARCANE = "avera_arcane_arrow";
    private static final String CHANNEL = "avera_channeling";

    record Shot(LivingEntity shooter, ItemStack weapon) {}

    static final ThreadLocal<Shot> FIRING = new ThreadLocal<>();

    @SubscribeEvent
    public void onTooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        QuantumSaber.tooltip(event.getItemStack(), event.getToolTip());
    }

    @SubscribeEvent
    public void onSaberHit(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        var source = event.getSource();
        if (event.getAmount() > 0
                && source.getMsgId().equals("player")
                && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && source.getDirectEntity() == player) QuantumSaber.hit(player);
    }

    @SubscribeEvent
    public void onSpawn(EntityJoinLevelEvent event) {
        var shot = FIRING.get();
        if (shot == null
                || !(event.getEntity() instanceof AbstractArrow arrow)
                || arrow.getOwner() != shot.shooter()) return;
        var weapon = shot.weapon();
        if (arrow instanceof ThrownTrident trident) {
            if (weapon.is(Gear.get(PREFIX + "trident")) && trident.isChanneling())
                arrow.getPersistentData().putBoolean(CHANNEL, true);
        } else if (weapon.is(Gear.get(PREFIX + "crossbow"))) {
            arrow.getPersistentData().putBoolean(ARCANE, true);
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.INFINITY_ARROWS, weapon) > 0
                    && arrow instanceof Arrow
                    && normalAmmo(weapon)) {
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
        }
    }

    private static boolean normalAmmo(ItemStack crossbow) {
        if (!crossbow.hasTag()) return false;
        var projectiles =
                crossbow.getTag().getList("ChargedProjectiles", net.minecraft.nbt.Tag.TAG_COMPOUND);
        return !projectiles.isEmpty()
                && "minecraft:arrow".equals(projectiles.getCompound(0).getString("id"));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onImpact(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof ThrownTrident spear
                && spear.getPersistentData().getBoolean(CHANNEL)
                && AveraForgeCompat.level(spear) instanceof ServerLevel level) {
            GearEffects.lightning(level, spear.getOwner(), event.getRayTraceResult());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDamage(LivingDamageEvent event) {
        var target = event.getEntity();
        if (!(AveraForgeCompat.level(target) instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        boolean arrow =
                event.getSource().getDirectEntity() instanceof AbstractArrow a
                        && a.getPersistentData().getBoolean(ARCANE);
        GearEffects.damage(
                target,
                attacker,
                event.getAmount(),
                arrow,
                amount -> target.hurt(AveraDamageSources.arcaneStrike(level, attacker), amount));
    }

    @SubscribeEvent
    public void onAnvil(AnvilUpdateEvent event) {
        var left = event.getLeft();
        var right = event.getRight();
        if (!Gear.ranged(left) || !(right.is(Items.ENCHANTED_BOOK) || right.is(left.getItem())))
            return;
        var current = EnchantmentHelper.getEnchantments(left);
        var extra = EnchantmentHelper.getEnchantments(right);
        boolean infinity = extra.containsKey(Enchantments.INFINITY_ARROWS);
        boolean mending = extra.containsKey(Enchantments.MENDING);
        if (!(infinity
                        && (left.is(Gear.get(PREFIX + "crossbow"))
                                || mending
                                || current.containsKey(Enchantments.MENDING))
                || mending && current.containsKey(Enchantments.INFINITY_ARROWS))) return;
        var result = left.copy();
        int cost = 0;
        for (var entry : extra.entrySet()) {
            var enchant = entry.getKey();
            if (enchant != Enchantments.INFINITY_ARROWS && !enchant.canEnchant(left)) continue;
            if (current.keySet().stream()
                    .anyMatch(
                            other ->
                                    other != enchant
                                            && !enchant.isCompatibleWith(other)
                                            && !(enchant == Enchantments.MENDING
                                                            && other == Enchantments.INFINITY_ARROWS
                                                    || enchant == Enchantments.INFINITY_ARROWS
                                                            && other == Enchantments.MENDING)))
                continue;
            int old = current.getOrDefault(enchant, 0);
            int value =
                    Math.min(
                            enchant.getMaxLevel(),
                            old == entry.getValue() ? old + 1 : entry.getValue());
            if (value <= old) continue;
            current.put(enchant, value);
            cost +=
                    value
                            * switch (enchant.getRarity()) {
                                case COMMON, UNCOMMON -> 1;
                                case RARE -> 2;
                                case VERY_RARE -> 4;
                            };
        }
        if (cost == 0) return;
        EnchantmentHelper.setEnchantments(current, result);
        if (right.is(left.getItem()))
            result.setDamageValue(
                    Math.max(
                            0,
                            left.getDamageValue()
                                    + right.getDamageValue()
                                    - left.getMaxDamage() * 112 / 100));
        var name = event.getName();
        if (name != null && !name.isBlank() && !name.equals(left.getHoverName().getString())) {
            result.setHoverName(Component.literal(name));
            cost++;
        }
        result.setRepairCost(2 * Math.max(left.getBaseRepairCost(), right.getBaseRepairCost()) + 1);
        event.setOutput(result);
        event.setCost(cost + left.getBaseRepairCost() + right.getBaseRepairCost());
        event.setMaterialCost(1);
    }
}

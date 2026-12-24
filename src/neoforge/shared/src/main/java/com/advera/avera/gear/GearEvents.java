package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

final class GearEvents {
    static void install(IEventBus bus) {
        bus.addListener(GearEvents::onDamage);
        bus.addListener(
                (net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) ->
                        QuantumSaber.tooltip(event.getItemStack(), event.getToolTip()));
        bus.addListener(
                (net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) -> {
                    var source = event.getSource();
                    if (event.getAmount() > 0
                            && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                            && source.getEntity()
                                    instanceof net.minecraft.server.level.ServerPlayer player
                            && source.getDirectEntity() == player) QuantumSaber.hit(player);
                });
        bus.addListener(EventPriority.LOWEST, GearProjectiles::onImpact);
        bus.addListener(GearProjectiles::onSpawn);
        bus.addListener(GearEvents::onAnvil);
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        var target = event.getEntity();
        var source = event.getSource();
        if (!(target.level() instanceof ServerLevel level)
                || !(source.getEntity() instanceof LivingEntity attacker)) return;
        GearEffects.damage(
                target,
                attacker,
                GearProjectiles.finalDamage(event),
                GearProjectiles.arcane(source.getDirectEntity()),
                amount ->
                        AveraPlatform.hurtEntity(
                                target,
                                level,
                                AveraPlatform.damageSource(
                                        level,
                                        AveraConstants.DAMAGE_ARCANE_STRIKE_ID,
                                        attacker,
                                        attacker),
                                amount));
    }

    private static void onAnvil(AnvilUpdateEvent event) {
        var left = event.getLeft();
        var right = event.getRight();
        if (!Gear.ranged(left) || !(right.is(Items.ENCHANTED_BOOK) || right.is(left.getItem())))
            return;
        var current = EnchantmentHelper.getEnchantmentsForCrafting(left);
        var extra = EnchantmentHelper.getEnchantmentsForCrafting(right);
        boolean infinity = extra.keySet().stream().anyMatch(e -> e.is(Enchantments.INFINITY));
        boolean mending = extra.keySet().stream().anyMatch(e -> e.is(Enchantments.MENDING));
        if (!(infinity
                        && (left.is(Gear.get(PREFIX + "crossbow"))
                                || mending
                                || current.keySet().stream()
                                        .anyMatch(e -> e.is(Enchantments.MENDING)))
                || mending && current.keySet().stream().anyMatch(e -> e.is(Enchantments.INFINITY))))
            return;
        var result = left.copy();
        var merged = new ItemEnchantments.Mutable(current);
        int cost = 0;
        for (var enchant : extra.keySet()) {
            if (!enchant.is(Enchantments.INFINITY) && !enchant.value().canEnchant(left)) continue;
            if (merged.keySet().stream()
                    .anyMatch(
                            other ->
                                    !other.equals(enchant)
                                            && !Enchantment.areCompatible(other, enchant)
                                            && !(enchant.is(Enchantments.MENDING)
                                                            && other.is(Enchantments.INFINITY)
                                                    || enchant.is(Enchantments.INFINITY)
                                                            && other.is(Enchantments.MENDING))))
                continue;
            int old = current.getLevel(enchant);
            int level = extra.getLevel(enchant);
            int value = Math.min(enchant.value().getMaxLevel(), old == level ? old + 1 : level);
            if (value <= old) continue;
            merged.set(enchant, value);
            cost +=
                    value
                            * Math.max(
                                    1,
                                    enchant.value().getAnvilCost()
                                            / (right.is(Items.ENCHANTED_BOOK) ? 2 : 1));
        }
        if (cost == 0) return;
        EnchantmentHelper.setEnchantments(result, merged.toImmutable());
        if (right.is(left.getItem()))
            result.setDamageValue(
                    Math.max(
                            0,
                            left.getDamageValue()
                                    + right.getDamageValue()
                                    - left.getMaxDamage() * 112 / 100));
        var name = event.getName();
        if (name != null && !name.isBlank() && !name.equals(left.getHoverName().getString())) {
            result.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            cost++;
        }
        int prior = left.getOrDefault(DataComponents.REPAIR_COST, 0);
        int second = right.getOrDefault(DataComponents.REPAIR_COST, 0);
        result.set(DataComponents.REPAIR_COST, 2 * Math.max(prior, second) + 1);
        event.setOutput(result);
        GearProjectiles.anvilCost(event, cost + prior + second);
        event.setMaterialCost(1);
    }
}

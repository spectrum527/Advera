package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.PREFIX;

import com.advera.avera.platform.AveraPlatform;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.*;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

final class GearProjectiles {
    static float finalDamage(LivingDamageEvent.Post event) {
        return event.getHealthDamage();
    }

    static void anvilCost(AnvilUpdateEvent event, int cost) {
        event.setXpCost(cost);
    }

    static boolean arcane(Entity direct) {
        return direct instanceof AbstractArrow arrow
                && !(arrow instanceof ThrownTrident)
                && Gear.ranged(arrow.getWeaponItem());
    }

    static void onSpawn(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Arrow arrow
                && arrow.getPickupItemStackOrigin().is(net.minecraft.world.item.Items.ARROW)
                && arrow.getWeaponItem() != null
                && arrow.getWeaponItem().is(Gear.get(PREFIX + "crossbow"))
                && AveraPlatform.enchantmentLevel(
                                event.getLevel(), arrow.getWeaponItem(), "minecraft:infinity")
                        > 0) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
    }

    static void onImpact(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof ThrownTrident spear
                && spear.level() instanceof ServerLevel level) {
            var item = spear.getPickupItemStackOrigin();
            if (item.is(Gear.get(PREFIX + "trident"))
                    && AveraPlatform.enchantmentLevel(level, item, "minecraft:channeling") > 0)
                GearEffects.lightning(level, spear.getOwner(), event.getRayTraceResult());
        }
    }
}

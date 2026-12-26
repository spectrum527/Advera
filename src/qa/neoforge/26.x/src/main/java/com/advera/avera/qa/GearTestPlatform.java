package com.advera.avera.qa;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.*;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

final class GearTestPlatform {
    static ItemStack take(SmithingMenu menu, Player player, boolean shift) {
        if (shift) return menu.quickMoveStack(player, SmithingMenu.RESULT_SLOT);
        menu.clicked(SmithingMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
        return menu.getCarried();
    }

    static ItemStack assemble(ServerLevel level, CraftingRecipe recipe, CraftingInput grid) {
        return recipe.assemble(grid);
    }

    static Holder<MobEffect> resistance() {
        return MobEffects.RESISTANCE;
    }

    static AnvilUpdateEvent anvil(ItemStack weapon, ItemStack book, Player player) {
        return new AnvilUpdateEvent(weapon, book, null, ItemStack.EMPTY, 0, 0, player);
    }

    static Arrow arrow(ServerLevel level, Player player, ItemStack weapon) {
        return new Arrow(level, player, new ItemStack(Items.ARROW), weapon);
    }

    static void checkChanneling(
            ServerLevel level, Player player, ItemStack stack, QaChecks checks) {
        var target = QaPlatform.spawnCow(level, 20, 65, 50);
        var trident = new ThrownTrident(level, player, stack);
        NeoForge.EVENT_BUS.post(
                new ProjectileImpactEvent(
                        trident, new net.minecraft.world.phys.EntityHitResult(target)));
        var bolts =
                level.getEntitiesOfClass(LightningBolt.class, target.getBoundingBox().inflate(3));
        checks.check(
                "gear.trident.channeling",
                bolts.size() == 1 && !level.isThundering(),
                "bolts=" + bolts.size());
        bolts.forEach(LightningBolt::discard);
        target.discard();
    }

    static void checkProperties(QaChecks checks, String kind, ItemStack gear) {
        if (kind.equals("spear"))
            checks.check(
                    "gear.spear.kinetic",
                    java.util.Objects.equals(
                            gear.get(DataComponents.KINETIC_WEAPON),
                            Items.NETHERITE_SPEAR.components().get(DataComponents.KINETIC_WEAPON)),
                    String.valueOf(gear.get(DataComponents.KINETIC_WEAPON)));
        if (kind.equals("shield"))
            checks.check("gear.shield.block", gear.has(DataComponents.BLOCKS_ATTACKS));
        if (kind.equals("spear"))
            checks.check(
                    "gear.spear.attack",
                    gear.has(DataComponents.KINETIC_WEAPON)
                            && gear.has(DataComponents.PIERCING_WEAPON));
        if (kind.equals("trident"))
            checks.check(
                    "gear.trident.enchantability",
                    gear.get(DataComponents.ENCHANTABLE).value() == 24);
    }
}

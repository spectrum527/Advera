package com.advera.avera.qa;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

final class GearTestPlatform {
    static ItemStack take(SmithingMenu menu, Player player, boolean shift) {
        if (shift) return menu.quickMoveStack(player, SmithingMenu.RESULT_SLOT);
        menu.clicked(SmithingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
        return menu.getCarried();
    }

    static ItemStack assemble(ServerLevel level, CraftingRecipe recipe, CraftingInput grid) {
        return recipe.assemble(grid, level.registryAccess());
    }

    static Holder<MobEffect> resistance() {
        return MobEffects.DAMAGE_RESISTANCE;
    }

    static AnvilUpdateEvent anvil(ItemStack weapon, ItemStack book, Player player) {
        return new AnvilUpdateEvent(weapon, book, null, 0L, player);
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
        checks.check("gear.enchantability." + kind, gear.getItem().getEnchantmentValue() == 24);
    }
}

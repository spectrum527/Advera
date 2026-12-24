package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

final class CopperTrident extends TridentItem {
    CopperTrident(Item.Properties p) {
        super(p);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (EnchantmentHelper.getTridentSpinAttackStrength(stack, player) <= 0
                || player.isInWaterOrRain()
                || stack.getDamageValue() >= stack.getMaxDamage() - 1)
            return super.use(level, player, hand);
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        float strength = EnchantmentHelper.getTridentSpinAttackStrength(stack, user);
        if (strength > 0 && !user.isInWaterOrRain() && user instanceof Player player) {
            if (getUseDuration(stack, user) - remaining < 10) return false;
            if (!level.isClientSide()) stack.hurtAndBreak(1, player, player.getUsedItemHand());
            Gear.launch(player, strength, player.onGround());
            player.startAutoSpinAttack(20, 8f, stack);
            return true;
        }
        return super.releaseUsing(stack, level, user, remaining);
    }
}

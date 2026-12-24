package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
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
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    @Override
    public boolean isValidRepairItem(ItemStack a, ItemStack b) {
        return b.is(Gear.get(INGOT));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (EnchantmentHelper.getTridentSpinAttackStrength(stack, player) <= 0
                || player.isInWaterOrRain()
                || stack.getDamageValue() >= stack.getMaxDamage() - 1)
            return super.use(level, player, hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        float strength = EnchantmentHelper.getTridentSpinAttackStrength(stack, user);
        if (strength > 0 && !user.isInWaterOrRain() && user instanceof Player player) {
            if (getUseDuration(stack, user) - remaining < 10) return;
            if (!level.isClientSide())
                stack.hurtAndBreak(
                        1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
            Gear.launch(player, strength, player.onGround());
            player.startAutoSpinAttack(20, 8f, stack);
            return;
        }
        super.releaseUsing(stack, level, user, remaining);
    }
}

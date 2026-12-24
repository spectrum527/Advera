package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.platform.AveraPlatform;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class CopperCrossbow extends CrossbowItem {
    CopperCrossbow(Item.Properties p) {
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
    public void releaseUsing(ItemStack stack, Level level, LivingEntity shooter, int remaining) {
        int before =
                Gear.arrows(
                        shooter,
                        stack,
                        AveraPlatform.enchantmentLevel(level, stack, "minecraft:infinity"));
        super.releaseUsing(stack, level, shooter, remaining);
        if (!level.isClientSide() && isCharged(stack)) Gear.refund(shooter, before);
    }
}

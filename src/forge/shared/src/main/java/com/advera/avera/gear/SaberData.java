package com.advera.avera.gear;

import net.minecraft.world.item.ItemStack;

/** Keep the charge and switch in the stack's synchronized tag. */
final class SaberData {
    private static final String FE = "avera_saber_fe";
    private static final String ACTIVE = "avera_saber_active";

    static int charge(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(FE) : 0;
    }

    static void charge(ItemStack stack, int value) {
        if (value > 0) stack.getOrCreateTag().putInt(FE, value);
        else stack.removeTagKey(FE);
    }

    static boolean active(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(ACTIVE);
    }

    static void active(ItemStack stack, boolean enabled) {
        if (enabled) stack.getOrCreateTag().putBoolean(ACTIVE, true);
        else stack.removeTagKey(ACTIVE);
    }
}

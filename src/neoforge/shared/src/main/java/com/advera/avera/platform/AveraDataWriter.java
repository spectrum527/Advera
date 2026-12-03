package com.advera.avera.platform;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

/**
 * Version-independent serialization writer bridging MC 1.21.1 CompoundTag and MC 26.x ValueOutput.
 */
public interface AveraDataWriter {
    void putInt(String key, int value);

    void putDouble(String key, double value);

    void putBoolean(String key, boolean value);

    void putString(String key, String value);

    void putIntArray(String key, int[] values);

    void putItems(String key, NonNullList<ItemStack> items);
}

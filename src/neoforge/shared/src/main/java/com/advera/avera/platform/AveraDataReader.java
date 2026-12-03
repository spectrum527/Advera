package com.advera.avera.platform;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

/**
 * Version-independent deserialization reader bridging MC 1.21.1 CompoundTag and MC 26.x ValueInput.
 */
public interface AveraDataReader {
    int getInt(String key, int defaultValue);

    double getDouble(String key, double defaultValue);

    boolean getBoolean(String key, boolean defaultValue);

    String getString(String key, String defaultValue);

    int[] getIntArray(String key, int expectedLength);

    void loadItems(String key, NonNullList<ItemStack> target);
}

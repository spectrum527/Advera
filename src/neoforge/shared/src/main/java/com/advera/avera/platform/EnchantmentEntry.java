package com.advera.avera.platform;

import net.minecraft.network.chat.Component;

/** Snapshot of a single enchantment currently present on an item or enchanted book. */
public record EnchantmentEntry(
        String id, Component displayName, int level, int vanillaMaxLevel, boolean forbiddenByTag) {}

package com.advera.avera.platform;

import net.minecraft.world.item.ItemStack;

/** Result of draining or filling a fluid container item or neighbor tank. */
public record AveraFluidContainerResult(ItemStack resultingItem, String fluidId, int amountMb) {}

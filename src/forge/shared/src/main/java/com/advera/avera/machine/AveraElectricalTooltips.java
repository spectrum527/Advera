package com.advera.avera.machine;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

/** Appends standardized electrical parameter tooltips to all Advera FE-powered machine blocks. */
public final class AveraElectricalTooltips {
    private AveraElectricalTooltips() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }
        Block block = blockItem.getBlock();
        int capacity;
        int baseRate;
        if (block == AveraRegistries.MANA_FLUID_GENERATOR_BLOCK.get()) {
            capacity = AveraConstants.GENERATOR_FE_BUFFER;
            baseRate = AveraConstants.GENERATOR_FE_RATE;
        } else if (block == AveraRegistries.MOLD_PRESS_BLOCK.get()) {
            capacity = AveraConstants.MOLD_PRESS_FE_BUFFER;
            baseRate = AveraConstants.MOLD_PRESS_FE_RATE;
        } else if (block == AveraRegistries.MANA_CASTER_BLOCK.get()
                || block == AveraRegistries.MANA_ASSEMBLER_BLOCK.get()) {
            capacity = AveraConstants.FABRICATOR_FE_BUFFER;
            baseRate = AveraConstants.FABRICATOR_FE_RATE;
        } else if (block == AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BLOCK.get()) {
            capacity = AveraConstants.EXECUTIONER_FE_BUFFER;
            baseRate = AveraConstants.EXECUTIONER_FE_RATE;
        } else if (block == AveraRegistries.MANA_QUENCHER_BLOCK.get()) {
            capacity = AveraConstants.QUENCHER_FE_BUFFER;
            baseRate = AveraConstants.QUENCHER_FE_RATE;
        } else if (block == AveraRegistries.MANA_BOMB_MAKER_BLOCK.get()) {
            capacity = AveraConstants.BOMB_MAKER_FE_BUFFER;
            baseRate = AveraConstants.BOMB_MAKER_FE_RATE;
        } else if (block == AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BLOCK.get()) {
            capacity = AveraConstants.UPGRADER_FE_BUFFER;
            baseRate = AveraConstants.UPGRADER_FE_RATE;
        } else {
            return;
        }
        event.getToolTip()
                .add(
                        Component.translatable(
                                        "tooltip.avera.electrical.machine",
                                        Integer.toString(capacity),
                                        Integer.toString(baseRate))
                                .withStyle(ChatFormatting.GRAY));
    }
}

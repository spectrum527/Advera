package com.advera.avera.machine;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

/** Appends standardized electrical parameter tooltips to all Advera EU-powered machine blocks. */
public final class AveraElectricalTooltips {
    private AveraElectricalTooltips() {}

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }
        Block block = blockItem.getBlock();
        int tier;
        int maxVoltage;
        if (block == AveraRegistries.MANA_FLUID_GENERATOR_BLOCK.get()) {
            tier = AveraConstants.GENERATOR_TIER;
            maxVoltage = AveraConstants.GENERATOR_VOLTAGE;
        } else if (block == AveraRegistries.MOLD_PRESS_BLOCK.get()) {
            tier = AveraConstants.MOLD_PRESS_TIER;
            maxVoltage = AveraConstants.MOLD_PRESS_VOLTAGE;
        } else if (block == AveraRegistries.MANA_CASTER_BLOCK.get()
                || block == AveraRegistries.MANA_ASSEMBLER_BLOCK.get()) {
            tier = AveraConstants.FABRICATOR_TIER;
            maxVoltage = AveraConstants.FABRICATOR_VOLTAGE;
        } else if (block == AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BLOCK.get()) {
            tier = AveraConstants.EXECUTIONER_TIER;
            maxVoltage = AveraConstants.EXECUTIONER_VOLTAGE;
        } else if (block == AveraRegistries.MANA_QUENCHER_BLOCK.get()) {
            tier = AveraConstants.QUENCHER_TIER;
            maxVoltage = AveraConstants.QUENCHER_VOLTAGE;
        } else if (block == AveraRegistries.MANA_BOMB_MAKER_BLOCK.get()) {
            tier = AveraConstants.BOMB_MAKER_TIER;
            maxVoltage = AveraConstants.BOMB_MAKER_VOLTAGE;
        } else if (block == AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BLOCK.get()) {
            tier = AveraConstants.UPGRADER_TIER;
            maxVoltage = AveraConstants.UPGRADER_VOLTAGE;
        } else {
            return;
        }
        event.getToolTip()
                .add(
                        Component.translatable(
                                        "tooltip.avera.electrical.machine",
                                        Integer.toString(tier),
                                        Integer.toString(maxVoltage))
                                .withStyle(ChatFormatting.GRAY));
    }
}

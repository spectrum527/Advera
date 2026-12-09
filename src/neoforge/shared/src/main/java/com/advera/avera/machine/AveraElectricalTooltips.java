package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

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
        if (block == AveraRegistries.MANA_FLUID_GENERATOR.get()) {
            tier = AveraConstants.GENERATOR_TIER;
            maxVoltage = AveraConstants.GENERATOR_VOLTAGE;
        } else if (block == AveraRegistries.MOLD_PRESS.get()) {
            tier = AveraConstants.MOLD_PRESS_TIER;
            maxVoltage = AveraConstants.MOLD_PRESS_VOLTAGE;
        } else if (block == AveraRegistries.MANA_CASTER.get()
                || block == AveraRegistries.MANA_ASSEMBLER.get()) {
            tier = AveraConstants.FABRICATOR_TIER;
            maxVoltage = AveraConstants.FABRICATOR_VOLTAGE;
        } else if (block == AveraRegistries.HIGH_VOLTAGE_EXECUTIONER.get()) {
            tier = AveraConstants.EXECUTIONER_TIER;
            maxVoltage = AveraConstants.EXECUTIONER_VOLTAGE;
        } else if (block == AveraRegistries.MANA_QUENCHER.get()) {
            tier = AveraConstants.QUENCHER_TIER;
            maxVoltage = AveraConstants.QUENCHER_VOLTAGE;
        } else if (block == AveraRegistries.MANA_BOMB_MAKER.get()) {
            tier = AveraConstants.BOMB_MAKER_TIER;
            maxVoltage = AveraConstants.BOMB_MAKER_VOLTAGE;
        } else if (block == AveraRegistries.MANA_ENCHANTMENT_UPGRADER.get()) {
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

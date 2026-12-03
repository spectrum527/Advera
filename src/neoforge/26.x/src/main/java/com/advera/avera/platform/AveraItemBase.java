package com.advera.avera.platform;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** NeoForge 26.x item base bridging appendHoverText and use(). */
public class AveraItemBase extends Item {

    public AveraItemBase(Properties properties) {
        super(properties);
    }

    protected void appendTooltip(ItemStack stack, Consumer<Component> tooltip) {}

    protected boolean onItemUse(Level level, Player player, InteractionHand hand, ItemStack stack) {
        return false;
    }

    protected boolean allowEnchantAndRepair() {
        return true;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        appendTooltip(stack, tooltipAdder);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (onItemUse(level, player, hand, stack)) {
            return InteractionResult.SUCCESS;
        }
        return super.use(level, player, hand);
    }
}

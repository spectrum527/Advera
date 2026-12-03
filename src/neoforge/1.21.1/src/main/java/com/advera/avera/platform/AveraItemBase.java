package com.advera.avera.platform;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** NeoForge 1.21.1 item base bridging appendHoverText and use(). */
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
    public boolean isEnchantable(ItemStack stack) {
        return allowEnchantAndRepair() && super.isEnchantable(stack);
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return allowEnchantAndRepair() && super.isBookEnchantable(stack, book);
    }

    @Override
    public boolean isRepairable(ItemStack stack) {
        return allowEnchantAndRepair() && super.isRepairable(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        appendTooltip(stack, tooltipComponents::add);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (onItemUse(level, player, hand, stack)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return super.use(level, player, hand);
    }
}

package com.advera.avera.item;

import com.advera.avera.common.AveraConstants;
import com.machinera.mhera.industrial.PowerPlatform;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Mana Spring Coolant Cell (60k) ({@code avera:mana_coolant_cell_60k}): non-stackable reactor
 * coolant cell registered via Machinera's {@code ReactorComponentRegistry} with 60,000 HU thermal
 * capacity, cooled continuously by adjacent heat vents and heat exchangers.
 */
public final class ManaCoolantCellItem extends Item {

    public ManaCoolantCellItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return false;
    }

    @Override
    public boolean isRepairable(ItemStack stack) {
        return false;
    }

    /**
     * Reads currently stored reactor heat (in HU) from {@code stack} via Machinera's public API.
     */
    public static int readStoredHeat(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return Math.max(0, PowerPlatform.reactorUse(stack));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return readStoredHeat(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int capacity = AveraConstants.MANA_COOLANT_CELL_60K_HEAT_CAPACITY;
        int remaining = Math.max(0, capacity - readStoredHeat(stack));
        return Math.max(0, Math.min(13, Math.round(13.0F * remaining / capacity)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int capacity = AveraConstants.MANA_COOLANT_CELL_60K_HEAT_CAPACITY;
        float ratio =
                Math.max(
                        0.0F,
                        Math.min(1.0F, (float) (capacity - readStoredHeat(stack)) / capacity));
        return Mth.hsvToRgb(ratio / 3.0F, 1.0F, 1.0F);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(
                Component.translatable(
                                "tooltip.avera.coolant_cell.heat",
                                readStoredHeat(stack),
                                AveraConstants.MANA_COOLANT_CELL_60K_HEAT_CAPACITY)
                        .withStyle(ChatFormatting.GRAY));
    }
}

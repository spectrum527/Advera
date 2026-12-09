package com.advera.avera.item;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.platform.AveraItemBase;
import com.machinera.mhera.industrial.PowerPlatform;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Mana Spring Coolant Cell (60k) ({@code avera:mana_coolant_cell_60k}): non-stackable reactor
 * coolant cell registered via Machinera's {@code ReactorComponentRegistry} with 60,000 HU thermal
 * capacity, cooled continuously by adjacent heat vents and heat exchangers.
 */
public final class ManaCoolantCellItem extends AveraItemBase {

    public ManaCoolantCellItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    protected boolean allowEnchantAndRepair() {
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
    protected void appendTooltip(ItemStack stack, Consumer<Component> tooltip) {
        tooltip.accept(
                Component.translatable(
                                "tooltip.avera.coolant_cell.heat",
                                readStoredHeat(stack),
                                AveraConstants.MANA_COOLANT_CELL_60K_HEAT_CAPACITY)
                        .withStyle(ChatFormatting.GRAY));
    }
}

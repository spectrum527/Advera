package com.advera.avera.item;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.platform.AveraItemBase;
import com.advera.avera.platform.AveraPlatform;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Advera casting/assembly mold item (infinite or fragile artifact variant).
 *
 * <p>Carries only a sanitized {@link MoldBlueprintComponent} ({@code avera:mold_blueprint}).
 * Fragile variants display a durability bar reflecting remaining uses and strictly forbid
 * enchanting, anvil repair, or Mending.
 */
public final class MoldItem extends AveraItemBase {

    private final MoldCategory category;
    private final boolean fragile;

    public MoldItem(Properties properties, MoldCategory category, boolean fragile) {
        super(properties.stacksTo(1));
        this.category = category;
        this.fragile = fragile;
    }

    public MoldCategory category() {
        return category;
    }

    public boolean isFragile() {
        return fragile;
    }

    public static MoldBlueprint readBlueprint(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        MoldBlueprintComponent comp = stack.get(AveraRegistries.MOLD_BLUEPRINT.get());
        return comp == null ? null : comp.toBlueprint();
    }

    public static ItemStack createMoldStack(MoldBlueprint blueprint) {
        if (blueprint == null) {
            return ItemStack.EMPTY;
        }
        Item item = AveraPlatform.findItem(blueprint.moldItemId());
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item, 1);
        stack.set(
                AveraRegistries.MOLD_BLUEPRINT.get(),
                MoldBlueprintComponent.fromBlueprint(blueprint));
        return stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        if (!fragile) {
            return false;
        }
        MoldBlueprint bp = readBlueprint(stack);
        return bp != null && bp.isFragile() && bp.maxUses() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        MoldBlueprint bp = readBlueprint(stack);
        if (bp == null || !bp.isFragile() || bp.maxUses() <= 0) {
            return 0;
        }
        return Math.round(13.0F * (float) bp.remainingRatio());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        MoldBlueprint bp = readBlueprint(stack);
        if (bp == null || !bp.isFragile()) {
            return 0xFF58C4E8;
        }
        double ratio = bp.remainingRatio();
        if (ratio > 0.5) {
            return 0xFF38D478;
        }
        return ratio > 0.25 ? 0xFFE8B438 : 0xFFD43850;
    }

    @Override
    protected boolean allowEnchantAndRepair() {
        return false;
    }

    @Override
    protected void appendTooltip(ItemStack stack, Consumer<Component> tooltip) {
        MoldBlueprint bp = readBlueprint(stack);
        if (bp == null) {
            tooltip.accept(
                    Component.translatable("tooltip.avera.mold.blank")
                            .withStyle(ChatFormatting.GRAY));
            return;
        }
        Item target = AveraPlatform.findItem(bp.targetItemId());
        Component targetName =
                target != null
                        ? new ItemStack(target).getHoverName()
                        : Component.literal(bp.targetItemId());
        tooltip.accept(
                Component.translatable("tooltip.avera.mold.target", targetName)
                        .withStyle(ChatFormatting.AQUA));
        if (bp.isFragile()) {
            tooltip.accept(
                    Component.translatable(
                                    "tooltip.avera.mold.fragile", bp.remainingUses(), bp.maxUses())
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            tooltip.accept(
                    Component.translatable("tooltip.avera.mold.infinite")
                            .withStyle(ChatFormatting.GREEN));
        }
    }
}

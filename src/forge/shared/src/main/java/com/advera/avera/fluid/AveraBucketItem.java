package com.advera.avera.fluid;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/** Fluid bucket item (stack size 1) for Advera's four fluids with informational tooltips. */
public final class AveraBucketItem extends BucketItem {

    private final FluidProperties fluidProps;

    public AveraBucketItem(
            Supplier<? extends Fluid> fluidSupplier,
            FluidProperties fluidProps,
            Properties properties) {
        super(fluidSupplier, properties.craftRemainder(Items.BUCKET).stacksTo(1));
        this.fluidProps = fluidProps;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(
                Component.translatable("tooltip.avera.fluid.no_infinite")
                        .withStyle(ChatFormatting.GRAY));
        if (AveraConstants.UNSTABLE_MANA_PATH.equals(fluidProps.path())) {
            tooltip.add(
                    Component.translatable("tooltip.avera.fluid.unstable")
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (AveraConstants.HEALING_HOT_SPRING_PATH.equals(fluidProps.path())) {
            tooltip.add(
                    Component.translatable("tooltip.avera.fluid.healing")
                            .withStyle(ChatFormatting.GREEN));
        }
    }
}

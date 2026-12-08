package com.advera.avera.fluid;

import com.advera.avera.common.AveraConstants.FluidProperties;
import java.util.function.Supplier;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;

/** Fluid bucket item (stack size 1) for Advera's four fluids. */
public final class AveraBucketItem extends BucketItem {

    public AveraBucketItem(
            Supplier<? extends Fluid> fluidSupplier,
            FluidProperties fluidProps,
            Properties properties) {
        super(fluidSupplier, properties.craftRemainder(Items.BUCKET).stacksTo(1));
    }
}

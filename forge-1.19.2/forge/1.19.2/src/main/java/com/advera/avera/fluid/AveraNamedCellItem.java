package com.advera.avera.fluid;

import com.advera.avera.bridge.AveraCellHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Full 1000 mB named universal fluid cell for Advera's four fluids (stacking up to 64). Delegates
 * fluid capability operations through {@link AveraCellHelper} so emptying converts cleanly back to
 * {@code mhera:fluid_cell}.
 */
public final class AveraNamedCellItem extends Item {

    private final FluidProperties fluidProps;

    public AveraNamedCellItem(FluidProperties fluidProps, Properties properties) {
        super(properties.stacksTo(64));
        this.fluidProps = fluidProps;
    }

    public FluidProperties fluidProperties() {
        return fluidProps;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new FluidHandlerItemStack(stack, CellFamily.CAPACITY) {
            @Override
            public @NotNull FluidStack getFluid() {
                return AveraCellHelper.readContents(container);
            }

            @Override
            public boolean canFillFluidType(FluidStack fluid) {
                return AveraCellHelper.cellAdmits(container, fluid);
            }

            @Override
            protected void setFluid(FluidStack fluid) {
                container = AveraCellHelper.withContents(container, fluid);
            }

            @Override
            protected void setContainerToEmpty() {
                setFluid(FluidStack.EMPTY);
            }
        };
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return stack.getTagElement("Fluid") != null
                        && !AveraCellHelper.readContents(stack).isEmpty()
                ? 1
                : super.getMaxStackSize(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        Level level = ctx.getLevel();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            return CellItem.interactWithBlock(
                            serverLevel,
                            ctx.getClickedPos(),
                            ctx.getClickedFace(),
                            player,
                            ctx.getHand())
                    ? InteractionResult.CONSUME
                    : InteractionResult.PASS;
        }
        return level.getBlockEntity(ctx.getClickedPos())
                                instanceof com.machinera.mhera.access.MachineAccessTarget
                        || FluidUtil.getFluidHandler(
                                        level, ctx.getClickedPos(), ctx.getClickedFace())
                                .isPresent()
                ? InteractionResult.SUCCESS
                : InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        FluidStack fs = AveraCellHelper.readContents(stack);
        if (!fs.isEmpty()) {
            tooltip.add(
                    Component.translatable(
                                    "gui.avera.fluid",
                                    Component.translatable("fluid.avera." + fluidProps.path()),
                                    fs.getAmount(),
                                    AveraConstants.FLUID_UNIT_MB)
                            .withStyle(ChatFormatting.AQUA));
        }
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

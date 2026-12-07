package com.advera.avera.bridge;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidActionResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.ItemStackHandler;

/** Helpers for bucket/cell/container fluid exchange on machine right-click and GUI slots. */
public final class AveraFluidHelper {

    private AveraFluidHelper() {}

    /**
     * Exchanges held fluid item (bucket, Machinera cell, Advera named cell, or any Forge fluid
     * container) with {@code machineHandler}.
     */
    public static boolean exchangeHeldFluid(
            Player player, InteractionHand hand, IFluidHandler machineHandler) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty() || machineHandler == null) {
            return false;
        }
        if (held.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()) {
            boolean result = FluidUtil.interactWithFluidHandler(player, hand, machineHandler);
            var lvl = AveraForgeCompat.level(player);
            if (result && !lvl.isClientSide) {
                lvl.playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.BUCKET_EMPTY,
                        SoundSource.BLOCKS,
                        0.7F,
                        1.0F);
            }
            return result;
        }
        return false;
    }

    /**
     * Fills an empty/fillable fluid container in {@code slot} from {@code sourceTank} (e.g.
     * SolarManaConverter output container slots).
     */
    public static boolean fillContainerFromTank(
            ItemStackHandler inv, int slot, FluidTank sourceTank) {
        ItemStack stack = inv.getStackInSlot(slot);
        if (stack.isEmpty() || sourceTank.isEmpty()) {
            return false;
        }
        ItemStack single = AveraBridgePlatform.copyWithCount(stack, 1);
        FluidActionResult filled =
                FluidUtil.tryFillContainer(single, sourceTank, Integer.MAX_VALUE, null, false);
        if (!filled.isSuccess() || filled.getResult().isEmpty()) {
            return false;
        }
        if (stack.getCount() == 1) {
            FluidActionResult actual =
                    FluidUtil.tryFillContainer(single, sourceTank, Integer.MAX_VALUE, null, true);
            if (actual.isSuccess()) {
                inv.setStackInSlot(slot, actual.getResult());
                return true;
            }
        }
        return false;
    }

    /**
     * Drains a filled fluid container in {@code slot} into {@code targetTank} (e.g.
     * ManaEnchantmentUpgrader fluid container input slot).
     */
    public static boolean drainContainerIntoTank(
            ItemStackHandler inv, int slot, FluidTank targetTank) {
        ItemStack stack = inv.getStackInSlot(slot);
        if (stack.isEmpty() || targetTank.getSpace() <= 0) {
            return false;
        }
        ItemStack single = AveraBridgePlatform.copyWithCount(stack, 1);
        IFluidHandlerItem itemHandler =
                single.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        if (itemHandler == null) {
            return false;
        }
        FluidStack drainedSim =
                itemHandler.drain(targetTank.getSpace(), IFluidHandler.FluidAction.SIMULATE);
        if (drainedSim.isEmpty() || !targetTank.isFluidValid(drainedSim)) {
            return false;
        }
        int accepted = targetTank.fill(drainedSim, IFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) {
            return false;
        }
        if (stack.getCount() == 1) {
            FluidStack drained = itemHandler.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                targetTank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                inv.setStackInSlot(slot, itemHandler.getContainer());
                return true;
            }
        }
        return false;
    }
}

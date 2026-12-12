package com.advera.avera.bridge;

import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.content.ProcessingUpgrades;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.forge.equipment.ForgeGear;
import com.machinera.mhera.platform.CapabilityFacade;
import com.machinera.mhera.world.MachineAutomation;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * Shared Machinera EU, upgrade, charging, and automation helpers for Advera Forge 1.19.2 machines.
 */
public final class AveraEnergyHelper {

    public static final Set<CapabilityFacade.Face> ALL_FACES =
            Set.copyOf(EnumSet.allOf(CapabilityFacade.Face.class));

    public static final EnergyGraph.Ports ALL_OUTPUT_PORTS =
            new EnergyGraph.Ports(Set.of(), ALL_FACES, false);

    public static final EnergyGraph.Ports ALL_INPUT_PORTS =
            new EnergyGraph.Ports(ALL_FACES, Set.of(), false);

    public static final EnergyGraph.Ports NO_PORTS =
            new EnergyGraph.Ports(Set.of(), Set.of(), false);

    private AveraEnergyHelper() {}

    public static CapabilityFacade.Face toFace(Direction dir) {
        return switch (dir) {
            case DOWN -> CapabilityFacade.Face.DOWN;
            case UP -> CapabilityFacade.Face.UP;
            case NORTH -> CapabilityFacade.Face.NORTH;
            case SOUTH -> CapabilityFacade.Face.SOUTH;
            case WEST -> CapabilityFacade.Face.WEST;
            case EAST -> CapabilityFacade.Face.EAST;
        };
    }

    public static double tierPacketLimit(int tier) {
        return MachineAutomation.tierVoltage(tier);
    }

    public static boolean acceptsCharge(ItemStack stack, int tier) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return ForgeGear.acceptsCharge(stack, tier);
    }

    public static boolean chargeComplete(ItemStack stack, int tier) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return ForgeGear.chargeComplete(stack, tier);
    }

    public static int powerSlotLimit(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 1;
        }
        return ForgeGear.powerSlotLimit(stack);
    }

    public static double chargeStack(ItemStack stack, double offer, int chargerTier) {
        if (stack == null || stack.isEmpty() || stack.getCount() != 1 || offer <= 0.0) {
            return 0.0;
        }
        return ForgeGear.charge(stack, offer, chargerTier);
    }

    public static boolean isUpgradeItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (MachineAutomation.isProcessingUpgrade(stack)) {
            return true;
        }
        String id = AveraBridgePlatform.itemId(stack);
        return UpgradeIds.FLUID_EJECTOR.equals(id)
                || UpgradeIds.FLUID_PULLING.equals(id)
                || UpgradeIds.REDSTONE_INVERTER.equals(id);
    }

    public static ProcessingUpgrades readUpgrades(List<ItemStack> upgradeStacks) {
        return MachineAutomation.installed(upgradeStacks);
    }

    public static boolean hasRedstoneInverter(List<ItemStack> upgradeStacks) {
        return MachineAutomation.hasUpgrade(upgradeStacks, UpgradeIds.REDSTONE_INVERTER);
    }

    public static int upgradedCapacity(int baseCapacity, ProcessingUpgrades upgrades) {
        long cap = (long) baseCapacity + 10_000L * upgrades.storage();
        return (int) Math.min(Integer.MAX_VALUE, cap);
    }

    public static int upgradedDuration(int baseDuration, int overclockers) {
        if (overclockers <= 0) {
            return Math.max(1, baseDuration);
        }
        return Math.max(1, (int) Math.round(baseDuration * Math.pow(0.7, overclockers)));
    }

    public static int upgradedEuPerTick(int baseEuPerTick, int overclockers) {
        if (overclockers <= 0) {
            return Math.max(0, baseEuPerTick);
        }
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        Math.max(1L, Math.round(baseEuPerTick * Math.pow(1.6, overclockers))));
    }

    /**
     * Executes Machinera fluid ejector and fluid pulling upgrades against adjacent fluid handlers
     * via Machinera &gt;= 3.0.0's unified {@link MachineAutomation#transferFluids}.
     */
    public static boolean runFluidUpgrades(
            ServerLevel level,
            BlockPos pos,
            List<ItemStack> upgradeStacks,
            IFluidHandler selfEjectSource,
            IFluidHandler selfPullTarget) {
        return runFluidUpgrades(
                level,
                pos,
                upgradeStacks,
                selfEjectSource == null ? null : face -> selfEjectSource,
                selfPullTarget == null ? null : face -> selfPullTarget);
    }

    /**
     * Face-aware variant of {@link #runFluidUpgrades} allowing machines with per-face fluid routing
     * to select which tank(s) may be pushed or pulled through each world face.
     */
    public static boolean runFluidUpgrades(
            ServerLevel level,
            BlockPos pos,
            List<ItemStack> upgradeStacks,
            Function<Direction, IFluidHandler> ejectSourceForFace,
            Function<Direction, IFluidHandler> pullTargetForFace) {
        if (upgradeStacks == null || upgradeStacks.isEmpty()) {
            return false;
        }
        return MachineAutomation.transferFluids(
                level,
                pos,
                upgradeStacks,
                new MachineAutomation.FluidTransferTarget() {
                    @Override
                    public int pushFluid(
                            ServerLevel srv,
                            Direction machineFace,
                            BlockPos neighborPos,
                            Direction neighborFace,
                            int maxAmount) {
                        if (ejectSourceForFace == null || maxAmount <= 0) {
                            return 0;
                        }
                        IFluidHandler selfEjectSource = ejectSourceForFace.apply(machineFace);
                        if (selfEjectSource == null) {
                            return 0;
                        }
                        BlockEntity neighborBe = srv.getBlockEntity(neighborPos);
                        if (neighborBe == null) {
                            return 0;
                        }
                        IFluidHandler neighbor =
                                neighborBe
                                        .getCapability(
                                                ForgeCapabilities.FLUID_HANDLER, neighborFace)
                                        .orElse(null);
                        if (neighbor == null) {
                            return 0;
                        }
                        int moved = 0;
                        int tankCount = selfEjectSource.getTanks();
                        for (int t = 0; t < tankCount && moved < maxAmount; t++) {
                            FluidStack stored = selfEjectSource.getFluidInTank(t);
                            if (stored.isEmpty()) {
                                continue;
                            }
                            int offerAmt = Math.min(maxAmount - moved, stored.getAmount());
                            if (offerAmt <= 0) {
                                continue;
                            }
                            FluidStack req = new FluidStack(stored, offerAmt);
                            FluidStack sim =
                                    selfEjectSource.drain(req, IFluidHandler.FluidAction.SIMULATE);
                            if (sim.isEmpty()) {
                                continue;
                            }
                            int filled = neighbor.fill(sim, IFluidHandler.FluidAction.EXECUTE);
                            if (filled > 0) {
                                FluidStack drained =
                                        selfEjectSource.drain(
                                                new FluidStack(sim, filled),
                                                IFluidHandler.FluidAction.EXECUTE);
                                moved += drained.getAmount();
                            }
                        }
                        return moved;
                    }

                    @Override
                    public int pullFluid(
                            ServerLevel srv,
                            Direction machineFace,
                            BlockPos neighborPos,
                            Direction neighborFace,
                            int maxAmount) {
                        if (pullTargetForFace == null || maxAmount <= 0) {
                            return 0;
                        }
                        IFluidHandler selfPullTarget = pullTargetForFace.apply(machineFace);
                        if (selfPullTarget == null) {
                            return 0;
                        }
                        BlockEntity neighborBe = srv.getBlockEntity(neighborPos);
                        if (neighborBe == null) {
                            return 0;
                        }
                        IFluidHandler neighbor =
                                neighborBe
                                        .getCapability(
                                                ForgeCapabilities.FLUID_HANDLER, neighborFace)
                                        .orElse(null);
                        if (neighbor == null) {
                            return 0;
                        }
                        FluidStack sim =
                                neighbor.drain(maxAmount, IFluidHandler.FluidAction.SIMULATE);
                        if (sim.isEmpty()) {
                            return 0;
                        }
                        int accepted = selfPullTarget.fill(sim, IFluidHandler.FluidAction.SIMULATE);
                        if (accepted <= 0) {
                            return 0;
                        }
                        FluidStack drained =
                                neighbor.drain(
                                        new FluidStack(sim.getFluid(), accepted),
                                        IFluidHandler.FluidAction.EXECUTE);
                        if (drained.isEmpty()) {
                            return 0;
                        }
                        return selfPullTarget.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    }
                });
    }

    /** Executes Machinera item ejector and pulling upgrades on arbitrary slot ranges. */
    public static boolean runItemUpgrades(
            ServerLevel level,
            BlockPos pos,
            IItemHandler selfInventory,
            int[] pullTargetSlots,
            int[] ejectSourceSlots,
            List<ItemStack> upgradeStacks) {
        boolean changed = false;
        for (ItemStack upgrade : upgradeStacks) {
            if (upgrade.isEmpty()) {
                continue;
            }
            String id = AveraBridgePlatform.itemId(upgrade);
            boolean eject = UpgradeIds.EJECTOR.equals(id) || UpgradeIds.ADVANCED_EJECTOR.equals(id);
            boolean pull = UpgradeIds.PULLING.equals(id) || UpgradeIds.ADVANCED_PULLING.equals(id);
            if (!eject && !pull) {
                continue;
            }
            int limit = ProcessingUpgrades.transferLimit(upgrade.getCount());
            List<Direction> faces = MachineAutomation.faces(upgrade);
            BlockEntity selfBe = level.getBlockEntity(pos);
            for (Direction face : faces) {
                if (selfBe != null && !MachineAccess.allowsUpgrade(selfBe, face, eject, false)) {
                    continue;
                }
                BlockPos neighborPos = pos.relative(face);
                if (!level.hasChunkAt(neighborPos)) {
                    continue;
                }
                if (eject && ejectSourceSlots != null) {
                    int remaining = limit;
                    for (int slot : ejectSourceSlots) {
                        if (remaining <= 0) {
                            break;
                        }
                        ItemStack stack = selfInventory.getStackInSlot(slot);
                        if (stack.isEmpty() || !MachineAutomation.matchesFilter(upgrade, stack)) {
                            continue;
                        }
                        ItemStack offer =
                                AveraBridgePlatform.copyWithCount(
                                        stack, Math.min(stack.getCount(), remaining));
                        int moved =
                                MachineAutomation.pushItem(
                                        level, neighborPos, face.getOpposite(), offer);
                        if (moved > 0) {
                            selfInventory.extractItem(slot, moved, false);
                            remaining -= moved;
                            changed = true;
                        }
                    }
                } else if (pull && pullTargetSlots != null) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe == null) {
                        continue;
                    }
                    IItemHandler neighborInv =
                            neighborBe
                                    .getCapability(
                                            ForgeCapabilities.ITEM_HANDLER, face.getOpposite())
                                    .orElse(null);
                    if (neighborInv == null) {
                        continue;
                    }
                    int remaining = limit;
                    for (int srcSlot = 0;
                            srcSlot < neighborInv.getSlots() && remaining > 0;
                            srcSlot++) {
                        ItemStack extractedSim = neighborInv.extractItem(srcSlot, remaining, true);
                        if (extractedSim.isEmpty()
                                || !MachineAutomation.matchesFilter(upgrade, extractedSim)) {
                            continue;
                        }
                        for (int dstSlot : pullTargetSlots) {
                            ItemStack leftover =
                                    selfInventory.insertItem(dstSlot, extractedSim, true);
                            int accepted = extractedSim.getCount() - leftover.getCount();
                            if (accepted > 0) {
                                ItemStack actual =
                                        neighborInv.extractItem(srcSlot, accepted, false);
                                if (!actual.isEmpty()) {
                                    selfInventory.insertItem(dstSlot, actual, false);
                                    remaining -= actual.getCount();
                                    changed = true;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }
        return changed;
    }
}

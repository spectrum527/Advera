package com.advera.avera.bridge;

import com.machinera.mhera.content.ProcessingUpgrades;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.forge.equipment.ForgeGear;
import com.machinera.mhera.platform.CapabilityFacade;
import com.machinera.mhera.world.MachineAutomation;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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
        return switch (tier) {
            case 1 -> 32.0;
            case 2 -> 128.0;
            case 3 -> 512.0;
            case 4 -> 2_048.0;
            case 5 -> 8_192.0;
            default -> tier <= 0 ? 32.0 : 32.0 * Math.pow(4.0, Math.min(tier - 1, 8));
        };
    }

    public static boolean acceptsCharge(ItemStack stack, int tier) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return ForgeGear.acceptsCharge(stack, tier);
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
        return "mhera:fluid_ejector_upgrade".equals(id)
                || "mhera:fluid_pulling_upgrade".equals(id)
                || "mhera:redstone_inverter_upgrade".equals(id);
    }

    public static ProcessingUpgrades readUpgrades(List<ItemStack> upgradeStacks) {
        return MachineAutomation.installed(upgradeStacks);
    }

    public static boolean hasRedstoneInverter(List<ItemStack> upgradeStacks) {
        for (ItemStack stack : upgradeStacks) {
            if ("mhera:redstone_inverter_upgrade".equals(AveraBridgePlatform.itemId(stack))) {
                return true;
            }
        }
        return false;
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
     * Executes Machinera fluid ejector and fluid pulling upgrades against adjacent fluid handlers.
     */
    public static boolean runFluidUpgrades(
            ServerLevel level,
            BlockPos pos,
            List<ItemStack> upgradeStacks,
            IFluidHandler selfEjectSource,
            IFluidHandler selfPullTarget) {
        boolean changed = false;
        for (ItemStack stack : upgradeStacks) {
            if (stack.isEmpty()) {
                continue;
            }
            String id = AveraBridgePlatform.itemId(stack);
            boolean eject = "mhera:fluid_ejector_upgrade".equals(id);
            boolean pull = "mhera:fluid_pulling_upgrade".equals(id);
            if (!eject && !pull) {
                continue;
            }
            int limitMb = 1_000 * Math.max(1, stack.getCount());
            List<Direction> faces = MachineAutomation.faces(stack);
            for (Direction face : faces) {
                BlockPos neighborPos = pos.relative(face);
                if (!level.hasChunkAt(neighborPos)) {
                    continue;
                }
                BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                if (neighborBe == null) {
                    continue;
                }
                IFluidHandler neighbor =
                        neighborBe
                                .getCapability(ForgeCapabilities.FLUID_HANDLER, face.getOpposite())
                                .orElse(null);
                if (neighbor == null) {
                    continue;
                }
                if (eject && selfEjectSource != null) {
                    FluidStack sim =
                            selfEjectSource.drain(limitMb, IFluidHandler.FluidAction.SIMULATE);
                    if (!sim.isEmpty()) {
                        int filled = neighbor.fill(sim, IFluidHandler.FluidAction.EXECUTE);
                        if (filled > 0) {
                            selfEjectSource.drain(
                                    new FluidStack(sim.getFluid(), filled),
                                    IFluidHandler.FluidAction.EXECUTE);
                            changed = true;
                        }
                    }
                } else if (pull && selfPullTarget != null) {
                    FluidStack sim = neighbor.drain(limitMb, IFluidHandler.FluidAction.SIMULATE);
                    if (!sim.isEmpty()) {
                        int accepted = selfPullTarget.fill(sim, IFluidHandler.FluidAction.SIMULATE);
                        if (accepted > 0) {
                            FluidStack drained =
                                    neighbor.drain(
                                            new FluidStack(sim.getFluid(), accepted),
                                            IFluidHandler.FluidAction.EXECUTE);
                            if (!drained.isEmpty()) {
                                selfPullTarget.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                                changed = true;
                            }
                        }
                    }
                }
            }
        }
        return changed;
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
            boolean eject =
                    "mhera:ejector_upgrade".equals(id)
                            || "mhera:advanced_ejector_upgrade".equals(id);
            boolean pull =
                    "mhera:pulling_upgrade".equals(id)
                            || "mhera:advanced_pulling_upgrade".equals(id);
            if (!eject && !pull) {
                continue;
            }
            int limit = ProcessingUpgrades.transferLimit(upgrade.getCount());
            List<Direction> faces = MachineAutomation.faces(upgrade);
            for (Direction face : faces) {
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

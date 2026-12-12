package com.advera.avera.machine;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.platform.AveraBlockEntityBase;
import com.advera.avera.platform.AveraCapabilityProvider;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.access.ProcessingSlots;
import com.machinera.mhera.content.ProcessingUpgrades;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.platform.CapabilityFacade;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import com.machinera.mhera.world.MachineAutomation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared BlockEntity base for all 10 Advera machines providing inventory persistence, clean drop on
 * break, {@link WorldEnergy} attach/detach, {@link MachineAccessTarget} fluid bucket/cell
 * interaction, {@link ProcessingUpgrades} &amp; {@link MachineAutomation} upgrade helpers, and
 * {@code lit} state synchronization.
 */
public abstract class AveraMachineBlockEntityBase extends AveraBlockEntityBase
        implements MachineAccessTarget,
                AveraCapabilityProvider,
                ProcessingSlots,
                MenuProvider,
                AveraTelemetryProvider {

    protected static final EnergyGraph.Ports SINK_PORTS =
            new EnergyGraph.Ports(Set.of(CapabilityFacade.Face.values()), Set.of(), false);
    protected static final EnergyGraph.Ports SOURCE_PORTS =
            new EnergyGraph.Ports(Set.of(), Set.of(CapabilityFacade.Face.values()), false);
    protected static final int[] EMPTY_SLOTS = new int[0];

    protected final NonNullList<ItemStack> items;
    protected int lastTick = Integer.MIN_VALUE;

    protected AveraMachineBlockEntityBase(
            BlockEntityType<?> type, BlockPos pos, BlockState state, int inventorySize) {
        super(type, pos, state);
        this.items = NonNullList.withSize(inventorySize, ItemStack.EMPTY);
    }

    public abstract void serverTick(ServerLevel level, BlockState state);

    public List<FluidContents> fluidContents() {
        return List.of();
    }

    /** Override in subclasses to append machine-specific telemetry lines (heat, mode, target). */
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {}

    @Override
    public void collectAveraTelemetry(AveraTelemetryProvider.Collector collector) {
        if (this instanceof EuBuffer euBuffer) {
            var reading = euBuffer.bufferedEu();
            collector.energy(
                    (long) Math.floor(reading.stored()), (long) Math.floor(reading.capacity()));
        }
        appendMachineTelemetry(collector);
        AveraFluidTankView view = fluidCapabilityTank(null);
        if (view != null && view.tankCount() > 0) {
            for (int i = 0; i < view.tankCount(); i++) {
                String fid = view.fluidId(i);
                int amt = view.fluidAmount(i);
                int cap = view.tankCapacity(i);
                String name =
                        amt > 0 && !fid.isEmpty()
                                ? AveraPlatform.fluidDisplayName(fid).getString()
                                : "";
                collector.tank(fid, name, amt, cap);
            }
        } else {
            for (FluidContents fc : fluidContents()) {
                collector.tank(
                        "",
                        fc.name() == null ? "" : fc.name().getString(),
                        fc.amount(),
                        fc.capacity());
            }
        }
    }

    public boolean isMachineLit() {
        return getBlockState().hasProperty(AveraMachineBlock.LIT)
                && getBlockState().getValue(AveraMachineBlock.LIT);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this instanceof WorldPowerPort && getLevel() instanceof ServerLevel) {
            WorldEnergy.connect(this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this instanceof WorldPowerPort) {
            WorldEnergy.disconnect(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this instanceof WorldPowerPort) {
            WorldEnergy.disconnect(this);
        }
    }

    @Override
    protected void onRemovedFromWorld(ServerLevel level, BlockPos pos, BlockState oldState) {
        Containers.dropContents(level, pos, this);
        clearContent();
    }

    @Override
    public boolean exposesMachineAccess() {
        return true;
    }

    @Override
    public boolean exchangeHeldFluid(Player player, InteractionHand hand, Direction side) {
        AveraFluidTankView view = fluidCapabilityTank(side);
        if (view == null || !MachineAccess.connects(this, side)) {
            return false;
        }
        return AveraPlatform.interactPlayerFluid(this, player, hand, side, view);
    }

    @Override
    public ProcessingSlots itemCapabilitySlots(Direction side) {
        return this;
    }

    @Override
    public AveraFluidTankView fluidCapabilityTank(Direction side) {
        return null;
    }

    public Direction machineFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(AveraMachineBlock.FACING)
                ? state.getValue(AveraMachineBlock.FACING)
                : Direction.NORTH;
    }

    protected int relativeFace(Direction worldSide) {
        if (worldSide == null) {
            return -1;
        }
        Direction front = machineFacing();
        for (int face = 0; face < 6; face++) {
            if (MachineAccess.worldSide(front, face) == worldSide) {
                return face;
            }
        }
        return -1;
    }

    protected void notifyRoutingChanged() {
        setChanged();
        MachineAccess.refresh(this);
        if (getLevel() instanceof ServerLevel server) {
            server.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    protected void syncLitState(ServerLevel level, BlockState state, boolean lit) {
        if (!isRemoved()
                && state.hasProperty(AveraMachineBlock.LIT)
                && state.getValue(AveraMachineBlock.LIT) != lit) {
            level.setBlock(
                    worldPosition,
                    state.setValue(AveraMachineBlock.LIT, lit),
                    Block.UPDATE_CLIENTS);
        }
    }

    // ---- Upgrade Helpers ----

    protected List<ItemStack> upgradeStacks(int firstUpgradeSlot, int count) {
        if (count <= 0) {
            return List.of();
        }
        var list = new ArrayList<ItemStack>(count);
        for (int i = firstUpgradeSlot; i < firstUpgradeSlot + count && i < items.size(); i++) {
            ItemStack s = items.get(i);
            if (!s.isEmpty()) {
                list.add(s);
            }
        }
        return list;
    }

    protected ProcessingUpgrades installedUpgrades(int firstUpgradeSlot, int count) {
        return MachineAutomation.installed(upgradeStacks(firstUpgradeSlot, count));
    }

    public static boolean isAnySupportedUpgrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String id = AveraPlatform.itemId(stack);
        return MachineAutomation.isProcessingUpgrade(stack)
                || UpgradeIds.FLUID_EJECTOR.equals(id)
                || UpgradeIds.FLUID_PULLING.equals(id)
                || UpgradeIds.REDSTONE_INVERTER.equals(id);
    }

    protected boolean hasRedstoneInverter(int firstUpgradeSlot, int count) {
        return MachineAutomation.hasUpgrade(
                upgradeStacks(firstUpgradeSlot, count), UpgradeIds.REDSTONE_INVERTER);
    }

    protected boolean isDisabledByRedstone(ServerLevel level, int firstUpgradeSlot, int count) {
        return MachineAutomation.isRedstoneSuppressed(
                level, worldPosition, upgradeStacks(firstUpgradeSlot, count));
    }

    protected boolean runFluidEjectorUpgrades(
            ServerLevel level, int firstUpgradeSlot, int count, SimpleManaTank... outputTanks) {
        if (outputTanks == null || outputTanks.length == 0) {
            return false;
        }
        return runSidedFluidEjectorUpgrades(level, firstUpgradeSlot, count, face -> outputTanks);
    }

    protected boolean runSidedFluidEjectorUpgrades(
            ServerLevel level,
            int firstUpgradeSlot,
            int count,
            Function<Direction, SimpleManaTank[]> tanksForFace) {
        var upgrades = upgradeStacks(firstUpgradeSlot, count);
        if (upgrades.isEmpty() || tanksForFace == null) {
            return false;
        }
        return MachineAutomation.transferFluids(
                level,
                worldPosition,
                upgrades,
                new MachineAutomation.FluidTransferTarget() {
                    @Override
                    public int pushFluid(
                            ServerLevel srv,
                            Direction machineFace,
                            BlockPos neighbor,
                            Direction neighborFace,
                            int maxAmount) {
                        SimpleManaTank[] faceTanks = tanksForFace.apply(machineFace);
                        if (faceTanks == null || faceTanks.length == 0) {
                            return 0;
                        }
                        int moved = 0;
                        for (SimpleManaTank tank : faceTanks) {
                            if (tank == null || tank.amount() <= 0) {
                                continue;
                            }
                            int remaining = maxAmount - moved;
                            if (remaining <= 0) {
                                break;
                            }
                            int offer = Math.min(remaining, tank.amount());
                            int pushed =
                                    AveraPlatform.pushFluidToNeighbor(
                                            srv, neighbor, neighborFace, tank.fluidId(), offer);
                            if (pushed > 0) {
                                tank.drain(tank.fluidId(), pushed, false);
                                moved += pushed;
                            }
                        }
                        return moved;
                    }
                });
    }

    protected boolean runFluidPullingUpgrades(
            ServerLevel level, int firstUpgradeSlot, int count, SimpleManaTank... inputTanks) {
        var upgrades = upgradeStacks(firstUpgradeSlot, count);
        if (upgrades.isEmpty() || inputTanks == null || inputTanks.length == 0) {
            return false;
        }
        return MachineAutomation.transferFluids(
                level,
                worldPosition,
                upgrades,
                new MachineAutomation.FluidTransferTarget() {
                    @Override
                    public int pullFluid(
                            ServerLevel srv,
                            Direction machineFace,
                            BlockPos neighbor,
                            Direction neighborFace,
                            int maxAmount) {
                        int moved = 0;
                        for (SimpleManaTank tank : inputTanks) {
                            int space = tank.freeSpace();
                            int remaining = maxAmount - moved;
                            if (space <= 0 || remaining <= 0) {
                                continue;
                            }
                            var pulled =
                                    AveraPlatform.pullFluidFromNeighbor(
                                            srv,
                                            neighbor,
                                            neighborFace,
                                            tank::accepts,
                                            Math.min(remaining, space));
                            if (pulled != null && pulled.amountMb() > 0) {
                                tank.fill(pulled.fluidId(), pulled.amountMb(), false);
                                moved += pulled.amountMb();
                            }
                        }
                        return moved;
                    }
                });
    }

    protected boolean runItemAutomation(
            ServerLevel level,
            int inputSlot,
            int outputSlot,
            int firstUpgradeSlot,
            int upgradeCount,
            Predicate<ItemStack> validInput) {
        var upgrades = upgradeStacks(firstUpgradeSlot, upgradeCount);
        if (upgrades.isEmpty()) {
            return false;
        }
        return MachineAutomation.transfer(
                level, worldPosition, this, inputSlot, outputSlot, upgrades, validInput);
    }

    // ---- Slot & Fluid Container Helpers ----

    protected boolean canMergeIntoSlot(int slot, ItemStack incoming) {
        if (incoming.isEmpty()) {
            return true;
        }
        ItemStack existing = items.get(slot);
        if (existing.isEmpty()) {
            return incoming.getCount() <= incoming.getMaxStackSize();
        }
        return ItemStack.isSameItemSameComponents(existing, incoming)
                && existing.getCount() + incoming.getCount() <= existing.getMaxStackSize();
    }

    protected void mergeIntoSlot(int slot, ItemStack incoming) {
        if (incoming.isEmpty()) {
            return;
        }
        ItemStack existing = items.get(slot);
        if (existing.isEmpty()) {
            items.set(slot, incoming.copy());
        } else {
            existing.grow(incoming.getCount());
        }
    }

    /**
     * Fills a single fluid container slot in-place when empty container count == 1 (used by Solar
     * Mana Converter container slots).
     */
    protected boolean fillSingleContainerSlot(int slot, SimpleManaTank tank) {
        ItemStack in = items.get(slot);
        if (in.isEmpty() || in.getCount() != 1 || tank.amount() <= 0) {
            return false;
        }
        var filled = AveraPlatform.fillFluidContainer(in, tank.fluidId(), tank.amount());
        if (filled == null || filled.amountMb() <= 0 || filled.resultingItem().isEmpty()) {
            return false;
        }
        tank.drain(tank.fluidId(), filled.amountMb(), false);
        items.set(slot, filled.resultingItem());
        return true;
    }

    /**
     * Drains a single fluid container slot in-place when stack count == 1 (used by Mana Enchantment
     * Upgrader fluid container slot).
     */
    protected boolean drainSingleContainerSlot(int slot, SimpleManaTank tank) {
        ItemStack in = items.get(slot);
        if (in.isEmpty() || in.getCount() != 1 || tank.freeSpace() <= 0) {
            return false;
        }
        var drained = AveraPlatform.drainFluidContainer(in, tank::accepts, tank.freeSpace());
        if (drained == null || drained.amountMb() <= 0) {
            return false;
        }
        tank.fill(drained.fluidId(), drained.amountMb(), false);
        items.set(slot, drained.resultingItem());
        return true;
    }

    // ---- Voltage Tier Helper ----

    protected static int tierVoltage(int tier) {
        return MachineAutomation.tierVoltage(tier);
    }

    // ---- Container ----

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) {
            if (!s.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < items.size(); i++) {
            items.set(i, ItemStack.EMPTY);
        }
        setChanged();
    }

    @Override
    public int automationLimit(int slot, ItemStack stack) {
        return stack.getMaxStackSize();
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }
}

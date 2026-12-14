package com.advera.avera.machine;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.bridge.AveraFluidHelper;
import com.advera.avera.common.AveraConstants;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.access.MachinePortCache;
import com.machinera.mhera.content.ProcessingUpgrades;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import com.machinera.mhera.world.MachineAutomation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Base Forge 1.19.2 BlockEntity shared by all 10 Advera machines, providing Machinera FE grid
 * lifecycle ({@link WorldPowerPort}, {@link EuBuffer}, {@link WorldEnergy}), {@link
 * MachineAccessTarget} fluid exchange, upgrade reading, redstone inversion, capability exposure,
 * and NBT/client synchronization.
 */
public abstract class AveraBaseMachineBlockEntity extends BlockEntity
        implements WorldPowerPort,
                EuBuffer,
                MachineAccessTarget,
                MenuProvider,
                AveraTelemetryProvider {

    protected static final int[] EMPTY_SLOTS = new int[0];

    protected long storedFe;
    protected long lastTickGameTime = Long.MIN_VALUE;

    protected final ItemStackHandler inventory;
    private final MachinePortCache portCache = new MachinePortCache(this);

    protected AveraBaseMachineBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, int slotCount) {
        super(type, pos, state);
        this.inventory = createInventory(slotCount);
    }

    protected ItemStackHandler createInventory(int slotCount) {
        return new ItemStackHandler(slotCount) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                onInventorySlotChanged(slot);
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return isSlotValid(slot, stack);
            }
        };
    }

    protected boolean isSlotValid(int slot, ItemStack stack) {
        if (isUpgradeSlot(slot)) {
            return AveraEnergyHelper.isUpgradeItem(stack);
        }
        return true;
    }

    /** Internal inventory slot indices exposed to external item automation on {@code side}. */
    protected int[] automatedSlots(@Nullable Direction side) {
        return EMPTY_SLOTS;
    }

    /**
     * Whether external automation on {@code side} may insert {@code stack} into internal {@code
     * slot}.
     */
    protected boolean canAutomateInsert(int slot, ItemStack stack, @Nullable Direction side) {
        return false;
    }

    /**
     * Whether external automation on {@code side} may extract {@code stack} from internal {@code
     * slot}.
     */
    protected boolean canAutomateExtract(int slot, ItemStack stack, @Nullable Direction side) {
        return false;
    }

    /** Maximum stack size external automation may place into internal {@code slot}. */
    protected int automationSlotLimit(int slot, ItemStack stack) {
        return stack.isEmpty() ? 64 : stack.getMaxStackSize();
    }

    protected void onInventorySlotChanged(int slot) {}

    protected int upgradeSlotStart() {
        return -1;
    }

    protected int upgradeSlotCount() {
        return 0;
    }

    protected boolean isUpgradeSlot(int slot) {
        int start = upgradeSlotStart();
        int count = upgradeSlotCount();
        return start >= 0 && slot >= start && slot < start + count;
    }

    public List<ItemStack> upgradeStacks() {
        int start = upgradeSlotStart();
        int count = upgradeSlotCount();
        if (start < 0 || count <= 0) {
            return List.of();
        }
        List<ItemStack> list = new ArrayList<>(count);
        for (int i = start; i < start + count; i++) {
            ItemStack s = inventory.getStackInSlot(i);
            if (!s.isEmpty()) {
                list.add(s);
            }
        }
        return list;
    }

    public ProcessingUpgrades installedUpgrades() {
        return AveraEnergyHelper.readUpgrades(upgradeStacks());
    }

    public boolean isRedstoneSuppressed() {
        if (level instanceof ServerLevel server) {
            return MachineAutomation.isRedstoneSuppressed(server, worldPosition, upgradeStacks());
        }
        if (level == null) {
            return false;
        }
        boolean hasSignal = level.hasNeighborSignal(worldPosition);
        boolean inverted = AveraEnergyHelper.hasRedstoneInverter(upgradeStacks());
        return inverted ? !hasSignal : hasSignal;
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    protected boolean usesPowerGrid() {
        return false;
    }

    protected boolean isPowerGenerator() {
        return false;
    }

    protected int baseRate() {
        return 0;
    }

    protected int baseFeCapacity() {
        return 0;
    }

    public long feCapacity() {
        if (baseFeCapacity() <= 0) {
            return 0;
        }
        return Math.max(
                storedFe,
                Math.max(
                        workCost,
                        AveraEnergyHelper.upgradedCapacity(baseFeCapacity(), installedUpgrades())));
    }

    public long storedFe() {
        return storedFe;
    }

    protected int demand;
    protected int workCost;

    @Override
    public long feStored() {
        return storedFe;
    }

    @Override
    public long maxReceive() {
        if (!usesPowerGrid() || isPowerGenerator()) return 0;
        int count = installedUpgrades().transformers();
        return demand > 0
                ? AveraConstants.inputRate(demand, count)
                : AveraConstants.transferRate(baseRate(), count);
    }

    @Override
    public long maxExtract() {
        return isPowerGenerator()
                ? AveraConstants.transferRate(baseRate(), installedUpgrades().transformers())
                : 0;
    }

    protected void consumeFe(long amount) {
        if (amount > 0.0) {
            storedFe = Math.max(0L, storedFe - amount);
            setChanged();
        }
    }

    protected double addFe(double amount) {
        if (amount <= 0.0) {
            return 0.0;
        }
        double cap = feCapacity();
        double space = Math.max(0.0, cap - storedFe);
        long accepted = Double.isFinite(amount) ? (long) Math.min(space, amount) : 0;
        if (accepted > 0.0) {
            storedFe += accepted;
            setChanged();
        }
        return accepted;
    }

    protected void setLit(boolean lit) {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(AveraMachineBlock.LIT)
                && state.getValue(AveraMachineBlock.LIT) != lit) {
            level.setBlock(
                    worldPosition,
                    state.setValue(AveraMachineBlock.LIT, lit),
                    Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    protected IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        return null;
    }

    @Nullable
    protected IFluidHandler heldInteractionFluidHandler() {
        return exposedFluidHandler(null);
    }

    @Nullable
    protected IFluidHandler heldInteractionFluidHandler(@Nullable Direction side) {
        return heldInteractionFluidHandler();
    }

    public Direction machineFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(AveraMachineBlock.FACING)
                ? state.getValue(AveraMachineBlock.FACING)
                : Direction.NORTH;
    }

    protected int relativeFace(@Nullable Direction worldSide) {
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
        syncToClients();
    }

    @Override
    public boolean exchangeHeldFluid(Player player, InteractionHand hand, Direction side) {
        IFluidHandler handler = heldInteractionFluidHandler(side);
        if (handler == null) {
            return false;
        }
        boolean changed = AveraFluidHelper.exchangeHeldFluid(player, hand, handler);
        if (changed) {
            setChanged();
            syncToClients();
        }
        return changed;
    }

    public final void serverTick() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        lastTickGameTime = server.getGameTime();
        demand = 0;
        workCost = 0;
        tickMachine(server);
    }

    protected abstract void tickMachine(ServerLevel server);

    public void dropAllInventory(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
    }

    protected void syncToClients() {
        if (level instanceof ServerLevel server) {
            server.sendBlockUpdated(
                    worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // -------------------------------------------------------------------------
    // WorldPowerPort & EuBuffer
    // -------------------------------------------------------------------------

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return lastTickGameTime == level.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        if (!usesPowerGrid()) {
            return AveraEnergyHelper.NO_PORTS;
        }
        return isPowerGenerator()
                ? AveraEnergyHelper.ALL_OUTPUT_PORTS
                : AveraEnergyHelper.ALL_INPUT_PORTS;
    }

    @Override
    public double offer() {
        if (!isPowerGenerator() || storedFe <= 0.0) {
            return 0.0;
        }
        return Math.min(storedFe, maxExtract());
    }

    @Override
    public double draw(double requested) {
        if (!isPowerGenerator() || requested <= 0.0 || storedFe <= 0.0) {
            return 0.0;
        }
        long taken = Double.isFinite(requested) ? (long) Math.min(storedFe, requested) : 0;
        storedFe -= taken;
        setChanged();
        return taken;
    }

    @Override
    public double receive(double offered) {
        if (!usesPowerGrid() || isPowerGenerator() || offered <= 0.0) {
            return 0.0;
        }
        return addFe(offered);
    }

    @Override
    public Reading bufferedEu() {
        return new Reading(storedFe, feCapacity());
    }

    // -------------------------------------------------------------------------
    // Lifecycle & Capabilities
    // -------------------------------------------------------------------------

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        BlockState previous = getBlockState();
        super.setBlockState(state);
        if (previous != null
                && previous.hasProperty(AveraMachineBlock.FACING)
                && state.hasProperty(AveraMachineBlock.FACING)
                && previous.getValue(AveraMachineBlock.FACING)
                        != state.getValue(AveraMachineBlock.FACING)) {
            rebuildCapabilities();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        rebuildCapabilities();
        if (usesPowerGrid()) {
            WorldEnergy.connect(this);
        }
    }

    protected void rebuildCapabilities() {
        portCache.invalidate();
    }

    @Override
    public void invalidateMachinePorts() {
        portCache.invalidate();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        portCache.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        portCache.invalidate();
    }

    @Override
    public void onChunkUnloaded() {
        if (usesPowerGrid()) {
            WorldEnergy.disconnect(this);
        }
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        if (usesPowerGrid()) {
            WorldEnergy.disconnect(this);
        }
        super.setRemoved();
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(
            @NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY && usesPowerGrid()) {
            return portCache.energy(side).cast();
        }
        if (cap == ForgeCapabilities.ITEM_HANDLER && automatedSlots(side).length > 0) {
            return portCache.item(side, () -> new AutomatedItemHandler(side)).cast();
        }
        if (cap == ForgeCapabilities.FLUID_HANDLER) {
            IFluidHandler sided = exposedFluidHandler(side);
            if (sided != null) {
                return portCache.fluid(side, () -> sided).cast();
            }
        }
        return super.getCapability(cap, side);
    }

    /**
     * External role-gated {@link IItemHandler} view over {@link #automatedSlots(Direction)},
     * wrapped by {@link MachinePortCache} / {@link com.machinera.mhera.access.MachinePorts} so
     * hoppers, pipes, and third-party automation only see role-permitted slots and respect per-face
     * {@code MachineAccess} permissions.
     */
    private final class AutomatedItemHandler implements IItemHandler {
        private final @Nullable Direction side;

        private AutomatedItemHandler(@Nullable Direction side) {
            this.side = side;
        }

        private int mapSlot(int externalSlot) {
            int[] slots = automatedSlots(side);
            if (externalSlot < 0 || externalSlot >= slots.length) {
                return -1;
            }
            return slots[externalSlot];
        }

        @Override
        public int getSlots() {
            return automatedSlots(side).length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int internal = mapSlot(slot);
            return internal < 0 ? ItemStack.EMPTY : inventory.getStackInSlot(internal);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int internal = mapSlot(slot);
            if (internal < 0 || !canAutomateInsert(internal, stack, side)) {
                return stack;
            }
            int limit =
                    Math.min(
                            inventory.getSlotLimit(internal), automationSlotLimit(internal, stack));
            int existingCount = inventory.getStackInSlot(internal).getCount();
            int room = limit - existingCount;
            if (room <= 0) {
                return stack;
            }
            if (room >= stack.getCount()) {
                return inventory.insertItem(internal, stack, simulate);
            }
            ItemStack offered = AveraBridgePlatform.copyWithCount(stack, room);
            ItemStack leftover = inventory.insertItem(internal, offered, simulate);
            int inserted = room - leftover.getCount();
            if (inserted <= 0) {
                return stack;
            }
            ItemStack remainder = stack.copy();
            remainder.shrink(inserted);
            return remainder;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) {
                return ItemStack.EMPTY;
            }
            int internal = mapSlot(slot);
            if (internal < 0) {
                return ItemStack.EMPTY;
            }
            ItemStack current = inventory.getStackInSlot(internal);
            if (current.isEmpty() || !canAutomateExtract(internal, current, side)) {
                return ItemStack.EMPTY;
            }
            return inventory.extractItem(internal, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            int internal = mapSlot(slot);
            return internal < 0 ? 0 : inventory.getSlotLimit(internal);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int internal = mapSlot(slot);
            return internal >= 0
                    && canAutomateInsert(internal, stack, side)
                    && inventory.isItemValid(internal, stack);
        }
    }

    // -------------------------------------------------------------------------
    // Persistence & Sync
    // -------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("fe", storedFe);
        tag.put("Inventory", inventory.serializeNBT());
        saveMachineData(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        storedFe = Math.max(0L, tag.getLong("fe"));
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
        loadMachineData(tag);
    }

    protected void saveMachineData(CompoundTag tag) {}

    protected void loadMachineData(CompoundTag tag) {}

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            load(tag);
        }
    }

    @Override
    public void collectAveraTelemetry(AveraTelemetryProvider.Collector collector) {
        if (usesPowerGrid() && feCapacity() > 0.0) {
            collector.energy((long) Math.floor(storedFe), (long) Math.floor(feCapacity()));
        }
        IFluidHandler fh = telemetryFluidHandler();
        if (fh != null) {
            int count = fh.getTanks();
            for (int i = 0; i < count; i++) {
                FluidStack fs = fh.getFluidInTank(i);
                int cap = fh.getTankCapacity(i);
                if (fs.isEmpty()) {
                    collector.tank("", "", 0, cap);
                } else {
                    collector.tank(
                            AveraBridgePlatform.fluidId(fs),
                            fs.getDisplayName().getString(),
                            fs.getAmount(),
                            cap);
                }
            }
        }
        appendMachineTelemetry(collector);
    }

    /** Fluid handler exposed to telemetry (defaults to {@link #exposedFluidHandler(Direction)}). */
    protected @Nullable IFluidHandler telemetryFluidHandler() {
        return exposedFluidHandler(null);
    }

    /** Subclass hook for appending machine-specific heat or status lines to telemetry. */
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {}

    public boolean stillValid(Player player) {
        return level != null
                && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(
                                worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.5,
                                worldPosition.getZ() + 0.5)
                        <= 64.0;
    }
}

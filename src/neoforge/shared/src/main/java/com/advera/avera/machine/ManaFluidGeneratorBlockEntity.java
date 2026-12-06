package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorEngine;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.gui.ManaFluidGeneratorMenu;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.gameplay.PortableGear;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mana Fluid Generator ({@code avera:mana_fluid_generator}): HV Tier 3 (512 EU/pkt), 500,000 EU
 * buffer, dual 16,000 mB dynamic fuel tanks accepting any registered {@link ManaFuelRegistry} fuel
 * fluid (default: inorganic/organic mana, rejecting unstable/healing fluids), internal electric
 * item charging slot, and 2 upgrade slots.
 */
public class ManaFluidGeneratorBlockEntity extends AveraMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer {

    public static final int SLOT_CHARGE = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_COUNT = 2;
    public static final int INVENTORY_SIZE = 3;

    private static final int[] AUTOMATED_SLOTS = {SLOT_CHARGE};

    private final ManaGeneratorEngine engine = new ManaGeneratorEngine();
    private final SimpleManaTank inorganicTank =
            SimpleManaTank.filtered(
                    ManaGeneratorEngine::isFuelFluid,
                    AveraConstants.GENERATOR_TANK_CAPACITY,
                    AveraConstants.INORGANIC_MANA_ID);
    private final SimpleManaTank organicTank =
            SimpleManaTank.filtered(
                    ManaGeneratorEngine::isFuelFluid,
                    AveraConstants.GENERATOR_TANK_CAPACITY,
                    AveraConstants.ORGANIC_MANA_ID);

    private double storedEu;
    private int lastOutputEuPerTick;

    public ManaFluidGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_FLUID_GENERATOR_BE.get(), pos, state);
    }

    protected ManaFluidGeneratorBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        changed |=
                runFluidPullingUpgrades(
                        level, SLOT_UPGRADE_START, UPGRADE_COUNT, inorganicTank, organicTank);

        int capacity = euCapacity();
        if (storedEu > capacity) {
            storedEu = capacity;
        }

        boolean active = false;
        if (!isDisabledByRedstone(level, SLOT_UPGRADE_START, UPGRADE_COUNT)) {
            int freeEu = Math.max(0, (int) Math.floor(capacity - storedEu));
            var result =
                    engine.tickFluids(
                            inorganicTank.fluidId(),
                            inorganicTank.amount(),
                            organicTank.fluidId(),
                            organicTank.amount(),
                            freeEu);
            for (FluidAmount consumed : result.consumedFluids()) {
                if (consumed.amountMb() > 0) {
                    SimpleManaTank.drainAcross(
                            consumed.fluidId(),
                            consumed.amountMb(),
                            false,
                            inorganicTank,
                            organicTank);
                    changed = true;
                }
            }
            if (result.euGenerated() > 0) {
                storedEu = Math.min(capacity, storedEu + result.euGenerated());
                changed = true;
            }
            lastOutputEuPerTick = result.euGenerated();
            active = result.euGenerated() > 0;
        } else {
            lastOutputEuPerTick = 0;
        }

        // Charge internal electric tool / battery slot prior to grid export
        ItemStack chargeItem = items.get(SLOT_CHARGE);
        if (!chargeItem.isEmpty() && storedEu > 0.0) {
            int tier = outputTier();
            double offer = Math.min(storedEu, tierVoltage(tier));
            double charged = PortableGear.charge(chargeItem, offer, tier);
            if (charged > 0.0) {
                storedEu = Math.max(0.0, storedEu - charged);
                changed = true;
            }
        }

        syncLitState(level, state, active);
        if (changed) {
            setChanged();
        }
    }

    @Override
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        String fuelId = engine.getActiveFuelId();
        var fuelOpt = ManaFuelRegistry.findById(fuelId);
        if (fuelOpt.isPresent()) {
            collector.statusLine(fuelOpt.get().displayKey());
            return;
        }
        String key =
                switch (engine.getActiveMode()) {
                    case INORGANIC_BURST -> "gui.avera.generator.inorganic";
                    case ORGANIC_ENDURANCE -> "gui.avera.generator.organic";
                    case DUAL_RESONANCE -> "gui.avera.generator.resonance";
                    default -> "gui.avera.generator.idle";
                };
        collector.statusLine(key);
    }

    public int outputTier() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return AveraConstants.GENERATOR_TIER + up.transformers();
    }

    public int euCapacity() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        AveraConstants.GENERATOR_EU_BUFFER + 10_000L * up.storage());
    }

    // ---- WorldPowerPort & EuBuffer (HV 6-side EU SOURCE) ----

    @Override
    public EnergyGraph.Ports energyPorts() {
        return SOURCE_PORTS;
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return !isRemoved() && lastTick == level.getServer().getTickCount();
    }

    @Override
    public boolean source() {
        return true;
    }

    @Override
    public double offer() {
        return Math.min(storedEu, packetLimit());
    }

    @Override
    public double packetLimit() {
        return tierVoltage(outputTier());
    }

    @Override
    public double draw(double requested) {
        if (requested <= 0.0 || storedEu <= 0.0) {
            return 0.0;
        }
        double taken = Math.min(storedEu, requested);
        storedEu -= taken;
        setChanged();
        return taken;
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(storedEu, euCapacity());
    }

    // ---- Capabilities & Slots ----

    @Override
    public AveraFluidTankView fluidCapabilityTank(Direction side) {
        return SimpleManaTank.viewOf(this::setChanged, true, false, inorganicTank, organicTank);
    }

    @Override
    public List<FluidContents> fluidContents() {
        return SimpleManaTank.contentsList(inorganicTank, organicTank);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? AUTOMATED_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_CHARGE) {
            return PortableGear.acceptsCharge(stack, outputTier());
        }
        if (slot >= SLOT_UPGRADE_START && slot < SLOT_UPGRADE_START + UPGRADE_COUNT) {
            return isGeneratorUpgrade(stack);
        }
        return false;
    }

    public static boolean isGeneratorUpgrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String id = AveraPlatform.itemId(stack);
        return UpgradeIds.TRANSFORMER.equals(id)
                || UpgradeIds.ENERGY_STORAGE.equals(id)
                || UpgradeIds.FLUID_PULLING.equals(id)
                || UpgradeIds.REDSTONE_INVERTER.equals(id);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_CHARGE
                && MachineAccess.allowsInput(this, side)
                && canPlaceItem(slot, stack)
                && !PortableGear.chargeComplete(stack, outputTier());
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_CHARGE
                && MachineAccess.allowsOutput(this, side)
                && PortableGear.chargeComplete(stack, outputTier());
    }

    @Override
    public int automationLimit(int slot, ItemStack stack) {
        return slot == SLOT_CHARGE ? PortableGear.powerSlotLimit(stack) : stack.getMaxStackSize();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_fluid_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new ManaFluidGeneratorMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        inorganicTank.save(out, "avera_inorg");
        organicTank.save(out, "avera_org");
        out.putDouble("avera_eu", storedEu);
        out.putInt("avera_pending_eu", engine.getPendingEu());
        out.putInt("avera_half_org", engine.getOrganicHalfMbReserve());
        out.putString("avera_mode", engine.getActiveMode().name());
        out.putString("avera_pending_mode", engine.getPendingMode().name());
        out.putString("avera_active_fuel", engine.getActiveFuelId());
        out.putString("avera_pending_fuel", engine.getPendingFuelId());
        out.putInt("avera_pending_max_eu", engine.getPendingFuelMaxEuPerTick());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        inorganicTank.load(in, "avera_inorg");
        organicTank.load(in, "avera_org");
        storedEu = Math.max(0.0, in.getDouble("avera_eu", 0.0));
        engine.setPendingEu(in.getInt("avera_pending_eu", 0));
        engine.setOrganicHalfMbReserve(in.getInt("avera_half_org", 0));
        engine.setActiveMode(parseMode(in.getString("avera_mode", "IDLE")));
        engine.setPendingMode(parseMode(in.getString("avera_pending_mode", "IDLE")));
        engine.setActiveFuelId(in.getString("avera_active_fuel", ""));
        engine.setPendingFuelId(in.getString("avera_pending_fuel", ""));
        engine.setPendingFuelMaxEuPerTick(in.getInt("avera_pending_max_eu", 0));
    }

    private static ManaGeneratorMode parseMode(String raw) {
        try {
            return ManaGeneratorMode.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return ManaGeneratorMode.IDLE;
        }
    }

    public int inorganicMb() {
        return inorganicTank.amount();
    }

    public int organicMb() {
        return organicTank.amount();
    }

    public String tank0FluidId() {
        return inorganicTank.fluidId();
    }

    public String tank1FluidId() {
        return organicTank.fluidId();
    }

    public double storedEu() {
        return storedEu;
    }

    public ManaGeneratorMode activeMode() {
        return engine.getActiveMode();
    }

    public String activeFuelId() {
        return engine.getActiveFuelId();
    }

    public int activeFuelIndex() {
        return ManaFuelRegistry.indexOf(engine.getActiveFuelId());
    }

    public int lastOutputEuPerTick() {
        return lastOutputEuPerTick;
    }
}

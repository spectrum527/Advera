package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.bridge.AveraHeatPuller;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.gui.ThermalManaConverterMenu;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.logistics.FluidContents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Thermal Mana Converter ({@code avera:thermal_mana_converter}): HU-powered mob material converter
 * pulling up to 100 HU/t from adjacent Machinera heat generators, buffering 10,000 HU, applying
 * T1..T5 tier multipliers and optional per-recipe {@code heat_cost} / {@code fluid_outputs}, and
 * outputting to dual 16,000 mB dynamic tanks with 2 upgrade slots.
 */
public class ThermalManaConverterBlockEntity extends AveraMachineBlockEntityBase {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_COUNT = 2;
    public static final int INVENTORY_SIZE = 3;

    private static final int[] AUTOMATED_SLOTS = {SLOT_INPUT};
    private static final SimpleManaTank[] NO_OUTPUT_TANKS = new SimpleManaTank[0];

    private final ThermalConverterEngine engine = new ThermalConverterEngine();
    private final ConverterFluidRouting fluidRouting = new ConverterFluidRouting();
    private final SimpleManaTank inorganicTank =
            SimpleManaTank.filtered(
                    id -> true,
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                    AveraConstants.INORGANIC_MANA_ID);
    private final SimpleManaTank organicTank =
            SimpleManaTank.filtered(
                    id -> true,
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                    AveraConstants.ORGANIC_MANA_ID);

    private int lastHeatRate;

    public ThermalManaConverterBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.THERMAL_MANA_CONVERTER_BE.get(), pos, state);
    }

    protected ThermalManaConverterBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        changed |=
                runSidedFluidEjectorUpgrades(
                        level, SLOT_UPGRADE_START, UPGRADE_COUNT, this::outputTanksForFace);
        changed |=
                runItemAutomation(
                        level,
                        SLOT_INPUT,
                        -1,
                        SLOT_UPGRADE_START,
                        UPGRADE_COUNT,
                        stack -> SolarManaConverterBlockEntity.lookupConversion(stack) != null);

        if (isDisabledByRedstone(level, SLOT_UPGRADE_START, UPGRADE_COUNT)) {
            lastHeatRate = 0;
            syncLitState(level, state, false);
            if (changed) setChanged();
            return;
        }

        ItemStack inputStack = items.get(SLOT_INPUT);
        ConversionInput recipe = SolarManaConverterBlockEntity.lookupConversion(inputStack);

        int want =
                engine.wantHeat(
                        recipe,
                        inputStack.getCount(),
                        outputs -> SimpleManaTank.canFitAll(outputs, inorganicTank, organicTank));
        Direction facing =
                state.hasProperty(AveraMachineBlock.FACING)
                        ? state.getValue(AveraMachineBlock.FACING)
                        : Direction.NORTH;
        int pulled =
                want > 0
                        ? AveraHeatPuller.pullFromNeighbors(level, worldPosition, facing, want)
                        : 0;
        if (pulled > 0) {
            engine.receiveHeat(pulled);
            changed = true;
        }
        lastHeatRate = pulled;

        var result =
                engine.tick(
                        recipe,
                        inputStack.getCount(),
                        outputs -> SimpleManaTank.canFitAll(outputs, inorganicTank, organicTank));

        if (result.completed()) {
            for (FluidAmount fa : result.producedFluids()) {
                SimpleManaTank.fillAcross(
                        fa.fluidId(), fa.amountMb(), false, inorganicTank, organicTank);
            }
            inputStack.shrink(result.inputConsumed());
            if (result.remainderItemId() != null && !result.remainderItemId().isBlank()) {
                ItemStack rem = AveraPlatform.itemStack(result.remainderItemId(), 1);
                if (!rem.isEmpty()) {
                    if (inputStack.isEmpty()) {
                        items.set(SLOT_INPUT, rem);
                    } else {
                        Block.popResource(level, worldPosition.above(), rem);
                    }
                }
            }
            changed = true;
        } else if (result.status() == ConverterStatus.RUNNING) {
            changed = true;
        }

        syncLitState(level, state, result.status() == ConverterStatus.RUNNING || pulled > 0);
        if (changed) {
            setChanged();
        }
    }

    @Override
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        collector.heat(engine.getHeatBuffer(), ThermalConverterEngine.MAX_HEAT_BUFFER);
    }

    @Override
    public AveraFluidTankView fluidCapabilityTank(Direction side) {
        if (side == null) {
            return SimpleManaTank.viewOf(this::setChanged, false, true, inorganicTank, organicTank);
        }
        return switch (fluidRouting.mode(relativeFace(side))) {
            case BOTH ->
                    SimpleManaTank.viewOf(
                            this::setChanged, false, true, inorganicTank, organicTank);
            case INORGANIC -> SimpleManaTank.viewOf(this::setChanged, false, true, inorganicTank);
            case ORGANIC -> SimpleManaTank.viewOf(this::setChanged, false, true, organicTank);
            case NONE -> null;
        };
    }

    private SimpleManaTank[] outputTanksForFace(Direction side) {
        if (side == null) {
            return new SimpleManaTank[] {inorganicTank, organicTank};
        }
        return switch (fluidRouting.mode(relativeFace(side))) {
            case BOTH -> new SimpleManaTank[] {inorganicTank, organicTank};
            case INORGANIC -> new SimpleManaTank[] {inorganicTank};
            case ORGANIC -> new SimpleManaTank[] {organicTank};
            case NONE -> NO_OUTPUT_TANKS;
        };
    }

    public ConverterFluidRouting fluidRouting() {
        return fluidRouting.copy();
    }

    public int packedFluidRouting() {
        return fluidRouting.pack();
    }

    public boolean cycleFaceFluidOutput(int relativeFace, int delta) {
        if (!fluidRouting.cycleMode(relativeFace, delta)) {
            return false;
        }
        notifyRoutingChanged();
        return true;
    }

    public boolean setFaceFluidOutput(int relativeFace, ConverterFluidRouting.OutputMode mode) {
        if (!fluidRouting.setMode(relativeFace, mode)) {
            return false;
        }
        notifyRoutingChanged();
        return true;
    }

    public boolean resetFluidRouting() {
        if (!fluidRouting.resetDefaults()) {
            return false;
        }
        notifyRoutingChanged();
        return true;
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
        if (slot == SLOT_INPUT) {
            return SolarManaConverterBlockEntity.lookupConversion(stack) != null;
        }
        if (slot >= SLOT_UPGRADE_START && slot < SLOT_UPGRADE_START + UPGRADE_COUNT) {
            return isThermalUpgrade(stack);
        }
        return false;
    }

    public static boolean isThermalUpgrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String id = AveraPlatform.itemId(stack);
        return UpgradeIds.FLUID_EJECTOR.equals(id)
                || UpgradeIds.PULLING.equals(id)
                || UpgradeIds.ADVANCED_PULLING.equals(id)
                || UpgradeIds.REDSTONE_INVERTER.equals(id);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_INPUT
                && MachineAccess.allowsInput(this, side)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.thermal_mana_converter");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new ThermalManaConverterMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        inorganicTank.save(out, "avera_inorg");
        organicTank.save(out, "avera_org");
        out.putInt("avera_hu_buf", engine.getHeatBuffer());
        out.putInt("avera_hu_prog", engine.getHeatProgress());
        out.putInt("avera_hu_target", engine.getActiveHeatTarget());
        out.putString(
                "avera_active_item",
                engine.getActiveItemId() == null ? "" : engine.getActiveItemId());
        out.putInt("avera_fluid_routing", fluidRouting.pack());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        inorganicTank.load(in, "avera_inorg");
        organicTank.load(in, "avera_org");
        engine.setHeatBuffer(in.getInt("avera_hu_buf", 0));
        engine.setHeatProgress(in.getInt("avera_hu_prog", 0));
        engine.setActiveHeatTarget(
                in.getInt("avera_hu_target", ThermalConverterEngine.HEAT_PER_OPERATION));
        String active = in.getString("avera_active_item", "");
        engine.setActiveItemId(active.isEmpty() ? null : active);
        fluidRouting.unpack(in.getInt("avera_fluid_routing", ConverterFluidRouting.DEFAULT_PACKED));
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

    public int heatBuffer() {
        return engine.getHeatBuffer();
    }

    public int heatProgress() {
        return engine.getHeatProgress();
    }

    public int lastHeatRate() {
        return lastHeatRate;
    }
}

package com.advera.avera.machine;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.bridge.AveraHeatPuller;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.ConverterTickResult;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.data.AveraCatalogManager;
import com.advera.avera.registry.AveraRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Thermal Mana Converter ({@code avera:thermal_mana_converter}) BlockEntity pulling HU from
 * adjacent Machinera heat generators on its horizontal side heat-input ports via {@link
 * AveraHeatPuller}. Supports custom {@link ConversionInput#fluidOutputs()} and {@code heatCost}.
 */
public class ThermalManaConverterBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 2;

    private static final int[] AUTOMATED_SLOTS = {SLOT_INPUT};

    private final ThermalConverterEngine engine = new ThermalConverterEngine();
    private final ConverterFluidRouting fluidRouting = new ConverterFluidRouting();
    private final FluidTank inorganicTank =
            new FluidTank(AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY, fs -> !fs.isEmpty()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final FluidTank organicTank =
            new FluidTank(AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY, fs -> !fs.isEmpty()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final AveraDualTankHandler fluidHandler =
            new AveraDualTankHandler(inorganicTank, organicTank, false, true);
    private final IFluidHandler inorganicOutputHandler =
            AveraDualTankHandler.outputOnly(inorganicTank);
    private final IFluidHandler organicOutputHandler = AveraDualTankHandler.outputOnly(organicTank);

    private int lastHeatRate;

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> engine.getHeatProgress();
                        case 1 -> engine.getActiveHeatTarget();
                        case 2 -> engine.getHeatBuffer();
                        case 3 -> lastHeatRate;
                        case 4 -> inorganicTank.getFluidAmount();
                        case 5 -> organicTank.getFluidAmount();
                        case 6 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(inorganicTank.getFluid()));
                        case 7 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(organicTank.getFluid()));
                        case 8 -> fluidRouting.pack();
                        case 9 -> machineFacing().get3DDataValue();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 10;
                }
            };

    public ThermalManaConverterBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.THERMAL_MANA_CONVERTER_BE.get(), pos, state);
    }

    protected ThermalManaConverterBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 3);
    }

    public ThermalConverterEngine engine() {
        return engine;
    }

    public FluidTank inorganicTank() {
        return inorganicTank;
    }

    public FluidTank organicTank() {
        return organicTank;
    }

    public int lastHeatRate() {
        return lastHeatRate;
    }

    @Override
    protected int upgradeSlotStart() {
        return SLOT_UPGRADE_START;
    }

    @Override
    protected int upgradeSlotCount() {
        return UPGRADE_SLOTS;
    }

    @Override
    protected boolean isSlotValid(int slot, ItemStack stack) {
        if (slot == SLOT_INPUT) {
            return AveraCatalogManager.findConversion(stack).isPresent();
        }
        return super.isSlotValid(slot, stack);
    }

    @Override
    protected int[] automatedSlots(@Nullable Direction side) {
        return AUTOMATED_SLOTS;
    }

    @Override
    protected boolean canAutomateInsert(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_INPUT && AveraCatalogManager.findConversion(stack).isPresent();
    }

    @Override
    protected @Nullable IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        if (side == null) {
            return fluidHandler;
        }
        return switch (fluidRouting.mode(relativeFace(side))) {
            case BOTH -> fluidHandler;
            case INORGANIC -> inorganicOutputHandler;
            case ORGANIC -> organicOutputHandler;
            case NONE -> null;
        };
    }

    @Override
    protected @Nullable IFluidHandler heldInteractionFluidHandler(@Nullable Direction side) {
        return exposedFluidHandler(side);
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
    protected void tickMachine(ServerLevel server) {
        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runItemUpgrades(
                    server, worldPosition, inventory, new int[] {SLOT_INPUT}, null, upgrades);
            AveraEnergyHelper.runFluidUpgrades(
                    server, worldPosition, upgrades, this::exposedFluidHandler, null);
        }

        if (isRedstoneSuppressed()) {
            lastHeatRate = 0;
            setLit(false);
            return;
        }

        ItemStack inputStack = inventory.getStackInSlot(SLOT_INPUT);
        Optional<ConversionInput> recipeOpt = AveraCatalogManager.findConversion(inputStack);
        ConversionInput recipe = recipeOpt.orElse(null);

        int desiredHeat =
                engine.wantHeat(
                        recipe,
                        inputStack.getCount(),
                        outputs ->
                                AveraDualTankHandler.canFitAll(
                                        inorganicTank, organicTank, outputs));

        BlockState currentState = getBlockState();
        Direction facing =
                currentState.hasProperty(AveraMachineBlock.FACING)
                        ? currentState.getValue(AveraMachineBlock.FACING)
                        : Direction.NORTH;
        int pulledTotal =
                desiredHeat > 0
                        ? AveraHeatPuller.pullFromNeighbors(
                                server, worldPosition, facing, desiredHeat)
                        : 0;
        if (pulledTotal > 0) {
            engine.receiveHeat(pulledTotal);
            setChanged();
        }
        lastHeatRate = pulledTotal;

        ConverterTickResult result =
                engine.tick(
                        recipe,
                        inputStack.getCount(),
                        outputs ->
                                AveraDualTankHandler.canFitAll(
                                        inorganicTank, organicTank, outputs));

        if (result.completed()) {
            List<FluidAmount> producedFluids = result.producedFluids();
            if (!producedFluids.isEmpty()) {
                for (FluidAmount fa : producedFluids) {
                    AveraDualTankHandler.fillAcross(
                            inorganicTank,
                            organicTank,
                            fa.fluidId(),
                            fa.amountMb(),
                            IFluidHandler.FluidAction.EXECUTE);
                }
            } else {
                if (result.produced().inorganicMb() > 0) {
                    AveraDualTankHandler.fillAcross(
                            inorganicTank,
                            organicTank,
                            AveraConstants.INORGANIC_MANA_ID,
                            result.produced().inorganicMb(),
                            IFluidHandler.FluidAction.EXECUTE);
                }
                if (result.produced().organicMb() > 0) {
                    AveraDualTankHandler.fillAcross(
                            inorganicTank,
                            organicTank,
                            AveraConstants.ORGANIC_MANA_ID,
                            result.produced().organicMb(),
                            IFluidHandler.FluidAction.EXECUTE);
                }
            }
            inputStack.shrink(result.inputConsumed());
            if (inputStack.isEmpty()) {
                inventory.setStackInSlot(SLOT_INPUT, ItemStack.EMPTY);
            }
            if (result.remainderItemId() != null && !result.remainderItemId().isBlank()) {
                Item rem = AveraBridgePlatform.findItem(result.remainderItemId());
                if (rem != null) {
                    Containers.dropItemStack(
                            server,
                            worldPosition.getX() + 0.5,
                            worldPosition.getY() + 1.0,
                            worldPosition.getZ() + 0.5,
                            new ItemStack(rem));
                }
            }
            setChanged();
        }
        setLit(result.status() == ConverterStatus.RUNNING || pulledTotal > 0);
    }

    @Override
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        collector.heat(engine.getHeatBuffer(), ThermalConverterEngine.MAX_HEAT_BUFFER);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("HeatBuffer", engine.getHeatBuffer());
        tag.putInt("HeatProgress", engine.getHeatProgress());
        tag.putInt("HeatTarget", engine.getActiveHeatTarget());
        if (engine.getActiveItemId() != null) {
            tag.putString("ActiveItem", engine.getActiveItemId());
        }
        tag.putInt("FluidRouting", fluidRouting.pack());
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        if (tag.contains("InorganicTank")) {
            inorganicTank.readFromNBT(tag.getCompound("InorganicTank"));
        }
        if (tag.contains("OrganicTank")) {
            organicTank.readFromNBT(tag.getCompound("OrganicTank"));
        }
        engine.setHeatBuffer(tag.getInt("HeatBuffer"));
        engine.setHeatProgress(tag.getInt("HeatProgress"));
        if (tag.contains("HeatTarget")) {
            engine.setActiveHeatTarget(tag.getInt("HeatTarget"));
        }
        engine.setActiveItemId(tag.contains("ActiveItem") ? tag.getString("ActiveItem") : null);
        fluidRouting.unpack(
                tag.contains("FluidRouting")
                        ? tag.getInt("FluidRouting")
                        : ConverterFluidRouting.DEFAULT_PACKED);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.thermal_mana_converter");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new ThermalManaConverterMenu(id, playerInv, this, syncData);
    }
}

package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraFluidHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.ConverterTickResult;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.SolarConverterEngine;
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

/** Solar Mana Converter ({@code avera:solar_mana_converter}) BlockEntity. */
public class SolarManaConverterBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_INORGANIC_CONTAINER = 1;
    public static final int SLOT_ORGANIC_CONTAINER = 2;

    private static final int[] AUTOMATED_SLOTS = {SLOT_INPUT};

    private final SolarConverterEngine engine = new SolarConverterEngine();
    private final ConverterFluidRouting fluidRouting = new ConverterFluidRouting();
    private final FluidTank inorganicTank =
            new FluidTank(AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY, fs -> !fs.isEmpty()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final FluidTank organicTank =
            new FluidTank(AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY, fs -> !fs.isEmpty()) {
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

    private boolean hasSunlight;
    private int currentMaxTicks = 200;

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> engine.getProgressTicks();
                        case 1 -> Math.max(1, currentMaxTicks);
                        case 2 -> inorganicTank.getFluidAmount();
                        case 3 -> organicTank.getFluidAmount();
                        case 4 -> hasSunlight ? 1 : 0;
                        case 5 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(inorganicTank.getFluid()));
                        case 6 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(organicTank.getFluid()));
                        case 7 -> fluidRouting.pack();
                        case 8 -> machineFacing().get3DDataValue();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 9;
                }
            };

    public SolarManaConverterBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.SOLAR_MANA_CONVERTER_BE.get(), pos, state);
    }

    protected SolarManaConverterBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 3);
    }

    public SolarConverterEngine engine() {
        return engine;
    }

    public FluidTank inorganicTank() {
        return inorganicTank;
    }

    public FluidTank organicTank() {
        return organicTank;
    }

    public boolean hasSunlight() {
        return hasSunlight;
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
        hasSunlight =
                server.dimensionType().hasSkyLight()
                        && !server.isRaining()
                        && server.isDay()
                        && server.canSeeSky(worldPosition.above());

        ItemStack inputStack = inventory.getStackInSlot(SLOT_INPUT);
        Optional<ConversionInput> recipeOpt = AveraCatalogManager.findConversion(inputStack);
        ConversionInput recipe = recipeOpt.orElse(null);
        currentMaxTicks = recipe != null ? recipe.baseTicks() : 200;

        ConverterTickResult result =
                engine.tick(
                        recipe,
                        inputStack.getCount(),
                        hasSunlight,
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

        AveraFluidHelper.fillContainerFromTank(inventory, SLOT_INORGANIC_CONTAINER, inorganicTank);
        AveraFluidHelper.fillContainerFromTank(inventory, SLOT_ORGANIC_CONTAINER, organicTank);

        setLit(result.status() == ConverterStatus.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("Progress", engine.getProgressTicks());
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
        engine.setProgressTicks(tag.getInt("Progress"));
        engine.setActiveItemId(tag.contains("ActiveItem") ? tag.getString("ActiveItem") : null);
        fluidRouting.unpack(
                tag.contains("FluidRouting")
                        ? tag.getInt("FluidRouting")
                        : ConverterFluidRouting.DEFAULT_PACKED);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.solar_mana_converter");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new SolarManaConverterMenu(id, playerInv, this, syncData);
    }
}

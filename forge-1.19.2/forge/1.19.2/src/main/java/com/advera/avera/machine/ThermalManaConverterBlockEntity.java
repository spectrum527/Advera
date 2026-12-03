package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.ConverterTickResult;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.data.AveraCatalogManager;
import com.advera.avera.mixin.WorkshopNodeHeatAccessor;
import com.advera.avera.registry.AveraRegistries;
import com.machinera.mhera.industrial.WorkshopNode;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Thermal Mana Converter ({@code avera:thermal_mana_converter}) BlockEntity pulling HU from
 * adjacent Machinera heat generators via {@link WorkshopNodeHeatAccessor} with pre-check on {@link
 * BlockStateProperties#FACING}.
 */
public final class ThermalManaConverterBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 2;

    private final ThermalConverterEngine engine = new ThermalConverterEngine();
    private final FluidTank inorganicTank =
            new FluidTank(
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                    fs ->
                            AveraConstants.INORGANIC_MANA_ID.equals(
                                    AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final FluidTank organicTank =
            new FluidTank(
                    AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY,
                    fs -> AveraConstants.ORGANIC_MANA_ID.equals(AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final AveraDualTankHandler fluidHandler =
            new AveraDualTankHandler(inorganicTank, organicTank, false, true);

    private int lastHeatRate;

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> engine.getHeatProgress();
                        case 1 -> ThermalConverterEngine.HEAT_PER_OPERATION;
                        case 2 -> engine.getHeatBuffer();
                        case 3 -> lastHeatRate;
                        case 4 -> inorganicTank.getFluidAmount();
                        case 5 -> organicTank.getFluidAmount();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 6;
                }
            };

    public ThermalManaConverterBlockEntity(BlockPos pos, BlockState state) {
        super(AveraRegistries.THERMAL_MANA_CONVERTER_BE.get(), pos, state, 3);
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
    protected @Nullable IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        return fluidHandler;
    }

    @Override
    protected void tickMachine(ServerLevel server) {
        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runItemUpgrades(
                    server, worldPosition, inventory, new int[] {SLOT_INPUT}, null, upgrades);
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, fluidHandler, null);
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
                        inorganicTank.getSpace(),
                        organicTank.getSpace());

        int pulledTotal = 0;
        if (desiredHeat > 0) {
            int remaining = desiredHeat;
            for (Direction side : Direction.values()) {
                if (remaining <= 0) {
                    break;
                }
                BlockPos neighborPos = worldPosition.relative(side);
                if (!server.hasChunkAt(neighborPos)) {
                    continue;
                }
                BlockState neighborState = server.getBlockState(neighborPos);
                if (!neighborState.hasProperty(BlockStateProperties.FACING)
                        || neighborState.getValue(BlockStateProperties.FACING)
                                != side.getOpposite()) {
                    continue;
                }
                BlockEntity neighborBe = server.getBlockEntity(neighborPos);
                if (neighborBe instanceof WorkshopNode
                        && neighborBe instanceof WorkshopNodeHeatAccessor heatAccessor) {
                    int drawn = heatAccessor.avera$pullHeat(server, side.getOpposite(), remaining);
                    if (drawn > 0) {
                        int accepted = engine.receiveHeat(drawn);
                        pulledTotal += accepted;
                        remaining -= accepted;
                    }
                }
            }
        }
        lastHeatRate = pulledTotal;

        ConverterTickResult result =
                engine.tick(
                        recipe,
                        inputStack.getCount(),
                        inorganicTank.getSpace(),
                        organicTank.getSpace());

        if (result.completed()) {
            if (result.produced().inorganicMb() > 0) {
                inorganicTank.fill(
                        new FluidStack(
                                AveraRegistries.INORGANIC_MANA.get(),
                                result.produced().inorganicMb()),
                        IFluidHandler.FluidAction.EXECUTE);
            }
            if (result.produced().organicMb() > 0) {
                organicTank.fill(
                        new FluidStack(
                                AveraRegistries.ORGANIC_MANA.get(), result.produced().organicMb()),
                        IFluidHandler.FluidAction.EXECUTE);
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
        setLit(result.status() == ConverterStatus.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("HeatBuffer", engine.getHeatBuffer());
        tag.putInt("HeatProgress", engine.getHeatProgress());
        if (engine.getActiveItemId() != null) {
            tag.putString("ActiveItem", engine.getActiveItemId());
        }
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
        engine.setActiveItemId(tag.contains("ActiveItem") ? tag.getString("ActiveItem") : null);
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

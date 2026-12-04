package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ManaGeneratorEngine;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.common.mana.ManaGeneratorTickResult;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Mana Fluid Generator ({@code avera:mana_fluid_generator}) BlockEntity: HV 512 EU/pkt, 500k EU
 * buffer, dual 16B tanks, 3-state resonance (160/100/360 EU/t), rejects unstable/healing fluids.
 */
public final class ManaFluidGeneratorBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_CHARGE = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 2;

    private final ManaGeneratorEngine engine = new ManaGeneratorEngine();
    private final FluidTank inorganicTank =
            new FluidTank(
                    AveraConstants.GENERATOR_TANK_CAPACITY,
                    fs ->
                            ManaGeneratorEngine.isAcceptedInorganicFluid(
                                    AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final FluidTank organicTank =
            new FluidTank(
                    AveraConstants.GENERATOR_TANK_CAPACITY,
                    fs ->
                            ManaGeneratorEngine.isAcceptedOrganicFluid(
                                    AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final AveraDualTankHandler fluidHandler =
            new AveraDualTankHandler(inorganicTank, organicTank, true, false);

    private int lastOutputEu;

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    int eu = (int) Math.min(Integer.MAX_VALUE, Math.floor(storedEu));
                    int cap = (int) Math.min(Integer.MAX_VALUE, Math.floor(euCapacity()));
                    return switch (index) {
                        case 0 -> AveraBaseMachineMenu.packLo(eu);
                        case 1 -> AveraBaseMachineMenu.packLo(cap);
                        case 2 -> inorganicTank.getFluidAmount();
                        case 3 -> organicTank.getFluidAmount();
                        case 4 -> engine.getActiveMode().ordinal();
                        case 5 -> lastOutputEu;
                        case 6 -> AveraBaseMachineMenu.packHi(eu);
                        case 7 -> AveraBaseMachineMenu.packHi(cap);
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 8;
                }
            };

    public ManaFluidGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(AveraRegistries.MANA_FLUID_GENERATOR_BE.get(), pos, state, 3);
    }

    public ManaGeneratorEngine engine() {
        return engine;
    }

    public FluidTank inorganicTank() {
        return inorganicTank;
    }

    public FluidTank organicTank() {
        return organicTank;
    }

    public int lastOutputEu() {
        return lastOutputEu;
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected boolean isPowerGenerator() {
        return true;
    }

    @Override
    protected int baseTier() {
        return AveraConstants.GENERATOR_TIER;
    }

    @Override
    protected int baseEuCapacity() {
        return AveraConstants.GENERATOR_EU_BUFFER;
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
        if (slot == SLOT_CHARGE) {
            return AveraEnergyHelper.acceptsCharge(stack, effectiveTier());
        }
        return super.isSlotValid(slot, stack);
    }

    @Override
    protected @Nullable IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        return fluidHandler;
    }

    @Override
    protected void tickMachine(ServerLevel server) {
        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, null, fluidHandler);
        }

        if (isRedstoneSuppressed()) {
            lastOutputEu = 0;
            engine.setActiveMode(ManaGeneratorMode.IDLE);
            setLit(false);
        } else {
            int freeSpace =
                    (int)
                            Math.min(
                                    Integer.MAX_VALUE,
                                    Math.max(0.0, Math.floor(euCapacity() - storedEu)));
            ManaGeneratorTickResult res =
                    engine.tick(
                            inorganicTank.getFluidAmount(),
                            organicTank.getFluidAmount(),
                            freeSpace);
            if (res.inorganicConsumedMb() > 0) {
                inorganicTank.drain(res.inorganicConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            if (res.organicConsumedMb() > 0) {
                organicTank.drain(res.organicConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            if (res.euGenerated() > 0) {
                addEu(res.euGenerated());
            }
            lastOutputEu = res.euGenerated();
            setLit(res.mode() != ManaGeneratorMode.IDLE);
        }

        ItemStack chargeStack = inventory.getStackInSlot(SLOT_CHARGE);
        if (!chargeStack.isEmpty() && storedEu > 0.0) {
            double offer = Math.min(storedEu, AveraEnergyHelper.tierPacketLimit(effectiveTier()));
            double charged = AveraEnergyHelper.chargeStack(chargeStack, offer, effectiveTier());
            if (charged > 0.0) {
                consumeEu(charged);
            }
        }
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("PendingEu", engine.getPendingEu());
        tag.putInt("OrgHalfReserve", engine.getOrganicHalfMbReserve());
        tag.putInt("PendingMode", engine.getPendingMode().ordinal());
        tag.putInt("ActiveMode", engine.getActiveMode().ordinal());
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        if (tag.contains("InorganicTank")) {
            inorganicTank.readFromNBT(tag.getCompound("InorganicTank"));
        }
        if (tag.contains("OrganicTank")) {
            organicTank.readFromNBT(tag.getCompound("OrganicTank"));
        }
        engine.setPendingEu(tag.getInt("PendingEu"));
        engine.setOrganicHalfMbReserve(tag.getInt("OrgHalfReserve"));
        ManaGeneratorMode[] modes = ManaGeneratorMode.values();
        int pm = tag.getInt("PendingMode");
        int am = tag.getInt("ActiveMode");
        engine.setPendingMode(pm >= 0 && pm < modes.length ? modes[pm] : ManaGeneratorMode.IDLE);
        engine.setActiveMode(am >= 0 && am < modes.length ? modes[am] : ManaGeneratorMode.IDLE);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_fluid_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new ManaFluidGeneratorMenu(id, playerInv, this, syncData);
    }
}

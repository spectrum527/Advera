package com.advera.avera.machine;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorEngine;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.registry.AveraRegistries;
import java.util.List;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Mana Fluid Generator ({@code avera:mana_fluid_generator}) BlockEntity: HV 512 EU/pkt, 500k EU
 * buffer, dual 16B fuel tanks accepting any registered {@link ManaGeneratorFuel} fluid via {@link
 * ManaFuelRegistry} (built-in 160/100/360 EU/t modes plus custom datapack/API fuels).
 */
public class ManaFluidGeneratorBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_CHARGE = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 2;

    private static final int[] AUTOMATED_SLOTS = {SLOT_CHARGE};

    private final ManaGeneratorEngine engine = new ManaGeneratorEngine();
    private final FluidTank inorganicTank =
            new FluidTank(
                    AveraConstants.GENERATOR_TANK_CAPACITY,
                    fs -> ManaGeneratorEngine.isFuelFluid(AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final FluidTank organicTank =
            new FluidTank(
                    AveraConstants.GENERATOR_TANK_CAPACITY,
                    fs -> ManaGeneratorEngine.isFuelFluid(AveraBridgePlatform.fluidId(fs))) {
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
                        case 8 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(inorganicTank.getFluid()));
                        case 9 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(organicTank.getFluid()));
                        case 10 -> activeFuelRegistryIndex();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 11;
                }
            };

    public ManaFluidGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_FLUID_GENERATOR_BE.get(), pos, state);
    }

    protected ManaFluidGeneratorBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 3);
    }

    private int activeFuelRegistryIndex() {
        String id = engine.getActiveFuelId();
        if (id == null || id.isBlank()) {
            return -1;
        }
        List<ManaGeneratorFuel> fuels = ManaFuelRegistry.all();
        for (int i = 0; i < fuels.size(); i++) {
            if (id.equals(fuels.get(i).id())) {
                return i;
            }
        }
        return -1;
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

    public ManaGeneratorMode activeMode() {
        return engine.getActiveMode();
    }

    public String activeFuelId() {
        return engine.getActiveFuelId();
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
    protected int[] automatedSlots(@Nullable Direction side) {
        return AUTOMATED_SLOTS;
    }

    @Override
    protected boolean canAutomateInsert(int slot, ItemStack stack, @Nullable Direction side) {
        int tier = effectiveTier();
        return slot == SLOT_CHARGE
                && AveraEnergyHelper.acceptsCharge(stack, tier)
                && !AveraEnergyHelper.chargeComplete(stack, tier);
    }

    @Override
    protected boolean canAutomateExtract(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_CHARGE && AveraEnergyHelper.chargeComplete(stack, effectiveTier());
    }

    @Override
    protected int automationSlotLimit(int slot, ItemStack stack) {
        return slot == SLOT_CHARGE
                ? AveraEnergyHelper.powerSlotLimit(stack)
                : super.automationSlotLimit(slot, stack);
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
            engine.setActiveFuelId("");
            setLit(false);
        } else {
            int freeSpace =
                    (int)
                            Math.min(
                                    Integer.MAX_VALUE,
                                    Math.max(0.0, Math.floor(euCapacity() - storedEu)));
            ManaGeneratorEngine.FuelTickResult res =
                    engine.tickFluids(
                            AveraBridgePlatform.fluidId(inorganicTank.getFluid()),
                            inorganicTank.getFluidAmount(),
                            AveraBridgePlatform.fluidId(organicTank.getFluid()),
                            organicTank.getFluidAmount(),
                            freeSpace);
            for (FluidAmount consumed : res.consumedFluids()) {
                AveraDualTankHandler.drainAcross(
                        inorganicTank,
                        organicTank,
                        consumed.fluidId(),
                        consumed.amountMb(),
                        IFluidHandler.FluidAction.EXECUTE);
            }
            if (res.euGenerated() > 0) {
                addEu(res.euGenerated());
            }
            lastOutputEu = res.euGenerated();
            setLit(res.euGenerated() > 0 || res.mode() != ManaGeneratorMode.IDLE);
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
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        String fuelId = engine.getActiveFuelId();
        if (fuelId != null && !fuelId.isBlank()) {
            var fuelOpt = ManaFuelRegistry.findById(fuelId);
            if (fuelOpt.isPresent()) {
                collector.statusLine(
                        fuelOpt.get().displayKey(), String.valueOf(fuelOpt.get().euPerTick()));
                return;
            }
        }
        String modeKey =
                switch (engine.getActiveMode()) {
                    case IDLE -> "gui.avera.generator.mode.idle";
                    case INORGANIC_BURST -> "gui.avera.generator.mode.inorganic_burst";
                    case ORGANIC_ENDURANCE -> "gui.avera.generator.mode.organic_endurance";
                    case DUAL_RESONANCE -> "gui.avera.generator.mode.dual_resonance";
                };
        collector.statusLine(modeKey);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("PendingEu", engine.getPendingEu());
        tag.putInt("OrgHalfReserve", engine.getOrganicHalfMbReserve());
        tag.putInt("PendingMode", engine.getPendingMode().ordinal());
        tag.putInt("ActiveMode", engine.getActiveMode().ordinal());
        tag.putString("PendingFuelId", engine.getPendingFuelId());
        tag.putInt("PendingFuelMaxEu", engine.getPendingFuelMaxEuPerTick());
        tag.putString("ActiveFuelId", engine.getActiveFuelId());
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
        if (tag.contains("PendingFuelId")) {
            engine.setPendingFuelId(tag.getString("PendingFuelId"));
        }
        if (tag.contains("PendingFuelMaxEu")) {
            engine.setPendingFuelMaxEuPerTick(tag.getInt("PendingFuelMaxEu"));
        }
        if (tag.contains("ActiveFuelId")) {
            engine.setActiveFuelId(tag.getString("ActiveFuelId"));
        }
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

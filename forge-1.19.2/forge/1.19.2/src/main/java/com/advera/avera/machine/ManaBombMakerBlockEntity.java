package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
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
 * Mana Bomb Maker ({@code avera:mana_bomb_maker}) BlockEntity: LV 32 EU/pkt, 16k EU buffer, 8B
 * {@code avera:unstable_mana} tank, {@code 2 EU/t * 100t + 10 mB -> 1x avera:unstable_mana_bomb}.
 */
public final class ManaBombMakerBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_OUTPUT = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 4;

    private final ManaBombMakerEngine engine = new ManaBombMakerEngine();
    private final FluidTank unstableTank =
            new FluidTank(
                    AveraConstants.BOMB_MAKER_TANK_CAPACITY,
                    fs -> ManaBombMakerEngine.isAcceptedFluid(AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };

    private int currentDuration = ManaBombMakerEngine.BASE_DURATION_TICKS;

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    int eu = (int) Math.min(Integer.MAX_VALUE, Math.floor(storedEu));
                    int cap = (int) Math.min(Integer.MAX_VALUE, Math.floor(euCapacity()));
                    return switch (index) {
                        case 0 -> engine.getProgressTicks();
                        case 1 -> Math.max(1, currentDuration);
                        case 2 -> AveraBaseMachineMenu.packLo(eu);
                        case 3 -> AveraBaseMachineMenu.packLo(cap);
                        case 4 -> unstableTank.getFluidAmount();
                        case 5 -> AveraBaseMachineMenu.packHi(eu);
                        case 6 -> AveraBaseMachineMenu.packHi(cap);
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 7;
                }
            };

    public ManaBombMakerBlockEntity(BlockPos pos, BlockState state) {
        super(AveraRegistries.MANA_BOMB_MAKER_BE.get(), pos, state, 5);
    }

    public ManaBombMakerEngine engine() {
        return engine;
    }

    public FluidTank unstableTank() {
        return unstableTank;
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected int baseTier() {
        return AveraConstants.BOMB_MAKER_TIER;
    }

    @Override
    protected int baseEuCapacity() {
        return AveraConstants.BOMB_MAKER_EU_BUFFER;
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
        if (slot == SLOT_OUTPUT) {
            return false;
        }
        return super.isSlotValid(slot, stack);
    }

    @Override
    protected @Nullable IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        return unstableTank;
    }

    @Override
    protected void tickMachine(ServerLevel server) {
        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runItemUpgrades(
                    server, worldPosition, inventory, null, new int[] {SLOT_OUTPUT}, upgrades);
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, null, unstableTank);
        }

        if (isRedstoneSuppressed()) {
            setLit(false);
            return;
        }

        ItemStack outStack = inventory.getStackInSlot(SLOT_OUTPUT);
        int currentCount =
                outStack.isEmpty()
                        ? 0
                        : (outStack.is(AveraRegistries.UNSTABLE_MANA_BOMB.get())
                                ? outStack.getCount()
                                : ManaBombMakerEngine.BOMB_MAX_STACK);

        int overclockers = installedUpgrades().overclockers();
        currentDuration = ManaBombMakerEngine.effectiveDurationTicks(overclockers);

        ManaBombMakerEngine.TickResult result =
                engine.tick(
                        unstableTank.getFluidAmount(),
                        (int) Math.floor(storedEu),
                        currentCount,
                        overclockers);

        if (result.euConsumed() > 0) {
            consumeEu(result.euConsumed());
        }
        if (result.completed()) {
            if (result.unstableManaConsumedMb() > 0) {
                unstableTank.drain(
                        result.unstableManaConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            if (outStack.isEmpty()) {
                inventory.setStackInSlot(
                        SLOT_OUTPUT,
                        new ItemStack(
                                AveraRegistries.UNSTABLE_MANA_BOMB.get(), result.bombsProduced()));
            } else {
                outStack.grow(result.bombsProduced());
            }
            setChanged();
        }
        setLit(result.status() == ManaBombMakerEngine.Status.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("UnstableTank", unstableTank.writeToNBT(new CompoundTag()));
        tag.putInt("Progress", engine.getProgressTicks());
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        if (tag.contains("UnstableTank")) {
            unstableTank.readFromNBT(tag.getCompound("UnstableTank"));
        }
        engine.setProgressTicks(tag.getInt("Progress"));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_bomb_maker");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new ManaBombMakerMenu(id, playerInv, this, syncData);
    }
}

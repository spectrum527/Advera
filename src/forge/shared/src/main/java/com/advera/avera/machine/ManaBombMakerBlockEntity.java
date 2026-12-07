package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Mana Bomb Maker ({@code avera:mana_bomb_maker}) BlockEntity: LV 32 EU/pkt, 16k EU buffer, 8B tank
 * accepting any fluid registered in {@link BombMakerRecipeRegistry} (default: {@code 2 EU/t * 100t
 * + 10 mB avera:unstable_mana -> 1x avera:unstable_mana_bomb}).
 */
public class ManaBombMakerBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_OUTPUT = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 4;

    private static final int[] AUTOMATED_SLOTS = {SLOT_OUTPUT};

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
    private final IFluidHandler fluidHandler = AveraDualTankHandler.inputOnly(unstableTank);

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
                        case 7 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(unstableTank.getFluid()));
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

    public ManaBombMakerBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_BOMB_MAKER_BE.get(), pos, state);
    }

    protected ManaBombMakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 5);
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
    protected int[] automatedSlots(@Nullable Direction side) {
        return AUTOMATED_SLOTS;
    }

    @Override
    protected boolean canAutomateExtract(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_OUTPUT;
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
                    server, worldPosition, inventory, null, new int[] {SLOT_OUTPUT}, upgrades);
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, null, unstableTank);
        }

        if (isRedstoneSuppressed()) {
            setLit(false);
            return;
        }

        String tankFluidId = AveraBridgePlatform.fluidId(unstableTank.getFluid());
        BombMakerRecipe recipe =
                BombMakerRecipeRegistry.findMatch(tankFluidId, unstableTank.getFluidAmount())
                        .orElse(null);

        ItemStack outStack = inventory.getStackInSlot(SLOT_OUTPUT);
        Item outItem = recipe != null ? AveraBridgePlatform.findItem(recipe.outputItemId()) : null;
        boolean canAcceptOutput = false;
        if (recipe != null && outItem != null) {
            int maxStack = new ItemStack(outItem).getMaxStackSize();
            if (outStack.isEmpty()) {
                canAcceptOutput = recipe.outputCount() <= maxStack;
            } else {
                canAcceptOutput =
                        outStack.is(outItem)
                                && outStack.getCount() + recipe.outputCount() <= maxStack;
            }
        }

        int overclockers = installedUpgrades().overclockers();
        if (recipe != null) {
            currentDuration =
                    ManaBombMakerEngine.effectiveDurationTicks(
                            recipe.durationTicks(), overclockers);
        } else {
            currentDuration = ManaBombMakerEngine.effectiveDurationTicks(overclockers);
        }

        ManaBombMakerEngine.RecipeTickResult result =
                engine.tickRecipe(
                        recipe,
                        unstableTank.getFluidAmount(),
                        (int) Math.floor(storedEu),
                        canAcceptOutput,
                        overclockers);

        if (result.euConsumed() > 0) {
            consumeEu(result.euConsumed());
        }
        if (result.completed() && outItem != null) {
            if (result.consumedFluidMb() > 0) {
                unstableTank.drain(result.consumedFluidMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            if (outStack.isEmpty()) {
                inventory.setStackInSlot(SLOT_OUTPUT, new ItemStack(outItem, result.outputCount()));
            } else {
                outStack.grow(result.outputCount());
            }
            setChanged();
        }
        setLit(result.status() == ManaBombMakerEngine.Status.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("UnstableTank", unstableTank.writeToNBT(new CompoundTag()));
        tag.putInt("Progress", engine.getProgressTicks());
        if (engine.getActiveRecipeId() != null) {
            tag.putString("ActiveRecipe", engine.getActiveRecipeId());
        }
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        if (tag.contains("UnstableTank")) {
            unstableTank.readFromNBT(tag.getCompound("UnstableTank"));
        }
        engine.setProgressTicks(tag.getInt("Progress"));
        engine.setActiveRecipeId(
                tag.contains("ActiveRecipe") ? tag.getString("ActiveRecipe") : null);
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

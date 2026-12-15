package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mold.FabricatorInputs;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.ManaFabricatorEngine;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldType;
import com.advera.avera.common.mold.MoldTypeRegistry;
import com.advera.avera.data.AveraCatalogManager;
import com.advera.avera.item.MoldItem;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Shared BlockEntity implementation for {@code avera:mana_caster} and {@code avera:mana_assembler},
 * supporting generic {@link FabricatorRecipe#fluidInputs()} and extensible {@link MoldType}s.
 */
public abstract class AbstractManaFabricatorBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_MOLD = 0;

    protected final int inputSlotCount;
    protected final int outputSlot;
    protected final int upgradeStart;
    private final int[] automatedSlotIndices;
    protected final MoldCategory expectedMoldCategory;
    protected final ManaFabricatorEngine engine;

    protected final FluidTank inorganicTank =
            new FluidTank(
                    AveraConstants.FABRICATOR_TANK_CAPACITY,
                    fs -> acceptsFabricatorFluid(AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    protected final FluidTank organicTank =
            new FluidTank(
                    AveraConstants.FABRICATOR_TANK_CAPACITY,
                    fs -> acceptsFabricatorFluid(AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    protected final AveraDualTankHandler fluidHandler =
            new AveraDualTankHandler(inorganicTank, organicTank, true, false);

    protected int currentDuration = 200;

    protected final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    int fe = (int) Math.min(Integer.MAX_VALUE, Math.floor(storedFe));
                    int cap = (int) Math.min(Integer.MAX_VALUE, Math.floor(feCapacity()));
                    return switch (index) {
                        case 0 -> engine.getProgressTicks();
                        case 1 -> Math.max(1, currentDuration);
                        case 2 -> AveraBaseMachineMenu.packLo(fe);
                        case 3 -> AveraBaseMachineMenu.packLo(cap);
                        case 4 -> inorganicTank.getFluidAmount();
                        case 5 -> organicTank.getFluidAmount();
                        case 6 -> AveraBaseMachineMenu.packHi(fe);
                        case 7 -> AveraBaseMachineMenu.packHi(cap);
                        case 8 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(inorganicTank.getFluid()));
                        case 9 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(organicTank.getFluid()));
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

    protected AbstractManaFabricatorBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            String machinePath,
            MoldCategory expectedMoldCategory,
            int inputSlotCount) {
        super(type, pos, state, 1 + inputSlotCount + 1 + 4);
        this.inputSlotCount = inputSlotCount;
        this.outputSlot = 1 + inputSlotCount;
        this.upgradeStart = outputSlot + 1;
        this.automatedSlotIndices = new int[inputSlotCount + 1];
        for (int i = 0; i < inputSlotCount; i++) {
            this.automatedSlotIndices[i] = 1 + i;
        }
        this.automatedSlotIndices[inputSlotCount] = this.outputSlot;
        this.expectedMoldCategory = expectedMoldCategory;
        this.engine = new ManaFabricatorEngine(machinePath);
    }

    protected boolean acceptsFabricatorFluid(String fluidId) {
        if (fluidId == null || fluidId.isBlank()) {
            return false;
        }
        if (AveraConstants.INORGANIC_MANA_ID.equals(fluidId)
                || AveraConstants.ORGANIC_MANA_ID.equals(fluidId)) {
            return true;
        }
        for (FabricatorRecipe recipe :
                AveraCatalogManager.catalog().fabricatorRecipesFor(engine.getMachinePath())) {
            for (FluidAmount fa : recipe.effectiveFluidInputs()) {
                if (fluidId.equals(fa.fluidId())) {
                    return true;
                }
            }
        }
        return false;
    }

    public ManaFabricatorEngine engine() {
        return engine;
    }

    public FluidTank inorganicTank() {
        return inorganicTank;
    }

    public FluidTank organicTank() {
        return organicTank;
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected int baseRate() {
        return AveraConstants.FABRICATOR_FE_RATE;
    }

    @Override
    protected int baseFeCapacity() {
        return AveraConstants.FABRICATOR_FE_BUFFER;
    }

    @Override
    protected int upgradeSlotStart() {
        return upgradeStart;
    }

    @Override
    protected int upgradeSlotCount() {
        return 4;
    }

    private static boolean isMoldStack(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.getItem() instanceof MoldItem
                        || MoldItem.readBlueprint(stack).isPresent());
    }

    @Override
    protected boolean isSlotValid(int slot, ItemStack stack) {
        if (slot == SLOT_MOLD) {
            if (stack.getItem() instanceof MoldItem mold) {
                return mold.category() == expectedMoldCategory;
            }
            Optional<MoldBlueprint> bp = MoldItem.readBlueprint(stack);
            if (bp.isPresent()) {
                MoldBlueprint blueprint = bp.get();
                if (blueprint.category() == expectedMoldCategory) {
                    return true;
                }
                return MoldTypeRegistry.findById(blueprint.moldTypeId())
                        .map(MoldType::machinePath)
                        .map(engine.getMachinePath()::equals)
                        .orElse(false);
            }
            return false;
        }
        if (slot >= 1 && slot <= inputSlotCount) {
            return !isMoldStack(stack);
        }
        if (slot == outputSlot) {
            return false;
        }
        return super.isSlotValid(slot, stack);
    }

    @Override
    protected int[] automatedSlots(@Nullable Direction side) {
        return automatedSlotIndices;
    }

    @Override
    protected boolean canAutomateInsert(int slot, ItemStack stack, @Nullable Direction side) {
        return slot >= 1 && slot <= inputSlotCount && !isMoldStack(stack);
    }

    @Override
    protected boolean canAutomateExtract(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == outputSlot;
    }

    @Override
    protected @Nullable IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        return fluidHandler;
    }

    private int[] inputSlotIndices() {
        int[] indices = new int[inputSlotCount];
        for (int i = 0; i < inputSlotCount; i++) {
            indices[i] = 1 + i;
        }
        return indices;
    }

    private void consumeInputs(ServerLevel level, FabricatorInputs plan, FabricatorRecipe recipe) {
        for (int i = 0; i < inputSlotCount; i++) {
            if (plan.reserved(i) > 0) inventory.extractItem(1 + i, plan.reserved(i), false);
        }
        // Return containers only after all actual inputs have been removed.
        for (var ingredient : recipe.inputs()) {
            if (ingredient.remainderItemId() == null || ingredient.remainderItemId().isBlank())
                continue;
            Item rem = AveraBridgePlatform.findItem(ingredient.remainderItemId());
            if (rem == null) continue;
            ItemStack stack = new ItemStack(rem, ingredient.count());
            for (int i = 0; i < inputSlotCount && !stack.isEmpty(); i++) {
                stack = inventory.insertItem(1 + i, stack, false);
            }
            if (!stack.isEmpty()) {
                Containers.dropItemStack(
                        level,
                        worldPosition.getX() + 0.5,
                        worldPosition.getY() + 1.0,
                        worldPosition.getZ() + 0.5,
                        stack);
            }
        }
    }

    @Override
    protected void tickMachine(ServerLevel server) {
        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runItemUpgrades(
                    server,
                    worldPosition,
                    inventory,
                    inputSlotIndices(),
                    new int[] {outputSlot},
                    upgrades);
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, null, fluidHandler);
        }

        if (isRedstoneSuppressed()) {
            setLit(false);
            return;
        }

        ItemStack moldStack = inventory.getStackInSlot(SLOT_MOLD);
        MoldBlueprint insertedMold = MoldItem.readBlueprint(moldStack).orElse(null);

        List<FabricatorRecipe> candidates =
                AveraCatalogManager.catalog().fabricatorRecipesFor(engine.getMachinePath());
        var invView =
                new FabricatorInputs(
                        inputSlotCount,
                        i -> inventory.getStackInSlot(1 + i).getCount(),
                        (i, id) ->
                                AveraBridgePlatform.matchesItemOrTag(
                                        inventory.getStackInSlot(1 + i), id));
        ManaFabricatorEngine.FluidInventory fluidView =
                (fluidId, amountMb) ->
                        amountMb <= 0
                                || AveraDualTankHandler.amountOf(
                                                inorganicTank, organicTank, fluidId)
                                        >= amountMb;

        Optional<FabricatorRecipe> matchedOpt =
                engine.findMatchingRecipe(candidates, insertedMold, invView, fluidView);
        FabricatorRecipe matched = matchedOpt.orElse(null);

        ItemStack outStack = inventory.getStackInSlot(outputSlot);
        boolean outputCompatible = false;
        int effectiveFe = 0;
        int effectiveDuration = 200;
        if (matched != null) {
            Item outItem = AveraBridgePlatform.findItem(matched.outputItemId());
            int maxStack = outItem != null ? new ItemStack(outItem).getMaxStackSize() : 64;
            outputCompatible =
                    outItem != null
                            && ManaFabricatorEngine.canAcceptOutput(
                                    AveraBridgePlatform.itemId(outStack),
                                    outStack.getCount(),
                                    maxStack,
                                    matched);
            var installed = installedUpgrades();
            effectiveFe =
                    AveraEnergyHelper.upgradedFePerTick(
                            matched.energyPerTick(), installed.overclockers());
            demand = matched.energyPerTick();
            workCost = effectiveFe;
            effectiveDuration =
                    AveraEnergyHelper.upgradedDuration(
                            matched.durationTicks(), installed.overclockers());
            currentDuration = effectiveDuration;
        }

        ManaFabricatorEngine.TickResult result =
                engine.tick(
                        matched,
                        insertedMold,
                        outputCompatible,
                        (int) Math.floor(storedFe),
                        effectiveFe,
                        effectiveDuration);

        // Revalidate the complete batch before changing any slots or tanks.
        if (result.completed() && !engine.matches(matched, insertedMold, invView, fluidView)) {
            engine.resetProgress();
            setChanged();
            return;
        }
        if (result.feConsumed() > 0) {
            consumeFe(result.feConsumed());
        }
        if (result.completed()) {
            if (!result.consumedFluids().isEmpty()) {
                for (FluidAmount fa : result.consumedFluids()) {
                    AveraDualTankHandler.drainAcross(
                            inorganicTank,
                            organicTank,
                            fa.fluidId(),
                            fa.amountMb(),
                            IFluidHandler.FluidAction.EXECUTE);
                }
            } else {
                if (result.inorganicConsumedMb() > 0) {
                    AveraDualTankHandler.drainAcross(
                            inorganicTank,
                            organicTank,
                            AveraConstants.INORGANIC_MANA_ID,
                            result.inorganicConsumedMb(),
                            IFluidHandler.FluidAction.EXECUTE);
                }
                if (result.organicConsumedMb() > 0) {
                    AveraDualTankHandler.drainAcross(
                            inorganicTank,
                            organicTank,
                            AveraConstants.ORGANIC_MANA_ID,
                            result.organicConsumedMb(),
                            IFluidHandler.FluidAction.EXECUTE);
                }
            }
            consumeInputs(server, invView, matched);
            if (result.moldConsumed()) {
                if (result.moldShattered() || result.updatedMold().isEmpty()) {
                    inventory.setStackInSlot(SLOT_MOLD, ItemStack.EMPTY);
                } else {
                    MoldItem.writeBlueprint(moldStack, result.updatedMold().get());
                }
            }
            Item producedItem = AveraBridgePlatform.findItem(result.outputItemId());
            if (producedItem != null) {
                if (outStack.isEmpty()) {
                    inventory.setStackInSlot(
                            outputSlot, new ItemStack(producedItem, result.outputCount()));
                } else {
                    outStack.grow(result.outputCount());
                }
            }
            setChanged();
        }
        setLit(result.status() == ManaFabricatorEngine.Status.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("Progress", engine.getProgressTicks());
        if (engine.getActiveRecipeId() != null) {
            tag.putString("ActiveRecipe", engine.getActiveRecipeId());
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
        engine.setProgressTicks(tag.getInt("Progress"));
        engine.setActiveRecipeId(
                tag.contains("ActiveRecipe") ? tag.getString("ActiveRecipe") : null);
    }
}

package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.ManaFabricatorEngine;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.item.MoldItem;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared MV fabricator base for {@link ManaCasterBlockEntity} (3 input slots), {@link
 * ManaAssemblerBlockEntity} (4 input slots), and external addon fabricators, delegating all
 * matching, generic fluid consumption, fragile mold decrementing, and moldless direct crafting to
 * {@link ManaFabricatorEngine}.
 */
public abstract class AbstractFabricatorBlockEntity extends AveraMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer {

    public static final int SLOT_MOLD = 0;
    public static final int SLOT_INPUT_START = 1;

    protected final int inputCount;
    protected final int outputSlot;
    protected final int upgradeStart;
    protected static final int UPGRADE_COUNT = 4;

    private final ManaFabricatorEngine engine;
    private final SimpleManaTank inorganicTank;
    private final SimpleManaTank organicTank;

    private long storedFe;
    private int workCost;
    private int demand;

    @Override
    public long feStored() {
        return storedFe;
    }

    @Override
    public long feCapacity() {
        return Math.max(storedFe, Math.max(workCost, bufferSize()));
    }

    private int lastTotalTicks = 200;

    protected AbstractFabricatorBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            String machinePath,
            int inputCount) {
        super(type, pos, state, 1 + inputCount + 1 + UPGRADE_COUNT);
        this.inputCount = inputCount;
        this.outputSlot = SLOT_INPUT_START + inputCount;
        this.upgradeStart = outputSlot + 1;
        this.engine = new ManaFabricatorEngine(machinePath);
        this.inorganicTank =
                SimpleManaTank.filtered(
                        this::isAcceptedFluid,
                        AveraConstants.FABRICATOR_TANK_CAPACITY,
                        AveraConstants.INORGANIC_MANA_ID);
        this.organicTank =
                SimpleManaTank.filtered(
                        this::isAcceptedFluid,
                        AveraConstants.FABRICATOR_TANK_CAPACITY,
                        AveraConstants.ORGANIC_MANA_ID);
    }

    protected boolean isAcceptedFluid(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        if (AveraConstants.INORGANIC_MANA_ID.equals(fluidId)
                || AveraConstants.ORGANIC_MANA_ID.equals(fluidId)) {
            return true;
        }
        for (FabricatorRecipe recipe :
                AveraExternalRecipes.catalog().fabricatorRecipesFor(engine.getMachinePath())) {
            for (FluidAmount req : recipe.effectiveFluidInputs()) {
                if (fluidId.equals(req.fluidId())) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        demand = 0;
        workCost = 0;
        boolean changed = false;

        changed |=
                runFluidPullingUpgrades(
                        level, upgradeStart, UPGRADE_COUNT, inorganicTank, organicTank);
        changed |=
                runItemAutomation(
                        level,
                        SLOT_INPUT_START,
                        outputSlot,
                        upgradeStart,
                        UPGRADE_COUNT,
                        s -> !s.isEmpty() && !isMoldStack(s));

        var up = installedUpgrades(upgradeStart, UPGRADE_COUNT);

        if (isDisabledByRedstone(level, upgradeStart, UPGRADE_COUNT)) {
            syncLitState(level, state, false);
            if (changed) setChanged();
            return;
        }

        MoldBlueprint insertedMold = MoldItem.readBlueprint(items.get(SLOT_MOLD));
        List<FabricatorRecipe> candidates =
                AveraExternalRecipes.catalog().fabricatorRecipesFor(engine.getMachinePath());
        ManaFabricatorEngine.IngredientInventory invView = this::hasAtLeastIngredient;
        ManaFabricatorEngine.FluidInventory fluidView =
                (fid, amt) -> SimpleManaTank.amountOf(fid, inorganicTank, organicTank) >= amt;

        var matchedOpt = engine.findMatchingRecipe(candidates, insertedMold, invView, fluidView);
        FabricatorRecipe matched = matchedOpt.orElse(null);

        boolean outputFits = false;
        int effFePerTick = 256;
        int effDuration = 200;
        if (matched != null) {
            Item outItem = AveraPlatform.findItem(matched.outputItemId());
            int maxStack = outItem != null ? new ItemStack(outItem).getMaxStackSize() : 64;
            ItemStack curOut = items.get(outputSlot);
            outputFits =
                    ManaFabricatorEngine.canAcceptOutput(
                            curOut.isEmpty() ? "" : AveraPlatform.itemId(curOut),
                            curOut.getCount(),
                            maxStack,
                            matched);
            var stats =
                    up.stats(
                            matched.durationTicks(),
                            matched.energyPerTick(),
                            AveraConstants.FABRICATOR_FE_BUFFER,
                            1);
            demand = matched.energyPerTick();
            workCost = stats.energyPerTick();
            effFePerTick = stats.energyPerTick();
            effDuration = stats.duration();
            lastTotalTicks = effDuration;
        }

        var result =
                engine.tick(
                        matched,
                        insertedMold,
                        outputFits,
                        (int) Math.floor(storedFe),
                        effFePerTick,
                        effDuration);

        if (result.feConsumed() > 0) {
            storedFe = Math.max(0L, storedFe - result.feConsumed());
            changed = true;
        }

        if (result.completed()) {
            if (!result.consumedFluids().isEmpty()) {
                for (FluidAmount req : result.consumedFluids()) {
                    SimpleManaTank.drainAcross(
                            req.fluidId(), req.amountMb(), false, inorganicTank, organicTank);
                }
            } else {
                SimpleManaTank.drainAcross(
                        AveraConstants.INORGANIC_MANA_ID,
                        result.inorganicConsumedMb(),
                        false,
                        inorganicTank,
                        organicTank);
                SimpleManaTank.drainAcross(
                        AveraConstants.ORGANIC_MANA_ID,
                        result.organicConsumedMb(),
                        false,
                        inorganicTank,
                        organicTank);
            }
            consumeIngredients(level, result.consumedIngredients());

            if (result.moldConsumed()) {
                if (result.moldShattered() || result.updatedMold().isEmpty()) {
                    items.set(SLOT_MOLD, ItemStack.EMPTY);
                } else {
                    items.set(SLOT_MOLD, MoldItem.createMoldStack(result.updatedMold().get()));
                }
            }

            ItemStack produced =
                    AveraPlatform.itemStack(result.outputItemId(), result.outputCount());
            mergeIntoSlot(outputSlot, produced);
            changed = true;
        }

        syncLitState(level, state, result.status() == ManaFabricatorEngine.Status.RUNNING);
        if (changed) {
            setChanged();
        }
    }

    private static boolean isMoldStack(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && (stack.getItem() instanceof MoldItem
                        || stack.has(AveraRegistries.MOLD_BLUEPRINT.get()));
    }

    private boolean hasAtLeastIngredient(String itemOrTagId, int required) {
        int found = 0;
        for (int i = SLOT_INPUT_START; i < SLOT_INPUT_START + inputCount; i++) {
            ItemStack s = items.get(i);
            if (!s.isEmpty() && matchesIngredient(s, itemOrTagId)) {
                found += s.getCount();
                if (found >= required) {
                    return true;
                }
            }
        }
        return false;
    }

    private void consumeIngredients(ServerLevel level, List<FabricatorIngredient> ingredients) {
        for (FabricatorIngredient ing : ingredients) {
            int remaining = ing.count();
            for (int i = SLOT_INPUT_START;
                    i < SLOT_INPUT_START + inputCount && remaining > 0;
                    i++) {
                ItemStack s = items.get(i);
                if (!s.isEmpty() && matchesIngredient(s, ing.itemId())) {
                    int take = Math.min(remaining, s.getCount());
                    s.shrink(take);
                    remaining -= take;
                    if (ing.remainderItemId() != null && !ing.remainderItemId().isBlank()) {
                        ItemStack rem = AveraPlatform.itemStack(ing.remainderItemId(), take);
                        if (!rem.isEmpty()) {
                            Block.popResource(level, worldPosition.above(), rem);
                        }
                    }
                }
            }
        }
    }

    private static boolean matchesIngredient(ItemStack stack, String itemOrTagId) {
        if (itemOrTagId.startsWith("#")) {
            return AveraPlatform.hasItemTag(stack, itemOrTagId);
        }
        return itemOrTagId.equals(AveraPlatform.itemId(stack));
    }

    private int bufferSize() {
        var up = installedUpgrades(upgradeStart, UPGRADE_COUNT);
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        AveraConstants.FABRICATOR_FE_BUFFER + 40_000L * up.storage());
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return SINK_PORTS;
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return !isRemoved() && lastTick == level.getServer().getTickCount();
    }

    @Override
    public double receive(double offered) {
        long cap = feCapacity();
        double free = Math.max(0.0, cap - storedFe);
        long accepted =
                Double.isFinite(offered) && offered > 0 ? (long) Math.min(free, offered) : 0;
        if (accepted > 0.0) {
            storedFe += accepted;
            setChanged();
        }
        return accepted;
    }

    @Override
    public long maxExtract() {
        return 0;
    }

    @Override
    public long maxReceive() {
        var up = installedUpgrades(upgradeStart, UPGRADE_COUNT);
        return demand > 0
                ? AveraConstants.inputRate(demand, up.transformers())
                : AveraConstants.transferRate(AveraConstants.FABRICATOR_FE_RATE, up.transformers());
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(storedFe, feCapacity());
    }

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
        if (!MachineAccess.connects(this, side)) {
            return EMPTY_SLOTS;
        }
        int[] slots = new int[inputCount + 1];
        for (int i = 0; i < inputCount; i++) {
            slots[i] = SLOT_INPUT_START + i;
        }
        slots[inputCount] = outputSlot;
        return slots;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_MOLD) {
            return isMoldStack(stack);
        }
        if (slot >= SLOT_INPUT_START && slot < SLOT_INPUT_START + inputCount) {
            return !isMoldStack(stack);
        }
        if (slot == outputSlot) {
            return false;
        }
        return slot >= upgradeStart && isAnySupportedUpgrade(stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= SLOT_INPUT_START
                && slot < SLOT_INPUT_START + inputCount
                && MachineAccess.allowsInput(this, side)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == outputSlot && MachineAccess.allowsOutput(this, side);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        inorganicTank.save(out, "avera_inorg");
        organicTank.save(out, "avera_org");
        out.putLong("fe", storedFe);
        out.putInt("avera_progress", engine.getProgressTicks());
        out.putString(
                "avera_active_recipe",
                engine.getActiveRecipeId() == null ? "" : engine.getActiveRecipeId());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        inorganicTank.load(in, "avera_inorg");
        organicTank.load(in, "avera_org");
        storedFe = Math.max(0L, in.getLong("fe", 0));
        engine.setProgressTicks(in.getInt("avera_progress", 0));
        String active = in.getString("avera_active_recipe", "");
        engine.setActiveRecipeId(active.isEmpty() ? null : active);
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

    public long storedFe() {
        return storedFe;
    }

    public int progressTicks() {
        return engine.getProgressTicks();
    }

    public int totalTicks() {
        return Math.max(1, lastTotalTicks);
    }
}

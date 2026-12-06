package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
import com.advera.avera.gui.ManaBombMakerMenu;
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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mana Bomb Maker ({@code avera:mana_bomb_maker}): LV Tier 1 (32 EU/pkt), 16,000 EU buffer, 8,000
 * mB dynamic input tank accepting any registered {@link BombMakerRecipeRegistry} fluid (default: 10
 * mB {@code avera:unstable_mana} + 2 EU/t * 100t -> 1x Unstable Mana Bomb), 4 upgrades.
 */
public class ManaBombMakerBlockEntity extends AveraMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer {

    public static final int SLOT_OUTPUT = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_COUNT = 4;
    public static final int INVENTORY_SIZE = 5;

    private static final int[] AUTOMATED_SLOTS = {SLOT_OUTPUT};

    private final ManaBombMakerEngine engine = new ManaBombMakerEngine();
    private final SimpleManaTank unstableTank =
            SimpleManaTank.filtered(
                    ManaBombMakerEngine::isAcceptedFluid,
                    AveraConstants.BOMB_MAKER_TANK_CAPACITY,
                    AveraConstants.UNSTABLE_MANA_ID);

    private double storedEu;
    private int lastTotalTicks = ManaBombMakerEngine.BASE_DURATION_TICKS;

    public ManaBombMakerBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_BOMB_MAKER_BE.get(), pos, state);
    }

    protected ManaBombMakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        changed |= runFluidPullingUpgrades(level, SLOT_UPGRADE_START, UPGRADE_COUNT, unstableTank);
        changed |=
                runItemAutomation(
                        level, -1, SLOT_OUTPUT, SLOT_UPGRADE_START, UPGRADE_COUNT, s -> false);

        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        int cap = euCapacity();
        if (storedEu > cap) {
            storedEu = cap;
        }

        if (isDisabledByRedstone(level, SLOT_UPGRADE_START, UPGRADE_COUNT)) {
            syncLitState(level, state, false);
            if (changed) setChanged();
            return;
        }

        BombMakerRecipe recipe =
                BombMakerRecipeRegistry.findMatch(unstableTank.fluidId(), unstableTank.amount())
                        .orElse(null);
        int baseDuration =
                recipe != null ? recipe.durationTicks() : ManaBombMakerEngine.BASE_DURATION_TICKS;
        lastTotalTicks =
                ManaBombMakerEngine.effectiveDurationTicks(baseDuration, up.overclockers());

        boolean canAcceptOutput = false;
        if (recipe != null) {
            ItemStack preview =
                    AveraPlatform.itemStack(recipe.outputItemId(), recipe.outputCount());
            canAcceptOutput = !preview.isEmpty() && canMergeIntoSlot(SLOT_OUTPUT, preview);
        }

        var result =
                engine.tickRecipe(
                        recipe,
                        unstableTank.amount(),
                        (int) Math.floor(storedEu),
                        canAcceptOutput,
                        up.overclockers());

        if (result.euConsumed() > 0) {
            storedEu = Math.max(0.0, storedEu - result.euConsumed());
            changed = true;
        }
        if (result.completed() && result.outputItemId() != null) {
            unstableTank.drain(result.consumedFluidId(), result.consumedFluidMb(), false);
            ItemStack produced =
                    AveraPlatform.itemStack(result.outputItemId(), result.outputCount());
            mergeIntoSlot(SLOT_OUTPUT, produced);
            changed = true;
        }

        syncLitState(level, state, result.status() == ManaBombMakerEngine.Status.RUNNING);
        if (changed) {
            setChanged();
        }
    }

    public int euCapacity() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        AveraConstants.BOMB_MAKER_EU_BUFFER + 10_000L * up.storage());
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
        int cap = euCapacity();
        double free = Math.max(0.0, cap - storedEu);
        double accepted = Math.min(free, offered);
        if (accepted > 0.0) {
            storedEu += accepted;
            setChanged();
        }
        return accepted;
    }

    @Override
    public double packetLimit() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return tierVoltage(AveraConstants.BOMB_MAKER_TIER + up.transformers());
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(storedEu, euCapacity());
    }

    @Override
    public AveraFluidTankView fluidCapabilityTank(Direction side) {
        return SimpleManaTank.viewOf(this::setChanged, true, false, unstableTank);
    }

    @Override
    public List<FluidContents> fluidContents() {
        return SimpleManaTank.contentsList(unstableTank);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? AUTOMATED_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= SLOT_UPGRADE_START && isAnySupportedUpgrade(stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_OUTPUT && MachineAccess.allowsOutput(this, side);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_bomb_maker");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new ManaBombMakerMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        unstableTank.save(out, "avera_unstable");
        out.putDouble("avera_eu", storedEu);
        out.putInt("avera_progress", engine.getProgressTicks());
        out.putString(
                "avera_active_recipe",
                engine.getActiveRecipeId() == null ? "" : engine.getActiveRecipeId());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        unstableTank.load(in, "avera_unstable");
        storedEu = Math.max(0.0, in.getDouble("avera_eu", 0.0));
        engine.setProgressTicks(in.getInt("avera_progress", 0));
        String active = in.getString("avera_active_recipe", "");
        engine.setActiveRecipeId(active.isEmpty() ? null : active);
    }

    public int unstableMb() {
        return unstableTank.amount();
    }

    public String tankFluidId() {
        return unstableTank.fluidId();
    }

    public double storedEu() {
        return storedEu;
    }

    public int progressTicks() {
        return engine.getProgressTicks();
    }

    public int totalTicks() {
        return Math.max(1, lastTotalTicks);
    }
}

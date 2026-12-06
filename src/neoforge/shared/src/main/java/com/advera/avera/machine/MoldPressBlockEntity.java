package com.advera.avera.machine;

import com.advera.avera.AveraConfig;
import com.advera.avera.AveraRegistries;
import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.gui.MoldPressMenu;
import com.advera.avera.item.MoldItem;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mold Press ({@code avera:mold_press}): LV Tier 1 (32 EU/pkt), 16,000 EU buffer, 4 upgrades.
 * Imprints consumable (default clay ball, overridable per {@link MoldRule}) + template item into a
 * pure {@link MoldItem} stripping ALL enchantments, damage, and NBT/Data Components, NEVER
 * consuming the template item.
 */
public class MoldPressBlockEntity extends AveraMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer {

    public static final int SLOT_CLAY = 0;
    public static final int SLOT_TEMPLATE = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int SLOT_UPGRADE_START = 3;
    public static final int UPGRADE_COUNT = 4;
    public static final int INVENTORY_SIZE = 7;

    private static final int[] AUTOMATED_SLOTS = {SLOT_CLAY, SLOT_OUTPUT};

    private final MoldPressEngine engine = new MoldPressEngine();
    private double storedEu;
    private int lastTotalTicks = MoldPressEngine.DEFAULT_DURATION_TICKS;

    public MoldPressBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MOLD_PRESS_BE.get(), pos, state);
    }

    protected MoldPressBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
    }

    public static boolean isAcceptedConsumable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.CLAY_BALL)) {
            return true;
        }
        String itemId = AveraPlatform.itemId(stack);
        for (MoldRule rule : AveraExternalRecipes.catalog().moldRules().values()) {
            if (itemId.equals(rule.effectiveConsumableItemId())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        changed |=
                runItemAutomation(
                        level,
                        SLOT_CLAY,
                        SLOT_OUTPUT,
                        SLOT_UPGRADE_START,
                        UPGRADE_COUNT,
                        MoldPressBlockEntity::isAcceptedConsumable);

        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);

        ItemStack clay = items.get(SLOT_CLAY);
        ItemStack template = items.get(SLOT_TEMPLATE);
        String targetId = template.isEmpty() ? "" : AveraPlatform.itemId(template);
        Set<String> extraBlacklist =
                !template.isEmpty() && AveraPlatform.hasItemTag(template, "avera:mold_blacklist")
                        ? Set.of(targetId)
                        : Set.of();

        var validation =
                MoldPressEngine.validate(
                        targetId,
                        clay.isEmpty() ? "" : AveraPlatform.itemId(clay),
                        clay.getCount(),
                        AveraExternalRecipes.catalog().moldRules(),
                        extraBlacklist,
                        AveraConfig.enableDragonEggReplication());

        int baseDuration =
                validation.rule() != null
                        ? validation.rule().effectiveDurationTicks()
                        : MoldPressEngine.DEFAULT_DURATION_TICKS;
        int baseEu =
                validation.rule() != null
                        ? validation.rule().effectiveEuPerTick()
                        : MoldPressEngine.DEFAULT_EU_PER_TICK;
        var stats =
                up.stats(
                        baseDuration,
                        baseEu,
                        AveraConstants.MOLD_PRESS_EU_BUFFER,
                        AveraConstants.MOLD_PRESS_TIER);
        lastTotalTicks = stats.duration();
        if (storedEu > stats.capacity()) {
            storedEu = stats.capacity();
        }

        if (isDisabledByRedstone(level, SLOT_UPGRADE_START, UPGRADE_COUNT)) {
            syncLitState(level, state, false);
            if (changed) setChanged();
            return;
        }

        var result =
                engine.tick(
                        validation,
                        items.get(SLOT_OUTPUT).isEmpty(),
                        (int) Math.floor(storedEu),
                        stats.energyPerTick(),
                        stats.duration());

        if (result.euConsumed() > 0) {
            storedEu = Math.max(0.0, storedEu - result.euConsumed());
            changed = true;
        }
        if (result.completed() && result.producedBlueprint() != null) {
            clay.shrink(result.clayConsumed());
            // Template item is NEVER consumed; mold carries strictly pure sanitized MoldBlueprint!
            items.set(SLOT_OUTPUT, MoldItem.createMoldStack(result.producedBlueprint()));
            changed = true;
        }

        syncLitState(level, state, result.status() == MoldPressEngine.Status.RUNNING);
        if (changed) {
            setChanged();
        }
    }

    public int euCapacity() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return up.stats(
                        MoldPressEngine.DEFAULT_DURATION_TICKS,
                        MoldPressEngine.DEFAULT_EU_PER_TICK,
                        AveraConstants.MOLD_PRESS_EU_BUFFER,
                        AveraConstants.MOLD_PRESS_TIER)
                .capacity();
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
        return tierVoltage(AveraConstants.MOLD_PRESS_TIER + up.transformers());
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(storedEu, euCapacity());
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? AUTOMATED_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_CLAY -> isAcceptedConsumable(stack);
            case SLOT_TEMPLATE -> !stack.isEmpty() && !(stack.getItem() instanceof MoldItem);
            case SLOT_OUTPUT -> false;
            default -> slot >= SLOT_UPGRADE_START && isAnySupportedUpgrade(stack);
        };
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_CLAY
                && MachineAccess.allowsInput(this, side)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_OUTPUT && MachineAccess.allowsOutput(this, side);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mold_press");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new MoldPressMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        out.putDouble("avera_eu", storedEu);
        out.putInt("avera_progress", engine.getProgressTicks());
        out.putString(
                "avera_active_target",
                engine.getActiveTargetItemId() == null ? "" : engine.getActiveTargetItemId());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        storedEu = Math.max(0.0, in.getDouble("avera_eu", 0.0));
        engine.setProgressTicks(in.getInt("avera_progress", 0));
        String active = in.getString("avera_active_target", "");
        engine.setActiveTargetItemId(active.isEmpty() ? null : active);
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

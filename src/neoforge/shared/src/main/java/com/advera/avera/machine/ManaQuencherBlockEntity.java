package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.QuencherEngine;
import com.advera.avera.gui.ManaQuencherMenu;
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
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mana Quencher ({@code avera:mana_quencher}): EV Tier 4 (2,048 EU/pkt), 1,000,000 EU buffer, dual
 * 16,000 mB inorganic/organic tanks, 1 weapon slot ({@code #avera:enchantable/quench_weapon}),
 * Arcane Strike / Decay toggle, strict 0->1->2->3 sequential upgrade with full coexistence, 4
 * upgrades.
 */
public final class ManaQuencherBlockEntity extends AveraMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer {

    public static final int SLOT_WEAPON = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_COUNT = 4;
    public static final int INVENTORY_SIZE = 5;

    private static final int[] AUTOMATED_SLOTS = {SLOT_WEAPON};

    private final QuencherEngine engine = new QuencherEngine();
    private final SimpleManaTank inorganicTank =
            new SimpleManaTank(
                    AveraConstants.INORGANIC_MANA_ID, AveraConstants.QUENCHER_TANK_CAPACITY);
    private final SimpleManaTank organicTank =
            new SimpleManaTank(
                    AveraConstants.ORGANIC_MANA_ID, AveraConstants.QUENCHER_TANK_CAPACITY);

    private double storedEu;
    private QuenchEnchantmentKind targetKind = QuenchEnchantmentKind.ARCANE_STRIKE;
    private int lastTotalTicks = QuencherEngine.COST_LV1.durationTicks();

    public ManaQuencherBlockEntity(BlockPos pos, BlockState state) {
        super(AveraRegistries.MANA_QUENCHER_BE.get(), pos, state, INVENTORY_SIZE);
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        changed |=
                runFluidPullingUpgrades(
                        level, SLOT_UPGRADE_START, UPGRADE_COUNT, inorganicTank, organicTank);
        changed |=
                runItemAutomation(
                        level,
                        SLOT_WEAPON,
                        SLOT_WEAPON,
                        SLOT_UPGRADE_START,
                        UPGRADE_COUNT,
                        ManaQuencherBlockEntity::isEligibleWeapon);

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

        ItemStack weapon = items.get(SLOT_WEAPON);
        boolean eligible = isEligibleWeapon(weapon);
        int arcaneLv =
                eligible
                        ? AveraPlatform.enchantmentLevel(
                                level, weapon, AveraConstants.ARCANE_STRIKE_ID)
                        : 0;
        int decayLv =
                eligible
                        ? AveraPlatform.enchantmentLevel(level, weapon, AveraConstants.DECAY_ID)
                        : 0;
        int selectedLv = targetKind == QuenchEnchantmentKind.ARCANE_STRIKE ? arcaneLv : decayLv;
        int otherLv = targetKind == QuenchEnchantmentKind.ARCANE_STRIKE ? decayLv : arcaneLv;

        var costOpt = QuencherEngine.costForCurrentLevel(selectedLv);
        int effEu = 0;
        int effDuration = 200;
        if (costOpt.isPresent()) {
            var cost = costOpt.get();
            var stats =
                    up.stats(
                            cost.durationTicks(),
                            cost.euPerTick(),
                            AveraConstants.QUENCHER_EU_BUFFER,
                            AveraConstants.QUENCHER_TIER);
            effEu = stats.energyPerTick();
            effDuration = stats.duration();
            lastTotalTicks = effDuration;
        }

        var result =
                engine.tick(
                        eligible,
                        targetKind,
                        selectedLv,
                        otherLv,
                        inorganicTank.amount(),
                        organicTank.amount(),
                        (int) Math.floor(storedEu),
                        effEu,
                        effDuration);

        if (result.euConsumed() > 0) {
            storedEu = Math.max(0.0, storedEu - result.euConsumed());
            changed = true;
        }
        if (result.completed() && result.enchantment() != null) {
            inorganicTank.drain(
                    AveraConstants.INORGANIC_MANA_ID, result.inorganicConsumedMb(), false);
            organicTank.drain(AveraConstants.ORGANIC_MANA_ID, result.organicConsumedMb(), false);
            AveraPlatform.setEnchantmentLevel(
                    level, weapon, result.enchantment().enchantmentId(), result.newLevel());
            changed = true;
        }

        syncLitState(level, state, result.status() == QuencherEngine.Status.RUNNING);
        if (changed) {
            setChanged();
        }
    }

    public static boolean isEligibleWeapon(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && AveraPlatform.hasItemTag(stack, "avera:enchantable/quench_weapon");
    }

    public void toggleTargetKind() {
        targetKind =
                targetKind == QuenchEnchantmentKind.ARCANE_STRIKE
                        ? QuenchEnchantmentKind.DECAY
                        : QuenchEnchantmentKind.ARCANE_STRIKE;
        engine.resetProgress();
        setChanged();
    }

    public int euCapacity() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        AveraConstants.QUENCHER_EU_BUFFER + 10_000L * up.storage());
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
        return tierVoltage(AveraConstants.QUENCHER_TIER + up.transformers());
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(storedEu, euCapacity());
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
        return MachineAccess.connects(this, side) ? AUTOMATED_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_WEAPON) {
            return isEligibleWeapon(stack);
        }
        return slot >= SLOT_UPGRADE_START && isAnySupportedUpgrade(stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_WEAPON
                && MachineAccess.allowsInput(this, side)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (slot != SLOT_WEAPON || !MachineAccess.allowsOutput(this, side) || getLevel() == null) {
            return false;
        }
        return AveraPlatform.enchantmentLevel(getLevel(), stack, targetKind.enchantmentId())
                >= QuencherEngine.MAX_LEVEL;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_quencher");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new ManaQuencherMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        inorganicTank.save(out, "avera_inorg");
        organicTank.save(out, "avera_org");
        out.putDouble("avera_eu", storedEu);
        out.putString("avera_target_kind", targetKind.name());
        out.putInt("avera_progress", engine.getProgressTicks());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        inorganicTank.load(in, "avera_inorg");
        organicTank.load(in, "avera_org");
        storedEu = Math.max(0.0, in.getDouble("avera_eu", 0.0));
        try {
            targetKind =
                    QuenchEnchantmentKind.valueOf(
                            in.getString(
                                    "avera_target_kind",
                                    QuenchEnchantmentKind.ARCANE_STRIKE.name()));
        } catch (IllegalArgumentException ex) {
            targetKind = QuenchEnchantmentKind.ARCANE_STRIKE;
        }
        engine.setProgressTicks(in.getInt("avera_progress", 0));
    }

    public int inorganicMb() {
        return inorganicTank.amount();
    }

    public int organicMb() {
        return organicTank.amount();
    }

    public double storedEu() {
        return storedEu;
    }

    public QuenchEnchantmentKind targetKind() {
        return targetKind;
    }

    public int progressTicks() {
        return engine.getProgressTicks();
    }

    public int totalTicks() {
        return Math.max(1, lastTotalTicks);
    }
}

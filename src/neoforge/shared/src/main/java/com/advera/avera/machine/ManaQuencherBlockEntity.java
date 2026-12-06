package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.common.quench.QuencherEngine;
import com.advera.avera.gui.ManaQuencherMenu;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.advera.avera.platform.EnchantmentEntry;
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
 * Mana Quencher ({@code avera:mana_quencher}): EV Tier 4 (2,048 EU/pkt), 1,000,000 EU buffer, dual
 * 16,000 mB inorganic/organic tanks, 1 weapon slot ({@code #avera:enchantable/quench_weapon}),
 * extensible target enchantment selector backed by {@link QuenchRecipeRegistry} (built-in Arcane
 * Strike &amp; Decay plus any datapack/API recipes), strict sequential progression, and 4 upgrades.
 */
public class ManaQuencherBlockEntity extends AveraMachineBlockEntityBase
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
    private String targetEnchantmentId = AveraConstants.ARCANE_STRIKE_ID;
    private int lastTotalTicks = QuencherEngine.COST_LV1.durationTicks();

    public ManaQuencherBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_QUENCHER_BE.get(), pos, state);
    }

    protected ManaQuencherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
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

        QuenchRecipe recipe = targetRecipe();
        ItemStack weapon = items.get(SLOT_WEAPON);
        boolean eligible = isEligibleWeapon(weapon);
        int selectedLv =
                eligible
                        ? AveraPlatform.enchantmentLevel(level, weapon, recipe.enchantmentId())
                        : 0;
        List<String> existingEnchants =
                eligible
                        ? AveraPlatform.listItemEnchantments(level, weapon).stream()
                                .map(EnchantmentEntry::id)
                                .toList()
                        : List.of();

        var costOpt = recipe.costForCurrentLevel(selectedLv);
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
                engine.tickRecipe(
                        eligible,
                        recipe,
                        selectedLv,
                        existingEnchants,
                        inorganicTank.amount(),
                        organicTank.amount(),
                        (int) Math.floor(storedEu),
                        effEu,
                        effDuration);

        if (result.euConsumed() > 0) {
            storedEu = Math.max(0.0, storedEu - result.euConsumed());
            changed = true;
        }
        if (result.completed() && result.enchantmentId() != null) {
            inorganicTank.drain(
                    AveraConstants.INORGANIC_MANA_ID, result.inorganicConsumedMb(), false);
            organicTank.drain(AveraConstants.ORGANIC_MANA_ID, result.organicConsumedMb(), false);
            AveraPlatform.setEnchantmentLevel(
                    level, weapon, result.enchantmentId(), result.newLevel());
            changed = true;
        }

        syncLitState(level, state, result.status() == QuencherEngine.Status.RUNNING);
        if (changed) {
            setChanged();
        }
    }

    @Override
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        QuenchRecipe recipe = targetRecipe();
        if (AveraConstants.ARCANE_STRIKE_ID.equals(recipe.enchantmentId())) {
            collector.statusLine("gui.avera.quencher.target.arcane_strike");
        } else if (AveraConstants.DECAY_ID.equals(recipe.enchantmentId())) {
            collector.statusLine("gui.avera.quencher.target.decay");
        } else {
            collector.statusLineWithTranslatedArgs(
                    "gui.avera.quencher.target", recipe.displayNameKey());
        }
    }

    public static boolean isEligibleWeapon(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && AveraPlatform.hasItemTag(stack, "avera:enchantable/quench_weapon");
    }

    /** Cycles to the next registered {@link QuenchRecipe} in {@link QuenchRecipeRegistry}. */
    public void toggleTargetKind() {
        var next = QuenchRecipeRegistry.nextAfter(targetEnchantmentId);
        if (next.isPresent()) {
            targetEnchantmentId = next.get().enchantmentId();
            engine.resetProgress();
            setChanged();
        }
    }

    /** Selects a specific registered quench recipe by enchantment registry ID. */
    public void selectTargetEnchantment(String enchantmentId) {
        if (enchantmentId == null || enchantmentId.isBlank()) {
            return;
        }
        if (QuenchRecipeRegistry.findByEnchantmentId(enchantmentId).isPresent()
                && !enchantmentId.equals(targetEnchantmentId)) {
            targetEnchantmentId = enchantmentId;
            engine.resetProgress();
            setChanged();
        }
    }

    public QuenchRecipe targetRecipe() {
        return QuenchRecipeRegistry.findByEnchantmentId(targetEnchantmentId)
                .orElseGet(QuenchRecipeRegistry::defaultRecipe);
    }

    public String targetEnchantmentId() {
        return targetRecipe().enchantmentId();
    }

    public int targetRecipeIndex() {
        int idx = QuenchRecipeRegistry.indexOf(targetEnchantmentId());
        return Math.max(0, idx);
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
        QuenchRecipe recipe = targetRecipe();
        return AveraPlatform.enchantmentLevel(getLevel(), stack, recipe.enchantmentId())
                >= recipe.maxLevel();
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
        out.putString("avera_target_enchant", targetEnchantmentId());
        out.putString("avera_target_kind", targetKind().name());
        out.putInt("avera_progress", engine.getProgressTicks());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        inorganicTank.load(in, "avera_inorg");
        organicTank.load(in, "avera_org");
        storedEu = Math.max(0.0, in.getDouble("avera_eu", 0.0));
        String enchant = in.getString("avera_target_enchant", "");
        if (!enchant.isBlank()) {
            targetEnchantmentId = enchant;
        } else {
            try {
                QuenchEnchantmentKind legacy =
                        QuenchEnchantmentKind.valueOf(
                                in.getString(
                                        "avera_target_kind",
                                        QuenchEnchantmentKind.ARCANE_STRIKE.name()));
                targetEnchantmentId = legacy.enchantmentId();
            } catch (IllegalArgumentException ex) {
                targetEnchantmentId = AveraConstants.ARCANE_STRIKE_ID;
            }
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

    /** Legacy view mapping the active target to {@link QuenchEnchantmentKind}. */
    public QuenchEnchantmentKind targetKind() {
        return targetRecipe().toLegacyKind().orElse(QuenchEnchantmentKind.ARCANE_STRIKE);
    }

    public int progressTicks() {
        return engine.getProgressTicks();
    }

    public int totalTicks() {
        return Math.max(1, lastTotalTicks);
    }
}

package com.advera.avera.machine;

import com.advera.avera.AveraConfig;
import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine.UpgradeQuote;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.alchemy.UpgraderOverrideRegistry;
import com.advera.avera.gui.ManaEnchantmentUpgraderMenu;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.advera.avera.platform.EnchantmentEntry;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
 * Mana Enchantment Upgrader ({@code avera:mana_enchantment_upgrader}): 2,000,000 FE buffer, 16,000
 * mB unstable mana tank, target gear/enchanted book slot, catalyst reagent slot (default lapis dust
 * or per-enchantment {@link UpgraderOverride#catalystTag()}), fluid container slot, 2 upgrade
 * slots, interactive enchantment selection &amp; overcap upgrading (forbidding {@code
 * arcane_strike}, {@code decay}, tag + config forbidden union, overrides, and single-level
 * enchantments).
 */
public class ManaEnchantmentUpgraderBlockEntity extends AveraMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer {

    public static final int SLOT_TARGET = 0;
    public static final int SLOT_LAPIS = 1;
    public static final int SLOT_FLUID_CONTAINER = 2;
    public static final int SLOT_UPGRADE_START = 3;
    public static final int UPGRADE_COUNT = 2;
    public static final int INVENTORY_SIZE = 5;

    private static final int[] AUTOMATED_SLOTS = {SLOT_LAPIS};

    private final EnchantmentUpgraderEngine engine = new EnchantmentUpgraderEngine();
    private final SimpleManaTank unstableTank =
            new SimpleManaTank(
                    AveraConstants.UNSTABLE_MANA_ID, AveraConstants.UPGRADER_TANK_CAPACITY);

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

    private String selectedEnchantId = "";
    private boolean upgradeRequested;
    private int lastTotalTicks = EnchantmentUpgraderEngine.IN_CAP_DURATION_TICKS;

    public ManaEnchantmentUpgraderBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BE.get(), pos, state);
    }

    protected ManaEnchantmentUpgraderBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        demand = 0;
        workCost = 0;
        boolean changed = false;

        changed |= drainSingleContainerSlot(SLOT_FLUID_CONTAINER, unstableTank);
        changed |= runFluidPullingUpgrades(level, SLOT_UPGRADE_START, UPGRADE_COUNT, unstableTank);

        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);

        if (!upgradeRequested || selectedEnchantId == null || selectedEnchantId.isBlank()) {
            engine.resetProgress();
            syncLitState(level, state, false);
            if (changed) setChanged();
            return;
        }

        ItemStack target = items.get(SLOT_TARGET);
        UpgradeQuote quote = computeQuoteFor(level, target, selectedEnchantId);
        if (quote == null || !quote.allowed()) {
            upgradeRequested = false;
            engine.resetProgress();
            syncLitState(level, state, false);
            setChanged();
            return;
        }

        var stats =
                up.stats(
                        quote.durationTicks(),
                        quote.energyPerTick(),
                        AveraConstants.UPGRADER_FE_BUFFER,
                        1);
        demand = quote.energyPerTick();
        workCost = stats.energyPerTick();
        lastTotalTicks = stats.duration();

        ItemStack catalyst = items.get(SLOT_LAPIS);
        int catalystCount =
                matchesCatalyst(catalyst, quote.catalystTag()) ? catalyst.getCount() : 0;

        var result =
                engine.tick(
                        quote,
                        unstableTank.amount(),
                        catalystCount,
                        (int) Math.floor(storedFe),
                        stats.energyPerTick(),
                        stats.duration());

        if (result.feConsumed() > 0) {
            storedFe = Math.max(0L, storedFe - result.feConsumed());
            changed = true;
        }
        if (result.completed()) {
            unstableTank.drain(
                    AveraConstants.UNSTABLE_MANA_ID, result.unstableManaConsumedMb(), false);
            catalyst.shrink(result.lapisDustConsumed());
            AveraPlatform.setEnchantmentLevel(level, target, result.enchantId(), result.newLevel());
            upgradeRequested = false;
            changed = true;
        }

        syncLitState(level, state, result.status() == EnchantmentUpgraderEngine.Status.RUNNING);
        if (changed) {
            setChanged();
        }
    }

    public static boolean isLapisDust(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String id = AveraPlatform.itemId(stack);
        return "mhera:lapis_dust".equals(id) || AveraPlatform.hasItemTag(stack, "c:dusts/lapis");
    }

    /**
     * Checks whether {@code stack} satisfies either default lapis dust or a custom catalyst tag/ID.
     */
    public static boolean matchesCatalyst(ItemStack stack, String catalystTag) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (catalystTag == null || catalystTag.isBlank()) {
            return isLapisDust(stack);
        }
        if (catalystTag.startsWith("#")) {
            return AveraPlatform.hasItemTag(stack, catalystTag);
        }
        return catalystTag.equals(AveraPlatform.itemId(stack));
    }

    public static boolean isAnyAcceptedCatalyst(ItemStack stack) {
        if (isLapisDust(stack)) {
            return true;
        }
        for (UpgraderOverride override : UpgraderOverrideRegistry.all().values()) {
            if (override.hasCustomCatalyst() && matchesCatalyst(stack, override.catalystTag())) {
                return true;
            }
        }
        return false;
    }

    public static UpgradeQuote computeQuoteFor(
            net.minecraft.world.level.Level level, ItemStack target, String enchantId) {
        if (level == null
                || target == null
                || target.isEmpty()
                || enchantId == null
                || enchantId.isBlank()) {
            return null;
        }
        for (EnchantmentEntry entry : AveraPlatform.listItemEnchantments(level, target)) {
            if (entry.id().equals(enchantId)) {
                return quoteEntry(entry);
            }
        }
        return null;
    }

    public static UpgradeQuote quoteEntry(EnchantmentEntry entry) {
        Set<String> extraForbidden = new LinkedHashSet<>(AveraConfig.extraForbiddenEnchantments());
        if (entry.forbiddenByTag()) {
            extraForbidden.add(entry.id());
        }
        return EnchantmentUpgraderEngine.quote(
                entry.id(),
                entry.level(),
                entry.vanillaMaxLevel(),
                extraForbidden,
                AveraConfig.enchantUpgraderMaxOvercap(),
                AveraConfig.enchantUpgraderGlobalHardCap());
    }

    public void selectEnchantment(String enchantId) {
        this.selectedEnchantId = enchantId == null ? "" : enchantId;
        this.upgradeRequested = false;
        engine.resetProgress();
        setChanged();
    }

    public void startUpgrade(String enchantId) {
        if (enchantId != null && !enchantId.isBlank()) {
            this.selectedEnchantId = enchantId;
        }
        if (getLevel() == null) {
            return;
        }
        UpgradeQuote quote = computeQuoteFor(getLevel(), items.get(SLOT_TARGET), selectedEnchantId);
        if (quote != null && quote.allowed()) {
            this.upgradeRequested = true;
            setChanged();
        }
    }

    private int bufferSize() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        AveraConstants.UPGRADER_FE_BUFFER + 40_000L * up.storage());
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
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return demand > 0
                ? AveraConstants.inputRate(demand, up.transformers())
                : AveraConstants.transferRate(AveraConstants.UPGRADER_FE_RATE, up.transformers());
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(storedFe, feCapacity());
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
        return switch (slot) {
            case SLOT_TARGET -> !stack.isEmpty();
            case SLOT_LAPIS -> isAnyAcceptedCatalyst(stack);
            case SLOT_FLUID_CONTAINER ->
                    AveraPlatform.isDrainableContainer(stack, unstableTank::accepts);
            default -> slot >= SLOT_UPGRADE_START && isUpgraderUpgrade(stack);
        };
    }

    public static boolean isUpgraderUpgrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String id = AveraPlatform.itemId(stack);
        return UpgradeIds.OVERCLOCKER.equals(id)
                || UpgradeIds.TRANSFORMER.equals(id)
                || UpgradeIds.ENERGY_STORAGE.equals(id)
                || UpgradeIds.FLUID_PULLING.equals(id);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_LAPIS
                && MachineAccess.allowsInput(this, side)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_enchantment_upgrader");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new ManaEnchantmentUpgraderMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        unstableTank.save(out, "avera_unstable");
        out.putLong("fe", storedFe);
        out.putString("avera_selected_enchant", selectedEnchantId == null ? "" : selectedEnchantId);
        out.putBoolean("avera_upgrade_req", upgradeRequested);
        out.putInt("avera_progress", engine.getProgressTicks());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        unstableTank.load(in, "avera_unstable");
        storedFe = Math.max(0L, in.getLong("fe", 0));
        selectedEnchantId = in.getString("avera_selected_enchant", "");
        upgradeRequested = in.getBoolean("avera_upgrade_req", false);
        engine.setProgressTicks(in.getInt("avera_progress", 0));
    }

    public int unstableMb() {
        return unstableTank.amount();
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

    public boolean isUpgradeRunning() {
        return upgradeRequested;
    }

    public String selectedEnchantId() {
        return selectedEnchantId;
    }
}

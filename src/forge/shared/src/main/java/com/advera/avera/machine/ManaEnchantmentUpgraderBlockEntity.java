package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.bridge.AveraFluidHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine.UpgradeQuote;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.alchemy.UpgraderOverrideRegistry;
import com.advera.avera.config.AveraConfig;
import com.advera.avera.registry.AveraRegistries;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Mana Enchantment Upgrader ({@code avera:mana_enchantment_upgrader}) with a 65,536 FE/t input
 * limit, 2M FE buffer, 16B {@code avera:unstable_mana} tank, supports both enchanted gear and
 * enchanted books, forbids {@code arcane_strike}, {@code decay}, single-level, tag-forbidden
 * ({@code #avera:upgrade_forbidden_enchantments}), config-forbidden, and {@link
 * UpgraderOverrideRegistry}-forbidden enchantments.
 */
public class ManaEnchantmentUpgraderBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_TARGET = 0;
    public static final int SLOT_LAPIS = 1;
    public static final int SLOT_FLUID_CONTAINER = 2;
    public static final int SLOT_UPGRADE_START = 3;
    public static final int UPGRADE_SLOTS = 2;

    private static final int[] AUTOMATED_SLOTS = {SLOT_LAPIS};

    private final EnchantmentUpgraderEngine engine = new EnchantmentUpgraderEngine();
    private final FluidTank unstableTank =
            new FluidTank(
                    AveraConstants.UPGRADER_TANK_CAPACITY,
                    fs -> AveraConstants.UNSTABLE_MANA_ID.equals(AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final IFluidHandler fluidHandler = AveraDualTankHandler.inputOnly(unstableTank);

    private String selectedEnchantId = "";
    private boolean upgradeArmed = false;
    private int currentDuration = EnchantmentUpgraderEngine.IN_CAP_DURATION_TICKS;

    private final ContainerData syncData =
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
                        case 4 -> unstableTank.getFluidAmount();
                        case 5 -> upgradeArmed ? 1 : 0;
                        case 6 -> AveraBaseMachineMenu.packHi(fe);
                        case 7 -> AveraBaseMachineMenu.packHi(cap);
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

    public ManaEnchantmentUpgraderBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BE.get(), pos, state);
    }

    protected ManaEnchantmentUpgraderBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 5);
    }

    public EnchantmentUpgraderEngine engine() {
        return engine;
    }

    public FluidTank unstableTank() {
        return unstableTank;
    }

    public String selectedEnchantId() {
        return selectedEnchantId;
    }

    public boolean isUpgradeArmed() {
        return upgradeArmed;
    }

    public void selectEnchantment(String enchantId) {
        String normalized = enchantId == null ? "" : enchantId;
        if (!Objects.equals(selectedEnchantId, normalized)) {
            selectedEnchantId = normalized;
            upgradeArmed = false;
            engine.resetProgress();
            setChanged();
            syncToClients();
        }
    }

    public void requestStartUpgrade(String enchantId) {
        if (enchantId != null && !enchantId.isBlank()) {
            if (!Objects.equals(selectedEnchantId, enchantId)) {
                selectedEnchantId = enchantId;
                engine.resetProgress();
            }
        }
        UpgradeQuote quote = quoteForSelected();
        if (quote != null && quote.allowed()) {
            upgradeArmed = true;
            setChanged();
            syncToClients();
        }
    }

    /** Returns live quotes for all enchantments present on the target item or enchanted book. */
    public List<UpgradeQuote> inspectTargetQuotes() {
        return buildQuotesForStack(inventory.getStackInSlot(SLOT_TARGET));
    }

    public static List<UpgradeQuote> buildQuotesForStack(ItemStack target) {
        if (target == null || target.isEmpty()) {
            return List.of();
        }
        Map<Enchantment, Integer> enchants = EnchantmentHelper.getEnchantments(target);
        if (enchants.isEmpty()) {
            return List.of();
        }
        Set<String> extraForbidden = new HashSet<>(AveraConfig.extraForbiddenEnchantments());
        int maxOvercap = AveraConfig.enchantUpgraderMaxOvercap();
        int hardCap = AveraConfig.enchantUpgraderGlobalHardCap();
        List<UpgradeQuote> quotes = new ArrayList<>(enchants.size());
        for (Map.Entry<Enchantment, Integer> entry : enchants.entrySet()) {
            Enchantment ench = entry.getKey();
            String id = AveraBridgePlatform.enchantmentId(ench);
            if (AveraBridgePlatform.isEnchantmentForbiddenByTag(ench)) {
                extraForbidden.add(id);
            }
            int cur = entry.getValue();
            int vanillaMax = ench.getMaxLevel();
            quotes.add(
                    EnchantmentUpgraderEngine.quote(
                            id, cur, vanillaMax, extraForbidden, maxOvercap, hardCap));
        }
        return quotes;
    }

    private UpgradeQuote quoteForSelected() {
        if (selectedEnchantId == null || selectedEnchantId.isBlank()) {
            return null;
        }
        for (UpgradeQuote quote : inspectTargetQuotes()) {
            if (selectedEnchantId.equals(quote.enchantId())) {
                return quote;
            }
        }
        return null;
    }

    private static boolean isAcceptedCatalyst(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (AveraBridgePlatform.isLapisDust(stack)) {
            return true;
        }
        for (UpgraderOverride override : UpgraderOverrideRegistry.all().values()) {
            if (override.hasCustomCatalyst()
                    && AveraBridgePlatform.matchesCatalyst(stack, override.catalystTag())) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onInventorySlotChanged(int slot) {
        if (slot == SLOT_TARGET) {
            upgradeArmed = false;
            engine.resetProgress();
            if (quoteForSelected() == null) {
                List<UpgradeQuote> quotes = inspectTargetQuotes();
                selectedEnchantId = quotes.isEmpty() ? "" : quotes.get(0).enchantId();
            }
            syncToClients();
        }
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected int baseRate() {
        return AveraConstants.UPGRADER_FE_RATE;
    }

    @Override
    protected int baseFeCapacity() {
        return AveraConstants.UPGRADER_FE_BUFFER;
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
        if (slot == SLOT_LAPIS) {
            return isAcceptedCatalyst(stack);
        }
        return super.isSlotValid(slot, stack);
    }

    @Override
    protected int[] automatedSlots(@Nullable Direction side) {
        return AUTOMATED_SLOTS;
    }

    @Override
    protected boolean canAutomateInsert(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_LAPIS && isAcceptedCatalyst(stack);
    }

    @Override
    protected @Nullable IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        return fluidHandler;
    }

    @Override
    protected void tickMachine(ServerLevel server) {
        AveraFluidHelper.drainContainerIntoTank(inventory, SLOT_FLUID_CONTAINER, unstableTank);

        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, null, unstableTank);
        }

        if (isRedstoneSuppressed() || !upgradeArmed) {
            setLit(false);
            return;
        }

        UpgradeQuote quote = quoteForSelected();
        if (quote == null || !quote.allowed()) {
            upgradeArmed = false;
            engine.resetProgress();
            setLit(false);
            return;
        }

        ItemStack catalystStack = inventory.getStackInSlot(SLOT_LAPIS);
        int catalystCount =
                AveraBridgePlatform.matchesCatalyst(catalystStack, quote.catalystTag())
                        ? catalystStack.getCount()
                        : 0;

        var installed = installedUpgrades();
        int effectiveFe =
                AveraEnergyHelper.upgradedFePerTick(
                        quote.energyPerTick(), installed.overclockers());
        demand = quote.energyPerTick();
        workCost = effectiveFe;
        int effectiveDuration =
                AveraEnergyHelper.upgradedDuration(quote.durationTicks(), installed.overclockers());
        currentDuration = effectiveDuration;

        EnchantmentUpgraderEngine.TickResult result =
                engine.tick(
                        quote,
                        unstableTank.getFluidAmount(),
                        catalystCount,
                        (int) Math.floor(storedFe),
                        effectiveFe,
                        effectiveDuration);

        if (result.feConsumed() > 0) {
            consumeFe(result.feConsumed());
        }
        if (result.completed()) {
            if (result.unstableManaConsumedMb() > 0) {
                unstableTank.drain(
                        result.unstableManaConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            if (result.lapisDustConsumed() > 0) {
                catalystStack.shrink(result.lapisDustConsumed());
                if (catalystStack.isEmpty()) {
                    inventory.setStackInSlot(SLOT_LAPIS, ItemStack.EMPTY);
                }
            }
            ItemStack target = inventory.getStackInSlot(SLOT_TARGET);
            Enchantment ench = AveraBridgePlatform.findEnchantment(result.enchantId());
            if (!target.isEmpty() && ench != null) {
                Map<Enchantment, Integer> map =
                        new LinkedHashMap<>(EnchantmentHelper.getEnchantments(target));
                map.put(ench, result.newLevel());
                EnchantmentHelper.setEnchantments(map, target);
            }
            upgradeArmed = false;
            setChanged();
            syncToClients();
        }
        setLit(result.status() == EnchantmentUpgraderEngine.Status.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("UnstableTank", unstableTank.writeToNBT(new CompoundTag()));
        tag.putInt("Progress", engine.getProgressTicks());
        tag.putString("SelectedEnchant", selectedEnchantId == null ? "" : selectedEnchantId);
        tag.putBoolean("UpgradeArmed", upgradeArmed);
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        if (tag.contains("UnstableTank")) {
            unstableTank.readFromNBT(tag.getCompound("UnstableTank"));
        }
        engine.setProgressTicks(tag.getInt("Progress"));
        selectedEnchantId = tag.getString("SelectedEnchant");
        upgradeArmed = tag.getBoolean("UpgradeArmed");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_enchantment_upgrader");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new ManaEnchantmentUpgraderMenu(id, playerInv, this, syncData);
    }
}

package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.config.AveraConfig;
import com.advera.avera.data.AveraCatalogManager;
import com.advera.avera.item.MoldItem;
import com.advera.avera.registry.AveraRegistries;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Mold Press ({@code avera:mold_press}) BlockEntity: 64k FE, consumable + template -> sanitized
 * {@code MoldBlueprint} stripping ALL enchantments/NBT while NEVER consuming the original template
 * item. Supports custom consumables, FE/t, and durations per {@link MoldRule}.
 */
public class MoldPressBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_CLAY = 0;
    public static final int SLOT_TEMPLATE = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int SLOT_UPGRADE_START = 3;
    public static final int UPGRADE_SLOTS = 4;

    private static final int[] AUTOMATED_SLOTS = {SLOT_CLAY, SLOT_OUTPUT};

    private final MoldPressEngine engine = new MoldPressEngine();
    private int currentDuration = MoldPressEngine.DEFAULT_DURATION_TICKS;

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
                        case 4 -> AveraBaseMachineMenu.packHi(fe);
                        case 5 -> AveraBaseMachineMenu.packHi(cap);
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 6;
                }
            };

    public MoldPressBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MOLD_PRESS_BE.get(), pos, state);
    }

    protected MoldPressBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 7);
    }

    public MoldPressEngine engine() {
        return engine;
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected int baseRate() {
        return AveraConstants.MOLD_PRESS_FE_RATE;
    }

    @Override
    protected int baseFeCapacity() {
        return AveraConstants.MOLD_PRESS_FE_BUFFER;
    }

    @Override
    protected int upgradeSlotStart() {
        return SLOT_UPGRADE_START;
    }

    @Override
    protected int upgradeSlotCount() {
        return UPGRADE_SLOTS;
    }

    private static boolean isAcceptedConsumable(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.CLAY_BALL)) {
            return true;
        }
        String id = AveraBridgePlatform.itemId(stack);
        if (id.isEmpty()) {
            return false;
        }
        for (MoldRule rule : AveraCatalogManager.catalog().moldRules().values()) {
            if (id.equals(rule.effectiveConsumableItemId())) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean isSlotValid(int slot, ItemStack stack) {
        if (slot == SLOT_CLAY) {
            return isAcceptedConsumable(stack);
        }
        if (slot == SLOT_TEMPLATE) {
            return !stack.isEmpty() && !(stack.getItem() instanceof MoldItem);
        }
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
    protected boolean canAutomateInsert(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_CLAY && isAcceptedConsumable(stack);
    }

    @Override
    protected boolean canAutomateExtract(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_OUTPUT;
    }

    @Override
    protected void tickMachine(ServerLevel server) {
        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runItemUpgrades(
                    server,
                    worldPosition,
                    inventory,
                    new int[] {SLOT_CLAY},
                    new int[] {SLOT_OUTPUT},
                    upgrades);
        }

        if (isRedstoneSuppressed()) {
            setLit(false);
            return;
        }

        ItemStack clayStack = inventory.getStackInSlot(SLOT_CLAY);
        ItemStack templateStack = inventory.getStackInSlot(SLOT_TEMPLATE);
        ItemStack outputStack = inventory.getStackInSlot(SLOT_OUTPUT);

        String consumableId = clayStack.isEmpty() ? "" : AveraBridgePlatform.itemId(clayStack);
        int consumableCount = clayStack.isEmpty() ? 0 : clayStack.getCount();
        String targetId = AveraBridgePlatform.itemId(templateStack);
        Set<String> extraBlacklist =
                !templateStack.isEmpty() && templateStack.is(AveraBridgePlatform.MOLD_BLACKLIST_TAG)
                        ? Set.of(targetId)
                        : Set.of();

        MoldPressEngine.ValidationResult validation =
                MoldPressEngine.validate(
                        targetId,
                        consumableId,
                        consumableCount,
                        AveraCatalogManager.catalog().moldRules(),
                        extraBlacklist,
                        AveraConfig.enableDragonEggReplication());

        MoldRule rule = validation.rule();
        int baseFe =
                rule != null && rule.fePerTick() > 0
                        ? rule.fePerTick()
                        : MoldPressEngine.DEFAULT_FE_PER_TICK;
        int baseDuration =
                rule != null && rule.durationTicks() > 0
                        ? rule.durationTicks()
                        : MoldPressEngine.DEFAULT_DURATION_TICKS;

        var installed = installedUpgrades();
        int effectiveFe = AveraEnergyHelper.upgradedFePerTick(baseFe, installed.overclockers());
        demand = baseFe;
        workCost = effectiveFe;
        int effectiveDuration =
                AveraEnergyHelper.upgradedDuration(baseDuration, installed.overclockers());
        currentDuration = effectiveDuration;

        MoldPressEngine.TickResult result =
                engine.tick(
                        validation,
                        outputStack.isEmpty(),
                        (int) Math.floor(storedFe),
                        effectiveFe,
                        effectiveDuration);

        if (result.feConsumed() > 0) {
            consumeFe(result.feConsumed());
        }
        if (result.completed() && result.producedBlueprint() != null) {
            // Strictly consume ONLY consumable items; NEVER consume templateStack!
            clayStack.shrink(result.clayConsumed());
            if (clayStack.isEmpty()) {
                inventory.setStackInSlot(SLOT_CLAY, ItemStack.EMPTY);
            }
            ItemStack cleanMold = MoldItem.createStack(result.producedBlueprint());
            inventory.setStackInSlot(SLOT_OUTPUT, cleanMold);
            setChanged();
        }
        setLit(result.status() == MoldPressEngine.Status.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.putInt("Progress", engine.getProgressTicks());
        if (engine.getActiveTargetItemId() != null) {
            tag.putString("ActiveTarget", engine.getActiveTargetItemId());
        }
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        engine.setProgressTicks(tag.getInt("Progress"));
        engine.setActiveTargetItemId(
                tag.contains("ActiveTarget") ? tag.getString("ActiveTarget") : null);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mold_press");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new MoldPressMenu(id, playerInv, this, syncData);
    }
}

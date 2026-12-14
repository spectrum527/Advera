package com.advera.avera.machine;

import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.quench.QuenchCost;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.common.quench.QuencherEngine;
import com.advera.avera.registry.AveraRegistries;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
 * Mana Quencher ({@code avera:mana_quencher}) BlockEntity: 4M FE buffer, dual 16B tanks, extensible
 * sequential quenching backed by {@link QuenchRecipeRegistry} (built-in Arcane Strike &amp; Decay
 * plus any datapack/API recipes).
 */
public class ManaQuencherBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_WEAPON = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 4;

    private static final int[] AUTOMATED_SLOTS = {SLOT_WEAPON};

    private final QuencherEngine engine = new QuencherEngine();
    private String targetEnchantmentId = AveraConstants.ARCANE_STRIKE_ID;
    private int currentDuration = QuencherEngine.COST_LV1.durationTicks();

    private final FluidTank inorganicTank =
            new FluidTank(
                    AveraConstants.QUENCHER_TANK_CAPACITY,
                    fs ->
                            AveraConstants.INORGANIC_MANA_ID.equals(
                                    AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final FluidTank organicTank =
            new FluidTank(
                    AveraConstants.QUENCHER_TANK_CAPACITY,
                    fs -> AveraConstants.ORGANIC_MANA_ID.equals(AveraBridgePlatform.fluidId(fs))) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final AveraDualTankHandler fluidHandler =
            new AveraDualTankHandler(inorganicTank, organicTank, true, false);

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
                        case 4 -> inorganicTank.getFluidAmount();
                        case 5 -> organicTank.getFluidAmount();
                        case 6 -> targetKind().ordinal();
                        case 7 -> AveraBaseMachineMenu.packHi(fe);
                        case 8 -> AveraBaseMachineMenu.packHi(cap);
                        case 9 -> targetRecipeIndex();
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

    public ManaQuencherBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_QUENCHER_BE.get(), pos, state);
    }

    protected ManaQuencherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 5);
    }

    public QuencherEngine engine() {
        return engine;
    }

    public FluidTank inorganicTank() {
        return inorganicTank;
    }

    public FluidTank organicTank() {
        return organicTank;
    }

    public QuenchRecipe targetRecipe() {
        Optional<QuenchRecipe> found =
                QuenchRecipeRegistry.findByEnchantmentId(targetEnchantmentId);
        if (found.isPresent()) {
            return found.get();
        }
        List<QuenchRecipe> all = QuenchRecipeRegistry.all();
        if (!all.isEmpty()) {
            targetEnchantmentId = all.get(0).enchantmentId();
            return all.get(0);
        }
        return QuenchRecipeRegistry.BUILTIN_ARCANE_STRIKE;
    }

    public int targetRecipeIndex() {
        String id = targetRecipe().enchantmentId();
        List<QuenchRecipe> all = QuenchRecipeRegistry.all();
        for (int i = 0; i < all.size(); i++) {
            if (id.equals(all.get(i).enchantmentId())) {
                return i;
            }
        }
        return 0;
    }

    public String targetEnchantmentId() {
        return targetRecipe().enchantmentId();
    }

    public QuenchEnchantmentKind targetKind() {
        return targetRecipe().toLegacyKind().orElse(QuenchEnchantmentKind.ARCANE_STRIKE);
    }

    public void toggleTargetKind() {
        cycleTargetRecipe();
    }

    public void cycleTargetRecipe() {
        Optional<QuenchRecipe> nextOpt = QuenchRecipeRegistry.nextAfter(targetEnchantmentId);
        if (nextOpt.isPresent()
                && !Objects.equals(targetEnchantmentId, nextOpt.get().enchantmentId())) {
            targetEnchantmentId = nextOpt.get().enchantmentId();
            engine.resetProgress();
            setChanged();
            syncToClients();
        }
    }

    public void selectTargetEnchantment(String enchantId) {
        if (enchantId == null || enchantId.isBlank()) {
            return;
        }
        Optional<QuenchRecipe> found = QuenchRecipeRegistry.findByEnchantmentId(enchantId);
        if (found.isPresent()
                && !Objects.equals(targetEnchantmentId, found.get().enchantmentId())) {
            targetEnchantmentId = found.get().enchantmentId();
            engine.resetProgress();
            setChanged();
            syncToClients();
        }
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected int baseRate() {
        return AveraConstants.QUENCHER_FE_RATE;
    }

    @Override
    protected int baseFeCapacity() {
        return AveraConstants.QUENCHER_FE_BUFFER;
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
        if (slot == SLOT_WEAPON) {
            return stack.is(AveraBridgePlatform.QUENCH_WEAPON_TAG);
        }
        return super.isSlotValid(slot, stack);
    }

    @Override
    protected int[] automatedSlots(@Nullable Direction side) {
        return AUTOMATED_SLOTS;
    }

    @Override
    protected boolean canAutomateInsert(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_WEAPON && stack.is(AveraBridgePlatform.QUENCH_WEAPON_TAG);
    }

    @Override
    protected boolean canAutomateExtract(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot != SLOT_WEAPON || stack.isEmpty()) {
            return false;
        }
        QuenchRecipe recipe = targetRecipe();
        Enchantment targetEnchant = AveraBridgePlatform.findEnchantment(recipe.enchantmentId());
        if (targetEnchant == null) {
            return false;
        }
        return EnchantmentHelper.getItemEnchantmentLevel(targetEnchant, stack) >= recipe.maxLevel();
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
                    server, worldPosition, inventory, new int[] {SLOT_WEAPON}, null, upgrades);
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, null, fluidHandler);
        }

        if (isRedstoneSuppressed()) {
            setLit(false);
            return;
        }

        QuenchRecipe recipe = targetRecipe();
        Enchantment targetEnchant = AveraBridgePlatform.findEnchantment(recipe.enchantmentId());
        ItemStack weapon = inventory.getStackInSlot(SLOT_WEAPON);
        boolean eligible =
                !weapon.isEmpty()
                        && weapon.is(AveraBridgePlatform.QUENCH_WEAPON_TAG)
                        && targetEnchant != null;
        int currentSelected =
                eligible ? EnchantmentHelper.getItemEnchantmentLevel(targetEnchant, weapon) : 0;
        List<String> existingEnchants =
                eligible
                        ? EnchantmentHelper.getEnchantments(weapon).keySet().stream()
                                .map(AveraBridgePlatform::enchantmentId)
                                .filter(id -> !id.isEmpty())
                                .toList()
                        : List.of();

        Optional<QuenchCost> costOpt = recipe.costForCurrentLevel(currentSelected);
        int effectiveFe = 0;
        int effectiveDuration = QuencherEngine.COST_LV1.durationTicks();
        if (costOpt.isPresent()) {
            QuenchCost cost = costOpt.get();
            var installed = installedUpgrades();
            effectiveFe =
                    AveraEnergyHelper.upgradedFePerTick(cost.fePerTick(), installed.overclockers());
            demand = cost.fePerTick();
            workCost = effectiveFe;
            effectiveDuration =
                    AveraEnergyHelper.upgradedDuration(
                            cost.durationTicks(), installed.overclockers());
            currentDuration = effectiveDuration;
        }

        QuencherEngine.RecipeTickResult result =
                engine.tickRecipe(
                        eligible,
                        recipe,
                        currentSelected,
                        existingEnchants,
                        inorganicTank.getFluidAmount(),
                        organicTank.getFluidAmount(),
                        (int) Math.floor(storedFe),
                        effectiveFe,
                        effectiveDuration);

        if (result.feConsumed() > 0) {
            consumeFe(result.feConsumed());
        }
        if (result.completed() && eligible && targetEnchant != null) {
            if (result.inorganicConsumedMb() > 0) {
                inorganicTank.drain(
                        result.inorganicConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            if (result.organicConsumedMb() > 0) {
                organicTank.drain(result.organicConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            Map<Enchantment, Integer> map =
                    new LinkedHashMap<>(EnchantmentHelper.getEnchantments(weapon));
            map.put(targetEnchant, result.newLevel());
            EnchantmentHelper.setEnchantments(map, weapon);
            setChanged();
        }
        setLit(result.status() == QuencherEngine.Status.RUNNING);
    }

    @Override
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        QuenchRecipe recipe = targetRecipe();
        collector.statusLineWithTranslatedArgs(
                "gui.avera.quencher.target", recipe.displayNameKey());
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("Progress", engine.getProgressTicks());
        tag.putInt("TargetKind", targetKind().ordinal());
        tag.putString("TargetEnchant", targetEnchantmentId());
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
        if (tag.contains("TargetEnchant") && !tag.getString("TargetEnchant").isBlank()) {
            targetEnchantmentId = tag.getString("TargetEnchant");
        } else {
            int tk = tag.getInt("TargetKind");
            QuenchEnchantmentKind[] values = QuenchEnchantmentKind.values();
            QuenchEnchantmentKind kind =
                    tk >= 0 && tk < values.length
                            ? values[tk]
                            : QuenchEnchantmentKind.ARCANE_STRIKE;
            targetEnchantmentId = kind.enchantmentId();
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_quencher");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new ManaQuencherMenu(id, playerInv, this, syncData);
    }
}

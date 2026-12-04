package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.quench.QuenchCost;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.QuencherEngine;
import com.advera.avera.registry.AveraRegistries;
import java.util.LinkedHashMap;
import java.util.Map;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Mana Quencher ({@code avera:mana_quencher}) BlockEntity: EV 2048 EU/pkt, 1M EU buffer, dual 16B
 * tanks, strict 0->1->2->3 sequential quenching for Arcane Strike & Decay with full coexistence.
 */
public final class ManaQuencherBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int SLOT_WEAPON = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int UPGRADE_SLOTS = 4;

    private final QuencherEngine engine = new QuencherEngine();
    private QuenchEnchantmentKind targetKind = QuenchEnchantmentKind.ARCANE_STRIKE;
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
                    int eu = (int) Math.min(Integer.MAX_VALUE, Math.floor(storedEu));
                    int cap = (int) Math.min(Integer.MAX_VALUE, Math.floor(euCapacity()));
                    return switch (index) {
                        case 0 -> engine.getProgressTicks();
                        case 1 -> Math.max(1, currentDuration);
                        case 2 -> AveraBaseMachineMenu.packLo(eu);
                        case 3 -> AveraBaseMachineMenu.packLo(cap);
                        case 4 -> inorganicTank.getFluidAmount();
                        case 5 -> organicTank.getFluidAmount();
                        case 6 -> targetKind.ordinal();
                        case 7 -> AveraBaseMachineMenu.packHi(eu);
                        case 8 -> AveraBaseMachineMenu.packHi(cap);
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 9;
                }
            };

    public ManaQuencherBlockEntity(BlockPos pos, BlockState state) {
        super(AveraRegistries.MANA_QUENCHER_BE.get(), pos, state, 5);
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

    public QuenchEnchantmentKind targetKind() {
        return targetKind;
    }

    public void toggleTargetKind() {
        targetKind =
                targetKind == QuenchEnchantmentKind.ARCANE_STRIKE
                        ? QuenchEnchantmentKind.DECAY
                        : QuenchEnchantmentKind.ARCANE_STRIKE;
        engine.resetProgress();
        setChanged();
        syncToClients();
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected int baseTier() {
        return AveraConstants.QUENCHER_TIER;
    }

    @Override
    protected int baseEuCapacity() {
        return AveraConstants.QUENCHER_EU_BUFFER;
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

        ItemStack weapon = inventory.getStackInSlot(SLOT_WEAPON);
        boolean eligible = !weapon.isEmpty() && weapon.is(AveraBridgePlatform.QUENCH_WEAPON_TAG);
        int arcaneLv =
                eligible
                        ? EnchantmentHelper.getItemEnchantmentLevel(
                                AveraRegistries.ARCANE_STRIKE.get(), weapon)
                        : 0;
        int decayLv =
                eligible
                        ? EnchantmentHelper.getItemEnchantmentLevel(
                                AveraRegistries.DECAY.get(), weapon)
                        : 0;
        int currentSelected =
                targetKind == QuenchEnchantmentKind.ARCANE_STRIKE ? arcaneLv : decayLv;
        int currentOther = targetKind == QuenchEnchantmentKind.ARCANE_STRIKE ? decayLv : arcaneLv;

        Optional<QuenchCost> costOpt = QuencherEngine.costForCurrentLevel(currentSelected);
        int effectiveEu = 0;
        int effectiveDuration = QuencherEngine.COST_LV1.durationTicks();
        if (costOpt.isPresent()) {
            QuenchCost cost = costOpt.get();
            var installed = installedUpgrades();
            effectiveEu =
                    AveraEnergyHelper.upgradedEuPerTick(cost.euPerTick(), installed.overclockers());
            effectiveDuration =
                    AveraEnergyHelper.upgradedDuration(
                            cost.durationTicks(), installed.overclockers());
            currentDuration = effectiveDuration;
        }

        QuencherEngine.TickResult result =
                engine.tick(
                        eligible,
                        targetKind,
                        currentSelected,
                        currentOther,
                        inorganicTank.getFluidAmount(),
                        organicTank.getFluidAmount(),
                        (int) Math.floor(storedEu),
                        effectiveEu,
                        effectiveDuration);

        if (result.euConsumed() > 0) {
            consumeEu(result.euConsumed());
        }
        if (result.completed() && eligible) {
            if (result.inorganicConsumedMb() > 0) {
                inorganicTank.drain(
                        result.inorganicConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            if (result.organicConsumedMb() > 0) {
                organicTank.drain(result.organicConsumedMb(), IFluidHandler.FluidAction.EXECUTE);
            }
            Enchantment ench =
                    result.enchantment() == QuenchEnchantmentKind.ARCANE_STRIKE
                            ? AveraRegistries.ARCANE_STRIKE.get()
                            : AveraRegistries.DECAY.get();
            Map<Enchantment, Integer> map =
                    new LinkedHashMap<>(EnchantmentHelper.getEnchantments(weapon));
            map.put(ench, result.newLevel());
            EnchantmentHelper.setEnchantments(map, weapon);
            setChanged();
        }
        setLit(result.status() == QuencherEngine.Status.RUNNING);
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("Progress", engine.getProgressTicks());
        tag.putInt("TargetKind", targetKind.ordinal());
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
        int tk = tag.getInt("TargetKind");
        QuenchEnchantmentKind[] values = QuenchEnchantmentKind.values();
        targetKind =
                tk >= 0 && tk < values.length ? values[tk] : QuenchEnchantmentKind.ARCANE_STRIKE;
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

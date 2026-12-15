package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaFuelUpdate;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.network.FuelSync;
import com.advera.avera.platform.AveraMenuBase;
import com.advera.avera.platform.AveraPlatform;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Menu for {@code avera:mana_fluid_generator} aligned with gui_coordinates.json. */
public final class ManaFluidGeneratorMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 11;
    private final Container container;
    private final ContainerData data;

    private final net.minecraft.world.entity.player.Player viewer;
    private ManaGeneratorFuel displayed;

    public ManaFluidGeneratorMenu(
            int containerId, Inventory playerInv, ManaFluidGeneratorBlockEntity be) {
        this(
                containerId,
                playerInv,
                be,
                new ContainerData() {
                    @Override
                    public int get(int i) {
                        int fe = (int) Math.floor(be.storedFe());
                        int cap = Math.toIntExact(be.feCapacity());
                        return switch (i) {
                            case 0 -> be.inorganicMb();
                            case 1 -> be.organicMb();
                            case 2 -> AveraGuiHelper.getLo(fe);
                            case 3 -> AveraGuiHelper.getHi(fe);
                            case 4 -> AveraGuiHelper.getLo(cap);
                            case 5 -> AveraGuiHelper.getHi(cap);
                            case 6 -> be.activeMode().ordinal();
                            case 7 -> be.lastOutputFePerTick();
                            case 8 -> AveraPlatform.fluidRegistryId(be.tank0FluidId());
                            case 9 -> AveraPlatform.fluidRegistryId(be.tank1FluidId());
                            case 10 -> be.activeFuelIndex() + 1;
                            default -> 0;
                        };
                    }

                    @Override
                    public void set(int i, int value) {}

                    @Override
                    public int getCount() {
                        return DATA_COUNT;
                    }
                });
    }

    public static ManaFluidGeneratorMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos)
                                instanceof ManaFluidGeneratorBlockEntity be
                        ? be
                        : new SimpleContainer(ManaFluidGeneratorBlockEntity.INVENTORY_SIZE);
        return new ManaFluidGeneratorMenu(
                containerId, playerInv, container, new SimpleContainerData(DATA_COUNT));
    }

    private ManaFluidGeneratorMenu(
            int containerId, Inventory playerInv, Container container, ContainerData data) {
        super(AveraRegistries.MANA_FLUID_GENERATOR_MENU.get(), containerId);
        this.container = container;
        this.data = data;
        viewer = playerInv.player;

        addSlot(new AveraGuiHelper.ValidatedSlot(container, 0, 119, 43));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 1, 147, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 2, 147, 45));
        AveraGuiHelper.addPlayerInventorySlots(this::addSlot, playerInv, 8, 84, 8, 142);
        addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return AveraGuiHelper.quickMove(
                this,
                player,
                index,
                ManaFluidGeneratorBlockEntity.INVENTORY_SIZE,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
    }

    public int inorganicMb() {
        return data.get(0);
    }

    public int organicMb() {
        return data.get(1);
    }

    public String tank0FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(8));
        return resolved.isEmpty() ? AveraConstants.INORGANIC_MANA_ID : resolved;
    }

    public String tank1FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(9));
        return resolved.isEmpty() ? AveraConstants.ORGANIC_MANA_ID : resolved;
    }

    public int storedFe() {
        return AveraGuiHelper.unpackInt(data, 2, 3);
    }

    public int feCapacity() {
        return Math.max(1, AveraGuiHelper.unpackInt(data, 4, 5));
    }

    public ManaGeneratorMode mode() {
        int idx = data.get(6);
        var values = ManaGeneratorMode.values();
        return idx >= 0 && idx < values.length ? values[idx] : ManaGeneratorMode.IDLE;
    }

    /** Send only the active recipe when it changes, including replacements under the same ID. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && player.containerMenu == this) {
            var current = activeFuel().orElse(null);
            if (!java.util.Objects.equals(displayed, current)) {
                displayed = current;
                FuelSync.send(player, new ManaFuelUpdate(containerId, current));
            }
        }
    }

    /** Ignore a delayed update for a different menu. */
    public void receiveFuel(ManaFuelUpdate update) {
        if (update.menuId() == containerId && !(viewer instanceof ServerPlayer))
            displayed = update.fuel();
    }

    public Optional<ManaGeneratorFuel> activeFuel() {
        if (viewer instanceof ServerPlayer && container instanceof ManaFluidGeneratorBlockEntity be)
            return ManaFuelRegistry.findById(be.activeFuelId());
        return Optional.ofNullable(displayed);
    }

    public int outputFePerTick() {
        return data.get(7);
    }
}

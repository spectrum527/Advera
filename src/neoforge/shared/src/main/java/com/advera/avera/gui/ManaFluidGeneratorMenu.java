package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.platform.AveraMenuBase;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Menu for {@code avera:mana_fluid_generator} aligned with gui_coordinates.json. */
public final class ManaFluidGeneratorMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 8;
    private final Container container;
    private final ContainerData data;

    public ManaFluidGeneratorMenu(
            int containerId, Inventory playerInv, ManaFluidGeneratorBlockEntity be) {
        this(
                containerId,
                playerInv,
                be,
                new ContainerData() {
                    @Override
                    public int get(int i) {
                        int eu = (int) Math.floor(be.storedEu());
                        int cap = be.euCapacity();
                        return switch (i) {
                            case 0 -> be.inorganicMb();
                            case 1 -> be.organicMb();
                            case 2 -> AveraGuiHelper.getLo(eu);
                            case 3 -> AveraGuiHelper.getHi(eu);
                            case 4 -> AveraGuiHelper.getLo(cap);
                            case 5 -> AveraGuiHelper.getHi(cap);
                            case 6 -> be.activeMode().ordinal();
                            case 7 -> be.lastOutputEuPerTick();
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
        if (playerInv.player.level().getBlockEntity(pos)
                instanceof ManaFluidGeneratorBlockEntity be) {
            return new ManaFluidGeneratorMenu(containerId, playerInv, be);
        }
        return new ManaFluidGeneratorMenu(
                containerId,
                playerInv,
                new SimpleContainer(ManaFluidGeneratorBlockEntity.INVENTORY_SIZE),
                new SimpleContainerData(DATA_COUNT));
    }

    private ManaFluidGeneratorMenu(
            int containerId, Inventory playerInv, Container container, ContainerData data) {
        super(AveraRegistries.MANA_FLUID_GENERATOR_MENU.get(), containerId);
        this.container = container;
        this.data = data;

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

    public int storedEu() {
        return AveraGuiHelper.unpackInt(data, 2, 3);
    }

    public int euCapacity() {
        return Math.max(1, AveraGuiHelper.unpackInt(data, 4, 5));
    }

    public ManaGeneratorMode mode() {
        int idx = data.get(6);
        var values = ManaGeneratorMode.values();
        return idx >= 0 && idx < values.length ? values[idx] : ManaGeneratorMode.IDLE;
    }

    public int outputEuPerTick() {
        return data.get(7);
    }
}

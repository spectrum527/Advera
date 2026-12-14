package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.machine.MoldPressBlockEntity;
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

/** Menu for {@code avera:mold_press} aligned with gui_coordinates.json. */
public final class MoldPressMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 6;
    private final Container container;
    private final ContainerData data;

    public MoldPressMenu(int containerId, Inventory playerInv, MoldPressBlockEntity be) {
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
                            case 0 -> AveraGuiHelper.getLo(fe);
                            case 1 -> AveraGuiHelper.getHi(fe);
                            case 2 -> AveraGuiHelper.getLo(cap);
                            case 3 -> AveraGuiHelper.getHi(cap);
                            case 4 -> be.progressTicks();
                            case 5 -> be.totalTicks();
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

    public static MoldPressMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos) instanceof MoldPressBlockEntity be
                        ? be
                        : new SimpleContainer(MoldPressBlockEntity.INVENTORY_SIZE);
        return new MoldPressMenu(
                containerId, playerInv, container, new SimpleContainerData(DATA_COUNT));
    }

    private MoldPressMenu(
            int containerId, Inventory playerInv, Container container, ContainerData data) {
        super(AveraRegistries.MOLD_PRESS_MENU.get(), containerId);
        this.container = container;
        this.data = data;

        addSlot(new AveraGuiHelper.ValidatedSlot(container, 0, 35, 23));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 1, 35, 51));
        addSlot(new AveraGuiHelper.OutputSlot(container, 2, 99, 38));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 3, 133, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 4, 151, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 5, 133, 43));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 6, 151, 43));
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
                MoldPressBlockEntity.INVENTORY_SIZE,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
    }

    public int storedFe() {
        return AveraGuiHelper.unpackInt(data, 0, 1);
    }

    public int feCapacity() {
        return Math.max(1, AveraGuiHelper.unpackInt(data, 2, 3));
    }

    public int progressTicks() {
        return data.get(4);
    }

    public int totalTicks() {
        return Math.max(1, data.get(5));
    }
}

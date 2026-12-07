package com.advera.avera.machine;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

/** Base {@link AbstractContainerMenu} for all 10 Advera machine menus. */
public abstract class AveraBaseMachineMenu<T extends AveraBaseMachineBlockEntity>
        extends AbstractContainerMenu {

    protected final T blockEntity;
    protected final ContainerData data;
    private final int machineSlotCount;

    protected AveraBaseMachineMenu(
            MenuType<?> type,
            int containerId,
            Inventory playerInventory,
            T blockEntity,
            ContainerData data,
            int machineSlotCount,
            int playerInvX,
            int playerInvY,
            int hotbarY) {
        super(type, containerId);
        this.blockEntity = blockEntity;
        this.data = data;
        this.machineSlotCount = machineSlotCount;
        addMachineSlots();
        addPlayerSlots(playerInventory, playerInvX, playerInvY, hotbarY);
        if (data != null && data.getCount() > 0) {
            addDataSlots(data);
        }
    }

    protected abstract void addMachineSlots();

    public T blockEntity() {
        return blockEntity;
    }

    public ContainerData data() {
        return data;
    }

    public static int packLo(int value) {
        return value & 0xFFFF;
    }

    public static int packHi(int value) {
        return (value >>> 16) & 0xFFFF;
    }

    public static int unpackInt(ContainerData data, int loIndex, int hiIndex) {
        return (data.get(loIndex) & 0xFFFF) | ((data.get(hiIndex) & 0xFFFF) << 16);
    }

    protected void addPlayerSlots(Inventory inv, int startX, int startY, int hotbarY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, startX + col * 18, startY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, startX + col * 18, hotbarY));
        }
    }

    protected Slot outputSlot(IItemHandler handler, int index, int x, int y) {
        return new SlotItemHandler(handler, index, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity != null && blockEntity.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();
        if (index < machineSlotCount) {
            if (!moveItemStackTo(source, machineSlotCount, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(source, 0, machineSlotCount, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (source.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, source);
        return copy;
    }
}

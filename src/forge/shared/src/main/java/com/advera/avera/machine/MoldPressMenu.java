package com.advera.avera.machine;

import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link MoldPressBlockEntity}, matching {@code gui_coordinates.json}. */
public final class MoldPressMenu extends AveraBaseMachineMenu<MoldPressBlockEntity> {

    public MoldPressMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (MoldPressBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(6));
    }

    public MoldPressMenu(int id, Inventory playerInv, MoldPressBlockEntity be, ContainerData data) {
        super(AveraRegistries.MOLD_PRESS_MENU.get(), id, playerInv, be, data, 7, 8, 84, 142);
    }

    @Override
    protected void addMachineSlots() {
        var inv = blockEntity.inventory();
        addSlot(new SlotItemHandler(inv, MoldPressBlockEntity.SLOT_CLAY, 35, 23));
        addSlot(new SlotItemHandler(inv, MoldPressBlockEntity.SLOT_TEMPLATE, 35, 51));
        addSlot(outputSlot(inv, MoldPressBlockEntity.SLOT_OUTPUT, 99, 38));
        addSlot(new SlotItemHandler(inv, 3, 133, 25));
        addSlot(new SlotItemHandler(inv, 4, 151, 25));
        addSlot(new SlotItemHandler(inv, 5, 133, 43));
        addSlot(new SlotItemHandler(inv, 6, 151, 43));
    }

    public int progress() {
        return data.get(0);
    }

    public int maxProgress() {
        return Math.max(1, data.get(1));
    }

    public int storedEu() {
        return unpackInt(data, 2, 4);
    }

    public int maxEu() {
        return Math.max(1, unpackInt(data, 3, 5));
    }
}

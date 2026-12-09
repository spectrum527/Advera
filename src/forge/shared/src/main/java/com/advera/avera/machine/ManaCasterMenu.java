package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link ManaCasterBlockEntity}, matching {@code gui_coordinates.json}. */
public final class ManaCasterMenu extends AveraBaseMachineMenu<ManaCasterBlockEntity> {

    public ManaCasterMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (ManaCasterBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(10));
    }

    public ManaCasterMenu(
            int id, Inventory playerInv, ManaCasterBlockEntity be, ContainerData data) {
        super(AveraRegistries.MANA_CASTER_MENU.get(), id, playerInv, be, data, 9, 8, 84, 142);
    }

    @Override
    protected void addMachineSlots() {
        var inv = blockEntity.inventory();
        addSlot(new SlotItemHandler(inv, 0, 63, 21));
        addSlot(new SlotItemHandler(inv, 1, 63, 55));
        addSlot(new SlotItemHandler(inv, 2, 81, 55));
        addSlot(new SlotItemHandler(inv, 3, 99, 55));
        addSlot(outputSlot(inv, 4, 113, 21));
        addSlot(new SlotItemHandler(inv, 5, 135, 25));
        addSlot(new SlotItemHandler(inv, 6, 153, 25));
        addSlot(new SlotItemHandler(inv, 7, 135, 43));
        addSlot(new SlotItemHandler(inv, 8, 153, 43));
    }

    public int progress() {
        return data.get(0);
    }

    public int maxProgress() {
        return Math.max(1, data.get(1));
    }

    public int storedEu() {
        return unpackInt(data, 2, 6);
    }

    public int maxEu() {
        return Math.max(1, unpackInt(data, 3, 7));
    }

    public int inorganicMb() {
        return data.get(4);
    }

    public int organicMb() {
        return data.get(5);
    }

    public String tank0FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(8));
    }

    public String tank1FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(9));
    }
}

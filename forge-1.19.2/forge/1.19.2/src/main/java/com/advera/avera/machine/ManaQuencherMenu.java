package com.advera.avera.machine;

import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link ManaQuencherBlockEntity}, matching {@code gui_coordinates.json}. */
public final class ManaQuencherMenu extends AveraBaseMachineMenu<ManaQuencherBlockEntity> {

    public ManaQuencherMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (ManaQuencherBlockEntity)
                        playerInv.player.level.getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(9));
    }

    public ManaQuencherMenu(
            int id, Inventory playerInv, ManaQuencherBlockEntity be, ContainerData data) {
        super(AveraRegistries.MANA_QUENCHER_MENU.get(), id, playerInv, be, data, 5, 8, 84, 142);
    }

    @Override
    protected void addMachineSlots() {
        var inv = blockEntity.inventory();
        addSlot(new SlotItemHandler(inv, ManaQuencherBlockEntity.SLOT_WEAPON, 75, 45));
        addSlot(new SlotItemHandler(inv, 1, 135, 25));
        addSlot(new SlotItemHandler(inv, 2, 153, 25));
        addSlot(new SlotItemHandler(inv, 3, 135, 43));
        addSlot(new SlotItemHandler(inv, 4, 153, 43));
    }

    public int progress() {
        return data.get(0);
    }

    public int maxProgress() {
        return Math.max(1, data.get(1));
    }

    public int storedEu() {
        return unpackInt(data, 2, 7);
    }

    public int maxEu() {
        return Math.max(1, unpackInt(data, 3, 8));
    }

    public int inorganicMb() {
        return data.get(4);
    }

    public int organicMb() {
        return data.get(5);
    }

    public QuenchEnchantmentKind targetKind() {
        int ord = data.get(6);
        QuenchEnchantmentKind[] values = QuenchEnchantmentKind.values();
        return ord >= 0 && ord < values.length ? values[ord] : QuenchEnchantmentKind.ARCANE_STRIKE;
    }
}

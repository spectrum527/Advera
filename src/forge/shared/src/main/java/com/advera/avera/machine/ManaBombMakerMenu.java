package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link ManaBombMakerBlockEntity}, matching {@code gui_coordinates.json}. */
public class ManaBombMakerMenu extends AveraBaseMachineMenu<ManaBombMakerBlockEntity> {

    public ManaBombMakerMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (ManaBombMakerBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(8));
    }

    public ManaBombMakerMenu(
            int id, Inventory playerInv, ManaBombMakerBlockEntity be, ContainerData data) {
        super(AveraRegistries.MANA_BOMB_MAKER_MENU.get(), id, playerInv, be, data, 5, 8, 84, 142);
    }

    @Override
    protected void addMachineSlots() {
        var inv = blockEntity.inventory();
        addSlot(outputSlot(inv, ManaBombMakerBlockEntity.SLOT_OUTPUT, 99, 39));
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
        return unpackInt(data, 2, 5);
    }

    public int maxEu() {
        return Math.max(1, unpackInt(data, 3, 6));
    }

    public int unstableMb() {
        return data.get(4);
    }

    public String tankFluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(7));
    }
}

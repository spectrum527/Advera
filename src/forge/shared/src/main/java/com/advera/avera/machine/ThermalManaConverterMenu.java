package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link ThermalManaConverterBlockEntity}, matching {@code gui_coordinates.json}. */
public final class ThermalManaConverterMenu
        extends AveraBaseMachineMenu<ThermalManaConverterBlockEntity> {

    public ThermalManaConverterMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (ThermalManaConverterBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(8));
    }

    public ThermalManaConverterMenu(
            int id, Inventory playerInv, ThermalManaConverterBlockEntity be, ContainerData data) {
        super(
                AveraRegistries.THERMAL_MANA_CONVERTER_MENU.get(),
                id,
                playerInv,
                be,
                data,
                3,
                8,
                84,
                142);
    }

    @Override
    protected void addMachineSlots() {
        var inv = blockEntity.inventory();
        addSlot(new SlotItemHandler(inv, ThermalManaConverterBlockEntity.SLOT_INPUT, 29, 25));
        addSlot(new SlotItemHandler(inv, 1, 147, 25));
        addSlot(new SlotItemHandler(inv, 2, 147, 45));
    }

    public int progress() {
        return data.get(0);
    }

    public int maxProgress() {
        return Math.max(1, data.get(1));
    }

    public int heatBuffer() {
        return data.get(2);
    }

    public int heatRate() {
        return data.get(3);
    }

    public int inorganicMb() {
        return data.get(4);
    }

    public int organicMb() {
        return data.get(5);
    }

    public String tank0FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(6));
    }

    public String tank1FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(7));
    }
}

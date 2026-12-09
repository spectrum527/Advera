package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link HighVoltageExecutionerBlockEntity}, matching {@code gui_coordinates.json}. */
public final class HighVoltageExecutionerMenu
        extends AveraBaseMachineMenu<HighVoltageExecutionerBlockEntity> {

    public HighVoltageExecutionerMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (HighVoltageExecutionerBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(10));
    }

    public HighVoltageExecutionerMenu(
            int id, Inventory playerInv, HighVoltageExecutionerBlockEntity be, ContainerData data) {
        super(
                AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_MENU.get(),
                id,
                playerInv,
                be,
                data,
                13,
                8,
                84,
                142);
    }

    @Override
    protected void addMachineSlots() {
        var inv = blockEntity.inventory();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(outputSlot(inv, row * 3 + col, 61 + col * 18, 21 + row * 18));
            }
        }
        addSlot(new SlotItemHandler(inv, 9, 127, 44));
        addSlot(new SlotItemHandler(inv, 10, 145, 44));
        addSlot(new SlotItemHandler(inv, 11, 127, 62));
        addSlot(new SlotItemHandler(inv, 12, 145, 62));
    }

    public int storedEu() {
        return unpackInt(data, 0, 6);
    }

    public int maxEu() {
        return Math.max(1, unpackInt(data, 1, 7));
    }

    public int inorganicMb() {
        return data.get(2);
    }

    public int organicMb() {
        return data.get(3);
    }

    public ExecutionMode mode() {
        int ord = data.get(4);
        ExecutionMode[] values = ExecutionMode.values();
        return ord >= 0 && ord < values.length ? values[ord] : ExecutionMode.LOOT_DROP;
    }

    public int lootingLevel() {
        return data.get(5);
    }

    public String tank0FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(8));
    }

    public String tank1FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(9));
    }
}

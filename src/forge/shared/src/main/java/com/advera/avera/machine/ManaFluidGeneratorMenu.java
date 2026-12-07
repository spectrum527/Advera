package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.registry.AveraRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link ManaFluidGeneratorBlockEntity}, matching {@code gui_coordinates.json}. */
public class ManaFluidGeneratorMenu extends AveraBaseMachineMenu<ManaFluidGeneratorBlockEntity> {

    public ManaFluidGeneratorMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (ManaFluidGeneratorBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(11));
    }

    public ManaFluidGeneratorMenu(
            int id, Inventory playerInv, ManaFluidGeneratorBlockEntity be, ContainerData data) {
        super(
                AveraRegistries.MANA_FLUID_GENERATOR_MENU.get(),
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
        addSlot(new SlotItemHandler(inv, ManaFluidGeneratorBlockEntity.SLOT_CHARGE, 119, 43));
        addSlot(new SlotItemHandler(inv, 1, 147, 25));
        addSlot(new SlotItemHandler(inv, 2, 147, 45));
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

    public String tank0FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(8));
    }

    public String tank1FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(9));
    }

    public ManaGeneratorMode mode() {
        int ord = data.get(4);
        ManaGeneratorMode[] values = ManaGeneratorMode.values();
        return ord >= 0 && ord < values.length ? values[ord] : ManaGeneratorMode.IDLE;
    }

    public Optional<ManaGeneratorFuel> activeFuel() {
        int idx = data.get(10);
        List<ManaGeneratorFuel> fuels = ManaFuelRegistry.all();
        if (idx >= 0 && idx < fuels.size()) {
            return Optional.of(fuels.get(idx));
        }
        return Optional.empty();
    }

    public int outputEu() {
        return data.get(5);
    }
}

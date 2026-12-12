package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/** Menu for {@link SolarManaConverterBlockEntity}, matching {@code gui_coordinates.json}. */
public final class SolarManaConverterMenu
        extends AveraBaseMachineMenu<SolarManaConverterBlockEntity> {

    public SolarManaConverterMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (SolarManaConverterBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(9));
    }

    public SolarManaConverterMenu(
            int id, Inventory playerInv, SolarManaConverterBlockEntity be, ContainerData data) {
        super(
                AveraRegistries.SOLAR_MANA_CONVERTER_MENU.get(),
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
        addSlot(new SlotItemHandler(inv, SolarManaConverterBlockEntity.SLOT_INPUT, 12, 24));
        addSlot(
                new SlotItemHandler(
                        inv, SolarManaConverterBlockEntity.SLOT_INORGANIC_CONTAINER, 98, 23));
        addSlot(
                new SlotItemHandler(
                        inv, SolarManaConverterBlockEntity.SLOT_ORGANIC_CONTAINER, 98, 53));
    }

    public int progress() {
        return data.get(0);
    }

    public int maxProgress() {
        return Math.max(1, data.get(1));
    }

    public int inorganicMb() {
        return data.get(2);
    }

    public int organicMb() {
        return data.get(3);
    }

    public boolean hasSunlight() {
        return data.get(4) != 0;
    }

    public String tank0FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(5));
    }

    public String tank1FluidId() {
        return AveraBridgePlatform.fluidIdByRegistryId(data.get(6));
    }

    public ConverterFluidRouting fluidRouting() {
        return ConverterFluidRouting.fromPacked(data.get(7));
    }

    public Direction facing() {
        int raw = data.get(8);
        return raw >= 2 && raw <= 5 ? Direction.from3DDataValue(raw) : Direction.NORTH;
    }
}

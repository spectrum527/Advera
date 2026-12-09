package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.advera.avera.platform.AveraMenuBase;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Menu for {@code avera:thermal_mana_converter} aligned with gui_coordinates.json. */
public final class ThermalManaConverterMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 7;
    private final Container container;
    private final ContainerData data;

    public ThermalManaConverterMenu(
            int containerId, Inventory playerInv, ThermalManaConverterBlockEntity be) {
        this(
                containerId,
                playerInv,
                be,
                new ContainerData() {
                    @Override
                    public int get(int i) {
                        return switch (i) {
                            case 0 -> be.inorganicMb();
                            case 1 -> be.organicMb();
                            case 2 -> be.heatBuffer();
                            case 3 -> be.heatProgress();
                            case 4 -> be.lastHeatRate();
                            case 5 -> AveraPlatform.fluidRegistryId(be.tank0FluidId());
                            case 6 -> AveraPlatform.fluidRegistryId(be.tank1FluidId());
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

    public static ThermalManaConverterMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos)
                                instanceof ThermalManaConverterBlockEntity be
                        ? be
                        : new SimpleContainer(ThermalManaConverterBlockEntity.INVENTORY_SIZE);
        return new ThermalManaConverterMenu(
                containerId, playerInv, container, new SimpleContainerData(DATA_COUNT));
    }

    private ThermalManaConverterMenu(
            int containerId, Inventory playerInv, Container container, ContainerData data) {
        super(AveraRegistries.THERMAL_MANA_CONVERTER_MENU.get(), containerId);
        this.container = container;
        this.data = data;

        addSlot(new AveraGuiHelper.ValidatedSlot(container, 0, 29, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 1, 147, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 2, 147, 45));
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
                ThermalManaConverterBlockEntity.INVENTORY_SIZE,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
    }

    public int inorganicMb() {
        return data.get(0);
    }

    public int organicMb() {
        return data.get(1);
    }

    public int heatBuffer() {
        return data.get(2);
    }

    public int heatProgress() {
        return data.get(3);
    }

    public int lastHeatRate() {
        return data.get(4);
    }

    public String tank0FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(5));
        return resolved.isEmpty() ? AveraConstants.INORGANIC_MANA_ID : resolved;
    }

    public String tank1FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(6));
        return resolved.isEmpty() ? AveraConstants.ORGANIC_MANA_ID : resolved;
    }
}

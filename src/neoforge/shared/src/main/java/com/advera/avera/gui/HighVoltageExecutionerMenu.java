package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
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

/** Menu for {@code avera:high_voltage_executioner} aligned with gui_coordinates.json. */
public final class HighVoltageExecutionerMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 10;
    private final BlockPos machinePos;
    private final Container container;
    private final ContainerData data;

    public HighVoltageExecutionerMenu(
            int containerId, Inventory playerInv, HighVoltageExecutionerBlockEntity be) {
        this(
                containerId,
                playerInv,
                be.getBlockPos(),
                be,
                new ContainerData() {
                    @Override
                    public int get(int i) {
                        int fe = (int) Math.floor(be.storedFe());
                        int cap = Math.toIntExact(be.feCapacity());
                        return switch (i) {
                            case 0 -> be.inorganicMb();
                            case 1 -> be.organicMb();
                            case 2 -> AveraGuiHelper.getLo(fe);
                            case 3 -> AveraGuiHelper.getHi(fe);
                            case 4 -> AveraGuiHelper.getLo(cap);
                            case 5 -> AveraGuiHelper.getHi(cap);
                            case 6 -> be.mode().ordinal();
                            case 7 -> be.lootingLevel();
                            case 8 -> AveraPlatform.fluidRegistryId(be.tank0FluidId());
                            case 9 -> AveraPlatform.fluidRegistryId(be.tank1FluidId());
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

    public static HighVoltageExecutionerMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos)
                                instanceof HighVoltageExecutionerBlockEntity be
                        ? be
                        : new SimpleContainer(HighVoltageExecutionerBlockEntity.INVENTORY_SIZE);
        return new HighVoltageExecutionerMenu(
                containerId, playerInv, pos, container, new SimpleContainerData(DATA_COUNT));
    }

    private HighVoltageExecutionerMenu(
            int containerId,
            Inventory playerInv,
            BlockPos machinePos,
            Container container,
            ContainerData data) {
        super(AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_MENU.get(), containerId);
        this.machinePos = machinePos;
        this.container = container;
        this.data = data;

        int[] xs = {61, 79, 97};
        int[] ys = {21, 39, 57};
        int slotIdx = 0;
        for (int y : ys) {
            for (int x : xs) {
                addSlot(new AveraGuiHelper.OutputSlot(container, slotIdx++, x, y));
            }
        }
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 9, 127, 44));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 10, 145, 44));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 11, 127, 62));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 12, 145, 62));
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
                HighVoltageExecutionerBlockEntity.INVENTORY_SIZE,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
    }

    public BlockPos machinePos() {
        return machinePos;
    }

    public int inorganicMb() {
        return data.get(0);
    }

    public int organicMb() {
        return data.get(1);
    }

    public int storedFe() {
        return AveraGuiHelper.unpackInt(data, 2, 3);
    }

    public int feCapacity() {
        return Math.max(1, AveraGuiHelper.unpackInt(data, 4, 5));
    }

    public ExecutionMode mode() {
        return data.get(6) == ExecutionMode.FLUID_HARVEST.ordinal()
                ? ExecutionMode.FLUID_HARVEST
                : ExecutionMode.LOOT_DROP;
    }

    public int lootingLevel() {
        return Math.max(0, Math.min(3, data.get(7)));
    }

    public String tank0FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(8));
        return resolved.isEmpty() ? AveraConstants.INORGANIC_MANA_ID : resolved;
    }

    public String tank1FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(9));
        return resolved.isEmpty() ? AveraConstants.ORGANIC_MANA_ID : resolved;
    }
}

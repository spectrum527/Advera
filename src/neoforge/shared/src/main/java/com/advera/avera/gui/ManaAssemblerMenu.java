package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.machine.ManaAssemblerBlockEntity;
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

/** Menu for {@code avera:mana_assembler} aligned with gui_coordinates.json. */
public final class ManaAssemblerMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 10;
    private static final int MACHINE_SLOTS = 10;
    private final Container container;
    private final ContainerData data;

    public ManaAssemblerMenu(int containerId, Inventory playerInv, ManaAssemblerBlockEntity be) {
        this(
                containerId,
                playerInv,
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
                            case 6 -> be.progressTicks();
                            case 7 -> be.totalTicks();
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

    public static ManaAssemblerMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos) instanceof ManaAssemblerBlockEntity be
                        ? be
                        : new SimpleContainer(MACHINE_SLOTS);
        return new ManaAssemblerMenu(
                containerId, playerInv, container, new SimpleContainerData(DATA_COUNT));
    }

    private ManaAssemblerMenu(
            int containerId, Inventory playerInv, Container container, ContainerData data) {
        super(AveraRegistries.MANA_ASSEMBLER_MENU.get(), containerId);
        this.container = container;
        this.data = data;

        addSlot(new AveraGuiHelper.ValidatedSlot(container, 0, 61, 21));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 1, 59, 55));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 2, 77, 55));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 3, 95, 55));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 4, 113, 55));
        addSlot(new AveraGuiHelper.OutputSlot(container, 5, 111, 21));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 6, 135, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 7, 153, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 8, 135, 43));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 9, 153, 43));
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
                MACHINE_SLOTS,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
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

    public int progressTicks() {
        return data.get(6);
    }

    public int totalTicks() {
        return Math.max(1, data.get(7));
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

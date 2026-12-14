package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.machine.ManaBombMakerBlockEntity;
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

/** Menu for {@code avera:mana_bomb_maker} aligned with gui_coordinates.json. */
public final class ManaBombMakerMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 8;
    private final Container container;
    private final ContainerData data;

    public ManaBombMakerMenu(int containerId, Inventory playerInv, ManaBombMakerBlockEntity be) {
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
                            case 0 -> be.unstableMb();
                            case 1 -> AveraGuiHelper.getLo(fe);
                            case 2 -> AveraGuiHelper.getHi(fe);
                            case 3 -> AveraGuiHelper.getLo(cap);
                            case 4 -> AveraGuiHelper.getHi(cap);
                            case 5 -> be.progressTicks();
                            case 6 -> be.totalTicks();
                            case 7 -> AveraPlatform.fluidRegistryId(be.tankFluidId());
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

    public static ManaBombMakerMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos) instanceof ManaBombMakerBlockEntity be
                        ? be
                        : new SimpleContainer(ManaBombMakerBlockEntity.INVENTORY_SIZE);
        return new ManaBombMakerMenu(
                containerId, playerInv, container, new SimpleContainerData(DATA_COUNT));
    }

    private ManaBombMakerMenu(
            int containerId, Inventory playerInv, Container container, ContainerData data) {
        super(AveraRegistries.MANA_BOMB_MAKER_MENU.get(), containerId);
        this.container = container;
        this.data = data;

        addSlot(new AveraGuiHelper.OutputSlot(container, 0, 99, 39));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 1, 135, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 2, 153, 25));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 3, 135, 43));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 4, 153, 43));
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
                ManaBombMakerBlockEntity.INVENTORY_SIZE,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
    }

    public int unstableMb() {
        return data.get(0);
    }

    public String tankFluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(7));
        return resolved.isEmpty() ? AveraConstants.UNSTABLE_MANA_ID : resolved;
    }

    public int storedFe() {
        return AveraGuiHelper.unpackInt(data, 1, 2);
    }

    public int feCapacity() {
        return Math.max(1, AveraGuiHelper.unpackInt(data, 3, 4));
    }

    public int progressTicks() {
        return data.get(5);
    }

    public int totalTicks() {
        return Math.max(1, data.get(6));
    }
}

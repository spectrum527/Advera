package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.platform.AveraMenuBase;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Menu for {@code avera:mana_quencher} aligned with gui_coordinates.json. */
public final class ManaQuencherMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 9;
    private final BlockPos machinePos;
    private final Container container;
    private final ContainerData data;

    public ManaQuencherMenu(int containerId, Inventory playerInv, ManaQuencherBlockEntity be) {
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
                            case 6 -> be.targetRecipeIndex();
                            case 7 -> be.progressTicks();
                            case 8 -> be.totalTicks();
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

    public static ManaQuencherMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos) instanceof ManaQuencherBlockEntity be
                        ? be
                        : new SimpleContainer(ManaQuencherBlockEntity.INVENTORY_SIZE);
        return new ManaQuencherMenu(
                containerId, playerInv, pos, container, new SimpleContainerData(DATA_COUNT));
    }

    private ManaQuencherMenu(
            int containerId,
            Inventory playerInv,
            BlockPos machinePos,
            Container container,
            ContainerData data) {
        super(AveraRegistries.MANA_QUENCHER_MENU.get(), containerId);
        this.machinePos = machinePos;
        this.container = container;
        this.data = data;

        addSlot(new AveraGuiHelper.ValidatedSlot(container, 0, 75, 45));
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
                ManaQuencherBlockEntity.INVENTORY_SIZE,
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

    public int targetRecipeIndex() {
        return Math.max(0, data.get(6));
    }

    public QuenchRecipe targetRecipe() {
        return QuenchRecipeRegistry.byIndex(targetRecipeIndex())
                .orElseGet(QuenchRecipeRegistry::defaultRecipe);
    }

    public QuenchEnchantmentKind targetKind() {
        return targetRecipe().toLegacyKind().orElse(QuenchEnchantmentKind.ARCANE_STRIKE);
    }

    public int progressTicks() {
        return data.get(7);
    }

    public int totalTicks() {
        return Math.max(1, data.get(8));
    }
}

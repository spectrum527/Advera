package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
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

/** Menu for {@code avera:mana_enchantment_upgrader} (176x192) aligned with gui_coordinates.json. */
public final class ManaEnchantmentUpgraderMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 8;
    private final BlockPos machinePos;
    private final Container container;
    private final ContainerData data;

    public ManaEnchantmentUpgraderMenu(
            int containerId, Inventory playerInv, ManaEnchantmentUpgraderBlockEntity be) {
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
                            case 0 -> be.unstableMb();
                            case 1 -> AveraGuiHelper.getLo(fe);
                            case 2 -> AveraGuiHelper.getHi(fe);
                            case 3 -> AveraGuiHelper.getLo(cap);
                            case 4 -> AveraGuiHelper.getHi(cap);
                            case 5 -> be.progressTicks();
                            case 6 -> be.totalTicks();
                            case 7 -> be.isUpgradeRunning() ? 1 : 0;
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

    public static ManaEnchantmentUpgraderMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos)
                                instanceof ManaEnchantmentUpgraderBlockEntity be
                        ? be
                        : new SimpleContainer(ManaEnchantmentUpgraderBlockEntity.INVENTORY_SIZE);
        return new ManaEnchantmentUpgraderMenu(
                containerId, playerInv, pos, container, new SimpleContainerData(DATA_COUNT));
    }

    private ManaEnchantmentUpgraderMenu(
            int containerId,
            Inventory playerInv,
            BlockPos machinePos,
            Container container,
            ContainerData data) {
        super(AveraRegistries.MANA_ENCHANTMENT_UPGRADER_MENU.get(), containerId);
        this.machinePos = machinePos;
        this.container = container;
        this.data = data;

        // Exact coordinates from assets-gen/gui_coordinates.json (176x192 panel)
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 0, 47, 21));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 1, 47, 43));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 2, 24, 79));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 3, 47, 67));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 4, 47, 85));
        AveraGuiHelper.addPlayerInventorySlots(this::addSlot, playerInv, 8, 110, 8, 168);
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
                ManaEnchantmentUpgraderBlockEntity.INVENTORY_SIZE,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
    }

    public BlockPos machinePos() {
        return machinePos;
    }

    public ItemStack targetStack() {
        return slots.get(0).getItem();
    }

    public int lapisCount() {
        return catalystCount(null);
    }

    public int catalystCount(String catalystTag) {
        ItemStack s = slots.get(1).getItem();
        return ManaEnchantmentUpgraderBlockEntity.matchesCatalyst(s, catalystTag)
                ? s.getCount()
                : 0;
    }

    public int unstableMb() {
        return data.get(0);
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

    public boolean isRunning() {
        return data.get(7) != 0;
    }
}

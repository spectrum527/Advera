package com.advera.avera.machine;

import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraftforge.items.SlotItemHandler;

/**
 * Menu for {@link ManaEnchantmentUpgraderBlockEntity}, matching {@code gui_coordinates.json}
 * (176x192).
 */
public final class ManaEnchantmentUpgraderMenu
        extends AveraBaseMachineMenu<ManaEnchantmentUpgraderBlockEntity> {

    public ManaEnchantmentUpgraderMenu(int id, Inventory playerInv, FriendlyByteBuf extra) {
        this(
                id,
                playerInv,
                (ManaEnchantmentUpgraderBlockEntity)
                        AveraForgeCompat.level(playerInv.player)
                                .getBlockEntity(extra.readBlockPos()),
                new SimpleContainerData(8));
    }

    public ManaEnchantmentUpgraderMenu(
            int id,
            Inventory playerInv,
            ManaEnchantmentUpgraderBlockEntity be,
            ContainerData data) {
        super(
                AveraRegistries.MANA_ENCHANTMENT_UPGRADER_MENU.get(),
                id,
                playerInv,
                be,
                data,
                5,
                8,
                110,
                168);
    }

    @Override
    protected void addMachineSlots() {
        var inv = blockEntity.inventory();
        addSlot(new SlotItemHandler(inv, ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET, 47, 21));
        addSlot(new SlotItemHandler(inv, ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS, 47, 43));
        addSlot(
                new SlotItemHandler(
                        inv, ManaEnchantmentUpgraderBlockEntity.SLOT_FLUID_CONTAINER, 24, 79));
        addSlot(new SlotItemHandler(inv, 3, 47, 67));
        addSlot(new SlotItemHandler(inv, 4, 47, 85));
    }

    public int progress() {
        return data.get(0);
    }

    public int maxProgress() {
        return Math.max(1, data.get(1));
    }

    public int storedEu() {
        return unpackInt(data, 2, 6);
    }

    public int maxEu() {
        return Math.max(1, unpackInt(data, 3, 7));
    }

    public int unstableMb() {
        return data.get(4);
    }

    public boolean isArmed() {
        return data.get(5) != 0;
    }
}

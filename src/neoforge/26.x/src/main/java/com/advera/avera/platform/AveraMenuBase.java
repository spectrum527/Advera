package com.advera.avera.platform;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;

/** NeoForge 26.x container menu base. */
public abstract class AveraMenuBase extends AbstractContainerMenu {

    protected AveraMenuBase(MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    protected void afterMenuClick(Player player) {}

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        super.clicked(slotId, button, clickType, player);
        if (player != null && !player.level().isClientSide()) {
            afterMenuClick(player);
        }
    }
}

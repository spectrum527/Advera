package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.ingotCost;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;

/** Charge the extra ingots on collection. Shift-click can pass an empty output to onTake. */
final class CopperResultSlot extends Slot {
    private final SmithingMenu menu;
    private final Slot original;

    static void install(AbstractContainerMenu container) {
        if (!(container instanceof SmithingMenu menu)) return;
        var slot = menu.getSlot(SmithingMenu.RESULT_SLOT);
        if (!(slot instanceof CopperResultSlot) && slot.container instanceof ResultContainer)
            menu.slots.set(slot.index, new CopperResultSlot(menu, slot));
    }

    private CopperResultSlot(SmithingMenu menu, Slot slot) {
        super(slot.container, slot.getContainerSlot(), slot.x, slot.y);
        this.menu = menu;
        this.original = slot;
        index = slot.index;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return original.mayPlace(stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return original.mayPickup(player);
    }

    @Override
    public void onQuickCraft(ItemStack stack, ItemStack previous) {
        original.onQuickCraft(stack, previous);
    }

    @Override
    public void onTake(Player player, ItemStack stack) {
        if (GearRegistration.isCopperUpgrade((ResultContainer) container)) {
            var base = menu.getSlot(CopperUpgrade.BASE_SLOT).getItem();
            var ingots = menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem();
            // The vanilla slot still consumes the base and one ingot, awards the recipe and
            // refreshes the preview. Never change the stack during recipe lookup.
            int extra = ingotCost(GearRegistration.id(base)) - 1;
            if (extra > 0 && Gear.isAddition(ingots)) ingots.shrink(extra);
        }
        original.onTake(player, stack);
    }
}

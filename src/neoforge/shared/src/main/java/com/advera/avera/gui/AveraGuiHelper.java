package com.advera.avera.gui;

import com.advera.avera.platform.AveraCanvas;
import com.advera.avera.platform.AveraPlatform;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Shared GUI data-packing, slot-layout, tank/bar rendering, and quick-move helpers for all 10
 * screens.
 */
public final class AveraGuiHelper {

    private AveraGuiHelper() {}

    /**
     * Packs a 32-bit integer into two 16-bit ContainerData slots (avoiding vanilla short
     * truncation).
     */
    public static int getLo(int value) {
        return value & 0xFFFF;
    }

    public static int getHi(int value) {
        return (value >>> 16) & 0xFFFF;
    }

    public static int unpackInt(ContainerData data, int loIndex, int hiIndex) {
        return (data.get(loIndex) & 0xFFFF) | ((data.get(hiIndex) & 0xFFFF) << 16);
    }

    public static String formatInt(int value) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(value);
    }

    public static String formatInt(long value) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(value);
    }

    public static boolean hitBox(int relX, int relY, int x, int y, int w, int h) {
        return relX >= x && relX < x + w && relY >= y && relY < y + h;
    }

    /** Adds standard 3x9 player inventory and 1x9 hotbar slots matching gui_coordinates.json. */
    public static void addPlayerInventorySlots(
            java.util.function.Consumer<Slot> addSlot,
            Inventory playerInv,
            int invX,
            int invY,
            int hotbarX,
            int hotbarY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot.accept(
                        new Slot(playerInv, col + row * 9 + 9, invX + col * 18, invY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot.accept(new Slot(playerInv, col, hotbarX + col * 18, hotbarY));
        }
    }

    /**
     * Standard shift-click transfer between machine slots [0, machineSlots) and player inventory.
     */
    public static ItemStack quickMove(
            AbstractContainerMenu menu,
            Player player,
            int slotIndex,
            int machineSlots,
            java.util.function.BiFunction<ItemStack, int[], Boolean> mover) {
        Slot slot = menu.slots.get(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int totalSlots = menu.slots.size();
        if (slotIndex < machineSlots) {
            if (!mover.apply(stack, new int[] {machineSlots, totalSlots, 1})) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!mover.apply(stack, new int[] {0, machineSlots, 0})) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    /** Renders a bottom-up fluid tank with its matching gauge overlay sprite. */
    public static void drawFluidTank(
            AveraCanvas canvas,
            String texture,
            String fluidId,
            int amountMb,
            int capacityMb,
            int x,
            int y,
            int w,
            int h,
            int overlayU,
            int overlayV) {
        if (amountMb > 0 && capacityMb > 0) {
            int fillH =
                    Math.max(
                            1,
                            (int)
                                    Math.round(
                                            (double) Math.min(amountMb, capacityMb)
                                                    / capacityMb
                                                    * h));
            int fluidRegId = AveraPlatform.fluidRegistryId(fluidId);
            if (fluidRegId > 0) {
                canvas.drawFluid(fluidRegId, x, y + h - fillH, w, fillH);
            }
        }
        canvas.blit(texture, x, y, overlayU, overlayV, w, h);
    }

    /** Renders a bottom-up vertical bar (EU or HU). */
    public static void drawVerticalBar(
            AveraCanvas canvas,
            String texture,
            int value,
            int capacity,
            int x,
            int y,
            int w,
            int h,
            int spriteU,
            int spriteV) {
        if (value <= 0 || capacity <= 0) {
            return;
        }
        int fillH =
                Math.max(1, (int) Math.round((double) Math.min(value, capacity) / capacity * h));
        int offset = h - fillH;
        canvas.blit(texture, x, y + offset, spriteU, spriteV + offset, w, fillH);
    }

    /** Renders a left-to-right horizontal bar (EU or progress arrow). */
    public static void drawHorizontalBar(
            AveraCanvas canvas,
            String texture,
            int value,
            int capacity,
            int x,
            int y,
            int w,
            int h,
            int spriteU,
            int spriteV) {
        if (value <= 0 || capacity <= 0) {
            return;
        }
        int fillW =
                Math.max(1, (int) Math.round((double) Math.min(value, capacity) / capacity * w));
        canvas.blit(texture, x, y, spriteU, spriteV, fillW, h);
    }

    public static List<Component> fluidTooltip(String fluidId, int amountMb, int capacityMb) {
        if (amountMb <= 0) {
            return List.of(Component.translatable("gui.avera.fluid.empty", formatInt(capacityMb)));
        }
        return List.of(
                Component.translatable(
                        "gui.avera.fluid",
                        AveraPlatform.fluidDisplayName(fluidId),
                        formatInt(amountMb),
                        formatInt(capacityMb)));
    }

    public static List<Component> energyTooltip(int storedEu, int capacityEu) {
        return List.of(
                Component.translatable(
                        "gui.avera.energy", formatInt(storedEu), formatInt(capacityEu)));
    }

    /** Slot backed by a machine Container honoring {@link Container#canPlaceItem}. */
    public static final class ValidatedSlot extends Slot {
        public ValidatedSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return container.canPlaceItem(getContainerSlot(), stack);
        }
    }

    /** Output-only slot that never allows manual placement. */
    public static final class OutputSlot extends Slot {
        public OutputSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }
}

package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.common.gear.RadiantGear;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Registry handles and the template-free upgrade, shared by the two loaders. */
public final class Gear {
    static final Map<String, Supplier<? extends Item>> ITEMS = new LinkedHashMap<>();

    private Gear() {}

    /** Add only items supported by the current game and installed accessory mods. */
    public static void display(Consumer<Item> output) {
        ITEMS.values().forEach(item -> output.accept(item.get()));
    }

    static Item get(String path) {
        return ITEMS.get(path).get();
    }

    static boolean ranged(ItemStack stack) {
        return stack != null
                && (stack.is(get(PREFIX + "bow")) || stack.is(get(PREFIX + "crossbow")));
    }

    static int arrows(LivingEntity shooter, ItemStack weapon, int infinity) {
        if (infinity <= 0
                || !(shooter instanceof Player player)
                || player.isCreative()
                || !player.getProjectile(weapon).is(Items.ARROW)) return 0;
        return player.getInventory().countItem(Items.ARROW);
    }

    // Restore only an ordinary arrow actually consumed by vanilla loading. Special arrows and
    // fireworks always cost ammo.
    static void refund(LivingEntity shooter, int before) {
        if (before > 0
                && shooter instanceof Player player
                && player.getInventory().countItem(Items.ARROW) == before - 1) {
            ItemStack arrow = new ItemStack(Items.ARROW);
            if (!player.addItem(arrow)) player.drop(arrow, false);
        }
    }

    static void launch(Player player, double strength, boolean grounded) {
        Vec3 direction = player.getLookAngle().scale(strength);
        player.push(direction.x, direction.y, direction.z);
        if (grounded) player.move(MoverType.SELF, new Vec3(0, 1.2, 0));
    }

    static boolean fullSuit(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(get(PREFIX + "helmet"))
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(get(PREFIX + "chestplate"))
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(get(PREFIX + "leggings"))
                && entity.getItemBySlot(EquipmentSlot.FEET).is(get(PREFIX + "boots"));
    }

    /** One ingot per occupied ingredient slot, matching vanilla crafting consumption. */
    public static ItemStack upgrade(int slots, IntFunction<ItemStack> input) {
        ItemStack base = ItemStack.EMPTY;
        int ingots = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = input.apply(slot);
            if (stack.isEmpty()) continue;
            if (stack.is(get(INGOT))) ingots++;
            else if (base.isEmpty() && stack.getCount() == 1) base = stack;
            else return ItemStack.EMPTY;
        }
        if (base.isEmpty() || ingots == 0) return ItemStack.EMPTY;
        var path = RadiantGear.upgrade(GearRegistration.id(base), ingots);
        var result = ITEMS.get(path);
        return result == null ? ItemStack.EMPTY : GearRegistration.upgraded(base, result.get());
    }
}

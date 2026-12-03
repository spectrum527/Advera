package com.advera.avera.bridge;

import com.advera.avera.common.AveraConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Forge 1.19.2 registry, tag, and identifier utilities for Advera. */
public final class AveraBridgePlatform {

    public static final TagKey<Item> QUENCH_WEAPON_TAG =
            TagKey.create(Registry.ITEM_REGISTRY, rl("enchantable/quench_weapon"));
    public static final TagKey<Item> MOLD_BLACKLIST_TAG =
            TagKey.create(Registry.ITEM_REGISTRY, rl("mold_blacklist"));
    public static final TagKey<Item> FORGE_LAPIS_DUST_TAG =
            TagKey.create(Registry.ITEM_REGISTRY, new ResourceLocation("forge", "dusts/lapis"));

    public static final TagKey<EntityType<?>> ORGANIC_MOBS_TAG =
            TagKey.create(Registry.ENTITY_TYPE_REGISTRY, rl("organic_mobs"));
    public static final TagKey<EntityType<?>> INORGANIC_MOBS_TAG =
            TagKey.create(Registry.ENTITY_TYPE_REGISTRY, rl("inorganic_mobs"));
    public static final TagKey<EntityType<?>> HYBRID_MOBS_TAG =
            TagKey.create(Registry.ENTITY_TYPE_REGISTRY, rl("hybrid_mobs"));
    public static final TagKey<EntityType<?>> EXECUTIONER_BLACKLIST_TAG =
            TagKey.create(Registry.ENTITY_TYPE_REGISTRY, rl("executioner_blacklist"));

    private AveraBridgePlatform() {}

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(AveraConstants.MOD_ID, path);
    }

    public static Item findItem(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !ForgeRegistries.ITEMS.containsKey(key)) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(key);
        return item == null || item == Items.AIR ? null : item;
    }

    public static Fluid findFluid(String id) {
        if (id == null || id.isEmpty()) {
            return Fluids.EMPTY;
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !ForgeRegistries.FLUIDS.containsKey(key)) {
            return Fluids.EMPTY;
        }
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(key);
        return fluid == null ? Fluids.EMPTY : fluid;
    }

    public static EntityType<?> findEntityType(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !ForgeRegistries.ENTITY_TYPES.containsKey(key)) {
            return null;
        }
        return ForgeRegistries.ENTITY_TYPES.getValue(key);
    }

    public static Enchantment findEnchantment(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !ForgeRegistries.ENCHANTMENTS.containsKey(key)) {
            return null;
        }
        return ForgeRegistries.ENCHANTMENTS.getValue(key);
    }

    public static FluidStack fluidStack(String id, int amount) {
        if (amount <= 0) {
            return FluidStack.EMPTY;
        }
        Fluid fluid = findFluid(id);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public static String itemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key == null ? "" : key.toString();
    }

    public static String itemId(Item item) {
        if (item == null || item == Items.AIR) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        return key == null ? "" : key.toString();
    }

    public static String blockId(Block block) {
        if (block == null) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(block);
        return key == null ? "" : key.toString();
    }

    public static String fluidId(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.FLUIDS.getKey(fluid);
        return key == null ? "" : key.toString();
    }

    public static String fluidId(FluidStack stack) {
        return stack == null || stack.isEmpty() ? "" : fluidId(stack.getFluid());
    }

    public static String entityId(EntityType<?> type) {
        if (type == null) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        return key == null ? "" : key.toString();
    }

    public static String enchantmentId(Enchantment enchantment) {
        if (enchantment == null) {
            return "";
        }
        ResourceLocation key = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
        return key == null ? "" : key.toString();
    }

    public static boolean hasItemTag(ItemStack stack, String tagId) {
        if (stack == null || stack.isEmpty() || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        ResourceLocation key = ResourceLocation.tryParse(raw);
        return key != null && stack.is(TagKey.create(Registry.ITEM_REGISTRY, key));
    }

    public static boolean matchesItemOrTag(ItemStack stack, String itemOrTagId) {
        if (stack == null || stack.isEmpty() || itemOrTagId == null || itemOrTagId.isEmpty()) {
            return false;
        }
        if (itemOrTagId.startsWith("#")) {
            return hasItemTag(stack, itemOrTagId);
        }
        return itemOrTagId.equals(itemId(stack));
    }

    public static List<ItemStack> allItemsInTag(String tagId, int count) {
        if (tagId == null || tagId.isEmpty() || count <= 0) {
            return List.of();
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        ResourceLocation key = ResourceLocation.tryParse(raw);
        if (key == null) {
            return List.of();
        }
        var tags = ForgeRegistries.ITEMS.tags();
        if (tags == null) {
            return List.of();
        }
        var tag = tags.getTag(TagKey.create(Registry.ITEM_REGISTRY, key));
        List<ItemStack> result = new ArrayList<>();
        for (Item item : tag) {
            if (item != null && item != Items.AIR) {
                result.add(new ItemStack(item, count));
            }
        }
        return result;
    }

    public static List<ItemStack> resolveItemOrTagStacks(String itemOrTagId, int count) {
        if (itemOrTagId == null || itemOrTagId.isEmpty() || count <= 0) {
            return List.of();
        }
        if (itemOrTagId.startsWith("#")) {
            return allItemsInTag(itemOrTagId, count);
        }
        Item item = findItem(itemOrTagId);
        return item == null ? List.of() : List.of(new ItemStack(item, count));
    }

    public static boolean isLapisDust(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return "mhera:lapis_dust".equals(itemId(stack)) || stack.is(FORGE_LAPIS_DUST_TAG);
    }

    public static ItemStack copyWithCount(ItemStack stack, int count) {
        if (stack == null || stack.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }
}

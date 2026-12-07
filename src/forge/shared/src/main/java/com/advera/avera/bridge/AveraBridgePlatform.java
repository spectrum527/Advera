package com.advera.avera.bridge;

import com.advera.avera.common.AveraConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Shared Forge registry, tag, and identifier utilities for Advera. */
public final class AveraBridgePlatform {

    public static final TagKey<Item> QUENCH_WEAPON_TAG =
            TagKey.create(AveraForgeCompat.itemRegistryKey(), rl("enchantable/quench_weapon"));
    public static final TagKey<Item> MOLD_BLACKLIST_TAG =
            TagKey.create(AveraForgeCompat.itemRegistryKey(), rl("mold_blacklist"));
    public static final TagKey<Item> FORGE_LAPIS_DUST_TAG =
            TagKey.create(
                    AveraForgeCompat.itemRegistryKey(),
                    new ResourceLocation("forge", "dusts/lapis"));

    public static final TagKey<EntityType<?>> ORGANIC_MOBS_TAG =
            TagKey.create(AveraForgeCompat.entityTypeRegistryKey(), rl("organic_mobs"));
    public static final TagKey<EntityType<?>> INORGANIC_MOBS_TAG =
            TagKey.create(AveraForgeCompat.entityTypeRegistryKey(), rl("inorganic_mobs"));
    public static final TagKey<EntityType<?>> HYBRID_MOBS_TAG =
            TagKey.create(AveraForgeCompat.entityTypeRegistryKey(), rl("hybrid_mobs"));
    public static final TagKey<EntityType<?>> EXECUTIONER_BLACKLIST_TAG =
            TagKey.create(AveraForgeCompat.entityTypeRegistryKey(), rl("executioner_blacklist"));
    public static final TagKey<EntityType<?>> BOMB_IMMUNE_TAG =
            TagKey.create(AveraForgeCompat.entityTypeRegistryKey(), rl("bomb_immune"));
    public static final TagKey<EntityType<?>> HEALING_SPRING_BLACKLIST_TAG =
            TagKey.create(AveraForgeCompat.entityTypeRegistryKey(), rl("healing_spring_blacklist"));
    public static final TagKey<Enchantment> UPGRADE_FORBIDDEN_ENCHANTMENTS_TAG =
            TagKey.create(
                    AveraForgeCompat.enchantmentRegistryKey(),
                    rl("upgrade_forbidden_enchantments"));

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

    public static boolean fluidExists(String id) {
        return findFluid(id) != Fluids.EMPTY;
    }

    public static int fluidRegistryId(String fluidId) {
        Fluid fluid = findFluid(fluidId);
        return fluid == Fluids.EMPTY ? 0 : AveraForgeCompat.fluidNumericId(fluid);
    }

    public static String fluidIdByRegistryId(int numericId) {
        if (numericId <= 0) {
            return "";
        }
        Fluid fluid = AveraForgeCompat.fluidByNumericId(numericId);
        return fluid == null || fluid == Fluids.EMPTY ? "" : fluidId(fluid);
    }

    public static boolean isEnchantmentForbiddenByTag(Enchantment enchantment) {
        if (enchantment == null) {
            return false;
        }
        var tags = ForgeRegistries.ENCHANTMENTS.tags();
        return tags != null
                && tags.getTag(UPGRADE_FORBIDDEN_ENCHANTMENTS_TAG).contains(enchantment);
    }

    public static boolean isTamedOrOwned(Entity entity) {
        if (entity instanceof TamableAnimal tamable && tamable.isTame()) {
            return true;
        }
        return entity instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null;
    }

    public static void applyStatusEffect(
            LivingEntity entity,
            String effectId,
            int durationTicks,
            int amplifier,
            boolean ambient,
            boolean visible) {
        if (entity == null || effectId == null || effectId.isBlank() || durationTicks < 1) {
            return;
        }
        ResourceLocation key = ResourceLocation.tryParse(effectId);
        if (key == null || !ForgeRegistries.MOB_EFFECTS.containsKey(key)) {
            return;
        }
        MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(key);
        if (effect != null) {
            entity.addEffect(
                    new MobEffectInstance(
                            effect, durationTicks, Math.max(0, amplifier), ambient, visible));
        }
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
        return key != null && stack.is(TagKey.create(AveraForgeCompat.itemRegistryKey(), key));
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
        var tag = tags.getTag(TagKey.create(AveraForgeCompat.itemRegistryKey(), key));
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

    public static boolean matchesCatalyst(ItemStack stack, String catalystTag) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (catalystTag == null || catalystTag.isBlank()) {
            return isLapisDust(stack);
        }
        return matchesItemOrTag(stack, catalystTag);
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

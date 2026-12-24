package com.advera.avera.gear;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Carries the input's name, wear, enchantments and custom data across the upgrade. */
final class CopperUpgrade extends CustomRecipe {
    static final RecipeSerializer<CopperUpgrade> SERIALIZER =
            new SimpleCraftingRecipeSerializer<>(CopperUpgrade::new);

    CopperUpgrade(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private ItemStack result(CraftingContainer grid) {
        return Gear.upgrade(grid.getContainerSize(), grid::getItem);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        return !result(grid).isEmpty();
    }

    @Override
    public ItemStack assemble(
            CraftingContainer grid, net.minecraft.core.RegistryAccess registries) {
        return result(grid);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<CopperUpgrade> getSerializer() {
        return GearRegistration.UPGRADE.get();
    }
}

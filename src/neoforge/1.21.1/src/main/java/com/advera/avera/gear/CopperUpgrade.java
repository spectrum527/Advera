package com.advera.avera.gear;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Carries the input's name, wear, enchantments and custom data across the upgrade. */
final class CopperUpgrade extends CustomRecipe {
    static final RecipeSerializer<CopperUpgrade> SERIALIZER =
            new SimpleCraftingRecipeSerializer<>(CopperUpgrade::new);

    CopperUpgrade(CraftingBookCategory category) {
        super(category);
    }

    private ItemStack result(CraftingInput grid) {
        return Gear.upgrade(grid.size(), grid::getItem);
    }

    @Override
    public boolean matches(CraftingInput grid, Level level) {
        return !result(grid).isEmpty();
    }

    @Override
    public ItemStack assemble(
            CraftingInput grid, net.minecraft.core.HolderLookup.Provider registries) {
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

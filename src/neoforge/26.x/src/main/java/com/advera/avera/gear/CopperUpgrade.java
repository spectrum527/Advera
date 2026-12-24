package com.advera.avera.gear;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Carries the input's name, wear, enchantments and custom data across the upgrade. */
final class CopperUpgrade extends CustomRecipe {
    static final RecipeSerializer<CopperUpgrade> SERIALIZER =
            new RecipeSerializer<>(
                    com.mojang.serialization.MapCodec.unit(CopperUpgrade::new),
                    net.minecraft.network.codec.StreamCodec.unit(new CopperUpgrade()));

    CopperUpgrade() {
        super();
    }

    private ItemStack result(CraftingInput grid) {
        return Gear.upgrade(grid.size(), grid::getItem);
    }

    @Override
    public boolean matches(CraftingInput grid, Level level) {
        return !result(grid).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput grid) {
        return result(grid);
    }

    @Override
    public RecipeSerializer<CopperUpgrade> getSerializer() {
        return GearRegistration.UPGRADE.get();
    }
}

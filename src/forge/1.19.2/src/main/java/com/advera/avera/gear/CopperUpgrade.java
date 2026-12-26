package com.advera.avera.gear;

import com.advera.avera.common.gear.RadiantGear;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** The two-slot smithing table predates templates. */
final class CopperUpgrade extends UpgradeRecipe {
    static final int BASE_SLOT = 0;
    static final RecipeSerializer<CopperUpgrade> SERIALIZER =
            new SimpleRecipeSerializer<>(CopperUpgrade::new);

    CopperUpgrade(ResourceLocation id) {
        super(id, Ingredient.EMPTY, Ingredient.of(Gear.get(RadiantGear.INGOT)), ItemStack.EMPTY);
    }

    @Override
    public boolean matches(Container input, Level level) {
        return !assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(Container input) {
        return Gear.upgrade(ItemStack.EMPTY, input.getItem(BASE_SLOT), input.getItem(1));
    }

    @Override
    public boolean isIncomplete() {
        return false;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<CopperUpgrade> getSerializer() {
        return GearRegistration.UPGRADE.get();
    }
}

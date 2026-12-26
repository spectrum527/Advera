package com.advera.avera.gear;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Only an empty template slot can match this upgrade. */
final class CopperUpgrade implements SmithingRecipe {
    static final int BASE_SLOT = SmithingMenu.BASE_SLOT;
    private static final CopperUpgrade INSTANCE = new CopperUpgrade();
    static final RecipeSerializer<CopperUpgrade> SERIALIZER =
            new RecipeSerializer<>() {
                @Override
                public MapCodec<CopperUpgrade> codec() {
                    return MapCodec.unit(INSTANCE);
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, CopperUpgrade> streamCodec() {
                    return StreamCodec.unit(INSTANCE);
                }
            };

    private CopperUpgrade() {}

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        return !Gear.upgrade(input.template(), input.base(), input.addition()).isEmpty();
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        return Gear.upgrade(input.template(), input.base(), input.addition());
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return !stack.isEmpty() && Gear.isBase(GearRegistration.id(stack));
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return Gear.isAddition(stack);
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean isIncomplete() {
        return false;
    }

    @Override
    public RecipeSerializer<CopperUpgrade> getSerializer() {
        return GearRegistration.UPGRADE.get();
    }
}

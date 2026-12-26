package com.advera.avera.gear;

import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Only an empty template slot can match this upgrade. */
record CopperUpgrade(ResourceLocation id) implements SmithingRecipe {
    static final int BASE_SLOT = SmithingMenu.BASE_SLOT;
    static final RecipeSerializer<CopperUpgrade> SERIALIZER =
            new RecipeSerializer<>() {
                @Override
                public CopperUpgrade fromJson(ResourceLocation id, JsonObject json) {
                    return new CopperUpgrade(id);
                }

                @Override
                public CopperUpgrade fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
                    return new CopperUpgrade(id);
                }

                @Override
                public void toNetwork(FriendlyByteBuf buffer, CopperUpgrade recipe) {}
            };

    @Override
    public ResourceLocation getId() {
        return id;
    }

    private ItemStack result(Container input) {
        return Gear.upgrade(
                input.getItem(SmithingMenu.TEMPLATE_SLOT),
                input.getItem(BASE_SLOT),
                input.getItem(SmithingMenu.ADDITIONAL_SLOT));
    }

    @Override
    public boolean matches(Container input, Level level) {
        return !result(input).isEmpty();
    }

    @Override
    public ItemStack assemble(Container input, RegistryAccess registries) {
        return result(input);
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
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

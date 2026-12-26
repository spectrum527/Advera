package com.advera.avera.gear;

import com.advera.avera.common.gear.RadiantGear;
import com.advera.avera.platform.AveraPlatform;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Supply the smithing input sets that the server synchronizes to the client. */
final class CopperUpgrade extends SimpleSmithingRecipe {
    static final int BASE_SLOT = SmithingMenu.BASE_SLOT;
    // The unit stream codec must receive the same recipe that the data pack decoder returns.
    private static final CopperUpgrade INSTANCE = new CopperUpgrade();
    static final RecipeSerializer<CopperUpgrade> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    private CopperUpgrade() {
        super(new Recipe.CommonInfo(false));
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        return !assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input) {
        return Gear.upgrade(input.template(), input.base(), input.addition());
    }

    @Override
    public Optional<Ingredient> templateIngredient() {
        return Optional.empty();
    }

    @Override
    public Ingredient baseIngredient() {
        return Ingredient.of(
                RadiantGear.UPGRADES.keySet().stream()
                        .filter(Gear::isBase)
                        .map(AveraPlatform::findItem)
                        .filter(Objects::nonNull));
    }

    @Override
    public Optional<Ingredient> additionIngredient() {
        return Optional.of(Ingredient.of(Gear.get(RadiantGear.INGOT)));
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.createFromOptionals(
                List.of(templateIngredient(), Optional.of(baseIngredient()), additionIngredient()));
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

package com.advera.avera.gear;

import com.advera.avera.common.gear.RadiantGear;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.*;

/** Forge brewing accepts all three bottle types and never converts a mundane bottle. */
final class GearBrewing {
    private static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(ForgeRegistries.POTIONS, "avera");
    private static final Map<String, RegistryObject<Potion>> TYPES = new LinkedHashMap<>();

    static void install(IEventBus bus) {
        for (var brew : RadiantGear.BREWS) {
            register(brew, "", brew.duration(), 0);
            register(brew, "long_", brew.extended(), 0);
            register(brew, "strong_", brew.strong(), 1);
        }
        POTIONS.register(bus);
        bus.addListener(GearBrewing::setup);
    }

    private static void register(
            RadiantGear.Brew brew, String prefix, int duration, int amplifier) {
        var name = prefix + brew.name();
        TYPES.put(
                name,
                POTIONS.register(
                        name,
                        () ->
                                new Potion(
                                        "avera." + brew.name(),
                                        new MobEffectInstance(
                                                brew.name().equals("defense")
                                                        ? MobEffects.DAMAGE_RESISTANCE
                                                        : MobEffects.BAD_OMEN,
                                                duration,
                                                amplifier))));
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(
                () -> {
                    for (var brew : RadiantGear.BREWS) {
                        var base = TYPES.get(brew.name()).get();
                        BrewingRecipeRegistry.addRecipe(
                                new Mix(Potions.AWKWARD, Gear.get(brew.ingredient()), base));
                        BrewingRecipeRegistry.addRecipe(
                                new Mix(
                                        base,
                                        Items.REDSTONE,
                                        TYPES.get("long_" + brew.name()).get()));
                        BrewingRecipeRegistry.addRecipe(
                                new Mix(
                                        base,
                                        Items.GLOWSTONE_DUST,
                                        TYPES.get("strong_" + brew.name()).get()));
                    }
                });
    }

    private record Mix(Potion base, Item reagent, Potion result) implements IBrewingRecipe {
        public boolean isInput(ItemStack stack) {
            return stack.getItem() instanceof PotionItem && PotionUtils.getPotion(stack) == base;
        }

        public boolean isIngredient(ItemStack stack) {
            return stack.is(reagent);
        }

        public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
            return isInput(input) && isIngredient(ingredient)
                    ? PotionUtils.setPotion(new ItemStack(input.getItem()), result)
                    : ItemStack.EMPTY;
        }
    }
}

package com.advera.avera.gear;

import com.advera.avera.common.gear.RadiantGear;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.registries.*;

/** Register real potion types so vanilla handles the bottles, tipped arrows and their colors. */
final class GearBrewing {
    private static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(Registries.POTION, "avera");
    private static final Map<String, DeferredHolder<Potion, Potion>> TYPES = new LinkedHashMap<>();

    static void install(IEventBus bus) {
        for (var brew : RadiantGear.BREWS) {
            register(brew, "", brew.duration(), 0);
            register(brew, "long_", brew.extended(), 0);
            register(brew, "strong_", brew.strong(), 1);
        }
        POTIONS.register(bus);
        NeoForge.EVENT_BUS.addListener(GearBrewing::mix);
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
                                                        ? GearItems.resistance()
                                                        : MobEffects.BAD_OMEN,
                                                duration,
                                                amplifier))));
    }

    private static void mix(RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        for (var brew : RadiantGear.BREWS) {
            var base = TYPES.get(brew.name());
            builder.addMix(Potions.AWKWARD, Gear.get(brew.ingredient()), base);
            builder.addMix(base, Items.REDSTONE, TYPES.get("long_" + brew.name()));
            builder.addMix(base, Items.GLOWSTONE_DUST, TYPES.get("strong_" + brew.name()));
        }
    }
}

package com.advera.avera;

import com.advera.avera.gui.HighVoltageExecutionerScreen;
import com.advera.avera.gui.ManaAssemblerScreen;
import com.advera.avera.gui.ManaBombMakerScreen;
import com.advera.avera.gui.ManaCasterScreen;
import com.advera.avera.gui.ManaEnchantmentUpgraderScreen;
import com.advera.avera.gui.ManaFluidGeneratorScreen;
import com.advera.avera.gui.ManaQuencherScreen;
import com.advera.avera.gui.MoldPressScreen;
import com.advera.avera.gui.SolarManaConverterScreen;
import com.advera.avera.gui.ThermalManaConverterScreen;
import com.advera.avera.platform.AveraClientPlatform;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Client-only registration of all 10 machine screens and the Unstable Mana Bomb projectile
 * renderer.
 */
public final class AveraClientSetup {

    private AveraClientSetup() {}

    public static void install(IEventBus modBus) {
        modBus.addListener(AveraClientSetup::registerScreens);
        AveraClientPlatform.registerGearModels(modBus);
        AveraClientPlatform.registerThrownItemRenderer(
                modBus, AveraRegistries.UNSTABLE_MANA_BOMB_ENTITY);
        AveraClientPlatform.registerThrownItemRenderer(
                modBus, AveraRegistries.HEALING_SPRING_BOMB_ENTITY);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(
                AveraRegistries.SOLAR_MANA_CONVERTER_MENU.get(), SolarManaConverterScreen::new);
        event.register(
                AveraRegistries.THERMAL_MANA_CONVERTER_MENU.get(), ThermalManaConverterScreen::new);
        event.register(
                AveraRegistries.MANA_FLUID_GENERATOR_MENU.get(), ManaFluidGeneratorScreen::new);
        event.register(AveraRegistries.MOLD_PRESS_MENU.get(), MoldPressScreen::new);
        event.register(AveraRegistries.MANA_CASTER_MENU.get(), ManaCasterScreen::new);
        event.register(AveraRegistries.MANA_ASSEMBLER_MENU.get(), ManaAssemblerScreen::new);
        event.register(
                AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_MENU.get(),
                HighVoltageExecutionerScreen::new);
        event.register(AveraRegistries.MANA_QUENCHER_MENU.get(), ManaQuencherScreen::new);
        event.register(AveraRegistries.MANA_BOMB_MAKER_MENU.get(), ManaBombMakerScreen::new);
        event.register(
                AveraRegistries.MANA_ENCHANTMENT_UPGRADER_MENU.get(),
                ManaEnchantmentUpgraderScreen::new);
    }
}

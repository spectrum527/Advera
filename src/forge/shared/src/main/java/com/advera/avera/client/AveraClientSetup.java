package com.advera.avera.client;

import com.advera.avera.registry.AveraRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Forge 1.19.2 client setup registering all 10 Machine Screens, fluid render layers, and bomb
 * renderer.
 */
public final class AveraClientSetup {

    private AveraClientSetup() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(com.advera.avera.gear.GearModels::colors);
        modBus.addListener(AveraClientSetup::onClientSetup);
        modBus.addListener(AveraClientSetup::onRegisterRenderers);
    }

    @SuppressWarnings("deprecation")
    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(
                () -> {
                    com.advera.avera.gear.GearModels.register();
                    MenuScreens.register(
                            AveraRegistries.SOLAR_MANA_CONVERTER_MENU.get(),
                            AveraMachineScreens.SolarConverterScreen::new);
                    MenuScreens.register(
                            AveraRegistries.THERMAL_MANA_CONVERTER_MENU.get(),
                            AveraMachineScreens.ThermalConverterScreen::new);
                    MenuScreens.register(
                            AveraRegistries.MANA_FLUID_GENERATOR_MENU.get(),
                            AveraMachineScreens.ManaGeneratorScreen::new);
                    MenuScreens.register(
                            AveraRegistries.MOLD_PRESS_MENU.get(),
                            AveraMachineScreens.MoldPressScreen::new);
                    MenuScreens.register(
                            AveraRegistries.MANA_CASTER_MENU.get(),
                            AveraMachineScreens.ManaCasterScreen::new);
                    MenuScreens.register(
                            AveraRegistries.MANA_ASSEMBLER_MENU.get(),
                            AveraMachineScreens.ManaAssemblerScreen::new);
                    MenuScreens.register(
                            AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_MENU.get(),
                            HighVoltageExecutionerScreen::new);
                    MenuScreens.register(
                            AveraRegistries.MANA_QUENCHER_MENU.get(), ManaQuencherScreen::new);
                    MenuScreens.register(
                            AveraRegistries.MANA_BOMB_MAKER_MENU.get(),
                            AveraMachineScreens.ManaBombMakerScreen::new);
                    MenuScreens.register(
                            AveraRegistries.MANA_ENCHANTMENT_UPGRADER_MENU.get(),
                            ManaEnchantmentUpgraderScreen::new);

                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.INORGANIC_MANA.get(), RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.FLOWING_INORGANIC_MANA.get(), RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.RADIANT_COPPER_SOLUTION.get(),
                            RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.FLOWING_RADIANT_COPPER_SOLUTION.get(),
                            RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.ORGANIC_MANA.get(), RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.FLOWING_ORGANIC_MANA.get(), RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.UNSTABLE_MANA.get(), RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.FLOWING_UNSTABLE_MANA.get(), RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.HEALING_HOT_SPRING.get(), RenderType.translucent());
                    ItemBlockRenderTypes.setRenderLayer(
                            AveraRegistries.FLOWING_HEALING_HOT_SPRING.get(),
                            RenderType.translucent());
                });
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                AveraRegistries.UNSTABLE_MANA_BOMB_ENTITY.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(
                AveraRegistries.HEALING_SPRING_BOMB_ENTITY.get(), ThrownItemRenderer::new);
    }
}

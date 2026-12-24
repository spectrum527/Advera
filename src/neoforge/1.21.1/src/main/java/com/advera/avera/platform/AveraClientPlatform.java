package com.advera.avera.platform;

import com.advera.avera.common.AveraConstants;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client-only NeoForge 1.21.1 bindings for Advera. */
public final class AveraClientPlatform {
    public static void registerGearModels(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(com.advera.avera.gear.GearModels::colors);
        bus.addListener(com.advera.avera.gear.SaberRenderer::register);
        bus.addListener(
                (net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) ->
                        e.enqueueWork(com.advera.avera.gear.GearModels::register));
    }

    private AveraClientPlatform() {}

    public static void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    public static void registerFluidClientExtensions(IEventBus modBus, List<AveraFluidSpec> specs) {
        modBus.addListener(
                RegisterClientExtensionsEvent.class,
                event -> {
                    for (var spec : specs) {
                        event.registerFluidType(
                                new IClientFluidTypeExtensions() {
                                    @Override
                                    public ResourceLocation getStillTexture() {
                                        return ResourceLocation.fromNamespaceAndPath(
                                                AveraConstants.MOD_ID, spec.stillTexturePath());
                                    }

                                    @Override
                                    public ResourceLocation getFlowingTexture() {
                                        return ResourceLocation.fromNamespaceAndPath(
                                                AveraConstants.MOD_ID, spec.flowTexturePath());
                                    }

                                    @Override
                                    public int getTintColor() {
                                        return spec.tintArgb();
                                    }
                                },
                                spec.fluidType().get());
                    }
                });
    }

    public static <T extends Entity & ItemSupplier> void registerThrownItemRenderer(
            IEventBus modBus, Supplier<EntityType<T>> entityType) {
        modBus.addListener(
                EntityRenderersEvent.RegisterRenderers.class,
                event -> event.registerEntityRenderer(entityType.get(), ThrownItemRenderer::new));
    }
}

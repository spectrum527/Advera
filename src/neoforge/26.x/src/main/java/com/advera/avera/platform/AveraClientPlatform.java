package com.advera.avera.platform;

import com.advera.avera.common.AveraConstants;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Client-only NeoForge 26.x bindings for Advera. */
public final class AveraClientPlatform {
    public static void registerGearModels(IEventBus bus) {
        bus.addListener(
                net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent.class,
                com.advera.avera.gear.SaberRenderer::register);
    }

    private AveraClientPlatform() {}

    public static void sendToServer(CustomPacketPayload payload) {
        ClientPacketDistributor.sendToServer(payload);
    }

    public static void registerFluidClientExtensions(IEventBus modBus, List<AveraFluidSpec> specs) {
        modBus.addListener(
                RegisterFluidModelsEvent.class,
                event -> {
                    for (var spec : specs) {
                        var still =
                                new Material(
                                        Identifier.fromNamespaceAndPath(
                                                AveraConstants.MOD_ID, spec.stillTexturePath()));
                        var flow =
                                new Material(
                                        Identifier.fromNamespaceAndPath(
                                                AveraConstants.MOD_ID, spec.flowTexturePath()));
                        var model =
                                new FluidModel.Unbaked(
                                        still,
                                        flow,
                                        null,
                                        (FluidTintSource) state -> spec.tintArgb());
                        event.register(model, spec.sourceFluid(), spec.flowingFluid());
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

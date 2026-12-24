package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.PREFIX;

import com.advera.avera.compat.AetherGloveRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import net.neoforged.neoforge.common.NeoForge;

/** Client-side draw, reload, charge and guard predicates. */
public final class GearModels {
    private GearModels() {}

    /** Item model uses the gray metal of Aether's installed iron gloves. */
    public static void colors(RegisterColorHandlersEvent.Item event) {
        var gloves = Gear.ITEMS.get(PREFIX + "gloves");
        if (gloves != null)
            event.register(
                    (stack, index) -> index == 0 ? AetherGloveRenderer.COPPER : -1, gloves.get());
    }

    private static Object copper(Object argument) {
        if (!(argument instanceof MultiBufferSource buffers)) return argument;
        return (MultiBufferSource)
                type ->
                        new VertexConsumerWrapper(buffers.getBuffer(type)) {
                            @Override
                            public VertexConsumer setColor(int r, int g, int b, int a) {
                                int tint = AetherGloveRenderer.COPPER;
                                super.setColor(
                                        r, g * (tint >> 8 & 255) / 255, b * (tint & 255) / 255, a);
                                return this;
                            }
                        };
    }

    /** Install during queued client setup, after the items have been registered. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(
                EventPriority.LOWEST,
                (RenderLivingEvent.Pre<?, ?> event) ->
                        SaberHalo.begin(event.getEntity(), event.getPoseStack()));
        NeoForge.EVENT_BUS.addListener(
                (RenderLivingEvent.Post<?, ?> event) ->
                        SaberHalo.end(event.getEntity(), event.getPoseStack()));
        var gloves = Gear.ITEMS.get(PREFIX + "gloves");
        if (gloves != null) AetherGloveRenderer.install(gloves.get(), GearModels::copper);
        ItemProperties.register(
                Gear.get("quantum_saber"),
                ResourceLocation.fromNamespaceAndPath("avera", "saber_active"),
                (stack, level, user, seed) -> SaberData.active(stack) ? 1f : 0f);
        for (String kind : List.of("bow", "crossbow", "shield", "trident")) {
            var item = Gear.get(PREFIX + kind);
            ItemProperties.register(
                    item,
                    ResourceLocation.fromNamespaceAndPath("avera", "using"),
                    (s, l, user, seed) -> user != null && user.getUseItem() == s ? 1f : 0f);
            if (kind.equals("bow") || kind.equals("crossbow")) {
                ItemProperties.register(
                        item,
                        ResourceLocation.fromNamespaceAndPath("avera", "draw"),
                        (s, l, user, seed) ->
                                user == null || user.getUseItem() != s
                                        ? 0f
                                        : user.getTicksUsingItem()
                                                / (kind.equals("bow")
                                                        ? 20f
                                                        : Math.max(
                                                                1f,
                                                                CrossbowItem.getChargeDuration(
                                                                        s, user))));
            }
            if (kind.equals("crossbow")) {
                ItemProperties.register(
                        item,
                        ResourceLocation.fromNamespaceAndPath("avera", "loaded"),
                        (s, l, user, seed) -> CrossbowItem.isCharged(s) ? 1f : 0f);
                ItemProperties.register(
                        item,
                        ResourceLocation.fromNamespaceAndPath("avera", "rocket"),
                        (s, l, user, seed) ->
                                s.getOrDefault(
                                                        net.minecraft.core.component.DataComponents
                                                                .CHARGED_PROJECTILES,
                                                        net.minecraft.world.item.component
                                                                .ChargedProjectiles.EMPTY)
                                                .contains(Items.FIREWORK_ROCKET)
                                        ? 1f
                                        : 0f);
            }
        }
    }
}

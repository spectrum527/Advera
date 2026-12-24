package com.advera.avera.gear;

import com.advera.avera.common.gear.SaberMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Client-only binding for the 1.21.1 item renderer. */
public final class SaberRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath("neoforge", "textures/white.png");
    private static final RenderType METAL = RenderType.entitySolid(WHITE);
    private static final RenderType CORE = RenderType.beaconBeam(WHITE, false);
    private static final RenderType HALO = RenderType.beaconBeam(WHITE, true);

    private SaberRenderer() {
        super(
                Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                Minecraft.getInstance().getEntityModels());
    }

    /** Register the custom model only for the saber. */
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(
                new IClientItemExtensions() {
                    private SaberRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) renderer = new SaberRenderer();
                        return renderer;
                    }
                },
                Gear.get("quantum_saber"));
    }

    @Override
    public void renderByItem(
            ItemStack item,
            ItemDisplayContext display,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        poses.pushPose();
        try {
            poses.translate(.5f, .5f, .5f);
            poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
            var metal = ItemRenderer.getFoilBufferDirect(buffers, METAL, true, item.hasFoil());
            SaberMesh.hilt(SaberVertices.vertices(poses.last(), metal, light, overlay));
            if (SaberData.active(item)) {
                SaberVertices.core(poses.last(), buffers.getBuffer(CORE), LightTexture.FULL_BRIGHT);
                var pose = poses.last();
                SaberHalo.draw(
                        poses,
                        () ->
                                SaberVertices.halo(
                                        pose,
                                        buffers.getBuffer(HALO),
                                        LightTexture.FULL_BRIGHT,
                                        display == ItemDisplayContext.GUI));
            }
        } finally {
            poses.popPose();
        }
    }
}

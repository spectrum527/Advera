package com.advera.avera.gear;

import com.advera.avera.common.gear.SaberMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Forge's two display context types share the same material passes. */
abstract class SaberRenderBase extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WHITE =
            new ResourceLocation("forge", "textures/white.png");
    private static final RenderType METAL = RenderType.entitySolid(WHITE);
    private static final RenderType CORE = RenderType.beaconBeam(WHITE, false);
    private static final RenderType HALO = RenderType.beaconBeam(WHITE, true);

    SaberRenderBase() {
        super(
                Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                Minecraft.getInstance().getEntityModels());
    }

    static final class Extension implements IClientItemExtensions {
        private SaberRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new SaberRenderer();
            return renderer;
        }
    }

    final void draw(
            ItemStack item,
            boolean gui,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        poses.pushPose();
        try {
            poses.translate(0.5, 0.5, 0.5);
            poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
            var pose = poses.last();
            var metal = ItemRenderer.getFoilBufferDirect(buffers, METAL, true, item.hasFoil());
            SaberMesh.hilt(vertices(pose, metal, light, overlay));
            if (SaberData.active(item)) {
                SaberMesh.core(
                        vertices(
                                pose,
                                buffers.getBuffer(CORE),
                                LightTexture.FULL_BRIGHT,
                                OverlayTexture.NO_OVERLAY));
                SaberHalo.draw(
                        poses,
                        () -> {
                            var glow =
                                    vertices(
                                            pose,
                                            buffers.getBuffer(HALO),
                                            LightTexture.FULL_BRIGHT,
                                            OverlayTexture.NO_OVERLAY);
                            halo(glow, pose, gui);
                        });
            }
        } finally {
            poses.popPose();
        }
    }

    abstract void halo(SaberMesh.Sink out, PoseStack.Pose pose, boolean gui);

    private static SaberMesh.Sink vertices(
            PoseStack.Pose pose, VertexConsumer target, int light, int overlay) {
        return (x, y, z, color, nx, ny, nz) ->
                target.vertex(pose.pose(), x, y, z)
                        .color(color)
                        .uv(.5f, .5f)
                        .overlayCoords(overlay)
                        .uv2(light)
                        .normal(pose.normal(), nx, ny, nz)
                        .endVertex();
    }
}

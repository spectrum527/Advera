package com.advera.avera.gear;

import com.advera.avera.common.gear.SaberMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

final class SaberRenderer extends SaberRenderBase {
    @Override
    public void renderByItem(
            ItemStack item,
            ItemDisplayContext display,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        draw(item, display == ItemDisplayContext.GUI, poses, buffers, light, overlay);
    }

    @Override
    void halo(SaberMesh.Sink out, PoseStack.Pose pose, boolean gui) {
        if (gui) SaberMesh.halo(out, 0, 0, 10000);
        else {
            var eye = new Matrix4f(pose.pose()).invert();
            SaberMesh.halo(out, eye.m30(), eye.m31(), eye.m32());
        }
    }
}

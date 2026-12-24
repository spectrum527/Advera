package com.advera.avera.gear;

import com.advera.avera.common.gear.SaberMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.world.item.ItemStack;

final class SaberRenderer extends SaberRenderBase {
    @Override
    public void renderByItem(
            ItemStack item,
            TransformType display,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        draw(item, display == TransformType.GUI, poses, buffers, light, overlay);
    }

    @Override
    void halo(SaberMesh.Sink out, PoseStack.Pose pose, boolean gui) {
        if (gui) SaberMesh.halo(out, 0, 0, 10000);
        else {
            var inverse = pose.pose().copy();
            inverse.invert();
            var eye = new Vector4f(0, 0, 0, 1);
            eye.transform(inverse);
            SaberMesh.halo(out, eye.x(), eye.y(), eye.z());
        }
    }
}

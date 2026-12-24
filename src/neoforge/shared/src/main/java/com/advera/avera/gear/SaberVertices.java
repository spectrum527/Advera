package com.advera.avera.gear;

import com.advera.avera.common.gear.SaberMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/** Adapt the model-space mesh to the vertex format shared by NeoForge clients. */
final class SaberVertices {
    private SaberVertices() {}

    static SaberMesh.Sink vertices(
            PoseStack.Pose pose, VertexConsumer target, int light, int overlay) {
        return (x, y, z, color, nx, ny, nz) ->
                target.addVertex(pose, x, y, z)
                        .setColor(color)
                        .setUv(.5f, .5f)
                        .setOverlay(overlay)
                        .setLight(light)
                        .setNormal(pose, nx, ny, nz);
    }

    static void core(PoseStack.Pose pose, VertexConsumer target, int fullBright) {
        SaberMesh.core(vertices(pose, target, fullBright, OverlayTexture.NO_OVERLAY));
    }

    static void halo(PoseStack.Pose pose, VertexConsumer target, int fullBright, boolean gui) {
        var out = vertices(pose, target, fullBright, OverlayTexture.NO_OVERLAY);
        if (gui) SaberMesh.halo(out, 0, 0, 10000);
        else {
            var eye = new Matrix4f(pose.pose()).invert();
            SaberMesh.halo(out, eye.m30(), eye.m31(), eye.m32());
        }
    }
}

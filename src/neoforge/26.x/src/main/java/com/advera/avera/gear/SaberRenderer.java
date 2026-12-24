package com.advera.avera.gear;

import com.advera.avera.common.gear.SaberMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** 26.x special item model. Capture only the active flag for deferred rendering. */
public final class SaberRenderer implements SpecialModelRenderer<Boolean> {
    private static final Identifier WHITE =
            Identifier.fromNamespaceAndPath("neoforge", "textures/white.png");

    private record Model() implements SpecialModelRenderer.Unbaked<Boolean> {
        private static final MapCodec<Model> CODEC = MapCodec.unit(new Model());

        @Override
        public MapCodec<Model> type() {
            return CODEC;
        }

        @Override
        public SaberRenderer bake(BakingContext context) {
            return new SaberRenderer();
        }
    }

    /** Make the special model available to item definitions. */
    public static void register(RegisterSpecialModelRendererEvent event) {
        event.register(Identifier.fromNamespaceAndPath("avera", "quantum_saber"), Model.CODEC);
    }

    @Override
    public Boolean extractArgument(ItemStack item) {
        return SaberData.active(item);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        for (float x : new float[] {.35f, .65f})
            for (float y : new float[] {-.125f, 1.45f})
                for (float z : new float[] {.35f, .65f}) out.accept(new Vector3f(x, y, z));
    }

    @Override
    public void submit(
            Boolean active,
            PoseStack poses,
            SubmitNodeCollector collector,
            int light,
            int overlay,
            boolean foil,
            int outline) {
        poses.pushPose();
        try {
            poses.translate(.5f, .5f, .5f);
            poses.scale(1 / 16f, 1 / 16f, 1 / 16f);
            collector.submitCustomGeometry(
                    poses,
                    RenderTypes.entitySolid(WHITE),
                    (pose, vertices) ->
                            SaberMesh.hilt(SaberVertices.vertices(pose, vertices, light, overlay)));
            if (Boolean.TRUE.equals(active)) {
                collector.submitCustomGeometry(
                        poses,
                        RenderTypes.beaconBeam(WHITE, false),
                        (pose, vertices) ->
                                SaberVertices.core(pose, vertices, LightCoordsUtil.FULL_BRIGHT));
                collector.submitCustomGeometry(
                        poses,
                        RenderTypes.beaconBeam(WHITE, true),
                        (pose, vertices) ->
                                SaberVertices.halo(
                                        pose, vertices, LightCoordsUtil.FULL_BRIGHT, false));
            }
        } finally {
            poses.popPose();
        }
    }
}

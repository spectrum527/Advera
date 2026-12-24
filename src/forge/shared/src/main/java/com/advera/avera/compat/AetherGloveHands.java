package com.advera.avera.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Method;
import java.util.function.UnaryOperator;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.common.MinecraftForge;
import org.slf4j.LoggerFactory;

/** Curios' renderer interface does not expose Aether's separate first-person method. */
public final class AetherGloveHands {
    private AetherGloveHands() {}

    private static boolean failed;

    /** Bind only when both the native renderer and the glove slot API are available. */
    public static void install(Item item, UnaryOperator<Object> tint) {
        var renderer = AetherGloveRenderer.install(item, tint);
        if (renderer == null) return;
        try {
            var gloves =
                    Class.forName("com.aetherteam.aether.item.EquipmentUtil")
                            .getMethod("getGloves", LivingEntity.class);
            var slot = gloves.getReturnType();
            var context = slot.getMethod("slotContext");
            var render =
                    renderer.rendererType()
                            .getMethod(
                                    "renderFirstPerson",
                                    ItemStack.class,
                                    PoseStack.class,
                                    MultiBufferSource.class,
                                    int.class,
                                    AbstractClientPlayer.class,
                                    HumanoidArm.class);
            var hands =
                    new Hands(
                            item,
                            renderer,
                            gloves,
                            slot.getMethod("stack"),
                            context,
                            context.getReturnType().getMethod("visible"),
                            render);
            MinecraftForge.EVENT_BUS.addListener(hands::draw);
        } catch (ReflectiveOperationException | LinkageError e) {
            LoggerFactory.getLogger(AetherGloveHands.class)
                    .warn("Aether first-person glove API unavailable", e);
        }
    }

    private record Hands(
            Item item,
            AetherGloveRenderer renderer,
            Method gloves,
            Method stack,
            Method context,
            Method visible,
            Method render) {
        void draw(RenderArmEvent event) {
            var delegate = renderer.current();
            if (failed || delegate == null || event.getPlayer().isInvisible()) return;
            try {
                var slot = gloves.invoke(null, event.getPlayer());
                if (slot == null) return;
                var worn = (ItemStack) stack.invoke(slot);
                if (!worn.is(item) || !Boolean.TRUE.equals(visible.invoke(context.invoke(slot))))
                    return;
                var poses = event.getPoseStack();
                poses.pushPose();
                try {
                    render.invoke(
                            delegate,
                            worn,
                            poses,
                            renderer.tinted(event.getMultiBufferSource()),
                            event.getPackedLight(),
                            event.getPlayer(),
                            event.getArm());
                } finally {
                    poses.popPose();
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                failed = true;
                LoggerFactory.getLogger(AetherGloveHands.class)
                        .warn("Unable to render Aether gloves in first person", e);
            }
        }
    }
}

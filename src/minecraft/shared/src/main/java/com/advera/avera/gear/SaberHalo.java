package com.advera.avera.gear;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The transparent rim must blend over equipment rendered after the hand layer. */
final class SaberHalo {
    private record Pending(int entityId, List<Runnable> draws) {}

    // Render-thread only. Weak keys avoid retaining a render stack if another mod cancels a draw.
    private static final Map<PoseStack, Pending> PENDING = new WeakHashMap<>();

    private SaberHalo() {}

    static void begin(LivingEntity entity, PoseStack poses) {
        if (lit(entity.getMainHandItem()) || lit(entity.getOffhandItem()))
            PENDING.put(poses, new Pending(entity.getId(), new ArrayList<>(2)));
    }

    private static boolean lit(ItemStack item) {
        return item.getItem() instanceof QuantumSaber && SaberData.active(item);
    }

    static void draw(PoseStack poses, Runnable pass) {
        var pending = PENDING.get(poses);
        if (pending == null) pass.run();
        else pending.draws().add(pass);
    }

    static void end(LivingEntity entity, PoseStack poses) {
        var pending = PENDING.get(poses);
        if (pending != null && pending.entityId() == entity.getId()) {
            PENDING.remove(poses);
            pending.draws().forEach(Runnable::run);
        }
    }
}

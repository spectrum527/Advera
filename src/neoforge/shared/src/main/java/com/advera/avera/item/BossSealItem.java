package com.advera.avera.item;

import com.advera.avera.api.BossSealDefinition;
import com.advera.avera.api.BossSealRegistry;
import com.advera.avera.api.BossSpawnHook;
import com.advera.avera.platform.AveraItemBase;
import com.advera.avera.platform.AveraPlatform;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * BOSS rematch seal (8 Twilight Forest + 3 Aether seals, plus any custom registrations in {@link
 * BossSealRegistry}).
 *
 * <p>Active only when the corresponding optional adventure mod is loaded (if required) and the
 * target boss entity exists in the registry; respects {@link BossSpawnHook} callbacks, finalizes
 * spawn cleanly, and consumes one seal on success.
 */
public class BossSealItem extends AveraItemBase {

    private final String requiredMod;
    private final String bossEntityId;

    public BossSealItem(Properties properties, String requiredMod, String bossEntityId) {
        super(properties.stacksTo(16));
        this.requiredMod = requiredMod;
        this.bossEntityId = bossEntityId;
    }

    public String requiredMod() {
        return requiredMod;
    }

    public String bossEntityId() {
        return bossEntityId;
    }

    protected BossSealDefinition resolveDefinition(ItemStack stack) {
        String sealId = AveraPlatform.itemId(stack);
        if (!sealId.isEmpty()) {
            var registered = BossSealRegistry.findBySealItemId(sealId);
            if (registered.isPresent()) {
                return registered.get();
            }
        }
        return new BossSealDefinition(
                sealId.isEmpty() ? "avera:boss_seal" : sealId, requiredMod, bossEntityId);
    }

    private static boolean isModRequirementMet(String reqMod) {
        return reqMod == null || reqMod.isBlank() || AveraPlatform.isModLoaded(reqMod);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockPos spawnPos = context.getClickedPos().relative(context.getClickedFace());
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        BossSealDefinition def = resolveDefinition(stack);
        if (!isModRequirementMet(def.requiredMod())
                || !AveraPlatform.entityExists(def.entityId())) {
            if (player != null) {
                AveraPlatform.sendActionBar(
                        player,
                        Component.translatable("tooltip.avera.seal.mod_missing")
                                .withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        }
        if (!hasOpenClearance(server, spawnPos)) {
            if (player != null) {
                AveraPlatform.sendActionBar(
                        player,
                        Component.translatable("tooltip.avera.seal.use")
                                .withStyle(ChatFormatting.GOLD));
            }
            return InteractionResult.FAIL;
        }
        var spawnCtx =
                new BossSpawnHook.BossSpawnContext(
                        def.sealItemId(),
                        def.entityId(),
                        def.requiredMod(),
                        AveraPlatform.dimensionId(server),
                        spawnPos.getX(),
                        spawnPos.getY(),
                        spawnPos.getZ(),
                        server,
                        player);
        if (!BossSealRegistry.allowSpawn(spawnCtx)) {
            return InteractionResult.FAIL;
        }
        Entity spawned = AveraPlatform.spawnEntityReturning(server, def.entityId(), spawnPos);
        if (spawned == null) {
            return InteractionResult.FAIL;
        }
        BossSealRegistry.firePostSpawn(spawnCtx, spawned);
        server.playSound(null, spawnPos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.7F, 1.1F);
        server.sendParticles(
                ParticleTypes.PORTAL,
                spawnPos.getX() + 0.5,
                spawnPos.getY() + 1.0,
                spawnPos.getZ() + 0.5,
                32,
                0.8,
                1.0,
                0.8,
                0.15);
        if (player == null || !player.isCreative()) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    private static boolean hasOpenClearance(ServerLevel level, BlockPos center) {
        for (int dy = 0; dy <= 2; dy++) {
            BlockPos check = center.above(dy);
            if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void appendTooltip(ItemStack stack, Consumer<Component> tooltip) {
        BossSealDefinition def = resolveDefinition(stack);
        if (isModRequirementMet(def.requiredMod()) && AveraPlatform.entityExists(def.entityId())) {
            tooltip.accept(
                    Component.translatable("tooltip.avera.seal.use")
                            .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.accept(
                    Component.translatable("tooltip.avera.seal.mod_missing")
                            .withStyle(ChatFormatting.RED));
        }
    }
}

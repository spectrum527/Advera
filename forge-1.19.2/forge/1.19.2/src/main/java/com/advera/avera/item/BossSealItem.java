package com.advera.avera.item;

import com.advera.avera.bridge.AveraBridgePlatform;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * BOSS rematch summoning seal (8 Twilight Forest + 3 Aether seals), strictly guarded by {@link
 * ModList#isLoaded(String)} and runtime entity registry lookup with zero compile-time adventure mod
 * dependencies.
 */
public final class BossSealItem extends Item {

    private final String requiredMod;
    private final String targetEntityId;

    public BossSealItem(String requiredMod, String targetEntityId, Properties properties) {
        super(properties.stacksTo(16));
        this.requiredMod = requiredMod;
        this.targetEntityId = targetEntityId;
    }

    public String requiredMod() {
        return requiredMod;
    }

    public String targetEntityId() {
        return targetEntityId;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (!ModList.get().isLoaded(requiredMod)) {
            if (!level.isClientSide && player != null) {
                player.displayClientMessage(
                        Component.translatable("tooltip.avera.seal.mod_missing")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            return InteractionResult.FAIL;
        }
        EntityType<?> entityType = AveraBridgePlatform.findEntityType(targetEntityId);
        if (entityType == null) {
            if (!level.isClientSide && player != null) {
                player.displayClientMessage(
                        Component.translatable("tooltip.avera.seal.mod_missing")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            return InteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }

        BlockPos spawnPos = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (!server.noCollision(
                entityType.getAABB(
                        spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5))) {
            spawnPos = spawnPos.above();
            if (!server.noCollision(
                    entityType.getAABB(
                            spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5))) {
                return InteractionResult.FAIL;
            }
        }

        Entity boss = entityType.create(server);
        if (boss == null) {
            return InteractionResult.FAIL;
        }
        boss.moveTo(
                spawnPos.getX() + 0.5,
                spawnPos.getY(),
                spawnPos.getZ() + 0.5,
                level.random.nextFloat() * 360.0F,
                0.0F);
        if (boss instanceof Mob mob) {
            mob.finalizeSpawn(
                    server,
                    server.getCurrentDifficultyAt(spawnPos),
                    MobSpawnType.SPAWN_EGG,
                    null,
                    null);
        }
        if (!server.addFreshEntity(boss)) {
            return InteractionResult.FAIL;
        }

        server.playSound(null, spawnPos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.7F, 1.1F);
        server.sendParticles(
                ParticleTypes.PORTAL,
                spawnPos.getX() + 0.5,
                spawnPos.getY() + 1.0,
                spawnPos.getZ() + 0.5,
                40,
                0.8,
                0.8,
                0.8,
                0.2);

        if (player == null || !player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (ModList.get().isLoaded(requiredMod)) {
            tooltip.add(
                    Component.translatable("tooltip.avera.seal.use")
                            .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(
                    Component.translatable("tooltip.avera.seal.mod_missing")
                            .withStyle(ChatFormatting.RED));
        }
    }
}

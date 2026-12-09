package com.advera.avera.item;

import com.advera.avera.AveraConfig;
import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.platform.AveraItemBase;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Healing Spring Bomb ({@code avera:healing_spring_bomb}): stack 16, 15t throw cooldown, zero block
 * damage, 4-block radius friendly healing and Poison/Wither/fire cleansing that strictly excludes
 * hostile mobs, armor stands, and {@code #avera:healing_spring_blacklist}.
 */
public final class HealingSpringBombItem extends AveraItemBase {

    public HealingSpringBombItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    protected boolean onItemUse(Level level, Player player, InteractionHand hand, ItemStack stack) {
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.SNOWBALL_THROW,
                SoundSource.PLAYERS,
                0.7F,
                0.85F + level.getRandom().nextFloat() * 0.25F);
        int cooldown =
                Math.max(
                        AveraConstants.HEALING_BOMB_COOLDOWN_TICKS,
                        AveraConfig.bombCooldownTicks());
        AveraPlatform.addCooldown(player, stack, cooldown);
        if (!level.isClientSide()) {
            HealingSpringBombEntity bomb =
                    new HealingSpringBombEntity(
                            AveraRegistries.HEALING_SPRING_BOMB_ENTITY.get(),
                            player,
                            level,
                            stack.copyWithCount(1));
            bomb.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.35F, 1.0F);
            level.addFreshEntity(bomb);
        }
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        return true;
    }
}

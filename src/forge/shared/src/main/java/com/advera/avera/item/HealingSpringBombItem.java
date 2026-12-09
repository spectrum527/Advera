package com.advera.avera.item;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.config.AveraConfig;
import com.advera.avera.entity.HealingSpringBombEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Throwable Healing Spring Bomb ({@code avera:healing_spring_bomb}, stack 16, 15t cooldown). */
public final class HealingSpringBombItem extends Item {

    public HealingSpringBombItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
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
        if (cooldown > 0) {
            player.getCooldowns().addCooldown(this, cooldown);
        }
        if (!level.isClientSide) {
            HealingSpringBombEntity bomb = new HealingSpringBombEntity(level, player);
            bomb.setItem(stack);
            bomb.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.35F, 1.0F);
            level.addFreshEntity(bomb);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}

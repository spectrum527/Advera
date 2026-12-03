package com.advera.avera.item;

import com.advera.avera.AveraConfig;
import com.advera.avera.AveraRegistries;
import com.advera.avera.platform.AveraItemBase;
import com.advera.avera.platform.AveraPlatform;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Unstable Mana Bomb ({@code avera:unstable_mana_bomb}): stack 16, 15t throw cooldown, zero block
 * damage, 4-block radius 30->6 armor-bypassing magic damage sparing tamed pets.
 */
public final class UnstableManaBombItem extends AveraItemBase {

    public UnstableManaBombItem(Properties properties) {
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
                SoundSource.NEUTRAL,
                0.7F,
                0.6F + level.getRandom().nextFloat() * 0.2F);
        AveraPlatform.addCooldown(player, stack, AveraConfig.bombCooldownTicks());
        if (!level.isClientSide()) {
            UnstableManaBombEntity bomb =
                    new UnstableManaBombEntity(
                            AveraRegistries.UNSTABLE_MANA_BOMB_ENTITY.get(),
                            player,
                            level,
                            stack.copyWithCount(1));
            bomb.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
            level.addFreshEntity(bomb);
        }
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        return true;
    }

    @Override
    protected void appendTooltip(ItemStack stack, Consumer<Component> tooltip) {
        tooltip.accept(
                Component.translatable("tooltip.avera.bomb.desc")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}

package com.advera.avera.gear;

import com.advera.avera.common.gear.RadiantGear;
import com.machinera.mhera.content.PortableEquipment;
import com.machinera.mhera.power.EuItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** One non-damageable electric tool. Machinera's portable item contract uses whole FE in 4.x. */
abstract class QuantumSaber extends Item implements EuItem {
    private static final PortableEquipment BATTERY = PortableEquipment.NANO_SABER;
    private static final int START_FE = 16;
    private static final int IDLE_PERIOD = 16;
    private static final int IDLE_FE = 256;
    private static final int HIT_FE = 1600;

    QuantumSaber(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public double getStoredEu(ItemStack stack) {
        return BATTERY.stored(SaberData.charge(stack));
    }

    @Override
    public void setStoredEu(ItemStack stack, double value) {
        int charge = (int) BATTERY.stored(value);
        SaberData.charge(stack, charge);
        if (charge == 0) SaberData.active(stack, false);
    }

    @Override
    public double getMaxEu(ItemStack stack) {
        return BATTERY.capacity;
    }

    @Override
    public double getTransferLimit(ItemStack stack) {
        return BATTERY.rate;
    }

    @Override
    public int getEuTier(ItemStack stack) {
        return BATTERY.tier;
    }

    @Override
    public double chargeEu(ItemStack stack, double offer, int tier) {
        if (stack.getCount() != 1) return 0;
        double stored = getStoredEu(stack);
        int amount = (int) BATTERY.chargeAmount(offer, stored, tier);
        if (amount > 0) setStoredEu(stack, stored + amount);
        return amount;
    }

    final boolean toggle(ItemStack stack, Level level, Player player) {
        if (player.isSpectator()) return false;
        boolean enable = !SaberData.active(stack);
        if (enable && !player.isCreative() && getStoredEu(stack) < START_FE) {
            if (player instanceof ServerPlayer serverPlayer)
                serverPlayer.sendSystemMessage(
                        Component.translatable("message.avera.saber.empty"), true);
            return false;
        }
        if (!level.isClientSide()) SaberData.active(stack, enable);
        return true;
    }

    final void tickBlade(ItemStack stack, Level level, Entity holder) {
        if (holder instanceof ServerPlayer player
                && !player.isCreative()
                && level.getGameTime() % IDLE_PERIOD == 0
                && SaberData.active(stack)
                && !spendEu(stack, IDLE_FE)) SaberData.active(stack, false);
    }

    static void hit(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof QuantumSaber saber
                && SaberData.active(stack)
                && !player.isCreative()) {
            if (!saber.spendEu(stack, HIT_FE)) SaberData.active(stack, false);
        }
    }

    final int damage(ItemStack stack) {
        return SaberData.active(stack) && getStoredEu(stack) >= HIT_FE
                ? RadiantGear.SABER_DAMAGE
                : 4;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getStoredEu(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.round(13 * getStoredEu(stack) / BATTERY.capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4AE5FF;
    }

    @Override
    public boolean shouldCauseReequipAnimation(
            ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    static void tooltip(ItemStack stack, List<Component> lines) {
        if (!(stack.getItem() instanceof QuantumSaber saber)) return;
        lines.add(
                Component.translatable(
                                "tooltip.avera.saber.charge",
                                (int) saber.getStoredEu(stack),
                                BATTERY.capacity)
                        .withStyle(ChatFormatting.AQUA));
        lines.add(
                Component.translatable(
                                SaberData.active(stack)
                                        ? "tooltip.avera.saber.on"
                                        : "tooltip.avera.saber.off")
                        .withStyle(ChatFormatting.GRAY));
    }
}

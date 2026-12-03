package com.advera.avera.enchantment;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.quench.QuencherEngine;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Forge 1.19.2 exclusive Mana Quencher enchantment base used for {@code avera:arcane_strike} and
 * {@code avera:decay}.
 *
 * <p>Unobtainable from enchanting tables, villager trades, loot chests, or enchanted books; both
 * enchantments coexist with each other and with all vanilla damage enchantments.
 */
public final class AveraQuenchEnchantment extends Enchantment {

    public AveraQuenchEnchantment() {
        super(
                Rarity.VERY_RARE,
                EnchantmentCategory.WEAPON,
                new EquipmentSlot[] {EquipmentSlot.MAINHAND});
    }

    @Override
    public int getMaxLevel() {
        return QuencherEngine.MAX_LEVEL;
    }

    @Override
    public boolean isDiscoverable() {
        return false;
    }

    @Override
    public boolean isTradeable() {
        return false;
    }

    @Override
    public boolean isAllowedOnBooks() {
        return false;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        return !stack.isEmpty() && stack.is(AveraBridgePlatform.QUENCH_WEAPON_TAG);
    }

    @Override
    protected boolean checkCompatibility(Enchantment other) {
        return super.checkCompatibility(other);
    }
}

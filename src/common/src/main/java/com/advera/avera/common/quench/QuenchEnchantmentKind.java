package com.advera.avera.common.quench;

import com.advera.avera.common.AveraConstants;

/** Exclusive weapon enchantments applied sequentially by the Mana Quencher. */
public enum QuenchEnchantmentKind {
    ARCANE_STRIKE(AveraConstants.ARCANE_STRIKE_ID),
    DECAY(AveraConstants.DECAY_ID);

    private final String enchantmentId;

    QuenchEnchantmentKind(String enchantmentId) {
        this.enchantmentId = enchantmentId;
    }

    /** Returns the full registry ID ({@code avera:arcane_strike} or {@code avera:decay}). */
    public String enchantmentId() {
        return enchantmentId;
    }
}

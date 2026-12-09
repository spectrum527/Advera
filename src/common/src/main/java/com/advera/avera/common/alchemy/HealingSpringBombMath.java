package com.advera.avera.common.alchemy;

import com.advera.avera.common.AveraConstants;

/**
 * Pure Java target-filtering and radius math for Healing Spring Bombs ({@code
 * avera:healing_spring_bomb}).
 *
 * <p>Mirrors {@code avera:healing_hot_spring}'s strict non-hostile contract: heals friendly
 * entities within {@value AveraConstants#HEALING_BOMB_RADIUS} blocks (instant {@value
 * AveraConstants#HEALING_BOMB_INSTANT_HEAL} HP, Regeneration II for {@value
 * AveraConstants#HEALING_BOMB_REGEN_DURATION_TICKS} ticks, extinguishes fire, and cleanses Poison
 * and Wither), while NEVER healing hostile {@code Enemy} mobs, armor stands, or entities matching
 * {@code #avera:healing_spring_blacklist}.
 */
public final class HealingSpringBombMath {

    public static final double DEFAULT_RADIUS = AveraConstants.HEALING_BOMB_RADIUS;
    public static final float INSTANT_HEAL_AMOUNT = AveraConstants.HEALING_BOMB_INSTANT_HEAL;
    public static final int REGEN_DURATION_TICKS = AveraConstants.HEALING_BOMB_REGEN_DURATION_TICKS;
    public static final int REGEN_AMPLIFIER = AveraConstants.HEALING_BOMB_REGEN_AMPLIFIER;

    private HealingSpringBombMath() {}

    /**
     * Checks whether a living entity at {@code distance} blocks from detonation should be healed
     * and cleansed by a Healing Spring Bomb.
     *
     * @param isEnemy whether the entity implements {@code Enemy} (hostile mob)
     * @param isHealingBlacklisted whether the entity matches {@code
     *     #avera:healing_spring_blacklist}
     * @param isArmorStand whether the entity is an armor stand
     * @param distance Euclidean distance from detonation point in blocks
     * @param radius effect radius in blocks
     * @return {@code true} iff the entity is eligible to receive healing and cleansing
     */
    public static boolean shouldHealEntity(
            boolean isEnemy,
            boolean isHealingBlacklisted,
            boolean isArmorStand,
            double distance,
            double radius) {
        if (isEnemy || isHealingBlacklisted || isArmorStand) {
            return false;
        }
        if (radius <= 0.0 || Double.isNaN(distance) || distance < 0.0) {
            return false;
        }
        return distance <= radius;
    }

    /** Convenience overload using {@link #DEFAULT_RADIUS}. */
    public static boolean shouldHealEntity(
            boolean isEnemy, boolean isHealingBlacklisted, boolean isArmorStand, double distance) {
        return shouldHealEntity(
                isEnemy, isHealingBlacklisted, isArmorStand, distance, DEFAULT_RADIUS);
    }
}

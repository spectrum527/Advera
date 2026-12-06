package com.advera.avera.common.alchemy;

import com.advera.avera.common.config.AveraConfigDefaults;

/**
 * Pure Java damage falloff and target filtering math for Unstable Mana Bombs ({@code
 * avera:unstable_mana_bomb}).
 *
 * <p>Bombs never break blocks and deal pure armor-bypassing magic damage ({@code
 * avera:unstable_mana_explosion}) decaying smoothly from {@code centerDamage} (default 30.0) at
 * distance 0 to {@code 6.0} at the edge of radius {@code 4.0}, and {@code 0.0} beyond radius.
 */
public final class BombFalloffMath {

    public static final double DEFAULT_RADIUS = AveraConfigDefaults.BOMB_RADIUS;
    public static final double DEFAULT_CENTER_DAMAGE = AveraConfigDefaults.BOMB_CENTER_DAMAGE;
    public static final double MIN_EDGE_DAMAGE = 6.0;
    public static final double FALLOFF_COEFFICIENT = 0.8;

    private BombFalloffMath() {}

    /**
     * Computes explosion damage at distance {@code distance} using default center damage (30.0) and
     * radius (4.0).
     *
     * @param distance Euclidean distance from detonation point to target in blocks
     * @return magic damage ({@code 0.0} if {@code distance > 4.0})
     */
    public static double damageAtDistance(double distance) {
        return damageAtDistance(distance, DEFAULT_CENTER_DAMAGE, DEFAULT_RADIUS);
    }

    /**
     * Computes explosion damage at distance {@code distance} with configurable center damage and
     * radius.
     *
     * <p>Formula: {@code max(6.0, centerDamage * (1.0 - 0.8 * min(max(0.0, d), radius) / radius))}
     * for {@code d <= radius}, and {@code 0.0} for {@code d > radius}.
     *
     * @param distance Euclidean distance in blocks
     * @param centerDamage damage at detonation center
     * @param radius blast radius in blocks
     * @return magic damage ({@code 0.0} beyond radius or if radius/centerDamage is non-positive)
     */
    public static double damageAtDistance(double distance, double centerDamage, double radius) {
        if (radius <= 0.0 || centerDamage <= 0.0 || Double.isNaN(distance) || distance > radius) {
            return 0.0;
        }
        double clampedDist = Math.min(Math.max(0.0, distance), radius);
        double scaled = centerDamage * (1.0 - FALLOFF_COEFFICIENT * (clampedDist / radius));
        return Math.max(MIN_EDGE_DAMAGE, scaled);
    }

    /**
     * Checks whether a living entity inside blast radius should take damage from an Unstable Mana
     * Bomb. Tamed/owned pets and armor stands are always exempt; the thrower is NOT exempt.
     *
     * @param isTamedOrOwned whether the entity is a tamed animal or owned companion
     * @param isArmorStand whether the entity is an armor stand
     * @return {@code true} if the entity takes explosion damage
     */
    public static boolean shouldDamageEntity(boolean isTamedOrOwned, boolean isArmorStand) {
        return shouldDamageEntity(isTamedOrOwned, isArmorStand, false);
    }

    /**
     * Checks whether a living entity inside blast radius should take damage from an Unstable Mana
     * Bomb, respecting {@code #avera:bomb_immune} in addition to tamed/owned pets and armor stands.
     *
     * @param isTamedOrOwned whether the entity is a tamed animal or owned companion
     * @param isArmorStand whether the entity is an armor stand
     * @param isBombImmune whether the entity matches the {@code #avera:bomb_immune} entity tag
     * @return {@code true} if the entity takes explosion damage
     */
    public static boolean shouldDamageEntity(
            boolean isTamedOrOwned, boolean isArmorStand, boolean isBombImmune) {
        return !isTamedOrOwned && !isArmorStand && !isBombImmune;
    }
}

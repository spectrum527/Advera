package com.advera.avera.common.execution;

import java.util.Objects;

/**
 * Snapshot of a candidate entity inside the High-Voltage Executioner's 3x3x2 zone.
 *
 * @param entityId entity type registry ID
 * @param maxHealth entity maximum health (used only at kill time for fluid harvest)
 * @param isPlayer whether the entity is a player (always excluded)
 * @param isTamedOrOwned whether the entity is a tamed animal or owned companion (always excluded)
 * @param isArmorStand whether the entity is an armor stand (always excluded)
 * @param isPlayerCreatedIronGolem whether the entity is a player-built iron golem
 * @param category resolved biological/elemental category
 * @param inorganicWeight custom hybrid inorganic weight (equal weights use floor/ceil 50/50 split)
 * @param organicWeight custom hybrid organic weight
 */
public record ExecutionTarget(
        String entityId,
        double maxHealth,
        boolean isPlayer,
        boolean isTamedOrOwned,
        boolean isArmorStand,
        boolean isPlayerCreatedIronGolem,
        CreatureCategory category,
        double inorganicWeight,
        double organicWeight) {

    public ExecutionTarget {
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(category, "category");
    }

    /** Creates a standard hostile/neutral mob target with default 50/50 hybrid weights. */
    public static ExecutionTarget mob(
            String entityId, double maxHealth, CreatureCategory category) {
        return new ExecutionTarget(
                entityId, maxHealth, false, false, false, false, category, 0.5, 0.5);
    }

    /** Creates a hybrid mob target with custom inorganic/organic fluid weights. */
    public static ExecutionTarget weightedHybrid(
            String entityId, double maxHealth, double inorganicWeight, double organicWeight) {
        return new ExecutionTarget(
                entityId,
                maxHealth,
                false,
                false,
                false,
                false,
                CreatureCategory.HYBRID,
                inorganicWeight,
                organicWeight);
    }

    /** Creates a player target (always excluded). */
    public static ExecutionTarget player(double maxHealth) {
        return new ExecutionTarget(
                "minecraft:player",
                maxHealth,
                true,
                false,
                false,
                false,
                CreatureCategory.ORGANIC,
                0.5,
                0.5);
    }

    /** Creates a tamed/owned companion target (always excluded). */
    public static ExecutionTarget tamed(String entityId, double maxHealth) {
        return new ExecutionTarget(
                entityId, maxHealth, false, true, false, false, CreatureCategory.ORGANIC, 0.5, 0.5);
    }

    /** Creates an armor stand target (always excluded). */
    public static ExecutionTarget armorStand() {
        return new ExecutionTarget(
                "minecraft:armor_stand",
                20.0,
                false,
                false,
                true,
                false,
                CreatureCategory.INORGANIC,
                0.5,
                0.5);
    }

    /** Creates a player-created iron golem target. */
    public static ExecutionTarget playerCreatedIronGolem(double maxHealth) {
        return new ExecutionTarget(
                "minecraft:iron_golem",
                maxHealth,
                false,
                false,
                false,
                true,
                CreatureCategory.INORGANIC,
                0.5,
                0.5);
    }
}

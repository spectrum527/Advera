package com.advera.avera.api;

import java.util.Objects;

/**
 * Callback hook invoked when a BOSS rematch seal is used to summon a BOSS entity.
 *
 * <p>Allows external addons to enforce custom summon conditions (arena checks, cooldowns, custom
 * dimension rules) or configure the freshly spawned entity in {@link #onPostSpawn}.
 */
public interface BossSpawnHook {

    /**
     * Platform-neutral context describing a BOSS seal summon attempt.
     *
     * @param sealItemId seal item registry ID
     * @param entityId target BOSS entity registry ID
     * @param requiredMod optional mod ID guard
     * @param dimensionId dimension registry ID
     * @param blockX target spawn block X
     * @param blockY target spawn block Y
     * @param blockZ target spawn block Z
     * @param levelHandle optional platform {@code ServerLevel} reference (nullable)
     * @param playerHandle optional platform {@code Player} reference (nullable)
     */
    record BossSpawnContext(
            String sealItemId,
            String entityId,
            String requiredMod,
            String dimensionId,
            int blockX,
            int blockY,
            int blockZ,
            Object levelHandle,
            Object playerHandle) {

        public BossSpawnContext {
            Objects.requireNonNull(sealItemId, "sealItemId");
            Objects.requireNonNull(entityId, "entityId");
        }
    }

    /**
     * Checks whether the BOSS summon is permitted. Returning {@code false} vetoes spawning and
     * preserves the seal item.
     *
     * @param context summon context
     * @return {@code true} to allow spawning
     */
    default boolean canSpawn(BossSpawnContext context) {
        return true;
    }

    /**
     * Invoked immediately after the BOSS entity has been finalized and added to the world.
     *
     * @param context summon context
     * @param spawnedEntityHandle platform {@code Entity} reference (nullable in unit tests)
     */
    default void onPostSpawn(BossSpawnContext context, Object spawnedEntityHandle) {}
}

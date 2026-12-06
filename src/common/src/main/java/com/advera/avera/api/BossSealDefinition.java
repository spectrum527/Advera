package com.advera.avera.api;

import java.util.Objects;

/**
 * Definition of a BOSS rematch seal binding a seal item ID to its required mod and target BOSS
 * entity ID.
 *
 * @param sealItemId full seal item registry ID (e.g. {@code "avera:tf_naga_seal"})
 * @param requiredMod optional mod ID guard (e.g. {@code "twilightforest"}, nullable for vanilla)
 * @param entityId full target entity type registry ID (e.g. {@code "twilightforest:naga"})
 */
public record BossSealDefinition(String sealItemId, String requiredMod, String entityId) {

    public BossSealDefinition {
        Objects.requireNonNull(sealItemId, "sealItemId");
        Objects.requireNonNull(entityId, "entityId");
        if (sealItemId.isBlank()) {
            throw new IllegalArgumentException("sealItemId must not be blank");
        }
        if (entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
    }
}

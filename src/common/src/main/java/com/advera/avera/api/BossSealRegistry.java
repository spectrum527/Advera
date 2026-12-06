package com.advera.avera.api;

import com.advera.avera.common.AveraConstants;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe registry of {@link BossSealDefinition} entries and {@link BossSpawnHook} callbacks.
 *
 * <p>Pre-populated with Advera's 11 built-in BOSS rematch seals (8 Twilight Forest + 3 Aether).
 * External addons may register additional seals or override/intercept spawning via {@link
 * BossSpawnHook}.
 */
public final class BossSealRegistry {

    private static final List<BossSealDefinition> DEFAULTS =
            List.of(
                    new BossSealDefinition(
                            AveraConstants.TF_NAGA_SEAL_ID,
                            "twilightforest",
                            "twilightforest:naga"),
                    new BossSealDefinition(
                            AveraConstants.TF_LICH_SEAL_ID,
                            "twilightforest",
                            "twilightforest:lich"),
                    new BossSealDefinition(
                            AveraConstants.TF_MINOSHROOM_SEAL_ID,
                            "twilightforest",
                            "twilightforest:minoshroom"),
                    new BossSealDefinition(
                            AveraConstants.TF_HYDRA_SEAL_ID,
                            "twilightforest",
                            "twilightforest:hydra"),
                    new BossSealDefinition(
                            AveraConstants.TF_KNIGHT_PHANTOM_SEAL_ID,
                            "twilightforest",
                            "twilightforest:knight_phantom"),
                    new BossSealDefinition(
                            AveraConstants.TF_UR_GHAST_SEAL_ID,
                            "twilightforest",
                            "twilightforest:ur_ghast"),
                    new BossSealDefinition(
                            AveraConstants.TF_ALPHA_YETI_SEAL_ID,
                            "twilightforest",
                            "twilightforest:alpha_yeti"),
                    new BossSealDefinition(
                            AveraConstants.TF_SNOW_QUEEN_SEAL_ID,
                            "twilightforest",
                            "twilightforest:snow_queen"),
                    new BossSealDefinition(
                            AveraConstants.AETHER_SLIDER_SEAL_ID, "aether", "aether:slider"),
                    new BossSealDefinition(
                            AveraConstants.AETHER_VALKYRIE_QUEEN_SEAL_ID,
                            "aether",
                            "aether:valkyrie_queen"),
                    new BossSealDefinition(
                            AveraConstants.AETHER_SUN_SPIRIT_SEAL_ID,
                            "aether",
                            "aether:sun_spirit"));

    private static final Object LOCK = new Object();
    private static final Map<String, BossSealDefinition> PROGRAMMATIC = new LinkedHashMap<>();
    private static final CopyOnWriteArrayList<BossSpawnHook> HOOKS = new CopyOnWriteArrayList<>();
    private static volatile Map<String, BossSealDefinition> snapshot = buildSnapshot(List.of());

    private BossSealRegistry() {}

    /** Returns the 11 built-in BOSS seal definitions. */
    public static List<BossSealDefinition> defaults() {
        return DEFAULTS;
    }

    /** Registers or overrides a BOSS seal definition programmatically. */
    public static void registerSeal(BossSealDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        synchronized (LOCK) {
            PROGRAMMATIC.put(definition.sealItemId(), definition);
            snapshot = buildSnapshot(PROGRAMMATIC.values());
        }
    }

    /** Looks up a BOSS seal definition by its seal item ID. */
    public static Optional<BossSealDefinition> findBySealItemId(String sealItemId) {
        if (sealItemId == null || sealItemId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(snapshot.get(sealItemId));
    }

    /** Returns all registered BOSS seal definitions keyed by seal item ID. */
    public static Map<String, BossSealDefinition> all() {
        return snapshot;
    }

    /** Registers a {@link BossSpawnHook} callback. */
    public static void registerHook(BossSpawnHook hook) {
        Objects.requireNonNull(hook, "hook");
        HOOKS.addIfAbsent(hook);
    }

    /** Returns all registered {@link BossSpawnHook} callbacks. */
    public static List<BossSpawnHook> hooks() {
        return List.copyOf(HOOKS);
    }

    /** Evaluates all {@link BossSpawnHook#canSpawn} callbacks; returns {@code false} on veto. */
    public static boolean allowSpawn(BossSpawnHook.BossSpawnContext context) {
        for (BossSpawnHook hook : HOOKS) {
            if (!hook.canSpawn(context)) {
                return false;
            }
        }
        return true;
    }

    /** Notifies all {@link BossSpawnHook#onPostSpawn} callbacks after a BOSS entity spawns. */
    public static void firePostSpawn(
            BossSpawnHook.BossSpawnContext context, Object spawnedEntityHandle) {
        for (BossSpawnHook hook : HOOKS) {
            hook.onPostSpawn(context, spawnedEntityHandle);
        }
    }

    /** Clears programmatic seals and spawn hooks, restoring built-in defaults only. */
    public static void resetToDefaults() {
        synchronized (LOCK) {
            PROGRAMMATIC.clear();
            HOOKS.clear();
            snapshot = buildSnapshot(List.of());
        }
    }

    private static Map<String, BossSealDefinition> buildSnapshot(
            java.util.Collection<BossSealDefinition> programmatic) {
        Map<String, BossSealDefinition> merged = new LinkedHashMap<>();
        for (BossSealDefinition def : DEFAULTS) {
            merged.put(def.sealItemId(), def);
        }
        for (BossSealDefinition def : programmatic) {
            if (def != null) {
                merged.put(def.sealItemId(), def);
            }
        }
        return Collections.unmodifiableMap(merged);
    }
}

package com.advera.avera.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe registry of {@link FluidContactEffect} hooks keyed by fluid registry ID (plus
 * wildcard {@code "*"} for global hooks).
 */
public final class FluidContactEffectRegistry {

    /** Wildcard fluid ID invoked for any Advera fluid block. */
    public static final String ANY_FLUID = "*";

    private static final Map<String, CopyOnWriteArrayList<FluidContactEffect>> HOOKS =
            new ConcurrentHashMap<>();

    private FluidContactEffectRegistry() {}

    /** Registers a contact effect hook for {@code fluidId} (or {@link #ANY_FLUID}). */
    public static void register(String fluidId, FluidContactEffect effect) {
        Objects.requireNonNull(fluidId, "fluidId");
        Objects.requireNonNull(effect, "effect");
        if (fluidId.isBlank()) {
            throw new IllegalArgumentException("fluidId must not be blank");
        }
        HOOKS.computeIfAbsent(fluidId, k -> new CopyOnWriteArrayList<>()).addIfAbsent(effect);
    }

    /** Returns all registered hooks for {@code fluidId} followed by wildcard hooks. */
    public static List<FluidContactEffect> effectsFor(String fluidId) {
        List<FluidContactEffect> specific = fluidId != null ? HOOKS.get(fluidId) : null;
        List<FluidContactEffect> global = HOOKS.get(ANY_FLUID);
        if ((specific == null || specific.isEmpty()) && (global == null || global.isEmpty())) {
            return List.of();
        }
        List<FluidContactEffect> combined = new ArrayList<>();
        if (specific != null) {
            combined.addAll(specific);
        }
        if (global != null && !ANY_FLUID.equals(fluidId)) {
            combined.addAll(global);
        }
        return List.copyOf(combined);
    }

    /** Evaluates all matching hooks for {@code context} and returns non-empty outcomes. */
    public static List<FluidContactEffect.FluidContactOutcome> evaluate(
            FluidContactEffect.FluidContactContext context) {
        Objects.requireNonNull(context, "context");
        List<FluidContactEffect> effects = effectsFor(context.fluidId());
        if (effects.isEmpty()) {
            return List.of();
        }
        List<FluidContactEffect.FluidContactOutcome> outcomes = new ArrayList<>(effects.size());
        for (FluidContactEffect effect : effects) {
            FluidContactEffect.FluidContactOutcome outcome = effect.onEntityInside(context);
            if (outcome != null && outcome != FluidContactEffect.FluidContactOutcome.PASS) {
                outcomes.add(outcome);
            }
        }
        return List.copyOf(outcomes);
    }

    /** Clears all registered fluid contact hooks (primarily for unit tests). */
    public static void clear() {
        HOOKS.clear();
    }
}

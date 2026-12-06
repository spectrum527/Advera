package com.advera.avera.api;

import java.util.List;
import java.util.Objects;

/**
 * Extensible world-fluid contact effect hook invoked when a living entity is inside an Advera fluid
 * block ({@code avera:inorganic_mana}, {@code avera:organic_mana}, {@code avera:unstable_mana}, or
 * {@code avera:healing_hot_spring}).
 */
@FunctionalInterface
public interface FluidContactEffect {

    /**
     * Declarative status effect to apply to the contacting entity.
     *
     * @param effectId mob effect registry ID (e.g. {@code "minecraft:regeneration"})
     * @param durationTicks duration in ticks ({@code >= 1})
     * @param amplifier 0-based effect amplifier ({@code >= 0})
     * @param ambient whether particles are translucent ambient
     * @param visible whether particles are visible
     */
    record StatusEffectSpec(
            String effectId, int durationTicks, int amplifier, boolean ambient, boolean visible) {

        public StatusEffectSpec {
            Objects.requireNonNull(effectId, "effectId");
            if (effectId.isBlank()) {
                throw new IllegalArgumentException("effectId must not be blank");
            }
            if (durationTicks < 1) {
                throw new IllegalArgumentException("durationTicks must be >= 1");
            }
            if (amplifier < 0) {
                throw new IllegalArgumentException("amplifier must be >= 0");
            }
        }
    }

    /**
     * Platform-neutral snapshot describing a living entity standing inside a fluid block.
     *
     * @param fluidId full fluid registry ID (e.g. {@code "avera:healing_hot_spring"})
     * @param entityId entity type registry ID
     * @param isPlayer whether the entity is a player
     * @param isEnemy whether the entity implements {@code Enemy} (hostile mob)
     * @param isTamedOrOwned whether the entity is a tamed/owned companion
     * @param isHealingBlacklisted whether the entity matches {@code
     *     #avera:healing_spring_blacklist}
     * @param entityTickCount entity's current {@code tickCount}
     * @param entityHandle optional platform {@code LivingEntity} reference (nullable)
     * @param levelHandle optional platform {@code Level} reference (nullable)
     */
    record FluidContactContext(
            String fluidId,
            String entityId,
            boolean isPlayer,
            boolean isEnemy,
            boolean isTamedOrOwned,
            boolean isHealingBlacklisted,
            int entityTickCount,
            Object entityHandle,
            Object levelHandle) {

        public FluidContactContext {
            Objects.requireNonNull(fluidId, "fluidId");
            Objects.requireNonNull(entityId, "entityId");
        }
    }

    /**
     * Declarative outcome returned by {@link FluidContactEffect#onEntityInside}.
     *
     * @param cancelDefault if {@code true}, suppresses Advera's built-in contact effect for this
     *     tick
     * @param damageAmount optional damage amount ({@code <= 0} means no damage)
     * @param damageTypeId optional damage type ID (defaults to {@code avera:unstable_mana_burn}
     *     when blank)
     * @param healAmount optional heal amount ({@code <= 0} means no heal)
     * @param statusEffects optional status effects to apply
     */
    record FluidContactOutcome(
            boolean cancelDefault,
            float damageAmount,
            String damageTypeId,
            float healAmount,
            List<StatusEffectSpec> statusEffects) {

        public static final FluidContactOutcome PASS =
                new FluidContactOutcome(false, 0.0f, null, 0.0f, List.of());

        public static final FluidContactOutcome CANCEL_DEFAULT =
                new FluidContactOutcome(true, 0.0f, null, 0.0f, List.of());

        public FluidContactOutcome {
            statusEffects = statusEffects == null ? List.of() : List.copyOf(statusEffects);
        }
    }

    /**
     * Evaluates a custom contact effect for an entity inside the registered fluid.
     *
     * @param context contact context
     * @return outcome (returning {@code null} is treated as {@link FluidContactOutcome#PASS})
     */
    FluidContactOutcome onEntityInside(FluidContactContext context);
}

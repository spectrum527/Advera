package com.advera.avera.api;

import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.mana.FluidAmount;
import java.util.List;
import java.util.Objects;

/**
 * Extensible callback hook invoked by the High-Voltage Executioner ({@code
 * avera:high_voltage_executioner}) before striking an entity, when computing fluid harvest yields,
 * and after killing an entity.
 *
 * <p>Hooks are registered via {@link AveraApi#registerExecutionerHook(ExecutionerHook)} or {@link
 * AveraCatalogRegistry#addExecutionerHook(ExecutionerHook)} and survive datapack reloads.
 */
public interface ExecutionerHook {

    /**
     * Platform-neutral snapshot describing an execution candidate or kill event.
     *
     * @param entityId entity type registry ID (e.g. {@code "minecraft:zombie"})
     * @param maxHealth entity maximum health
     * @param category resolved creature category
     * @param mode active executioner mode ({@code LOOT_DROP} or {@code FLUID_HARVEST})
     * @param lootingLevel configured looting level (0..3)
     * @param dimensionId dimension registry ID (nullable in unit tests)
     * @param blockX executioner block X coordinate
     * @param blockY executioner block Y coordinate
     * @param blockZ executioner block Z coordinate
     * @param entityHandle optional platform {@code LivingEntity} reference (nullable)
     * @param levelHandle optional platform {@code ServerLevel} reference (nullable)
     */
    record ExecutionerContext(
            String entityId,
            double maxHealth,
            CreatureCategory category,
            ExecutionMode mode,
            int lootingLevel,
            String dimensionId,
            int blockX,
            int blockY,
            int blockZ,
            Object entityHandle,
            Object levelHandle) {

        public ExecutionerContext {
            Objects.requireNonNull(entityId, "entityId");
            Objects.requireNonNull(category, "category");
            Objects.requireNonNull(mode, "mode");
        }

        /** Convenience constructor without platform handles (ideal for pure-Java tests). */
        public ExecutionerContext(
                String entityId,
                double maxHealth,
                CreatureCategory category,
                ExecutionMode mode,
                int lootingLevel) {
            this(
                    entityId,
                    maxHealth,
                    category,
                    mode,
                    lootingLevel,
                    "minecraft:overworld",
                    0,
                    0,
                    0,
                    null,
                    null);
        }
    }

    /**
     * Determines whether the Executioner is permitted to strike the given target. Returning {@code
     * false} from any hook vetoes striking that entity without consuming EU.
     *
     * @param context execution target context
     * @return {@code true} to allow striking, {@code false} to veto
     */
    default boolean canExecute(ExecutionerContext context) {
        return true;
    }

    /**
     * Transforms the kill-time fluid yields produced in {@link ExecutionMode#FLUID_HARVEST} mode.
     * Hooks run sequentially in registration order.
     *
     * @param context killed entity context
     * @param currentYields immutable list of fluid outputs computed so far
     * @return replacement list of fluid outputs (returning {@code null} keeps {@code
     *     currentYields})
     */
    default List<FluidAmount> modifyFluidYield(
            ExecutionerContext context, List<FluidAmount> currentYields) {
        return currentYields;
    }

    /**
     * Called immediately after the Executioner kills an entity (in either mode).
     *
     * @param context killed entity context
     * @param producedFluids final fluids produced (empty in {@link ExecutionMode#LOOT_DROP})
     */
    default void onPostKill(ExecutionerContext context, List<FluidAmount> producedFluids) {}
}

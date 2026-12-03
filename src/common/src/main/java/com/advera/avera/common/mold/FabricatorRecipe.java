package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ManaAmount;
import java.util.List;
import java.util.Objects;

/**
 * Data-driven recipe for {@code avera:mana_caster} or {@code avera:mana_assembler}.
 *
 * @param id unique recipe ID
 * @param machine target machine path ({@code "mana_caster"} or {@code "mana_assembler"})
 * @param requiresMold whether a matching mold blueprint must be inserted
 * @param moldTarget required mold target item ID when {@code requiresMold} is {@code true}
 * @param inputs ordered list of item/tag ingredients
 * @param inorganicMb required {@code avera:inorganic_mana} in mB
 * @param organicMb required {@code avera:organic_mana} in mB
 * @param energyPerTick EU consumed per tick
 * @param durationTicks base processing time in ticks
 * @param outputItemId output item registry ID
 * @param outputCount output stack count
 * @param requiredMod optional mod ID guard
 */
public record FabricatorRecipe(
        String id,
        String machine,
        boolean requiresMold,
        String moldTarget,
        List<FabricatorIngredient> inputs,
        int inorganicMb,
        int organicMb,
        int energyPerTick,
        int durationTicks,
        String outputItemId,
        int outputCount,
        String requiredMod) {

    public FabricatorRecipe {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(machine, "machine");
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(outputItemId, "outputItemId");
        inputs = List.copyOf(inputs);
        if (id.isBlank()) {
            throw new IllegalArgumentException("Recipe id must not be blank");
        }
        if (!AveraConstants.MANA_CASTER_PATH.equals(machine)
                && !AveraConstants.MANA_ASSEMBLER_PATH.equals(machine)) {
            throw new IllegalArgumentException("Invalid fabricator machine: " + machine);
        }
        if (requiresMold && (moldTarget == null || moldTarget.isBlank())) {
            throw new IllegalArgumentException(
                    "moldTarget must be present when requiresMold=true: " + id);
        }
        if (inorganicMb < 0 || organicMb < 0) {
            throw new IllegalArgumentException("Fluid requirements must be non-negative");
        }
        if (energyPerTick < 0 || durationTicks < 1) {
            throw new IllegalArgumentException("Invalid energy/duration for recipe: " + id);
        }
        if (outputItemId.isBlank() || outputCount < 1) {
            throw new IllegalArgumentException("Invalid output for recipe: " + id);
        }
    }

    /** Returns the expected {@link MoldCategory} for this recipe's machine. */
    public MoldCategory expectedMoldCategory() {
        return AveraConstants.MANA_CASTER_PATH.equals(machine)
                ? MoldCategory.CASTING
                : MoldCategory.ASSEMBLING;
    }

    /** Returns the combined dual-mana fluid requirement. */
    public ManaAmount fluidCost() {
        return new ManaAmount(inorganicMb, organicMb);
    }

    /** Returns total EU required for a complete operation. */
    public int totalEu() {
        return energyPerTick * durationTicks;
    }

    /**
     * Checks whether the inserted mold satisfies this recipe's mold requirement.
     *
     * <p>Moldless recipes always return {@code true} regardless of whether a mold is present.
     *
     * @param blueprint inserted mold blueprint, or {@code null} if mold slot is empty
     * @return {@code true} if mold requirements are satisfied
     */
    public boolean matchesMold(MoldBlueprint blueprint) {
        if (!requiresMold) {
            return true;
        }
        if (blueprint == null) {
            return false;
        }
        if (blueprint.category() != expectedMoldCategory()) {
            return false;
        }
        if (!moldTarget.equals(blueprint.targetItemId())) {
            return false;
        }
        return !blueprint.isFragile() || blueprint.remainingUses() > 0;
    }
}

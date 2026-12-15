package com.advera.avera.common.mold;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaAmount;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data-driven recipe for {@code avera:mana_caster}, {@code avera:mana_assembler}, or any external
 * addon fabricator bound via {@link MoldTypeRegistry}.
 *
 * <p>Supports both legacy dual-mana inputs ({@code inorganicMb}/{@code organicMb}) and arbitrary
 * generic {@code fluidInputs} lists.
 *
 * @param id unique recipe ID
 * @param machine target machine path ({@code "mana_caster"}, {@code "mana_assembler"}, or custom)
 * @param requiresMold whether a matching mold blueprint must be inserted
 * @param moldTarget required mold target item ID when {@code requiresMold} is {@code true}
 * @param inputs ordered list of item/tag ingredients
 * @param inorganicMb required {@code avera:inorganic_mana} in mB
 * @param organicMb required {@code avera:organic_mana} in mB
 * @param energyPerTick FE consumed per tick
 * @param durationTicks base processing time in ticks
 * @param outputItemId output item registry ID
 * @param outputCount output stack count
 * @param requiredMod optional mod ID guard
 * @param fluidInputs optional generic fluid input list (when empty, synthesized from {@code
 *     inorganicMb}/{@code organicMb})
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
        String requiredMod,
        List<FluidAmount> fluidInputs) {

    public FabricatorRecipe {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(machine, "machine");
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(outputItemId, "outputItemId");
        inputs = List.copyOf(inputs);
        if (id.isBlank()) {
            throw new IllegalArgumentException("Recipe id must not be blank");
        }
        if (machine.isBlank()) {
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
        if (requiredMod != null && requiredMod.isBlank()) {
            requiredMod = null;
        }
        if (fluidInputs == null || fluidInputs.isEmpty()) {
            fluidInputs = List.of();
        } else {
            var totals = new java.util.LinkedHashMap<String, Integer>();
            for (var fluid : fluidInputs) {
                if (fluid != null && fluid.amountMb() > 0) {
                    totals.merge(fluid.fluidId(), fluid.amountMb(), Math::addExact);
                }
            }
            fluidInputs =
                    totals.entrySet().stream()
                            .map(e -> new FluidAmount(e.getKey(), e.getValue()))
                            .toList();
            if (inorganicMb == 0 && organicMb == 0) {
                int inorg = 0;
                int org = 0;
                for (FluidAmount fa : fluidInputs) {
                    if (AveraConstants.INORGANIC_MANA_ID.equals(fa.fluidId())) {
                        inorg += fa.amountMb();
                    } else if (AveraConstants.ORGANIC_MANA_ID.equals(fa.fluidId())) {
                        org += fa.amountMb();
                    }
                }
                inorganicMb = inorg;
                organicMb = org;
            }
        }
    }

    /** Backwards-compatible 12-argument constructor using {@code inorganicMb}/{@code organicMb}. */
    public FabricatorRecipe(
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
        this(
                id,
                machine,
                requiresMold,
                moldTarget,
                inputs,
                inorganicMb,
                organicMb,
                energyPerTick,
                durationTicks,
                outputItemId,
                outputCount,
                requiredMod,
                List.of());
    }

    /** Returns the expected {@link MoldCategory} for this recipe's machine. */
    public MoldCategory expectedMoldCategory() {
        return MoldTypeRegistry.findByMachinePath(machine)
                .map(MoldType::toLegacyCategory)
                .orElse(
                        AveraConstants.MANA_CASTER_PATH.equals(machine)
                                ? MoldCategory.CASTING
                                : MoldCategory.ASSEMBLING);
    }

    /** Returns the expected extensible {@link MoldType#id()} for this recipe's machine. */
    public String expectedMoldTypeId() {
        return MoldTypeRegistry.findByMachinePath(machine)
                .map(MoldType::id)
                .orElse(
                        AveraConstants.MANA_CASTER_PATH.equals(machine)
                                ? MoldCategory.CASTING.serializedName()
                                : MoldCategory.ASSEMBLING.serializedName());
    }

    /** Returns whether this recipe explicitly declares non-standard generic fluid inputs. */
    public boolean hasCustomFluidInputs() {
        if (fluidInputs.isEmpty()) {
            return false;
        }
        for (FluidAmount fa : fluidInputs) {
            if (!AveraConstants.INORGANIC_MANA_ID.equals(fa.fluidId())
                    && !AveraConstants.ORGANIC_MANA_ID.equals(fa.fluidId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the full list of required fluid inputs, synthesizing entries from {@code
     * inorganicMb}/{@code organicMb} when {@code fluidInputs} was not explicitly specified.
     */
    public List<FluidAmount> effectiveFluidInputs() {
        if (!fluidInputs.isEmpty()) {
            return fluidInputs;
        }
        List<FluidAmount> list = new ArrayList<>(2);
        if (inorganicMb > 0) {
            list.add(new FluidAmount(AveraConstants.INORGANIC_MANA_ID, inorganicMb));
        }
        if (organicMb > 0) {
            list.add(new FluidAmount(AveraConstants.ORGANIC_MANA_ID, organicMb));
        }
        return List.copyOf(list);
    }

    /** Returns the combined dual-mana fluid requirement. */
    public ManaAmount fluidCost() {
        return new ManaAmount(inorganicMb, organicMb);
    }

    /** Returns total FE required for a complete operation. */
    public int totalFe() {
        return energyPerTick * durationTicks;
    }

    /**
     * Checks whether the inserted mold satisfies this recipe's mold requirement (checking both
     * extensible {@link MoldBlueprint#moldTypeId()} and target item ID).
     */
    public boolean matchesMold(MoldBlueprint blueprint) {
        if (!requiresMold) {
            return true;
        }
        if (blueprint == null) {
            return false;
        }
        if (!expectedMoldTypeId().equals(blueprint.moldTypeId())) {
            return false;
        }
        if (!moldTarget.equals(blueprint.targetItemId())) {
            return false;
        }
        return !blueprint.isFragile() || blueprint.remainingUses() > 0;
    }
}

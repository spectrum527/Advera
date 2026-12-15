package com.advera.avera.common.catalog;

import java.util.List;
import java.util.Objects;

/**
 * Data-driven recipe injected into existing Machinera machines ({@code extractor}, {@code
 * macerator}, {@code compressor}, {@code centrifuge}) via {@code
 * data/avera/avera_data/mhera_injections/*.json}.
 *
 * @param id unique recipe ID
 * @param machine Machinera machine type ({@code extractor}, {@code macerator}, {@code compressor},
 *     {@code centrifuge})
 * @param inputItemId input item ID or {@code #tag} reference
 * @param inputCount required input count
 * @param outputs non-empty list of produced item stacks
 * @param requiredHeat minimum heat requirement (used for {@code centrifuge}, {@code 0} otherwise)
 * @param requiredMod optional mod ID guard
 */
public record MheraInjectionRecipe(
        String id,
        String machine,
        String inputItemId,
        int inputCount,
        List<OutputStack> outputs,
        int requiredHeat,
        String requiredMod) {

    /**
     * Output item stack descriptor.
     *
     * @param itemId full item registry ID
     * @param count output item count
     */
    public record OutputStack(String itemId, int count) {
        public OutputStack {
            Objects.requireNonNull(itemId, "itemId");
            if (itemId.isBlank() || count < 1) {
                throw new IllegalArgumentException("Invalid OutputStack: " + itemId + " x" + count);
            }
        }
    }

    public MheraInjectionRecipe {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(machine, "machine");
        Objects.requireNonNull(inputItemId, "inputItemId");
        outputs = List.copyOf(Objects.requireNonNull(outputs, "outputs"));
        if (id.isBlank() || machine.isBlank() || inputItemId.isBlank()) {
            throw new IllegalArgumentException("Injection recipe fields must not be blank");
        }
        if (inputCount < 1 || outputs.isEmpty() || requiredHeat < 0) {
            throw new IllegalArgumentException("Invalid injection recipe parameters: " + id);
        }
    }

    /** True for processors that have exactly one result slot in the host API. */
    public boolean singleOutputMachine() {
        return switch (machine) {
            case "macerator", "compressor", "extractor", "electric_furnace" -> true;
            default -> false;
        };
    }

    /** Reject unsupported multi-output recipes before they enter the host or recipe viewers. */
    public boolean validOutputCount() {
        return !singleOutputMachine() || outputs.size() == 1;
    }

    /** Returns whether {@link #inputItemId()} is a tag reference prefixed with {@code #}. */
    public boolean isTagInput() {
        return inputItemId.startsWith("#");
    }
}

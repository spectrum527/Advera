package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraExternalRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically injects pruned Advera {@code mhera_injections} (extractor, macerator including {@code
 * aether:ambrosium_shard -> 2x avera:divine_crystal_dust} when Aether is loaded, compressor) into
 * both {@code ProcessingRecipes#find} and {@code ProcessingRecipes#all} so both execution and
 * JEI/EMI see them.
 */
@Mixin(targets = "com.machinera.mhera.content.ProcessingRecipes", remap = false)
public final class ProcessingRecipesMixin {

    @Inject(method = "find", at = @At("RETURN"), cancellable = true)
    private void avera$findExternalProcessingRecipe(
            String machine,
            String input,
            Predicate<String> matchesTag,
            CallbackInfoReturnable<ProcessingMachine.Recipe> cir) {
        if (cir.getReturnValue() != null) {
            return;
        }
        var entry = AveraExternalRecipes.findProcessing(machine, input, matchesTag);
        if (entry != null && !entry.outputs().isEmpty()) {
            var out = entry.outputs().get(0);
            cir.setReturnValue(
                    new ProcessingMachine.Recipe(
                            input, entry.inputCount(), out.itemId(), out.count()));
        }
    }

    @Inject(method = "all", at = @At("RETURN"), cancellable = true)
    private void avera$appendExternalProcessingRecipes(
            String machine, CallbackInfoReturnable<List<ProcessingMachine.Recipe>> cir) {
        var extra = AveraExternalRecipes.processingRecipesFor(machine);
        if (extra.isEmpty()) {
            return;
        }
        var base = cir.getReturnValue();
        var merged = new ArrayList<ProcessingMachine.Recipe>(base.size() + extra.size());
        merged.addAll(base);
        for (var entry : extra) {
            if (!entry.outputs().isEmpty()) {
                var out = entry.outputs().get(0);
                merged.add(
                        new ProcessingMachine.Recipe(
                                entry.inputItemId(),
                                entry.inputCount(),
                                out.itemId(),
                                out.count()));
            }
        }
        cir.setReturnValue(List.copyOf(merged));
    }
}

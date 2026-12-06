package com.advera.avera.mixin;

import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.data.AveraCatalogManager;
import com.machinera.mhera.content.ProcessingMachine;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically injects pruned Advera {@code macerator}, {@code extractor}, and {@code compressor}
 * recipes (including {@code aether:ambrosium_shard -> 2x avera:divine_crystal_dust} when Aether is
 * loaded) into both Machinera's {@code ProcessingRecipes#find} and {@code ProcessingRecipes#all} so
 * execution and JEI/EMI stay 100% synchronized.
 */
@Mixin(targets = "com.machinera.mhera.content.ProcessingRecipes", remap = false)
public final class ProcessingRecipesMixin {

    @Inject(method = "find", at = @At("RETURN"), cancellable = true)
    private void avera$findInjectedProcessingRecipe(
            String machine,
            String input,
            Predicate<String> matchesTag,
            CallbackInfoReturnable<ProcessingMachine.Recipe> cir) {
        if (cir.getReturnValue() != null || machine == null || input == null) {
            return;
        }
        List<MheraInjectionRecipe> injected =
                AveraCatalogManager.catalog().mheraInjectionsFor(machine);
        if (injected.isEmpty()) {
            return;
        }
        for (MheraInjectionRecipe entry : injected) {
            if (entry.outputs().isEmpty()) {
                continue;
            }
            boolean matched;
            if (entry.isTagInput()) {
                String tagName = entry.inputItemId().substring(1);
                matched = matchesTag != null && matchesTag.test(tagName);
            } else {
                matched = entry.inputItemId().equals(input);
            }
            if (matched) {
                MheraInjectionRecipe.OutputStack out = entry.outputs().get(0);
                cir.setReturnValue(
                        new ProcessingMachine.Recipe(
                                input, entry.inputCount(), out.itemId(), out.count()));
                return;
            }
        }
    }

    @Inject(method = "all", at = @At("RETURN"), cancellable = true)
    private void avera$appendInjectedProcessingRecipes(
            String machine, CallbackInfoReturnable<List<ProcessingMachine.Recipe>> cir) {
        if (machine == null) {
            return;
        }
        List<MheraInjectionRecipe> injected =
                AveraCatalogManager.catalog().mheraInjectionsFor(machine);
        if (injected.isEmpty()) {
            return;
        }
        List<ProcessingMachine.Recipe> base = cir.getReturnValue();
        List<ProcessingMachine.Recipe> merged =
                new ArrayList<>((base == null ? 0 : base.size()) + injected.size());
        if (base != null) {
            merged.addAll(base);
        }
        for (MheraInjectionRecipe entry : injected) {
            if (entry.outputs().isEmpty()) {
                continue;
            }
            MheraInjectionRecipe.OutputStack out = entry.outputs().get(0);
            merged.add(
                    new ProcessingMachine.Recipe(
                            entry.inputItemId(), entry.inputCount(), out.itemId(), out.count()));
        }
        cir.setReturnValue(List.copyOf(merged));
    }
}

package com.advera.avera.mixin;

import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.data.AveraCatalogManager;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically injects pruned Advera Thermal Centrifuge recipes into Machinera's {@code
 * WorkshopRecipes#forType} with a revision cache so execution and JEI/EMI stay synchronized.
 */
@Mixin(targets = "com.machinera.mhera.industrial.WorkshopRecipes", remap = false)
public final class WorkshopRecipesMixin {

    @Unique
    private static final Logger AVERA_LOG = LoggerFactory.getLogger(WorkshopRecipesMixin.class);

    @Unique private static volatile MethodHandle avera$stackCtor;
    @Unique private static volatile MethodHandle avera$recipeCtor;
    @Unique private static volatile boolean avera$ctorLookupFailed;

    @Unique private static volatile long avera$cachedRevision = -1L;
    @Unique private static volatile List<Object> avera$cachedBase;
    @Unique private static volatile List<Object> avera$cachedMerged;

    @Inject(method = "forType", at = @At("RETURN"), cancellable = true)
    private static void avera$appendCentrifugeInjections(
            String name, CallbackInfoReturnable<List<Object>> cir) {
        if (!"centrifuge".equals(name)) {
            return;
        }
        List<MheraInjectionRecipe> injected =
                AveraCatalogManager.catalog().mheraInjectionsFor("centrifuge");
        if (injected.isEmpty()) {
            return;
        }
        long rev = AveraCatalogManager.revision();
        List<Object> base = cir.getReturnValue();
        if (avera$cachedRevision == rev && avera$cachedBase == base && avera$cachedMerged != null) {
            cir.setReturnValue(avera$cachedMerged);
            return;
        }
        if (!avera$ensureHandles()) {
            return;
        }
        List<Object> merged = new ArrayList<>((base == null ? 0 : base.size()) + injected.size());
        if (base != null) {
            merged.addAll(base);
        }
        for (MheraInjectionRecipe entry : injected) {
            Object inputStack = avera$buildStack(entry.inputItemId(), entry.inputCount());
            if (inputStack == null) {
                continue;
            }
            List<Object> outputStacks = new ArrayList<>(entry.outputs().size());
            boolean ok = true;
            for (MheraInjectionRecipe.OutputStack out : entry.outputs()) {
                Object built = avera$buildStack(out.itemId(), out.count());
                if (built == null) {
                    ok = false;
                    break;
                }
                outputStacks.add(built);
            }
            if (!ok || outputStacks.isEmpty()) {
                continue;
            }
            Map<String, Integer> reqs =
                    entry.requiredHeat() > 0 ? Map.of("heat", entry.requiredHeat()) : Map.of();
            Object recipe = avera$buildRecipe(entry.id(), List.of(inputStack), outputStacks, reqs);
            if (recipe != null) {
                merged.add(recipe);
            }
        }
        List<Object> immutable = List.copyOf(merged);
        avera$cachedRevision = rev;
        avera$cachedBase = base;
        avera$cachedMerged = immutable;
        cir.setReturnValue(immutable);
    }

    @Unique
    private static boolean avera$ensureHandles() {
        if (avera$ctorLookupFailed) {
            return false;
        }
        if (avera$stackCtor != null && avera$recipeCtor != null) {
            return true;
        }
        try {
            var base = MethodHandles.lookup();
            var stackClass = Class.forName("com.machinera.mhera.industrial.WorkshopRecipes$Stack");
            var recipeClass =
                    Class.forName("com.machinera.mhera.industrial.WorkshopRecipes$Recipe");
            var stackLookup = MethodHandles.privateLookupIn(stackClass, base);
            var recipeLookup = MethodHandles.privateLookupIn(recipeClass, base);
            avera$stackCtor =
                    stackLookup.findConstructor(
                            stackClass, MethodType.methodType(void.class, String.class, int.class));
            avera$recipeCtor =
                    recipeLookup.findConstructor(
                            recipeClass,
                            MethodType.methodType(
                                    void.class, String.class, List.class, List.class, Map.class));
            return true;
        } catch (ReflectiveOperationException failure) {
            avera$ctorLookupFailed = true;
            AVERA_LOG.error("Failed to bind WorkshopRecipes constructors", failure);
            return false;
        }
    }

    @Unique
    private static Object avera$buildStack(String id, int count) {
        try {
            return avera$stackCtor.invoke(id, count);
        } catch (Throwable failure) {
            AVERA_LOG.error(
                    "Failed to instantiate WorkshopRecipes.Stack({}, {})", id, count, failure);
            return null;
        }
    }

    @Unique
    private static Object avera$buildRecipe(
            String id, List<Object> inputs, List<Object> outputs, Map<String, Integer> reqs) {
        try {
            return avera$recipeCtor.invoke(id, inputs, outputs, reqs);
        } catch (Throwable failure) {
            AVERA_LOG.error("Failed to instantiate WorkshopRecipes.Recipe({})", id, failure);
            return null;
        }
    }
}

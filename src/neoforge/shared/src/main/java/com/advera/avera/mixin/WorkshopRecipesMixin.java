package com.advera.avera.mixin;

import com.advera.avera.bridge.AveraExternalRecipes;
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
 * Dynamically injects pruned Advera thermal centrifuge recipes into Machinera's {@code
 * WorkshopRecipes#forType("centrifuge")} with revision-based caching so both execution and JEI/EMI
 * stay synchronized.
 */
@Mixin(targets = "com.machinera.mhera.industrial.WorkshopRecipes", remap = false)
public final class WorkshopRecipesMixin {

    @Unique
    private static final Logger AVERA_LOG = LoggerFactory.getLogger(WorkshopRecipesMixin.class);

    @Unique private static volatile MethodHandle avera$stackCtor;
    @Unique private static volatile MethodHandle avera$recipeCtor;
    @Unique private static volatile boolean avera$ctorLookupFailed;

    @Unique private static final Object AVERA_CACHE_LOCK = new Object();
    @Unique private static volatile int avera$cachedRevision = -1;
    @Unique private static volatile List<Object> avera$cachedBase;
    @Unique private static volatile List<Object> avera$cachedMerged;

    @Inject(method = "forType", at = @At("RETURN"), cancellable = true)
    private static void avera$appendCentrifugeRecipes(
            String name, CallbackInfoReturnable<List<Object>> cir) {
        if (!"centrifuge".equals(name)) {
            return;
        }
        var entries = AveraExternalRecipes.centrifugeRecipes();
        if (entries.isEmpty()) {
            return;
        }
        int rev = AveraExternalRecipes.revision();
        List<Object> base = cir.getReturnValue();
        if (rev == avera$cachedRevision && base == avera$cachedBase && avera$cachedMerged != null) {
            cir.setReturnValue(avera$cachedMerged);
            return;
        }
        synchronized (AVERA_CACHE_LOCK) {
            if (rev == avera$cachedRevision
                    && base == avera$cachedBase
                    && avera$cachedMerged != null) {
                cir.setReturnValue(avera$cachedMerged);
                return;
            }
            if (!avera$ensureHandles()) {
                return;
            }
            var additions = new ArrayList<Object>(entries.size());
            for (var entry : entries) {
                Object inStack = avera$buildStack(entry.inputItemId(), entry.inputCount());
                if (inStack == null) {
                    continue;
                }
                var outStacks = new ArrayList<Object>(entry.outputs().size());
                boolean outOk = true;
                for (var out : entry.outputs()) {
                    Object s = avera$buildStack(out.itemId(), out.count());
                    if (s == null) {
                        outOk = false;
                        break;
                    }
                    outStacks.add(s);
                }
                if (!outOk || outStacks.isEmpty()) {
                    continue;
                }
                Map<String, Integer> reqs =
                        entry.requiredHeat() > 0 ? Map.of("heat", entry.requiredHeat()) : Map.of();
                Object recipe =
                        avera$buildRecipe(
                                entry.id(), List.of(inStack), List.copyOf(outStacks), reqs);
                if (recipe != null) {
                    additions.add(recipe);
                }
            }
            if (additions.isEmpty()) {
                return;
            }
            var merged = new ArrayList<Object>(base.size() + additions.size());
            merged.addAll(base);
            merged.addAll(additions);
            var immutable = List.copyOf(merged);
            avera$cachedRevision = rev;
            avera$cachedBase = base;
            avera$cachedMerged = immutable;
            cir.setReturnValue(immutable);
        }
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
            var lookup = MethodHandles.lookup();
            var stackClass = Class.forName("com.machinera.mhera.industrial.WorkshopRecipes$Stack");
            var recipeClass =
                    Class.forName("com.machinera.mhera.industrial.WorkshopRecipes$Recipe");
            avera$stackCtor =
                    lookup.findConstructor(
                            stackClass, MethodType.methodType(void.class, String.class, int.class));
            avera$recipeCtor =
                    lookup.findConstructor(
                            recipeClass,
                            MethodType.methodType(
                                    void.class, String.class, List.class, List.class, Map.class));
            return true;
        } catch (ReflectiveOperationException failure) {
            avera$ctorLookupFailed = true;
            AVERA_LOG.error("Failed to bind Machinera WorkshopRecipes constructors", failure);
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

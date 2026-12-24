package com.advera.avera.compat;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.world.item.Item;
import org.slf4j.LoggerFactory;

/** Optional client integration. Let Aether draw its glove mesh with a tinted vertex buffer. */
public final class AetherGloveRenderer {
    public static final int COPPER = 0xffff543c;

    private final UnaryOperator<Object> tint;
    private final Class<?> api;
    private final Constructor<?> constructor;
    private Object current;

    private AetherGloveRenderer(
            Class<?> api, Constructor<?> constructor, UnaryOperator<Object> tint) {
        this.api = api;
        this.constructor = constructor;
        this.tint = tint;
    }

    // Forge's first-person hook needs the same baked model and tint as the accessory layer.
    Class<?> rendererType() {
        return constructor.getDeclaringClass();
    }

    Object current() {
        return current;
    }

    Object tinted(Object argument) {
        return tint.apply(argument);
    }

    /** Register only the new item's renderer. Existing Aether items keep their original colors. */
    public static AetherGloveRenderer install(Item item, UnaryOperator<Object> tint) {
        try {
            var renderer =
                    Class.forName("com.aetherteam.aether.client.renderer.accessory.GlovesRenderer");
            for (var api : renderer.getInterfaces()) {
                String registry;
                String method;
                switch (api.getName()) {
                    case "top.theillusivec4.curios.api.client.ICurioRenderer" -> {
                        registry = "top.theillusivec4.curios.api.client.CuriosRendererRegistry";
                        method = "register";
                    }
                    case "io.wispforest.accessories.api.client.AccessoryRenderer" -> {
                        registry =
                                "io.wispforest.accessories.api.client.AccessoriesRendererRegistry";
                        method = "registerRenderer";
                    }
                    default -> {
                        continue;
                    }
                }
                // Aether bakes the glove layer after client setup. Let the accessory registry
                // build a fresh renderer with the current model set on each resource reload.
                var factory = new AetherGloveRenderer(api, renderer.getConstructor(), tint);
                Class.forName(registry)
                        .getMethod(method, Item.class, Supplier.class)
                        .invoke(null, item, (Supplier<Object>) factory::create);
                return factory;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            LoggerFactory.getLogger(AetherGloveRenderer.class)
                    .warn("Unable to register Aether's glove renderer", e);
        }
        return null;
    }

    private Object create() {
        final Object delegate;
        try {
            delegate = constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to create the Aether glove renderer", e);
        }
        current = delegate;
        return Proxy.newProxyInstance(
                api.getClassLoader(),
                new Class<?>[] {api},
                (proxy, call, args) -> {
                    if (call.getDeclaringClass() == Object.class) {
                        return switch (call.getName()) {
                            case "equals" -> proxy == args[0];
                            case "hashCode" -> System.identityHashCode(proxy);
                            default -> "Advera radiant copper glove renderer";
                        };
                    }
                    if (args != null)
                        for (int i = 0; i < args.length; i++) args[i] = tint.apply(args[i]);
                    try {
                        return call.invoke(delegate, args);
                    } catch (InvocationTargetException ex) {
                        throw ex.getCause();
                    }
                });
    }
}
